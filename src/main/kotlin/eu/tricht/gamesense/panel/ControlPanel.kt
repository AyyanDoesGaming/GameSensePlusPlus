package eu.tricht.gamesense.panel

import eu.tricht.gamesense.Tick
import eu.tricht.gamesense.preferences
import eu.tricht.gamesense.live.*
import eu.tricht.gamesense.visual.*
import java.awt.*
import java.awt.event.*
import javax.imageio.ImageIO
import javax.swing.*
import javax.swing.border.LineBorder
import kotlin.math.*

private const val W = 870
private const val H = 600
internal val brandIcon by lazy {ImageIO.read(Mini::class.java.getResource("/icon.png"))}

object PanelWindow {
    private var frame: JFrame? = null
    fun toggle() {
        val w=frame
        if(w!=null && w.isVisible && w.state!=JFrame.ICONIFIED) w.isVisible=false else open()
    }
    fun open() = EventQueue.invokeLater {
        val w = frame ?: create().also { frame = it }
        w.extendedState = JFrame.NORMAL
        w.isVisible = true
        w.toFront()
        w.requestFocus()
    }

    private fun create() = JFrame("GameSense++ - Control Panel").apply {
        isUndecorated = true
        isResizable = false
        iconImage = brandIcon
        defaultCloseOperation = JFrame.HIDE_ON_CLOSE
        val desk = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
        val panel = ControlPanel()
        contentPane = if (desk.width >= W && desk.height >= H) panel else JScrollPane(panel).apply {
            preferredSize = Dimension(min(desk.width,W+20),min(desk.height,H+20))
        }
        rootPane.registerKeyboardAction({ isVisible = false },KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW)
        pack()
        Placement.restore(this,"panel")
    }
}

private class Sidebar : Surface() {
    private var artPath = ""
    private var art = portrait("")
    private fun portrait(path: String): Image {
        val source = runCatching { if (path.isNotBlank()) ImageIO.read(java.io.File(path)) else null }.getOrNull()
            ?: ImageIO.read(javaClass.getResource("/skyline.png"))
        val w = min(source.width,source.height*202/240).coerceAtLeast(1)
        val h = min(source.height,source.width*240/202).coerceAtLeast(1)
        val crop=source.getSubimage((source.width-w)/2,(source.height-h)/2,w,h)
        return ImageIcon(crop.getScaledInstance(202,240,Image.SCALE_AREA_AVERAGING)).image
    }
    private val music = glyph(3)
    private val connections = glyph(2)
    private val title = place(label("",14,true),26,301,182,21)
    private val artist = place(label("",13,false,blue),26,323,182,21)
    private fun elapsed(ms: Long) = "%d:%02d".format(ms/60000, ms/1000%60)

    fun refresh() {
        val path = preferences.get("portrait", "")
        if (path != artPath) { art = portrait(path); artPath = path }
        val sample = Lyrics.playback(nowMs())
        title.text = sample?.track?.title ?: "No Spotify track"
        artist.text = sample?.track?.artist ?: if (!Settings.read("lyrics") && Visualizer.mode != Mode.VINYL &&
            Visualizer.mode != Mode.LYRICS) "Lyrics disabled" else "Waiting for playback"
        title.toolTipText = title.text
        artist.toolTipText = artist.text
        repaint()
    }

