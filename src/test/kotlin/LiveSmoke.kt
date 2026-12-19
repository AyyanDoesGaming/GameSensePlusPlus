import eu.tricht.gamesense.live.Lyrics
import kotlin.test.Test
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

class LiveSmoke {
    @Test fun spotifyPlayback() {
        assumeTrue(System.getenv("GES_LIVE_TEST") == "1")
        Lyrics.enable(true)
        try {
            repeat(60) {
                Thread.sleep(250)
                val frame = Lyrics.display()
                if (frame != null) {
                    println("Timed Spotify line received, lengths " + frame.top.length + "/" + frame.bottom.length)
                    assertTrue(frame.top.length in 1..20 && frame.bottom.length <= 20)
                    return
                }
            }
            error("No lyric during test window. " + Lyrics.status)
        } finally { Lyrics.enable(false) }
    }
}
