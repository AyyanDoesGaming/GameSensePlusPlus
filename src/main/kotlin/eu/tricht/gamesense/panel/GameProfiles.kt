package eu.tricht.gamesense.panel

import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.visual.Hardware
import java.awt.*
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import javax.swing.*
import javax.swing.filechooser.FileNameExtensionFilter

internal data class GameRule(val executable:String,val profile:String,val focus:Boolean=false){
    override fun toString()="$executable   /   "+profile.ifBlank{"Gaming mode only"}+if(focus)"   /   Focus" else ""
    fun encode()=executable+"\t"+profile+if(focus)"\tfocus" else ""
    companion object {
        fun decode(line:String):GameRule?{
            val parts=line.split('\t')
            return if(parts.size<2)null else GameRule(parts[0],parts[1],parts.getOrNull(2)=="focus")
        }
    }
}

internal object GameProfiles {
    private val store by lazy { ProfileStore(preferences) }
    private var worker:ScheduledExecutorService?=null
    private var active:GameRule?=null
    @Volatile var focused=false
        private set

    @Volatile private var sensorText="Off"
    private fun rules()=preferences.get("gameRules","").lineSequence().mapNotNull{
        GameRule.decode(it)
    }.toList()
    internal fun choose(rules:List<GameRule>,running:Set<String>)=
        rules.firstOrNull { it.executable.lowercase() in running }

    private fun change(next:GameRule?,force:Boolean=false) {
        if(active==next && !force)return
        if(next==null){
            store.restoreGame()?.let {
                Settings.toggle("gaming",it)
                Options.applyProfile()
            }
        } else {
            if(active!=null)store.restoreGame()?.let {
                Settings.toggle("gaming",it)
                Options.applyProfile()
            }
            val load=next.profile.isNotBlank() && store.names().any{it.equals(next.profile,true)}
            store.beginGame(load)
            if(load){
                store.load(next.profile)
                Options.applyProfile()
            }
            Settings.toggle("gaming",true)
        }
        active=next
        if(focused!=(next?.focus==true)){
            GameData.focus(next?.takeIf { it.focus }?.executable?.dropLast(4))
            focused=next?.focus==true
            DesktopLayers.focusChanged()
        } else if(focused)GameData.focus(next?.executable?.dropLast(4))
    }

    // The only sampler runs when explicitly enabled. Process paths never leave the PC.
    fun start(){
        GameData.start()
        worker?.shutdownNow()
        worker=null
        Hardware.pixels=null
        sensorText="Off"

        val list=rules()
        val detect=preferences.getBoolean("gameDetect",false) && list.isNotEmpty()
        // Keep the current session intact if only hardware settings changed.
        // On first launch, recover any interrupted session before detecting games.
        val current=active
        if(!detect || current==null || current !in list)change(null,true)

        val sensors=preferences.getBoolean("hardwareOled",false)
        if(!sensors && !detect)return
        val csv=preferences.get("fpsCsv","")
        val lhm=preferences.getBoolean("lhmLocal",false)
        val job=Executors.newSingleThreadScheduledExecutor { r->Thread(r,"GameSense game profiles").apply{isDaemon=true} }
        worker=job
        if(detect)job.scheduleWithFixedDelay({
            runCatching {
                val names=ProcessHandle.allProcesses().use { stream ->
                    stream.map { File(it.info().command().orElse("")).name.lowercase() }.toList().toSet()
                }
                val match=choose(list,names)
                EventQueue.invokeLater { if(worker===job)change(match) }
            }
        },0,4,TimeUnit.SECONDS)
        if(sensors){
            sensorText="Starting..."
            val reader=Hardware(csv,lhm)
            job.scheduleWithFixedDelay({
                val result=runCatching{ reader.read() }.getOrNull()
                EventQueue.invokeLater {
                    if(worker===job){
                        sensorText=result?.first ?: "Sensors unavailable"
                        Hardware.pixels=result?.second
                    }
                }
            },0,2,TimeUnit.SECONDS)
        }
    }

