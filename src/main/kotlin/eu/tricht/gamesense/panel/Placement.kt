package eu.tricht.gamesense.panel

import eu.tricht.gamesense.preferences
import java.awt.*
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import javax.swing.Timer
import kotlin.math.abs

internal object Placement {
    private fun desktop(x:Int,y:Int):Rectangle {
        val devices=GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
        val gc=devices.map{it.defaultConfiguration}.firstOrNull{it.bounds.contains(x,y)}
            ?: devices.first().defaultConfiguration
        val i=Toolkit.getDefaultToolkit().getScreenInsets(gc)
        return gc.bounds.apply {
            this.x+=i.left; this.y+=i.top; width-=i.left+i.right; height-=i.top+i.bottom
        }
    }
    fun align(x:Int,w:Int,a:Int,b:Int,snap:Boolean):Int {
        val end=maxOf(a,b-w)
        if(snap && abs(x-a)<16)return a
        if(snap && abs(x-end)<16)return end
        return x.coerceIn(a,end)
    }
    fun move(w:Window,x:Int,y:Int,drag:Boolean=true) {
        val area=desktop(x+w.width/2,y+w.height/2)
        val snap=drag && Options.snap
        var left=align(x,w.width,area.x,area.x+area.width,snap)
        var top=align(y,w.height,area.y,area.y+area.height,snap)
        if(snap) for(other in Window.getWindows()) {
            if(other===w || !other.isShowing || other !is javax.swing.JFrame)continue
            if(top<other.y+other.height && top+w.height>other.y){
                if(abs(left-other.x-other.width)<14)left=other.x+other.width
                if(abs(left+w.width-other.x)<14)left=other.x-w.width
            }
            if(left<other.x+other.width && left+w.width>other.x){
                if(abs(top-other.y-other.height)<14)top=other.y+other.height
                if(abs(top+w.height-other.y)<14)top=other.y-w.height
            }
        }
        w.setLocation(align(left,w.width,area.x,area.x+area.width,false),align(top,w.height,area.y,area.y+area.height,false))
    }
    fun restore(w:Window,key:String) {
        w.setLocationRelativeTo(null)
        move(w,preferences.getInt(key+"X",w.x),preferences.getInt(key+"Y",w.y),false)
        val save=Timer(180){
            preferences.putInt(key+"X",w.x)
            preferences.putInt(key+"Y",w.y)
        }.apply{isRepeats=false}
        w.addComponentListener(object:ComponentAdapter(){
            override fun componentMoved(e:ComponentEvent){ if(w.isShowing)save.restart() }
        })
    }
}

