package eu.tricht.gamesense.events

import eu.tricht.gamesense.*
import eu.tricht.gamesense.com.steelseries.ApiClientFactory
import eu.tricht.gamesense.com.steelseries.model.Data
import eu.tricht.gamesense.com.steelseries.model.Event
import eu.tricht.gamesense.com.steelseries.model.Frame
import eu.tricht.gamesense.model.SongInformation
import eu.tricht.gamesense.live.Lines
import eu.tricht.gamesense.live.Lyrics
import eu.tricht.gamesense.live.Orders
import eu.tricht.gamesense.visual.Visualizer
import eu.tricht.gamesense.panel.Preview
import eu.tricht.gamesense.panel.Options
import java.io.IOException
import java.text.DateFormat
import java.util.*
import kotlin.math.roundToInt

class EventProducer : TimerTask() {
    private val dataFetcher by lazy { DataFetcher() }
    private var nextScan=0L
    private var lastTitle:String?=null
    private var retryAt=0L
    private var reconnect=false
    private var client = checkNotNull(eu.tricht.gamesense.client)
    private var songStyle = songStyle()
    private var separator = preferences.getBoolean("songSeparator", false)
    private var clockIcon = preferences.getBoolean("clockIcon", true)
    private fun songStyle() = preferences.getBoolean("songInfoFlip", false) to preferences.getBoolean("songIcon", true)
    private val dateFormat = DateFormat.getTimeInstance(0)
    private var volume: Int? = null
    private var waitTicks = 0
    private var displayClockPeriodically = 0
    private var currentSong: SongInformation? = null
    private var volumeAt=0L
    private var volumeUntil = 0L
    private var lastLive: Lines? = null
    private var lastSent = 0L
    private var sequence = 0
    private var remainingReports = 20
    private var lastNormal = 0L
    private val tickMs = if (Options.gaming) Tick.tickRateInMs().coerceAtLeast(100) else Tick.tickRateInMs()
    private fun ticks(ms: Int) = ((ms + tickMs - 1) / tickMs).toInt()

    override fun run() {
        val now=System.nanoTime()/1000000
        if(now<retryAt)return
        try {
            if(reconnect){
                client=ApiClientFactory().connectOnce()
                Main.registerHandlers(client)
                eu.tricht.gamesense.client=client
                reconnect=false
                lastLive=null
                waitTicks=0
            }
            handleTick()
        } catch (e: IOException) {
            Preview.connected = false
            reconnect=true
            retryAt=now+3000
        } catch (e: Exception) {
            if(reconnect)Preview.connected=false
            retryAt=now+1500
            System.err.println("Retrying display update after "+e.javaClass.simpleName)
        }
    }

