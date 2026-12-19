package eu.tricht.gamesense.panel

import eu.tricht.gamesense.live.Lyrics
import eu.tricht.gamesense.live.Verse
import java.awt.*
import java.awt.font.TextLayout
import java.awt.geom.RoundRectangle2D
import javax.swing.JPanel
import kotlin.math.min

/** A transparent, event-driven surface. The hosting desktop layer owns timing and input. */
internal class GlassLyrics : JPanel() {
    private data class Frame(val verse:Verse?,val footer:String,val fallback:String)
    private var frame=Frame(null,"GameSense++","Waiting for Spotify")
    private val cyan=Color(0x62faff)
    private val muted=Color(232,239,255,192)
    init {
        isOpaque=false
        background=Color(0,0,0,0)
        preferredSize=Dimension(820,215)
    }

    fun refresh(now:Long){
        val sample=Lyrics.playback(now)
        val song=sample?.track
        val verse=if(song!=null)Lyrics.verse(now) else null
        val footer=if(song==null)"GameSense++" else song.artist+"   /   "+song.title
        val message=when {
            song==null -> "Waiting for Spotify"
            verse!=null -> "•  •  •"
            sample?.paused==true -> "Paused"
            Lyrics.status=="Off" || Lyrics.status=="Track info only" -> "Enable synced lyrics"
            else -> Lyrics.status
        }
        present(if(Options.karaoke)verse else verse?.copy(word=null),footer,message)
    }

    internal fun present(verse:Verse?,footer:String,fallback:String="•  •  •"){
        val next=Frame(verse,footer,fallback)
        if(frame!=next){frame=next;repaint()}
    }

    private fun face(text:String,size:Int,bold:Boolean):Font {
        val style=if(bold)Font.BOLD else Font.PLAIN
        val font=Font("Segoe UI",style,size)
        return if(font.canDisplayUpTo(text)<0)font else Font(Font.DIALOG,style,size)
    }

    // For very long lines, keep the active word in view and mark off-screen text.
    private fun drawRow(g:Graphics2D,text:String,baseline:Float,px:Int,minPx:Int,
                        ink:Color,word:IntRange?=null,limit:Int=770):Float {
        if(text.isBlank())return 0f
        val original=face(text,px,px>=40 || px<=16)
        val frc=g.fontRenderContext
        var font=original
        var layout=TextLayout(text,font,frc)
        val available=limit.toFloat()
        if(layout.advance>available){
            val size=(px*available/layout.advance).coerceAtLeast(minPx.toFloat())
            font=original.deriveFont(size)
            layout=TextLayout(text,font,frc)
        }
        val active=word?.takeIf{!it.isEmpty() && it.first in text.indices && it.last in text.indices}
        val mark=active?.let{layout.getLogicalHighlightShape(it.first,it.last+1)}
        val center=mark?.bounds2D?.centerX?.toFloat() ?: if(layout.isLeftToRight)0f else layout.advance
        val left=(820f-available)/2f
        val right=left+available
        val overflow=layout.advance>available+1f
        val x=if(!overflow)(820f-layout.advance)/2f else (410f-center).coerceIn(right-layout.advance,left)
        val p=g.create() as Graphics2D
        try {
            if(overflow){
                val before=x<left-.5f
                val after=x+layout.advance>right+.5f
                val pad=font.size+4
                p.font=font
                p.color=ink
                if(before)p.drawString("…",left,baseline)
                if(after)p.drawString("…",right-pad,baseline)
                val start=left.toInt()+if(before)pad else 0
                val end=right.toInt()-if(after)pad else 0
                p.clipRect(start,0,end-start,215)
            }
            p.translate(x.toDouble(),baseline.toDouble())
            p.color=Color(0,0,12,90)
            for(dx in -1..1)layout.draw(p,dx.toFloat(),2f)
            p.color=Color(0,0,10,110)
            layout.draw(p,0f,1f)
            p.color=ink
            layout.draw(p,0f,0f)
            if(mark!=null){
                val b=mark.bounds2D
                val y=layout.descent+2.0
                p.color=Color(0,0,0,150)
                p.fill(RoundRectangle2D.Double(b.x-1,y-1,b.width+2,5.5,5.0,5.0))
                p.color=cyan
                p.fill(RoundRectangle2D.Double(b.x,y,b.width,3.5,3.5,3.5))
                p.clip(mark)
                layout.draw(p,0f,0f)
            }
        } finally {p.dispose()}
        return min(available,layout.advance)
    }

    override fun paintComponent(graphics:Graphics){
        val g=graphics.create() as Graphics2D
        try {
            g.smooth()
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            val fit=min(width/820.0,height/215.0)
            if(fit<=0)return
            g.translate((width-820*fit)/2,(height-215*fit)/2)
            g.scale(fit,fit)
            val v=frame.verse
            drawRow(g,v?.previous.orEmpty(),36f,23,17,muted)
            drawRow(g,v?.current?.ifBlank{frame.fallback}?:frame.fallback,99f,42,26,Color.WHITE,v?.word)
            drawRow(g,v?.next.orEmpty(),154f,23,17,muted)
            val span=drawRow(g,frame.footer,198f,16,14,Color(228,246,255,233),limit=685)
            for(dir in intArrayOf(-1,1)){
                val x=410+dir*(span.toInt()/2+16)
                g.color=Color(0,0,12,140)
                g.fillRoundRect(x-3,191,7,7,4,4)
                g.color=cyan
                g.fillRoundRect(x-2,191,5,5,3,3)
                g.color=Color(108,232,255,165)
                g.drawLine(x+dir*8,193,x+dir*33,193)
            }
        } finally {g.dispose()}
    }
}