    override fun draw(g: Graphics2D) = with(g) {
        val skin=Appearance.theme
        fade(0,height,skin.light,skin.mid)
        fillRect(0,0,width,height)
        color = Color(skin.dark)
        fillRoundRect(12,13,210,249,8,8)
        color = Color.WHITE; fillRoundRect(12,12,210,248,8,8)
        clipRect(16,16,202,240)
        drawImage(art,16,16,null)
        clip = null

        fun group(y: Int, h: Int, name: String, icon: Image) {
            color = Color.WHITE; fillRoundRect(12,y,210,h,10,10)
            fade(y,27,0xffffff,skin.light); fillRoundRect(13,y+1,208,33,9,9)
            color = Color(skin.base); fillRect(13,y+28,208,h-30)
            drawImage(icon,23,y+4,null)
            font = font(13,true); color = blue; drawString(name,50,y+19)
        }
        val song = Lyrics.playback(nowMs())
        group(270,123,if (song?.paused == true) "Paused" else "Now playing",music)
        val duration = song?.track?.lengthMs ?: 0
        val pos = if (song == null) 0L else (song.position + if (song.paused) 0L else nowMs()-song.at).coerceIn(0,duration)
        color = Color(0x7d91af); fillRoundRect(26,350,182,13,4,4)
        fade(351,10,0xcdd7e5,0xffffff); fillRect(27,351,180,11)
        for (i in 0 until (pos*30/duration.coerceAtLeast(1)).toInt()) {
            fade(352,9,0x95ff83,0x16ad2a); fillRect(28+i*6,352,5,9)
        }
        font = font(12); color = ink; drawString(elapsed(pos),26,380)
        val time = elapsed(duration); drawString(time,208-fontMetrics.stringWidth(time),380)
        group(405,145,"Connections",connections)
        fun state(i: Int, name: String, value: String, ok: Boolean) {
            val y = 454 + i * 27
            lamp(25,y-10,ok)
            font = font(12,true); color = ink; drawString(name,42,y)
            font = font(12); color = blue; drawString(value,208-fontMetrics.stringWidth(value),y)
        }
        state(0,"SteelSeries GG",if (Preview.connected) "Online" else "Waiting",Preview.connected)
        state(1,"Spotify",when { song == null -> "Idle"; song.paused -> "Paused"; else -> "Playing" }, song != null)
        val orders = Settings.read("orders")
        val tracking = orders && Orders.status() != "Waiting for tracking tab"
        state(2,"Grubhub",when { !orders -> "Off"; tracking -> "Tracking"; else -> "Ready" },orders)
        val discord = Settings.read("discordEnabled")
        val room = if (discord) Voice.room(nowMs()) else null
        state(3,"Discord",when { !discord -> "Off"; room == null -> "Waiting"; else -> "Connected" },room != null)
    }
}

internal class ControlPanel : Surface() {
    private val side = place(Sidebar(),3,33,234,564)
    private val monitor = place(Monitor(),252,46,600,149)
    private val icon = brandIcon.getScaledInstance(18,18,Image.SCALE_SMOOTH)
    private val cards = CardLayout()
    private val pages = place(JPanel(cards),253,236,598,308)
    private val tabs = listOf("Visualizers","Display","Integrations","Artwork","Tools")
    private var selectedTab = 0
    private val spotify = label("")
    private val delivery = label("")
    private val discord = label("")
    private val sound = label("")
    private var sidebarAt = 0L
    private val timer = Timer(65) { e ->
        (e.source as Timer).delay=if(Options.gaming)200 else 65
        updatePreview()
    }

    init {
        preferredSize = Dimension(W,H)
        place(CaptionButton(false) { (SwingUtilities.getWindowAncestor(this) as? JFrame)?.state = JFrame.ICONIFIED },814,5,23,23)
        place(CaptionButton(true) { SwingUtilities.getWindowAncestor(this)?.isVisible = false },840,5,23,23)
        val drag = object : MouseAdapter() {
            private var point: Point? = null
            override fun mousePressed(e: MouseEvent) { point = if (e.y < 33 && SwingUtilities.isLeftMouseButton(e)) e.point else null }
            override fun mouseDragged(e: MouseEvent) {
                val p = point ?: return
                SwingUtilities.getWindowAncestor(this@ControlPanel)?.let { Placement.move(it,e.xOnScreen-p.x,e.yOnScreen-p.y) }
            }
        }
        addMouseListener(drag); addMouseMotionListener(drag)
        val widths = listOf(104,81,116,89,63)
        tabs.forEachIndexed { i, name ->
            val image = glyph(if (i == 3) 5 else i)
            val tab = object : SkinButton(name, { showTab(i) }) {
                override fun draw(g: Graphics2D) = with(g) {
                    val on = selectedTab == i
                    val t = if (on) 0 else 3
                    color = Color(0x8a96af); fillRoundRect(0,t,width,height+6,7,7)
                    fade(0,30,0xffffff,if (on) paper.rgb else 0xdad8cd)
                    fillRoundRect(1,t+1,width-2,height+5,6,6)
                    if (on || model.isRollover) {
                        color = Color(Appearance.theme.accent); fillRoundRect(1,t,width-2,4,4,4)
                    }
                    if(i!=4)drawImage(image,5,7,null)
                    color = if (on) blue else ink; font = font(12,on); drawString(name,if(i==4)14 else 29,22)
                }
            }
            place(tab,252+widths.take(i).sum(),205,widths[i],31)
        }
        place(Check("Enable visualizers","visuals"),710,205,143,27)
        pages.add(effectsPage(),tabs[0])
        pages.add(displayPage(),tabs[1])
        pages.add(integrationPage(),tabs[2])
        pages.add(artworkPage(),tabs[3])
        pages.add(toolsPage(),tabs[4])
        pages.add(advancedPage(),"Advanced")
        place(SkinButton("Appearance..."){ Appearance.open(this) },253,554,117,31)
        place(SkinButton("Mini player"){ Mini.open() },375,554,101,31)
        place(SkinButton("OLED designer"){ Designer.open() },481,554,122,31)
        place(SkinButton("Profiles..."){ Options.open(this) },608,554,114,31)
        place(SkinButton("Close to tray") { SwingUtilities.getWindowAncestor(this)?.isVisible = false },727,554,125,31)
        addHierarchyListener {
            if (isShowing) { updatePreview(); timer.start() } else {
                monitor.showArtwork(null)
                timer.stop()
            }
        }
        updatePreview()
    }

