import eu.tricht.gamesense.panel.Mini.Skin
import eu.tricht.gamesense.panel.SkinStyle
import java.awt.Color
import kotlin.test.*

class SkinStudioTest {
    @Test fun portableSkin() {
        for(k in Skin.entries){
            val style=SkinStyle(k,Color(0xebbfff),Color(0xde1122),"Georgia","Double",150,"Orbit")
            assertEquals(style,SkinStyle.parse(style.encode()))
            assertEquals(SkinStyle(k),SkinStyle.parse(SkinStyle(k).encode()))
        }
    }
    @Test fun rejectUnknownResourcesAndInvalidFields() {
        val data=SkinStyle(Skin.TOKYO).encode()
        for(text in listOf(data+"|extra",data.replace("TOKYO","UNKNOWN"),data.replace("100","50000"),
            data.replace("Pulse","https://example.com"),data.replace("Original","../file.ttf"),
            data+"\n",data.replace("-","000000"),data.repeat(50))) {
            assertFailsWith<IllegalArgumentException>{SkinStyle.parse(text)}
        }
        val lifted=SkinStyle.readable(Color.BLACK)
        assertTrue(lifted.red>=136)
        assertEquals(Color.WHITE,SkinStyle.readable(Color.WHITE))
    }
}
