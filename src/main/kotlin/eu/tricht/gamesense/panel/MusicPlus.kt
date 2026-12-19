package eu.tricht.gamesense.panel

import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.live.*
import eu.tricht.gamesense.mapper
import eu.tricht.gamesense.panel.Mini.Skin
import java.awt.*
import javax.swing.*
import java.net.*
import java.security.*
import java.util.Base64
import java.util.concurrent.*
import com.sun.net.httpserver.HttpServer
import kotlin.concurrent.thread

internal object MusicPlus {
    data class Rule(val kind:String,val match:String,val value:String)
    private val store by lazy { preferences.node("musicRules") }
    private val rules by lazy {
        store.keys().mapNotNull { key ->
            val parts=store.get(key,"").split('\t')
            if(parts.size==3)Rule(parts[0],parts[1],parts[2]) else null
        }.toMutableList()
    }
    private var enabled=preferences.getBoolean("autoMusicSkin",false)
    private var last:Track?=null
    private var lastGenres:List<String> = emptyList()
    private var applied=false
    internal fun resolve(sample:Sample,all:List<Rule>):Skin? {
        val credit=sample.track.artist.trim()
        fun lookup(kind:String,name:String)=all.find { it.kind==kind && it.match.equals(name.trim(),true) }?.value
        val genre=lookup("Tag",credit)
        val target=lookup("Artist",credit) ?: (listOfNotNull(genre)+sample.genres).firstNotNullOfOrNull { lookup("Genre",it) }
        return Skin.entries.find { it.name==target }
    }
    // Called on the event thread. Manual skin changes last until the next track.
    fun autoSkin(s:Sample?):Skin? {
        if(enabled){
            if(s==null || s.track==last && lastGenres==s.genres)return null
            last=s.track; lastGenres=s.genres
            resolve(s,rules)?.let { applied=true;return it }
        }
        if(!applied)return null
        applied=false
        return Skin.entries.find{it.name==preferences.get("deck","")}?:Skin.NIGHT
    }

    fun open(owner:Component){
        val current=Lyrics.playback(nowMs())
        val track=current?.track
        val box=JPanel(BorderLayout(4,7))
        val top=JPanel(GridLayout(0,1,2,3))
        top.add(label(track?.let{"Lyrics for "+it.artist+" — "+it.title}?.take(64)?:"Play a song to adjust lyric timing"))
        val delay=JSpinner(SpinnerNumberModel(track?.let{Lyrics.timingMs(it)}?:0,-30000,30000,100))
        val status=label("Negative values show lyrics earlier. Positive values delay them.")
        fun button(title:String,action:()->Unit)=JButton(title).apply{addActionListener{action()}}
        fun row(vararg children:Component)=JPanel(FlowLayout(FlowLayout.LEFT,4,1)).apply{children.forEach{add(it)}}
        val save=button("Apply timing"){
            if(track!=null)runCatching{delay.commitEdit();Lyrics.saveTiming(track,delay.value as Int)}.onSuccess{
                status.text="Saved for this song on both OLEDs and the player."
            }.onFailure{status.text="Enter a value from -30000 to 30000 ms."}
        }
        val reset=button("Reset"){ delay.value=0;save.doClick(0) }
        listOf(delay,save,reset).forEach{it.isEnabled=track!=null}
        top.add(row(delay,label("ms"),save,reset,button("Spotify queue…"){queue(box)}))
        top.add(status)
        val enable=JCheckBox("Switch skins automatically when songs change",enabled)
        enable.addActionListener{enabled=enable.isSelected;preferences.putBoolean("autoMusicSkin",enabled);last=null}
        top.add(enable)
        top.add(label("Artist overrides genre. Use Tag to assign a genre to an artist if Spotify omits it."))
        val kind=JComboBox(arrayOf("Artist","Genre","Tag"))
        val match=JTextField(track?.artist.orEmpty(),16)
        val skins=JComboBox(Skin.entries.map{it.title}.toTypedArray())
        val tag=JTextField(current?.genres?.firstOrNull().orEmpty(),14)
        val action=JPanel(CardLayout()).apply{add(skins,"Skin");add(tag,"Tag")}
        fun sync(){
            match.text=if(kind.selectedIndex==1)current?.genres?.firstOrNull().orEmpty() else track?.artist.orEmpty()
            (action.layout as CardLayout).show(action,if(kind.selectedIndex==2)"Tag" else "Skin")
        }
        kind.addActionListener {sync()}
        top.add(row(kind,match,label("→"),action))
        val list=JList<String>().apply{visibleRowCount=5}
        fun update(){list.setListData(rules.map{r ->
            val dest=if(r.kind=="Tag")r.value else Skin.entries.find{it.name==r.value}?.title?:r.value
            "  "+r.kind+"     "+r.match+"    →    "+dest
        }.toTypedArray())}
        fun key(r:Rule)=java.util.UUID.nameUUIDFromBytes((r.kind+"\t"+r.match.lowercase()).toByteArray()).toString()
        val add=button("Save rule"){
            val value=if(kind.selectedIndex==2)tag.text.trim() else Skin.entries[skins.selectedIndex].name
            val rule=Rule(kind.selectedItem.toString(),match.text.trim(),value)
            if(rule.match.isBlank() || value.isBlank() || listOf(rule.match,value).any{it.length>200 || '\t' in it})
                status.text="Enter an artist or genre and its matching target."
            else {
                store.put(key(rule),listOf(rule.kind,rule.match,rule.value).joinToString("\t"))
                rules.removeIf{key(it)==key(rule)}
                rules.add(rule);last=null;update()
                status.text=if(enabled)"Rule saved." else "Rule saved. Enable automatic switching to use it."
            }
        }
        val remove=button("Remove selected"){
            if(list.selectedIndex>=0){store.remove(key(rules.removeAt(list.selectedIndex)));last=null;update()}
        }
        top.add(row(add,remove))
        update()
        box.add(top,BorderLayout.NORTH)
        box.add(JScrollPane(list))
        XPDialog.show(owner,box,"Music   /   Timing and skins")
    }
    fun queue(owner:Component)=SpotifyQueue.open(owner)
}


