package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import eu.tricht.gamesense.preferences
import java.awt.*
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap
import javax.swing.*
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.math.sin

/** The GSPLUS1 descriptor contains the original fields. SkinPack handles optional pixels. */
internal data class SkinStyle(
    val base:Skin, val accent:Color?=null, val trim:Color?=null,
    val face:String="Original", val frame:String="Original", val speed:Int=100,
    val halo:String="Pulse", val layer:String="Original",
    val art:BufferedImage?=null,val overlay:BufferedImage?=null
) {
    fun encode()=listOf("GSPLUS1",base.name,hex(accent),hex(trim),face,frame,speed,halo).joinToString("|")
    companion object {
        val faces=listOf("Original","Tahoma","Verdana","Consolas","Georgia","Segoe UI","Trebuchet MS","Arial Black")
        val frames=listOf("Original","Neon","Double","Brackets")
        val halos=listOf("Pulse","Orbit","Classic","Steady","Flames","Electricity","Hearts","Glowing wings")
        val speeds=listOf(0,50,100,150)
        fun hex(c:Color?)=if(c==null)"-" else "%06X".format(c.rgb and 0xffffff)
        private fun color(s:String):Color? {
            if(s=="-")return null
            require(s.matches(Regex("[0-9A-F]{6}")))
            return Color(s.toInt(16))
        }
        // Lift near-black accents to keep text and the highlighted karaoke word legible.
        fun readable(c:Color):Color {
            var v=c
            while(v.red*299+v.green*587+v.blue*114<136000)
                v=Color((v.red+30).coerceAtMost(255),(v.green+30).coerceAtMost(255),(v.blue+30).coerceAtMost(255))
            return v
        }
        fun parse(text:String):SkinStyle {
            require(text.length<=192)
            val f=text.split('|')
            require(f.size==8 && f[0]=="GSPLUS1" && f[4] in faces && f[5] in frames && f[7] in halos)
            val speed=f[6].toInt()
            require(speed in speeds)
            val style=SkinStyle(Skin.valueOf(f[1]),color(f[2]),color(f[3]),f[4],f[5],speed,f[7])
            require(style.encode()==text && style.accent?.let{readable(it)==it}!=false)
            return style
        }
    }
}

internal object SkinStudio {
    private val saved=ConcurrentHashMap<Skin,SkinStyle>()
    private val preview=ThreadLocal<SkinStyle>()
    private fun key(k:Skin)="style."+k.name
    fun style(k:Skin)=preview.get()?.takeIf { it.base==k } ?: saved.computeIfAbsent(k) {
        SkinPack.load(it) ?: runCatching { SkinStyle.parse(preferences.get(key(it),"")) }.getOrNull()?.takeIf { s->s.base==it } ?: SkinStyle(it)
    }
    private fun <T> draft(style:SkinStyle,render:()->T):T {
        preview.set(style)
        return try { render() } finally { preview.remove() }
    }
    fun trim(k:Skin)=style(k).trim?:Color(k.trim)
    fun motion(k:Skin)=Options.animated && !Options.gaming && style(k).speed!=0
    fun time(k:Skin,now:Long)=now*style(k).speed/100L

    fun border(g:Graphics2D,k:Skin) {
        val s=style(k)
        s.overlay?.let {g.drawImage(it,0,0,null)}
        if(s.frame=="Original" && s.trim==null)return
        val p=g.create() as Graphics2D
        try {
            val c=trim(k)
            p.color=c
            if(s.frame=="Brackets"){
                p.stroke=BasicStroke(2f)
                for(x in intArrayOf(13,534))for(y in intArrayOf(35,121)){
                    p.drawLine(x,y,x+if(x<100)17 else -17,y)
                    p.drawLine(x,y,x,y+if(y<100)9 else -9)
                }
            } else {
                if(s.frame=="Neon"){
                    p.stroke=BasicStroke(5f)
                    p.color=Color(c.red,c.green,c.blue,59)
                    p.drawRoundRect(14,36,519,84,11,11)
                    p.stroke=BasicStroke(1.5f)
                }
                if(s.frame=="Double")p.drawRoundRect(12,34,523,88,13,13)
                p.color=c
                p.drawRoundRect(14,36,519,84,11,11)
            }
        } finally {p.dispose()}
    }

