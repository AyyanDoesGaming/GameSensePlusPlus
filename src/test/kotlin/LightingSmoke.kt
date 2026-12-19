import eu.tricht.gamesense.visual.Visualizer
import eu.tricht.gamesense.com.steelseries.ApiClientFactory
import eu.tricht.gamesense.com.steelseries.model.Event
import eu.tricht.gamesense.com.steelseries.model.Data
import org.junit.Assume.assumeTrue
import kotlin.test.*

class LightingSmoke {
    @Test fun lightsOnAndOff() {
        assumeTrue(System.getenv("GES_LIGHT_TEST") == "1")
        val gg = ApiClientFactory().createApiClient()
        val game = "GAMESENSE_PLUS_BASS"
        try {
            assertTrue(Visualizer.bindLights(gg))
            for (value in listOf(10, 20, 40, 60, 40, 20, 10)) {
                val response = gg.sendEvent(Event(game, "BEAT", Data(value))).execute()
                assertTrue(response.isSuccessful, "Intensity $value HTTP " + response.code())
                Thread.sleep(160)
            }
        } finally {
            val response = gg.stop(mapOf("game" to game)).execute()
            assertTrue(response.isSuccessful, "Stop HTTP " + response.code())
        }
    }
}
