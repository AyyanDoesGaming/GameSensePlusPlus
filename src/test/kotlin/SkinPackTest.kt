import eu.tricht.gamesense.panel.Mini.Skin
import eu.tricht.gamesense.panel.SkinStyle
import eu.tricht.gamesense.panel.SkinPack
import eu.tricht.gamesense.panel.SkinEffects
import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.*

class SkinPackTest {
    @Test fun legacyAndPackRoundtrip() {
        val base=SkinStyle(Skin.NIGHT)
        val legacy=SkinPack.encode(base)
        assertEquals(base.encode(),legacy.decodeToString())
        assertEquals(base,SkinPack.decode(legacy))
        val source=BufferedImage(40,20,BufferedImage.TYPE_INT_RGB)
        val g=source.createGraphics()
        g.color=Color.ORANGE;g.fillRect(0,0,40,20);g.dispose()
        val style=base.copy(halo="Hearts",layer="Snow",art=SkinPack.prepare(source,false),overlay=SkinPack.prepare(source,true))
        val data=SkinPack.encode(style)
        assertTrue(data.size < SkinPack.limit)
        val copy=SkinPack.decode(data)
        assertEquals(base.base,copy.base)
        assertEquals("Hearts",copy.halo)
        assertEquals("Snow",copy.layer)
        val art=assertNotNull(copy.art)
        assertEquals(187,art.width);assertEquals(78,art.height)
        assertEquals(Color.ORANGE.rgb,art.getRGB(10,10))
        val trim=assertNotNull(copy.overlay)
        assertEquals(Color.ORANGE.rgb,trim.getRGB(1,1))
        assertEquals(0,trim.getRGB(412,60))
        assertEquals(0,trim.getRGB(85,133))
        assertEquals(0,trim.getRGB(87,188))
        assertContentEquals(data,SkinPack.encode(copy))
        assertFailsWith<IllegalArgumentException>{ SkinPack.decode(data.copyOf(data.size-1)) }
        assertFailsWith<IllegalArgumentException>{ SkinPack.decode(data+byteArrayOf(1)) }
        assertFailsWith<IllegalArgumentException>{ SkinPack.decode(ByteArray(SkinPack.limit+1)) }
        assertFailsWith<IllegalArgumentException>{ SkinPack.decode(data.clone().apply {this[5+(this[4].toInt() and 255)]=99}) }
    }

    @Test fun visualLayersAndSpeakingEffectsAnimate() {
        fun render(layer:String,t:Long):Int {
            val image=BufferedImage(187,220,BufferedImage.TYPE_INT_ARGB)
            val g=image.createGraphics()
            if(layer in SkinStyle.halos)SkinEffects.halo(g,80,t,layer,Color.GREEN)
            else SkinEffects.layer(g,t,layer,Color.CYAN)
            g.dispose()
            return image.getRGB(0,0,187,220,null,0,187).contentHashCode()
        }
        for(effect in SkinPack.layers.drop(2)+SkinStyle.halos.drop(4)){
            assertEquals(render(effect,0),render(effect,0),effect)
            assertNotEquals(render(effect,0),render(effect,670),effect)
        }
        assertEquals(render("Still",0),render("Still",2000))
    }
}
