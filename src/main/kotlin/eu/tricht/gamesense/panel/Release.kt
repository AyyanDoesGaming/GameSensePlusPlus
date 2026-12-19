package eu.tricht.gamesense.panel

import eu.tricht.gamesense.mapper
import eu.tricht.gamesense.preferences
import java.awt.*
import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest
import java.util.HexFormat
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection
import javax.swing.*
import kotlin.concurrent.thread
import kotlin.system.exitProcess

internal object Release {
    const val version="2.1.0"
    const val repo="AyyanDoesGaming/GameSensePlusPlus"
    const val installer="GameSensePlusPlus-Setup-x64.exe"
    private val busy=AtomicBoolean()
    private val daily=Timer(3600000){ automaticCheck() }
    private val verifiedTag=Regex("v([0-9]{1,5})[.]([0-9]{1,5})[.]([0-9]{1,5})")
    internal data class Asset(val tag:String,val notes:String,val size:Long,val sha:String){
        val url get()="https://github.com/$repo/releases/download/$tag/$installer"
    }
    private fun newer(tag:String):Boolean {
        val remote=verifiedTag.matchEntire(tag)?.groupValues?.drop(1)?.map(String::toInt)?:return false
        val local=version.split('.').map(String::toInt)
        for(i in 0..2)if(remote[i]!=local[i])return remote[i]>local[i]
        return false
    }
    fun parse(json:String):Asset? {
        val root=mapper.readTree(json)
        val tag=root.path("tag_name").asText()
        if(root.path("draft").asBoolean() || root.path("prerelease").asBoolean() || !newer(tag))return null
        val file=root.path("assets").single{it.path("name").asText()==installer}
        val asset=Asset(tag,plainNotes(root.path("body").asText()),file.path("size").asLong(),file.path("digest").asText())
        require(file.path("browser_download_url").asText()==asset.url && asset.size in 1..250000000L &&
            asset.sha.matches(Regex("sha256:[a-fA-F0-9]{64}")))
        return asset
    }
    // The release page has banner images and download links. Keep the app prompt text-only.
    internal fun plainNotes(source:String)=source.lineSequence().map { it.trim() }
        .filterNot { it.startsWith("![") || it.startsWith("[![") || it.startsWith("**[") }
        .map { it.trimStart('#',' ').replace("**","").replace(Regex("""\[([^\]]+)]\([^)]+\)"""),"$1") }
        .joinToString("\n").trim().take(2200)
    fun automatic()=preferences.getBoolean("releaseChecks",false)
    fun enable(on:Boolean){ preferences.putBoolean("releaseChecks",on);start() }
    fun start(){
        daily.stop()
        if(automatic()){ daily.initialDelay=30000;daily.start() }
    }
    private fun automaticCheck(){
        if(automatic() && System.currentTimeMillis()-preferences.getLong("checkedAt",0)>86400000L)checkNow(false)
    }
    private fun connect(url:String):HttpsURLConnection {
        var uri=URI(url)
        repeat(4){
            require(uri.scheme=="https" && uri.host in setOf("api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com"))
            val c=uri.toURL().openConnection() as HttpsURLConnection
            c.connectTimeout=8000;c.readTimeout=20000;c.instanceFollowRedirects=false
            c.setRequestProperty("User-Agent","GameSensePlusPlus/$version")
            val code=c.responseCode
            if(code==200)return c
            val next=c.getHeaderField("Location")
            c.disconnect()
            if(code==404)throw java.io.FileNotFoundException()
            require(code in 300..399 && next!=null)
            uri=uri.resolve(next)
        }
        error("Too many redirects")
    }
    private fun download(a:Asset):java.io.File {
        val dir=Files.createTempDirectory("GameSensePlusPlus-")
        val file=dir.resolve(installer)
        try {
            val sha=MessageDigest.getInstance("SHA-256")
            val c=connect(a.url)
            try {
                c.inputStream.use { input ->
                    Files.newOutputStream(file,java.nio.file.StandardOpenOption.CREATE_NEW).use { output ->
                        var count=0L
                        val buf=ByteArray(65536)
                        while(true){
                            val n=input.read(buf)
                            if(n<0)break
                            count+=n;require(count<=a.size)
                            sha.update(buf,0,n);output.write(buf,0,n)
                        }
                        require(count==a.size && a.sha.equals("sha256:"+HexFormat.of().formatHex(sha.digest()),true))
                    }
                }
            } finally { c.disconnect() }
            return file.toFile()
        }catch(e:Exception){
            Files.deleteIfExists(file);Files.deleteIfExists(dir);throw e
        }
    }
    private fun message(text:String)=JOptionPane.showMessageDialog(null,text,"GameSense++ updates",JOptionPane.INFORMATION_MESSAGE)
    private fun offer(a:Asset){
        val body=JPanel(BorderLayout(5,8))
        body.add(label("GameSense++ ${a.tag}    /    ${a.size/1048576} MB    /    Windows x64 setup"),BorderLayout.NORTH)
        body.add(JScrollPane(JTextArea(a.notes,9,45).apply{lineWrap=true;wrapStyleWord=true;isEditable=false;caretPosition=0}))
        body.add(label("Unsigned setup. Portable users can download the ZIP from Releases."),BorderLayout.SOUTH)
        when(XPDialog.show(null,body,"Update available",listOf("Download","Releases","Later"))){
            0->{
                if(!busy.compareAndSet(false,true))return
                thread(isDaemon=true,name="Download release"){
                    val file=runCatching{download(a)}.getOrNull()
                    busy.set(false)
                    EventQueue.invokeLater{
                        if(file==null)message("Download or verification failed. No update was started.")
                        else if(JOptionPane.showConfirmDialog(null,"SHA-256 matches GitHub. Exit GameSense++ and open the installer?\nSetup installs a separate copy if you use a portable folder.","Install ${a.tag}",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
                            try{ProcessBuilder(file.absolutePath).start();exitProcess(0)}
                            catch(e:Exception){message("Could not launch setup. Download it from Releases.")}
                        }else {file.delete();file.parentFile.delete()}
                    }
                }
            }
            1->releases()
        }
    }
    private fun releases(){runCatching{Desktop.getDesktop().browse(URI("https://github.com/$repo/releases"))}.onFailure{message("Visit github.com/$repo/releases")}}
    fun checkNow(manual:Boolean){
        if(!busy.compareAndSet(false,true)){if(manual)message("An update check or download is already running.");return}
        thread(isDaemon=true,name="Check releases"){
            val result=runCatching {
                val c=connect("https://api.github.com/repos/$repo/releases/latest")
                try {
                    val bytes=c.inputStream.use{it.readNBytes(1000001)}
                    require(bytes.size<=1000000)
                    parse(String(bytes,Charsets.UTF_8))
                } finally {c.disconnect()}
            }
            busy.set(false)
            preferences.putLong("checkedAt",System.currentTimeMillis())
            EventQueue.invokeLater{
                if(!manual && !automatic())return@invokeLater
                val a=result.getOrNull()
                if(a!=null)offer(a) else if(manual)message(when {
                    result.exceptionOrNull() is java.io.FileNotFoundException -> "No public stable release is available yet."
                    result.isFailure -> "Could not verify the latest release. Try again later."
                    else -> "GameSense++ $version is up to date."
                })
            }
        }
    }
    fun open(owner:Component?){
        val body=JPanel(GridLayout(0,1,3,5))
        val auto=JCheckBox("Check automatically once a day",automatic())
        auto.addActionListener{enable(auto.isSelected)}
        body.add(label("GameSense++ $version    /    Stable channel"))
        body.add(auto)
        body.add(label("Checks GitHub Releases. You approve each download and installation."))
        body.add(label("The installer is checked against GitHub's SHA-256 digest."))
        when(XPDialog.show(owner,body,"Software updates",listOf("Check now","Releases","Done"))){
            0->checkNow(true)
            1->releases()
        }
    }
}
