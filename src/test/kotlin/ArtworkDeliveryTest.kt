import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.sun.net.httpserver.HttpServer
import eu.tricht.gamesense.com.steelseries.ApiClient
import eu.tricht.gamesense.panel.Preview
import eu.tricht.gamesense.visual.*
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import retrofit2.Retrofit
import retrofit2.converter.jackson.JacksonConverterFactory
import kotlin.test.*

class ArtworkDeliveryTest {
    @Test fun silenceChangeAndOverlay() {
        val json = jacksonObjectMapper()
        val sent = LinkedBlockingQueue<IntArray>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1",0), 0)
        server.createContext("/") { request ->
            request.use {
                val payload = json.readTree(it.requestBody)
                if (it.requestURI.path == "/game_event") {
                    sent.add(payload["data"]["frame"]["image-data-128x40"].map { b -> b.asInt() }.toIntArray())
                }
                it.sendResponseHeaders(204,-1)
            }
        }
        server.start()
        val previous = Preview.current
        val connected = Preview.connected
        try {
            val client = Retrofit.Builder().baseUrl("http://127.0.0.1:" + server.address.port + "/")
                .addConverterFactory(JacksonConverterFactory.create(json)).build().create(ApiClient::class.java)
            Visualizer.bind(client)
            fun tick(at: Long, art: Preset, audio: Boolean = false) {
                assertTrue(Visualizer.render(client,at,null,Mode.PULSE,art,if (audio) at else 0))
            }
            tick(5000,Preset.FOX)
            assertContentEquals(Canvas().still(Preset.FOX),sent.remove())
            tick(5050,Preset.FOX)
            assertTrue(sent.isEmpty())
            tick(5100,Preset.CAT)
            assertContentEquals(Canvas().still(Preset.CAT),sent.remove())
            Preview.current = Preview("Grubhub", top="Order")
            tick(5150,Preset.CAT)
            assertContentEquals(Canvas().still(Preset.CAT),sent.remove())
            tick(5200,Preset.CAT,true)
            assertFalse(Canvas().still(Preset.CAT).contentEquals(sent.remove()))
            tick(5600,Preset.CAT)
            assertContentEquals(Canvas().still(Preset.CAT),sent.remove())
            assertEquals("Pixel cat",Preview.current.label)
        } finally {
            Preview.current = previous
            Preview.connected = connected
            server.stop(0)
        }
    }
}
