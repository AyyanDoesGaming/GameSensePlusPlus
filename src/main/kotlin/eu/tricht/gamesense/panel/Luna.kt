package eu.tricht.gamesense.panel

import java.awt.*
import java.awt.image.BufferedImage
import javax.swing.*
import javax.swing.plaf.basic.BasicButtonUI
import kotlin.math.*

internal val ink = Color(0x142443)
internal val blue = Color(0x134694)
internal val paper = Color(0xfcfcf8)
internal fun font(size: Int = 13, bold: Boolean = false) = Font("Tahoma", if (bold) Font.BOLD else Font.PLAIN, size)
internal fun Graphics2D.smooth() {
    setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
}

internal fun Graphics2D.fade(y: Int, h: Int, from: Int, to: Int) {
    paint = GradientPaint(0f, y.toFloat(), Color(from), 0f, (y+h).toFloat(), Color(to))
}
internal fun Graphics2D.lamp(x: Int, y: Int, active: Boolean) {
    color = Color(if (active) 0x257040 else 0x828ea2)
    fillOval(x,y,10,10)
    fade(y,9, if (active) 0xb4ff6e else 0xf7faff, if (active) 0x08af3f else 0x8490a0)
    fillOval(x+1,y+1,8,8)
    color = Color.WHITE
    fillOval(x+3,y+2,3,2)
}

internal open class Surface : JPanel(null) {
    init { isOpaque = false }
    override fun paintComponent(graphics: Graphics) {
        val g = graphics.create() as Graphics2D
        g.smooth()
        draw(g)
        g.dispose()
    }
    open fun draw(g: Graphics2D) {}
}

internal fun <T: Component> Container.place(c: T, x: Int, y: Int, w: Int, h: Int): T {
    c.setBounds(x,y,w,h)
    add(c)
    return c
}
internal fun label(s: String, size: Int = 13, bold: Boolean = false, fg: Color = ink) =
    JLabel(s).apply {
        font = font(size,bold)
        foreground = fg
        putClientProperty("html.disable", true)
    }

internal open class SkinButton(text: String, action: () -> Unit) : JButton(text) {
    init {
        setUI(BasicButtonUI())
        isContentAreaFilled = false
        isOpaque = false
        isBorderPainted = false
        isRolloverEnabled = true
        isFocusPainted = false
        margin = Insets(0,0,0,0)
        font = font()
        foreground = ink
        addActionListener { action() }
    }
    final override fun paintComponent(graphics: Graphics) {
        val g = graphics.create() as Graphics2D
        g.smooth()
        draw(g)
        if (hasFocus()) {
            g.color = Color(0x29406c)
            g.stroke = BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, floatArrayOf(1f, 2f), 0f)
            g.drawRect(4,4,width-9,height-9)
        }
        g.dispose()
    }
    open fun draw(g: Graphics2D) = with(g) {
        color = Color(0x123966)
        fillRoundRect(0,0,width,height,7,7)
        fade(0,height, if (model.isRollover) 0xffcf68 else 0xffffff, if (model.isRollover) 0xe99511 else 0xc0bdb4)
        fillRoundRect(1,1,width-2,height-2,6,6)
        fade(3,height-6, if (model.isPressed) 0xc9c5bd else 0xffffff, 0xece9d8)
        fillRoundRect(3,3,width-6,height-6,4,4)
        color = foreground
        font = this@SkinButton.font
        drawString(text,(width-fontMetrics.stringWidth(text))/2,height/2+5 + if (model.isPressed) 1 else 0)
    }
}

internal class CaptionButton(val close: Boolean, action: () -> Unit) :
    SkinButton(if (close) "Close to tray" else "Minimize", action) {
    init { toolTipText = text }
    override fun draw(g: Graphics2D) = with(g) {
        color = Color.WHITE
        fillRoundRect(0,0,width,height,7,7)
        fade(1,20, if(close) 0xffab89 else 0x9abbff, if(close) 0xc42b05 else 0x1043c4)
        fillRoundRect(1,1,width-2,height-2,6,6)
        fade(1,18, if(close) 0xf78865 else 0x689aff, if(close) 0xe24520 else 0x265cdc)
        fillRoundRect(3,3,width-6,height-6,4,4)
        if (model.isRollover) {
            color = Color(255,255,255,55)
            fillRoundRect(2,2,width-4,height-4,5,5)
        }
        color = Color.WHITE
        stroke = BasicStroke(2.5f)
        if (close) { drawLine(6,6,16,16); drawLine(16,6,6,16) }
        else fillRect(5,15,10,3)
    }
}

