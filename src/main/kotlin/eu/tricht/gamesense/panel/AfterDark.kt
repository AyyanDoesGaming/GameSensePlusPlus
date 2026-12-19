package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.visual.OutputMeter
import java.awt.*
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import javax.swing.*
import kotlin.math.*

/** Display-only effects. Subscribe to no audio source or background timer of our own. */
internal object AfterDark {
    internal data class Settings(val album:Boolean=false,val scan:Boolean=false,val glow:Boolean=false,
                                 val curve:Boolean=false,val pulse:Boolean=false,val strength:Int=100) {
        val crt get()=scan || glow || curve
    }
    private val names=listOf("albumAccent","crtLines","crtGlow","crtCurve","bassEdge")
    private val values=names.map {preferences.getBoolean(it,false)}
    @Volatile private var options=Settings(values[0],values[1],values[2],values[3],values[4],
        preferences.getInt("crtStrength",75).coerceIn(10,100))
    val pulseActive get()=options.pulse && !Options.gaming
    private const val W=314
    private const val H=70

    fun open(owner:Component?) {
        val body=JPanel(BorderLayout(8,8))
        val modes=JPanel(GridLayout(0,1,4,2))
        val choice=options
        val boxes=listOf(
            JCheckBox("Match the display to Spotify album art",choice.album),
            JCheckBox("CRT scanlines",choice.scan),
            JCheckBox("Phosphor glow",choice.glow),
            JCheckBox("Curved glass",choice.curve),
            JCheckBox("Pulse the player edges with bass",choice.pulse)
        )
        val strength=JSlider(10,100,choice.strength)
        fun picked()=Settings(boxes[0].isSelected,boxes[1].isSelected,boxes[2].isSelected,
            boxes[3].isSelected,boxes[4].isSelected,strength.value)
        val preview=object:Surface(){
            private val tube=Tube()
            init { preferredSize=Dimension(400,94) }
            override fun draw(g:Graphics2D)=with(g){
                val s=picked()
                val accent=if(s.album)Color(0xffb273) else Color(0x55ffe5)
                color=Color(0x09071e);fillRoundRect(0,0,width,height,12,12)
                if(s.pulse)edge(this,width,height,accent,.78f)
                translate((width-W)/2-216,12-43)
                tube.paint(this,s){
                    color=accent
                    font=Font("Consolas",Font.BOLD,16)
                    drawString("01:42   |   Midnight radio",231,66)
                    for(i in 0..30){
                        val rows=(6+sin(i*.62)*3+cos(i*1.7)*2).roundToInt()
                        for(j in 0..rows)fillRect(229+9*i,105-j*3,7,2)
                    }
                }
            }
        }
        for(box in boxes){
            modes.add(box)
            box.addActionListener {preview.repaint()}
        }
        modes.add(JPanel(BorderLayout()).apply{
            add(JLabel("CRT intensity"),BorderLayout.WEST)
            add(strength)
        })
        strength.addChangeListener {preview.repaint()}
        body.add(preview,BorderLayout.NORTH)
        body.add(modes)
        body.add(label("Sample preview. Gaming mode pauses CRT and bass effects."),BorderLayout.SOUTH)
        if(XPDialog.show(owner,body,"After Dark",listOf("Apply","Cancel"))==0){
            boxes.forEachIndexed { i,box->preferences.putBoolean(names[i],box.isSelected) }
            options=picked()
            preferences.putInt("crtStrength",options.strength)
            Window.getWindows().filter {it.isShowing}.forEach {it.repaint()}
        }
    }

    // Find a popular saturated hue rather than averaging a dark photograph to grey.
    internal fun albumColor(cover:BufferedImage):Color? {
        val bins=IntArray(24)
        val hsb=FloatArray(3)
        val n=min(24,min(cover.width,cover.height))
        for(y in 0 until n)for(x in 0 until n){
            val rgb=cover.getRGB(x*cover.width/n,y*cover.height/n)
            if(rgb ushr 24<128)continue
            Color.RGBtoHSB(rgb ushr 16 and 255,rgb ushr 8 and 255,rgb and 255,hsb)
            if(hsb[1]<.15f || hsb[2]<.12f)continue
            val i=(hsb[0]*24).roundToInt()%24
            bins[i]+=(hsb[1]*hsb[2]*256).toInt()
        }
        val best=bins.indices.maxBy{ bins[it]*2+bins[(it+23)%24]+bins[(it+1)%24] }
        if(bins[best]==0)return null
        return SkinStyle.readable(Color.getHSBColor(best/24f,.67f,1f))
    }

    private fun edge(g:Graphics2D,w:Int,h:Int,c:Color,level:Float) {
        if(level<.025f)return
        val p=g.create() as Graphics2D
        try {
            for(r in 3 downTo 0){
                p.stroke=BasicStroke(1.4f+r*3)
                p.color=Color(c.red,c.green,c.blue,((if(r==0)209 else 60-r*8)*level).roundToInt())
                p.drawRoundRect(3,3,w-7,h-7,18,18)
            }
        } finally {p.dispose()}
    }

