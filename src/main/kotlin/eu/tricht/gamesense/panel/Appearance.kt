package eu.tricht.gamesense.panel

import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.visual.Visualizer
import java.awt.*
import javax.swing.*
import javax.imageio.ImageIO

enum class Theme(val title:String,val light:Int,val mid:Int,val dark:Int,val base:Int,val accent:Int) {
    LUNA("Luna Blue",0x7aa4ef,0x0863ed,0x003bae,0xece9d8,0xf4a323),
    OLIVE("Olive Green",0xc7d597,0x728951,0x425636,0xecebd8,0xe29522),
    SILVER("Silver",0xdedfec,0x888ca9,0x484c64,0xe6e7ed,0x6376bc),
    ROYALE("Royale",0x58c4ff,0x1864ac,0x092758,0xdce8f8,0xff9f28),
    ZUNE("Zune Black",0x636365,0x29292a,0x111112,0xd6d5d3,0xff741a),
    SAKURA("Sakura Pink",0xffb0d9,0xcd4f8b,0x842e61,0xffeaf4,0xff669e),
    CYBER("Cyberpunk Purple",0xe76cff,0x7126c9,0x240650,0xe7dcff,0x00e1dc),
    NIGHT("Midnight Blue",0x5069aa,0x192f65,0x080f28,0xd9e2f2,0x4fc9ff),
    MINT("Pastel Mint",0x9debd0,0x219781,0x105045,0xe0f8ef,0x30c7a1)
}
internal object Appearance {
    var theme = Theme.entries.find { it.name == preferences.get("skin","") } ?: Theme.LUNA
    fun open(owner: Component?) {
        val pane = JPanel(GridLayout(0,3,7,7))
        val group = ButtonGroup()
        for (skin in Theme.entries) {
            val b = JToggleButton(skin.title,skin==theme)
            b.icon = object : Icon {
                override fun getIconWidth()=22
                override fun getIconHeight()=18
                override fun paintIcon(c:Component,g:Graphics,x:Int,y:Int) {
                    g.color=Color(skin.mid);g.fillRect(x,y,22,18)
                    g.color=Color(skin.accent);g.fillRect(x,y+13,22,5)
                }
            }
            b.addActionListener {
                theme=skin
                preferences.put("skin",skin.name)
                Window.getWindows().forEach { it.repaint() }
            }
            group.add(b);pane.add(b)
        }
        pane.add(JButton("Portrait...").apply { addActionListener { choose(this) } })
        pane.add(JButton("Original portrait").apply { addActionListener { preferences.remove("portrait") } })
        pane.add(JCheckBox("OLED startup",preferences.getBoolean("boot",true)).apply {
            addActionListener { preferences.putBoolean("boot",isSelected); if(isSelected) Visualizer.boot() }
        })
        XPDialog.show(owner,pane,"Appearance")
    }
    fun choose(parent:Component?) {
        val picker=JFileChooser()
        picker.fileFilter=javax.swing.filechooser.FileNameExtensionFilter("Portrait images","png","jpg","jpeg","bmp")
        if(picker.showOpenDialog(parent)!=JFileChooser.APPROVE_OPTION) return
        val valid=runCatching {
            ImageIO.createImageInputStream(picker.selectedFile).use { stream ->
                val r=ImageIO.getImageReaders(stream).next()
                try { r.input=stream; r.getWidth(0) in 1..4096 && r.getHeight(0) in 1..4096 && r.read(0)!=null }
                finally { r.dispose() }
            }
        }.getOrDefault(false)
        if(valid) preferences.put("portrait",picker.selectedFile.absolutePath)
        else JOptionPane.showMessageDialog(parent,"Choose a valid image up to 4096 by 4096 pixels.")
    }
}
