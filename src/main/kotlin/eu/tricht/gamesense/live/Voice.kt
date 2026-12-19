package eu.tricht.gamesense.live

import eu.tricht.gamesense.mapper
import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.panel.Settings
import java.awt.*
import java.awt.image.BufferedImage
import java.io.File
import java.net.URI
import java.util.Base64
import javax.imageio.ImageIO
import javax.swing.*
import kotlin.concurrent.thread

data class Member(val key:String,val name:String,val talking:Boolean=false,val muted:Boolean=false,
                           val picture:BufferedImage?=null,val deaf:Boolean=false)
internal data class Room(val people:List<Member> = emptyList(),val notice:String="",val until:Long=0,
                         val updated:Long=0,val person:Member?=null) {
    fun next(rows:List<Member>, now:Long):Room {
        val joined=rows.firstOrNull { a -> people.none { it.key==a.key } }
        val left=people.firstOrNull { a -> rows.none { it.key==a.key } }
        if(updated==0L || now-updated>12000) return Room(rows,updated=now)
        val person=joined?:left?:return copy(people=rows,updated=now)
        return Room(rows,person.name.take(14)+if(joined!=null)" joined" else " left",now+2200,now,person)
    }
    fun speaking()=people.firstOrNull { it.talking && !it.muted && !it.deaf }
}

