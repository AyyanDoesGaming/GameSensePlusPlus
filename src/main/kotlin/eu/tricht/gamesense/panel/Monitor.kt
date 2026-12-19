package eu.tricht.gamesense.panel

import eu.tricht.gamesense.visual.Canvas
import eu.tricht.gamesense.visual.Mode
import eu.tricht.gamesense.visual.Meter
import eu.tricht.gamesense.visual.OutputMeter
import eu.tricht.gamesense.visual.Visualizer
import eu.tricht.gamesense.visual.Preset
import eu.tricht.gamesense.live.Lines
import eu.tricht.gamesense.live.Track
import eu.tricht.gamesense.live.Sample
import java.awt.*
import java.awt.image.BufferedImage
import kotlin.math.*

internal fun nowMs() = System.nanoTime() / 1000000

private fun pixels(raw: IntArray, tint: Int): BufferedImage {
    val image = BufferedImage(128,40,BufferedImage.TYPE_INT_RGB)
    for (y in 0..39) for (x in 0..127) {
        val lit = raw[16*y+x/8] and (128 shr (x % 8)) != 0
        image.setRGB(x,y, if (lit) tint else 0x081629)
    }
    return image
}

internal class Monitor : Surface() {
    private val previewCanvas = Canvas()
    private var hover: Preview? = null
    internal val displayed get() = hover ?: Preview.current
    fun showArtwork(preset: Preset?) {
        hover = preset?.let { Preview("Preview - " + it.label, previewCanvas.still(it)) }
        repaint()
    }
    private var last: Preview? = null
    private var lcd: BufferedImage? = null
    private val icon = glyph(1)
    override fun draw(g: Graphics2D) = with(g) {
        val frame = displayed
        if (last !== frame) {
            lcd = frame.pixels?.let { pixels(it, 0xe3fbff) }
            last = frame
        }
        color = Color(0x7b899f)
        fillRoundRect(0,0,width,height,12,12)
        fade(0,height,0xffffff,0xaab8cf)
        fillRoundRect(1,1,width-2,height-2,11,11)
        fade(2,height-8,0xf6f9ff,0xc7d3e8)
        fillRoundRect(3,3,width-6,height-7,10,10)
        fade(5,138,0x647088,0xffffff)
        fillRoundRect(9,8,400,134,10,10)
        color = Color(0x34425d); fillRoundRect(10,9,398,130,9,9)
        color = Color(0x081629); fillRoundRect(13,12,392,124,6,6)
        if (lcd != null) {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
            drawImage(lcd,17,14,384,120,null)
        } else {
            clipRect(17,14,384,120)
            color = Color(0xd9f9ff)
            for ((i,line) in listOf(frame.top,frame.bottom).withIndex()) {
                var size = 30
                do { font = Font("Consolas",Font.BOLD,size--) } while (fontMetrics.stringWidth(line) > 370 && size > 14)
                drawString(line,209 - fontMetrics.stringWidth(line)/2,if(frame.bottom.isEmpty()) 84 else 64+43*i)
            }
            clip = null
        }
        drawImage(icon,425,15,null)
        color = blue; font = font(14,true); drawString("OLED preview",451,30)
        font = font(12)
        color = ink
        val short = frame.label.take(25)
        drawString(if (fontMetrics.stringWidth(short) > 155) short.take(17)+"..." else short,426,51)
        val meter = OutputMeter.read(nowMs())
        for ((i,level) in listOf(meter.level,meter.bass).withIndex()) {
            val y = 79 + 36*i
            font = font(11,true); color = Color(0x374964)
            drawString(if (i == 0) "OUTPUT" else "BASS",426,y-4)
            color = Color(0x334958); fillRoundRect(426,y,155,14,4,4)
            for (j in 0..20) {
                val active = j < (level*21).roundToInt()
                val high = when { j >= 19 -> 0xff8b55; j >= 15 -> 0xffe453; else -> 0x82ff61 }
                fade(y+2,10, if(active) high else 0x637583, if (!active) 0x415569 else if(j < 15) 0x21c545 else 0xf78b14)
                fillRect(431+j*7,y+3,5,8)
            }
        }
    }
}

internal class EffectButton(val effect: Mode) : SkinButton(effect.label, { Settings.select(effect) }) {
    private val sample = Meter(FloatArray(32) {
        (0.1 + 0.8 * abs(sin(it*0.62) * cos(it*0.22))).toFloat()
    }, 0.8f, 0.9f, FloatArray(128) { (sin(it*0.37) * cos(it*0.05) * 0.98).toFloat() })
    private fun renderThumb() = pixels(Canvas().draw(effect, 1000, sample, Lines("Now playing",""),
        Sample(Track("Vinyl", "Side A", "",90000),41000,1000), Visualizer.artwork), when (effect) {
        Mode.SPECTRUM -> 0x62f8cb
        Mode.WAVE -> 0x6adfff
        Mode.MIRROR -> 0xc9a3ff
        Mode.PULSE -> (Visualizer.artwork as? Preset)?.tint ?: 0xff9abf
        Mode.LYRICS -> 0xffde77
        else -> 0xc1eaff
    })

    private var thumbnail = renderThumb()
    private var shown = Visualizer.artwork
    init {
        Settings.bind {
            if (effect == Mode.PULSE && shown !== Visualizer.artwork) {
                thumbnail = renderThumb()
                shown = Visualizer.artwork
            }
            isSelected = Visualizer.mode == effect
            repaint()
        }
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
    }
    override fun draw(g: Graphics2D) = with(g) {
        val chosen = Visualizer.mode == effect
        val hover = model.isRollover
        color = Color(when { chosen -> 0x125dd5; hover -> 0xed9e17; else -> 0xadb7c9 })
        fillRoundRect(0,0,width,height,8,8)
        val inset = if (chosen || hover) 2 else 1
        fade(0,height,0xffffff,when {chosen -> 0xc5dfff; hover -> 0xffebbc; else -> 0xe4e8ef})
        fillRoundRect(inset,inset,width-inset*2,height-inset*2,6,6)
        color = Color(0x081629); fillRoundRect(7,7,width-14,54,5,5)
        drawImage(thumbnail,(width-128)/2,14,null)
        font = font(13,chosen)
        val name = if (effect == Mode.WAVE) "Waveform" else effect.label
        val left = (width-fontMetrics.stringWidth(name)-21)/2
        color = Color(0x3a5d84); fillOval(left,70,14,14)
        fade(70,13,0xc6d0e2,0xffffff); fillOval(left+1,71,12,12)
        if (chosen) { color = Color(0x1aa338); fillOval(left+4,74,6,6) }
        color = if(chosen) blue else ink; drawString(name,left+21,82)
    }
}