    class Effects {
        private var previous:BufferedImage?=null
        private var extracted:Color?=null
        private var tint=Color.WHITE
        private var tube:Tube?=null
        private var peak=0f
        private var last=0L
        fun accent(k:Skin,cover:BufferedImage?):Color {
            val art=cover.takeIf { options.album }
            if(art!==previous){
                previous=art
                extracted=art?.let(::albumColor)
            }
            tint=extracted?:DeckType.ink(k)
            return tint
        }
        fun lcd(g:Graphics2D, draw:Graphics2D.()->Unit) {
            if(!g.hitClip(216,43,W,H))return
            val s=options
            if(!s.crt || Options.gaming){
                tube=null
                draw(g)
            } else {
                val active=tube ?: Tube().also{tube=it}
                active.paint(g,s,draw)
            }
        }
        fun beat(g:Graphics2D,now:Long){
            if(!pulseActive){peak=0f;return}
            val bass=OutputMeter.read(now).bass.coerceIn(0f,1f)
            peak=max(bass,peak-(now-last).coerceIn(0,500)*.0025f)
            last=now
            edge(g,548,219,tint,peak)
        }
    }

    /** Only the 314 x 70 LCD enters this pipeline. The inverse warp is precomputed once. */
    internal class Tube {
        private val source=BufferedImage(W,H,BufferedImage.TYPE_INT_RGB)
        private val target=BufferedImage(W,H,BufferedImage.TYPE_INT_RGB)
        private val input=(source.raster.dataBuffer as DataBufferInt).data
        private val output=(target.raster.dataBuffer as DataBufferInt).data
        private var cachedStrength=-1
        private var warp=IntArray(0)
        private fun warpFor(strength:Int):IntArray{
            if(strength==cachedStrength)return warp
            warp=IntArray(W*H){i->
                val x=i%W;val y=i/W
                val u=(2.0*x/(W-1)-1)
                val v=(2.0*y/(H-1)-1)
                val sx=x+u*v*v*.021*strength
                val sy=y+v*u*u*.020*strength
                if(sx<0 || sy<0 || sx>=W-1 || sy>=H-1)-1
                else ((sy.toInt()*W+sx.toInt()) shl 16) or
                    (((sy%1)*256).toInt() shl 8) or ((sx%1)*256).toInt()
            }
            cachedStrength=strength
            return warp
        }
        private fun mix(a:Int,b:Int,t:Int):Int {
            val rb=0xff00ff
            val gg=0x00ff00
            val f=256-t
            return ((((a and rb)*f+(b and rb)*t) ushr 8) and rb) or
                ((((a and gg)*f+(b and gg)*t) ushr 8) and gg)
        }
        private fun curved(entry:Int):Int{
            if(entry==-1)return 0x020108
            val index=entry ushr 16
            val t=entry and 255
            return mix(mix(input[index],input[index+1],t),
                mix(input[index+W],input[index+W+1],t),entry ushr 8 and 255)
        }
        fun paint(g:Graphics2D,s:Settings,draw:Graphics2D.()->Unit){
            val pen=source.createGraphics()
            try {
                pen.smooth()
                pen.color=Color(0x060611);pen.fillRect(0,0,W,H)
                pen.translate(-216,-43)
                pen.clipRect(216,43,W,H)
                pen.color=g.color
                pen.font=g.font
                draw(pen)
            } finally {pen.dispose()}
            val map=if(s.curve)warpFor(s.strength) else null
            val scan=58*s.strength/100
            val glow=256*s.strength/100
            for(i in input.indices){
                var rgb=if(map!=null)curved(map[i]) else input[i]
                if(s.glow){
                    val a=if(map==null)i else if(map[i]==-1)0 else map[i] ushr 16
                    if(a in W until input.size-W && a%W in 1 until W-1){
                        val b=((input[a-1] and 0xf8f8f8) ushr 3)+((input[a+1] and 0xf8f8f8) ushr 3)+
                            ((input[a-W] and 0xf8f8f8) ushr 3)+((input[a+W] and 0xf8f8f8) ushr 3)
                        val lit=(min(255,(rgb ushr 16 and 255)+(b ushr 16)) shl 16) or
                            (min(255,(rgb ushr 8 and 255)+(b ushr 8 and 255)) shl 8) or
                            min(255,(rgb and 255)+(b and 255))
                        rgb=mix(rgb,lit,glow)
                    }
                }
                if(s.scan && i/W%3==0)rgb=mix(rgb,0x020309,scan)
                output[i]=rgb
            }
            g.drawImage(target,216,43,null)
        }
    }
}
