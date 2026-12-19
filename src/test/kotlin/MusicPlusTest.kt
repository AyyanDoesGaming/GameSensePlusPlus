import eu.tricht.gamesense.live.*
import eu.tricht.gamesense.panel.Mini
import eu.tricht.gamesense.panel.MusicPlus
import eu.tricht.gamesense.panel.MusicPlus.Rule
import kotlin.test.*

class MusicPlusTest {
    @Test fun richerWindowsMetadata(){
        val base="QQ==\tQg==\tQw==\t180000\t60000\tpaused\t\tList"
        assertNull(Lyrics.decode(base,0)?.shuffle)
        val s=assertNotNull(Lyrics.decode(base+"\tTrue\tUm9jaw==",0))
        assertEquals(true,s.shuffle)
        assertEquals(listOf("Rock"),s.genres)
        val genre=Rule("Genre","rock","VAMPIRE")
        val artist=Rule("Artist","b","LUNA")
        assertEquals(Mini.Skin.VAMPIRE,MusicPlus.resolve(s,listOf(genre)))
        assertEquals(Mini.Skin.LUNA,MusicPlus.resolve(s,listOf(genre,artist)))
        assertEquals(Mini.Skin.VAMPIRE,MusicPlus.resolve(s.copy(genres=emptyList()),listOf(genre,Rule("Tag","B","Rock"))))
        assertNull(MusicPlus.resolve(s,emptyList()))
    }
    @Test fun offsetsApplyToWordsAndLines(){
        val cues=Lrc.parse("[00:01.00]Hello world")
        for(offset in listOf(-500,0,500)){
            val position=Lyrics.adjusted(1000,offset)
            assertEquals(offset>0,Lrc.verse(cues,position,4000).current.isEmpty())
            assertEquals(offset>0,Lrc.display(cues,position,4000)==null)
        }
    }
}