internal class Check(text: String, key: String) : JCheckBox(text) {
    init {
        isOpaque = false
        isBorderPainted = false
        margin = Insets(0,0,0,0)
        font = font()
        foreground = ink
        iconTextGap = 7
        val check = object : Icon {
            override fun getIconHeight() = 15
            override fun getIconWidth() = 15
            override fun paintIcon(c: Component, graphics: Graphics, x: Int, y: Int) {
                val g = graphics.create() as Graphics2D
                g.translate(x,y)
                g.color = Color(if (isEnabled) 0x31577a else 0x9aa3aa)
                g.drawRect(0,0,14,14)
                g.fade(0,10, if (model.isRollover) 0xffdb86 else 0xc9d4df,0xffffff)
                g.fillRect(1,1,13,13)
                if (isSelected) {
                    g.smooth()
                    g.color = Color(if (isEnabled) 0x129329 else 0x818b93)
                    g.stroke = BasicStroke(2.6f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER)
                    g.drawPolyline(intArrayOf(3,6,11), intArrayOf(7,10,4), 3)
                }
                g.dispose()
            }
        }
        icon = check
        selectedIcon = check
        disabledIcon = check
        disabledSelectedIcon = check
        Settings.bind {
            isSelected = Settings.read(key)
            if (key == "autoSpectrum") isEnabled = eu.tricht.gamesense.visual.Visualizer.mode == eu.tricht.gamesense.visual.Mode.LYRICS
        }
        addActionListener { Settings.toggle(key,isSelected) }
    }
}

// Original 20 px toolbar glyphs drawn at the display's native scaling.
internal fun glyph(which: Int): BufferedImage {
    val image = BufferedImage(20,20,BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    with(g) {
        smooth()
        when (which) {
            0 -> for (i in 0..3) {
                val h = intArrayOf(8,14,10,16)[i]
                val x = 1+i*5
                color = Color(0x1f426e)
                fillRoundRect(x,18-h,4,h,2,2)
                fade(18-h,h,0xffffbb,intArrayOf(0x1cba54,0x1985ff,0xff8b28,0x36bd65)[i])
                fillRect(x+1,19-h,2,h-2)
            }
            1 -> {
                color = Color(0x324c7a)
                fillRect(8,14,4,4); fillRect(4,17,12,2)
                fillRoundRect(0,1,20,14,4,4)
                fade(2,12,0xffffff,0xa7b8c5); fillRoundRect(1,2,18,12,3,3)
                fade(3,9,0x0042c2,0x85e6ff); fillRect(3,3,14,9)
                color = Color(0x85da35); fillArc(3,9,14,6,0,180)
            }
            2 -> {
                color = Color(0x936112)
                fillRoundRect(1,4,9,10,4,4); fillRoundRect(9,1,10,10,4,4)
                fade(2,9,0xffff82,0xff9d06)
                fillRoundRect(2,5,7,8,3,3); fillRoundRect(10,2,8,8,3,3)
                color = Color(0x1a4388); stroke = BasicStroke(2f)
                drawLine(5,14,5,17); drawLine(5,17,14,17); drawLine(14,17,14,11)
            }
            5 -> {
                val star = Polygon()
                repeat(10) { i ->
                    val radius = if (i % 2 == 0) 10 else 5
                    star.addPoint(10+(radius*sin(i*PI/5)).roundToInt(),10-(radius*cos(i*PI/5)).roundToInt())
                }
                fade(1,17,0xffff99,0xff9d00); fillPolygon(star)
                color = Color(0xae6600); drawPolygon(star)
            }
            3 -> {
                color = Color(0x154fbb)
                fillOval(0,12,8,6); fillOval(10,10,8,6)
                fillRect(6,4,2,11); fillRect(16,2,2,11)
                fillPolygon(intArrayOf(6,18,18,6),intArrayOf(4,1,5,8),4)
            }
            else -> {
                fade(1,17,0x99ef5e,0x179c3a); fillOval(1,1,18,18)
                color = Color.WHITE; stroke = BasicStroke(2f)
                drawPolyline(intArrayOf(5,9,15),intArrayOf(10,14,6),3)
            }
        }
    }
    g.dispose()
    return image
}
