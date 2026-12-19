package eu.tricht.gamesense.visual

import eu.tricht.gamesense.GAME_NAME
import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.panel.Preview
import eu.tricht.gamesense.panel.Designer
import eu.tricht.gamesense.panel.Mini
import eu.tricht.gamesense.panel.Options
import eu.tricht.gamesense.panel.GameData
import eu.tricht.gamesense.panel.GameProfiles
import eu.tricht.gamesense.panel.MusicLibrary
import eu.tricht.gamesense.testLog
import eu.tricht.gamesense.com.steelseries.ApiClient
import eu.tricht.gamesense.com.steelseries.model.*
import eu.tricht.gamesense.live.Lines
import eu.tricht.gamesense.live.Lyrics
import eu.tricht.gamesense.live.Voice
import java.io.File
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.concurrent.thread
import kotlin.math.*

internal object OutputMeter {
    @Volatile private var worker: Thread? = null
    @Volatile private var mixed=false
    private var child: Process? = null
    @Volatile private var meter = Meter.silent
    @Volatile private var updated = 0L
    @Volatile var lastSound = 0L
        private set
    @Volatile var status = "Off"
        private set

    fun read(now: Long) = if (now - updated < 350) meter else Meter.silent

    @Synchronized fun updateRate() { enable(false); Visualizer.refresh() }
    fun accept(line:String,shared:Boolean) {
        if(mixed!=shared)return
        if(line.isEmpty()){status="Reconnecting audio";return}
        val next=Meter.decode(Base64.getDecoder().decode(line))
        meter=next
        updated=System.nanoTime()/1000000
        if(next.level>0) lastSound=updated
        status=if(next.level>0)"Windows output active" else "Waiting for audio"
    }

    @Synchronized fun enable(on: Boolean,shared:Boolean=false) {
        if (on == (worker != null || mixed) && mixed==shared) return
        mixed=shared
        if (!on || shared) {
            worker?.interrupt()
            worker = null
            child?.destroy()
            child = null
            meter = Meter.silent
            lastSound = 0
            status = if(shared)"Starting" else "Off"
            return
        }
        status = "Starting"
        worker = thread(start = false, isDaemon = true, name = "Windows output meter") { listen() }
        worker!!.start()
    }

    private fun listen() {
        val exe = File(System.getProperty("jpackage.app-path")?.let { File(it).parentFile }
            ?: File("build/tools"), "AudioMeter.exe")
        while (Thread.currentThread() === worker) {
            try {
                val process = ProcessBuilder(exe.path, ProcessHandle.current().pid().toString(),
                    if (Options.gaming) "--gaming" else "--normal")
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start()
                synchronized(this) {
                    if (Thread.currentThread() !== worker) { process.destroy(); return }
                    child = process
                }
                try {
                    process.inputStream.bufferedReader().useLines { lines ->
                        for (line in lines) {
                            if (Thread.currentThread() !== worker) return
                            accept(line,false)
                        }
                    }
                } finally { process.destroy() }
            } catch (_: Exception) { /* Reopen the default device after disconnects. */ }
            if (Thread.currentThread() !== worker) return
            status = "Reconnecting audio"
            try { Thread.sleep(1500) } catch (_: InterruptedException) { return }
        }
    }
}

object Visualizer {
    private const val EVENT = "EQUALIZER"
    private const val LIGHT_GAME = "GAMESENSE_PLUS_BASS"
    private const val LIGHT_EVENT = "BEAT"
    @Volatile var mode = runCatching { Mode.valueOf(preferences.get("visualMode", "LYRICS")) }.getOrDefault(Mode.OFF)
        private set
    @Volatile var auto = preferences.getBoolean("autoSpectrum", true)
        private set
    @Volatile var rgb = preferences.getBoolean("bassLights", false)
        private set
    @Volatile var artwork: PulseArt = Preset.CIRCLE
        private set
    @Volatile private var supported = emptyList<Int>()
    @Volatile private var lighting = "Off"
    @Volatile private var screenStatus = "Connecting"
    private val canvas = Canvas()
    private var sequence = 0
    private var lastFrame = 0L
    private var lastStill: PulseArt? = null
    private var recentSpeaker=""
    private var holdUntil=0L
    private var voiceReported=false
    private var previousTrack:eu.tricht.gamesense.live.Track?=null
    private var changedAt=-10000L
    private var lastPreview: Preview? = null
    private var lastLight = 0L
    private var lastValue = -1
    private var smoothed = 0.0
    private var lightsBound = false
    private var retryLights = 0L
    private var reports = 12

    fun status() = (if (Hardware.pixels!=null) "Hardware" else mode.label) + " / " + screenStatus +
        "\nAudio: " + OutputMeter.status + "\nBass RGB: " + lighting

