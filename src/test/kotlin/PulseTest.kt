import eu.tricht.gamesense.visual.*
import java.awt.CheckboxMenuItem
import java.awt.Menu
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.*

class PulseTest {
    @Test fun artistPresetsMatchExactCredits() {
        val name="Studio Test "+java.util.UUID.randomUUID()
        try {
            ArtistArt.set(name,Preset.MIC)
            assertEquals(Preset.MIC,ArtistArt.active(" "+name.lowercase()+" "))
            assertNull(ArtistArt.active(name+" & Guest"))
            assertEquals(Preset.MIC,ArtistArt.active(name))
        } finally { ArtistArt.set(name,null) }
        assertNull(ArtistArt.active(name))
    }
    @Test fun trayContainsPresets() {
        val root = eu.tricht.gamesense.SystemTray.visualMenu()
        val gallery = List(root.itemCount, root::getItem).filterIsInstance<Menu>().single { it.label == "Bass pulse artwork" }
        val collections=List(gallery.itemCount,gallery::getItem).filterIsInstance<Menu>()
        assertEquals(listOf("Classic","Hip-hop"),collections.map { it.label })
        val presets=collections.flatMap { group -> List(group.itemCount,group::getItem).filterIsInstance<CheckboxMenuItem>() }
        assertEquals(Preset.entries.map { it.label }, presets.map { it.label })
    }

    @Test fun silentArtworkClearsOldFrameAndKeepsEveryDesignDistinct() {
        val canvas = Canvas()
        val hashes = mutableSetOf<Int>()
        for (preset in Preset.entries) {
            val expected = canvas.still(preset)
            assertTrue(hashes.add(expected.contentHashCode()))
            assertTrue(expected.any { it != 0 })
            canvas.draw(Mode.PULSE, 1000, Meter(FloatArray(32) { 1f },1f,1f,FloatArray(128)),null,null,preset)
            assertContentEquals(expected,canvas.still(preset))
        }
    }

    @Test fun allSizesAreDistinctAndStayInsideBars() {
        val preview = BufferedImage(800, 100*((Preset.entries.size+1)/2), BufferedImage.TYPE_INT_RGB)

        val frames = mutableSetOf<Int>()
        Preset.entries.forEachIndexed { index, preset ->
            for (step in 0..9) {
                val raw = Canvas().draw(Mode.PULSE,1000L*step,Meter.silent.copy(bass = step/9f),null,null,preset)
                assertTrue(frames.add(raw.contentHashCode()),preset.label + " " + step)
                var white = 0
                for (y in 0..39) for (x in 26..101) {
                    val on = raw[16*y+x/8] and (128 shr (x%8)) != 0
                    if (on) {
                        assertTrue(y in 1..39 && x in 27..100)
                        white++
                    }
                    if (on && (step == 0 || step == 9)) {
                        val scale = 2
                        val px = (index % 2)*400 + (if (step == 0) 84 else 265) + scale*(x-64)
                        val py = (index / 2)*100 + 50 + 2*(y-20)
                        for (dx in 0..1) for (dy in 0..1) preview.setRGB(px+dx,py+dy,0xffffff)
                    }
                }
                assertTrue(white > 25)
            }
        }
        ImageIO.write(preview, "png", File("build/pulse-sizes.png"))
    }
}