    fun open(owner:Component?){
        val pane=JPanel().apply {layout=BoxLayout(this,BoxLayout.Y_AXIS)}
        val entries=DefaultListModel<GameRule>().apply{rules().forEach{addElement(it)}}
        val list=JList(entries).apply{visibleRowCount=4;selectionMode=ListSelectionModel.SINGLE_SELECTION}
        val detect=JCheckBox("Automatically enable Gaming mode for these games",preferences.getBoolean("gameDetect",false))
        val exeField=JTextField(18)
        val focus=JCheckBox("Focus mode for this game")
        val profile=JComboBox((listOf("Gaming mode only")+store.names()).toTypedArray())
        val sensors=JCheckBox("Show hardware on both OLEDs until switched off",preferences.getBoolean("hardwareOled",false))
        val lhm=JCheckBox("Read LibreHardwareMonitor at 127.0.0.1:8085 for extra sensors",preferences.getBoolean("lhmLocal",false))
        val fps=JTextField(preferences.get("fpsCsv",""),28).apply{isEditable=false}
        fun pick(title:String,ext:String,destination:JTextField){
            val chooser=JFileChooser().apply{dialogTitle=title;fileFilter=FileNameExtensionFilter(title,ext);isAcceptAllFileFilterUsed=false}
            if(chooser.showOpenDialog(pane)==JFileChooser.APPROVE_OPTION){
                val file=chooser.selectedFile
                if(file.isFile && file.extension.equals(ext,true))destination.text=if(ext=="exe")file.name else file.absolutePath
            }
        }
        fun row(vararg children:Component) {
            pane.add(JPanel(FlowLayout(FlowLayout.LEFT,5,3)).apply { children.forEach{add(it)} })
        }
        row(detect)
        row(JLabel("First match wins. Your previous settings return when all games exit."))
        row(JLabel("Game EXE"),exeField,JButton("Browse...").apply{addActionListener{pick("Game executable","exe",exeField)}})
        row(focus,JLabel("Hide player, overlays and music on the OLEDs"))
        row(profile,JButton("Add / update").apply{addActionListener{
            val exe=File(exeField.text.trim()).name
            if(!exe.endsWith(".exe",true) || exe.length<=4 || exe.length>255 || exe.any{it<' '}){
                JOptionPane.showMessageDialog(pane,"Enter an executable name such as Terraria.exe.")
            } else {
                val rule=GameRule(exe,if(profile.selectedIndex==0)"" else profile.selectedItem.toString(),focus.isSelected)
                val index=(0 until entries.size()).firstOrNull{entries[it].executable.equals(exe,true)}
                if(index==null) entries.addElement(rule) else entries.set(index,rule)
                list.setSelectedValue(rule,true)
            }
        }},JButton("Remove").apply{addActionListener{if(list.selectedIndex>=0)entries.remove(list.selectedIndex)}})
        list.addListSelectionListener{
            list.selectedValue?.let { rule ->
                exeField.text=rule.executable
                focus.isSelected=rule.focus
                profile.selectedIndex=0
                if(rule.profile.isNotBlank())profile.selectedItem=rule.profile
            }
        }
        pane.add(JScrollPane(list))
        row(JButton("OLED game data...").apply{addActionListener{GameData.open(pane)}},JLabel("CS2 kill counter and Steam achievements"))
        row(sensors)
        row(JLabel("CPU use and NVIDIA GPU 0. Missing temperatures or FPS show as --."))
        row(lhm)
        row(JLabel("Optional live PresentMon CSV for a single game"))
        row(fps,JButton("Browse...").apply{addActionListener{pick("PresentMon file","csv",fps)}},JButton("Clear").apply{addActionListener{fps.text=""}})
        // Reserve the height before pack(), including when the first timer tick is pending.
        val status=JLabel("Checking game status…").apply { preferredSize=Dimension(475,22) }
        row(status)
        val timer=Timer(1000){
            val game=active?.executable?:"No active game"
            status.text=(if(game.length>22)game.take(19)+"..." else game)+"   /   "+sensorText
            status.toolTipText=game+"   /   "+sensorText
        }.apply{initialDelay=0;start()}
        try{
            while(XPDialog.show(owner,pane,"Games and hardware",listOf("Apply","Cancel"))==0){
                val saved=(0 until entries.size()).joinToString("\n"){entries[it].encode()}
                if(saved.length>8000 || detect.isSelected && entries.isEmpty){
                    JOptionPane.showMessageDialog(owner,if(entries.isEmpty)"Add at least one game first." else "Too many entries.")
                    continue
                }
                preferences.put("gameRules",saved)
                preferences.putBoolean("gameDetect",detect.isSelected)
                preferences.putBoolean("hardwareOled",sensors.isSelected)
                preferences.putBoolean("lhmLocal",lhm.isSelected)
                preferences.put("fpsCsv",fps.text)
                start()
                break
            }
        } finally {timer.stop()}
    }
}

