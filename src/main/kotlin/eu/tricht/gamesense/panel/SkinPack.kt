package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import java.awt.*
import java.awt.image.BufferedImage
import java.io.*
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.imageio.ImageIO

/**
 * Fixed-size pixel planes. A shared pack has no archive entries, file paths, image
 * metadata, embedded codecs, formulas or remote resources. Legacy styles stay text.
 */
internal object SkinPack {
    private const val magic=0x47535032 // GSP2
    const val limit=540000
    val layers=listOf("Original","Still","Rain","Snow","Stardust","Fireflies")
    private val folder by lazy {
        File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"),"GameSensePlus/skins")
    }
    private fun local(k:Skin)=File(folder,k.name+".gsppskin")
    fun load(k:Skin):SkinStyle? {
        val file=local(k)
        if(!file.isFile)return null
        return runCatching { read(file).takeIf {it.base==k} }.getOrNull()
    }
    fun save(s:SkinStyle){
        val path=local(s.base).toPath()
        if(s==SkinStyle(s.base)){ Files.deleteIfExists(path); return }
        Files.createDirectories(path.parent)
        val temp=Files.createTempFile(path.parent,"pack-",".tmp")
        try {
            Files.write(temp,encode(s))
            Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)
        } finally {Files.deleteIfExists(temp)}
    }

    fun read(file:File):SkinStyle {
        require(file.isFile && file.length() in 1L..limit.toLong())
        return decode(file.inputStream().use { it.readNBytes(limit+1) })
    }
    fun encode(s:SkinStyle):ByteArray {
        val text=s.encode().toByteArray(Charsets.US_ASCII)
        if(s.art==null && s.overlay==null && s.layer=="Original")return text
        require(s.layer in layers && text.size<=192)
        val data=ByteArrayOutputStream()
        DataOutputStream(data).use { out ->
            out.writeInt(magic)
            out.writeByte(text.size)
            out.write(text)
            out.writeByte(layers.indexOf(s.layer))
            out.writeByte((if(s.art==null)0 else 1)+(if(s.overlay==null)0 else 2))
            fun plane(image:BufferedImage,w:Int,h:Int) {
                require(image.width==w && image.height==h)
                val pixels=image.getRGB(0,0,w,h,null,0,w)
                for(p in pixels)out.writeInt(if(p ushr 24==0)0 else p)
            }
            s.art?.let { plane(it,187,78) }
            s.overlay?.let { plane(prepare(it,true),548,219) }
        }
        return data.toByteArray()
    }
    fun decode(data:ByteArray):SkinStyle {
        require(data.size in 1..limit)
        if(data.size<=192 && String(data,Charsets.US_ASCII).startsWith("GSPLUS1|"))
            return SkinStyle.parse(String(data,Charsets.US_ASCII))
        val input=DataInputStream(ByteArrayInputStream(data))
        require(data.size>=7 && input.readInt()==magic)
        val n=input.readUnsignedByte()
        require(n in 1..192 && input.available()>=n+2)
        val style=SkinStyle.parse(String(input.readNBytes(n),Charsets.US_ASCII))
        val layer=input.readUnsignedByte()
        val flags=input.readUnsignedByte()
        require(layer in layers.indices && flags in 0..3)
        val count=(if(flags and 1!=0)187*78 else 0)+(if(flags and 2!=0)548*219 else 0)
        require(input.available()==count*4)
        fun plane(w:Int,h:Int)=BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB).apply {
            setRGB(0,0,w,h,IntArray(w*h){input.readInt()},0,w)
        }
        val art=if(flags and 1!=0)plane(187,78) else null
        val overlay=if(flags and 2!=0)prepare(plane(548,219),true) else null
        return style.copy(layer=layers[layer],art=art,overlay=overlay)
    }
    fun picture(file:File,overlay:Boolean):BufferedImage {
        require(file.isFile && file.length() in 1L..12_582_912L)
        return ImageIO.createImageInputStream(file).use { input ->
            val reader=ImageIO.getImageReaders(input).next()
            try {
                require(reader.formatName.equals("png",true) || !overlay && reader.formatName.equals("jpeg",true))
                reader.setInput(input,true,true)
                val w=reader.getWidth(0);val h=reader.getHeight(0)
                require(w in 1..8192 && h in 1..8192 && w.toLong()*h<=24_000_000L)
                val step=maxOf(1,w/1100,h/600)
                val raw=reader.read(0,reader.defaultReadParam.apply{setSourceSubsampling(step,step,0,0)})
                try {prepare(raw,overlay)} finally {raw.flush()}
            } finally {reader.dispose()}
        }
    }
    fun prepare(raw:BufferedImage,overlay:Boolean):BufferedImage {
        val w=if(overlay)548 else 187
        val h=if(overlay)219 else 78
        val out=BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB)
        val g=out.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            if(overlay){
                g.drawImage(raw,0,0,w,h,null)
                // Remove anything outside the trim, even opaque pixels over labels or controls.
                g.composite=AlphaComposite.Clear
                g.fillRect(13,4,522,28)
                g.fillRect(13,37,522,84)
                g.fillRect(13,122,522,34)
                g.fillRect(13,164,522,45)
            } else {
                val scale=maxOf(w.toDouble()/raw.width,h.toDouble()/raw.height)
                val dx=(w/scale).toInt().coerceIn(1,raw.width)
                val dy=(h/scale).toInt().coerceIn(1,raw.height)
                val x=(raw.width-dx)/2;val y=(raw.height-dy)/2
                g.color=Color(0x080812);g.fillRect(0,0,w,h)
                g.drawImage(raw,0,0,w,h,x,y,x+dx,y+dy,null)
            }
        } finally {g.dispose()}
        return out
    }
}
