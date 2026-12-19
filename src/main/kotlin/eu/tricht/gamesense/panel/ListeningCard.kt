package eu.tricht.gamesense.panel

import eu.tricht.gamesense.live.Track
import java.awt.*
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage

/** Snapshot renderer. Only the selected track metadata, artwork and skin enter the image. */
internal object ListeningCard {
    fun render(song:Track,position:Long,k:Mini.Skin,album:BufferedImage?):BufferedImage {
        val image=BufferedImage(1200,630,BufferedImage.TYPE_INT_RGB)
        val g=image.createGraphics()
        val art=requireNotNull(SkinFrames.image(k))
        try {with(g){
            smooth()
            val accent=DeckType.ink(k)
            val trim=SkinStudio.trim(k)
            val mono=Font("Consolas",Font.BOLD,23)
            val night=Color(0x060613)
            color=night;fillRect(0,0,1200,630)
            drawImage(art,0,0,1200,630,null)
            paint=GradientPaint(0f,0f,Color(7,5,16,86),0f,620f,Color(7,5,16,243))
            fillRect(0,0,1200,630)
            color=Color(0,0,0,35)
            for(y in 0..630 step 5)drawLine(0,y,1200,y)
            color=Color(9,7,23,201)
            fillRoundRect(36,36,1128,558,34,34)
            stroke=BasicStroke(2f)
            color=trim;drawRoundRect(36,36,1128,558,34,34)
            color=accent
            fillRoundRect(67,61,43,43,10,10)
            color=night
            for(i in 0..3){ val h=intArrayOf(12,24,17,28)[i];fillRect(76+i*7,83-h/2,4,h) }
            font=Font("Bahnschrift",Font.BOLD,31)
            color=Color.WHITE;drawString("GameSense++",126,94)
            font=mono;color=accent
            val name=k.title.uppercase()
            drawString(name,1129-fontMetrics.stringWidth(name),90)
            color=Color(255,255,255,70);drawLine(68,126,1132,126)
            val prior=clip
            val frame=RoundRectangle2D.Double(70.0,158.0,398.0,398.0,20.0,20.0)
            clip(frame)
            if(album!=null){
                setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                drawImage(album,70,158,398,398,null)
            }else drawImage(art,-207,158,954,398,null)
            clip=prior;color=trim;draw(frame)
            font=mono;color=accent;drawString("N O W   P L A Y I N G",523,202)
            fun fit(text:String,px:Int,baseline:Int,color:Color,bold:Boolean){
                var size=px
                font=DeckType.text(k,size,text,bold)
                while(size>25 && fontMetrics.stringWidth(text)>607)font=font.deriveFont((--size).toFloat())
                var line=text
                if(fontMetrics.stringWidth(line)>607){
                    var end=line.length
                    while(end>0 && fontMetrics.stringWidth(line.substring(0,end)+"…")>607)end=line.offsetByCodePoints(end,-1)
                    line=line.substring(0,end)+"…"
                }
                this.color=color
                drawString(line,520,baseline)
            }
            fit(song.title,74,303,Color.WHITE,true)
            fit(song.artist,43,373,accent,true)
            if(song.album.isNotBlank())fit(song.album,30,428,Color(0xe1ddee),false)
            val length=song.lengthMs.coerceAtLeast(1)
            val now=position.coerceIn(0,length)
            val filled=(602.0*now/length).toInt()
            color=Color(255,255,255,60);fillRoundRect(524,489,602,10,10,10)
            color=accent;fillRoundRect(524,489,filled,10,10,10)
            color=Color.WHITE;fillOval(514+filled,484,20,20)
            font=mono;drawString(mediaTime(now),524,541)
            val end=mediaTime(length)
            drawString(end,1126-fontMetrics.stringWidth(end),541)
        }} finally {g.dispose()}
        return image
    }
}
