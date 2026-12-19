package eu.tricht.gamesense.live

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

class OrderDisplay {
    private val stages = mapOf("confirmed" to "Confirmed", "preparing" to "Preparing",
        "pickedup" to "Picked up", "driving" to "On the way", "near" to "Almost here",
        "arrived" to "Driver here", "delivered" to "Delivered", "canceled" to "Canceled",
        "ready" to "Ready for pickup", "delayed" to "Delayed", "eta" to "Delivery")
    private val time = """(?:[1-9]|1[0-2]):[0-5]\d(?: ?[AP]M)?"""
    private val allowed = Regex("""(?:$time(?:-$time)?|\d{1,3}(?:-\d{1,3})? min)?""")
    private var last = ""
    private var changed = 0L
    private var seen = 0L
    private var lines: Lines? = null
    private var terminal = false

    @Synchronized fun update(body: String, now: Long): Boolean {
        if (body == "stop") { last = ""; lines = null; return true }
        val stage = body.substringBefore('|')
        val title = stages[stage] ?: return false
        val eta = body.substringAfter('|', "")
        if (eta.length > 20 || !allowed.matches(eta) || (stage == "eta" && eta.isBlank())) return false
        if (body != last || now - seen > 95000) {
            changed = now
            last = body
        }
        seen = now
        terminal = stage == "delivered" || stage == "canceled"
        val shortTime = eta.replace(" AM", "A").replace(" PM", "P").replace("AM", "A").replace("PM", "P")
        lines = if (terminal || eta.isEmpty()) Lines("Grubhub", title.replace("Ready for pickup", "Pickup ready"))
                else Lines("GH: " + when(stage) {
                    "ready" -> "Pickup"
                    "near" -> "Nearby"
                    "arrived" -> "Arrived"
                    else -> title
                }, shortTime)
        return true
    }

    @Synchronized fun current(now: Long, force: Boolean = false): Lines? {
        if (now - seen > 95000 || terminal && now - changed >= 12000) return null
        if (force || now - changed < 7000 || (now - changed) % 45000 < 4000) return lines
        return null
    }
}

object Orders {
    const val ORIGIN = "chrome-extension://ocmjjjlemgkonkokkcakbmljofggllho"
    private val display = OrderDisplay()
    private var server: HttpServer? = null
    private fun now() = System.nanoTime() / 1000000
    fun frame() = display.current(now())
    fun status() = display.current(now(), true)?.let { it.top + "  " + it.bottom } ?: "Waiting for tracking tab"

    fun enable(on: Boolean) {
        server?.stop(0)
        server = null
        display.update("stop", now())
        if (!on) return
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 47831), 4)
        http.createContext("/order") { request ->
            request.use {
                val headers = it.requestHeaders
                val authorized = it.requestMethod == "POST" && it.requestURI.toString() == "/order" &&
                    headers.getFirst("Host") == "127.0.0.1:47831" &&
                    headers.getFirst("Origin") == ORIGIN && headers.getFirst("X-GameSense") == "order"
                val result = when {
                    !authorized -> 403
                    !display.update(String(it.requestBody.readNBytes(64), Charsets.US_ASCII), now()) -> 400
                    else -> 204
                }
                it.sendResponseHeaders(result, -1)
            }
        }
        http.start()
        server = http
    }
}
