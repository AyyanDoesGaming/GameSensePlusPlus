import eu.tricht.gamesense.live.Member
import eu.tricht.gamesense.panel.DesktopLayers
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.image.BufferedImage
import javax.swing.*
import kotlin.test.*

class DesktopLayersTest {
    @Test fun activeSpeakers(){
        val silent=listOf(Member("1","Idle"),Member("2","Muted",true,true),Member("3","Deaf",true,deaf=true))
        val talking=(1..6).map {Member("speaker$it","Speaker $it with a long display name",true)}
        assertEquals(talking.take(4),DesktopLayers.active(silent+talking))
        SwingUtilities.invokeAndWait{
            val panel=DesktopLayers.Speakers()
            panel.size=panel.preferredSize
            panel.rows=DesktopLayers.active(talking)
            val image=BufferedImage(256,240,BufferedImage.TYPE_INT_ARGB)
            val g=image.createGraphics()
            try{panel.printAll(g)}finally{g.dispose()}
            assertEquals(0,image.getRGB(0,0))
            for(i in 0..3)assertNotEquals(0,image.getRGB(32,i*60+30))
        }
    }
    @Test fun nativeClickThroughFlags(){
        if(GraphicsEnvironment.isHeadless() || !System.getProperty("os.name").startsWith("Windows"))return
        SwingUtilities.invokeAndWait{
            val window=JWindow()
            try{
                window.focusableWindowState=false
                window.background=Color(0,0,0,0)
                window.contentPane=DesktopLayers.Speakers()
                window.pack()
                DesktopLayers.clickThrough(window)
            }finally{window.dispose()}
        }
    }
}