    private fun handleTick() {
        val now = System.nanoTime() / 1000000
        val style = songStyle()
        val split = preferences.getBoolean("songSeparator", false)
        val icon = preferences.getBoolean("clockIcon", true)
        if (style != songStyle || split != separator) {
            if (style != songStyle) Main.registerSongHandler(client)
            songStyle = style
            separator = split
            currentSong = null
        }
        if (icon != clockIcon) {
            Main.registerClockHandler(client)
            clockIcon = icon
        }
        Visualizer.lights(client, now)
        val oldVolume = this.volume
        if(now>=volumeAt && preferences.getBoolean("volume",true)){
            volumeAt=now+100
            this.volume = getVolume()
        }
        if (oldVolume != null && this.volume != oldVolume && preferences.getBoolean("volume", true)) {
            volumeUntil = now + 1000
            lastLive = null
            sendVolumeEvent()
            return
        }
        if (now < volumeUntil) return
        val order = if(eu.tricht.gamesense.panel.GameProfiles.focused) null else Orders.frame()
        val lyric = if (order == null) Lyrics.display() else null
        if (order == null && Visualizer.render(client, now, lyric)) {
            lastLive = null
            waitTicks = 0
            return
        }
        val live = order ?: lyric
        if (live != null) {
            if (live != lastLive || now - lastSent >= 1000) {
                sequence = (sequence + 1) % 101
                val reply = client.sendEvent(Event(GAME_NAME, LIVE_EVENT,
                    Data(sequence, Frame(live.top, live.bottom)))).execute()
                if (reply.isSuccessful) Preview.current = Preview(if (order != null) "Grubhub" else "Lyrics",
                    top = live.top, bottom = live.bottom)
                if (testLog != null && remainingReports-- > 0) {
                    val source = if (order != null) "Grubhub" else "Spotify"
                    testLog?.appendText("$source HTTP " + reply.code() + " changed=" + (lastLive != live) + "\n")
                }
                lastSent = now
                lastLive = live
            }
            waitTicks = 0
            return
        }
        lastLive = null
        if (now - lastNormal < tickMs) return
        lastNormal = now
        if (displayClockPeriodically > 0) {
            --displayClockPeriodically
        }
        if (waitTicks > 0) {
            --waitTicks
            return
        }
        if (preferences.get("clockPeriodically", "false").toBoolean() && displayClockPeriodically == 0) {
            sendClockEvent()
            displayClockPeriodically = ticks(10000)
            waitTicks = ticks(2000)
            return
        }
        val showSong=preferences.getBoolean("songInfo",true)
        val spotify=Lyrics.playback(now)?.takeUnless { it.paused }
        if(showSong && spotify==null && now>=nextScan){
            nextScan=now+1200
            lastTitle=runCatching { dataFetcher.getCurrentSong() }.getOrNull()
        }
        val potentialSong = spotify?.let { it.track.artist+" - "+it.track.title } ?: lastTitle
        if (showSong && !potentialSong.isNullOrEmpty()) {
            if (currentSong == null || potentialSong != currentSong!!.fullSongName) {
                currentSong = SongInformation(potentialSong)
            }
            sendSongEvent()
            return
        }
        sendClockEvent()
    }

    private fun getVolume(): Int {
        return try { (SoundUtil.getMasterVolumeLevel() * 100).roundToInt() }
        catch (_: LinkageError) { volumeAt=Long.MAX_VALUE;volume?:0 }
    }

    private fun sendClockEvent() {
        if (!preferences.get("clock", "true").toBoolean()) {
            return
        }
        val text = dateFormat.format(Date())
        if(Preview.current.label=="Clock" && Preview.current.top==text && System.nanoTime()/1000000-lastSent<1000)return
        val reply = client.sendEvent(Event(GAME_NAME, CLOCK_EVENT, Data(text))).execute()
        lastSent=System.nanoTime()/1000000
        if (reply.isSuccessful) Preview.current = Preview("Clock", top = text)
        waitTicks = ticks(200)
    }

    private fun sendSongEvent() {
        val songName = currentSong!!.song()
        val artist = currentSong!!.artist()
        val reply = client.sendEvent(
            Event(
                GAME_NAME,
                SONG_EVENT,
                Data(
                    // This is unused, but Steelseries 'caches' the value. So we have to change it.
                    songName + System.currentTimeMillis(),
                    Frame(
                        songName,
                        artist
                    )
                )
            )
        ).execute()
        if (reply.isSuccessful) Preview.current = if (songStyle.first) Preview("Song", top = artist, bottom = songName)
            else Preview("Song", top = songName, bottom = artist)
        waitTicks = ticks(200)
    }

    private fun sendVolumeEvent() {
        if (this.volume == null || !preferences.get("volume", "true").toBoolean()) {
            return
        }
        waitTicks = 0
        val reply = client.sendEvent(
            Event(
                GAME_NAME,
                VOLUME_EVENT,
                Data(
                    this.volume!!
                )
            )
        ).execute()
        if (reply.isSuccessful) Preview.current = Preview("Volume", top = "Volume " + this.volume + "%")
    }
}
