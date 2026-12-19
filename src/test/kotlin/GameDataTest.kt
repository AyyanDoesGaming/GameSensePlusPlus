import eu.tricht.gamesense.panel.*
import kotlin.test.*

class GameDataTest {
    @Test fun legacyAndFocusRules(){
        assertEquals(GameRule("Test.exe","Desk"),GameRule.decode("Test.exe\tDesk"))
        val rule=GameRule("cs2.exe","",true)
        assertEquals(rule,GameRule.decode(rule.encode()))
        assertNull(GameRule.decode(""))
    }
    @Test fun counterOnlyUsesLocalPlayer(){
        val json="""{"auth":{"token":"abc"},"provider":{"appid":730,"steamid":"9"},"player":{"steamid":"9","activity":"playing","match_stats":{"kills":3,"deaths":1,"assists":2}}}"""
        val card=assertNotNull(GameData.score(json.toByteArray(),"abc",1000))
        assertEquals(11000L,card.until)
        assertEquals(640,card.pixels.size)
        assertTrue(card.pixels.any{it!=0})
        assertFalse(card.pixels.contentEquals(GameData.score(json.replace("kills\":3","kills\":4").toByteArray(),"abc",1000)?.pixels))
        assertFailsWith<IllegalArgumentException>{GameData.score(json.toByteArray(),"wrong",1000)}
        assertNull(GameData.score(json.replace("playing","menu").toByteArray(),"abc",1000))
        assertNull(GameData.score(json.replaceFirst("steamid\":\"9","steamid\":\"8").toByteArray(),"abc",1000))
        assertNull(GameData.score(json.replace("730","100").toByteArray(),"abc",1000))
        val cfg=GameData.config("abc")
        assertTrue("127.0.0.1:47833/cs2" in cfg && "player_match_stats" in cfg && "abc" in cfg)
    }
    @Test fun steamBaselineAndDeduplication(){
        val watcher=Unlocks()
        val first="""{"playerstats":{"gameName":"Game","success":true,"achievements":[{"apiname":"old","achieved":1},{"apiname":"new","name":"Win","achieved":0}]}}"""
        val second=first.replace("achieved\":0","achieved\":1")
        assertTrue(watcher.update("1",first).isEmpty())
        assertFails { watcher.update("1","{}") }
        assertEquals(listOf("Win" to "Game"),watcher.update("1",second))
        assertTrue(watcher.update("1",second).isEmpty())
        assertTrue(watcher.update("2",second).isEmpty())
        assertTrue(watcher.update("1",first).isEmpty())
        assertTrue(watcher.update("1",second).isEmpty())
        assertEquals(listOf("730","11"),GameData.apps("730, 11,730"))
        assertNull(GameData.apps("1,2,3,4,5,6"))
        assertNull(GameData.apps("1&appid=2"))
    }
}
