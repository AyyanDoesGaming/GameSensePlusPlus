package eu.tricht.gamesense.visual

import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import kotlin.math.*

/** Exact Spotify artist credit. Keep listening history out of preference key names. */
internal object ArtistArt {
    private val rules by lazy { eu.tricht.gamesense.preferences.node("artistArt") }
    private var cachedArtist = ""
    private var cachedPreset: Preset? = null
    private var bypass = ""
    private fun key(name:String) = java.util.UUID.nameUUIDFromBytes(name.trim().lowercase().toByteArray()).toString()
    fun current() = eu.tricht.gamesense.live.Lyrics.playback(System.nanoTime()/1000000)?.track?.artist.orEmpty()

    @Synchronized fun saved(name:String):Preset? {
        if(name.isBlank())return null
        if(cachedArtist!=name){
            cachedArtist=name
            val value=rules.get(key(name),"")
            cachedPreset=Preset.entries.find { it.name==value }
            bypass=""
        }
        return cachedPreset
    }
    @Synchronized fun manuallySelected() {
        val name=current()
        saved(name)
        bypass=name
    }
    @Synchronized fun set(name:String,preset:Preset?) {
        if(name.isBlank())return
        if(preset==null) rules.remove(key(name)) else rules.put(key(name),preset.name)
        cachedArtist=""
        bypass=""
    }
    @Synchronized fun active(name:String):Preset? = saved(name)?.takeIf { bypass!=name }
}

/** A monochrome stamp centered on the 128 x 40 screen. */
sealed interface PulseArt {
    val label: String
    fun paint(g: Graphics2D, radius: Int)

    class Custom(override val label: String, private val image: BufferedImage) : PulseArt {
        override fun paint(g: Graphics2D, radius: Int) {
            val width = (2.0 * radius * image.width / image.height).roundToInt().coerceIn(1,68)
            g.drawImage(image,64-width/2,20-radius,width,2*radius,null)
        }
    }
}

enum class Preset(override val label: String, val tint: Int) : PulseArt {
    CIRCLE("Classic rings", 0x85deff),
    FOX("Kitsune", 0xffac76),
    CAT("Pixel cat", 0xffadda),
    EYE("Nova eye", 0xc4a4ff),
    HEART("Pixel heart", 0xff7aa1),
    SKULL("Skull", 0xd4fcff),
    STAR("Starburst", 0xffdb61),
    GHOST("Ghost", 0x9df5c8),
    BOLT("Lightning", 0xffe384),
    MOON("Crescent", 0xb7baff),
    AUDIO("Headphones", 0x74edff),
    ROCKET("Rocket", 0xf5b9ff),
    CROWN("Rap crown",0xffdc73),
    ICE("Iced out",0x82ebff),
    MIC("Freestyle",0xff8fa1),
    BOOM("Boombox",0xffb356),
    TAPE("Mixtape",0xad92ff),
    CAP("Snapback",0x86ffc8),
    BILLS("Cash stack",0x9aff8f),
    DECK("DJ deck",0x79d8ff),
    SUB("808 sub",0xff8684),
    GRILL("Gold grill",0xffde66),
    PAD("Beat machine",0xff96d6),
    CAR("Lowrider",0xc6a0ff);

    // Rasterize directly at every bass step. Fractional resizing of a single bitmap
    // can erase a thin eye, ear or outline on a one-bit screen.
    private val stamps by lazy { (9..18).map { stamp(it) } }

    override fun paint(g: Graphics2D, radius: Int) {
        val image = stamps[radius - 9]
        g.drawImage(image,64-image.width/2,20-image.height/2,null)
    }

