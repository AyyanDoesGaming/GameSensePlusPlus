package eu.tricht.gamesense.panel

import com.sun.jna.platform.win32.Crypt32Util
import com.sun.net.httpserver.HttpServer
import eu.tricht.gamesense.mapper
import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.visual.Hardware
import java.awt.*
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.File
import java.net.*
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.Base64
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.swing.*

internal data class GameCard(val label:String,val pixels:IntArray,val until:Long=Long.MAX_VALUE){
    companion object {
        fun draw(label:String,headline:String,caption:String,until:Long=Long.MAX_VALUE):GameCard {
            val canvas=BufferedImage(128,40,BufferedImage.TYPE_BYTE_BINARY)
            val g=canvas.createGraphics()
            try {
                fun center(line:String,y:Int,size:Int) {
                    var font=Font("Dialog",Font.BOLD,size)
                    while(font.size>10 && g.getFontMetrics(font).stringWidth(line)>124)font=font.deriveFont(font.size-1f)
                    g.font=font
                    val m=g.fontMetrics
                    var text=line
                    if(m.stringWidth(text)>124){
                        while(text.isNotEmpty() && m.stringWidth(text+"…")>124)text=text.substring(0,text.offsetByCodePoints(text.length,-1))
                        text+="…"
                    }
                    g.drawString(text,(128-m.stringWidth(text))/2,y)
                }
                g.color=Color.WHITE
                center(headline,15,15)
                g.drawLine(5,20,122,20)
                center(caption,35,13)
            } finally {g.dispose()}
            val bytes=(canvas.raster.dataBuffer as DataBufferByte).data
            return GameCard(label,IntArray(640){bytes[it].toInt() and 255},until)
        }
    }
}

internal class Unlocks {
    private val seen=mutableMapOf<String,MutableSet<String>>()
    fun update(id:String,body:String):List<Pair<String,String>> {
        val stats=mapper.readTree(body).path("playerstats")
        val list=stats.path("achievements")
        require(stats.path("success").asBoolean() && list.isArray)
        val game=stats.path("gameName").asText("").take(100).ifBlank{"Steam"}
        val current=list.filter { it.path("achieved").asInt()==1 }.associate {
            val key=it.path("apiname").asText()
            key to it.path("name").asText("").take(120).ifBlank{key.take(120)}
        }
        val saved=seen[id]
        if(saved==null){seen[id]=current.keys.toMutableSet();return emptyList()}
        return current.filterKeys { it.isNotBlank() && saved.add(it) }.values.map{ it to game }
    }
}

internal object GameData {
    private const val PORT=47833
    private var initialized=false
    @Volatile private var server:HttpServer?=null
    @Volatile private var polling:ScheduledExecutorService?=null
    @Volatile private var connection:HttpsURLConnection?=null
    @Volatile private var counter:GameCard?=null
    @Volatile private var focusCard:GameCard?=null
    @Volatile private var csStatus="CS2 off"
    @Volatile private var steamStatus="Steam off"
    private val alerts=ArrayDeque<GameCard>()
    private fun now()=System.nanoTime()/1000000
    fun focus(game:String?) {focusCard=game?.let{GameCard.draw("Focus",it,"FOCUS MODE")}}
    @Synchronized fun frame(now:Long):GameCard? {
        while(alerts.firstOrNull()?.let{now>=it.until}==true)alerts.removeFirst()
        return alerts.firstOrNull() ?: counter?.takeIf {now<it.until} ?: focusCard?.takeIf { Hardware.pixels==null }
    }

    fun start(){
        if(!initialized){ initialized=true; restart() }
    }
    private fun restart(){
        val old=server
        server=null
        old?.stop(0)
        val oldJob=polling
        polling=null
        oldJob?.shutdownNow()
        connection?.disconnect()
        connection=null
        synchronized(this){alerts.clear();counter=null}
        csStatus="CS2 off"
        steamStatus="Steam off"
        if(preferences.getBoolean("cs2Counter",false)){
            runCatching { listen(token()) }.onFailure { csStatus="Port $PORT unavailable" }
        }
        if(preferences.getBoolean("steamAlerts",false)){
            val ids=apps(preferences.get("steamApps",""))
            val account=preferences.get("steamAccount","")
            if(ids!=null && account.matches(Regex("[0-9]{17}")))poll(account,ids)
            else steamStatus="Check Steam settings"
        }
    }

