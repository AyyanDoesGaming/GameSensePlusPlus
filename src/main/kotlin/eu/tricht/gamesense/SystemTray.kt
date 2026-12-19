package eu.tricht.gamesense

import java.awt.*
import java.awt.SystemTray
import eu.tricht.gamesense.panel.Settings
import eu.tricht.gamesense.panel.PanelWindow
import javax.imageio.ImageIO
import javax.swing.JFrame
import javax.swing.JOptionPane
import eu.tricht.gamesense.live.Lyrics
import eu.tricht.gamesense.live.Orders
import eu.tricht.gamesense.visual.Visualizer
import eu.tricht.gamesense.visual.Mode
import eu.tricht.gamesense.visual.Preset
import kotlin.system.exitProcess

class SystemTray {
    companion object {
        private var tickRateOptionPaneIsOpen = false

        fun setup() {
            if (!SystemTray.isSupported()) {
                ErrorUtil.showErrorDialogAndExit("System is not supported.");
                return
            }
            val tray = SystemTray.getSystemTray()
            val menu = PopupMenu("GameSense++")
            val title = MenuItem("Open Control Panel...").apply {
                font = Font("Tahoma", Font.BOLD, 12)
                addActionListener { PanelWindow.open() }
            }
            val exit = MenuItem("Exit")
            exit.addActionListener { exitProcess(0) }
            val tickRate = MenuItem("Change tick rate")
            tickRate.addActionListener { changeTickRate() }
            listOf(
                title,
                MenuItem("Mini player").apply { addActionListener { eu.tricht.gamesense.panel.Mini.open() } },
                createSettingMenuItem("Gaming mode (lower CPU use)", "gaming"),
                visualMenu(),
                Menu("Karaoke style").apply {
                    for ((label,words) in listOf("Word by word" to true,"Classic" to false)) {
                        add(CheckboxMenuItem(label).apply {
                            addItemListener { Settings.toggle("karaoke",words) }
                            Settings.bind { state = Settings.read("karaoke")==words }
                        })
                    }
                },
                Menu("Integrations").apply {
                    add(createSettingMenuItem("Live Spotify lyrics (LRCLIB)", "lyrics"))
                    add(createSettingMenuItem("Discord voice", "discordEnabled"))
                    add(createSettingMenuItem("Grubhub tracking", "orders"))
                },
                Menu("Display").apply {
                    add(createSettingMenuItem("Show Discord participants on OLEDs", "voiceOled"))
                    add(createSettingMenuItem("Show Discord participants in mini player", "voiceMini"))
                    add(createSettingMenuItem("Show volume slider", "volume"))
                    add(Menu("Song information").apply {
                        add(createSettingMenuItem("Show song information", "songInfo"))
                        add(createSettingMenuItem("Show song icon", "songIcon"))
                        add(createSettingMenuItem("Show artist first", "songInfoFlip"))
                        add(createSettingMenuItem("Show scrolling separator", "songSeparator"))
                    })
                    add(Menu("Advanced").apply {
                        add(createSettingMenuItem("Show clock", "clock"))
                        add(createSettingMenuItem("Show clock icon", "clockIcon"))
                        add(createSettingMenuItem("Display clock periodically", "clockPeriodically"))
                        add(tickRate)
                    })
                },
                Menu("Customize").apply {
                    add(MenuItem("Skin Studio...").apply { addActionListener { eu.tricht.gamesense.panel.SkinStudio.open(null) } })
                    add(MenuItem("After Dark...").apply { addActionListener { eu.tricht.gamesense.panel.AfterDark.open(null) } })
                    add(MenuItem("Desktop overlays...").apply { addActionListener { eu.tricht.gamesense.panel.DesktopLayers.open(null) } })
                    add(MenuItem("Listening library...").apply { addActionListener { eu.tricht.gamesense.panel.MusicLibrary.open(null) } })
                    add(MenuItem("Games and hardware...").apply { addActionListener { eu.tricht.gamesense.panel.GameProfiles.open(null) } })
                    add(MenuItem("Setup wizard...").apply { addActionListener { eu.tricht.gamesense.panel.Welcome.open(null) } })
                    add(MenuItem("Updates...").apply { addActionListener { eu.tricht.gamesense.panel.Release.open(null) } })
                    add(MenuItem("Profiles and startup...").apply { addActionListener { eu.tricht.gamesense.panel.Options.open(null) } })
                    add(MenuItem("OLED designer").apply { addActionListener { eu.tricht.gamesense.panel.Designer.open() } })
                    add(MenuItem("Appearance...").apply { addActionListener { eu.tricht.gamesense.panel.Appearance.open(null) } })
                },
                MenuItem("Live status").apply {
                    addActionListener {
                        val delivery = if (preferences.getBoolean("orders", false)) Orders.status() else "Off"
                        JOptionPane.showMessageDialog(null,
                            "Display: " + Visualizer.status() + "\nSpotify: " + Lyrics.status + "\nGrubhub: " + delivery +
                            "\n\nLyrics lookups share track metadata with LRCLIB.\n" +
                            "Click the extension on your Grubhub tracking tab to start or stop.",
                            "GameSense++", JOptionPane.INFORMATION_MESSAGE)
                    }
                },
                exit
            ).forEach(menu::add)
            val trayIconImage = ImageIO.read(Main::class.java.classLoader.getResource("icon.png"))
            val trayIconWidth = TrayIcon(trayIconImage).size.width
            val icon = TrayIcon(trayIconImage.getScaledInstance(trayIconWidth, -1, Image.SCALE_SMOOTH))
            icon.popupMenu = menu
            icon.toolTip = "GameSense++ - Double-click for Control Panel"
            icon.addActionListener { PanelWindow.open() }
            tray.add(icon)
        }

        internal fun visualMenu() = Menu("Music visualizers").apply {
            val items = Mode.entries.associateWith { CheckboxMenuItem(it.label, it == Visualizer.mode) }
            items.forEach { (mode, item) ->
                item.addItemListener { Settings.select(mode) }
                Settings.bind { item.state = Visualizer.mode == mode }
                add(item)
            }
            addSeparator()
            add(createSettingMenuItem("Full spectrum during lyric gaps", "autoSpectrum"))
            add(createSettingMenuItem("Bass-reactive keyboard RGB", "bassLights"))
            add(Menu("Bass pulse artwork").apply {
                Preset.entries.chunked(12).forEachIndexed { i,presets ->
                    add(Menu(if(i==0)"Classic" else "Hip-hop").apply {
                        presets.forEach { preset ->
                            val item = CheckboxMenuItem(preset.label)
                            item.addItemListener { Settings.usePreset(preset) }
                            Settings.bind { item.state = Visualizer.artwork == preset }
                            add(item)
                        }
                    })
                }
                addSeparator()
                add(MenuItem("Choose logo...").apply { addActionListener { Settings.chooseLogo() } })
            })
        }

        private fun createSettingMenuItem(description: String, key: String) =
            CheckboxMenuItem(description).apply {
                addItemListener { Settings.toggle(key, state) }
                Settings.bind {
                    state = Settings.read(key)
                    isEnabled = key != "autoSpectrum" || Visualizer.mode == Mode.LYRICS
                }
            }

        private fun changeTickRate() {
            if (tickRateOptionPaneIsOpen) {
                return
            }
            tickRateOptionPaneIsOpen = true
            val frame = JFrame()
            frame.isAlwaysOnTop = true
            val newTickRate = JOptionPane.showInputDialog(
                frame,
                "Tick rate in milliseconds. Lower means faster updates on the OLED screen but more CPU usage",
                Tick.tickRateInMs()
            )
            frame.dispose()
            tickRateOptionPaneIsOpen = false
            if (newTickRate == null) {
                return
            }
            try {
                val newTickRateInt = newTickRate.trim().toInt()
                if (newTickRateInt <= 0) {
                    return
                }
                Settings.setTick(newTickRateInt)
            } catch (_: Exception) {
            }
        }
    }
}