    internal fun showTab(index: Int) {
        monitor.showArtwork(null)
        selectedTab = index
        cards.show(pages,tabs[index])
        updatePreview()
        repaint()
    }

    private fun updatePreview() {
        monitor.repaint()
        val now = nowMs()
        if (now - sidebarAt >= 350) {
            sidebarAt = now
            side.refresh()
        }
        if (selectedTab == 2) {
            spotify.text = Lyrics.status
            delivery.text = if (Settings.read("orders")) Orders.status() else "Off"
            discord.text = when {
                !Settings.read("discordEnabled") -> "Off"
                Voice.room(now) != null -> "Connected"
                else -> Voice.status
            }
            sound.text = OutputMeter.status
        }
    }

    private fun page() = JPanel(null).apply { background = paper }
    private fun toolsPage()=page().apply {
        section("Player and games",10)
        fun tool(name:String,desc:String,index:Int,action:()->Unit){
            place(SkinButton(name,action).apply{toolTipText=desc},17+index%2*285,43+index/2*38,275,32)
        }
        tool("Skin Studio","Colors, lettering, artwork, borders and motion",0){ SkinStudio.open(this) }
        tool("After Dark","Album colors, bass glow and CRT",1){ AfterDark.open(this) }
        tool("Music settings","Lyric timing and automatic skin changes",2){ MusicPlus.open(this) }
        tool("Spotify queue","View upcoming tracks",3){ MusicPlus.queue(this) }
        tool("Listening library","Bookmarks, cards and statistics",4){ MusicLibrary.open(this) }
        tool("Desktop overlays","Transparent lyrics and Discord speakers",5){ DesktopLayers.open(this) }
        tool("Game profiles","Focus mode, hardware and OLED game data",6){ GameProfiles.open(this) }
        tool("Save now-playing card","Export a PNG",7){ MusicLibrary.export(this) }
        section("GameSense++   /   "+Release.version,199)
        place(SkinButton("Setup wizard"){ Welcome.open(this) },17,242,170,38)
        place(SkinButton("Updates"){ Release.open(this) },198,242,171,38)
        place(SkinButton("Feedback and errors"){ Reports.open(this) },380,242,197,38)
    }
    private fun effectsPage() = page().apply {
        Mode.entries.drop(1).forEachIndexed { i, mode ->
            place(EffectButton(mode),14+i%3*194,13+i/3*102,182,93)
        }
        place(JSeparator(),15,221,568,2)
        place(Check("Full spectrum during lyric gaps","autoSpectrum"),16,232,290,27)
        place(Check("Bass-reactive keyboard RGB","bassLights"),310,232,274,27)
        place(label("Bass pulse artwork",12,true,blue),17,267,132,27)
        val choice = place(label("",12),152,267,169,27)
        Settings.bind { choice.text = Visualizer.artwork.label }
        place(SkinButton("Browse presets...") { showTab(3) },326,266,130,28)
        place(SkinButton("Choose logo...") { Settings.chooseLogo(this) },464,266,118,28)
    }

