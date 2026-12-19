package eu.tricht.gamesense.panel

import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.live.Voice
import eu.tricht.gamesense.visual.Mode
import eu.tricht.gamesense.visual.Visualizer
import java.awt.*
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.prefs.Preferences
import javax.swing.*

/** Profiles store display choices only. Startup, accounts and connection URLs stay global. */
internal class ProfileStore(private val source: Preferences) {
    private val root = source.node("profiles")
    private val keys = listOf(
        "deck", "playerView", "pin", "skin", "portrait", "layout", "layoutActive",
        "pulsePreset", "pulseImage", "visualMode", "lastEffect", "lyrics", "autoSpectrum",
        "bassLights", "voiceOled", "voiceMini", "clock", "clockIcon", "clockPeriodically",
        "volume", "songInfo", "songIcon", "songInfoFlip", "songSeparator", "boot",
        "animated", "karaoke", "transitions", "snap", "lyricsHeight", "matchText"
    )

    fun names() = root.childrenNames().mapNotNull { root.node(it).get("name", null) }
        .sortedWith(String.CASE_INSENSITIVE_ORDER)

    private fun find(name: String) = root.childrenNames().map { root.node(it) }
        .firstOrNull { name.equals(it.get("name", null), ignoreCase = true) }

    private fun copy(from: Preferences, to: Preferences) {
        for (key in keys) {
            val value = from.get(key, null)
            if (value == null) to.remove(key) else to.put(key, value)
        }
    }

    fun beginGame(restoreDisplay:Boolean=true) {
        val saved=source.node("beforeGame")
        if(saved.getBoolean("pending",false))return
        saved.putBoolean("restoreDisplay",restoreDisplay)
        if(restoreDisplay)copy(source,saved)
        saved.putBoolean("gaming",source.getBoolean("gaming",false))
        saved.putBoolean("pending",true)
        saved.flush()
    }

    fun restoreGame():Boolean? {
        if(!source.nodeExists("beforeGame"))return null
        val saved=source.node("beforeGame")
        if(!saved.getBoolean("pending",false))return null
        val gaming=saved.getBoolean("gaming",false)
        if(saved.getBoolean("restoreDisplay",true))copy(saved,source)
        source.putBoolean("gaming",gaming)
        source.flush()
        saved.removeNode()
        return gaming
    }

    fun save(name: String) {
        require(name.isNotBlank() && name.length <= 48)
        val target = find(name) ?: root.node(UUID.randomUUID().toString())
        copy(source, target)
        target.put("name", name)
        target.flush()
    }

    fun load(name: String) {
        copy(requireNotNull(find(name)), source)
        source.flush()
    }

    fun delete(name: String) {
        find(name)?.removeNode()
        root.flush()
    }
}

internal object Options {
    @Volatile var karaoke = preferences.getBoolean("karaoke", true)
    @Volatile var matchText = preferences.getBoolean("matchText", true)
    @Volatile var transitions = preferences.getBoolean("transitions", true)
    @Volatile var animated = preferences.getBoolean("animated", true)
    @Volatile var snap = preferences.getBoolean("snap", true)
    @Volatile var gaming = preferences.getBoolean("gaming", false)