    fun start() {
        val path = preferences.get("pulseImage", "")
        val saved = preferences.get("pulsePreset", if (path.isBlank()) "CIRCLE" else "CUSTOM")
        artwork = Preset.entries.find { it.name == saved } ?: Preset.CIRCLE
        if (saved == "CUSTOM" && path.isNotBlank()) runCatching { loadLogo(File(path)) }
        refresh()
    }

    fun refresh() {
        val audio=(mode!=Mode.OFF && !Designer.active) || rgb || Mini.active
        val lyrics=preferences.getBoolean("lyrics",false)
        val metadata=mode==Mode.VINYL || mode==Mode.LYRICS || mode==Mode.PULSE || Mini.active || Designer.active || MusicLibrary.enabled
        val shared=audio && (lyrics || metadata)
        OutputMeter.enable(audio,shared)
        Lyrics.enable(lyrics,metadata,if(!shared)null else if(Options.gaming)"--gaming" else "--normal")
    }

    fun select(next: Mode) {
        preferences.put("visualMode", next.name)
        mode = next
        refresh()
    }

    fun setAutomatic(on: Boolean) { preferences.putBoolean("autoSpectrum", on); auto = on }
    fun setLights(on: Boolean) {
        preferences.putBoolean("bassLights", on)
        rgb = on
        refresh()
    }

    fun usePreset(preset: Preset) {
        ArtistArt.manuallySelected()
        artwork = preset
        preferences.put("pulsePreset", preset.name)
    }

    fun loadLogo(file: File) {
        val image = file.let {
            require(it.length() <= 4000000)
            ImageIO.createImageInputStream(it).use { input ->
                val reader = ImageIO.getImageReaders(input).next()
                try {
                    reader.input = input
                    require(reader.getWidth(0) in 1..2048 && reader.getHeight(0) in 1..2048)
                    reader.read(0)
                } finally { reader.dispose() }
            }
        }
        artwork = PulseArt.Custom(file.name, image)
        ArtistArt.manuallySelected()
        preferences.put("pulseImage", file.absolutePath)
        preferences.put("pulsePreset", "CUSTOM")
    }

    fun bind(client: ApiClient) {
        lastStill = null
        lastPreview = null
        fun register(sizes: List<Int>): Boolean {
            val handlers = sizes.map { h ->
                Handler(listOf(mapOf("has-text" to false, "image-data" to IntArray(h*16))), "screened-128x$h")
            }
            val reply = client.addEvent(EventRegistration(GAME_NAME, EVENT, handlers)).execute()
            testLog?.appendText("Image binding $sizes HTTP " + reply.code() + "\n")
            return reply.isSuccessful
        }
        supported = when {
            register(Canvas.heights) -> Canvas.heights
            register(listOf(40,48,52,36)) -> listOf(40,48,52,36)
            register(listOf(40)) -> listOf(40)
            else -> emptyList()
        }
        screenStatus = if (supported.isEmpty()) "GG rejected graphics" else "Ready"
        lightsBound = false
    }

    internal fun bindLights(client: ApiClient): Boolean {
        val meta = mapOf("game" to LIGHT_GAME, "game_display_name" to "GameSense++ Bass",
            "deinitialize_timer_length_ms" to 1500)
        if (!client.metadata(meta).execute().isSuccessful) return false
        fun color(r: Int, g: Int, b: Int) = mapOf("red" to r, "green" to g, "blue" to b)
        val gradient = mapOf("zero" to color(16, 5, 55), "hundred" to color(15, 235, 255))
        val binding = mapOf("game" to LIGHT_GAME, "event" to LIGHT_EVENT, "min_value" to 0, "max_value" to 100,
            "handlers" to listOf(mapOf("device-type" to "keyboard", "zone" to "all", "mode" to "color",
                "color" to mapOf("gradient" to gradient))))
        return client.bindLighting(binding).execute().isSuccessful
    }

    fun lights(client: ApiClient, now: Long) {
        if (!rgb || GameProfiles.focused || now - OutputMeter.lastSound > 1000) {
            if (lastValue >= 0) {
                lastValue = -1
                client.stop(mapOf("game" to LIGHT_GAME)).execute()
            }
            lighting = if (rgb) "Waiting for audio" else "Off"
            return
        }
        if (!lightsBound) {
            if (now < retryLights) return
            retryLights = now + 10000
            lightsBound = bindLights(client)
            if (!lightsBound) { lighting = "GG rejected lighting"; return }
        }
        if (now - lastLight < 48) return
        val bass = OutputMeter.read(now).bass.toDouble()
        smoothed += (bass - smoothed) * if (bass > smoothed) 0.84 else 0.30
        val value = (smoothed.pow(1.6) * 100).roundToInt()
        if (abs(lastValue-value) <= 1 && now-lastLight < 600) return
        val reply = client.sendEvent(Event(LIGHT_GAME, LIGHT_EVENT, Data(value))).execute()
        lastValue = value
        lastLight = now
        lighting = if (reply.isSuccessful) "Active" else "GG rejected lighting"
    }

