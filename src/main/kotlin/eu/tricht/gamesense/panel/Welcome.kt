package eu.tricht.gamesense.panel

import eu.tricht.gamesense.preferences
import java.awt.*
import javax.swing.*

internal object Welcome {
    fun open(owner:Component?) {
        val skin=JComboBox(Mini.Skin.entries.map{it.title}.toTypedArray())
        skin.selectedIndex=Mini.Skin.entries.indexOfFirst{it.name==preferences.get("deck","NIGHT")}.coerceAtLeast(0)
        val animated=JCheckBox("Animate the artwork",Options.animated)
        val mini=JCheckBox("Open the mini player when I finish",true)
        val sync=JCheckBox("Look up lyrics using LRCLIB",Settings.read("lyrics"))
        val words=JCheckBox("Highlight individual words",Options.karaoke)
        val auto=JCheckBox("Check GitHub for new releases",Release.automatic())
        val errors=JCheckBox("Save the last app error locally",Reports.enabled())
        val tile=JLabel().apply { preferredSize=Dimension(398,159) }
        fun preview(){
            val k=Mini.Skin.entries[skin.selectedIndex]
            SkinFrames.ready(k){ ok ->
                if(ok && skin.selectedIndex==k.ordinal){
                    val plate=SkinFrames.chrome(k)?:return@ready
                    val image=SkinFrames.image(k)?:return@ready
                    tile.icon=ImageIcon(DeckArt.thumbnail(k,plate,image))
                }
            }
        }
        skin.addActionListener{preview()}; preview()
        fun group(vararg rows:Component)=JPanel().apply {
            layout=BoxLayout(this,BoxLayout.Y_AXIS)
            rows.forEach{ row -> add(row);add(Box.createVerticalStrut(7)) }
        }
        val pages=listOf(
            group(label("Pick a player skin"),skin,tile,animated,mini),
            group(label("Play a song in Spotify desktop."),sync,words,
                label("Lookups send the track name, artist, album and duration."),
                label("For an OLED, start SteelSeries GG with Engine enabled."),
                label("Choose Lyrics + visualizer in the Visualizers tab."),
                label("Set up Discord and Grubhub later under Integrations.")),
            group(label("Updates and privacy"),auto,
                label("Checks run daily. Installation always needs your approval."),errors,
                label("No automatic crash uploads. Review reports under Tools."),
                label("Game detection and hardware stats are optional under Tools."))
        )
        var step=0
        while(step in pages.indices){
            val names=if(step==0)listOf("Next","Skip") else listOf(if(step==2)"Finish" else "Next","Back","Cancel")
            when(XPDialog.show(owner,pages[step],"GameSense++   /   Setup   ${step+1} of 3",names)){
                0 -> step++
                1 -> if(step==0)return else step--
                else -> return
            }
        }
        preferences.put("deck",Mini.Skin.entries[skin.selectedIndex].name)
        preferences.putBoolean("animated",animated.isSelected)
        Options.animated=animated.isSelected
        if(Settings.read("lyrics")!=sync.isSelected)Settings.toggle("lyrics",sync.isSelected)
        Settings.toggle("karaoke",words.isSelected)
        Reports.enable(errors.isSelected)
        Release.enable(auto.isSelected)
        Mini.reload()
        if(mini.isSelected)Mini.open()
    }
}
