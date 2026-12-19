import eu.tricht.gamesense.panel.*
import eu.tricht.gamesense.live.Sample
import eu.tricht.gamesense.live.Track
import java.time.LocalDate
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.*

class MusicLibraryTest {
    private val track=Track("Night Signals","Cassette Club","City Lights",180000)
    @Test fun localTotalsExcludePausesAndGaps(){
        val root=Files.createTempDirectory("library-test").toFile()
        val data=LocalMusic(root)
        val today=LocalDate.of(2026,12,1)
        val older=today.minusDays(8)
        try {
            fun tick(t:Long,paused:Boolean=false,date:LocalDate=today)=data.record(Sample(track,t,t,paused),t,date)
            tick(1000,date=older);tick(3000,date=older)
            data.pause()
            tick(3500,true)
            tick(4000);tick(6000);tick(8000,true);tick(10000);tick(12000);tick(89000)
            assertEquals(4000L,data.history(1,today).single().millis)
            assertEquals(1,data.history(7,today).single().plays)
            assertEquals(6000L,LocalMusic(root).history(30,today).single().millis)
            val line=SavedLine("Title","Artist","Line ✦",2300,today.toString())
            assertTrue(data.save(line))
            assertFalse(data.save(line.copy(position=2800)))
            data.clear()
            assertTrue(data.history(0,today).isEmpty())
            assertEquals(line,LocalMusic(root).lines().single())
            data.remove(line)
            assertTrue(data.lines().isEmpty())
        } finally {
            for(file in listOf("bookmarks.json","$older.json","$today.json"))File(root,file).delete()
            root.delete()
        }
    }
    @Test fun cardExport(){
        val png=ListeningCard.render(track,92000,Mini.Skin.TOKYO,null)
        assertEquals(1200,png.width)
        assertEquals(630,png.height)
        assertTrue(ImageIO.write(png,"png",File("build/now-playing-example.png")))
    }
}
