package eu.tricht.gamesense.panel

import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import eu.tricht.gamesense.live.Member
import eu.tricht.gamesense.live.Voice
import eu.tricht.gamesense.preferences
import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.geom.Ellipse2D
import javax.swing.*

internal object DesktopLayers {
    private var lyrics:JWindow?=null
    private var speakers:JWindow?=null
    private val timer=Timer(100){tick()}
    private fun flag(key:String)=preferences.getBoolean(key,false)
    private var locked=false

    fun start()=refresh()
    fun focusChanged(){
        Mini.focusChanged(GameProfiles.focused)
        refresh()
    }
    private fun refresh(){
        timer.stop()
        lyrics?.dispose()
        speakers?.dispose()
        lyrics=null
        speakers=null
        val showVoice=flag("glassVoice") && !GameProfiles.focused
        val showLyrics=flag("glassLyrics") && !GameProfiles.focused
        Voice.setOverlayVisible(showVoice)
        if(!showVoice && !showLyrics)return
        locked=flag("glassLock")
        try {
            if(showLyrics){
                val panel=GlassLyrics()
                val width=minOf(GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds.width,
                    preferences.getInt("glassWidth",820).coerceIn(490,1200))
                panel.preferredSize=Dimension(width,width*215/820)
                lyrics=layer(panel,"glassSong",flag("glassPin"))
            }
            if(showVoice)speakers=layer(Speakers(),"glassTalk",true)
            tick()
            timer.start()
        }catch(e:Exception){
            lyrics?.dispose()
            speakers?.dispose()
            lyrics=null
            speakers=null
            Voice.setOverlayVisible(false)
            JOptionPane.showMessageDialog(null,"Could not start the transparent windows. Try unlocking them in Desktop overlays.\n"+e.javaClass.simpleName)
        }
    }
    private fun layer(panel:JPanel,key:String,pin:Boolean)=JWindow().apply{
        try{
            focusableWindowState=false
            isAlwaysOnTop=pin
            background=Color(0,0,0,0)
            contentPane=panel
            pack()
            Placement.restore(this,key)
            if(preferences.get(key+"X",null)==null){
                val area=GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
                if(panel is Speakers)Placement.move(this,area.x+24,area.y+64,false)
                else Placement.move(this,area.x+(area.width-width)/2,area.y+area.height-height-48,false)
            }
            if(locked)clickThrough(this) else {
                val drag=object:MouseAdapter(){
                    private var offset=Point()
                    override fun mousePressed(e:MouseEvent){offset=e.point}
                    override fun mouseDragged(e:MouseEvent){
                        Placement.move(this@apply,e.xOnScreen-offset.x,e.yOnScreen-offset.y)
                    }
                }
                panel.addMouseListener(drag)
                panel.addMouseMotionListener(drag)
            }
            if(panel is GlassLyrics)isVisible=true
        }catch(e:Exception){dispose();throw e}
    }
    // Windows hit testing applies only to our own already-created layered window.
    internal fun clickThrough(window:JWindow){
        val hwnd=HWND(Native.getWindowPointer(window))
        val api=User32.INSTANCE
        val mask=0x80000 or 0x20 // WS_EX_LAYERED | WS_EX_TRANSPARENT
        api.SetWindowLong(hwnd,-20,api.GetWindowLong(hwnd,-20) or mask)
        check(api.GetWindowLong(hwnd,-20) and mask==mask)
    }
    private fun tick(){
        val now=nowMs()
        (lyrics?.contentPane as? GlassLyrics)?.refresh(now)
        var talking=false
        speakers?.let{w->
            val panel=w.contentPane as Speakers
            val rows=active(Voice.room(now)?.people.orEmpty())
            talking=rows.isNotEmpty()
            val visible=talking || !locked
            if(visible && (talking || rows!=panel.rows)){
                panel.rows=rows
                panel.repaint()
            }
            if(w.isVisible!=visible)w.isVisible=visible
        }
        timer.delay=when{
            Options.gaming -> 200
            talking -> 67
            lyrics!=null -> 100
            else -> 200
        }
    }
    internal fun active(people:List<Member>)=people.filter{it.talking && !it.muted && !it.deaf}.take(4)
    internal class Speakers:JPanel(){
        var rows=listOf<Member>()
        init{isOpaque=false;preferredSize=Dimension(256,240)}
        override fun paintComponent(graphics:Graphics){
            val g=graphics.create() as Graphics2D
            try{with(g){
                smooth()
                val skin=Mini.currentSkin()
                val now=nowMs()
                if(rows.isEmpty()){
                    color=Color(9,10,28,215);fillRoundRect(4,6,247,38,20,20)
                    color=Color.WHITE;font=Font("Dialog",Font.BOLD,13)
                    drawString("Discord   /   Drag to place speakers",14,30)
                }
                rows.forEachIndexed{i,m->
                    val pen=create(0,i*60,width,60) as Graphics2D
                    try{with(pen){
                        color=Color(5,6,24,215);fillRoundRect(30,11,222,38,34,34)
                        translate(0,-159)
                        color=SkinStudio.ring(this,skin,18,now)
                        fillOval(16,171,36,36)
                        val original=clip
                        clip(Ellipse2D.Float(18f,173f,32f,32f))
                        color=Color(skin.base);fillOval(18,173,32,32)
                        if(m.picture!=null)drawImage(m.picture,18,173,32,32,null)
                        else {color=Color.WHITE;font=Font("Dialog",Font.BOLD,16);drawString(m.name.take(1),28,195)}
                        clip=original
                        color=Color.WHITE
                        font=DeckType.text(skin,16,m.name)
                        var name=m.name
                        if(fontMetrics.stringWidth(name)>177){
                            while(name.isNotEmpty() && fontMetrics.stringWidth(name+"…")>177)
                                name=name.substring(0,name.offsetByCodePoints(name.length,-1))
                            name+="…"
                        }
                        drawString(name,63,195)
                    }}finally{pen.dispose()}
                }
            }}finally{g.dispose()}
        }
    }

