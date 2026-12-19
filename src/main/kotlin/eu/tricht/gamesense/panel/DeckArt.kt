package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import eu.tricht.gamesense.live.Verse
import java.awt.*
import java.awt.font.FontRenderContext
import java.awt.font.TextLayout
import java.awt.image.BufferedImage
import java.awt.geom.Path2D
import javax.swing.*
import kotlin.math.*

internal object DeckArt {
    fun discord(g:Graphics2D,k:Skin)=with(g) {
        fade(3,27,k.mid,k.base)
        fillRoundRect(4,3,68,27,6,6)
        color=Color.WHITE
        val pad=Path2D.Float().apply{
            moveTo(11f,23f);quadTo(11f,14f,16f,8f);lineTo(23f,6f);lineTo(24f,9f)
            lineTo(33f,9f);lineTo(34f,6f);lineTo(41f,8f);quadTo(46f,14f,46f,23f)
            lineTo(38f,27f);lineTo(35f,23f);quadTo(28f,25f,22f,23f);lineTo(19f,27f);closePath()
        }
        fill(pad)
        color=Color(k.base);fillOval(20,14,5,6);fillOval(32,14,5,6)
        val old=transform
        translate(58,17)
        for(i in 0..7) {color=Color(0xf1f5ff);fillRect(-2,-10,4,5);rotate(PI/4)}
        fillOval(-8,-8,16,16);color=Color(k.base);fillOval(-4,-4,8,8)
        transform=old
    }
    fun badges(g:Graphics2D,x:Int,y:Int,mic:Boolean,deaf:Boolean)=with(g){
        val pen=stroke
        color=Color(0xff514e);stroke=BasicStroke(2f)
        if(mic){
            fillRoundRect(x+4,y,5,8,4,4)
            drawArc(x+1,y+1,10,10,180,180)
            drawLine(x+6,y+11,x+6,y+14)
            drawLine(x,y+13,x+13,y)
        }
        if(deaf){
            val a=if(mic)x+21 else x
            drawArc(a,y+1,12,12,0,180)
            fillRoundRect(a-1,y+6,5,7,2,2);fillRoundRect(a+9,y+6,5,7,2,2)
            drawLine(a,y+13,a+13,y)
        }
        stroke=pen
    }
    fun cover(g:Graphics2D,k:Skin,now:Long,x:Int,y:Int,animated:Boolean=SkinStudio.motion(k)){
        if(!g.hitClip(x,y,187,78))return
        val a=g.create(x,y,187,78) as Graphics2D
        try {
        val style=SkinStudio.style(k)
        val frame=style.art?:SkinFrames.image(k)
        if(frame==null){
            a.fade(0,78,k.mid,k.base)
            a.fillRect(0,0,187,78)
            return
        }
        a.drawImage(frame,0,0,null)
        if(!animated)return
        val time=SkinStudio.time(k,now)
        if(style.layer!="Original"){
            SkinEffects.layer(a,time,style.layer,DeckType.ink(k))
            return
        }
        if(k.y<0){Scenes.paint(a,k,time,animated);return}
        if(k.y==0) {
            ExtraArt.paint(a,k,time,animated)
            return
        }
        with(a){
            val t=time/1000.0
            when(k){
                Skin.NIGHT -> {
                    val brake=(100+65*sin(t*2.1)).toInt()
                    color=Color(255,24,90,brake/2)
                    fillOval(31,63,15,8);fillOval(60,63,16,8)
                    color=Color(255,142,160,brake)
                    fillRect(36,66,6,2);fillRect(65,66,6,2)
                    color=Color(255,80,192,(40+25*sin(t*3)).toInt())
                    fillRoundRect(11,27,28,20,4,4)
                    color=Color(140,197,255,83)
                    for(i in 0..27) {
                        val u=((i*37+t*(18+i%5*7))%210).toInt()
                        val v=((i*19+t*(76+i%5*21))%92).toInt()
                        drawLine(190-u,v,187-u,v+7)
                    }
                    for(i in 0..3) {
                        val u=((i*71-t*148)%280+280).toInt()%280
                        if(u>104) {
                            color=Color(243,79,225,124);fillRect(u,63+i*4,16,1)
                        }
                    }
                }
                Skin.SAKURA -> for(i in 0..13){
                    val v=(i*33+t*(11+i%5*4))%92
                    val u=(i*43+sin(t*1.5+i)*9+v*.38+195)%195
                    if(u in 107.0..145.0 && v in 22.0..66.0)continue
                    val tx=transform;translate(u,v-6);rotate(t+i*2.5)
                    scale(.72+.28*sin(t*3+i),.7+i%3*.17)
                    color=Color(255,155,199,206);fillOval(-2,-3,4,7)
                    color=Color(255,232,243,226);fillOval(-2,-2,3,4);transform=tx
                }
                Skin.LUNA -> {
                    color=Color(255,255,255,80)
                    for(i in 0..3){
                        val u=((t*(5+i*2)+i*71)%240).toInt()-46
                        val v=7+i*8
                        fillOval(u,v,35,6);fillOval(u+7,v-4,16,10);fillOval(u+19,v-2,10,7)
                    }
                    color=Color(25,59,108,165)
                    for(i in 0..2){
                        val u=(t*13%230).toInt()-6-i*10
                        val v=21+(3*sin(t*1.4+i)).toInt()+i*4
                        val wing=(2*sin(t*5+i)).toInt()-1
                        drawLine(u-3,v+wing,u,v);drawLine(u,v,u+3,v+wing)
                    }
                }
                else -> Unit
            }
        }
        } finally {a.dispose()}
    }
    fun coverWidth(k:Skin)=when(k){
        Skin.SEA,Skin.AERO,Skin.HOLO,Skin.MATCHA,Skin.CRYSTAL->198
        Skin.CHROME,Skin.NIGHT->196
        else->190
    }

