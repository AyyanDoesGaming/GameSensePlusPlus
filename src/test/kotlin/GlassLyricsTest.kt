import eu.tricht.gamesense.live.Verse
import eu.tricht.gamesense.panel.GlassLyrics
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.test.*

class GlassLyricsTest {
    @Test fun transparentLyricSnapshot(){
        SwingUtilities.invokeAndWait{
            val panel=GlassLyrics()
            panel.size=panel.preferredSize
            assertFalse(panel.isOpaque)
            fun render(text:String,word:IntRange):BufferedImage {
                panel.present(Verse("Light on the highway",text,"Drifting through the city",word,true),
                    "Cassette Club   /   Night Signals")
                val image=BufferedImage(panel.width,panel.height,BufferedImage.TYPE_INT_ARGB)
                val pen=image.createGraphics()
                try {panel.printAll(pen)} finally {pen.dispose()}
                return image
            }
            fun pixels(image:BufferedImage)=image.getRGB(0,0,820,215,null,0,820)
            fun cyanAtCenter(image:BufferedImage)=image.getRGB(0,50,820,70,null,0,820).count{it==0xff62faff.toInt()}
            val image=render("Neon rain on my window",5..8)
            assertEquals(0,image.getRGB(0,0))
            assertTrue(cyanAtCenter(image)>70)
            assertContentEquals(pixels(image),pixels(render("Neon rain on my window",5..8)))
            assertTrue(ImageIO.write(image,"png",File("build/glass-lyrics.png")))
            val long="Neon rain on my window ".repeat(20)
            assertTrue(cyanAtCenter(render(long,long.length-7..long.length-2))>50)
            assertTrue(cyanAtCenter(render(long,0..3))>50)
            assertEquals(0,cyanAtCenter(render("Classic mode",IntRange.EMPTY)))
        }
    }
}
