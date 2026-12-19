import eu.tricht.gamesense.live.*
import eu.tricht.gamesense.visual.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.*
import kotlin.test.*

class VisualTest {
    @Test fun menuIncludesEveryMode() {
        val menu = eu.tricht.gamesense.SystemTray.visualMenu()
        val entries = List(menu.itemCount) { menu.getItem(it) }
        assertEquals(Mode.entries.map { it.label }, entries.take(Mode.entries.size).map { it.label })
        assertEquals(1, entries.take(Mode.entries.size).count { (it as java.awt.CheckboxMenuItem).state })
        assertTrue(entries.any { it.label.contains("RGB") })
        assertTrue(entries.any { it.label.contains("lyric gaps") })
    }
    private val sample = Sample(Track("Night Drive", "City Lights", "", 90000), 44000, 1000)
    private val sound = Meter(FloatArray(32) { (0.1 + 0.86 * abs(sin(it * 0.6) * cos(it * 0.2))).toFloat() },
        0.8f, 1f, FloatArray(128) { (sin(it * 0.3) * cos(it * 0.05) * 0.98).toFloat() })

    @Test fun renderAll() {
        val preview = BufferedImage(128*4, 44*6*4, BufferedImage.TYPE_INT_RGB)
        val renderer = Canvas()
        val modes = Mode.entries.filter { it != Mode.OFF }
        val distinct = mutableSetOf<Int>()
        modes.forEachIndexed { index, mode ->
            val pixels = renderer.draw(mode, 1000, sound, Lines("Under a violet", "sky tonight"), sample)
            distinct.add(pixels.contentHashCode())
            assertEquals(640, pixels.size)
            assertTrue(pixels.any { it != 0 })
            for ((name, bytes) in Canvas.frames(pixels)) {
                assertEquals(16 * name.substringAfterLast("x").toInt(), bytes.size)
                assertTrue(bytes.all { it in 0..255 })
            }
            for (y in 0 until 160) for (x in 0 until 512) {
                val mask = 128 shr ((x/4) % 8)
                val on = pixels[(y/4)*16 + x/32] and mask != 0
                preview.setRGB(x, index*176+y, if (on) 0xffffff else 0x101525)
            }
        }
        assertEquals(6, distinct.size)
        ImageIO.write(preview, "png", File("build/visual-preview.png"))
    }
    @Test fun pauseFreezesRecord() {
        val canvas = Canvas()
        fun draw(t: Long, paused: Boolean) =
            canvas.draw(Mode.VINYL, t, sound, null, sample.copy(paused = paused))
        assertContentEquals(draw(1000, true), draw(1200, true))
        assertFalse(draw(1400, false).contentEquals(draw(1600, false)))
    }
    @Test fun malformedPacketsAndSilence() {
        assertFailsWith<IllegalArgumentException> { Meter.decode(ByteArray(5)) }
        val b = ByteArray(162)
        b[32] = -1
        val frame = Meter.decode(b)
        assertEquals(1f, frame.bass)
        assertEquals(0f, frame.level)
        assertEquals(128, frame.wave.size)
    }
}
