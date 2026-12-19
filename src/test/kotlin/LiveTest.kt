import eu.tricht.gamesense.live.*
import kotlin.test.*

class LiveTest {
    @Test fun byteBudgetPreservesUnrelatedFiles() {
        val folder=kotlin.io.path.createTempDirectory().toFile()
        val cache=LyricCache(folder)
        val t=Track("a","b","c",10000)
        val cues=listOf(Cue(20,"two words",listOf(20,70)))
        try {
            cache.resolve(t){cues}
            val size=cache.usage().second
            assertTrue(size>0)
            cache.maxBytes=size
            cache.resolve(t.copy(title="d")){cues}
            assertEquals(1 to size,cache.usage())
            val other=folder.resolve("note.txt").apply{writeText("keep")}
            cache.maxBytes=0
            assertTrue(cache.prune())
            assertFalse(cache.resolve(t){cues}.second)
            assertEquals(0 to 0L,cache.usage())
            assertEquals("keep",other.readText())
        }finally{folder.deleteRecursively()}
    }
    @Test fun ggFieldNamesRemainCompatible() {
        val json=eu.tricht.gamesense.mapper
        val handler=eu.tricht.gamesense.com.steelseries.model.Handler(listOf(
            eu.tricht.gamesense.com.steelseries.model.HandlerData(contextFrameKey="song")))
        val row=json.readTree(json.writeValueAsBytes(handler))
        assertEquals("screened",row.required("device-type").asText())
        assertEquals("song",row["datas"][0].required("context-frame-key").asText())
        assertTrue(row["datas"][0].required("has-text").asBoolean())
    }
    @Test fun cacheSurvivesRestartAndIgnoresMissingLyrics() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val t = Track("Track","Artist","Album",232000)
        val cues = listOf(Cue(1000,"test"))
        val cache = LyricCache(dir)
        try {
            assertFalse(cache.resolve(t){emptyList()}.second)
            assertTrue(dir.listFiles()!!.isEmpty())
            assertFalse(cache.resolve(t){cues}.second)
            assertEquals(cues to true, LyricCache(dir).resolve(t){error("Network call")})
            assertFalse(cache.resolve(t.copy(album="Remix")){emptyList()}.second)
            dir.listFiles()!!.single().writeText("broken")
            assertEquals(cues to false, cache.resolve(t){cues})
            dir.listFiles()!!.single().setLastModified(1000)
            assertFalse(cache.resolve(t){cues}.second)
            assertTrue(cache.clear())
            assertTrue(dir.listFiles()!!.isEmpty())
        } finally { dir.deleteRecursively() }
    }
    @Test fun alternateCredits() {
        val rows = com.fasterxml.jackson.databind.ObjectMapper().readTree("""[
            {"trackName":"Track","artistName":"A","duration":232,"syncedLyrics":null},
            {"trackName":"Track","artistName":"AB","duration":232,"syncedLyrics":"[00:01]wrong"},
            {"trackName":"Track","artistName":"A","duration":237,"syncedLyrics":"[00:01]wrong"},
            {"trackName":"Track (Live)","artistName":"A","duration":232,"syncedLyrics":"[00:01]wrong"},
            {"trackName":"Track","artistName":"A & B","albumName":"Album (Explicit)","duration":231,"syncedLyrics":"[00:01]correct"}
        ]""")
        assertEquals("correct", Lyrics.alternatives(Track("Track","A","Album",232000), rows).single().text)
    }
    @Test fun newLifeLookup() {
        org.junit.Assume.assumeTrue(System.getenv("GES_LOOKUP_TEST") == "1")
        val cues = Lyrics.lookup(Track("NEW LIFE (feat. Ye)", "Don Toliver", "NITROUS", 232000))
        assertTrue(cues.size > 20)
        assertTrue(cues.any { Lrc.display(cues, it.start, 232000) != null })
    }
    @Test fun seekAndGaps() {
        val lyrics = Lrc.parse("[00:03.00][00:01.2]Repeat\n[00:02.01]\n[00:04.123]Last")
        assertNull(Lrc.display(lyrics,1199,7000))
        assertEquals("Repeat",Lrc.display(lyrics,1200,7000)?.top)
        assertEquals("Last",Lrc.display(lyrics,4123,7000)?.top)
        assertNull(Lrc.display(lyrics,2010,7000))
        assertEquals("Repeat",Lrc.display(lyrics,3000,7000)?.top)
        assertNull(Lrc.display(lyrics,7000,7000))
    }
    @Test fun narrowLinesDoNotLoseWords() {
        val sentence = "Frames on a small device must wrap and show all the words"
        val lyrics = listOf(Cue(0,sentence))
        val pages = (0L..3900L step 100).map { Lrc.display(lyrics,it,4000)!! }.distinct()
        val rows = pages.flatMap { listOf(it.top,it.bottom) }.filter(String::isNotBlank)
        assertTrue(rows.all { it.length <= 14 })
        assertEquals(sentence,rows.joinToString(" "))
    }
    @Test fun ordersExpireAndDoNotReplay() {
        val d = OrderDisplay()
        assertTrue(d.update("driving|11:50 AM-12:10 PM", 0))
        assertEquals(Lines("GH: On the way","11:50A-12:10P"),d.current(500))
        assertNull(d.current(8000))
        assertNotNull(d.current(45000))
        assertNull(d.current(96000,true))
        d.update("delivered|", 100000)
        assertEquals("Delivered",d.current(100000)?.bottom)
        d.update("delivered|", 120000)
        assertNull(d.current(120000))
    }
    @Test fun rejectsFreeText() {
        val d = OrderDisplay()
        assertFalse(d.update("confirmed|private message",0))
        assertFalse(d.update("address|",0))
        assertFalse(d.update("eta|", 0))
        assertTrue(d.update("preparing|15-20 min",0))
        assertTrue(d.update("stop",1))
        assertNull(d.current(1))
    }
}
