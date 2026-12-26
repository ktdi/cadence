package app.cadence.player.domain

data class TrackFingerprint(
    val id: Long,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
)

data class LibraryScanDiff(
    val added: Set<Long>,
    val changed: Set<Long>,
    val removed: Set<Long>,
    val unchanged: Set<Long>,
) {
    val hasChanges: Boolean
        get() = added.isNotEmpty() || changed.isNotEmpty() || removed.isNotEmpty()

    val dirtyIds: Set<Long>
        get() = added + changed

    companion object {
        fun diff(
            cached: Collection<TrackFingerprint>,
            live: Collection<TrackFingerprint>,
        ): LibraryScanDiff {
            val cachedById = cached.associateBy { it.id }
            val liveById = live.associateBy { it.id }
            val added = LinkedHashSet<Long>()
            val changed = LinkedHashSet<Long>()
            val unchanged = LinkedHashSet<Long>()
            liveById.forEach { (id, fingerprint) ->
                val previous = cachedById[id]
                when {
                    previous == null -> added += id
                    previous.dateModifiedSec != fingerprint.dateModifiedSec ||
                        previous.sizeBytes != fingerprint.sizeBytes -> changed += id
                    else -> unchanged += id
                }
            }
            val removed = cachedById.keys.filterTo(LinkedHashSet()) { it !in liveById }
            return LibraryScanDiff(added, changed, removed, unchanged)
        }
    }
}