    private fun artworkPage() = page().apply {
        val cards=Preset.entries.mapIndexed { i,preset ->
            place(ArtworkButton(preset,monitor),11+i%4*146,46+i%12/4*70,138,65)
        }
        val empty=place(label("No matching artwork. Try a different name.",13,true,blue),153,132,352,26)
        val search=place(JTextField().apply {
            font=font()
            toolTipText="Search both collections by name"
            accessibleContext.accessibleName="Search all artwork"
        },243,9,145,28)
        var category=if((Visualizer.artwork as? Preset)?.ordinal?.let { it>=12 }==true)1 else 0
        var page=0
        val back=SkinButton("<"){}
        val next=SkinButton(">"){}
        val groups=mutableListOf<SkinButton>()
        fun gallery() {
            monitor.showArtwork(null)
            val query=search.text.trim()
            val matches=cards.filterIndexed { i,b ->
                if(query.isBlank()) i/12==category
                else b.text.contains(query,true) || b.preset.name.contains(query,true)
            }
            groups.forEachIndexed { i,b -> b.isEnabled=query.isNotEmpty() || i!=category }
            cards.forEach { it.isVisible=false }
            matches.drop(page*12).take(12).forEachIndexed { i,b ->
                b.setLocation(11+i%4*146,46+i/4*70)
                b.isVisible=true
            }
            empty.isVisible=matches.isEmpty()
            back.isVisible=matches.size>12
            next.isVisible=matches.size>12
            back.isEnabled=page>0
            next.isEnabled=(page+1)*12<matches.size
            repaint()
        }
        for((i,name) in listOf("Classic","Hip-hop").withIndex()){
            groups+=place(SkinButton(name){
                category=i;page=0;search.text="";gallery()
            },11+i*83,9,79,28)
        }
        place(label("Search",12,true,blue),188,9,54,28).labelFor=search
        place(back,392,9,31,28).apply { toolTipText="Previous results";addActionListener{page--;gallery()} }
        place(next,425,9,31,28).apply { toolTipText="Next results";addActionListener{page++;gallery()} }
        search.document.addDocumentListener(object:javax.swing.event.DocumentListener {
            override fun changedUpdate(e:javax.swing.event.DocumentEvent) {page=0;gallery()}
            override fun insertUpdate(e:javax.swing.event.DocumentEvent)=changedUpdate(e)
            override fun removeUpdate(e:javax.swing.event.DocumentEvent)=changedUpdate(e)
        })
        place(SkinButton("Choose logo...") { Settings.chooseLogo(this) },465,9,122,28)
        gallery()
        val artist=place(label("",12,true,blue),14,262,306,29)
        var name=""
        val save=place(SkinButton("Save for artist"){
            ArtistArt.set(ArtistArt.current(),Visualizer.artwork as? Preset ?: return@SkinButton)
        },325,262,137,29)
        val clear=place(SkinButton("Clear artist"){ ArtistArt.set(ArtistArt.current(),null) },468,262,119,29)
        save.toolTipText="Remember this preset for the current Spotify artist in Bass pulse mode."
        fun refreshArtist(){
            name=ArtistArt.current()
            val preset=ArtistArt.saved(name)
            artist.text=if(name.isBlank())"Play Spotify to save an artist preset" else name+"  /  "+(preset?.label?:"Default")
            artist.toolTipText=artist.text
            save.isEnabled=name.isNotBlank() && Visualizer.artwork is Preset
            clear.isEnabled=preset!=null
        }
        val poll=Timer(500){refreshArtist()}
        addHierarchyListener { if(isShowing){refreshArtist();poll.start()}else poll.stop() }
        refreshArtist()
    }

    private fun JPanel.section(title: String, y: Int) {
        place(label(title,14,true,blue),19,y,553,22)
        place(JSeparator(),19,y+26,558,2)
    }

