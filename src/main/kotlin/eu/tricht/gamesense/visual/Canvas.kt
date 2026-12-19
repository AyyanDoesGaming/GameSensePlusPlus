package eu.tricht.gamesense.visual

import eu.tricht.gamesense.live.Lines
import eu.tricht.gamesense.live.Sample
import java.awt.*
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import kotlin.math.*

enum class Mode(val label: String) {
    OFF("Off (standard display)"), SPECTRUM("Spectrum analyzer"), WAVE("Audio waveform"),
    MIRROR("Mirror visualizer"), PULSE("Bass pulse"), LYRICS("Lyrics + visualizer"), VINYL("Vinyl record")
}

data class Meter(val bars: FloatArray, val bass: Float, val level: Float, val wave: FloatArray) {
    companion object {
        val silent = Meter(FloatArray(32), 0f, 0f, FloatArray(128))
        fun decode(bytes: ByteArray): Meter {
            require(bytes.size == 162)
            fun value(i: Int) = (bytes[i].toInt() and 255) / 255f
            return Meter(FloatArray(32) { value(it) }, value(32), value(33),
                FloatArray(128) { value(34 + it) * 2f - 1f })
        }
    }
}

class Canvas {
    private val screen = BufferedImage(128, 40, BufferedImage.TYPE_BYTE_BINARY)
    private val g = screen.createGraphics().apply {
        setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF)
        setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF)
        background = Color.BLACK
        color = Color.WHITE
    }
    private val bars = FloatArray(32)
    private val peaks = FloatArray(32)
    private var pulse = 0f
    private var last = 0L
    private var disc = 0.0
    private var titleSince = 0L
    private var lastTitle = ""
    private val fonts = Array(19) { Font("Dialog", Font.BOLD, it) }

    fun draw(mode: Mode, now: Long, audio: Meter, lyric: Lines?, song: Sample?, artwork: PulseArt = Preset.CIRCLE): IntArray {
        val dt = (now - last).coerceIn(1, 180) / 1000f
        last = now
        for (i in bars.indices) {
            bars[i] = max(audio.bars[i], bars[i] - dt * 1.65f)
            peaks[i] = max(bars[i], peaks[i] - dt * 0.62f)
        }
        pulse = max(audio.bass, pulse - 2.6f * dt)
        if (song?.paused != true && (song != null || audio.level > 0)) disc = (disc + dt * 3.49) % (2 * PI)
        g.clearRect(0, 0, 128, 40)
        when (mode) {
            Mode.SPECTRUM -> spectrum(39, 37)
            Mode.WAVE -> {
                for (x in 0..127 step 5) g.fillRect(x, 20, 1, 1)
                fun y(i: Int) = (19 - 18 * audio.wave[i]).roundToInt()
                for (i in 1..127) {
                    g.drawLine(i-1, y(i-1), i, y(i))
                    g.drawLine(i-1, y(i-1)+1, i, y(i)+1)
                }
            }
            Mode.MIRROR -> for (i in 0..15) {
                val half = 1 + (max(bars[2*i], bars[2*i+1]) * 18).roundToInt()
                for (x in intArrayOf(65 + i*4, 60 - i*4)) {
                    g.fillRect(x, 20 - half, 3, 2 * half)
                    g.clearRect(x, 19, 3, 2)
                }
            }
            Mode.PULSE -> {
                val r = 9 + (9 * pulse).roundToInt()
                artwork.paint(g,r)
                for (i in 0..5) {
                    val h = 1 + (bars[i] * (15 - i*2)).roundToInt()
                    for (x in intArrayOf(23 - i*4, 102 + i*4)) g.fillRect(x, 20-h, 3, h*2)
                }
            }
            Mode.LYRICS -> {
                val lines = lyric ?: Lines(song?.track?.title ?: "Now playing", song?.track?.artist.orEmpty())
                if (lines.bottom.isBlank()) center(lines.top, 15, 17,lines.highlight)
                else {
                    center(lines.top, 7, 13,lines.highlight)
                    center(lines.bottom, 21, 13,lines.highlight?.let { (it.first-lines.top.length-1)..(it.last-lines.top.length-1) })
                }
                spectrum(40, 10)
            }
            Mode.VINYL -> vinyl(song, now)
            Mode.OFF -> Unit
        }
        return readPixels()
    }

    fun still(artwork: PulseArt): IntArray {
        g.clearRect(0, 0, 128, 40)
        artwork.paint(g,17)
        return readPixels()
    }

    fun voice(person: eu.tricht.gamesense.live.Member, caption:String): IntArray {
        g.clearRect(0,0,128,40)
        val image=person.picture
        if(image==null) {
            g.drawOval(1,3,32,32)
            g.font=fonts[17]
            g.drawString(person.name.take(1).uppercase(),11,25)
        } else {
            val thresholds=intArrayOf(44,165,205,94)
            for(y in 0..33) for(x in 0..33) {
                if((x-16)*(x-16)+(y-16)*(y-16)>282) continue
                val c=Color(image.getRGB(x*image.width/34,y*image.height/34))
                if((c.red*3+c.green*6+c.blue)/10 > thresholds[x%2+2*(y%2)])
                    g.fillRect(x+1,y+3,1,1)
            }
        }
        g.font=fonts[13]
        g.drawString(person.name.take(14),38,17)
        g.font=fonts[11]
        g.drawString(caption,38,32)
        return readPixels()
    }

    fun startup(ms: Long): IntArray {
        g.clearRect(0,0,128,40)
        val step = (ms / 55).toInt()
        g.font = fonts[13]
        g.drawString("GameSense".take(step),8,18)
        if (step >= 9) {
            for(x in listOf(94,108)) { g.fillRect(x,10,10,3); g.fillRect(x+4,6,3,11) }
        }
        g.drawRoundRect(11,25,105,10,4,4)
        for (i in 0 until minOf(17,step/2)) g.fillRect(14+i*6,28,4,5)
        return readPixels()
    }

    private fun readPixels(): IntArray {
        val raw = (screen.raster.dataBuffer as DataBufferByte).data
        return IntArray(640) { raw[it].toInt() and 255 }
    }

    private fun spectrum(base: Int, height: Int) {
        for (i in 0..31) {
            val h = max(1, (bars[i] * height).roundToInt())
            g.fillRect(i * 4, base - h, 3, h)
            if (height > 12) g.fillRect(i*4, base - (peaks[i]*height).roundToInt() - 2, 3, 1)
        }
    }

    fun transition(title:String,artist:String,age:Long):IntArray {
        g.clearRect(0,0,128,40)
        val offset=when { age<300 -> (128*(1-age/300.0).pow(3)).toInt()
            age>1250 -> -(128*((age-1250)/300.0).pow(3)).toInt()
            else -> 0 }
        g.translate(offset,0)
        center(title.take(21),10,15)
        center(artist.take(24),28,12)
        g.fillRect(0,38,(128*age/1550).toInt(),2)
        g.translate(-offset,0)
        return readPixels()
    }

    private fun center(text: String, y: Int, maxSize: Int, word:IntRange?=null) {
        var size = maxSize
        g.font = fonts[size]
        while (size > 9 && g.fontMetrics.stringWidth(text) > 124) g.font = fonts[--size]
        val metrics = g.fontMetrics
        val width = metrics.stringWidth(text)
        val tx = g.transform
        g.translate(64, y)
        if (width > 124) g.scale(124.0 / width, 1.0)
        g.drawString(text, -width/2, (metrics.ascent - metrics.descent) / 2)
        if(word!=null && word.first in text.indices){
            val x=-width/2+metrics.stringWidth(text.take(word.first))
            val w=metrics.stringWidth(text.substring(word.first,minOf(word.last+1,text.length)))
            g.setXORMode(Color.BLACK)
            g.fillRect(x,-size/2,w,size)
            g.setPaintMode()
        }
        g.transform = tx
    }

    private fun vinyl(song: Sample?, now: Long) {
        val a = (disc * 180 / PI).roundToInt()
        g.drawOval(1, 2, 35, 35)
        for (r in intArrayOf(9, 12, 15)) {
            for (offset in intArrayOf(0, 180)) g.drawArc(19-r, 20-r, 2*r, 2*r, offset-a, 74)
        }
        g.fillOval(13, 14, 12, 12)
        g.clearRect(18, 19, 3, 3)
        g.clearRect(18 + (cos(disc)*4).roundToInt(), 19 + (sin(disc)*4).roundToInt(), 2, 2)
        val title = song?.track?.title ?: "Now playing"
        if (lastTitle != title) { lastTitle = title; titleSince = now }
        g.clipRect(41, 0, 86, 40)
        fun row(s: String, y: Int, size: Int) {
            g.font = fonts[size]
            val width = g.fontMetrics.stringWidth(s)
            val shift = if (width <= 86) 0 else ((now-titleSince)/50 % (width + 42) - 26).toInt().coerceAtLeast(0)
            g.drawString(s, 41-shift, y)
            if (shift > 0) g.drawString(s, 41 + width + 16 - shift, y)
        }
        row(title, 13, 13)
        row(if (song?.paused == true) "Paused" else song?.track?.artist ?: "Windows audio", 27, 11)
        if (song != null && song.track.lengthMs > 0) {
            val elapsed = song.position + if (song.paused) 0L else now - song.at
            val progress = (elapsed * 84 / song.track.lengthMs).coerceIn(0, 84).toInt()
            g.drawLine(41, 34, 125, 34)
            g.fillRect(41, 33, progress, 3)
            g.fillRect(40+progress, 32, 3, 5)
        }
        g.clip = null
    }

    companion object {
        val heights = listOf(40, 64, 48, 52, 36)
        // The SDK expects unsigned bytes, MSB first. Scale full rows to keep
        // the same physical composition on panels of different heights.
        fun frames(raw: IntArray): Map<String, IntArray> = heights.associate { h ->
            val out = IntArray(16*h)
            for (y in 0 until h) {
                val sourceY = if (h >= 40) y - (h-40)/2 else (y*40/h)
                if (sourceY in 0..39) raw.copyInto(out, y*16, sourceY*16, sourceY*16+16)
            }
            "image-data-128x$h" to out
        }
    }
}