    private fun token():String = preferences.get("gsiToken","").takeIf{it.matches(Regex("[a-f0-9]{32}"))}
        ?: UUID.randomUUID().toString().replace("-","").also{preferences.put("gsiToken",it)}

    internal fun config(token:String)="""
        "GameSense++"
        {
            "uri" "http://127.0.0.1:$PORT/cs2"
            "timeout" "3.0"
            "buffer" "0.1"
            "throttle" "0.25"
            "heartbeat" "3.0"
            "auth" { "token" "$token" }
            "data"
            {
                "provider" "1"
                "map" "1"
                "player_id" "1"
                "player_match_stats" "1"
            }
        }
    """.trimIndent()+"\n"

    internal fun score(bytes:ByteArray,token:String,now:Long):GameCard?{
        val json=mapper.readTree(bytes)
        require(token.isNotBlank() && json.path("auth").path("token").asText()==token)
        val provider=json.path("provider")
        val player=json.path("player")
        val id=provider.path("steamid").asText()
        if(provider.path("appid").asInt()!=730 || id.isBlank() || id!=player.path("steamid").asText())return null
        if(player.path("activity").asText()=="menu" || json.path("map").path("phase").asText()=="gameover")return null
        val stats=player.path("match_stats")
        val kills=stats.path("kills").asInt(-1)
        val deaths=stats.path("deaths").asInt(-1)
        val assists=stats.path("assists").asInt(-1)
        if(kills<0 || deaths<0 || assists<0)return null
        return GameCard.draw("CS2","CS2   $kills KILLS","$deaths D   /   $assists A",now+10000)
    }

    private fun listen(token:String){
        val listener=HttpServer.create(InetSocketAddress("127.0.0.1",PORT),4)
        listener.createContext("/cs2"){ req ->
            runCatching {
                req.use{
                    val headers=req.requestHeaders
                    val valid=req.requestURI.toString()=="/cs2" && req.requestMethod=="POST" &&
                        headers.getFirst("Host")=="127.0.0.1:$PORT" && headers.getFirst("Origin")==null
                    val reply=when {
                        !valid -> 403
                        else -> runCatching {
                            val bytes=req.requestBody.readNBytes(65537)
                            require(bytes.size<=65536)
                            val card=score(bytes,token,now())
                            synchronized(this){
                                if(listener===server){
                                    counter=card
                                    csStatus=if(card==null)"CS2 waiting for match" else "CS2 live"
                                }
                            }
                            200
                        }.getOrDefault(400)
                    }
                    req.sendResponseHeaders(reply,-1)
                }
            }
        }
        server=listener
        csStatus="CS2 listening"
        listener.start()
    }

    internal fun apps(value:String):List<String>? {
        val ids=value.trim().split(Regex("[, ]+")).distinct()
        return ids.takeIf { it.size in 1..5 && it.all{ id -> id.toUIntOrNull()!=null && id.matches(Regex("[1-9][0-9]{0,9}")) } }
    }

    private fun fetch(job:ScheduledExecutorService,account:String,id:String):String {
        val uri=URI("https://api.steampowered.com/ISteamUserStats/GetPlayerAchievements/v1/?steamid=$account&appid=$id&l=en")
        val client=uri.toURL().openConnection() as HttpsURLConnection
        val secret=Crypt32Util.cryptUnprotectData(Base64.getDecoder().decode(preferences.get("steamSecret","")))
        try{
            client.instanceFollowRedirects=false
            client.connectTimeout=4000;client.readTimeout=5000
            client.setRequestProperty("x-webapi-key",String(secret,Charsets.US_ASCII))
            synchronized(this){check(polling===job);connection=client}
            check(client.responseCode==200)
            val bytes=client.inputStream.use { it.readNBytes(2097153) }
            require(bytes.size<=2097152)
            return String(bytes,Charsets.UTF_8)
        }finally{
            secret.fill(0)
            client.disconnect()
            if(client===connection)connection=null
        }
    }

    private fun poll(account:String,ids:List<String>){
        val seen=Unlocks()
        val job=Executors.newSingleThreadScheduledExecutor{r->Thread(r,"Steam achievements").apply{isDaemon=true}}
        polling=job
        steamStatus="Checking Steam…"
        job.scheduleWithFixedDelay({
            var ok=0
            for(id in ids){
                if(job!==polling)break
                runCatching {
                    val changes=seen.update(id,fetch(job,account,id))
                    synchronized(this){
                        if(job===polling)for((name,game) in changes){
                            if(alerts.size>=12)break
                            val until=maxOf(now(),alerts.lastOrNull()?.until?:0L)+6500
                            alerts.addLast(GameCard.draw("Steam",name,"Unlocked · $game",until))
                        }
                    }
                    ok++
                }
            }
            if(job===polling)steamStatus=if(ok==ids.size)"Steam · $ok games" else "Steam $ok/${ids.size} · check key, IDs and privacy"
        },0,60,TimeUnit.SECONDS)
    }