    @Volatile private var started: Long? = null
    fun boot() { started = if (preferences.getBoolean("boot",true)) System.nanoTime()/1000000 else null }

    internal fun render(client: ApiClient, now: Long, lyric: Lines?, selected: Mode = mode,
                        art: PulseArt = artwork, lastSound: Long = OutputMeter.lastSound): Boolean {
        if (supported.isEmpty()) return false
        val age = started?.let { now-it }
        val booting = age != null && age in 0..2199
        val custom = Designer.active && !booting
        val game=if(booting)null else GameData.frame(now)
        val room=if(Voice.oled && !booting && !GameProfiles.focused && game==null) Voice.room(now) else null
        val speaker=room?.speaking()?.also { recentSpeaker=it.key;holdUntil=now+460 }
            ?: room?.people?.firstOrNull { now<holdUntil && it.key==recentSpeaker && !it.muted && !it.deaf }
        val person=speaker ?: room?.takeIf { now<it.until }?.person
        val hardware=if(!booting && person==null)game?.pixels ?: Hardware.pixels else null
        if (!booting && !custom && selected == Mode.OFF && person==null && hardware==null) return false
        val song = Lyrics.playback(now)
        if(song!=null && song.track!=previousTrack) {
            if(previousTrack!=null) changedAt=now
            previousTrack=song.track
        }
        val transition=hardware==null && Options.transitions && song!=null && !song.paused &&
            now-changedAt in 0..1549 && !custom && !booting && person==null && selected!=Mode.OFF
        val active = now - lastSound < 1500
        val actual = when {
            booting || custom || person!=null || transition || hardware!=null -> Mode.OFF
            selected == Mode.PULSE -> Mode.PULSE
            selected == Mode.VINYL && song != null -> Mode.VINYL
            selected == Mode.LYRICS && lyric != null -> Mode.LYRICS
            !active -> return false
            selected == Mode.LYRICS && auto -> Mode.SPECTRUM
            else -> selected
        }
        val activeArt=if (actual==Mode.PULSE && song!=null) ArtistArt.active(song.track.artist) ?: art else art
        val still = if (actual == Mode.PULSE && now - lastSound >= 350) activeArt else null
        // Refresh a static picture once a second, but send a new choice or
        // restore the picture after a volume/order overlay on the next tick.
        val interval = if (still != null) 1000L else 44L
        if (still === lastStill && lastPreview === Preview.current && now - lastFrame < interval) return true
        val meter = OutputMeter.read(now)
        val raw = when {
            booting -> canvas.startup(age!!)
            person!=null -> canvas.voice(person, if(speaker!=null)"Speaking" else room!!.notice.substringAfterLast(' '))
            hardware!=null -> hardware
            custom -> Designer.output(now)
            transition -> canvas.transition(song!!.track.title,song.track.artist,now-changedAt)
            still != null -> canvas.still(still)
            else -> canvas.draw(actual, now, meter, lyric, song, activeArt)
        }
        // Identical frames only need a heartbeat. Always restore a frame after a notification.
        if (lastPreview === Preview.current && now - lastFrame < 1000 &&
            lastPreview?.pixels?.contentEquals(raw) == true) return true
        val frames = Canvas.frames(raw).filterKeys { key -> supported.any { key == "image-data-128x$it" } }
        sequence = (sequence + 1) % 101
        val reply = client.sendEvent(Event(GAME_NAME, EVENT, Data(sequence, frames))).execute()
        if(person?.picture!=null && !voiceReported && testLog!=null){
            testLog?.appendText("Voice OLED HTTP "+reply.code()+" picture=true\n")
            voiceReported=true
        }
        if (testLog != null && reports-- > 0) testLog?.appendText(
            "OLED $actual HTTP " + reply.code() + " audio=" + (meter.level > 0) + "\n")
        if (!reply.isSuccessful) {
            screenStatus = "GG rejected frames"
            reply.errorBody()?.close()
            throw java.io.IOException(screenStatus)
        }
        lastFrame = now
        lastStill = still
        val label = when { booting -> "Starting"; game!=null -> game.label; person!=null -> "Discord"; hardware!=null -> "Hardware"; custom -> "Custom layout"; actual == Mode.PULSE -> activeArt.label; else -> actual.label }
        val sent = Preview(if(transition)"Now playing" else label, pixels = raw)
        lastPreview = sent
        Preview.current = sent
        screenStatus = if(hardware!=null)"Ready" else actual.label
        return true
    }
}

