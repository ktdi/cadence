package app.cadence.player.domain

/**
 * Builds the A-Z labels for the Folders tab from whatever list is currently shown.
 * Tree mode lists subfolders first, then songs in that folder, matching the UI.
 */
object FolderIndex {
    fun labels(
        folderNames: List<String>,
        songTitles: List<String> = emptyList(),
    ): List<String> = folderNames + songTitles

    fun shouldShow(labels: List<String>): Boolean = ArtistIndex.shouldShowBar(labels.size)

    fun indexForLetter(labels: List<String>, letter: Char): Int? =
        ArtistIndex.indexForLetter(labels, letter)
}
