package eu.tricht.gamesense.panel

import eu.tricht.gamesense.visual.Preset
import eu.tricht.gamesense.visual.Visualizer
import java.awt.Color
import java.awt.Cursor
import java.awt.Graphics2D
import java.awt.image.BufferedImage
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import eu.tricht.gamesense.visual.Mode

internal class ArtworkButton(val preset: Preset, private val monitor: Monitor) :
    SkinButton(preset.label, { Settings.usePreset(preset) }) {
    private val stamp by lazy { BufferedImage(128,40,BufferedImage.TYPE_INT_RGB).apply {
        val g = createGraphics()
        preset.paint(g,17)
        g.dispose()
        for (y in 0..39) for (x in 0..127)
            setRGB(x,y,if (getRGB(x,y) and 255 > 0) preset.tint else 0x081629)
    } }

    init {
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        toolTipText = "Hover to preview. Click to show ${preset.label} on the OLEDs."
        Settings.bind { isSelected = Visualizer.artwork == preset; repaint() }
        addMouseListener(object : MouseAdapter() {
            override fun mouseEntered(e: MouseEvent) {
                if (!isSelected || Visualizer.mode != Mode.PULSE) monitor.showArtwork(preset)
            }
            override fun mouseExited(e: MouseEvent) = monitor.showArtwork(null)
        })
        addActionListener { monitor.showArtwork(null) }
    }

    override fun draw(g: Graphics2D) = with(g) {
        color = Color(when { isSelected -> 0x125dd5; model.isRollover -> 0xed9e17; else -> 0xadb7c9 })
        fillRoundRect(0,0,width,height,8,8)
        val d = if (isSelected || model.isRollover) 2 else 1
        fade(0,height,0xffffff,when { isSelected -> 0xc5dfff; model.isRollover -> 0xffebbc; else -> 0xe4e8ef })
        fillRoundRect(d,d,width-2*d,height-2*d,7,7)
        drawImage(stamp,(width-128)/2,2,null)
        font = font(13,isSelected)
        color = if (isSelected) blue else ink
        drawString(text,(width-fontMetrics.stringWidth(text))/2,height-7)
        if (isSelected) {
            color = Color(0x80fc87)
            drawPolyline(intArrayOf(13,16,23), intArrayOf(16,20,12),3)
            drawPolyline(intArrayOf(13,16,23), intArrayOf(17,21,13),3)
        }
    }
}
