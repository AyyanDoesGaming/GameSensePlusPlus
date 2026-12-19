package eu.tricht.gamesense.panel

import java.awt.*
import java.awt.image.BufferedImage

import kotlin.math.*
import eu.tricht.gamesense.panel.Mini.Skin
import eu.tricht.gamesense.live.Track

internal object Scenes {
    fun paint(g:Graphics2D,k:Skin,now:Long,moving:Boolean)=with(g){

        if(!moving)return@with
        smooth()
        val t=now/1000.0
        fun light(x:Int,y:Int,r:Int,c:Color){
            paint=RadialGradientPaint(x.toFloat(),y.toFloat(),r.toFloat(),floatArrayOf(0f,1f),arrayOf(c,Color(c.red,c.green,c.blue,0)))
            fillOval(x-r,y-r,r*2,r*2)
        }
        fun rain(width:Int) {
            color=Color(211,235,255,128)
            for(i in 0..38){
                val y=((t*(96+i%6*12)+i*29)%94).toInt()-10
                val x=(i*37+4)%width
                drawLine(x,y,x-1,y+6)
            }
        }
        when(k) {
            Skin.CHROME -> {
                val x=((t*77)%260).toInt()-45
                val tx=transform
                shear(-0.36,0.0)
                paint=GradientPaint(x.toFloat(),0f,Color(220,247,255,0),x+18f,0f,Color(225,239,255,130),true)
                fillRect(x,0,36,78)
                transform=tx
                for((i,p) in listOf(31 to 9,93 to 29,157 to 10,145 to 54,50 to 43).withIndex()){
                    val r=(8*max(0.0,sin(t*3+i*1.4)).pow(3)).toInt()
                    if(r>1){light(p.first,p.second,r*2,Color(135,229,255,230));color=Color.WHITE
                        drawLine(p.first-r,p.second,p.first+r,p.second);drawLine(p.first,p.second-r,p.first,p.second+r)}
                }
            }
            Skin.STORE -> {
                light(159,42,19,Color(255,41,79,(93+61*sin(t*3)).toInt()))
                light(172,42,21,Color(255,227,109,(84+43*cos(t*4)).toInt()))
                rain(187)
                color=Color(137,226,255,155)
                for(i in 0..8){val r=((t*11+i*3)%10).toInt();drawOval(i*43%187,62+i*9%15,r*2,r/3)}
            }
            Skin.SEA -> {
                for(i in 0..4) {
                    val dx=(sin(t*.65+i)*16).toInt()
                    color=Color(122,255,255,20)
                    fillPolygon(intArrayOf(79+i*10,85+i*10,75+i*21+dx,46+i*21+dx),intArrayOf(0,0,78,78),4)
                }
                for(i in 0..15) {
                    val x=i*53%187+(sin(t*1.9+i)*3).toInt()
                    val y=80-((t*(9+i%4*4)+i*19)%87).toInt()
                    color=Color(162,243,255,158);drawOval(x,y,2+i%4,2+i%4)
                }
                for(i in 0..3) {
                    val tx=transform
                    val dir=if(i%2==0)1 else -1
                    val u=((t*(15+i*3)+i*53)%218).toInt()-15
                    translate(if(dir==1)u else 187-u,22+11*i+(sin(i+t*2)*3).toInt())
                    scale(dir.toDouble(),1.0)
                    color=Color(255,169,47)
                    val tail=if(sin(t*9+i)>0)-10 else -8
                    fillPolygon(intArrayOf(tail,-4,tail),intArrayOf(-3,0,3),3)
                    fillOval(-6,-3,12,6);color=Color.WHITE;fillRect(-2,-3,2,6)
                    color=Color.BLACK;fillRect(3,-1,2,2);transform=tx
                }
            }
            Skin.GOTHIC -> {
                light(93,26,44,Color(240,68,166,(70+58*sin(t*1.3)).toInt()))
                for(x in intArrayOf(7,11,16,21,25,35,39,44,143,148,153,162,166,171,176,180)){
                    val y=when(minOf(x,187-x)){16->42;7,11,21,25->50;else->61}
                    val f=sin(t*12+x)+cos(t*8+x*.5)
                    light(x,y,12+(f*2).toInt(),Color(255,149,22,176))
                    color=Color(255,249,183)
                    fillOval(x-1,y-2-f.toInt(),2,4+f.toInt())
                }
            }
            Skin.COZY -> {
                val clipBefore=clip
                clipRect(0,0,69,52);rain(69);clip=clipBefore
                light(45,33,30,Color(255,182,51,(72+30*sin(t*1.8)).toInt()))
                light(174,17,23,Color(255,216,112,(60+38*cos(t*1.4)).toInt()))
                for(i in 0..8) {
                    color=Color(255,231,173,125)
                    fillOval(69+i*37%111,75-((t*4+i*19)%72).toInt(),2,2)
                }
            }
            Skin.BOOMBOX -> {
                val power=eu.tricht.gamesense.visual.OutputMeter.read(nowMs()).bass
                for(x in intArrayOf(33,77)) {
                    val r=6+(power*5+2*sin(t*9)).roundToInt()
                    color=Color(11,6,26,210);fillOval(x-r,32-r,r*2,r*2)
                    color=Color(255,181,64);drawOval(x-r,32-r,r*2,r*2)
                    fillOval(x-2,30,4,4)
                }
                val tx=transform
                translate(89,55);scale(1.0,.24);rotate(t*3.49)
                color=Color(255,209,134,190)
                for(r in 25..53 step 7)drawArc(-r,-r,2*r,2*r,25,66)
                color=Color.WHITE;fillOval(9,3,4,4)
                transform=tx
            }
            else->Unit
        }
    }
}

internal class TrackBlend {
    private var current:Track?=null
    private var last:BufferedImage?=null
    private var from:BufferedImage?=null
    private var since=0L
    fun paint(g:Graphics2D,track:Track?,image:BufferedImage?,now:Long,enabled:Boolean) {
        if(track==null)return
        if(current!=track){
            from=if(enabled && current!=null)last else null
            since=now;current=track;last=image
        }
        if(image!=null)last=image
        val old=from?:return
        val age=now-since
        if(!enabled || age>=3500){from=null;return}
        val incoming=last?:return
        val pen=g.create(12,38,187,78) as Graphics2D
        pen.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        val opacity=minOf(1f,age/240f,(3500-age)/720f).coerceIn(0f,1f)
        val mix=((age-240)/980f).coerceIn(0f,1f)
        fun layer(pic:BufferedImage,alpha:Float){
            pen.composite=AlphaComposite.SrcOver.derive(alpha)
            pen.drawImage(pic,54,0,78,78,null)
        }
        if(mix<1f)layer(old,opacity)
        layer(incoming,opacity*mix)
        pen.dispose()
    }
}