    /** The returned colour fills the 36 px ring behind the live avatar. */
    fun ring(g:Graphics2D,k:Skin,x:Int,now:Long):Color {
        val h=style(k).halo
        val moving=h!="Classic" && h!="Steady" && motion(k)
        val t=if(moving)time(k,now) else 0L
        val c=if(h=="Classic")Color(0x3aff94) else DeckType.ink(k)
        val glow=if(h=="Pulse" && moving)(4+sin(t/143.0)*2).toInt() else 4
        for(i in glow downTo 1){
            g.color=Color(c.red,c.green,c.blue,46)
            g.fillOval(x-2-i,171-i,36+2*i,36+2*i)
        }
        if(h=="Orbit"){
            val angle=(t/6%360).toInt()
            g.color=c
            for(i in 0..2) g.drawArc(x-4,169,40,40,angle+120*i,76)
        }
        if(h=="Flames" || h=="Electricity" || h=="Hearts" || h=="Glowing wings")
            SkinEffects.halo(g,x,t,h,c)
        return c
    }

    fun open(owner:Component?) {
        val selected=Skin.entries.find{it.name==preferences.get("deck","")}?:Skin.NIGHT
        val body=JPanel(BorderLayout(8,8))
        val editor=JPanel(GridLayout(0,2,10,5))
        val skin=JComboBox(Skin.entries.map{it.title}.toTypedArray())
        val face=JComboBox(SkinStyle.faces.toTypedArray())
        val frame=JComboBox(SkinStyle.frames.toTypedArray())
        val speed=JComboBox(arrayOf("Still","Slow  /  0.5x","Normal  /  1x","Fast  /  1.5x"))
        val halo=JComboBox(SkinStyle.halos.toTypedArray())
        val layer=JComboBox(SkinPack.layers.toTypedArray())
        val artButton=JButton()
        val overlayButton=JButton()
        val accent=JButton()
        val trim=JButton()
        var value=style(selected)
        var tile:BufferedImage?=null
        val canvas=object:Surface(){
            init {preferredSize=Dimension(548,225)}
            override fun draw(g:Graphics2D)=with(g){
                color=Color(0x0a0917);fillRoundRect(0,0,width,height,12,12)
                val k=value.base
                val off=(width-548)/2
                translate(off,0)
                tile?.let { drawImage(it,75,4,null) }
                draft(value) {
                    if(tile!=null && motion(k)){
                        val scene=create() as Graphics2D
                        try {
                            scene.translate(75,4)
                            scene.scale(398.0/548,159.0/219)
                            scene.translate(17,38)
                            scene.scale(DeckArt.coverWidth(k)/187.0,81.0/78)
                            scene.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                            DeckArt.cover(scene,k,nowMs(),0,0)
                        } finally {scene.dispose()}
                    }
                    val avatar=create() as Graphics2D
                    avatar.translate(0,-1)
                    avatar.color=ring(avatar,k,34,nowMs())
                    avatar.fillOval(32,171,36,36)
                    avatar.color=Color(0x16203c);avatar.fillOval(34,173,32,32)
                    avatar.font=font(14,true);avatar.color=Color.WHITE
                    avatar.drawString("A",45,194)
                    avatar.dispose()
                    color=DeckType.ink(k);font=DeckType.font(k,16)
                    drawString("Midnight radio",82,193)
                    val keyG=create(382,173,49,29) as Graphics2D
                    PlayerKeys.draw(keyG,k,"Skin",49,29,false,false,false);keyG.dispose()
                    val lyricG=create(435,173,60,29) as Graphics2D
                    PlayerKeys.draw(lyricG,k,"Lyrics",60,29,false,false,true);lyricG.dispose()
                }
            }
        }
        fun swatch(button:JButton,c:Color){
            button.text="#"+SkinStyle.hex(c)
            button.icon=object:Icon{
                override fun getIconWidth()=49
                override fun getIconHeight()=14
                override fun paintIcon(comp:Component,g:Graphics,x:Int,y:Int){
                    g.color=c;g.fillRect(x,y,48,13);g.color=Color.DARK_GRAY;g.drawRect(x,y,48,13)
                }
            }
        }
        var syncing=false
        fun update(s:SkinStyle){
            syncing=true
            value=s
            skin.selectedItem=s.base.title
            face.selectedItem=s.face;frame.selectedItem=s.frame;halo.selectedItem=s.halo
            speed.selectedIndex=SkinStyle.speeds.indexOf(s.speed)
            layer.selectedItem=s.layer
            artButton.text=if(s.art==null)"Add artwork…" else "Replace art…"
            overlayButton.text=if(s.overlay==null)"Add PNG trim…" else "Replace trim…"
            draft(s){
                swatch(accent,DeckType.ink(s.base))
                swatch(trim,SkinStudio.trim(s.base))
            }
            syncing=false
            tile=null
            canvas.repaint()
            SkinFrames.ready(s.base){ ok ->
                if(!ok || value!=s || !canvas.isDisplayable)return@ready
                val plate=SkinFrames.chrome(s.base)?:return@ready
                val art=SkinFrames.image(s.base)?:return@ready
                tile=draft(s){ DeckArt.thumbnail(s.base,plate,art) }
                canvas.repaint()
            }
        }
        fun addRow(name:String,control:JComponent){ editor.add(label(name));editor.add(control) }
        addRow("Base skin",skin)
        addRow("Text and spectrum",accent)
        addRow("Border color",trim)
        addRow("Type family",face)
        addRow("Frame detail",frame)
        addRow("Artwork speed",speed)
        addRow("Discord speaking ring",halo)
        addRow("Scene animation",layer)
        layer.addActionListener { if(!syncing)update(value.copy(layer=layer.selectedItem as String)) }
        fun loadFile(work:()->SkinStyle){
            val progress=JDialog(SwingUtilities.getWindowAncestor(body),"Skin Studio",Dialog.ModalityType.APPLICATION_MODAL)
            progress.contentPane=JPanel().apply {add(label("   Reading skin artwork…   "))}
            progress.defaultCloseOperation=JDialog.DO_NOTHING_ON_CLOSE
            progress.pack();progress.setLocationRelativeTo(body)
            val job=object:SwingWorker<SkinStyle,Unit>(){
                override fun doInBackground()=work()
                override fun done(){progress.dispose()}
            }
            job.execute();progress.isVisible=true
            runCatching {update(job.get())}.onFailure {
                JOptionPane.showMessageDialog(body,"Cannot load this file. Choose a .gsppskin pack or a PNG/JPEG under 12 MB and 24 megapixels. Trim requires PNG.")
            }
        }
        fun pictureRow(button:JButton,isTrim:Boolean):JPanel {
            button.toolTipText=if(isTrim)"548 × 219 PNG. Only the frame edges are shown." else "PNG or JPEG, center cropped to 187 × 78"
            button.addActionListener {
                val picker=JFileChooser().apply {
                    fileFilter=if(isTrim)FileNameExtensionFilter("Trim PNG (548 × 219)","png")
                    else FileNameExtensionFilter("Artwork (PNG or JPEG)","png","jpg","jpeg")
                    isAcceptAllFileFilterUsed=false
                }
                if(picker.showOpenDialog(body)!=JFileChooser.APPROVE_OPTION)return@addActionListener
                val source=picker.selectedFile
                val current=value
                loadFile{
                    val image=SkinPack.picture(source,isTrim)
                    if(isTrim)current.copy(overlay=image)
                    else current.copy(art=image,layer=if(current.layer=="Original")"Still" else current.layer)
                }
            }
            return JPanel(BorderLayout(3,0)).apply {
                add(button)
                add(JButton("Clear").apply{addActionListener {
                    update(if(isTrim)value.copy(overlay=null) else value.copy(art=null,layer="Original"))
                }},BorderLayout.EAST)
            }
        }
        editor.add(pictureRow(artButton,false));editor.add(pictureRow(overlayButton,true))
        skin.addActionListener { if(!syncing)update(style(Skin.entries[skin.selectedIndex])) }
        face.addActionListener { if(!syncing)update(value.copy(face=face.selectedItem as String)) }
        frame.addActionListener { if(!syncing)update(value.copy(frame=frame.selectedItem as String)) }
        speed.addActionListener { if(!syncing)update(value.copy(speed=SkinStyle.speeds[speed.selectedIndex])) }
        halo.addActionListener { if(!syncing)update(value.copy(halo=halo.selectedItem as String)) }
        accent.addActionListener {
            val initial=draft(value){ DeckType.ink(value.base) }
            JColorChooser.showDialog(body,"Text and spectrum",initial)?.let { update(value.copy(accent=SkinStyle.readable(Color(it.rgb)))) }
        }
        trim.addActionListener {
            JColorChooser.showDialog(body,"Border",value.trim?:Color(value.base.trim))?.let { update(value.copy(trim=Color(it.rgb))) }
        }
        val actions=JPanel(GridLayout(1,3,6,0))
        actions.add(JButton("Reset skin").apply {addActionListener {update(SkinStyle(value.base))}})
        fun file(save:Boolean){
            val picker=JFileChooser().apply {
                fileFilter=FileNameExtensionFilter("GameSense++ skin (*.gsppskin)","gsppskin")
                isAcceptAllFileFilterUsed=false
                if(save)selectedFile=File(value.base.name.lowercase()+".gsppskin")
            }
            val result=if(save)picker.showSaveDialog(body) else picker.showOpenDialog(body)
            if(result!=JFileChooser.APPROVE_OPTION)return
            runCatching {
                val target=picker.selectedFile
                if(save){
                    val file=if(target.extension.equals("gsppskin",true))target else File(target.path+".gsppskin")
                    Files.write(file.toPath(),SkinPack.encode(value),StandardOpenOption.CREATE_NEW)
                } else {
                    require(target.extension.equals("gsppskin",true))
                    loadFile {SkinPack.read(target)}
                }
            }.onFailure{
                JOptionPane.showMessageDialog(body,if(save)"Choose a new file name in a writable folder." else "Choose a valid GameSense++ .gsppskin file.")
            }
        }
        actions.add(JButton("Import…").apply {addActionListener {file(false)}})
        actions.add(JButton("Export…").apply {addActionListener {file(true)}})
        val footer=JPanel(GridLayout(0,1,0,3))
        footer.add(actions)
        footer.add(label(if(!Options.matchText)"Turn on Display > Match text to skin for custom fonts."
            else "Dark text colors brighten for contrast. Gaming mode pauses motion."))
        footer.add(label("Export includes artwork and trim. Changing the base drops unsaved edits."))
        body.add(canvas,BorderLayout.NORTH);body.add(editor);body.add(footer,BorderLayout.SOUTH)
        update(value)
        val clock=Timer(100){ if(Options.animated && !Options.gaming && value.speed!=0)canvas.repaint() }
        clock.start()
        val choice=try {XPDialog.show(owner,body,"Skin Studio",listOf("Apply","Cancel"))} finally {clock.stop()}
        if(choice!=0)return
        val k=value.base
        try {SkinPack.save(value)} catch(e:Exception){
            JOptionPane.showMessageDialog(owner,"Could not save to the local GameSensePlus skins folder.")
            return
        }
        preferences.remove(key(k))
        saved[k]=value
        preferences.put("deck",k.name)
        Mini.reload()
    }
}