internal object Voice {
    private val pattern=Regex("""https://streamkit\.discord\.com/overlay/voice/\d+/\d+/?(?:\?[^\s#]*)?""")
    @Volatile var enabled=preferences.getBoolean("discordEnabled",valid(preferences.get("voiceWidget","")))
        private set
    @Volatile private var child:Process?=null
    @Volatile private var snapshot=Room()
    @Volatile var status=if(enabled)"Connect Discord" else "Discord disabled"
        private set
    private fun now()=System.nanoTime()/1000000
    private var retryAt=0L
    private var retryDelay=30000L
    private var watching=false
    private var playerShowsVoice=false
    private var explicitConnect=false
    private var overlayActive=false
    fun setOverlayVisible(value:Boolean){
        if(value==overlayActive)return
        overlayActive=value
        refresh()
    }
    private fun needed()=enabled && (oled || overlayActive || (mini && playerShowsVoice))
    private val watchdog=Timer(15000) {
        val time=now()
        if(needed() && preferences.getBoolean("reconnect",true)) {
            if(child?.isAlive==true && room(time)!=null) retryDelay=30000L
            else if(time>=retryAt) connectSaved()
        }
    }
    fun watch(force:Boolean) {
        watching=true
        explicitConnect=force && enabled
        refresh()
    }
    fun setPlayerVisible(visible:Boolean) {
        if(playerShowsVoice==visible)return
        playerShowsVoice=visible
        refresh()
    }
    // OLED voice notices are independent of the selected visualizer, even in OFF mode.
    // Reconcile visibility on the EDT, never from a render or helper thread.
    private fun refresh() {
        if(!watching)return
        if(!needed()) {
            watchdog.stop()
            stop()
            if(enabled)status="Discord on standby"
            retryDelay=30000L
            retryAt=0L
            return
        }
        if(watchdog.isRunning && !explicitConnect)return
        watchdog.start()
        if(explicitConnect || preferences.getBoolean("reconnect",true)) {
            explicitConnect=false
            connectSaved()
        } else status="Connect Discord"
    }
    private fun connectSaved() {
        val saved=preferences.get("voiceWidget","")
        if(needed() && valid(saved)) start(saved) else watchdog.stop()
    }
    fun setEnabled(on:Boolean) {
        if(on && !valid(preferences.get("voiceWidget",""))) {
            configure(null)
            return
        }
        enabled=on
        preferences.putBoolean("discordEnabled",on)
        retryDelay=30000L
        explicitConnect=on
        refresh()
        Settings.changed()
    }
    @Volatile var oled=preferences.getBoolean("voiceOled",true)
        set(value) {
            if(field==value)return
            field=value
            EventQueue.invokeLater { refresh() }
        }
    @Volatile var mini=preferences.getBoolean("voiceMini",true)
        set(value) {
            if(field==value)return
            field=value
            EventQueue.invokeLater { refresh() }
        }
    fun room(now:Long):Room? = snapshot.takeIf { enabled && it.updated!=0L && now-it.updated in 0..12000 }
    fun configure(owner:Component?) {
        val original=preferences.get("voiceWidget","")
        val field=JTextField(original,33)
        val screen=JCheckBox("Show Discord participants on both OLEDs",oled)
        val player=JCheckBox("Show Discord participants in mini player",mini)
        screen.addActionListener { eu.tricht.gamesense.panel.Settings.toggle("voiceOled",screen.isSelected) }
        player.addActionListener { eu.tricht.gamesense.panel.Settings.toggle("voiceMini",player.isSelected) }
        val setup=JButton("Open Discord StreamKit").apply {
            addActionListener { Desktop.getDesktop().browse(URI("https://streamkit.discord.com/overlay")) }
        }
        val body=arrayOf<Any>(setup,"Choose Install for OBS → Voice and select your channel.",
            "Keep names visible and disable Show Speaking Users Only.",
            "Paste the Voice widget URL below. It stays on this PC.",field,
            "Display changes apply immediately, even if you cancel.",screen,player,
            "Disable keeps your link. Disconnect forgets it.")
        val pane=JPanel(GridLayout(0,1,2,3))
        body.forEach{pane.add(if(it is Component)it else JLabel(it.toString()))}
        when(eu.tricht.gamesense.panel.XPDialog.show(owner,pane,"Discord",listOf("Connect","Disable","Disconnect","Cancel"))) {
            0 -> {
                val url=field.text.trim()
                if(!valid(url)) { JOptionPane.showMessageDialog(owner,"Use a streamkit.discord.com/overlay/voice/… URL.");return }
                preferences.put("voiceWidget",url)
                if(!enabled || child?.isAlive!=true || url!=original || room(now())==null) setEnabled(true)
            }
            1 -> setEnabled(false)
            2 -> { preferences.remove("voiceWidget"); setEnabled(false) }
        }
    }
    fun valid(url:String)=url.length<=4096 && pattern.matches(url)
    @Synchronized private fun stop(){
        child?.destroy();child=null;snapshot=Room();status=if(enabled)"Connect Discord" else "Discord disabled"
    }
    @Synchronized private fun start(url:String) {
        if(!needed())return
        stop()
        retryAt=now()+retryDelay
        retryDelay=minOf(240000L,retryDelay*2)
        status="Connecting…"
        val dir=System.getProperty("jpackage.app-path")?.let{File(it).parentFile}?:File("build/tools")
        val p=runCatching {
            ProcessBuilder(File(dir,"voice/Voice.exe").absolutePath,ProcessHandle.current().pid().toString())
                .redirectError(ProcessBuilder.Redirect.DISCARD).start()
        }.getOrNull()?:run { status="Voice helper unavailable";return }
        child=p
        thread(isDaemon=true,name="StreamKit voice") {
            try {
                var pictureReported=false
                p.outputStream.bufferedWriter().use { it.write(url);it.newLine() }
                p.inputStream.bufferedReader().useLines { lines ->
                    for(line in lines){
                        if(child!==p) break
                        if(line=="[null]") {
                            synchronized(this@Voice) {
                                if(child===p && snapshot.updated!=0L)snapshot=snapshot.copy(updated=now())
                            }
                            continue
                        }
                        val rows=mapper.readTree(line).take(32).map { row ->
                            val pic=row.path("pic").asText()
                            val image=if(pic.length in 1..20000) runCatching {
                                ImageIO.read(Base64.getDecoder().decode(pic).inputStream())
                            }.getOrNull() else null
                            val key=row.path("key").asText()
                            Member(key,row.path("name").asText().take(48),
                                row.path("talking").asBoolean(),row.path("muted").asBoolean(),
                                image ?: snapshot.people.find { it.key==key }?.picture,row.path("deaf").asBoolean())
                        }
                        if(!pictureReported && rows.any { it.picture!=null }) {
                            eu.tricht.gamesense.testLog?.appendText("Discord avatar decoded\n")
                            pictureReported=true
                        }
                        synchronized(this@Voice) {
                            if(child===p) {
                                snapshot=snapshot.next(rows,System.nanoTime()/1000000)
                                status="Check widget"
                            }
                        }
                    }
                }
            } catch (_:Exception) { } finally {
                p.destroy()
                synchronized(this@Voice){if(child===p){stop();status="Reconnect Discord"}}
            }
        }
    }
}
