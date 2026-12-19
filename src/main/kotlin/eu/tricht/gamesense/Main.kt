package eu.tricht.gamesense

import com.fasterxml.jackson.databind.ObjectMapper
import eu.tricht.gamesense.com.steelseries.ApiClient
import eu.tricht.gamesense.com.steelseries.ApiClientFactory
import eu.tricht.gamesense.com.steelseries.model.*
import eu.tricht.gamesense.events.EventProducer
import eu.tricht.gamesense.visual.Visualizer
import eu.tricht.gamesense.panel.*
import java.awt.EventQueue
import eu.tricht.gamesense.live.Orders
import java.io.File
import javax.swing.JOptionPane
import java.util.*
import java.util.prefs.Preferences
import kotlin.system.exitProcess

val mapper by lazy { ObjectMapper() }
const val GAME_NAME = "GAMESENSE_ESSENTIALS"
const val CLOCK_EVENT = "CLOCK"
const val VOLUME_EVENT = "VOLUME"
const val SONG_EVENT = "SONG"
const val LIVE_EVENT = "LIVE"
var timer = Timer()
@Volatile var client: ApiClient? = null
val preferences: Preferences = Preferences.userRoot().node("eu/tricht/gamesense/plus")
var testLog: File? = null

fun main(args: Array<String>) {
    if ("--package-check" in args) {
        val ok=runCatching {
            val root=File(checkNotNull(System.getProperty("jpackage.app-path"))).parentFile
            for(name in listOf("AudioMeter.exe","SpotifySession.exe","voice/Voice.exe","voice/Voice.js","NAudio.dll"))
                check(File(root,name).isFile)
            val image=java.awt.image.BufferedImage(187,78,java.awt.image.BufferedImage.TYPE_INT_RGB)
            val brush=image.createGraphics()
            try {
                for(skin in Mini.Skin.entries) {
                    DeckArt.cover(brush,skin,1234,0,0,true)
                    checkNotNull(SkinFrames.chrome(skin))
                    check(DeckType.ink(skin).alpha>0)
                }
            } finally {brush.dispose()}
        }.isSuccess
        exitProcess(if(ok)0 else 1)
    }
    if (!Instance.claim()) exitProcess(0)
    Reports.install()
    val firstLaunch=!preferences.getBoolean("imported",false)
    if ("--live-test" in args) {
        testLog = File(System.getProperty("java.io.tmpdir"), "GameSensePlus-test.log")
        testLog?.writeText("Starting\n")
        preferences.putBoolean("lyrics", true)
        preferences.putBoolean("orders", true)
    }
    if (!preferences.getBoolean("imported", false)) {
        val old = Preferences.userRoot().node("dev/tricht/gamesense")
        for (key in listOf("clock", "clockIcon", "clockPeriodically", "volume", "songInfo", "songInfoFlip")) {
            old.get(key, null)?.let { preferences.put(key, it) }
        }
        preferences.put("tickRate", "100")
        preferences.putBoolean("imported", true)
    }
    if ("--visual-test" in args) {
        testLog = File(System.getProperty("java.io.tmpdir"), "GameSensePlus-visual.log")
        testLog?.writeText("Starting visuals\n")
    }
    EventQueue.invokeAndWait {
        if (args.isEmpty() || "--panel" in args) PanelWindow.open()
        if ("--mini" in args || ("--startup" in args && preferences.getBoolean("showMini",true))) Mini.open()
    }
    Visualizer.start()
    if (preferences.getBoolean("orders", false)) {
        try { Orders.enable(true) } catch (e: java.io.IOException) {
            preferences.putBoolean("orders", false)
            JOptionPane.showMessageDialog(null, "Grubhub unavailable. Local port 47831 is busy.")
        }
    }
    EventQueue.invokeAndWait {
        SystemTray.setup()
        eu.tricht.gamesense.live.Voice.watch("--voice" in args)
        GameProfiles.start()
        MusicLibrary.start()
        DesktopLayers.start()
        if(firstLaunch && (args.isEmpty() || "--panel" in args)) EventQueue.invokeLater { Welcome.open(null) }
        Release.start()
    }
    while(true){
        try{
            client = ApiClientFactory().createApiClient()
            Main.registerHandlers(client!!)
            break
        }catch(e:Exception){
            Preview.connected=false
            System.err.println("Retrying SteelSeries registration after "+e.javaClass.simpleName)
            Thread.sleep(4000)
        }
    }
    Visualizer.boot()
    Main.startTimer()
}

