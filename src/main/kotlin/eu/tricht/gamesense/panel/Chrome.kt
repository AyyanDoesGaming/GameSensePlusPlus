package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import java.awt.*
import java.awt.image.BufferedImage

/** Slice at the edges of the instruments so every faceplate has the same hit targets. */
internal class Chrome(val plate:BufferedImage,val thumb:BufferedImage,val light:Boolean) {
    private data class Sheet(val file:String, val cuts:IntArray, val knob:Int)
    companion object {
        fun make(k:Skin):Chrome {
            val donor=when(k){
                Skin.CHROME->Skin.NIGHT
                Skin.STORE->Skin.TOKYO
                Skin.SEA->Skin.AERO
                Skin.GOTHIC->Skin.VAMPIRE
                Skin.COZY->Skin.SAKURA
                Skin.BOOMBOX->Skin.TERMINAL
                else->k
            }
            val sheet=when(donor){
                Skin.TOKYO->Sheet("extra-dark",intArrayOf(54,131,297,388,464,482),607)
                Skin.VAMPIRE->Sheet("extra-dark",intArrayOf(528,612,782,879,960,985),606)
                Skin.TERMINAL->Sheet("extra-dark",intArrayOf(1029,1114,1295,1402,1488,1516),606)
                Skin.NIGHT->Sheet("decks",intArrayOf(1039,1118,1293,1387,1471,1497),621)
                Skin.SAKURA->Sheet("decks",intArrayOf(538,617,790,877,961,988),617)
                Skin.LUNA->Sheet("decks",intArrayOf(57,136,294,381,466,485),617)
                Skin.AERO->Sheet("extra-light",intArrayOf(14,85,220,293,353,373),613)
                Skin.CRYSTAL->Sheet("extra-light",intArrayOf(391,460,596,670,729,753),613)
                Skin.HOLO->Sheet("extra-light",intArrayOf(773,840,982,1055,1114,1134),613)
                Skin.MATCHA->Sheet("extra-light",intArrayOf(1153,1221,1358,1431,1500,1522),613)
                else->error("No faceplate for "+donor)
            }
            val cuts=sheet.cuts
            val src=SkinFrames.read(sheet.file,Rectangle(0,cuts[0],1024,cuts.last()-cuts[0]))
            val plate=BufferedImage(1096,438,BufferedImage.TYPE_INT_RGB)
            val g=plate.createGraphics()
            g.smooth()
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            val dy=intArrayOf(0,38,119,165,207,219)
            for(i in 0..4)g.drawImage(src,0,dy[i]*2,1096,dy[i+1]*2,0,cuts[i]-cuts[0],1024,cuts[i+1]-cuts[0],null)
            src.flush()
            val cx=sheet.knob*1096/1024
            val thumb=BufferedImage(32,48,BufferedImage.TYPE_INT_RGB)
            thumb.createGraphics().also {
                it.drawImage(plate,0,0,32,48,cx-16,256,cx+16,304,null);it.dispose()
            }
            // Use a clean stretch of the actual recessed rail underneath the moving handle.
            g.drawImage(plate,441,250,cx+27,308,698,250,766,308,null)
            g.scale(2.0,2.0)
            val light=donor==Skin.SAKURA || donor==Skin.MATCHA
            val bg=when(donor){
                Skin.SAKURA->0xffc9e3
                Skin.MATCHA->0xffefcd
                Skin.LUNA->0x062e86
                Skin.TERMINAL->0x291a18
                Skin.CRYSTAL->0x294069
                Skin.HOLO->0x503f81
                Skin.AERO->0x004a72
                else->0x090919
            }
            g.fade(165,42,bg,if(light)0xfff3dc else 0x090915)
            g.fillRect(55,165,if(donor==Skin.MATCHA)424 else 473,42)
            g.color=Color(bg)
            g.fillRect(216,164,56,2)
            g.fillRect(216,206,56,3)
            g.color=Color(0x05040c)
            g.fillRect(216,43,314,70)
            for(y in 45..112 step 3){
                g.color=Color((k.lcd and 0xffffff) or 0x09000000,true)
                g.drawLine(218,y,528,y)
            }
            Ornaments.paint(g,k)
            g.dispose()
            // Avoid scaling half a million pixels on every audio frame at desktop resolution.
            val compact=BufferedImage(548,219,BufferedImage.TYPE_INT_RGB)
            compact.createGraphics().also {
                it.drawImage(plate.getScaledInstance(548,219,Image.SCALE_AREA_AVERAGING),0,0,null)
                it.dispose()
            }
            plate.flush()
            return Chrome(compact,thumb,light)
        }
    }
}
