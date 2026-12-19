package eu.tricht.gamesense.panel

import eu.tricht.gamesense.live.*
import eu.tricht.gamesense.preferences
import java.awt.geom.Ellipse2D
import eu.tricht.gamesense.visual.*
import java.awt.*
import java.awt.event.*
import java.io.File
import javax.swing.*
import kotlin.concurrent.thread
import kotlin.math.*

internal object Mini {
    @Volatile var active=false
    enum class View { STANDARD, COMPACT, LYRICS }
    private val holder=lazy {
        JFrame("GameSense++ Mini").apply {
            isUndecorated=true
            isAlwaysOnTop=preferences.getBoolean("pin",true)
            contentPane=Deck()
            pack()
            Placement.restore(this,"mini")
            round(this)
            iconImage=brandIcon
        }
    }
    private fun round(w:Window) {
        if(w.graphicsConfiguration.device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT))
            w.shape=java.awt.geom.RoundRectangle2D.Double(0.0,0.0,w.width.toDouble(),w.height.toDouble(),22.0,22.0)
    }
    fun open() { holder.value.apply { isVisible=true; toFront() } }
    fun currentSkin()=if(holder.isInitialized())(holder.value.contentPane as Deck).skin
        else Skin.entries.find{it.name==preferences.get("deck","")}?:Skin.NIGHT
    private var suspended=false
    fun focusChanged(focused:Boolean){
        if(!holder.isInitialized())return
        val player=holder.value
        if(focused && player.isVisible){
            suspended=true
            player.isVisible=false
        }else if(!focused && suspended){
            suspended=false
            player.isVisible=true
        }
    }
    fun reload() {
        if(holder.isInitialized()) (holder.value.contentPane as Deck).reload()
    }
    enum class Skin(val title:String,val y:Int,val base:Int,val mid:Int,val trim:Int,val lcd:Int) {
        NIGHT("Night Drive",1114,0x0b0917,0x464259,0xc073ff,0x20faff),
        LUNA("Luna 2002",139,0x002e92,0x116df0,0x77dfff,0x9aff38),
        SAKURA("Sakura FM",620,0x882757,0xff9ec9,0xffdae9,0xff55b5),
        TOKYO("Midnight Tokyo",0,0x110e35,0x552391,0xfa64cc,0x63f4ff),
        AERO("Frutiger Aero",0,0x006294,0x50cce8,0xd3fffc,0xa1fc43),
        CRYSTAL("Crystal XP",0,0x344e83,0xa5cef2,0xf1fcff,0x98ddff),
        VAMPIRE("Vampire",0,0x160911,0x801233,0xff5871,0xff5467),
        TERMINAL("Retro Terminal",0,0x021309,0x0c4224,0x57d681,0x73ff81),
        HOLO("Holographic",0,0x564889,0xba9ce8,0x91fff5,0xffaff6),
        MATCHA("Matcha",0,0x304227,0x829654,0xffefba,0xbaf491),
        CHROME("Y2K Chrome",-1,0x141432,0x939acf,0xeeefff,0x82dfff),
        STORE("Japanese Convenience Store",-2,0x12133c,0x3644a2,0xff695a,0x36f5da),
        SEA("Midnight Aquarium",-3,0x01183b,0x026aa5,0x89daff,0x59ffef),
        GOTHIC("Gothic Cathedral",-4,0x230d2e,0x7f2651,0xffbe83,0xff84de),
        COZY("Cozy Bedroom",-5,0x382037,0xb26246,0xffecbf,0xffc378),
        BOOMBOX("Old School Hip-Hop",-6,0x280e23,0xb12c52,0xffb527,0xffdc34)
    }
    internal class Deck(var skin:Skin=Skin.entries.find { it.name==preferences.get("deck","") }?:Skin.NIGHT,
                        val participants:()->Room?={Voice.room(nowMs())}):Surface() {
        internal var playback:(Long)->Sample?=Lyrics::playback
        internal var audioBands:(Long)->FloatArray={OutputMeter.read(it).bars}
        private val blend=TrackBlend()
        private val fx=AfterDark.Effects()
        private var loaded:Skin?=null
        private var pending:Skin?=null
        private var lastTick=0L
        private var lastBody=0L
        private var lastVerse:Verse?=null
        private var lastStatus=""
        private var lastKaraoke=Options.karaoke
        private var lastMatchText=Options.matchText
        private var decay=0.075f
        private val timer=Timer(65) { e ->
            val now=nowMs()
            val sample=playback(now)
            MusicPlus.autoSkin(sample)?.let { if(it!=skin)selectSkin(it,false) }
            val playing=sample?.paused==false
            val activeAudio=view!=View.COMPACT && now-OutputMeter.lastSound<1200
            val transition=Options.transitions && now-entered<3500
            val motion=view!=View.COMPACT && SkinStudio.motion(skin)
            val speaking=view!=View.COMPACT && Voice.mini && participants()?.speaking()!=null
            (e.source as Timer).delay=when {
                Options.gaming -> if(playing || speaking || activeAudio)200 else 350
                activeAudio || transition -> 50
                speaking || playing -> 65
                motion -> 100
                else -> 200
            }
            decay=(now-lastTick).coerceIn(1,1000)*.00116f
            lastTick=now
            if(!playing && !activeAudio && !transition && !speaking && view!=View.COMPACT && now-lastBody<200) {
                if(motion) repaint(17,38,198,81)
            } else {
                lastBody=now
                val lyricsChanged=view==View.LYRICS && (lastVerse!=Lyrics.verse(now) ||
                    lastStatus!=Lyrics.status || lastKaraoke!=Options.karaoke || lastMatchText!=Options.matchText)
                if(view==View.COMPACT || loaded!=skin || AfterDark.pulseActive)repaint()
                else repaint(0,36,width,(if(lyricsChanged)height else 219)-36)
            }
        }
        private var drag:Point?=null
        private var errorUntil=0L
        private var first=0
        private var pinned=preferences.getBoolean("pin",true)
        private var view=View.STANDARD
        private var expandedHeight=preferences.getInt("lyricsHeight",385).coerceIn(353,620)
        private var sizing=false
        private var oldTitle=""
        private var entered=0L
        private var lastText=""
        private var galleryOpen=false
        private var beforeCompact=View.STANDARD
        private val faceKeys=mutableMapOf<SkinButton,Rectangle>()
        private val expand:SkinButton
        private val compact:SkinButton
        private val discord:SkinButton
        private val words:SkinButton
        private val classic:SkinButton
        fun reload() {
            pending=null
            skin=Skin.entries.find{it.name==preferences.get("deck","")}?:Skin.NIGHT
            pinned=preferences.getBoolean("pin",true)
            SwingUtilities.getWindowAncestor(this)?.isAlwaysOnTop=pinned
            expandedHeight=preferences.getInt("lyricsHeight",385).coerceIn(353,620)
            resizeView(View.entries.find{it.name==preferences.get("playerView","")}?:View.STANDARD,false)
        }
        internal fun resizeView(next:View,save:Boolean=true) {
            if(next==View.COMPACT && view!=View.COMPACT)beforeCompact=view
            view=next
            if(isShowing)Voice.setPlayerVisible(next!=View.COMPACT)
            if(save)preferences.put("playerView",next.name)
            val small=view==View.COMPACT
            compact.text=if(small)"Restore" else "Compact"
            expand.text=if(view==View.LYRICS)"Fold" else "Lyrics"
            discord.isVisible=!small
            words.isVisible=view==View.LYRICS
            classic.isVisible=view==View.LYRICS
            faceKeys.forEach { (b,orig) ->
                val bounds=when(b.text) {
                    "Pin"->Rectangle(12,4,37,30)
                    "Close"->Rectangle(503,4,33,28)
                    "Compact","Restore"->Rectangle(469,4,33,28)
                    "Skin"->Rectangle(57,172,49,29)
                    "Lyrics","Fold"->Rectangle(108,172,60,29)
                    "Discord"->Rectangle(17,168,39,36)
                    "Previous"->Rectangle(18,122,60,33)
                    "Pause","Play"->Rectangle(81,122,58,33)
                    "Next"->Rectangle(143,122,61,33)
                    "Shuffle"->Rectangle(424,122,35,33)
                    "Repeat"->Rectangle(460,122,35,33)
                    "Panel"->Rectangle(496,122,35,33)
                    else->null
                }
                if(bounds!=null){
                    b.isVisible=!small || b.text !in listOf("Shuffle","Repeat","Discord")
                    b.bounds=if(small)orig else bounds
                }
            }
            preferredSize=Dimension(548,when(view){View.COMPACT->73;View.STANDARD->219;View.LYRICS->expandedHeight})
            SwingUtilities.getWindowAncestor(this)?.let {
                it.pack()
                round(it)
                Placement.move(it,it.x,it.y,false)
            }
            revalidate();repaint()
        }
        private val glow=mutableMapOf<String,Long>()
        private val bars=FloatArray(32)
        private val toggle:SkinButton
        private val repeatKey:SkinButton
        private var shuffleOn=false
        private var repeatMode=RepeatMode.None
        private var requestedRepeat:RepeatMode?=null
        private var sendingRepeat=false
        private var repeatUntil=0L
        private fun cycleRepeat(){
            val base=requestedRepeat ?: playback(nowMs())?.repeatMode ?: RepeatMode.None
            requestedRepeat=base.next()
            if(!sendingRepeat)sendRepeat()
        }
        private fun sendRepeat(){
            val mode=requestedRepeat ?: return
            sendingRepeat=true
            control("repeat",mode.name){ ok ->
                sendingRepeat=false
                if(mode!=requestedRepeat)sendRepeat()
                else if(!ok)requestedRepeat=null
                else repeatUntil=nowMs()+1800
            }
        }
        private fun control(action:String,value:String="0",done:((Boolean)->Unit)?=null) {
            thread(isDaemon=true) {
                val ok=runCatching {
                    val dir=System.getProperty("jpackage.app-path")?.let{File(it).parentFile}?:File("build/tools")
                    ProcessBuilder(File(dir,"SpotifySession.exe").absolutePath,"--control",action,value).start().waitFor()==0
                }.getOrDefault(false)
                if(!ok || done!=null) EventQueue.invokeLater {
                    if(!ok)errorUntil=nowMs()+2500
                    done?.invoke(ok)
                }
            }
        }

        private fun key(caption:String,x:Int,y:Int,w:Int,h:Int,action:()->Unit):SkinButton {
            val b=object:SkinButton(caption,action) {
                override fun draw(g:Graphics2D)=with(g){
                    if(text=="Lyrics" || text=="Fold" || text=="Skin" || text=="Classic" || text=="Word by word" ||
                       view==View.COMPACT && (text=="Pin" || text=="Panel" || text=="Restore")){
                        val active=text=="Fold" || text=="Pin" && pinned || text=="Classic" && !Options.karaoke || text=="Word by word" && Options.karaoke
                        PlayerKeys.draw(this,skin,text,width,height,model.isPressed,model.isRollover,active)
                        return@with
                    }
                    if(view!=View.COMPACT && text !in listOf("Classic","Word by word")){
                        val light=SkinFrames.chrome(skin)?.light==true
                        color=if(light)Color(0x321c2a) else Color.WHITE
                        when(text) {
                            "Discord"->{
                                color=Color(0x242141);fillOval(21,17,17,17)
                                color=Color.WHITE;font=Font("Segoe UI Symbol",Font.PLAIN,15)
                                drawString("⚙",22,31)
                            }
                            "Pin"->if(pinned){color=Color(skin.lcd);fillOval(29,22,4,4)}
                            "Shuffle"->if(shuffleOn){
                                color=Color(0x090918);fillRoundRect(5,6,25,22,8,8)
                                color=DeckType.ink(skin);stroke=BasicStroke(2f)
                                drawPolyline(intArrayOf(9,13,21,24),intArrayOf(11,11,22,22),4)
                                drawPolyline(intArrayOf(9,13,21,24),intArrayOf(22,22,11,11),4)
                                for(y in intArrayOf(11,22))fillPolygon(intArrayOf(22,27,22),intArrayOf(y-4,y,y+4),3)
                            }
                            "Repeat"->if(repeatMode!=RepeatMode.None){
                                color=Color(0x090918)
                                fillRoundRect(5,6,25,22,8,8)
                                color=DeckType.ink(skin)
                                stroke=BasicStroke(1.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND)
                                drawArc(9,10,8,9,90,90);drawLine(13,10,22,10)
                                fillPolygon(intArrayOf(20,25,20),intArrayOf(7,10,13),3)
                                drawArc(18,14,8,9,270,90);drawLine(13,23,22,23)
                                fillPolygon(intArrayOf(15,10,15),intArrayOf(20,23,26),3)
                                if(repeatMode==RepeatMode.Track){
                                    font=Font("Tahoma",Font.BOLD,10)
                                    drawString("1",(width-fontMetrics.stringWidth("1"))/2,20)
                                }
                            }
                            "Play","Pause"->{
                                // Rebuild the central section from the clean flanks of this skin's key.
                                SkinFrames.chrome(skin)?.let { frame ->
                                    drawImage(frame.plate,14,5,43,27,92,127,99,149,null)
                                }
                                val dark=skin in listOf(Skin.TERMINAL,Skin.BOOMBOX,Skin.CRYSTAL)
                                fun glyph(offset:Int){
                                    if(text=="Play")fillPolygon(intArrayOf(23,23,36),intArrayOf(9+offset,24+offset,16+offset),3)
                                    else {fillRect(21,9+offset,5,15);fillRect(31,9+offset,5,15)}
                                }
                                color=if(dark)Color.BLACK else Color.WHITE;glyph(1)
                                color=if(dark)Color(0xffecd3) else Color(0x111022);glyph(0)
                            }
                        }
                        if(model.isPressed || model.isRollover){
                            color=if(model.isPressed)Color(0,0,0,85) else Color(255,255,255,47)
                            fillRoundRect(1,1,width-2,height-2,9,9)
                        }
                        return@with
                    }
                    val down=model.isPressed
                    color=Color(0x08091a);fillRoundRect(0,0,width,height,8,8)
                    fade(0,height,if(down) skin.trim else 0xffffff,if(down)skin.mid else 0x606480)
                    fillRoundRect(1,1,width-2,height-2,7,7)
                    fade(3,height/2,if(model.isRollover)skin.trim else 0xf4f6ff,if(down)skin.trim else 0xa3a9c1)
                    fillRoundRect(3,3,width-6,height-6,5,5)
                    color=Color(0x17132c)
                    fun triangle(cx:Int,dir:Int) {
                        fillPolygon(intArrayOf(cx-5*dir,cx-5*dir,cx+6*dir),intArrayOf(9,23,16),3)
                    }
                    when(text) {
                        "Close" -> {font=font(15,true);drawString("×",8,17)}
                        "Discord" -> DeckArt.discord(this,skin)
                        "Pause" -> { fillRect(16,9,5,14);fillRect(26,9,5,14) }
                        "Play" -> triangle(24,1)
                        "Previous" -> { fillRect(11,9,3,14);triangle(20,-1);triangle(30,-1) }
                        "Next" -> { triangle(16,1);triangle(26,1);fillRect(33,9,3,14) }
                        else -> {
                            font=font(12,true)
                            drawString(text,(width-fontMetrics.stringWidth(text))/2,(height+fontMetrics.ascent-fontMetrics.descent)/2)
                        }
                    }
                }
            }
            b.toolTipText=caption
            b.cursor=Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
            faceKeys[b]=Rectangle(x,if(y==123)35 else y,w,h)
            return place(b,x,y,w,h)
        }
        init {
            preferredSize=Dimension(548,219)
            compact=key("Compact",211,5,67,23){ resizeView(if(view==View.COMPACT)beforeCompact else View.COMPACT) }
            expand=key("Lyrics",281,5,51,23){ resizeView(if(view==View.LYRICS)View.STANDARD else View.LYRICS) }
            val choose=key("Skin",335,5,49,23) {
                if(!galleryOpen)selectSkin(Skin.entries[((pending?:skin).ordinal+1)%Skin.entries.size])
            }
            choose.toolTipText="Click to cycle skins, hold to preview"
            val hold=Timer(420) {
                if(choose.model.isPressed && choose.model.isArmed) {
                    choose.model.isArmed=false
                    choose.model.isPressed=false
                    galleryOpen=true
                    timer.stop()
                    SkinFrames.beginGallery()
                    try { DeckArt.gallery(this,skin){selectSkin(it)} } finally {
                        SkinFrames.endGallery(pending?:skin)
                        galleryOpen=false
                        if(isShowing)timer.start()
                    }
                }
            }.apply{isRepeats=false}
            choose.addMouseListener(object:MouseAdapter(){
                override fun mousePressed(e:MouseEvent){if(SwingUtilities.isLeftMouseButton(e))hold.restart()}
                override fun mouseReleased(e:MouseEvent){hold.stop()}
                override fun mouseExited(e:MouseEvent){hold.stop()}
            })
            key("Panel",387,5,54,23){PanelWindow.toggle()}.apply {
                toolTipText="Control panel • Right-click for music and skins"
                componentPopupMenu=JPopupMenu().also { menu ->
                    menu.add(JMenuItem("Spotify queue").apply { addActionListener {MusicPlus.queue(this@Deck)} })
                    menu.add(JMenuItem("Timing and auto skins").apply { addActionListener {MusicPlus.open(this@Deck)} })
                    menu.add(JMenuItem("Skin Studio").apply { addActionListener {SkinStudio.open(this@Deck)} })
                    menu.add(JMenuItem("After Dark").apply { addActionListener {AfterDark.open(this@Deck)} })
                    menu.add(JMenuItem("Desktop overlays").apply { addActionListener {DesktopLayers.open(this@Deck)} })
                    menu.addSeparator()
                    menu.add(JMenuItem("Bookmark this lyric").apply { addActionListener {MusicLibrary.bookmark(this@Deck)} })
                    menu.add(JMenuItem("Save now-playing card…").apply { addActionListener {MusicLibrary.export(this@Deck)} })
                    menu.add(JMenuItem("Listening library").apply { addActionListener {MusicLibrary.open(this@Deck)} })
                }
            }
            key("Pin",444,5,49,23){
                pinned=!pinned
                preferences.putBoolean("pin",pinned)
                SwingUtilities.getWindowAncestor(this)?.isAlwaysOnTop=pinned
                repaint()
            }.toolTipText="Pin or unpin the player above other windows"
            key("Close",510,5,28,23){SwingUtilities.getWindowAncestor(this)?.isVisible=false}
            key("Shuffle",424,123,35,33){control("shuffle")}
            repeatKey=key("Repeat",460,123,35,33){cycleRepeat()}.apply{toolTipText="Repeat off — click to repeat all"}
            key("Previous",10,123,47,32){control("previous")}.apply{toolTipText="Previous track"}
            toggle=key("Play",59,123,47,32){control("toggle")}
            toggle.toolTipText="Play or pause"
            key("Next",108,123,47,32){control("next")}.apply{toolTipText="Next track"}
            discord=key("Discord",11,173,76,33){Voice.configure(this)}
            discord.toolTipText="Discord settings"
            words=key("Word by word",183,222,107,21){Settings.toggle("karaoke",true)}
            classic=key("Classic",293,222,72,21){Settings.toggle("karaoke",false)}
            words.toolTipText="Highlight each word in the player and on the OLEDs"
            classic.toolTipText="Follow whole lines with the original two-line OLED paging"
            resizeView(View.entries.find{it.name==preferences.get("playerView","")}?:View.STANDARD,false)
            addHierarchyListener {
                if(it.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong()!=0L && active!=isShowing) {
                    Voice.setPlayerVisible(isShowing && view!=View.COMPACT)
                    active=isShowing
                    if(active) timer.start() else timer.stop()
                    Visualizer.refresh()
                }
            }
            val mouse=object:MouseAdapter(){
                override fun mousePressed(e:MouseEvent){
                    if(e.clickCount==2 && e.y<32){compact.doClick(0);return}
                    sizing=view==View.LYRICS && e.y>=height-12
                    drag=if(e.y<32)e.point else null
                    if(view!=View.COMPACT && e.y in 124..154 && e.x in 212..421) Lyrics.playback(nowMs())?.let {
                        control("seek",((e.x-220).coerceIn(0,192)*it.track.lengthMs/193).toString())
                    }
                    if(e.y in 164..214 && e.x>170) first+=3
                }
                override fun mouseMoved(e:MouseEvent){
                    cursor=if(view==View.LYRICS && e.y>=height-12)Cursor.getPredefinedCursor(Cursor.S_RESIZE_CURSOR) else Cursor.getDefaultCursor()
                }
                override fun mouseReleased(e:MouseEvent){
                    if(sizing)preferences.putInt("lyricsHeight",expandedHeight)
                    sizing=false;drag=null
                }
                override fun mouseDragged(e:MouseEvent){
                    if(sizing){expandedHeight=(e.y+5).coerceIn(353,620);resizeView(view,false);return}
                    val p=drag?:return
                    SwingUtilities.getWindowAncestor(this@Deck)?.let{Placement.move(it,e.xOnScreen-p.x,e.yOnScreen-p.y)}
                }
            }
            addMouseListener(mouse);addMouseMotionListener(mouse)
        }
        private fun selectSkin(next:Skin,persist:Boolean=true) {
            pending=next
            SkinFrames.ready(next) { ready ->
                if(pending!=next)return@ready
                pending=null
                if(ready){
                    skin=next
                    if(persist)preferences.put("deck",skin.name)
                } else errorUntil=nowMs()+2500
                repaint()
            }
        }
        override fun draw(g:Graphics2D)=with(g){
            val now=nowMs()
            val s=playback(now)
            shuffleOn=s?.shuffle==true
            if(!sendingRepeat && (s?.repeatMode==requestedRepeat || now>=repeatUntil))requestedRepeat=null
            val mode=s?.repeatMode ?: RepeatMode.None
            if(mode!=repeatMode){
                repeatMode=mode
                repeatKey.toolTipText=when(mode){
                    RepeatMode.None->"Repeat off — click to repeat all"
                    RepeatMode.List->"Repeat all — click to repeat one"
                    RepeatMode.Track->"Repeat one — click to turn off"
                }
            }
            val duration=s?.track?.lengthMs?.coerceAtLeast(1L)?:1L
            val pos=if(s==null)0 else (s.position+if(s.paused)0 else now-s.at).coerceIn(0,duration)
            val state=if(s!=null&&!s.paused)"Pause" else "Play"
            if(toggle.text!=state)toggle.text=state
            val k=skin
            color=Color(k.base);fillRect(0,0,width,height)
            if(view==View.COMPACT){
                fade(0,32,k.mid,k.base);fillRect(2,2,544,31)
                color=Color(k.trim);drawRoundRect(1,1,545,height-3,13,13)
                drawLine(10,31,537,31);drawLine(10,160,537,160)
                color=Color.WHITE;font=DeckType.font(k,if(k.title.length>11)12 else 13)
                drawImage(brandIcon,8,6,19,19,null)
                val name=if(k==Skin.STORE)"JP Convenience Store" else k.title
                if(fontMetrics.stringWidth(name)>173)font=font.deriveFont(11f)
                drawString(name,33,21)
            }
            val track=s?.track
            val title=when {
                now<errorUntil -> "Control unavailable"
                track==null -> "Open Spotify"
                else -> track.artist+" - "+track.title
            }
            if(title!=lastText){oldTitle=lastText;lastText=title;entered=now;first=0}
            val shift=if(Options.transitions && oldTitle.isNotEmpty()) (24*(1-(now-entered)/420.0).coerceIn(0.0,1.0).pow(2)).toInt() else 0
            fun Graphics2D.marquee(x:Int,y:Int,w:Int) {
                val region=clip
                clipRect(x,y-17,w,22)
                font=DeckType.text(k,if(view==View.COMPACT)15 else 14,title)
                val length=fontMetrics.stringWidth(title)
                val scroll=if(length<=w)0 else ((maxOf(now-entered-1200,0)/36)%(length+38)).toInt()
                if(shift>0)drawString(oldTitle,x,y+shift-24)
                drawString(title,x-scroll,y+shift)
                if(length>w)drawString(title,x-scroll+length+38,y+shift)
                clip=region
            }
            if(view==View.COMPACT){
                color=Color(0x070511);fillRoundRect(162,35,375,31,7,7)
                color=fx.accent(k,Lyrics.image(track));marquee(171,55,356)
                fillRect(164,64,(371*pos/duration).toInt(),2)
                return@with
            }
            setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            val chrome=SkinFrames.chrome(k)
            if(chrome!=null){
                drawImage(chrome.plate,0,0,null)
                if(clipBounds==null || clipBounds.y==0)loaded=k
            } else loaded=null
            val artWidth=DeckArt.coverWidth(k)
            val art=create(17,38,artWidth,81) as Graphics2D
            art.scale(artWidth/187.0,81.0/78)
            DeckArt.cover(art,k,now,0,0)
            art.translate(-12,-38)
            blend.paint(art,track,Lyrics.image(track),now,Options.transitions && !Options.gaming)
            art.dispose()
            SkinStudio.border(this,k)
            val light=fx.accent(k,Lyrics.image(track))
            fx.beat(this,now)
            val accent=light.rgb
            fx.lcd(this){
            color=light
            if(state=="Pause")fillPolygon(intArrayOf(224,224,234),intArrayOf(51,62,56),3)
            else {fillRect(224,51,3,11);fillRect(230,51,3,11)}
            digitalTime(this,pos)
            fillRect(315,50,2,14)
            marquee(328,62,196)
            val audio=audioBands(now)
            for(i in bars.indices) {
                bars[i]=maxOf(audio[i],bars[i]-decay)
                for(j in 0..(bars[i]*12).toInt().coerceAtMost(12)){
                    color=if(j>=6 && k==Skin.TOKYO)Color(k.lcd) else light
                    fillRect(222+9*i+i/2,108-j*3,8,2)
                }
            }
            }
            val x=(193*pos/duration).toInt()
            fade(137,6,accent,light.darker().rgb)
            fillRoundRect(218,137,x+3,6,6,6)
            if(chrome!=null)drawImage(chrome.thumb,212+x,128,16,24,null)
            if(view==View.LYRICS && hitClip(0,219,width,height-219)){
                lastVerse=Lyrics.verse(now)
                lastStatus=Lyrics.status
                lastKaraoke=Options.karaoke
                lastMatchText=Options.matchText
                DeckArt.lyrics(this,k,height,lastVerse,lastStatus)
            }
            if(Voice.mini) drawRoom(this,participants(),now)
            else {
                color=voiceColor(); font=voiceFont("Voice")
                drawString("Voice participants hidden",183,191)
            }
        }
        private val segments=intArrayOf(0x3f,6,0x5b,0x4f,0x66,0x6d,0x7d,7,0x7f,0x6f)
        private fun digitalTime(g:Graphics2D,pos:Long) {
            val pen=g.create() as Graphics2D
            pen.translate(244,48)
            pen.shear(-0.14,0.0)
            val minutes=(pos/60000).toInt()
            val seconds=(pos/1000%60).toInt()
            if(minutes>=100)pen.scale(.81,1.0)
            fun digit(n:Int) {
                val bits=segments[n%10]
                if(bits and 1!=0)pen.fillRoundRect(1,0,9,2,2,2)
                if(bits and 2!=0)pen.fillRoundRect(9,1,2,7,2,2)
                if(bits and 4!=0)pen.fillRoundRect(9,9,2,7,2,2)
                if(bits and 8!=0)pen.fillRoundRect(1,15,9,2,2,2)
                if(bits and 16!=0)pen.fillRoundRect(0,9,2,7,2,2)
                if(bits and 32!=0)pen.fillRoundRect(0,1,2,7,2,2)
                if(bits and 64!=0)pen.fillRoundRect(1,7,9,2,2,2)
                pen.translate(14,0)
            }
            if(minutes>=100)digit(minutes/100)
            digit(minutes/10);digit(minutes)
            pen.fillRect(0,4,2,3);pen.fillRect(0,11,2,3)
            pen.translate(5,0)
            digit(seconds/10);digit(seconds)
            pen.dispose()
        }
        private fun voiceColor():Color {
            if(SkinFrames.chrome(skin)?.light==true)return Color(0x281427)
            if(!Options.matchText)return Color.WHITE
            val c=DeckType.ink(skin)
            return Color(191+c.red/4,191+c.green/4,191+c.blue/4)
        }
        private fun voiceFont(text:String,size:Int=12)=if(Options.matchText)DeckType.text(skin,size,text) else font(size,true)
        private fun drawRoom(g:Graphics2D,room:Room?,now:Long)=with(g){
            color=voiceColor();font=voiceFont("Voice")
            if(room==null || room.people.isEmpty()){
                drawString(if(room==null)Voice.status else "Waiting for voice participants",183,191)
                return@with
            }
            val people=room.people
            if(first>=people.size)first=0
            glow.entries.removeIf { it.value<now }
            for(p in people) if(p.talking && !p.muted && !p.deaf)glow[p.key]=now+240
            val speaker=room.speaking()
            if(speaker!=null && people.indexOf(speaker) !in first..first+2) first=people.indexOf(speaker)/3*3
            people.drop(first).take(3).forEachIndexed { i,p ->
                font=voiceFont(p.name)
                val x=179+i*(if(skin==Skin.MATCHA)84 else 90)
                val live=glow.containsKey(p.key) && !p.muted && !p.deaf
                color=if(live)SkinStudio.ring(this,skin,x,now) else Color(if(p.muted||p.deaf)0xff625e else 0xb1adcc)
                fillOval(x-2,171,36,36)
                val old=clip
                clip(Ellipse2D.Double(x.toDouble(),173.0,32.0,32.0))
                color=Color(0x322950);fillRect(x,173,32,32)
                if(p.picture!=null)drawImage(p.picture,x,173,32,32,null)
                else { color=Color.WHITE;drawString(p.name.take(1).uppercase(),x+11,194) }
                clip=old
                val nameWidth=if(skin==Skin.MATCHA)40 else 47
                color=voiceColor();clipRect(x+38,166,nameWidth,41)
                drawString(elide(fontMetrics,p.name,nameWidth),x+38,if(live||p.muted||p.deaf)186 else 194)
                if(live){
                    color=if(SkinFrames.chrome(skin)?.light==true)Color(0x008849) else Color(0x5aff9b)
                    for(j in 0..4){
                        val h=3+((now/85+3*j)%9).toInt()
                        fillRect(x+40+j*5,201-h,3,h)
                    }
                } else if(p.muted||p.deaf)DeckArt.badges(this,x+40,189,p.muted,p.deaf)
                clip=old
            }
            color=voiceColor();font=voiceFont(room.notice,11)
            val noticeX=if(skin==Skin.MATCHA)429 else 448
            val available=if(skin==Skin.MATCHA)48 else 76
            clipRect(noticeX,166,available,40)
            if(now<room.until){
                drawString(elide(fontMetrics,room.notice.substringBeforeLast(' '),available),noticeX,185)
                drawString(elide(fontMetrics,room.notice.substringAfterLast(' '),available),noticeX,201)
            } else drawString(if(people.size>3)"More >" else if(skin==Skin.MATCHA)"×"+people.size else "Voice  /  "+people.size,noticeX,194)
        }
        private fun elide(m:FontMetrics,text:String,w:Int):String {
            if(m.stringWidth(text)<=w)return text
            var end=text.length
            while(end>0 && m.stringWidth(text.substring(0,end)+"…")>w)end=text.offsetByCodePoints(end,-1)
            return text.substring(0,end)+"…"
        }
    }
}