    fun open(owner:Component?){
        val pane=JPanel().apply{layout=BoxLayout(this,BoxLayout.Y_AXIS)}
        fun row(vararg parts:Component){
            pane.add(JPanel(FlowLayout(FlowLayout.LEFT,5,1)).apply{parts.forEach{add(it)}})
        }
        val flags=linkedMapOf<String,JCheckBox>()
        fun option(key:String,label:String)=JCheckBox(label,flag(key)).also{flags[key]=it}
        val song=option("glassLyrics","Transparent lyrics")
        val voice=option("glassVoice","Discord speakers")
        val width=JSlider(490,1200,preferences.getInt("glassWidth",820))
        val reset=JCheckBox("Reset positions on Apply")
        row(song,option("glassPin","Keep lyrics on top"))
        row(JLabel("Lyric size"),width)
        row(voice,JButton("Connect Discord…").apply{addActionListener{Voice.configure(pane)}})
        row(JLabel("Shows up to four speakers in windowed or borderless games."))
        row(option("glassLock","Lock both windows and pass clicks through"))
        row(reset)
        row(JLabel("Drag to position while unlocked. Focus mode hides both."))
        if(XPDialog.show(owner,pane,"Desktop overlays",listOf("Apply","Cancel"))!=0)return
        if(song.isSelected && !Settings.read("lyrics")){
            if(JOptionPane.showConfirmDialog(owner,"Enable lyric lookup? Song details go to LRCLIB.",
                "Desktop lyrics",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return
            Settings.toggle("lyrics",true)
        }
        if(voice.isSelected && !Voice.enabled)Voice.configure(owner)
        flags.forEach{(key,box)->preferences.putBoolean(key,box.isSelected)}
        preferences.putInt("glassWidth",width.value)
        if(reset.isSelected)for(key in listOf("glassSong","glassTalk"))for(axis in "XY")preferences.remove(key+axis)
        refresh()
    }
}
