import eu.tricht.gamesense.panel.Performance
import java.util.concurrent.*
import javax.swing.SwingUtilities
import kotlin.test.*

class PerformanceTest {
    @Test fun cpuIncludesHelpersAndNormalizesToWholePc(){
        val a=Performance.Sample(0,mapOf(1L to 20L,2L to 0L),15.0,true,0)
        val b=Performance.Sample(100,mapOf(1L to 50L,2L to 10L),15.0,true,0)
        assertEquals(10.0,Performance.percent(a,b,4))
    }
    @Test fun offByDefaultAndStops(){
        val tracker=Performance.Tracker()
        assertFalse(tracker.running)
        if(!System.getProperty("os.name").startsWith("Windows"))return
        val sample=CompletableFuture<Performance.Sample?>()
        try {
            SwingUtilities.invokeAndWait { tracker.start { s,c -> if(s==null || c!=null)sample.complete(s) } }
            val result=assertNotNull(sample.get(10,TimeUnit.SECONDS))
            assertTrue(result.memory>0)
            assertTrue(ProcessHandle.current().pid() in result.times)
            println("Windows memory %.1f MB, private=%s".format(result.memory,result.privateRam))
        } finally { SwingUtilities.invokeAndWait { tracker.stop() } }
        assertFalse(tracker.running)
    }
}
