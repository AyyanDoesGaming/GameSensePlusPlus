package eu.tricht.gamesense.panel

import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.mapper
import eu.tricht.gamesense.live.Lyrics
import eu.tricht.gamesense.visual.Preset
import eu.tricht.gamesense.visual.Visualizer
import java.awt.*
import java.awt.event.*
import java.awt.image.*
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import javax.swing.*

internal data class Layer(val kind:String,val text:String,var x:Int,var y:Int)
internal class LayoutData(val dots:ByteArray=ByteArray(640),val layers:MutableList<Layer> = mutableListOf()) {
    fun duplicate()=LayoutData(dots.clone(),layers.map { it.copy() }.toMutableList())
    fun encode()=mapper.writeValueAsString(mapOf("pixels" to Base64.getEncoder().encodeToString(dots),"layers" to layers))
    companion object {
        val time=DateTimeFormatter.ofPattern("HH:mm")
        fun decode(raw:String):LayoutData {
            val json=mapper.readTree(raw)
            val data=Base64.getDecoder().decode(json["pixels"].asText())
            require(data.size==640)
            return LayoutData(data,json["layers"].map {
                Layer(it["kind"].asText(),it["text"].asText(),it["x"].asInt(),it["y"].asInt())
            }.toMutableList())
        }
    }
    fun dot(x:Int,y:Int,erase:Boolean) {
        if(x !in 0..127 || y !in 0..39)return
        val i=y*16+x/8
        val bit=128 shr (x%8)
        dots[i]=(if(erase)dots[i].toInt() and bit.inv() else dots[i].toInt() or bit).toByte()
    }
    fun image(now:Long):BufferedImage {
        val img=BufferedImage(128,40,BufferedImage.TYPE_BYTE_BINARY)
        dots.copyInto((img.raster.dataBuffer as DataBufferByte).data)
        val g=img.createGraphics()
        g.color=Color.WHITE
        g.font=Font("Dialog",Font.BOLD,11)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_OFF)
        for(l in layers) {
            if(l.kind=="Icon") {
                val tx=g.transform
                g.translate(l.x+12-64,l.y+12-20)
                Preset.valueOf(l.text).paint(g,11)
                g.transform=tx
            } else {
                val track=Lyrics.playback(now)?.track
                val text=when(l.kind){
                    "Clock" -> LocalTime.now().format(time)
                    "Song" -> track?.title?:"No track"
                    "Artist" -> track?.artist?:"Artist"
                    else -> l.text
                }
                g.drawString(text,l.x,l.y+11)
            }
        }
        g.dispose()
        return img
    }
}
internal object Designer {
    @Volatile private var saved=runCatching {LayoutData.decode(preferences.get("layout",""))}.getOrDefault(LayoutData())
    @Volatile var active=preferences.getBoolean("layoutActive",false)
        private set
    fun enable(on:Boolean) {
        if(active==on)return
        active=on
        preferences.putBoolean("layoutActive",on)
        Visualizer.refresh()
    }
    fun restoreLayout() {
        saved=runCatching { LayoutData.decode(preferences.get("layout","")) }.getOrDefault(LayoutData())
        enable(preferences.getBoolean("layoutActive",false))
    }
    fun output(now:Long):IntArray {
        val data=(saved.image(now).raster.dataBuffer as DataBufferByte).data
        return IntArray(640){data[it].toInt() and 255}
    }
    private val window by lazy {
        JFrame("GameSense++   /   OLED designer").apply {
            defaultCloseOperation=JFrame.HIDE_ON_CLOSE
            iconImage=brandIcon
            contentPane=Editor()
            isResizable=false
            pack()
            setLocationRelativeTo(null)
        }
    }
    fun open(){window.extendedState=JFrame.NORMAL;window.isVisible=true;window.toFront()}

