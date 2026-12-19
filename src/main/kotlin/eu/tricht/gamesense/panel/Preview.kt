package eu.tricht.gamesense.panel

/** Snapshot of the most recent frame successfully sent to GG. No polling of the devices. */
data class Preview(val label: String, val pixels: IntArray? = null, val top: String = "", val bottom: String = "") {
    companion object {
        @Volatile var current = Preview("Waiting", top = "GameSense++")
        @Volatile var connected = false
    }
}
