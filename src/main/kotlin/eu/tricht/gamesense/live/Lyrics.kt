package eu.tricht.gamesense.live

import eu.tricht.gamesense.mapper
import eu.tricht.gamesense.preferences
import com.fasterxml.jackson.databind.JsonNode
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlin.math.abs

data class Lines(val top: String, val bottom: String) {
    // Progress changes only the bitmap, not text event identity.
    var highlight: IntRange? = null
}
data class Track(val title: String, val artist: String, val album: String, val lengthMs: Long)
enum class RepeatMode { None, List, Track;
    fun next()=entries[(ordinal+1)%entries.size]
}
data class Sample(val track: Track, val position: Long, val at: Long, val paused: Boolean = false,
                  val repeatMode:RepeatMode?=null,val shuffle:Boolean?=null,val genres:List<String> = emptyList())
data class Cue(val start: Long, val text: String, val words: List<Long> = emptyList()){
    internal val ranges by lazy { Lrc.tokens.findAll(text).map { it.range }.toList() }
    internal val pages by lazy { Lrc.wrap(text).chunked(2) }
}
data class Verse(val previous:String,val current:String,val next:String,val word:IntRange?,val precise:Boolean)

object Lrc {
    private val inline = Regex("""<(\d+):(\d{2})\.(\d{1,3})>""")
    internal val tokens = Regex("""\S+""")
    private fun millis(match:MatchResult):Long {
        val (m,s,f)=match.destructured
        return m.toLong()*60000+s.toLong()*1000+f.padEnd(3,'0').toLong()
    }
    const val WIDTH = 14
    private val stamp = Regex("""\[(\d+):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(raw: String): List<Cue> = raw.lineSequence().flatMap { line ->
        val text = line.replace(stamp, "").replace(inline,"").trim().replace(Regex("""\s+"""), " ")
        val times=inline.findAll(line).map(::millis).toList()
        stamp.findAll(line).map { match ->
            Cue(millis(match),text,times)
        }
    }.sortedBy { it.start }.toList()

    // Split at words when possible. Never chop a UTF-16 surrogate pair in half.
    internal fun wrap(text: String): List<String> {
        var rest = text
        return buildList {
            while (rest.length > WIDTH) {
                var split = rest.lastIndexOf(' ', WIDTH).takeIf { it > 0 } ?: WIDTH
                if (rest[split - 1].isHighSurrogate()) split--
                add(rest.take(split))
                rest = rest.drop(split).trimStart()
            }
            if (rest.isNotEmpty()) add(rest)
        }
    }

    fun verse(cues:List<Cue>,position:Long,duration:Long):Verse {
        val i=cues.indexOfLast { it.start<=position }
        val cue=cues.getOrNull(i)
        val end=minOf(cues.getOrNull(i+1)?.start?:duration,duration,(cue?.start?:0)+12000)
        val current=cue?.text?.takeIf { position<end }.orEmpty()
        val words=if(current.isEmpty())emptyList() else cue?.ranges.orEmpty()
        val exact=cue!=null && words.isNotEmpty() && cue.words.size>=words.size
        val index=when {
            cue==null || words.isEmpty() -> -1
            exact -> cue.words.indexOfLast { it<=position }
            else -> ((position-cue.start)*words.size/(end-cue.start)).toInt()
        }
        return Verse(cues.getOrNull(i-1)?.text.orEmpty(),current,cues.getOrNull(i+1)?.text.orEmpty(),words.getOrNull(index),exact)
    }

    fun display(cues: List<Cue>, position: Long, duration: Long, karaoke:Boolean=false): Lines? {
        val i = cues.indexOfLast { it.start <= position }
        if (i < 0 || position >= duration || cues[i].text.isBlank()) return null
        val end = cues.getOrNull(i + 1)?.start ?: duration
        val elapsed = position - cues[i].start
        if (elapsed >= 12000) return null
        val pages = cues[i].pages
        val word=if(karaoke)verse(cues,position,duration).word else null
        var offset=0
        val target=(elapsed * pages.size / minOf(12000L,end-cues[i].start)).toInt()
        for((index,page) in pages.withIndex()){
            val length=page.joinToString(" ").length
            if(if(word==null) index==target else word.first<offset+length){
                return Lines(page.first(),page.getOrElse(1){""}).apply {
                    if(word!=null)highlight=(word.first-offset)..(word.last-offset)
                }
            }
            offset+=length
            if(cues[i].text.getOrNull(offset)==' ')offset++
        }
        return null
    }
}

object Lyrics {
    private val timing by lazy { preferences.node("songTiming") }
    @Volatile private var offset:Pair<Track,Int>?=null
    private fun songKey(t:Track):String {
        val key=listOf(t.artist,t.title,t.album).joinToString("\u0000"){it.lowercase().trim()}
        return java.util.UUID.nameUUIDFromBytes(key.toByteArray()).toString()
    }
    @Synchronized fun timingMs(t:Track):Int {
        offset?.takeIf{it.first==t}?.let{return it.second}
        val ms=timing.getInt(songKey(t),0).coerceIn(-30000,30000)
        offset=t to ms
        return ms
    }
    @Synchronized fun saveTiming(t:Track,ms:Int){
        require(ms in -30000..30000)
        if(ms==0)timing.remove(songKey(t)) else timing.putInt(songKey(t),ms)
        offset=t to ms
    }
    internal fun adjusted(position:Long,delay:Int)=position-delay
    @Volatile private var cover:Pair<Track,java.awt.image.BufferedImage>?=null
    fun image(track:Track?)=cover?.takeIf{it.first==track}?.second
    fun verse(now:Long):Verse? {
        val s=playback(now)?:return null
        val cues=loaded?.takeIf { online && it.first==s.track && it.second.isNotEmpty() }?.second?:return null
        return Lrc.verse(cues,adjusted(s.position+(if(s.paused)0 else now-s.at),timingMs(s.track)),s.track.lengthMs)
    }
    private val cache = LyricCache(File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"),
        "GameSensePlus/lyrics"),maxBytes=preferences.getInt("cacheMB",25).coerceIn(0,500)*1048576L)
    fun storage(mb:Int?=null,done:(Int,Long,Boolean)->Unit){
        requests.execute {
            val ok=runCatching {
                if(mb!=null){
                    require(mb in 0..500)
                    preferences.putInt("cacheMB",mb)
                    cache.maxBytes=mb*1048576L
                }
                cache.prune()
            }.getOrDefault(false)
            val (n,size)=cache.usage()
            done(n,size,ok)
        }
    }
    @Volatile private var cached: Track? = null
    fun clearCache(done: (Boolean) -> Unit) {
        requests.execute { done(runCatching { cache.clear() }.getOrDefault(false)) }
    }
    private val requests = Executors.newSingleThreadExecutor { r -> thread(start = false, isDaemon = true, block = r::run) }
    private val json get()=mapper
    @Volatile private var sample: Sample? = null
    @Volatile private var loaded: Pair<Track, List<Cue>>? = null
    @Volatile private var reader: Thread? = null
    @Volatile private var process: Process? = null
    @Volatile var status = "Off"
        private set

    @Volatile private var online = false
    private var meterMode:String?=null
    @Synchronized fun enable(on: Boolean, metadataOnly: Boolean = false, audio:String?=null) {
        online = on
        if (reader != null && (on || metadataOnly) && audio==meterMode) {
            if (!on) loaded = null
            return
        }
        meterMode=audio
        reader?.interrupt()
        reader = null
        process?.destroy()
        sample = null
        loaded = null
        status = if (on) "Waiting for Spotify" else "Off"
        if (on || metadataOnly) {
            reader = thread(start = false, isDaemon = true, name = "Spotify session") { listen(audio) }
            reader!!.start()
        }
    }

    private fun listen(audio:String?) {
        val exe = File(System.getProperty("jpackage.app-path")?.let { File(it).parentFile }
            ?: File("build/tools"), "SpotifySession.exe")
        while (reader === Thread.currentThread()) {
            try {
                val child = ProcessBuilder(listOfNotNull(exe.absolutePath, ProcessHandle.current().pid().toString(),audio))
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start()
                synchronized(this) {
                    if (reader !== Thread.currentThread()) { child.destroy(); return }
                    process = child
                }
                try {
                    child.inputStream.bufferedReader().useLines { lines ->
                        for (line in lines) {
                            if (reader !== Thread.currentThread()) return
                            if(line.startsWith("@")){
                                eu.tricht.gamesense.visual.OutputMeter.accept(line.substring(1),true)
                                continue
                            }
                            val next = decode(line, System.nanoTime() / 1000000)
                            sample = next
                            if (next == null) status = "Waiting for Spotify"
                            else if (next.paused) status = "Paused"
                            else if (!online) status = "Track info only"
                            else if (retryAfter?.let { it.first == next.track && it.second > next.at } == true) {
                                status = "Lookup failed, retrying"
                            } else if (loaded?.first != next.track && requested != next.track) {
                                requested = next.track
                                status = "Looking up lyrics"
                                requests.execute { fetch(next.track) }
                            } else if (loaded?.first == next.track) {
                                status = when {
                                    loaded?.second.isNullOrEmpty() -> "No synced lyrics"
                                    cached == next.track -> "Synced (local cache)"
                                    else -> "Synced"
                                }
                            }
                        }
                    }
                } finally { child.destroy() }
            } catch (_: Exception) { /* Retry if Windows media services restart. */ }
            if (reader !== Thread.currentThread()) return
            status = "Media helper unavailable"
            sample = null
            try { Thread.sleep(5000) } catch (_: InterruptedException) { return }
        }
    }

    @Volatile private var requested: Track? = null
    @Volatile private var retryAfter: Pair<Track, Long>? = null
    internal fun decode(line: String, now: Long): Sample? {
        val f = line.split('\t')
        if (f.size !in 5..10) return null
        fun field(i: Int) = String(Base64.getDecoder().decode(f[i]), Charsets.UTF_8)
        val track=Track(field(0), field(1), field(2), f[3].toLong())
        if(f.size>=7 && f[6].length in 1..140000)runCatching {
            javax.imageio.ImageIO.read(Base64.getDecoder().decode(f[6]).inputStream())?.let { cover=track to it }
        }
        val repeat=RepeatMode.entries.find { it.name==f.getOrNull(7) }
        val shuffle=f.getOrNull(8)?.lowercase()?.toBooleanStrictOrNull()
        // Bad optional genre metadata must not terminate playback or trigger a helper restart.
        val genres=if(!f.getOrNull(9).isNullOrBlank())runCatching{
            field(9).lines().map(String::trim).filter{it.isNotBlank()}
        }.getOrDefault(emptyList()) else emptyList()
        return Sample(track, f[4].toLong(), now, f.getOrNull(5) == "paused",repeat,shuffle,genres)
    }

    internal fun lookup(track: Track): List<Cue> {
        fun encode(s: String) = URLEncoder.encode(s, Charsets.UTF_8)
        val query = "track_name=" + encode(track.title) + "&artist_name=" + encode(track.artist) +
            "&duration=" + track.lengthMs / 1000 + (if (track.album.isBlank()) "" else "&album_name=" + encode(track.album))
        val exact = request("get?$query")
        if (exact != null && distance(exact, track) <= 2500) {
            val cues = Lrc.parse(exact.path("syncedLyrics").asText(""))
            if (cues.isNotEmpty()) return cues
        }
        val search = "search?track_name=" + encode(track.title) + "&artist_name=" + encode(track.artist)
        return request(search)?.let { alternatives(track, it) }.orEmpty()
    }

    private fun distance(row: JsonNode, track: Track) =
        abs(row.path("duration").asDouble(-10.0) * 1000 - track.lengthMs)

    internal fun alternatives(track: Track, rows: JsonNode): List<Cue> {
        fun album(s: String) = s.lowercase().removeSuffix(" (explicit)").trim()
        val artist = track.artist.trim().lowercase()
        return rows.asSequence().filter { row ->
            val credit = row.path("artistName").asText().trim().lowercase()
            row.path("trackName").asText().trim().equals(track.title.trim(), true) &&
                (credit == artist || credit.startsWith("$artist & ") || credit.startsWith("$artist, ")) &&
                distance(row, track) <= 2500 && row.path("syncedLyrics").asText("").isNotBlank()
        }.sortedWith(compareBy<JsonNode> { album(it.path("albumName").asText()) != album(track.album) }
            .thenBy { distance(it, track) })
            .map { Lrc.parse(it.path("syncedLyrics").asText()) }
            .firstOrNull { it.isNotEmpty() }.orEmpty()
    }

    private fun request(path: String): JsonNode? {
        val conn = URI("https://lrclib.net/api/$path").toURL().openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 3500
            conn.readTimeout = 6000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "GameSenseEssentialsPlus/1.0 (Windows OLED)")
            if (conn.responseCode == 404) return null
            check(conn.responseCode == 200)
            return conn.inputStream.use { json.readTree(it.readNBytes(1024 * 1024)) }
        } finally { conn.disconnect() }
    }

    private fun fetch(track: Track) {
        try {
            if (!online || sample?.track != track) return
            val (cues, hit) = cache.resolve(track, ::lookup)
            cached = if (hit) track else null
            if (online && sample?.track == track) loaded = track to cues
        } catch (_: Exception) {
            if (sample?.track == track) status = "Lookup failed, retrying"
            retryAfter = track to (System.nanoTime() / 1000000 + 30000)
        } finally {
            if (requested == track) requested = null
        }
    }

    fun playback(now: Long): Sample? = sample?.takeIf { now - it.at in 0..2400 }

    fun display(): Lines? {
        val s = sample?.takeIf { online && !it.paused } ?: return null
        val cues = loaded?.takeIf { it.first == s.track }?.second ?: return null
        val elapsed = System.nanoTime() / 1000000 - s.at
        if (elapsed !in 0..2000) return null
        return Lrc.display(cues, adjusted(s.position + elapsed,timingMs(s.track)), s.track.lengthMs,eu.tricht.gamesense.panel.Options.karaoke)?.takeUnless {
            it.top.trim().lowercase() in setOf("♪", "♫", "🎵", "[instrumental]", "(instrumental)", "instrumental")
        }
    }
}