    internal class Editor:Surface(){
        private var draft=saved.duplicate()
        private val undo=ArrayDeque<LayoutData>()
        private var tool="Move"
        private var selected=-1
        private var dx=0
        private var dy=0
        private var previous:Point?=null
        private val status=label("Draw pixels or add a layer and drag it into position.",12)
        private val timer=Timer(500){repaint()}
        private val tools=mutableMapOf<String,JToggleButton>()
        private val scale=6
        private val grid=object:Surface(){
            override fun draw(g:Graphics2D)=with(g){
                setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
                drawImage(draft.image(nowMs()),0,0,width,height,null)
                color=Color(47,97,128,125)
                for(x in 0 until width step scale)drawLine(x,0,x,height)
                for(y in 0 until height step scale)drawLine(0,y,width,y)
                draft.layers.getOrNull(selected)?.let {
                    color=Color(0xffaa23)
                    drawRect(it.x*scale,it.y*scale,layerWidth(it)*scale-1,(if(it.kind=="Icon")24 else 14)*scale-1)
                }
                Unit
            }
        }
        private fun layerWidth(l:Layer)=when(l.kind){
            "Icon"->24
            "Clock"->36
            "Text"->(l.text.length*7).coerceIn(6,128)
            else->100
        }
        private fun remember(){
            if(undo.size>=50)undo.removeFirst()
            undo.addLast(draft.duplicate())
            status.text="Editing draft"
        }
        private fun addLayer(kind:String,text:String=""){
            if(draft.layers.size>=32){status.text="32 layers maximum";return}
            remember()
            draft.layers.add(Layer(kind,text,3+draft.layers.size%5*5,2+draft.layers.size%3*11))
            selected=draft.layers.lastIndex
            tools.getValue("Move").doClick(0)
        }
        private fun change(e:MouseEvent,begin:Boolean){
            val x=(e.x/scale).coerceIn(0,127)
            val y=(e.y/scale).coerceIn(0,39)
            if(begin){remember();previous=null}
            if(tool=="Move" && !SwingUtilities.isRightMouseButton(e)){
                if(begin){
                    selected=draft.layers.indexOfLast { x in it.x until it.x+layerWidth(it) && y in it.y until it.y+(if(it.kind=="Icon")24 else 14) }
                    draft.layers.getOrNull(selected)?.let { dx=x-it.x;dy=y-it.y }
                }
                draft.layers.getOrNull(selected)?.let {
                    it.x=(x-dx).coerceIn(0,124)
                    it.y=(y-dy).coerceIn(0,if(it.kind=="Icon")16 else 26)
                }
            } else {
                selected=-1
                val p=previous?:Point(x,y)
                val n=maxOf(1,kotlin.math.abs(p.x-x),kotlin.math.abs(p.y-y))
                for(i in 0..n) draft.dot(p.x+(x-p.x)*i/n,p.y+(y-p.y)*i/n,tool=="Erase"||SwingUtilities.isRightMouseButton(e))
                previous=Point(x,y)
            }
            grid.repaint()
        }
        init {
            preferredSize=Dimension(800,402)
            place(label("128 × 40    /    PIXEL EDITOR",14,true,blue),16,6,270,28)
            place(label("Right-click to erase pixels. Move selects a layer.",12),493,6,301,28)
            val group=ButtonGroup()
            for((i,name) in listOf("Move","Draw","Erase").withIndex()){
                val b=JToggleButton(name,i==0)
                tools[name]=b;group.add(b)
                b.addActionListener {tool=name;grid.repaint()}
                place(b,16+i*76,39,74,28)
            }
            for((i,name) in listOf("Text","Clock","Song","Artist","Icon").withIndex()){
                place(SkinButton("+ $name"){
                    when(name){
                        "Text" -> JOptionPane.showInputDialog(this,"Text to display")?.trim()?.takeIf {it.isNotEmpty()}?.let { addLayer(name,it.take(32)) }
                        "Icon" -> {
                            val v=JOptionPane.showInputDialog(this,"Choose artwork","Icon",JOptionPane.PLAIN_MESSAGE,null,Preset.entries.map {it.label}.toTypedArray(),Preset.FOX.label)
                            Preset.entries.find {it.label==v}?.let {addLayer(name,it.name)}
                        }
                        else -> addLayer(name)
                    }
                },257+i*83,39,79,28)
            }
            place(SkinButton("Delete layer"){if(selected in draft.layers.indices){remember();draft.layers.removeAt(selected);selected=-1;repaint()}},678,39,106,28)
            place(grid,16,78,768,240)
            val mouse=object:MouseAdapter(){
                override fun mousePressed(e:MouseEvent)=change(e,true)
                override fun mouseDragged(e:MouseEvent)=change(e,false)
            }
            grid.addMouseListener(mouse);grid.addMouseMotionListener(mouse)
            place(status,16,322,769,30)
            place(SkinButton("Undo"){if(undo.isNotEmpty()){draft=undo.removeLast();selected=-1;repaint()}},16,359,75,29)
            place(SkinButton("Clear"){remember();draft=LayoutData();selected=-1;repaint()},98,359,75,29)
            place(SkinButton("Reload saved"){remember();draft=saved.duplicate();selected=-1;repaint()},180,359,116,29)
            place(SkinButton("Use visualizer"){Designer.enable(false);status.text="Custom layout off"},454,359,142,29)
            place(SkinButton("Save and display"){
                val raw=draft.encode()
                if(raw.length>8192){status.text="Layout too large. Remove a layer.";return@SkinButton}
                preferences.put("layout",raw)
                saved=draft.duplicate()
                Designer.enable(true)
                status.text="Saved and active on both displays"
            },604,359,180,29)
            addHierarchyListener { if(isShowing)timer.start() else timer.stop() }
        }
        override fun draw(g:Graphics2D){g.color=Color(Appearance.theme.base);g.fillRect(0,0,width,height)}
    }
}
