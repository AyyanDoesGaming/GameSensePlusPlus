package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import java.awt.Color
import java.awt.Font
import java.util.concurrent.ConcurrentHashMap

/** Type and foreground colours for the dark LCD and lyric pane. */
internal object DeckType {
    private class Face(name: String, fallback: String) {
        private val family by lazy {
            if (name != Font.DIALOG && Font(name, Font.PLAIN, 12).family == Font.DIALOG) fallback else name
        }
        private val fonts = ConcurrentHashMap<Int, Font>()
        fun clear()=fonts.clear()
        fun at(size: Int, bold: Boolean): Font {
            val style = if (bold) Font.BOLD else Font.PLAIN
            val key = size * 2 + style
            return fonts[key] ?: fonts.computeIfAbsent(key) { Font(family, style, size) }
        }
    }

    private class Palette(name: String, foreground: Int, secondary: Int, fallback: String = Font.SANS_SERIF) {
        val face = Face(name, fallback)
        val ink = Color(foreground)
        val muted = Color(secondary)
    }

    private val palettes = Skin.entries.associateWith { skin ->
        when (skin) {
            Skin.NIGHT -> Palette("Bahnschrift", 0x42faff, 0xb5a8dd)
            Skin.LUNA -> Palette("Tahoma", 0xadff51, 0x9ebce4)
            Skin.SAKURA -> Palette("Trebuchet MS", 0xff85ca, 0xd3aabc)
            Skin.TOKYO -> Palette("Cascadia Mono", 0xff59d3, 0x91c7df, Font.MONOSPACED)
            Skin.AERO -> Palette("Segoe UI", 0xb3ff69, 0x94cbdb)
            Skin.CRYSTAL -> Palette("Verdana", 0xb2eaff, 0xa6b6d5)
            Skin.VAMPIRE -> Palette("Georgia", 0xff5367, 0xc9a5b3, Font.SERIF)
            Skin.TERMINAL -> Palette("Lucida Console", 0x91ff19, 0x90c479, Font.MONOSPACED)
            Skin.HOLO -> Palette("Century Gothic", 0xffbafc, 0xa5c8de)
            Skin.MATCHA -> Palette("Cambria", 0xc5f6a1, 0xbabda1, Font.SERIF)
            Skin.CHROME -> Palette("Bahnschrift SemiCondensed", 0xc5edff, 0xa6b3dc)
            Skin.STORE -> Palette("Yu Gothic UI", 0x4effdb, 0xcdafbc)
            Skin.SEA -> Palette("Segoe UI Semibold", 0x73fff0, 0x89bfdc)
            Skin.GOTHIC -> Palette("Palatino Linotype", 0xffcd8a, 0xcca7da, Font.SERIF)
            Skin.COZY -> Palette("Constantia", 0xffca8b, 0xd5ae9d, Font.SERIF)
            Skin.BOOMBOX -> Palette("Arial Black", 0xffdc34, 0xe3a482)
        }
    }
    private val classic = Face("Consolas", Font.MONOSPACED)
    private val composite = Face(Font.DIALOG, Font.DIALOG)
    private val classicMuted = Color(0xa7a6bb)
    private val accents = Skin.entries.associateWith {
        Color(when (it) {
            Skin.TOKYO -> 0xff42cb
            Skin.VAMPIRE -> 0xff263b
            Skin.TERMINAL -> 0x91ff19
            else -> it.lcd
        })
    }

    fun release(skin:Skin)=palettes.getValue(skin).face.clear()
    private val studioFaces=ConcurrentHashMap<String,Face>()
    fun ink(skin: Skin): Color = SkinStudio.style(skin).accent ?:
        if (Options.matchText) palettes.getValue(skin).ink else accents.getValue(skin)
    fun muted(skin: Skin): Color = if (Options.matchText) palettes.getValue(skin).muted else classicMuted
    fun font(skin: Skin, size: Int, bold: Boolean = true): Font {
        val family=SkinStudio.style(skin).face
        val face=when {
            !Options.matchText -> classic
            family=="Original" -> palettes.getValue(skin).face
            else -> studioFaces.computeIfAbsent(family) { Face(it,Font.SANS_SERIF) }
        }
        return face.at(size,bold)
    }

    // Use the JVM's composite font for the entire line if its physical face lacks any glyph.
    // Width measurement and karaoke highlighting must use this same returned font.
    fun text(skin: Skin, size: Int, content: String, bold: Boolean = true): Font {
        val face = font(skin, size, bold)
        return if (content.all { it in ' '..'~' } || face.canDisplayUpTo(content) < 0) face
        else composite.at(size, bold)
    }
}
