package eu.tricht.gamesense.live

import eu.tricht.gamesense.mapper
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal class LyricCache(private val folder: File, private val limit: Int = 500,
                          var maxBytes:Long=25L*1024*1024) {
    private val json get()=mapper
    private val pattern = Regex("[0-9a-f]{64}\\.json")
    private fun entries() = folder.listFiles { f -> pattern.matches(f.name) && f.isFile }.orEmpty()
    private val ttl = TimeUnit.DAYS.toMillis(30)
    fun usage()=entries().let { it.size to it.sumOf(File::length) }
    fun prune():Boolean {
        var left=maxBytes
        var slots=limit
        val now=System.currentTimeMillis()
        var ok=true
        for(f in entries().sortedByDescending(File::lastModified)){
            val size=f.length()
            if(slots>0 && size in 1..left && now-f.lastModified() in 0..ttl){
                left-=size;slots--
            }else if(!f.delete() && f.exists())ok=false
        }
        return ok
    }
    private fun file(track: Track): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(track))
        return File(folder, hash.joinToString("") { "%02x".format(it) } + ".json")
    }
    private fun valid(cues: List<Cue>, track: Track) =
        cues.any { it.text.isNotBlank() && it.start in 0 until track.lengthMs } &&
            cues.zipWithNext().all { (a,b) -> a.start <= b.start }

    fun resolve(track: Track, lookup: (Track) -> List<Cue>): Pair<List<Cue>, Boolean> {
        if(maxBytes==0L)return lookup(track) to false
        val path = file(track)
        val hit = runCatching {
            if (path.isFile && path.length() in 1..1048576 &&
                System.currentTimeMillis() - path.lastModified() in 0..ttl)
                json.readTree(path).also {require(it.isArray)}.map { row ->
                    Cue(row.required("start").asLong(),row.required("text").asText(),
                        row.path("words").map { it.asLong() })
                }.takeIf { valid(it, track) }
            else null
        }.getOrNull()
        if (hit != null) return hit to true
        val cues = lookup(track)
        if (valid(cues, track)) runCatching {
            folder.mkdirs()
            val bytes=json.writeValueAsBytes(cues)
            if(bytes.size<=minOf(1048576L,maxBytes))path.writeBytes(bytes)
            prune()
        }
        return cues to false
    }

    fun clear() = entries().map { it.delete() }.all { it }
}