    // Only the faceplate, unanimated cover and palette. Never construct a player for a tile.
    fun thumbnail(k:Skin,chrome:Chrome,cover:BufferedImage):BufferedImage {
        val tile=BufferedImage(398,159,BufferedImage.TYPE_INT_RGB)
        val g=tile.createGraphics()
        try {
            with(g){
                smooth()
                setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                scale(398.0/548,159.0/219)
                drawImage(chrome.plate,0,0,null)
                drawImage(SkinStudio.style(k).art?:cover,17,38,coverWidth(k),81,null)
                SkinStudio.border(this,k)
                drawImage(chrome.thumb,212,128,16,24,null)
                val accent=DeckType.ink(k)
                color=accent
                font=DeckType.text(k,17,k.title)
                while(font.size>11 && fontMetrics.stringWidth(k.title)>296)font=font.deriveFont(font.size-1f)
                drawString(k.title,373-fontMetrics.stringWidth(k.title)/2,68)
                for(i in 0..31){
                    val n=(4+2*sin(i*.6)+2*cos(i*1.7)).roundToInt()
                    for(j in 0..n){
                        color=if(j>=5 && k==Skin.TOKYO)Color(k.lcd) else accent
                        fillRect(222+9*i+i/2,107-j*4,8,3)
                    }
                }
                val colors=intArrayOf(k.base,k.mid,SkinStudio.trim(k).rgb,k.lcd,accent.rgb)
                colors.forEachIndexed { i,rgb ->
                    val x=82+i*77
                    color=Color(rgb);fillRoundRect(x,179,72,14,6,6)
                    color=Color(255,255,255,90);drawRoundRect(x,179,72,14,6,6)
                }
            }
        } finally {g.dispose()}
        return tile
    }
    fun gallery(owner:Component,current:Skin,choose:(Skin)->Unit) {
        val dialog=JDialog(SwingUtilities.getWindowAncestor(owner),"GameSense++  /  Choose a skin",Dialog.ModalityType.APPLICATION_MODAL)
        val area=GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
        val list=JPanel(GridLayout(0,if(area.width>=880)2 else 1,6,5)).apply{background=Color(0x161427);border=BorderFactory.createEmptyBorder(7,7,7,7)}
        for(k in Skin.entries){
            list.add(object:SkinButton(k.title,{choose(k);dialog.dispose()}){
                private var preview:BufferedImage?=null
                private var requested=false
                init{preferredSize=Dimension(402,163)}
                override fun draw(g:Graphics2D)=with(g){
                    if(!requested){
                        requested=true
                        SkinFrames.ready(k){ ok ->
                            if(ok && dialog.isShowing){
                                preview=thumbnail(k,checkNotNull(SkinFrames.chrome(k)),checkNotNull(SkinFrames.image(k)))
                                repaint()
                            }
                        }
                    }
                    val tile=preview
                    if(tile!=null)drawImage(tile,2,2,null) else {
                        color=Color(k.base);fillRect(2,2,width-4,height-4)
                        color=Color.WHITE;drawString(k.title,22,height/2)
                    }
                    if(current==k || model.isRollover){
                        color=if(model.isRollover)Color.WHITE else Color(k.trim)
                        stroke=BasicStroke(2f);drawRoundRect(2,2,width-5,height-5,9,9)
                    }
                }
            })
        }
        dialog.contentPane=if(list.preferredSize.height>area.height-70) JScrollPane(list).apply {
            verticalScrollBar.unitIncrement=48
            preferredSize=Dimension(minOf(area.width-20,list.preferredSize.width+22),area.height-80)
        } else list
        dialog.defaultCloseOperation=JDialog.DISPOSE_ON_CLOSE
        dialog.rootPane.registerKeyboardAction({dialog.dispose()},KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW)
        dialog.pack();dialog.setLocationRelativeTo(owner)
        try {dialog.isVisible=true} finally {dialog.dispose()}
    }
    private data class Line(val text:String,val font:Font,val context:FontRenderContext)
    // The active word changes more often than the line. Keep its shaping between frames.
    private var activeLayout:Pair<Line,TextLayout>?=null
    private fun layout(line:Line):TextLayout {
        activeLayout?.let { if(it.first==line)return it.second }
        return TextLayout(line.text,line.font,line.context).also { activeLayout=line to it }
    }
    fun lyrics(g:Graphics2D,k:Skin,height:Int,v:Verse?,status:String)=with(g) {
        val h=height-229
        val y=220
        val cy=y+h/2+8
        val accent=DeckType.ink(k)
        val muted=DeckType.muted(k)
        val frame=SkinStudio.trim(k)
        color=Color(0x070610);fillRect(0,y-1,548,h+10)
        fade(y,h,k.mid,0x111121);fillRoundRect(3,y,542,h+4,12,12)
        color=Color(0x080812);fillRoundRect(7,y+1,534,h,9,9)
        val glass=create(10,y+25,528,h-27) as Graphics2D
        try {
            (SkinStudio.style(k).art?:SkinFrames.image(k))?.let { picture ->
                glass.composite=AlphaComposite.SrcOver.derive(.21f)
                glass.drawImage(picture,0,0,528,h-27,null)
            }
            glass.composite=AlphaComposite.SrcOver
            glass.paint=GradientPaint(0f,0f,Color(5,4,15,16),264f,0f,Color(5,4,15,200),true)
            glass.fillRect(0,0,528,h-27)
        } finally {glass.dispose()}
        color=frame;drawRoundRect(7,y+1,534,h,9,9)
        color=Color(255,255,255,9)
        for(j in y+3 until height-12 step 4)drawLine(11,j,535,j)
        val heading=if(Options.karaoke)"KARAOKE" else "LYRICS"
        val timing=when{v==null->"SPOTIFY";!Options.karaoke->"LINE SYNC";v.precise->"WORD SYNC";else->"ESTIMATED WORDS"}
        color=accent
        font=DeckType.text(k,12,heading)
        for(i in 0..4){
            val bar=if(i==2)13 else if(i%2==1)9 else 5
            fillRoundRect(21+i*4,y+13-bar/2,2,bar,2,2)
        }
        drawString(heading,47,y+18)
        font=DeckType.text(k,12,timing)
        while(font.size>9 && fontMetrics.stringWidth(timing)>154)font=font.deriveFont(font.size-1f)
        drawString(timing,525-fontMetrics.stringWidth(timing),y+18)
        color=frame;drawLine(16,y+24,531,y+24)
        for(x in intArrayOf(16,531)){
            color=frame
            fillPolygon(intArrayOf(x-5,x,x+5,x),intArrayOf(cy,cy-7,cy,cy+7),4)
            color=Color(k.base);fillOval(x-2,cy-3,5,7)
            color=accent;fillOval(x-1,cy-2,3,4)
        }
        fun row(text:String,at:Int,size:Int,active:Boolean=false){
            if(text.isEmpty())return
            font=DeckType.text(k,size,text)
            var sz=font.size
            while(sz>13 && fontMetrics.stringWidth(text)>498)font=font.deriveFont((--sz).toFloat())
            val m=fontMetrics
            val w=m.stringWidth(text)
            val range=v?.word?.takeIf { active && Options.karaoke && !it.isEmpty() &&
                it.first in text.indices && it.last in text.indices }
            // Shape the complete line once so the highlight tracks real glyph positions,
            // including proportional fonts, joined letters and right-to-left lyrics.
            val shaped=range?.let { layout(Line(text,font,fontRenderContext)) }
            val highlight=if(range!=null && shaped!=null)
                shaped.getLogicalHighlightShape(range.first,range.last+1).bounds else null
            val x=if(w<=498)(548-w)/2 else (274-(highlight?.centerX?.roundToInt()?:0)).coerceIn(522-w,24)
            val old=clip;clipRect(20,y+25,508,h-26)
            color=when{!active->muted;!Options.karaoke->accent;else->Color.WHITE}
            if(shaped!=null && highlight!=null){
                shaped.draw(this,x.toFloat(),at.toFloat())
                color=accent
                val left=x+highlight.x
                fillRoundRect(left-2,at-m.ascent,highlight.width+4,m.height,5,5)
                clipRect(left-2,at-m.ascent,highlight.width+4,m.height)
                color=Color(0x080812)
                shaped.draw(this,x.toFloat(),at.toFloat())
            } else {
                drawString(text,x,at)
            }
            clip=old
        }
        val gap=(h-26)/3
        row(v?.previous.orEmpty(),cy-gap+5,16)
        row(v?.current?.ifBlank{"•  •  •"}?:status,cy+8,minOf(29,gap-6),true)
        row(v?.next.orEmpty(),cy+gap+5,16)
        color=frame;for(i in 0..2)drawLine(259,height-6+i*2,289,height-6+i*2)
    }
}
