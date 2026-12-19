package eu.tricht.gamesense.panel

import com.sun.jna.*
import java.awt.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.swing.*

internal object Performance {
    internal interface Win : Library {
        fun GetActiveProcessorCount(group:Short):Int
        fun OpenProcess(access:Int, inherit:Int, id:Int):Pointer?
        fun K32GetProcessMemoryInfo(handle:Pointer, info:Pointer, bytes:Int):Int
        fun CloseHandle(handle:Pointer):Int
    }
    private val win by lazy { Native.load("kernel32", Win::class.java) }
    data class Sample(val at:Long,val times:Map<Long,Long>,val memory:Double,val privateRam:Boolean,val missed:Int)
    // Windows x64 PROCESS_MEMORY_COUNTERS_EX2. Older Windows builds return only the basic fields.
    fun sample():Sample {
        val root=ProcessHandle.current()
        val processes=root.descendants().use { it.toList() } + root
        val times=mutableMapOf<Long,Long>()
        var privateBytes=0L
        var working=0L
        var missed=0
        var full=true
        Memory(96).use { buf ->
            for(p in processes){
                val cpu=p.info().totalCpuDuration().orElse(null)
                val handle=win.OpenProcess(0x410,0,p.pid().toInt())
                if(handle==null || cpu==null){
                    if(handle!=null)win.CloseHandle(handle)
                    missed++
                    continue
                }
                try {
                    buf.clear()
                    buf.setLong(80,-1)
                    buf.setInt(0,96)
                    if(win.K32GetProcessMemoryInfo(handle,buf,96)==0){
                        buf.setInt(0,72)
                        if(win.K32GetProcessMemoryInfo(handle,buf,72)==0){missed++;continue}
                        full=false
                    }
                    working+=buf.getLong(16)
                    val own=buf.getLong(80)
                    if(own<0)full=false else privateBytes+=own
                    times[p.pid()]=cpu.toNanos()
                } finally {win.CloseHandle(handle)}
            }
        }
        check(times.isNotEmpty())
        return Sample(System.nanoTime(),times,(if(full)privateBytes else working)/1048576.0,full,missed)
    }
    fun percent(a:Sample,b:Sample,cores:Int):Double {
        val delta=b.times.entries.sumOf { (id,t)->(t-(a.times[id]?:t)).coerceAtLeast(0L) }
        return (100.0*delta/(b.at-a.at).coerceAtLeast(1)/cores.coerceAtLeast(1)).coerceIn(0.0,100.0)
    }
    class Tracker {
        private var worker:java.util.concurrent.ScheduledExecutorService?=null
        val running get()=worker!=null
        fun stop(){worker?.shutdownNow();worker=null}
        fun start(report:(Sample?,Double?)->Unit){
            if(running)return
            val job=Executors.newSingleThreadScheduledExecutor { r -> Thread(r,"GameSense performance").apply{isDaemon=true} }
            worker=job
            var previous:Sample?=null
            job.scheduleWithFixedDelay({
                try {
                    val s=sample()
                    val cpu=previous?.let { percent(it,s,win.GetActiveProcessorCount((-1).toShort())) }
                    previous=s
                    EventQueue.invokeLater { if(worker===job)report(s,cpu) }
                } catch(e:Exception) {
                    EventQueue.invokeLater { if(worker===job){stop();report(null,null)} }
                } catch(e:LinkageError) {
                    EventQueue.invokeLater { if(worker===job){stop();report(null,null)} }
                }
            },0,2,TimeUnit.SECONDS)
        }
    }
    fun open(owner:Component){
        val tracker=Tracker()
        val body=JPanel(BorderLayout(6,8))
        val status=label("Off    /    No samples collected")
        val cpu=label("CPU    —")
        val ram=label("Memory    —")
        val series=ArrayDeque<Pair<Double,Double>>()
        val plot=object:Surface(){
            init{preferredSize=Dimension(420,110)}
            override fun draw(g:Graphics2D)=with(g){
                color=Color(0x09192e);fillRect(0,0,width,height)
                color=Color(0x16334a)
                for(x in 0..width step 14)drawLine(x,0,x,height)
                for(y in 0..height step 11)drawLine(0,y,width,y)
                fun line(tint:Int,min:Double,metric:(Pair<Double,Double>)->Double){
                    color=Color(tint);stroke=BasicStroke(2f)
                    val scale=maxOf(min,series.maxOfOrNull(metric)?:0.0)
                    var x=width-5
                    var y=-1
                    for(item in series.reversed()){
                        val next=height-5-((height-10)*metric(item)/scale).toInt()
                        if(y>=0)drawLine(x+14,y,x,next)
                        fillOval(x-2,next-2,4,4)
                        y=next;x-=14
                    }
                }
                line(0x6fff91,1.0){it.first}
                line(0x58cdff,200.0){it.second}
            }
        }
        val toggle=JCheckBox("Track GameSense++ and its helpers")
        val header=JPanel(GridLayout(0,1,0,3))
        listOf(toggle,cpu,ram).forEach{header.add(it)}
        val footer=JPanel(GridLayout(0,1,0,3))
        footer.add(status)
        footer.add(label("Green CPU and blue memory scale separately. Last 60 seconds."))
        footer.add(label("Closing this window stops tracking and clears the history."))
        body.add(header,BorderLayout.NORTH);body.add(plot);body.add(footer,BorderLayout.SOUTH)
        toggle.addActionListener {
            series.clear();plot.repaint()
            cpu.text="CPU    —";ram.text="Memory    —"
            if(!toggle.isSelected){
                tracker.stop()
                status.text="Off    /    No samples retained"
            } else {
                status.text="Starting…"
                tracker.start { s,p ->
                    if(s==null){
                        toggle.isSelected=false
                        status.text="Tracking stopped. Windows counters unavailable."
                    } else {
                        if(p!=null){
                            if(series.size==30)series.removeFirst()
                            series.addLast(p to s.memory)
                            cpu.text="CPU    %.2f%%     /     Average %.2f%%".format(p,series.map{it.first}.average())
                            plot.repaint()
                        }
                        ram.text=(if(s.privateRam)"Private RAM" else "Working sets including shared memory")+"    %.1f MB".format(s.memory)
                        status.text="%d processes    /    Every 2 seconds".format(s.times.size)+if(s.missed>0)"    /    ${s.missed} unavailable" else ""
                    }
                }
            }
        }
        try { XPDialog.show(owner,body,"Performance tracker") } finally { tracker.stop();series.clear() }
    }
}