    private fun startup(command: String): Boolean {
        val app = File(checkNotNull(System.getProperty("jpackage.app-path")))
        val helper = File(app.parentFile, "voice/Voice.exe")
        val p = ProcessBuilder(helper.absolutePath, "--startup-$command").start()
        if (!p.waitFor(3, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            error("Startup helper timed out")
        }
        val result = p.exitValue()
        check(result == 0 || command == "check" && result == 1)
        return result == 0
    }

    private fun refresh() {
        karaoke = preferences.getBoolean("karaoke", true)
        matchText = preferences.getBoolean("matchText", true)
        transitions = preferences.getBoolean("transitions", true)
        animated = preferences.getBoolean("animated", true)
        snap = preferences.getBoolean("snap", true)
    }

    internal fun applyProfile() {
        refresh()
        Appearance.theme = Theme.entries.find { it.name == preferences.get("skin", "") } ?: Theme.LUNA
        Voice.oled = preferences.getBoolean("voiceOled", true)
        Voice.mini = preferences.getBoolean("voiceMini", true)
        val mode = Mode.entries.find { it.name == preferences.get("visualMode", "") } ?: Mode.LYRICS
        Visualizer.setAutomatic(preferences.getBoolean("autoSpectrum", true))
        Visualizer.select(mode)
        Visualizer.setLights(preferences.getBoolean("bassLights", false))
        Designer.restoreLayout()
        Visualizer.start()
        Mini.reload()
        Settings.changed()
        Window.getWindows().forEach { it.repaint() }
    }

    fun open(owner: Component?) {
        val store = ProfileStore(preferences)
        val panel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
        }
        fun section(title: String, columns: Int): JPanel {
            val group = JPanel(GridLayout(0, columns, 6, 4))
            group.border = BorderFactory.createTitledBorder(title)
            panel.add(group)
            return group
        }
        val profiles = section("Display profiles", 1)
        val list = JComboBox<String>()
        val buttons = JPanel(GridLayout(1, 3, 6, 0))
        val message = JLabel("Profiles include skins, player view, saved OLED layout and effects.")
        profiles.add(list)
        profiles.add(buttons)
        profiles.add(message)
        val playback = section("Player and OLED", 2)
        val checks = mutableMapOf<String, JCheckBox>()
        fun option(group: JPanel, caption: String, key: String) {
            val box = JCheckBox(caption, preferences.getBoolean(key, true))
            checks[key] = box
            box.addActionListener {
                preferences.putBoolean(key, box.isSelected)
                refresh()
                Settings.changed()
            }
            group.add(box)
        }
        option(playback, "Animate player skins", "animated")
        option(playback, "Animate song changes", "transitions")
        option(playback, "Word by word (off = Classic)", "karaoke")
        option(playback, "Snap windows to edges", "snap")
        val global = section("System settings (all profiles)", 1)
        global.add(JCheckBox("Gaming mode (lower CPU use and 10 FPS OLED)", gaming).apply {
            addActionListener { Settings.toggle("gaming", isSelected) }
        })
        global.add(SkinButton("Games and hardware..."){ GameProfiles.open(panel) }.apply {preferredSize=Dimension(230,28)})
        val initial = runCatching { startup("check") }.getOrNull()
        val launch = JCheckBox("Launch GameSense++ when I sign in", initial == true)
        launch.isEnabled = initial != null
        launch.addActionListener {
            runCatching { startup(if (launch.isSelected) "on" else "off") }.onFailure {
                launch.isSelected = !launch.isSelected
                JOptionPane.showMessageDialog(panel, "Windows could not update startup settings.")
            }
        }
        global.add(launch)
        option(global, "Open the player at Windows startup", "showMini")
        option(global, "Reconnect the saved Discord voice widget", "reconnect")

        fun action(caption: String, run: () -> Unit) = JButton(caption).also { button ->
            buttons.add(button)
            button.addActionListener {
                runCatching(run).onFailure {
                    JOptionPane.showMessageDialog(panel, it.message ?: "Cannot update profiles.")
                }
            }
        }
        fun confirm(text: String) = JOptionPane.showConfirmDialog(
            panel, text, "GameSense++", JOptionPane.YES_NO_OPTION
        ) == JOptionPane.YES_OPTION

        action("Save as...") {
            val name = JOptionPane.showInputDialog(panel, "Profile name", list.selectedItem ?: "")?.trim()
                ?: return@action
            require(name.isNotEmpty() && name.length <= 48) { "Choose a name from 1 to 48 characters." }
            if (store.names().any { it.equals(name, true) } && !confirm("Replace the saved profile “$name”?")) return@action
            store.save(name)
            list.model = DefaultComboBoxModel(store.names().toTypedArray())
            list.selectedItem = name
            message.text = "Saved “$name”"
        }
        val load = action("Load") {
            val name = list.selectedItem as? String ?: return@action
            store.load(name)
            applyProfile()
            checks.forEach { (key, box) -> box.isSelected = preferences.getBoolean(key, true) }
            message.text = "Loaded “$name”"
        }
        val delete = action("Delete") {
            val name = list.selectedItem as? String ?: return@action
            if (confirm("Delete the saved profile “$name”?")) {
                store.delete(name)
                list.model = DefaultComboBoxModel(store.names().toTypedArray())
                message.text = "Deleted “$name”"
            }
        }
        fun updateButtons() {
            load.isEnabled = list.selectedItem != null
            delete.isEnabled = load.isEnabled
        }
        list.addPropertyChangeListener("model") { updateButtons() }
        list.model = DefaultComboBoxModel(store.names().toTypedArray())
        updateButtons()
        XPDialog.show(owner,panel,"Profiles and startup")
    }
}

