package eu.tricht.gamesense.panel

import eu.tricht.gamesense.live.Lyrics
import eu.tricht.gamesense.live.Sample
import eu.tricht.gamesense.mapper
import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.visual.Visualizer
import java.awt.*
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.*
import java.time.LocalDate
import java.util.concurrent.Executors
import javax.swing.*
import javax.swing.filechooser.FileNameExtensionFilter
import javax.imageio.ImageIO

internal data class SongTotal(var title:String="",var artist:String="",var millis:Long=0,var plays:Int=0)
internal data class SavedLine(var title:String="",var artist:String="",var text:String="",var position:Long=0,var date:String="")
internal fun mediaTime(ms:Long)="%d:%02d".format(ms/60000,ms/1000%60)
internal fun Sample.elapsed(now:Long)=(position+if(paused)0 else now-at).coerceIn(0,track.lengthMs.coerceAtLeast(0))

/** Single writer. Daily aggregates only, never a playback event log. */
internal class LocalMusic(private val root:File) {
    private var last:Sample?=null
    private var lastPlayed:eu.tricht.gamesense.live.Track?=null
    private var previousAt=0L
    private var day:LocalDate?=null
    private val totals=mutableMapOf<Pair<String,String>,SongTotal>()
    private var dirty=false
    private var lastWrite=0L
    private val filename=Regex("""\d{4}-\d{2}-\d{2}\.json""")
    private val bookmarks get()=File(root,"bookmarks.json")
    private fun write(file:File,rows:Collection<*>){
        Files.createDirectories(root.toPath())
        val tmp=Files.createTempFile(root.toPath(),"new-",".tmp")
        try {
            mapper.writeValue(tmp.toFile(),rows)
            Files.move(tmp,file.toPath(),REPLACE_EXISTING,ATOMIC_MOVE)
        } finally { Files.deleteIfExists(tmp) }
    }
    private fun read(file:File)=if(file.exists())mapper.readValue(file,Array<SongTotal>::class.java).toList() else emptyList()
    fun flush(){
        if(!dirty)return
        write(File(root,"$day.json"),totals.values)
        dirty=false
    }
    fun pause(){last=null;lastPlayed=null;flush()}
    fun record(s:Sample?,now:Long,date:LocalDate){
        val prev=last
        val delta=now-previousAt
        previousAt=now
        last=s
        if(s==null || s.paused){
            if(s==null)lastPlayed=null
            if(dirty)flush()
            return
        }
        if(!date.equals(day)){
            flush()
            val rows=read(File(root,"$date.json"))
            totals.clear()
            rows.forEach{totals[it.title to it.artist]=it}
            day=date
        }
        val key=s.track.title to s.track.artist
        val row=totals.getOrPut(key){SongTotal(s.track.title,s.track.artist)}
        val same=prev?.track==s.track
        val loop=same && !prev.paused && prev.position>prev.track.lengthMs-4000 && s.position<3500 && prev.position>s.position
        val newPlay=lastPlayed!=s.track || loop
        if(newPlay)row.plays++
        lastPlayed=s.track
        if(same && !prev.paused && delta in 1..5000)row.millis+=delta
        dirty=true
        if(newPlay || now-lastWrite>=30000){flush();lastWrite=now}
    }
    private fun files()=root.listFiles()?.filter{it.isFile && filename.matches(it.name)}.orEmpty()
    fun history(days:Int,today:LocalDate=LocalDate.now()):List<SongTotal>{
        flush()
        val start=if(days>0)today.minusDays(days-1L) else LocalDate.MIN
        val sum=mutableMapOf<Pair<String,String>,SongTotal>()
        for(file in files()){
            val date=LocalDate.parse(file.nameWithoutExtension)
            if(date !in start..today)continue
            for(row in read(file)){
                val dest=sum.getOrPut(row.title to row.artist){ SongTotal(row.title,row.artist) }
                dest.millis+=row.millis;dest.plays+=row.plays
            }
        }
        return sum.values.sortedByDescending{it.millis}
    }
    fun clear(){
        dirty=false;last=null;lastPlayed=null;day=null;totals.clear()
        files().forEach{Files.delete(it.toPath())}
    }
    fun lines():List<SavedLine> = if(!bookmarks.exists())emptyList() else mapper.readValue(bookmarks,Array<SavedLine>::class.java).toList()
    fun save(line:SavedLine):Boolean {
        val existing=lines()
        if(existing.any { it.title==line.title && it.artist==line.artist && it.text==line.text && kotlin.math.abs(it.position-line.position)<4000 })return false
        write(bookmarks,listOf(line)+existing)
        return true
    }
    fun remove(line:SavedLine)=write(bookmarks,lines()-line)
}

