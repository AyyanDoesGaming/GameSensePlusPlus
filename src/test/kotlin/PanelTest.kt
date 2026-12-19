import eu.tricht.gamesense.panel.*
import eu.tricht.gamesense.live.*
import eu.tricht.gamesense.visual.*
import java.awt.Container
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.*
import kotlin.math.*
import kotlin.test.*

class PanelTest {
    private fun layout(c: Container) {
        c.doLayout()
        c.components.filterIsInstance<Container>().forEach(::layout)
    }
    @Test fun panelRenders() {
        SwingUtilities.invokeAndWait {
            val meter = Meter(FloatArray(32) { (0.13 + abs(sin(it*0.59)*0.8)).toFloat() },.6f,.8f,FloatArray(128))
            val panel = ControlPanel()
            panel.size = panel.preferredSize
            val original = Preview.current
            Preview.current = Preview("Lyrics + visualizer", Canvas().draw(Mode.LYRICS,1000,meter,Lines("Under a violet","sky tonight"),null))
            try {
                val buttons = panel.components.filterIsInstance<JButton>()
                listOf("Visualizers","Display","Integrations","Artwork").forEachIndexed { index, tab ->
                    buttons.single { it.text == tab }.doClick(0)
                    layout(panel)
                    val card = panel.components.filterIsInstance<JPanel>().single { it.layout is java.awt.CardLayout }
                    assertTrue(card.getComponent(index).isVisible)
                    if (tab == "Display") {
                        val boxes=(card.getComponent(index) as JPanel).components.filterIsInstance<JCheckBox>()
                        assertFalse(boxes.any { it.text=="Show clock" })
                        val display=card.getComponent(index) as JPanel
                        display.components.filterIsInstance<JButton>().single{it.text=="Advanced..."}.doClick(0)
                        val advanced=card.components.filterIsInstance<JPanel>().single{it.isVisible}
                        assertTrue(advanced.components.filterIsInstance<JCheckBox>().any{it.text=="Show clock"})
                        advanced.components.filterIsInstance<JButton>().single{it.text=="Back to Display"}.doClick(0)
                        assertTrue(display.isVisible)
                        val oled=boxes.single { it.text=="Show on both OLEDs" }
                        val mini=boxes.single { it.text=="Show in mini player" }
                        val a=Voice.oled
                        val b=Voice.mini
                        try {
                            oled.doClick(0)
                            assertEquals(!a,Voice.oled)
                            assertEquals(b,mini.isSelected)
                            mini.doClick(0)
                            assertEquals(!b,Voice.mini)
                            assertEquals(!a,oled.isSelected)
                        } finally {
                            Settings.toggle("voiceOled",a)
                            Settings.toggle("voiceMini",b)
                        }
                    }
                    if (tab == "Artwork") {
                        val options = (card.getComponent(index) as JPanel).components.filterIsInstance<ArtworkButton>()
                        assertEquals(Preset.entries,options.map { option -> option.preset })
                        val monitor = panel.components.filterIsInstance<Monitor>().single()
                        val gallery=(card.getComponent(index) as JPanel).components.filterIsInstance<JButton>()
                        gallery.single { it.text=="Classic" }.doClick(0)
                        assertEquals(Preset.entries.take(12),options.filter { it.isVisible }.map { it.preset })
                        gallery.single { it.text=="Hip-hop" }.doClick(0)
                        assertEquals(Preset.entries.drop(12),options.filter { it.isVisible }.map { it.preset })
                        val search=(card.getComponent(index) as JPanel).components.filterIsInstance<JTextField>().single()
                        search.text="kiTSuNe"
                        assertEquals(Preset.FOX,options.single{it.isVisible}.preset)
                        search.text="nonexistent"
                        assertFalse(options.any{it.isVisible})
                        search.text=""
                        assertEquals(Preset.entries.drop(12),options.filter { it.isVisible }.map { it.preset })
                        val candidate = options.first { it.isVisible && !it.isSelected }
                        val sent = Preview.current
                        candidate.dispatchEvent(MouseEvent(candidate, MouseEvent.MOUSE_ENTERED, 0, 0, 1, 1, 0, false))
                        assertContentEquals(Canvas().still(candidate.preset),monitor.displayed.pixels)
                        assertSame(sent, Preview.current)
                        candidate.dispatchEvent(MouseEvent(candidate, MouseEvent.MOUSE_EXITED, 0, 0, 0, 0, 0, false))
                        assertSame(sent,monitor.displayed)
                    }
                    val image = BufferedImage(panel.width,panel.height,BufferedImage.TYPE_INT_RGB)
                    val g = image.createGraphics()
                    panel.printAll(g)
                    g.dispose()
                    ImageIO.write(image,"png", File("build/panel-$index.png"))
                }
                assertTrue(buttons.any { it.text == "Close to tray" })
            } finally { Preview.current = original }
        }
    }
}
