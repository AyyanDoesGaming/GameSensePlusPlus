package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import java.awt.*

internal object PlayerKeys {
    fun type(g:Graphics2D,k:Skin,text:String,width:Int):Font {
        for(size in 14 downTo 12){
            val face=DeckType.font(k,size)
            if(g.getFontMetrics(face).stringWidth(text)<=width-10)return face
        }
        return font(12,true)
    }

    fun draw(g:Graphics2D,k:Skin,text:String,w:Int,h:Int,pressed:Boolean,hover:Boolean,selected:Boolean)=with(g){
        val metal=k==Skin.VAMPIRE || k==Skin.GOTHIC || k==Skin.CHROME || k==Skin.CRYSTAL
        val ivory=k==Skin.TERMINAL || k==Skin.BOOMBOX || k==Skin.MATCHA || k==Skin.SAKURA || k==Skin.COZY
        val accent=DeckType.ink(k)
        val rim=when{
            hover->Color.WHITE
            selected->accent
            SkinStudio.style(k).trim!=null->SkinStudio.trim(k)
            metal->Color(0xe9ddfb)
            ivory->Color(0xffedd1)
            else->Color(k.trim)
        }
        val edge=when{
            k==Skin.VAMPIRE->0x51465d
            k==Skin.TERMINAL || k==Skin.BOOMBOX ->0x674430
            else->k.mid
        }
        val r=if(metal || ivory)6 else 10
        color=Color(0x080715);fillRoundRect(0,0,w,h,r,r)
        fade(1,h-2,rim.rgb,edge);fillRoundRect(1,1,w-2,h-2,r,r)
        val pale=ivory || selected
        val hi=if(selected)0xffffff else if(ivory)0xfff8e2 else if(metal)0x514968 else 0x213966
        val lo=if(selected)accent.rgb else if(ivory)when(k){
            Skin.SAKURA->0xffb3d6
            Skin.MATCHA->0xc6dc96
            Skin.COZY->0xffc28d
            else->0xd2ac82
        } else 0x0a0917
        fade(2,h-4,if(pressed)lo else hi,if(pressed)hi else lo)
        fillRoundRect(2,2,w-4,h-4,r-2,r-2)
        color=Color(255,255,255,if(metal)140 else 70)
        if(h>=25)drawLine(5,3,w-6,3)
        color=if(pale)Color(54,25,12,90) else Color(accent.red,accent.green,accent.blue,160)
        if(h>=25)drawLine(6,h-4,w-7,h-4)
        font=type(this,k,text,w)
        val x=(w-fontMetrics.stringWidth(text))/2
        val y=(h+fontMetrics.ascent-fontMetrics.descent)/2+if(pressed)1 else 0
        color=if(pale)Color(255,255,255,155) else Color.BLACK
        drawString(text,x,y+1)
        color=if(pale)Color(0x241620) else if(metal)Color(0xfff5ff) else Color.WHITE
        drawString(text,x,y)
    }
}
