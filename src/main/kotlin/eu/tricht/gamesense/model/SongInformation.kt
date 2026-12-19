package eu.tricht.gamesense.model

data class SongInformation(
    val fullSongName: String
) {
    private val artistText = ScrollingText(fullSongName.substringBefore(" - ", ""))
    private val songText = ScrollingText(fullSongName.substringAfter(" - "))
    fun artist() = artistText.text
    fun song() = songText.text
}
