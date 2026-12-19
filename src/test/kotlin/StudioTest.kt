import eu.tricht.gamesense.panel.*
import eu.tricht.gamesense.live.*
import eu.tricht.gamesense.visual.Canvas
import java.awt.image.BufferedImage
import javax.swing.*
import javax.imageio.ImageIO
import java.io.File
import kotlin.test.*

class StudioTest {
    @Test fun playerLabelsFit(){
        val g=BufferedImage(548,219,BufferedImage.TYPE_INT_RGB).createGraphics()
        try {
            for(k in Mini.Skin.entries)for((text,width) in mapOf("Skin" to 49,"Lyrics" to 51,"Fold" to 51,"Word by word" to 107,"Classic" to 72,"Restore" to 67,"Panel" to 54,"Pin" to 49)){
                val f=PlayerKeys.type(g,k,text,width)
                assertTrue(f.size>=12 && g.getFontMetrics(f).stringWidth(text)<=width-8,"${k.name} $text")
            }
        } finally {g.dispose()}
    }
    @Test fun repeatCycleAndBadge(){
        val modes=generateSequence(RepeatMode.None){it.next()}.take(4).toList()
        assertEquals(listOf(RepeatMode.None,RepeatMode.List,RepeatMode.Track,RepeatMode.None),modes)
        val base="QQ==\tQg==\tQw==\t180000\t60000\tpaused"
        assertNull(Lyrics.decode(base,0)?.repeatMode)
        val samples=modes.map { mode ->
            assertNotNull(Lyrics.decode(base+"\t\t"+mode.name,0)).also{
                assertTrue(it.paused)
                assertEquals(mode,it.repeatMode)
            }
        }
        val skin=Mini.Skin.VAMPIRE
        checkNotNull(SkinFrames.chrome(skin))
        SwingUtilities.invokeAndWait {
            val deck=Mini.Deck(skin){null}
            deck.resizeView(Mini.View.STANDARD,false)
            deck.size=deck.preferredSize
            val icons=samples.map { s ->
                deck.playback={s}
                val canvas=BufferedImage(548,219,BufferedImage.TYPE_INT_RGB)
                val g=canvas.createGraphics()
                deck.printAll(g)
                g.dispose()
                ImageIO.write(canvas,"png",File("build/repeat-"+s.repeatMode+".png"))
                canvas.getRGB(460,122,35,33,null,0,35).contentHashCode()
            }
            assertEquals(3,icons.distinct().size)
            assertEquals(icons.first(),icons.last())
        }
    }
    @Test fun albumCrossfade() {
        fun solid(rgb:Int)=BufferedImage(2,2,BufferedImage.TYPE_INT_RGB).apply {
            for(x in 0..1)for(y in 0..1)setRGB(x,y,rgb)
        }
        val deck=TrackBlend()
        fun sample(name:String,color:Int,t:Long,on:Boolean=true):java.awt.Color {
            val canvas=BufferedImage(210,125,BufferedImage.TYPE_INT_RGB)
            val g=canvas.createGraphics()
            deck.paint(g,Track(name,"Artist","Album",120000),solid(color),t,on)
            g.dispose()
            return java.awt.Color(canvas.getRGB(90,60))
        }
        sample("A",0xff0000,0)
        sample("B",0xff,1000)
        assertEquals(255,sample("B",0xff,1240).red)
        val half=sample("B",0xff,1730)
        assertTrue(half.red in 126..129 && half.blue in 126..129)
        assertEquals(255,sample("B",0xff,2500).blue)
        assertEquals(0,sample("B",0xff,4500).blue)
        sample("C",0xff0000,5000,false)
        assertEquals(java.awt.Color.BLACK,sample("C",0xff0000,5750,false))
    }
    @Test fun allSkinsAnimateAndStop() {
        fun frame(s:Mini.Skin,ms:Long,moving:Boolean):Int {
            val image=BufferedImage(187,78,BufferedImage.TYPE_INT_RGB)
            val g=image.createGraphics()
            DeckArt.cover(g,s,ms,0,0,moving)
            g.dispose()
            return image.getRGB(0,0,187,78,null,0,187).contentHashCode()
        }
        assertEquals(16,Mini.Skin.entries.map {frame(it,0,false)}.distinct().size)
        Mini.Skin.entries.forEach {
            assertEquals(frame(it,0,false),frame(it,980,false),it.name)
            assertNotEquals(frame(it,0,true),frame(it,980,true),it.name)
        }
    }
    @Test fun karaokeAndSnapping() {
        val cues=Lrc.parse("[00:00.0]<00:00.00>One <00:00.80>two\n[00:03.00]Stay here now")
        assertEquals("One two",cues.first().text)
        assertEquals(4..6,Lrc.verse(cues,900,6000).word)
        assertTrue(Lrc.verse(cues,900,6000).precise)
        assertEquals(5..8,Lrc.verse(cues,4500,6000).word)
        assertFalse(Lrc.verse(cues,4500,6000).precise)
        val a=Lrc.display(cues,900,6000,true)
        val b=Lrc.display(cues,200,6000,true)
        assertNull(Lrc.display(cues,900,6000,false)!!.highlight)
        val c=Canvas()
        fun bitmap(line:Lines?)=c.draw(eu.tricht.gamesense.visual.Mode.LYRICS,500,eu.tricht.gamesense.visual.Meter.silent,line,null)
        assertFalse(bitmap(a).contentEquals(bitmap(b)))
        assertFalse(c.transition("A","B",0).contentEquals(c.transition("A","B",500)))
        assertEquals(452,Placement.align(443,548,0,1000,true))
        assertEquals(443,Placement.align(443,548,0,1000,false))
        assertEquals(-1920,Placement.align(-1910,548,-1920,0,true))
    }
    @Test fun layersAndPixelsRoundTrip(){
        val data=LayoutData()
        data.dot(127,39,false)
        data.layers.add(Layer("Text","HELLO",0,0))
        data.layers.add(Layer("Icon","FOX",70,0))
        val restored=LayoutData.decode(data.encode())
        assertEquals(data.layers,restored.layers)
        assertEquals(-1,restored.image(0).getRGB(127,39))
        assertTrue((0..60).any{x-> (0..13).any{y->restored.image(0).getRGB(x,y)==-1}})
        val c=Canvas()
        assertFalse(c.startup(0).contentEquals(c.startup(2100)))
    }
    @Test fun themedLetters(){
        val was=Options.matchText
        try {
            Options.matchText=true
            assertEquals(16,Mini.Skin.entries.map { DeckType.ink(it) }.distinct().size)
            assertNotEquals(DeckType.font(Mini.Skin.VAMPIRE,14),DeckType.font(Mini.Skin.TERMINAL,14))
            Options.matchText=false
            assertEquals(1,Mini.Skin.entries.map { DeckType.font(it,14) }.distinct().size)
        } finally {Options.matchText=was}
    }
    @Test fun boundedArtwork(){
        val skins=Mini.Skin.entries
        skins.forEach { assertNotNull(SkinFrames.chrome(it)) }
        val warm=skins.takeLast(3)
        assertEquals(warm.toSet(),SkinFrames.retained())
        val old=SkinFrames.image(warm.last())
        SkinFrames.beginGallery()
        try {
            for(s in skins) assertNotNull(SkinFrames.image(s))
            assertEquals(16,SkinFrames.retained().size)
        } finally { SkinFrames.endGallery(skins.first()) }
        assertEquals((warm.takeLast(2)+skins.first()).toSet(),SkinFrames.retained())
        assertSame(old,SkinFrames.image(warm.last()))
    }
    @Test fun staticSkinTiles(){
        val images=Mini.Skin.entries.map { k ->
            val frame=assertNotNull(SkinFrames.chrome(k))
            val cover=assertNotNull(SkinFrames.image(k))
            fun render():Int {
                val image=DeckArt.thumbnail(k,frame,cover)
                if(k==Mini.Skin.VAMPIRE) ImageIO.write(image,"png",File("build/gallery-vampire.png"))
                return image.getRGB(0,0,398,159,null,0,398).contentHashCode()
            }
            render().also { assertEquals(it,render()) }
        }
        assertEquals(16,images.distinct().size)
    }
    @Test fun windowsRender(){
        SkinFrames.beginGallery()
        try { renderGallery() } finally { SkinFrames.endGallery(Mini.Skin.NIGHT) }
    }
    private fun renderGallery(){
        Mini.Skin.entries.forEach { checkNotNull(SkinFrames.image(it)); checkNotNull(SkinFrames.chrome(it)) }
        SwingUtilities.invokeAndWait {
            val before=Appearance.theme
            val panel=ControlPanel()
            fun capture(c:JPanel,name:String){
                c.size=c.preferredSize
                fun layout(root:java.awt.Container) {
                    root.doLayout()
                    root.components.filterIsInstance<java.awt.Container>().forEach(::layout)
                }
                layout(c)
                val img=BufferedImage(c.width,c.height,BufferedImage.TYPE_INT_RGB)
                val g=img.createGraphics()
                c.printAll(g)
                g.dispose()
                ImageIO.write(img,"png",File("build/$name.png"))
            }
            try{
                Theme.entries.forEach {Appearance.theme=it;capture(panel,it.name)}
                Appearance.theme=Theme.LUNA
                panel.showTab(4)
                capture(panel,"tools-page")
                val people=listOf(Member("1","Kai",muted=true),Member("2","Mio",true),Member("3","Ren",muted=true,deaf=true))
                val room=Room().next(people.take(2),100).next(people,200)
                assertEquals("Ren joined",room.notice)
                assertEquals("Ren left",room.next(people.take(2),300).notice)
                assertEquals("Mio",room.speaking()?.name)
                assertFalse(Voice.valid("https://example.org/overlay/voice/1/2"))
                assertTrue(Voice.valid("https://streamkit.discord.com/overlay/voice/1/2?hide_names=false"))
                assertTrue(Canvas().voice(people[1],"Speaking").any{it!=0})
                for(skin in Mini.Skin.entries)
                    capture(Mini.Deck(skin){room.copy(until=Long.MAX_VALUE)}.apply {
                        resizeView(Mini.View.STANDARD,false)
                        playback={now->Sample(Track("NEW LIFE","Don Toliver","",183000),102000,now)}
                        audioBands={FloatArray(32){((it*7%13)+2)/15f}}
                    },"mini-"+skin.name)
                val previousKaraoke=Options.karaoke
                try {
                    Options.karaoke=true
                    for(k in listOf(Mini.Skin.VAMPIRE,Mini.Skin.TERMINAL,Mini.Skin.TOKYO)){
                        val preview=Mini.Deck(k){room.copy(until=Long.MAX_VALUE)}.apply {
                            resizeView(Mini.View.LYRICS,false)
                            playback={now->Sample(Track("NEW LIFE","Don Toliver","",183000),102000,now)}
                            audioBands={FloatArray(32){((it*7%13)+2)/15f}}
                        }
                        preview.size=preview.preferredSize
                        val canvas=BufferedImage(548,preview.height,BufferedImage.TYPE_INT_RGB)
                        val pen=canvas.createGraphics()
                        preview.printAll(pen)
                        pen.smooth()
                        pen.clipRect(8,245,532,preview.height-251)
                        DeckArt.lyrics(pen,k,preview.height,Verse("Light on the highway","Neon rain on my window","Drifting through the city",5..8,false),"")
                        pen.dispose()
                        ImageIO.write(canvas,"png",File("build/themed-"+k.name+".png"))
                    }
                }finally { Options.karaoke=previousKaraoke }
                val deck=Mini.Deck(Mini.Skin.NIGHT){room.copy(until=Long.MAX_VALUE)}
                deck.resizeView(Mini.View.COMPACT,false)
                capture(deck,"compact")
                deck.resizeView(Mini.View.LYRICS,false)
                val modes=deck.components.filterIsInstance<JButton>().filter{it.text in listOf("Word by word","Classic")}
                assertEquals(2,modes.count{it.isVisible})
                val oldMode=Options.karaoke
                try {
                    modes.single{it.text=="Classic"}.doClick(0)
                    assertFalse(Options.karaoke)
                    modes.single{it.text=="Word by word"}.doClick(0)
                    assertTrue(Options.karaoke)
                } finally { Settings.toggle("karaoke",oldMode) }
                capture(deck,"expanded")
                val demo=ImageIO.read(File("build/expanded.png"))
                val brush=demo.createGraphics()
                brush.smooth()
                brush.clipRect(10,245,527,demo.height-256)
                DeckArt.lyrics(brush,deck.skin,demo.height,Verse("Light on the highway","Neon rain on my window","Drifting through the city",5..8,false),"")
                brush.dispose()
                ImageIO.write(demo,"png",File("build/expanded.png"))
                val pause=Mini.Deck().apply{resizeView(Mini.View.STANDARD,false)}.components.filterIsInstance<JButton>().single{it.text=="Play"}
                pause.text="Pause"
                val icon=BufferedImage(47,32,BufferedImage.TYPE_INT_RGB)
                val pen=icon.createGraphics()
                pause.printAll(pen)
                pen.dispose()
                assertEquals(icon.getRGB(23,16),icon.getRGB(33,16))
                assertNotEquals(icon.getRGB(23,16),icon.getRGB(28,16))
                ImageIO.write(icon,"png",File("build/pause.png"))
                val editor=Designer.Editor()
                val buttons=editor.components.filterIsInstance<JButton>()
                buttons.single{it.text=="Clear"}.doClick(0)
                buttons.single{it.text=="+ Clock"}.doClick(0)
                val grid=editor.components.single{it.width==768}
                fun mouse(id:Int,x:Int,y:Int) {
                    grid.dispatchEvent(java.awt.event.MouseEvent(grid,id,0,1024,x,y,1,false,1))
                }
                mouse(501,30,24)
                mouse(506,300,84)
                capture(editor,"designer")
                val shot=ImageIO.read(File("build/designer.png"))
                assertTrue((310..515).any{x->(153..223).any{y->shot.getRGB(x,y)==-1}})
            }finally{Appearance.theme=before}
        }
    }
}