class Main {
    companion object {
        fun registerHandlers(client: ApiClient) {
            registerClockHandler(client)
            val volumeHandler = EventRegistration(
                GAME_NAME,
                VOLUME_EVENT,
                listOf(
                    Handler(
                        listOf(
                            MultiLine(
                                listOf(
                                    HandlerData(
                                        // Currently sets the arg to '()' instead of nothing
                                        arg = "",
                                        // So we fix that by adding some spaces on a prefix...
                                        prefix = "Volume" + " ".repeat(20)
                                    ),
                                    HandlerData(
                                        hasProgressBar = true,
                                        hasText = false
                                    )
                                ),
                                23
                            )
                        )
                    )
                )
            )
            val response = client.addEvent(volumeHandler).execute()
            if (!response.isSuccessful) {
                println("Failed to add volume handler, error: " + response.errorBody()?.string())
                throw java.io.IOException("GG registration failed")
            }
            registerSongHandler(client)
            val live = EventRegistration(GAME_NAME, LIVE_EVENT, listOf(Handler(listOf(
                MultiLine(listOf(HandlerData(contextFrameKey = "song"),
                    HandlerData(contextFrameKey = "artist")))
            ))), listOf(DataField("song", "Top line"), DataField("artist", "Bottom line")))
            val binding = client.addEvent(live).execute()
            testLog?.appendText("Live binding HTTP " + binding.code() + "\n")
            if (!binding.isSuccessful) throw java.io.IOException("SteelSeries GG rejected the live display.")
            Visualizer.bind(client)
            Preview.connected = true
        }

        fun registerClockHandler(client: ApiClient) {
            val clockHandler = EventRegistration(
                GAME_NAME,
                CLOCK_EVENT,
                listOf(
                    Handler(
                        listOf(
                            HandlerData(
                                iconId = if (preferences.get("clockIcon", "true")!!.toBoolean()) 15 else 0
                            )
                        )
                    )
                )
            )
            val response = client.addEvent(clockHandler).execute()
            if (!response.isSuccessful) {
                println("Failed to add clock icon handler, error: " + response.errorBody()?.string())
                throw java.io.IOException("GG registration failed")
            }
        }

        fun registerSongHandler(client: ApiClient) {
            if (preferences.get("songInfoFlip", "false").toBoolean()) {
                val songHandler = EventRegistration(
                    GAME_NAME,
                    SONG_EVENT,
                    listOf(
                        Handler(
                            listOf(
                                MultiLine(
                                    listOf(
                                        HandlerData(
                                            contextFrameKey = "artist"
                                        ),
                                        HandlerData(
                                            contextFrameKey = "song"
                                        )
                                    ),
                                    if (preferences.get("songIcon", "true")!!.toBoolean()) 23 else 0
                                )
                            )
                        )
                    ),
                    listOf(
                        DataField(
                            "song",
                            "Song"
                        ),
                        DataField(
                            "artist",
                            "Artist"
                        )
                    )
                )
                val response = client.addEvent(songHandler).execute()
                if (!response.isSuccessful) {
                    println("Failed to add song handler, error: " + response.errorBody()?.string())
                    throw java.io.IOException("GG registration failed")
                }
            } else {
                val songHandler = EventRegistration(
                    GAME_NAME,
                    SONG_EVENT,
                    listOf(
                        Handler(
                            listOf(
                                MultiLine(
                                    listOf(
                                        HandlerData(
                                            contextFrameKey = "song"
                                        ),
                                        HandlerData(
                                            contextFrameKey = "artist"
                                        )
                                    ),
                                    if (preferences.get("songIcon", "true")!!.toBoolean()) 23 else 0
                                )
                            )
                        )
                    ),
                    listOf(
                        DataField(
                            "song",
                            "Song"
                        ),
                        DataField(
                            "artist",
                            "Artist"
                        )
                    )
                )
                val response = client.addEvent(songHandler).execute()
                if (!response.isSuccessful) {
                    println("Failed to add song handler, error: " + response.errorBody()?.string())
                    throw java.io.IOException("GG registration failed")
                }
            }
        }

        private var started = false
        @Synchronized fun reschedule() {
            if (!started) return
            timer.cancel()
            timer = Timer()
            startTimer()
        }

        @Synchronized fun startTimer() {
            val period = if (Options.gaming) 100L else Tick.tickRateInMs().coerceAtMost(50)
            timer.schedule(EventProducer(), 0, period)
            started = true
        }
    }
}
