package eu.tricht.gamesense.visual

import com.sun.jna.*
import com.sun.jna.ptr.*
import eu.tricht.gamesense.mapper
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.File
import java.io.RandomAccessFile
import java.net.*
import kotlin.math.roundToInt

/** Optional read-only telemetry. Never inject into a game or start a capture utility. */
internal class Hardware(private val csv:String, private val lhm:Boolean) {
    internal interface Times:Library {
        fun GetSystemTimes(idle:LongByReference,kernel:LongByReference,user:LongByReference):Int
    }
    internal interface Nvml:Library {
        fun nvmlInit_v2():Int
        fun nvmlDeviceGetHandleByIndex_v2(index:Int,handle:PointerByReference):Int
        fun nvmlDeviceGetTemperature(handle:Pointer,sensor:Int,result:IntByReference):Int
        fun nvmlDeviceGetUtilizationRates(handle:Pointer,result:Pointer):Int
        fun nvmlShutdown():Int
    }
    private val times by lazy { Native.load("kernel32",Times::class.java) }
    private var lastIdle=0L
    private var lastTotal=0L
    private fun cpu():Int? {
        val idle=LongByReference()
        val kernel=LongByReference()
        val user=LongByReference()
        if(times.GetSystemTimes(idle,kernel,user)==0)return null
        val total=kernel.value+user.value
        val span=total-lastTotal
        val result=if(lastTotal==0L || span<=0)null else (100.0*(1.0-(idle.value-lastIdle).toDouble()/span)).roundToInt().coerceIn(0,100)
        lastIdle=idle.value
        lastTotal=total
        return result
    }
    private val nvml by lazy {
        val file=File(System.getenv("SystemRoot"),"System32/nvml.dll")
        if(file.isFile)runCatching{Native.load(file.absolutePath,Nvml::class.java)}.getOrNull() else null
    }
    private fun gpu(out:MutableMap<String,Int>){
        val api=nvml?:return
        if(api.nvmlInit_v2()!=0)return
        try{
            val ptr=PointerByReference()
            if(api.nvmlDeviceGetHandleByIndex_v2(0,ptr)!=0)return
            val temp=IntByReference()
            if(api.nvmlDeviceGetTemperature(ptr.value,0,temp)==0)out["gpuTemp"]=temp.value
            Memory(8).use { util ->
                if(api.nvmlDeviceGetUtilizationRates(ptr.value,util)==0)out["gpu"]=util.getInt(0)
            }
        } finally {api.nvmlShutdown()}
    }
    private fun localSensors(out:MutableMap<String,Int>){
        val conn=URI("http://127.0.0.1:8085/data.json").toURL().openConnection(Proxy.NO_PROXY) as HttpURLConnection
        try{
            conn.instanceFollowRedirects=false
            conn.connectTimeout=400;conn.readTimeout=600
            if(conn.responseCode==200){
                val bytes=conn.inputStream.use{it.readNBytes(1048577)}
                if(bytes.size<=1048576)decodeSensors(String(bytes,Charsets.UTF_8)).forEach{(key,value)->out.putIfAbsent(key,value)}
            }
        }finally{conn.disconnect()}
    }

    private val screen=BufferedImage(128,40,BufferedImage.TYPE_BYTE_BINARY)
    fun read():Pair<String,IntArray>{
        val values=mutableMapOf<String,Int>()
        runCatching{ cpu()?.let{values["cpu"]=it} }
        runCatching{ gpu(values) }
        if(lhm)runCatching{ localSensors(values) }
        val fps=if(csv.isBlank())null else runCatching{frameRate(File(csv),System.currentTimeMillis())}.getOrNull()
        fun line(name:String,key:String)="$name ${values[key]?:"--"}%   ${values[key+"Temp"]?:"--"}°C"
        val lines=listOf(line("CPU","cpu"),line("GPU","gpu"),"FPS ${fps?:"--"}")
        val pen=screen.createGraphics()
        try {
            pen.color=Color.BLACK;pen.fillRect(0,0,128,40)
            pen.color=Color.WHITE;pen.font=Font("Monospaced",Font.BOLD,11)
            lines.forEachIndexed { i,text->pen.drawString(text,3,10+i*13) }
        }finally{pen.dispose()}
        val bytes=(screen.raster.dataBuffer as DataBufferByte).data
        return lines.joinToString("   /   ") to IntArray(640){bytes[it].toInt() and 255}
    }
    companion object {
        @Volatile var pixels:IntArray?=null
        private val number=Regex("-?[0-9]+(?:[.,][0-9]+)?")
        fun decodeSensors(json:String):Map<String,Int>{
            val values=mutableMapOf<String,Int>()
            fun parse(node:com.fasterxml.jackson.databind.JsonNode){
                val title=node.path("Text").asText().lowercase()
                val raw=node.path("Value").asText()
                val value=number.find(raw)?.value?.replace(',','.')?.toDoubleOrNull()
                val key=when{
                    title in listOf("cpu package","core average","cpu (tctl/tdie)","cpu core (tctl/tdie)","cpu die (average)") ->"cpu"
                    title=="gpu core"->"gpu"
                    else->null
                }
                if(key!=null && value!=null){
                    if(raw.contains("°C"))values.putIfAbsent(key+"Temp",value.roundToInt())
                    if(raw.contains("°F"))values.putIfAbsent(key+"Temp",((value-32)*5/9).roundToInt())
                    if(raw.contains("%") && key=="gpu")values.putIfAbsent("gpu",value.roundToInt())
                }
                node.path("Children").forEach{ parse(it) }
            }
            parse(mapper.readTree(json))
            return values
        }

        // Read only a bounded tail of an existing log. Reject stale or multi-app data.
        fun frameRate(file:File,now:Long):Int? {
            if(!file.isFile || file.extension.lowercase()!="csv" || now-file.lastModified() !in 0L..5000L)return null
            RandomAccessFile(file,"r").use{ f->
                val bytes=ByteArray(minOf(65536L,f.length()).toInt())
                f.readFully(bytes)
                val header=String(bytes,Charsets.UTF_8).substringBefore('\n').split(',').map{it.trim().trim('"','\uFEFF')}
                val at=header.indexOfFirst{it.equals("MsBetweenPresents",true) || it.equals("FrameTime",true)}
                if(at<0)return null
                if(f.length()>bytes.size){f.seek(f.length()-bytes.size);f.readFully(bytes)}
                val app=header.indexOfFirst { it.equals("Application",true) }
                val pid=header.indexOfFirst { it.equals("ProcessID",true) }
                val swap=header.indexOfFirst { it.equals("SwapChainAddress",true) }
                var process:String?=null
                val durations=ArrayDeque<Double>()
                for(line in String(bytes,Charsets.UTF_8).lineSequence().drop(1)) {
                    val fields=line.split(',')
                    if(fields.size!=header.size)continue
                    val duration=fields[at].trim().trim('"').toDoubleOrNull()?.takeIf{n->n>0 && n.isFinite()}?:continue
                    val source=listOfNotNull(fields.getOrNull(app),fields.getOrNull(pid),fields.getOrNull(swap)).joinToString(",")
                    if(process!=null && process!=source)return null
                    process=source
                    if(durations.size==120)durations.removeFirst()
                    durations.addLast(duration)
                }
                return if(durations.isEmpty())null else (1000.0/durations.average()).roundToInt().takeIf{it in 1..9999}
            }
        }
    }
}
