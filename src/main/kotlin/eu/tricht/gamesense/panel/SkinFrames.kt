package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import java.awt.*
import java.awt.image.BufferedImage
import java.util.concurrent.*
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream

/** Decode selected regions off the Swing thread, never retain the source sheets. */
internal object SkinFrames {
    private data class Assets(val chrome:Chrome,val image:BufferedImage)
    private val entries=mutableMapOf<Skin,CompletableFuture<Assets>>()
    private val recent=linkedSetOf<Skin>()
    private var browsing=false

    @Synchronized fun beginGallery(){ browsing=true }
    @Synchronized fun endGallery(selected:Skin){
        browsing=false
        touch(selected)
    }
    @Synchronized internal fun retained()=entries.keys.toSet()

    private fun touch(skin:Skin) {
        recent.remove(skin)
        recent.add(skin)
        if(recent.size>3) recent.remove(recent.first())
        entries.keys.toList().filterNot { it in recent }.forEach {
            entries.remove(it)?.cancel(false)
            DeckType.release(it)
        }
    }
    private val worker = ThreadPoolExecutor(0,1,8,TimeUnit.SECONDS,LinkedBlockingQueue<Runnable>(),
        ThreadFactory { task -> Thread(task,"Skin loader").apply { isDaemon=true } })

    private fun decode(skin:Skin):BufferedImage {
        val (asset,bounds) = when(skin) {
            Skin.TOKYO -> "extra-dark" to Rectangle(38,135,340,158)
            Skin.VAMPIRE -> "extra-dark" to Rectangle(39,617,338,161)
            Skin.TERMINAL -> "extra-dark" to Rectangle(36,1120,344,165)
            Skin.AERO -> "extra-light" to Rectangle(42,92,348,123)
            Skin.CRYSTAL -> "extra-light" to Rectangle(42,469,348,123)
            Skin.HOLO -> "extra-light" to Rectangle(42,849,348,126)
            Skin.MATCHA -> "extra-light" to Rectangle(42,1229,348,124)
            Skin.NIGHT, Skin.LUNA, Skin.SAKURA ->
                "decks" to Rectangle(35,skin.y+(if(skin==Skin.NIGHT)11 else 0),351,151)
            else -> {
                val index = -skin.y-1
                "scenes" to Rectangle(index%2*768+3,index/2*341+3,762,335)
            }
        }
        val frame=read(asset,bounds)
        val result=BufferedImage(187,78,BufferedImage.TYPE_INT_RGB)
        val g=result.createGraphics()
        try {
            g.drawImage(frame.getScaledInstance(187,78,Image.SCALE_AREA_AVERAGING),0,0,null)
        } finally { g.dispose();frame.flush() }
        return result
    }

    fun read(asset:String,bounds:Rectangle):BufferedImage =
        requireNotNull(javaClass.getResourceAsStream("/$asset.png")).use { raw ->
            MemoryCacheImageInputStream(raw).use { input ->
                val decoder=ImageIO.getImageReadersByFormatName("png").next()
                try {
                    decoder.input=input
                    decoder.read(0,decoder.defaultReadParam.apply{sourceRegion=bounds})
                } finally {decoder.dispose()}
            }
        }

    @Synchronized private fun request(skin:Skin):CompletableFuture<Assets> {
        if(!browsing && recent.lastOrNull()!=skin)touch(skin)
        return entries.getOrPut(skin) {
            CompletableFuture.supplyAsync({Assets(Chrome.make(skin),decode(skin))},worker)
        }
    }

    private fun assets(skin:Skin):Assets? {
        val future=request(skin)
        if(!EventQueue.isDispatchThread())return future.join()
        return if(future.isCompletedExceptionally)null else future.getNow(null)
    }

    fun chrome(skin:Skin):Chrome?=assets(skin)?.chrome
    fun image(skin:Skin):BufferedImage?=assets(skin)?.image
    fun ready(skin:Skin,then:(Boolean)->Unit) {
        request(skin).whenComplete { _,failure -> EventQueue.invokeLater { then(failure==null) } }
    }
}