internal object MusicLibrary {
    @Volatile var enabled=preferences.getBoolean("listeningStats",false)
        private set
    private val store by lazy {LocalMusic(File(System.getenv("LOCALAPPDATA")?:System.getProperty("user.home"),"GameSensePlus/library"))}
    private val worker by lazy {
        val io=Executors.newSingleThreadExecutor { r->Thread(r,"Local music library").apply{isDaemon=true} }
        Runtime.getRuntime().addShutdownHook(Thread({
            runCatching { io.submit { store.flush() }.get(2,java.util.concurrent.TimeUnit.SECONDS) }
        },"Save local music totals"))
        io
    }
    private var error:String?=null
    private val timer=Timer(2000){
        if(enabled){
            val now=nowMs()
            val sample=Lyrics.playback(now)
            val date=LocalDate.now()
            worker.execute {
                runCatching {store.record(sample,now,date)}.onFailure {
                    EventQueue.invokeLater { if(enabled){setEnabled(false);error="Recording stopped. Check local storage."} }
                }
            }
        }
    }
    fun start(){
        if(enabled && !timer.isRunning)timer.start()
    }
    private fun setEnabled(on:Boolean){
        preferences.putBoolean("listeningStats",on)
        enabled=on
        if(on){error=null;start()}else{
            timer.stop()
            worker.execute {runCatching{store.pause()}.onFailure{EventQueue.invokeLater{error="Unable to save listening history."}}}
        }
        Visualizer.refresh()
    }
    private fun notify(owner:Component?,msg:String){
        JOptionPane.showMessageDialog(owner,msg,"GameSense++  /  Music library",JOptionPane.INFORMATION_MESSAGE)
    }
    private fun <T> run(owner:Component?,action:()->T,done:(T)->Unit){
        worker.execute{
            val result=runCatching(action)
            EventQueue.invokeLater {result.fold(done){notify(owner,"Unable to read or write the file. Check its location and permissions.")}}
        }
    }
    fun bookmark(owner:Component?)=saveLine(owner){notify(owner,it)}
    private fun saveLine(owner:Component?,done:(String)->Unit){
        val now=nowMs()
        val s=Lyrics.playback(now)
        val line=Lyrics.verse(now)?.current
        if(s==null || line.isNullOrBlank()){done("Play a song with a synced lyric line first.");return}
        val item=SavedLine(s.track.title,s.track.artist,line,s.elapsed(now),LocalDate.now().toString())
        run(owner,{store.save(item)}){done(if(it)"Saved at "+mediaTime(item.position) else "This lyric is already saved.")}
    }
    fun export(owner:Component?){
        val now=nowMs()
        val sample=Lyrics.playback(now)?:return notify(owner,"Start a track in Spotify desktop first.")
        val skin=Window.getWindows().filterIsInstance<JFrame>().firstNotNullOfOrNull{(it.contentPane as? Mini.Deck)?.skin}
            ?: Mini.Skin.entries.find{it.name==preferences.get("deck","")}?:Mini.Skin.NIGHT
        val album=Lyrics.image(sample.track)
        val chooser=JFileChooser().apply{
            dialogTitle="Save now playing card on this PC"
            fileFilter=FileNameExtensionFilter("PNG image","png")
            selectedFile=File("GameSense-Now-Playing.png")
        }
        if(chooser.showSaveDialog(owner)!=JFileChooser.APPROVE_OPTION)return
        val chosen=chooser.selectedFile
        val file=if(chosen.extension.equals("png",true))chosen else File(chosen.parentFile,chosen.name+".png")
        if(file.exists() && JOptionPane.showConfirmDialog(owner,"Replace the selected PNG?","Confirm",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return
        run(owner,{
            val image=ListeningCard.render(sample.track,sample.elapsed(now),skin,album)
            val temp=Files.createTempFile(file.absoluteFile.parentFile.toPath(),"gamess-",".png")
            try {
                check(ImageIO.write(image,"png",temp.toFile()))
                Files.move(temp,file.toPath(),REPLACE_EXISTING)
            } finally {Files.deleteIfExists(temp)}
        }){notify(owner,"PNG saved to "+file.absolutePath)}
    }

    fun open(owner:Component?){
        val body=JPanel(BorderLayout(4,6))
        val tabs=JTabbedPane()
        val stats=JPanel(BorderLayout(5,4))
        val favorites=JPanel(BorderLayout(5,4))
        val status=label(error?:"Only on this PC. A song change or repeat counts as a play.")
        val tracking=JCheckBox("Record listening statistics",enabled)
        val ranges=JComboBox(arrayOf("Today","Last 7 days","Last 30 days","All history"))
        fun row(vararg c:Component)=JPanel(FlowLayout(FlowLayout.LEFT,4,0)).apply{c.forEach{add(it)}}
        fun button(text:String,click:()->Unit)=JButton(text).apply{addActionListener{click()}}
        val numbers=JTextArea(10,46).apply{font=Font("Consolas",Font.PLAIN,14);isEditable=false}
        fun length(ms:Long)=if(ms<3600000)mediaTime(ms) else "%d:%02d:%02d".format(ms/3600000,ms/60000%60,ms/1000%60)
        fun refresh(){
            val span=intArrayOf(1,7,30,0)[ranges.selectedIndex]
            run(body,{store.history(span)}){rows->
                val artists=rows.groupBy{it.artist}
                numbers.text=buildString{
                    appendLine("  "+length(rows.sumOf{it.millis})+" played   /   "+rows.sumOf{it.plays}+" plays   /   "+rows.size+" tracks   /   "+artists.size+" artists")
                    if(rows.isEmpty())appendLine("\n  Enable recording and play music to see results here.")
                    else{
                        appendLine("\n  TOP ARTISTS")
                        artists.entries.sortedByDescending{it.value.sumOf{r->r.millis}}.take(10).forEach{(artist,songs)->
                            appendLine("  %8s   %3d plays   %s".format(length(songs.sumOf{it.millis}),songs.sumOf{it.plays},artist))
                        }
                        appendLine("\n  TRACKS")
                        rows.forEach{appendLine("  %8s   %3d plays   %s — %s".format(length(it.millis),it.plays,it.title,it.artist))}
                    }
                }
                numbers.caretPosition=0
            }
        }
        tracking.addActionListener{
            setEnabled(tracking.isSelected)
            status.text=if(enabled)"Recording local totals every two seconds." else "Recording off. Use Clear history to delete saved totals."
        }
        ranges.addActionListener{refresh()}
        stats.add(row(tracking,ranges,button("Refresh"){refresh()},button("Clear history"){
            if(JOptionPane.showConfirmDialog(body,"Delete all listening totals? Saved lyrics will stay.","Clear history",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)
                run(body,{store.clear()}){refresh();status.text=if(enabled)"History cleared. Recording is still on." else "History cleared."}
        }),BorderLayout.NORTH)
        stats.add(JScrollPane(numbers))
        var saved=emptyList<SavedLine>()
        val list=JList<String>().apply{visibleRowCount=6;selectionMode=ListSelectionModel.SINGLE_SELECTION}
        val detail=JTextArea(4,48).apply{isEditable=false;lineWrap=true;wrapStyleWord=true;font=font(14)}
        list.addListSelectionListener{
            val line=saved.getOrNull(list.selectedIndex)
            detail.text=if(line==null)"" else line.date+"   /   "+mediaTime(line.position)+"   /   "+line.artist+" — "+line.title+"\n\n"+line.text
            detail.caretPosition=0
        }
        fun loadLines(){
            run(body,{store.lines()}){rows->
                saved=rows
                list.setListData(rows.map{"  "+mediaTime(it.position)+"    "+it.title+" — "+it.artist+"    /    "+it.text}.toTypedArray())
                if(rows.isNotEmpty())list.selectedIndex=0 else detail.text="Save a synced lyric to keep the line and its song timestamp."
            }
        }
        favorites.add(row(button("Save current lyric"){saveLine(body){status.text=it;loadLines()}},button("Remove selected"){
            val line=saved.getOrNull(list.selectedIndex)
            if(line!=null)run(body,{store.remove(line)}){status.text="Saved lyric removed.";loadLines()}
        }),BorderLayout.NORTH)
        favorites.add(JScrollPane(list))
        favorites.add(JScrollPane(detail),BorderLayout.SOUTH)
        tabs.addTab("Listening history",stats)
        tabs.addTab("Favorite lyrics",favorites)
        tabs.preferredSize=Dimension(570,305)
        body.add(row(button("Save now playing PNG…"){export(body)},label("Includes the song, artist and current skin.")),BorderLayout.NORTH)
        body.add(tabs)
        body.add(status,BorderLayout.SOUTH)
        refresh();loadLines()
        XPDialog.show(owner,body,"Music library")
    }
}
