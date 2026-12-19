import eu.tricht.gamesense.panel.GameProfiles
import eu.tricht.gamesense.panel.GameRule
import eu.tricht.gamesense.panel.ProfileStore
import eu.tricht.gamesense.visual.Hardware
import java.io.File
import java.util.UUID
import java.util.prefs.Preferences
import kotlin.test.*

class GameProfilesTest {
    @Test fun priority(){
        val rules=listOf(GameRule("Terraria.exe","Desk"),GameRule("Test.exe",""))
        assertEquals(rules.first(),GameProfiles.choose(rules,setOf("test.exe","terraria.exe")))
        assertEquals(rules.last(),GameProfiles.choose(rules,setOf("test.exe")))
        assertNull(GameProfiles.choose(rules,setOf("other.exe")))
    }

    @Test fun restoreAfterCrash(){
        val prefs=Preferences.userRoot().node("GameSenseTest/"+UUID.randomUUID())
        try {
            val store=ProfileStore(prefs)
            prefs.put("deck","VAMPIRE")
            prefs.putBoolean("gaming",false)
            store.beginGame()
            prefs.put("deck","LUNA")
            prefs.putBoolean("gaming",true)
            prefs.putBoolean("pin",true)
            store.beginGame()
            assertEquals(false,ProfileStore(prefs).restoreGame())
            assertEquals("VAMPIRE",prefs.get("deck",""))
            assertNull(prefs.get("pin",null))
            assertNull(store.restoreGame())
            store.beginGame(restoreDisplay=false)
            prefs.putBoolean("gaming",true)
            prefs.put("deck","TOKYO")
            assertEquals(false,store.restoreGame())
            assertEquals("TOKYO",prefs.get("deck",""))
        }finally{prefs.removeNode()}
    }
    @Test fun sensorParsing(){
        val data=Hardware.decodeSensors("""{"Children":[{"Text":"CPU Package","Value":"59,5 °C"},{"Text":"GPU Core","Value":"91.3 %"},{"Text":"GPU Core","Value":"140 °F"}]}""")
        assertEquals(mapOf("cpuTemp" to 60,"gpu" to 91,"gpuTemp" to 60),data)
        val log=File.createTempFile("game","metrics.csv")
        try {
            log.writeText("Application,MsBetweenPresents\ngame.exe,10\ngame.exe,10\n")
            assertEquals(100,Hardware.frameRate(log,log.lastModified()))
            assertNull(Hardware.frameRate(log,log.lastModified()+6000))
            log.writeText("Application,ProcessID,SwapChainAddress,FrameTime\ngame.exe,1,A,12\ngame.exe,1,B,16\n")
            assertNull(Hardware.frameRate(log,log.lastModified()))
            log.writeText("Application,ProcessID,FrameTime\ngame.exe,1,12\ngame.exe,2,16\n")
            assertNull(Hardware.frameRate(log,log.lastModified()))
            log.writeText("Application,FrameTime\ngame.exe,12\nother.exe,16\n")
            assertNull(Hardware.frameRate(log,log.lastModified()))
        } finally{log.delete()}
    }
    @Test fun telemetryFrame(){
        if(!System.getProperty("os.name").startsWith("Windows"))return
        val reader=Hardware("",false)
        reader.read()
        Thread.sleep(120)
        val (text,bitmap)=reader.read()
        assertEquals(640,bitmap.size)
        assertTrue(bitmap.any { it!=0 })
        assertFalse(text.startsWith("CPU --"),text)
        println(text)
    }
}