/** Read-only queue. Only the public client ID persists. The bearer token stays in memory. */
internal object SpotifyQueue {
    private const val callback="http://127.0.0.1:47832/callback"
    @Volatile private var token:String?=null
    private class Expired : Exception()
    internal fun callbackCode(method:String,host:String?,uri:URI,state:String):String? {
        if(method!="GET" || host!="127.0.0.1:47832" || uri.rawPath!="/callback")return null
        val params=mutableMapOf<String,String>()
        try {
            for(pair in uri.rawQuery.orEmpty().split("&")){
                val name=URLDecoder.decode(pair.substringBefore('='),Charsets.UTF_8)
                if(name in params)return null
                params[name]=URLDecoder.decode(pair.substringAfter('=',""),Charsets.UTF_8)
            }
        } catch(e:IllegalArgumentException){return null}
        if(params["state"]!=state)return null
        if("error" in params)return ""
        return params["code"]?.takeIf{it.isNotBlank()}
    }
    private fun checkActive(){if(Thread.currentThread().isInterrupted)throw InterruptedException()}
    private fun random()=Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(48).also { SecureRandom().nextBytes(it) })
    private fun form(vararg values:Pair<String,String>)=values.joinToString("&"){(k,v)->k+"="+URLEncoder.encode(v,Charsets.UTF_8)}
    private fun request(url:String,body:String?=null,bearer:String?=null):com.fasterxml.jackson.databind.JsonNode {
        checkActive()
        val c=URI(url).toURL().openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects=false;c.connectTimeout=6000;c.readTimeout=9000;c.useCaches=false
            if(bearer!=null)c.setRequestProperty("Authorization","Bearer "+bearer)
            if(body!=null){
                c.requestMethod="POST";c.doOutput=true
                c.setRequestProperty("Content-Type","application/x-www-form-urlencoded")
                c.outputStream.use{it.write(body.toByteArray())}
            }
            when(c.responseCode){
                200 -> return c.inputStream.use { mapper.readTree(it.readNBytes(1024*1024)) }
                401 -> throw Expired()
                403 -> error("Spotify denied queue access. Check your account and app access.")
                429 -> error("Spotify rate limit. Please try again later.")
                204 -> error("Start Spotify playback and refresh.")
                else -> error("Spotify returned HTTP "+c.responseCode+". Check the app settings.")
            }
        } finally { c.disconnect() }
    }
    private fun authorize(client:String):String {
        val state=random()
        val verifier=random()
        val challenge=Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val code=CompletableFuture<String>()
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",47832),2)
        val result=try {
            server.createContext("/callback"){exchange->
                exchange.use {
                    val received=callbackCode(it.requestMethod,it.requestHeaders.getFirst("Host"),it.requestURI,state)
                    val valid=received!=null
                    val bytes=(if(valid)"Return to GameSense++ to see your connection status." else "Invalid request.").toByteArray()
                    it.responseHeaders.add("Cache-Control","no-store")
                    it.responseHeaders.add("Referrer-Policy","no-referrer")
                    it.responseHeaders.add("Content-Type","text/plain")
                    it.sendResponseHeaders(if(valid)200 else 400,bytes.size.toLong())
                    it.responseBody.use{out->out.write(bytes)}
                    if(received!=null)code.complete(received)
                }
            }
            server.start()
            checkActive()
            Desktop.getDesktop().browse(URI("https://accounts.spotify.com/authorize?"+form(
                "client_id" to client,"redirect_uri" to callback,"response_type" to "code",
                "state" to state,"code_challenge" to challenge,"code_challenge_method" to "S256",
                "scope" to "user-read-playback-state")))
            code.get(120,TimeUnit.SECONDS)
        } finally { server.stop(0) }
        check(result.isNotEmpty()){"Spotify authorization declined."}
        val response=request("https://accounts.spotify.com/api/token",form("grant_type" to "authorization_code",
            "code" to result,"redirect_uri" to callback,"client_id" to client,"code_verifier" to verifier))
        val access=response.path("access_token").asText("")
        check(access.isNotEmpty()){"Missing Spotify session."}
        return access
    }
    fun open(owner:Component){
        val box=JPanel(BorderLayout(5,6))
        val top=JPanel(GridLayout(0,1,2,2))
        val client=JTextField(preferences.get("queueClient",""),27)
        val connect=JButton("Connect")
        val refresh=JButton("Refresh")
        val forget=JButton("Forget")
        val dashboard=JButton("Spotify dashboard")
        val instructions=JTextField(callback).apply{isEditable=false}
        val status=label("Spotify developer app required. Authorization lasts for this session or until expiry.")
        val titles=JTextArea(10,50).apply{isEditable=false;font=font(13);text="Connect to request upcoming tracks. No client secret is needed."}
        top.add(label("Register this redirect URI on your Spotify app, then paste its public client ID."))
        top.add(JPanel(BorderLayout()).apply{add(instructions);add(dashboard,BorderLayout.EAST)})
        top.add(JPanel(FlowLayout(FlowLayout.LEFT)).apply{add(label("Client ID"));add(client);add(connect);add(refresh);add(forget)})
        top.add(status)
        box.add(top,BorderLayout.NORTH);box.add(JScrollPane(titles))
        var task:Thread?=null
        fun load(login:Boolean){
            val id=client.text.trim()
            if(login && !id.matches(Regex("[a-fA-F0-9]{32}"))){status.text="Enter a valid public Spotify client ID.";return}
            val session=if(login)null else token
            if(login){token=null;titles.text=""}
            status.text=if(login)"Approve read-only playback access in your browser." else "Getting the latest queue…"
            listOf(connect,refresh,client).forEach{it.isEnabled=false}
            forget.text="Cancel"
            task=thread(isDaemon=true,name="Spotify queue"){
                val worker=Thread.currentThread()
                val result=runCatching {
                    val access=if(login)authorize(id) else checkNotNull(session)
                    val list=request("https://api.spotify.com/v1/me/player/queue",bearer=access).path("queue")
                    access to list.take(50).mapIndexed { i,item->
                        val by=item.path("artists").joinToString(", "){it.path("name").asText()}
                        "  "+(i+1)+".   "+item.path("name").asText()+if(by.isBlank())"" else "   /   "+by
                    }.joinToString("\n").ifBlank{"The queue is empty."}
                }
                EventQueue.invokeLater {
                    if(worker!==task)return@invokeLater
                    task=null
                    forget.text="Forget"
                    if(login)result.onSuccess{(access,_)->preferences.put("queueClient",id);token=access}
                    if(result.exceptionOrNull() is Expired)token=null
                    listOf(connect,forget,client).forEach{it.isEnabled=true}
                    refresh.isEnabled=token!=null
                    status.text=when(val e=result.exceptionOrNull()){
                        null->"Up next   /   Refresh for changes. Session stays in memory only."
                        is Expired -> "Session expired. Connect again."
                        is IllegalStateException -> e.message
                        is TimeoutException -> "Authorization timed out. Connect again."
                        is BindException -> "Port 47832 is busy. Close other queue windows and retry."
                        else -> "Cannot reach Spotify. Check your connection and browser."
                    }
                    titles.text=result.getOrNull()?.second.orEmpty()
                    titles.caretPosition=0
                }
            }
        }
        dashboard.addActionListener{runCatching{Desktop.getDesktop().browse(URI("https://developer.spotify.com/dashboard"))}}
        connect.addActionListener{load(true)}
        refresh.isEnabled=token!=null
        refresh.addActionListener{load(false)}
        forget.addActionListener{
            if(task!=null){
                task?.interrupt(); task=null
                client.isEnabled=true;connect.isEnabled=true;refresh.isEnabled=token!=null
                forget.text="Forget"
                status.text="Canceled. You can close the Spotify sign-in tab."
                return@addActionListener
            }
            token=null;preferences.remove("queueClient");client.text="";titles.text="";refresh.isEnabled=false
            status.text="Session and client ID cleared on this PC."
        }
        if(token!=null)load(false)
        try { XPDialog.show(owner,box,"Spotify   /   Up next") } finally {task?.interrupt();task=null}
    }
}
