package eu.tricht.gamesense.panel

import java.awt.*
import java.awt.geom.Path2D
import kotlin.math.*

/** Deterministic, time-based drawing. No new timers or persistent particle buffers. */
internal object SkinEffects {
    fun layer(g:Graphics2D,time:Long,layer:String,accent:Color)=with(g) {
        val t=time/1000.0
        when(layer){
            "Rain"->{
                color=Color(198,226,255,136)
                for(i in 0..44){
                    val y=((i*29+t*(87+i%7*14))%95).toInt()-10
                    val x=(i*79-y/5+191)%191
                    drawLine(x,y,x-2,y+7)
                }
            }
            "Snow"->{
                color=Color(255,255,255,184)
                for(i in 0..35){
                    val x=(i*41%187+sin(t+i)*6).toInt()
                    val y=((i*33+t*(10+i%4*6))%84).toInt()-3
                    val d=1+i%3
                    fillOval(x,y,d,d)
                }
            }
            "Stardust","Fireflies"->{
                for(i in 0..18){
                    val x=i*53%187+(6*sin(t*.7+i)).toInt()
                    val y=81-((i*27+t*(3+i%4))%85).toInt()
                    val a=(120+115*sin(t*2+i*4)).toInt()
                    color=Color(accent.red,accent.green,accent.blue,a/4)
                    fillOval(x-4,y-4,9,9)
                    color=if(layer=="Fireflies")Color(255,252,133,a) else Color(244,238,255,a)
                    if(layer=="Fireflies")fillOval(x-1,y-1,3,3)
                    else{drawLine(x-2,y,x+2,y);drawLine(x,y-3,x,y+3)}
                }
            }
            else->Unit
        }
    }

    fun halo(g:Graphics2D,x:Int,time:Long,kind:String,tint:Color) {
        val p=g.create() as Graphics2D
        try {
            with(p){
                translate(x+16,189)
                // Stay inside the voice row and clear of neighbouring labels.
                clipRect(-26,-25,49,45)
                val t=time/1000.0
                when(kind){
                    "Flames"->for(i in -4..4){
                        val dx=i*4
                        val dy=-sqrt((324-dx*dx).toDouble()).toInt()+1
                        val h=(6+3*sin(t*11+i*4)).toInt()
                        val flame=Path2D.Double().apply{
                            moveTo(dx-4.0,dy+2.0)
                            quadTo(dx+1.0,dy-2.0,dx+sin(t*7+i)*3,dy-h.toDouble())
                            quadTo(dx+4.0,dy-3.0,dx+4.0,dy+2.0)
                            closePath()
                        }
                        color=Color(255,85,19,224);fill(flame)
                        color=Color(255,223,100);fillOval(dx-2,dy-h/2,4,h)
                    }
                    "Electricity"->{
                        val arc=Path2D.Double()
                        for(i in 0..34){
                            val a=i*2*PI/35
                            val r=20+2.6*sin((time/86)*1.6+i*4.4)
                            if(i==0)arc.moveTo(r,0.0) else arc.lineTo(r*cos(a),r*sin(a))
                        }
                        arc.closePath()
                        color=Color(80,158,255,146);stroke=BasicStroke(3f);draw(arc)
                        color=Color(205,253,255);stroke=BasicStroke(1f);draw(arc)
                    }
                    "Hearts"->for(i in 0..2){
                        val u=(t*.55+i/3.0)%1
                        val dx=if(i==0)-18 else if(i==1)18 else 0
                        val dy=if(i==2)-16-u*9 else 8-u*29
                        val heart=Path2D.Double().apply{
                            moveTo(dx.toDouble(),dy+4)
                            curveTo(dx-10.0,dy-3,dx-2.0,dy-6,dx.toDouble(),dy-2)
                            curveTo(dx+2.0,dy-6,dx+10.0,dy-3,dx.toDouble(),dy+4)
                        }
                        color=Color(255,89,152,(255*sin(u*PI)).toInt().coerceIn(0,255))
                        fill(heart)
                    }
                    "Glowing wings"->{
                        for(side in 0..1){
                            for(i in 0..3){
                                val dy=-12+i*5+sin(t*5)*3
                                val wing=Path2D.Double().apply{
                                    moveTo(14.0,i*2.0)
                                    quadTo(15.0,dy+5,24.0,dy)
                                    quadTo(23.0,dy+8,14.0,i*2.0+4)
                                }
                                color=tint;fill(wing)
                                color=Color(255,255,255,195);draw(wing)
                            }
                            scale(-1.0,1.0)
                        }
                    }
                    else->Unit
                }
            }
        } finally {p.dispose()}
    }
}
