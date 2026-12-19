package eu.tricht.gamesense.panel

import eu.tricht.gamesense.*
import eu.tricht.gamesense.live.Orders
import eu.tricht.gamesense.live.Voice
import eu.tricht.gamesense.visual.*
import java.io.File
import javax.swing.*
import javax.swing.filechooser.FileNameExtensionFilter

/** Tray and window callbacks run on the same AWT event thread. */
object Settings {
    private val defaults = setOf("clock", "clockIcon", "songInfo", "songIcon", "volume")
    private val sync = mutableListOf<() -> Unit>()
    fun bind(refresh: () -> Unit) { sync.add(refresh); refresh() }
    internal fun changed() = sync.forEach { it() }

    fun read(key: String) = when (key) {
        "autoSpectrum" -> Visualizer.auto
        "bassLights" -> Visualizer.rgb
        "voiceOled" -> Voice.oled
        "voiceMini" -> Voice.mini
        "discordEnabled" -> Voice.enabled
        "karaoke" -> Options.karaoke
        "matchText" -> Options.matchText
        "gaming" -> Options.gaming
        "visuals" -> Visualizer.mode != Mode.OFF
        else -> preferences.getBoolean(key, key in defaults)
    }

    fun select(mode: Mode) {
        Designer.enable(false)
        if (mode != Mode.OFF) preferences.put("lastEffect", mode.name)
        Visualizer.select(mode)
        changed()
    }

    fun toggle(key: String, on: Boolean) {
        when (key) {
            "discordEnabled" -> Voice.setEnabled(on)
            "gaming" -> if (Options.gaming != on) {
                preferences.putBoolean(key, on)
                Options.gaming = on
                OutputMeter.updateRate()
                Main.reschedule()
            }
            "autoSpectrum" -> Visualizer.setAutomatic(on)
            "bassLights" -> Visualizer.setLights(on)
            "visuals" -> {
                val prior = Mode.entries.firstOrNull { it.name == preferences.get("lastEffect", "") && it != Mode.OFF }
                select(if (on) prior ?: Mode.LYRICS else Mode.OFF)
                return
            }
            else -> {
                if (key == "orders") {
                    try { Orders.enable(on) }
                    catch (_: java.io.IOException) {
                        JOptionPane.showMessageDialog(null, "Local port 47831 is busy. Close other copies of GameSense++.")
                        changed()
                        return
                    }
                }
                preferences.putBoolean(key, on)
                if (key == "voiceOled") Voice.oled = on
                if (key == "voiceMini") Voice.mini = on
                if (key == "karaoke") Options.karaoke = on
                if (key == "matchText") Options.matchText = on
                if (key == "lyrics") Visualizer.refresh()
            }
        }
        changed()
    }

    fun setTick(ms: Int) {
        require(ms > 0)
        preferences.putInt("tickRate", ms)
        Tick.refreshCache()
        Main.reschedule()
        changed()
    }

    fun usePreset(preset: Preset) {
        Visualizer.usePreset(preset)
        select(Mode.PULSE)
    }

    fun logo(file: File) {
        try { Visualizer.loadLogo(file); select(Mode.PULSE) }
        catch (_: Exception) { JOptionPane.showMessageDialog(null, "Use an image up to 2048 x 2048 pixels and 4 MB.") }
    }

    fun chooseLogo(parent: java.awt.Component? = null) {
        val picker = JFileChooser().apply {
            fileFilter = FileNameExtensionFilter("Logo (PNG, JPG, BMP)", "png", "jpg", "jpeg", "bmp")
            preferences.get("pulseImage", "").takeIf { it.isNotBlank() }?.let { selectedFile = File(it) }
        }
        if (picker.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) logo(picker.selectedFile)
    }
}
