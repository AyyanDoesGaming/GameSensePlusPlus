package eu.tricht.gamesense.panel

import java.nio.channels.FileChannel
import java.nio.file.*
import java.nio.file.StandardOpenOption.*
import kotlin.concurrent.thread

/** A second launch requests the existing tray process's panel. No network listener. */
object Instance {
    private val folder = Path.of(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), "GameSensePlus")
    private lateinit var channel: FileChannel
    fun claim(): Boolean {
        Files.createDirectories(folder)
        val request = folder.resolve("show.panel")
        val watcher = FileSystems.getDefault().newWatchService()
        folder.register(watcher, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_MODIFY)
        channel = FileChannel.open(folder.resolve("tray.lock"), CREATE, WRITE)
        if (channel.tryLock() == null) {
            watcher.close()
            channel.close()
            Files.writeString(request, System.nanoTime().toString())
            return false
        }
        thread(isDaemon = true, name = "Panel activation") {
            watcher.use {
                while (true) {
                    val key = it.take()
                    if (key.pollEvents().any { e -> e.context() == request.fileName }) PanelWindow.open()
                    if (!key.reset()) break
                }
            }
        }
        return true
    }
}
