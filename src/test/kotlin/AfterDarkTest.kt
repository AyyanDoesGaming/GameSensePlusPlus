import eu.tricht.gamesense.panel.AfterDark
import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.*

class AfterDarkTest {
    @Test fun colorFallback(){
        val art=BufferedImage(128,128,BufferedImage.TYPE_INT_RGB)
        assertNull(AfterDark.albumColor(art))
        val g=art.createGraphics()
        g.color=Color.CYAN
        g.fillRect(0,0,120,120)
        g.dispose()
        val color=assertNotNull(AfterDark.albumColor(art))
        assertTrue(color.green>color.red && color.blue>color.red)
    }
    @Test fun tubeOnlyTouchesLcdAndClearsFrame(){
        val tube=AfterDark.Tube()
        val result=BufferedImage(548,219,BufferedImage.TYPE_INT_RGB)
        val g=result.createGraphics()
        try {
            val outputs=(0..7).map { i->
                val settings=AfterDark.Settings(scan=i and 1!=0,glow=i and 2!=0,curve=i and 4!=0)
                tube.paint(g,settings){
                    color=Color.MAGENTA
                    for(y in 46..108 step 5) fillRect(221,y,298,2)
                }
                assertEquals(Color.BLACK.rgb,result.getRGB(215,50))
                assertEquals(Color.BLACK.rgb,result.getRGB(530,50))
                result.getRGB(216,43,314,70,null,0,314).contentHashCode()
            }
            assertEquals(8,outputs.distinct().size)
            tube.paint(g,AfterDark.Settings()){}
            assertEquals(Color(0x060611).rgb,result.getRGB(221,46))
        } finally {g.dispose()}
    }
}