    private fun displayPage() = page().apply {
        section("Song information",12)
        place(Check("Show song information","songInfo"),20,46,265,26)
        place(Check("Show song icon","songIcon"),304,46,265,26)
        place(Check("Show artist first","songInfoFlip"),20,76,265,26)
        place(Check("Show scrolling separator","songSeparator"),304,76,265,26)
        section("Discord voice participants",112)
        place(Check("Show on both OLEDs","voiceOled"),20,146,265,26)
        place(Check("Show in mini player","voiceMini"),304,146,265,26)
        place(label("Connect Discord under Integrations. Hiding participants keeps voice connected.",12),20,176,555,22)
        section("System display and mini player",210)
        place(Check("Show volume slider","volume"),20,243,265,26)
        place(Check("Match text to skin","matchText"),304,243,265,26)
        place(label("Clock and refresh rate",12),20,273,265,27)
        place(SkinButton("Advanced..."){cards.show(pages,"Advanced")},304,272,124,28)
    }

    private fun advancedPage() = page().apply {
        section("Advanced   /   Clock",12)
        place(Check("Show clock","clock"),20,45,254,26)
        place(Check("Show clock icon","clockIcon"),304,45,266,26)
        place(Check("Display clock periodically","clockPeriodically"),20,75,260,26)
        section("Standard display timing",116)
        place(label("Refresh interval"),20,156,122,28)
        val rate = place(JSpinner(SpinnerNumberModel(Tick.tickRateInMs().toInt(),1,Int.MAX_VALUE,10)),150,156,97,28)
        Settings.bind { rate.value = Tick.tickRateInMs().toInt() }
        place(label("ms"),255,156,36,28)
        place(SkinButton("Set interval") {
            try { rate.commitEdit(); Settings.setTick(rate.value as Int) }
            catch (_: java.text.ParseException) { rate.value = Tick.tickRateInMs().toInt() }
        },298,156,110,28)
        place(label("Shorter intervals update the display more often and can increase CPU usage.",12),20,194,555,24)
          place(SkinButton("Back to Display"){showTab(1)},20,251,144,28)
          place(SkinButton("Performance tracker..."){Performance.open(this)},298,251,184,28)
    }

    private fun integrationPage() = page().apply {
        section("Spotify",7)
        place(Check("Live synced lyrics","lyrics"),20,39,192,27)
        place(spotify,222,39,207,27)
        place(SkinButton("Lyrics cache..."){LyricCacheUI.open(this)},435,39,141,27)
        place(label("LRCLIB receives title, artist, album and length on cache misses.",12),20,68,555,22)
        section("Optional integrations",95)
        place(Check("Discord voice","discordEnabled"),20,129,192,27)
        place(discord,222,129,207,27)
        place(SkinButton("Voice settings..."){Voice.configure(this)},435,129,141,27)
        place(Check("Grubhub tracking","orders"),20,161,192,27)
        place(delivery,222,161,354,27)
        place(label("Click Grubhub for GameSense in Edge on the order page. Keep the tab open.",12),20,191,555,22)
        section("Audio input",219)
        place(label("Windows playback output",13,true),20,250,250,27)
        place(sound,304,250,270,27)
        place(label("Visualizers use your default playback device. Audio stays on this PC.",12),20,276,556,22)
    }

    override fun draw(g: Graphics2D) = with(g) {
        val skin=Appearance.theme
        color = Color(skin.dark); fillRect(0,0,W,H)
        color = Color(skin.mid); fillRect(1,1,W-2,H-2)
        color = Color(skin.base); fillRect(3,33,W-6,H-36)
        paint = LinearGradientPaint(0f,0f,0f,33f,floatArrayOf(0f,.05f,.13f,.26f,.8f,.95f,1f),
            intArrayOf(skin.dark,skin.light,skin.mid,skin.mid,skin.mid,skin.dark,skin.dark).map { Color(it) }.toTypedArray())
        fillRect(0,0,W,33)
        drawImage(icon,8,7,null)
        font = Font("Trebuchet MS",Font.BOLD,16)
        color = Color(skin.dark); drawString("GameSense++  -  Control Panel",35,23)
        color = Color.WHITE; drawString("GameSense++  -  Control Panel",34,22)
        color = Color(0x8a96af); drawRect(252,235,599,309)

        Unit
    }
}
