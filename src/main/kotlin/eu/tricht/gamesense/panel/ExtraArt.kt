package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import java.awt.*
import java.awt.geom.Path2D
import kotlin.math.*

internal object ExtraArt {
    // Small premade light stamps avoid painting gradients on every animation tick.
    private fun halo(rgb:Int,size:Int=32):java.awt.image.BufferedImage {
        val light=java.awt.image.BufferedImage(size,size,java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE)
        val g=light.createGraphics()
        val r=size*.5f
        g.paint=RadialGradientPaint(r,r,r,floatArrayOf(0f,.35f,1f),
            arrayOf(Color(rgb),Color(rgb or (90 shl 24),true),Color(rgb,true)))
        g.fillRect(0,0,size,size)
        g.dispose()
        return light
    }
    private val amber=halo(0xffbc46)
    private val ruby=halo(0xff163a)
    private val pink=halo(0xff39a1)
    private val ice=halo(0x99f4ff)
    private val mint=halo(0x7aff41)
    private val rain=Array(4){Color(184,217,255,40+it*17)}
    private val snow=Array(4){Color(248,254,255,105+it*45)}
    private val steamPaint=GradientPaint(0f,55f,Color(255,255,240,168),0f,31f,Color(255,255,240,0))
    private val vapor=ThreadLocal.withInitial { Path2D.Double() }
    fun paint(g: Graphics2D, skin: Skin, now: Long, animated: Boolean) {
        if(animated)g.animate(skin,now/1000.0)
    }
    private fun Graphics2D.animate(skin: Skin, t: Double) {
        fun glow(image:java.awt.image.BufferedImage,x:Int,y:Int,w:Int,h:Int,strength:Double){
            val old=composite
            composite=AlphaComposite.SrcOver.derive(strength.toFloat().coerceIn(0f,1f))
            drawImage(image,x-w/2,y-h/2,w,h,null)
            composite=old
        }
        fun steam(cx:Int,cy:Int){
            val path=vapor.get()
            paint=steamPaint
            for(i in 0..1){
                val w=sin(t*2.1+i*2.6)*3.6
                val x=cx+i*4.0
                val y=cy.toDouble()
                path.reset()
                path.moveTo(x,y)
                path.curveTo(x+w,y-6,x-w,y-12,x+w,y-22)
                draw(path)
            }
        }
        fun ripples(x:Int,y:Int,span:Int){
            for(i in 0..9){
                val u=x+i*29%span+(sin(t*1.9+i)*3).toInt()
                val v=y+i*7%13
                color=Color(218,252,255,(78+72*sin(t*3.4+i*1.8)).toInt())
                fillRect(u,v,2+i%6,1)
            }
        }
        fun sparkle(x:Int, y:Int, phase:Double) {
            val light = max(0.0,sin(phase)).pow(4)
            if(light < .09) return
            val r = 1 + (4*light).toInt()
            color = Color(255,255,248,(245*light).toInt())
            drawLine(x-r,y,x+r,y)
            drawLine(x,y-r,x,y+r)
        }
        when (skin) {
            Skin.TOKYO -> {
                for (i in 0..44) {
                    val y = ((t*(54+i%5*20)+31*i)%94).toInt()-10
                    val x = (17+i*59-y/6)%198
                    color = rain[i%4]
                    drawLine(x,y,x-1,y+4+i%5)
                }
                val neon=.35+.12*sin(3*t)+.08*cos(7*t)
                glow(pink,176,51,33,64,neon)
                glow(amber,22,52,37,57,.26+.10*sin(2*t))
                glow(ice,141,73,17,28,neon)
                sparkle(102,34,t*2)
                ripples(105,65,52)
            }
            Skin.AERO -> {
                for(i in 0..12) {
                    val y = 83-((t*(9+i%4*4)+i*37)%98).toInt()
                    val x = (i*83+6)%180+(4*sin(t*1.7+i)).toInt()
                    val d = 3+2*(i%4)
                    color = rain[3]
                    drawOval(x,y,d,d)
                    color = Color.WHITE
                    fillOval(x+1,y+1,2,2)
                }
                sparkle(38,60,t*3)
                sparkle(116,65,t*3+2)
                ripples(49,63,82)
                // Spray follows short parabolic arcs around the dolphin's tail.
                color=Color(230,255,255,184)
                for(i in 0..9){
                    val age=(t*1.3+i*.37)%1
                    val x=31+(if(i%2==0)1 else -1)*age*(12+i)
                    val y=75-4*age*(1-age)*(6+i)
                    fillOval(x.toInt(),y.toInt(),2,2)
                }
            }
            Skin.CRYSTAL -> {
                for(i in 0..45) {
                    val x = (i*79)%190+(sin(t*1.4+i)*5).toInt()
                    val y = ((t*(6+i%5*3)+23*i)%85).toInt()-4
                    color = snow[i%4]
                    fillOval(x,y,1+i%3,1+i%3)
                }
                sparkle(83,62,t*2)
                sparkle(122,68,t*2+3)
                sparkle(116,4,t*1.6+4)
                ripples(69,54,87)
                glow(ice,105,65,34,13,.22+.14*sin(t*1.9))
            }
            Skin.VAMPIRE -> {
                glow(ruby,113,21,92,73,.18+.1*sin(t*1.35))
                glow(ruby,31,20,16,27,.4+.19*sin(t*4.1))
                glow(amber,152,36,11,16,.53+.25*sin(t*5.2))
                val bat=vapor.get()
                color=Color(20,6,28)
                for(i in 0..2) {
                    val x = (t*(18+i*2)+i*29)%250-15
                    if(x<52 || x>194)continue
                    val y = 12+8*i+5*sin(t*1.8+i)
                    val wing = 4.2*sin(t*12+i)
                    bat.reset()
                    bat.moveTo(x,y+2)
                    for(side in -1..1 step 2){
                        bat.quadTo(x+side*2,y-1,x+side*4,y+1-wing*.4)
                        bat.quadTo(x+side*4,y-wing,x+side*7,y-wing)
                        bat.quadTo(x+side*3,y-3-wing*.7,x,y-1)
                        bat.lineTo(x,y+2)
                    }
                    fill(bat)
                }
                for(i in 0..2)glow(ice,90+32*i+(17*sin(.6*t+i)).toInt(),65+i*4,67,14,.14)
            }
            Skin.TERMINAL -> {
                val y = 23+((t*14)%30).toInt()
                color = Color(175,255,130,46)
                fillRect(49,y,49,2)
                glow(mint,74,37,60,43,.09+.03*sin(5*t))
                if ((t*2).toInt()%2==0) {
                    color = Color(106,255,53)
                    fillRect(61,31,5,2)
                }
                glow(amber,136,37,52,56,.26+.06*sin(2*t)+.03*sin(5*t))
                steam(115,59)
                val z=(t*5)%16
                color=Color(255,242,202,((16-z)*13).toInt())
                val zx=154+(z*.4).toInt()
                val zy=53-z.toInt()
                drawLine(zx,zy,zx+4,zy);drawLine(zx+4,zy,zx,zy+4);drawLine(zx,zy+4,zx+4,zy+4)
            }
            Skin.HOLO -> {
                val x = ((t*38)%290).toFloat()-60
                paint = GradientPaint(x,0f,Color(255,221,253,0),x+23,8f,Color(255,255,255,95))
                fillPolygon(intArrayOf(x.toInt(),x.toInt()+24,x.toInt()-4,x.toInt()-28),intArrayOf(0,0,78,78),4)
                for (i in 0..18) sparkle((i*53+7)%185,(i*31+7)%76,t*2.8+i*1.9)
                glow(pink,57,31,45,33,.22+.18*sin(t*2))
                glow(ice,91,39,38,27,.22-.18*sin(t*2))
                sparkle(71,48,t*3)
            }
            Skin.MATCHA -> {
                steam(108,54)
                glow(amber,172,12,26,39,.27+.12*sin(t*2))
                glow(amber,143,33,46,72,.16+.10*sin(t*.8))
                for(i in 0..10){
                    color = Color(255,248,171,(110+90*sin(t*2+i)).toInt())
                    fillOval(123+i*37%62,(75-(t*6+i*19)%77).toInt(),2,2)
                }
            }
            else -> Unit
        }
    }
}