    private fun stamp(r: Int): BufferedImage {
        val side = 2*r
        val image = BufferedImage(4*r,side+1, BufferedImage.TYPE_BYTE_BINARY)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF)
        g.color = Color.WHITE
        if (this == CIRCLE) {
            for (radius in intArrayOf(r,r-1,r-4)) g.drawOval(side-radius,r-radius,2*radius,2*radius)
            g.fillOval(side-3,r-3,6,6)
        } else {
            g.translate(r,0)
            g.scale(r/18.0,r/18.0)
            drawSymbol(g)
        }
        g.dispose()
        return image
    }

    private fun drawSymbol(g: Graphics2D) {
        fun poly(vararg points: Int) {
            val path = Path2D.Double()
            path.moveTo(points[0].toDouble(),points[1].toDouble())
            for (i in 2 until points.size step 2) path.lineTo(points[i].toDouble(),points[i+1].toDouble())
            path.closePath()
            g.fill(path)
        }
        fun cut(detail: () -> Unit) {
            g.color = Color.BLACK
            detail()
            g.color = Color.WHITE
        }
        fun reflect(detail: () -> Unit) {
            detail()
            val before = g.transform
            g.translate(36,0); g.scale(-1.0,1.0)
            detail()
            g.transform = before
        }
        fun glint(x: Int, y: Int, r: Int) {
            poly(x,y-r,x+2,y-2,x+r,y,x+2,y+2,x,y+r,x-2,y+2,x-r,y,x-2,y-2)
        }
        when (this) {
            CIRCLE -> error("Rings use integer radii")
            CROWN -> {
                poly(-2,7,9,16,18,1,27,16,38,7,34,27,2,27)
                g.fillRect(2,30,32,4)
                cut { reflect { g.fillRect(6,20,4,4) }; poly(18,12,22,18,18,24,14,18) }
                reflect { g.fillOval(-5,3,5,5) }
            }
            ICE -> {
                poly(-2,13,6,4,30,4,38,13,18,35)
                cut {
                    g.fillRect(-2,12,40,2)
                    reflect { poly(7,4,10,4,17,14,7,25,5,23,14,13); poly(17,5,21,5,8,14,5,12) }
                    poly(17,13,19,13,18,33)
                }
                glint(41,5,5); glint(-6,22,4)
            }
            MIC -> {
                g.fillOval(13,0,22,22)
                cut { poly(13,5,30,22,28,24,11,7); g.fillOval(22,4,6,5) }
                poly(12,14,21,23,2,36,-1,33)
                glint(1,8,6); glint(32,29,5)
            }
            BOOM -> {
                g.fillRect(5,1,26,9)
                cut { g.fillRect(8,4,20,6) }
                g.fillRoundRect(-8,8,52,26,5,5)
                cut { g.fillRect(-5,11,23,3); reflect { g.fillOval(-5,16,16,16) } }
                reflect { g.fillOval(0,21,6,6) }
                cut { for(i in 0..2) g.fillRect(23+6*i,11,4,3); g.fillRect(13,21,10,8) }
            }
            TAPE -> {
                g.fillRoundRect(-5,2,46,32,6,6)
                cut { g.fillRoundRect(-2,6,40,17,7,7); poly(4,34,7,26,29,26,32,34) }
                g.fillRoundRect(1,10,34,10,9,9)
                cut { reflect { g.fillOval(4,12,6,6) }; g.fillRect(13,14,10,2) }
                reflect { g.fillOval(10,29,3,3) }
            }
            CAP -> {
                g.fillOval(2,3,34,35)
                cut { g.fillRect(0,22,40,17); poly(12,4,10,22,7,22); glint(24,14,7) }
                poly(2,24,36,24,46,30,29,30,20,28,2,28)
                g.fillRect(16,1,6,3)
            }
            BILLS -> {
                g.fillRect(-3,4,42,19)
                cut { g.fillRect(0,7,36,13) }
                g.fillOval(12,6,12,15)
                reflect { g.fillOval(3,11,5,5) }
                for(y in 25..30 step 5) g.fillRect(-3,y,42,3)
                glint(44,8,5)
            }
            DECK -> {
                g.fillRoundRect(-4,1,44,34,5,5)
                cut { g.fillOval(-1,4,28,28); g.fillRect(30,6,6,6); poly(32,10,35,10,33,22,25,29,23,27,30,20) }
                g.fillOval(7,12,12,12)
                cut { g.fillOval(11,16,4,4) }
            }
            SUB -> {
                g.fillRoundRect(1,0,34,36,6,6)
                cut { g.fillOval(4,4,28,28) }
                g.fillOval(9,9,18,18)
                cut { g.fillOval(12,12,12,12) }
                reflect { poly(-4,6,-4,30,-8,24,-8,12) }
            }
            GRILL -> {
                poly(-6,13,10,5,18,8,26,5,42,13,33,26,18,32,3,26)
                cut { poly(-2,13,18,11,38,13,31,22,18,26,5,22) }
                reflect { for(i in 0..2) g.fillRect(1+6*i,13,4,5+i*2) }
                glint(36,5,5); glint(0,29,5)
            }
            PAD -> {
                g.fillRoundRect(-2,0,40,36,5,5)
                cut {
                    for(i in 0..3) for(j in 0..3) g.fillRect(1+i*6,6+j*7,4,5)
                    g.fillRect(27,4,8,8)
                    for(j in 0..2) g.fillRect(27,16+j*6,8,3)
                }
            }
            CAR -> {
                poly(-10,17,0,15,7,7,25,7,33,14,46,16,46,25,-10,25)
                cut { poly(4,15,9,10,15,10,15,15); poly(18,10,24,10,29,15,18,15)
                    reflect { g.fillOval(-3,19,14,14); g.fillRect(-10,18,5,3) } }
                reflect { g.fillOval(-1,21,10,10); cut { g.fillOval(2,24,4,4) } }
                glint(39,7,5)
            }
            FOX -> {
                poly(0,0,13,8,23,8,36,0,33,18,30,27,21,35,15,35,6,27,3,18)
                cut {
                    reflect {
                        poly(3,5,11,10,5,15)
                        poly(5,16,15,20,16,24,9,22)
                        poly(6,24,13,26,9,28)
                    }
                    poly(18,10,21,14,18,19,15,14)
                    poly(14,28,22,28,18,32)
                }
            }
            CAT -> {
                poly(0,2,4,2,4,5,8,5,8,8,28,8,28,5,32,5,32,2,36,2,36,28,32,28,32,32,26,32,26,34,10,34,10,32,4,32,4,28,0,28)
                cut {
                    reflect {
                        poly(3,7,9,13,3,13)
                        g.fillRect(7,17,4,6)
                        g.fillRect(0,23,5,2)
                        g.fillRect(11,25,3,3)
                        g.fillRect(14,27,4,2)
                    }
                    g.fillRect(16,24,4,3)
                }
            }
            EYE -> {
                poly(-9,18,2,9,12,5,24,5,34,9,45,18,34,27,24,31,12,31,2,27)
                cut {
                    g.fillOval(6,6,24,24)
                    reflect { poly(-4,18,6,12,4,18,6,24) }
                }
                glint(18,18,10)
                g.fillRect(16,0,4,3); g.fillRect(16,33,4,3)
            }
            HEART -> {
                for ((row,width) in intArrayOf(5,7,9,9,9,9,8,7,6,5,4,3,2,1).withIndex()) {
                    val y = 4+2*row
                    if (row < 2) reflect { g.fillRect(9-width,y,width*2,2) }
                    else g.fillRect(18-width*2,y,width*4,2)
                }
                cut { g.fillRect(6,9,6,3); g.fillRect(4,12,3,5) }
            }
            SKULL -> {
                g.fillRoundRect(1,1,34,27,20,20)
                g.fillRect(8,22,20,12)
                cut {
                    reflect { g.fillOval(5,12,10,10); g.fillRect(12,29,3,6) }
                    g.fillRect(17,29,2,6)
                    poly(18,20,22,26,14,26)
                }
            }
            STAR -> {
                val points = IntArray(20)
                for (i in 0..9) {
                    val a = PI*i/5
                    val radius = if (i%2 == 0) 19 else 9
                    points[2*i] = (18+sin(a)*radius).roundToInt()
                    points[2*i+1] = (19-cos(a)*radius).roundToInt()
                }
                poly(*points)
                cut { glint(18,18,7) }
                glint(-6,8,5); glint(42,26,5)
            }
            GHOST -> {
                g.fillOval(2,1,32,30)
                poly(2,15,34,15,34,35,26,29,18,35,10,29,2,35)
                cut { reflect { g.fillOval(9,11,6,10) } }
            }
            BOLT -> {
                poly(17,0,31,0,21,14,31,14,7,36,14,21,4,21)
                poly(-4,6,6,10,3,13)
                poly(40,30,30,26,33,23)
            }
            MOON -> {
                g.fillOval(0,0,36,36)
                cut { g.fillOval(10,-5,33,33) }
                glint(26,11,10); glint(38,22,4)
            }
            AUDIO -> {
                g.fillOval(0,0,36,36)
                cut { g.fillOval(4,4,28,28); g.fillRect(0,18,36,19) }
                reflect { g.fillRoundRect(0,16,9,17,6,6) }
                for (i in -2..2) {
                    val h = 9-3*abs(i)
                    g.fillRect(17+3*i,21-h,2,2*h)
                }
            }
            ROCKET -> {
                poly(18,0,26,10,26,26,10,26,10,10)
                reflect { poly(8,15,8,25,2,30,2,22) }
                cut { g.fillOval(13,9,10,10) }
                poly(13,28,23,28,18,36)
            }
        }
    }
}
