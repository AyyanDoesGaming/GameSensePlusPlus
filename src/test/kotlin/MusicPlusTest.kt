import eu.tricht.gamesense.live.*
import eu.tricht.gamesense.panel.Mini
import eu.tricht.gamesense.panel.MusicPlus
import eu.tricht.gamesense.panel.MusicPlus.Rule
import eu.tricht.gamesense.panel.SpotifyQueue
import java.net.URI
import kotlin.test.*

class MusicPlusTest {
    @Test fun callbackRequiresExactlyOneMatchingStateAndCode(){
        fun parse(query:String,host:String="127.0.0.1:47832",path:String="/callback",method:String="GET") =
            SpotifyQueue.callbackCode(method,host,URI("$path?$query"),"expected")
        val valid="state=expected&code=example%2Bcode"
        assertEquals("example+code",parse(valid))
        assertEquals("",parse("state=expected&error=access_denied"))
        assertNull(parse("state=expected"))
        assertNull(parse("state=incorrect&code=abc"))
        assertNull(parse("$valid&state=again"))
        assertNull(parse("$valid&code=again"))
        assertNull(parse(valid,host="example.org"))
        assertNull(parse(valid,path="/callback/extra"))
        assertNull(parse(valid,method="POST"))
    }
    @Test fun richerWindowsMetadata(){
        val base="QQ==\tQg==\tQw==\t180000\t60000\tpaused\t\tList"
        assertNull(Lyrics.decode(base,0)?.shuffle)
        val s=assertNotNull(Lyrics.decode(base+"\tTrue\tUm9jaw==",0))
        assertEquals(true,s.shuffle)
        val odd=assertNotNull(Lyrics.decode(base+"\tFalse\t!!!",0))
        assertEquals(false,odd.shuffle)
        assertTrue(odd.genres.isEmpty())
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
