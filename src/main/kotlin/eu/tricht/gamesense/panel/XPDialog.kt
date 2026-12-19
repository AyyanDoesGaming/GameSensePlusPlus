package eu.tricht.gamesense.panel

import eu.tricht.gamesense.live.Lyrics
import eu.tricht.gamesense.preferences
import java.awt.*
import java.awt.event.*
import javax.swing.*

internal object XPDialog {
    fun show(owner:Component?, body:JPanel,title:String,actions:List<String> = listOf("Done")):Int {
        val parent=owner?.let{SwingUtilities.getWindowAncestor(it)}
        val w=JDialog(parent,"GameSense++  /  $title",Dialog.ModalityType.APPLICATION_MODAL)
        w.isUndecorated=true
        w.setIconImage(brandIcon)
        val theme=Appearance.theme
        val base=Color(theme.base)
        fun style(c:Component){
            if(c is JPanel || c is JCheckBox)c.background=base
            if(c is JLabel || c is AbstractButton){c.font=font(13);c.foreground=ink}
            if(c is JPanel)c.components.forEach(::style)
        }
        style(body)
        val pane=JPanel(BorderLayout(0,0)).apply{
            background=base
            border=BorderFactory.createLineBorder(Color(theme.dark),3)
        }
        val strip=object:Surface(){
            override fun draw(g:Graphics2D)=with(g){
                val skin=Appearance.theme
                fade(0,8,skin.light,skin.mid);fillRect(0,0,width,8)
                fade(8,24,skin.mid,skin.dark);fillRect(0,8,width,24)
                drawImage(brandIcon,8,6,20,20,null)
                font=font(14,true);color=Color.WHITE;drawString(title,36,21)
            }
        }
        strip.layout=FlowLayout(FlowLayout.RIGHT,5,4)
        strip.preferredSize=Dimension(300,32)
        strip.add(CaptionButton(true){w.dispose()}.apply{preferredSize=Dimension(24,23);toolTipText="Close"})
        val drag=object:MouseAdapter(){
            var p=Point()
            override fun mousePressed(e:MouseEvent){p=e.point}
            override fun mouseDragged(e:MouseEvent){Placement.move(w,e.xOnScreen-p.x,e.yOnScreen-p.y)}
        }
        strip.addMouseListener(drag);strip.addMouseMotionListener(drag)
        pane.add(strip,BorderLayout.NORTH)
        val middle=JPanel(BorderLayout()).apply{background=base;border=BorderFactory.createEmptyBorder(12,14,4,14);add(body)}
        pane.add(middle)
        var result=-1
        val bar=JPanel(FlowLayout(FlowLayout.RIGHT,8,9)).apply{background=base}
        actions.forEachIndexed { index,label ->
            val button=SkinButton(label){result=index;w.dispose()}
            button.preferredSize=Dimension(maxOf(86,button.preferredSize.width+25),29)
            bar.add(button)
            if(index==0)w.rootPane.defaultButton=button
        }
        pane.add(bar,BorderLayout.SOUTH)
        w.contentPane=pane
        w.rootPane.registerKeyboardAction({w.dispose()},KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW)
        w.pack(); w.setLocationRelativeTo(owner)
        w.isVisible=true
        return result
    }
}

internal object LyricCacheUI {
    fun open(owner:Component){
        val body=JPanel(GridLayout(0,1,4,5))
        val status=label("Checking local storage…",13,true,blue)
        val cap=JSpinner(SpinnerNumberModel(preferences.getInt("cacheMB",25).coerceIn(0,500),0,500,1))
        val line=JPanel(FlowLayout(FlowLayout.LEFT,6,0))
        val apply=JButton("Apply limit")
        val clear=JButton("Clear cache")
        line.add(label("Limit"));line.add(cap);line.add(label("MB"));line.add(apply);line.add(clear)
        body.add(status);body.add(line)
        body.add(label("Up to 500 songs for 30 days. Set 0 to clear and disable caching.",12))
        fun update(limit:Int?=null) {
            apply.isEnabled=false;clear.isEnabled=false
            Lyrics.storage(limit){count,bytes,ok -> SwingUtilities.invokeLater {
                status.text=if(!ok)"Some files could not be removed" else
                    "%d songs   /   %.2f MB used   /   %d MB limit".format(count,bytes/1048576.0,preferences.getInt("cacheMB",25))
                apply.isEnabled=true;clear.isEnabled=true
            }}
        }
        apply.addActionListener {
            try{cap.commitEdit()}catch(_:java.text.ParseException){status.text="Choose 0 to 500 MB";return@addActionListener}
            val n=cap.value as Int
            if(n>=preferences.getInt("cacheMB",25) || JOptionPane.showConfirmDialog(body,
                "Reduce the limit and remove older lyrics as needed?","Lyrics cache",JOptionPane.YES_NO_OPTION)==0)update(n)
        }
        clear.addActionListener {
            if(JOptionPane.showConfirmDialog(body,"Clear cached lyrics on this PC?","Lyrics cache",JOptionPane.YES_NO_OPTION)==0)
                Lyrics.clearCache { SwingUtilities.invokeLater {update()} }
        }
        update()
        XPDialog.show(owner,body,"Lyrics cache")
    }
}