    private fun export(owner:Component){
        val picker=JFileChooser().apply{selectedFile=File("gamestate_integration_gamesenseplus.cfg")}
        if(picker.showSaveDialog(owner)!=JFileChooser.APPROVE_OPTION)return
        runCatching {
            val path=picker.selectedFile.toPath()
            require(path.fileName.toString().matches(Regex("gamestate_integration_[a-zA-Z0-9_-]+[.]cfg")))
            Files.writeString(path,config(token()),StandardOpenOption.CREATE_NEW)
        }.onFailure { JOptionPane.showMessageDialog(owner,"Use a new gamestate_integration_NAME.cfg file in a writable folder.") }
    }

    fun open(owner:Component){
        val pane=JPanel(GridLayout(0,1,0,3))
        fun row(vararg children:Component){pane.add(JPanel(FlowLayout(FlowLayout.LEFT,4,1)).apply{children.forEach{add(it)}})}
        val cs=JCheckBox("CS2 match kills, deaths and assists",preferences.getBoolean("cs2Counter",false))
        val steam=JCheckBox("Steam achievement alerts on the OLEDs",preferences.getBoolean("steamAlerts",false))
        val account=JTextField(preferences.get("steamAccount",""),19)
        val games=JTextField(preferences.get("steamApps",""),26)
        val password=JPasswordField(24)
        val forget=JCheckBox("Forget stored key")
        val status=JLabel()
        row(cs,JButton("Save CS2 config...").apply{addActionListener{export(pane)}})
        pane.add(JLabel("Move the saved file to CS2's game/csgo/cfg directory and restart CS2."))
        pane.add(JLabel("Keep the config private. CS2 sends local match stats to 127.0.0.1:$PORT."))
        row(steam)
        row(JLabel("SteamID64"),account)
        row(JLabel("App IDs"),games)
        pane.add(JLabel("Up to five comma-separated game IDs. Public game details required."))
        row(JLabel("Steam user Web API key"),password)
        pane.add(JLabel("Use your personal key only. Blank keeps your Windows-protected key."))
        pane.add(JLabel("Checks api.steampowered.com every minute. First sample sets a baseline."))
        row(forget)
        pane.add(status)
        fun update(){status.text="$csStatus   /   $steamStatus"}
        update()
        val timer=Timer(1000){update()}.apply{start()}
        try{
            while(XPDialog.show(owner,pane,"OLED game data",listOf("Apply","Cancel"))==0){
                val user=account.text.trim()
                val ids=apps(games.text)
                val chars=password.password
                val validKey=chars.size==32 && chars.all{it in "0123456789abcdefABCDEF"}
                val save=chars.isNotEmpty() && !forget.isSelected
                val problem=try {
                    when{
                        forget.isSelected && steam.isSelected -> "Turn off Steam alerts before forgetting the key."
                        save && !validKey -> "Use a 32-character personal Steam Web API key."
                        steam.isSelected && (ids==null || !user.matches(Regex("[0-9]{17}"))) -> "Enter a SteamID64 and one to five numeric App IDs."
                        steam.isSelected && !save && preferences.get("steamSecret","").isBlank() -> "Enter your Steam Web API key."
                        save -> runCatching {
                            val bytes=ByteArray(chars.size){chars[it].code.toByte()}
                            try{preferences.put("steamSecret",Base64.getEncoder().encodeToString(Crypt32Util.cryptProtectData(bytes)))}
                            finally{bytes.fill(0)}
                            null
                        }.getOrElse{"Windows could not protect the key. No change made."}
                        else -> null
                    }
                } finally {chars.fill(' ')}
                if(problem!=null){JOptionPane.showMessageDialog(owner,problem);continue}
                if(forget.isSelected)preferences.remove("steamSecret")
                preferences.put("steamAccount",user.take(17))
                preferences.put("steamApps",ids?.joinToString(",").orEmpty())
                preferences.putBoolean("steamAlerts",steam.isSelected)
                preferences.putBoolean("cs2Counter",cs.isSelected)
                restart()
                break
            }
        }finally {timer.stop();password.text=""}
    }
}
