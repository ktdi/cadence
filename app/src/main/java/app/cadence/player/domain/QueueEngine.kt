package app.cadence.player.domain

/**
 * Pure multi-queue engine. Holds up to [maxQueues] independent queues and never
 * talks to Android APIs so it can be unit-tested on the JVM.
 */
class QueueEngine(
    private val maxQueues: Int = 20,
    private val idGenerator: () -> Long = incrementalIds(),
) {
    private val queues = mutableListOf<QueueSnapshot>()
    var activeQueueId: Long = -1L
        private set

    val allQueues: List<QueueSnapshot> get() = queues.toList()
    val queueCount: Int get() = queues.size

    init {
        val first = newQueue("Queue 1")
        queues += first
        activeQueueId = first.id
    }

    fun active(): QueueSnapshot = queue(activeQueueId)

    fun queue(id: Long): QueueSnapshot =
        queues.firstOrNull { it.id == id } ?: error("Unknown queue $id")

    fun createQueue(name: String): QueueSnapshot {
        check(userQueueCount() < maxQueues) { "Cadence supports up to $maxQueues queues" }
        val snapshot = newQueue(name.ifBlank { "Queue ${queues.size + 1}" })
        queues += snapshot
        return snapshot
    }

    fun ensureAudiobookQueue(): QueueSnapshot {
        queues.firstOrNull { it.name == AudiobookCatalog.QUEUE_NAME }?.let { return it }
        val snapshot = newQueue(AudiobookCatalog.QUEUE_NAME)
        queues += snapshot
        return snapshot
    }

    fun userQueues(): List<QueueSnapshot> = queues.filter { it.name != AudiobookCatalog.QUEUE_NAME }

    private fun userQueueCount(): Int = queues.count { it.name != AudiobookCatalog.QUEUE_NAME }

    fun renameQueue(id: Long, name: String) {
        update(id) { it.copy(name = name.ifBlank { it.name }) }
    }

    fun duplicateQueue(id: Long): QueueSnapshot {
        check(userQueueCount() < maxQueues) { "Cadence supports up to $maxQueues queues" }
        val source = queue(id)
        val copy = source.copy(
            id = idGenerator(),
            name = "${source.name} copy",
            sortOrder = queues.size,
        )
        queues += copy
        return copy
    }

    fun reorderQueues(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in queues.indices || toIndex !in queues.indices || fromIndex == toIndex) return
        val item = queues.removeAt(fromIndex)
        queues.add(toIndex, item)
        queues.forEachIndexed { index, snapshot ->
            queues[index] = snapshot.copy(sortOrder = index)
        }
    }

    fun clearQueue(id: Long) {
        update(id) {
            it.copy(
                trackIds = emptyList(),
                currentIndex = 0,
                positionMs = 0L,
                shuffleOrder = emptyList(),
            )
        }
    }

    fun deleteQueue(id: Long) {
        check(queue(id).name != AudiobookCatalog.QUEUE_NAME) { "The Audiobook queue stays available" }
        check(userQueueCount() > 1) { "At least one queue must remain" }
        val index = queues.indexOfFirst { it.id == id }
        require(index >= 0) { "Unknown queue $id" }
        queues.removeAt(index)
        queues.forEachIndexed { i, snapshot -> queues[i] = snapshot.copy(sortOrder = i) }
        if (activeQueueId == id) {
            activeQueueId = queues[index.coerceAtMost(queues.lastIndex)].id
        }
    }

    fun switchQueue(id: Long): QueueSnapshot {
        val snapshot = queue(id)
        activeQueueId = id
        return snapshot
    }

    fun replaceActive(trackIds: List<Long>, startIndex: Int = 0, positionMs: Long = 0L) {
        replace(activeQueueId, trackIds, startIndex, positionMs)
    }

    fun replace(id: Long, trackIds: List<Long>, startIndex: Int = 0, positionMs: Long = 0L) {
        update(id) { current ->
            val index = if (trackIds.isEmpty()) 0 else startIndex.coerceIn(0, trackIds.lastIndex)
            current.copy(
                trackIds = trackIds,
                currentIndex = index,
                positionMs = positionMs,
                shuffleOrder = if (current.shuffleEnabled) shuffledOrder(trackIds.size, index) else emptyList(),
            )
        }
    }

    fun playNext(trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        update(activeQueueId) { current ->
            val insertAt = (current.currentIndex + 1).coerceAtMost(current.trackIds.size)
            val merged = current.trackIds.toMutableList().apply { addAll(insertAt, trackIds) }
            current.copy(
                trackIds = merged,
                shuffleOrder = if (current.shuffleEnabled) shuffledOrder(merged.size, current.currentIndex) else emptyList(),
            )
        }
    }

    fun addToQueue(trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        update(activeQueueId) { current ->
            val merged = current.trackIds + trackIds
            val startIndex = if (current.trackIds.isEmpty()) 0 else current.currentIndex
            current.copy(
                trackIds = merged,
                currentIndex = startIndex,
                shuffleOrder = if (current.shuffleEnabled) shuffledOrder(merged.size, startIndex) else emptyList(),
            )
        }
    }

    fun sendToQueue(targetId: Long, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        update(targetId) { current ->
            current.copy(trackIds = current.trackIds + trackIds)
        }
    }

    fun setCurrentIndex(index: Int, positionMs: Long = 0L) {
        update(activeQueueId) { current ->
            if (current.trackIds.isEmpty()) current.copy(currentIndex = 0, positionMs = 0L)
            else current.copy(currentIndex = index.coerceIn(0, current.trackIds.lastIndex), positionMs = positionMs)
        }
    }

    fun setPosition(positionMs: Long) {
        update(activeQueueId) { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun setShuffle(enabled: Boolean) {
        update(activeQueueId) { current ->
            current.copy(
                shuffleEnabled = enabled,
                shuffleOrder = if (enabled) shuffledOrder(current.trackIds.size, current.currentIndex) else emptyList(),
            )
        }
    }

    fun setRepeat(mode: RepeatMode) {
        update(activeQueueId) { it.copy(repeatMode = mode) }
    }

    fun cycleRepeat(): RepeatMode {
        val next = when (active().repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        setRepeat(next)
        return next
    }

    fun moveTrack(fromIndex: Int, toIndex: Int) {
        update(activeQueueId) { current ->
            if (fromIndex !in current.trackIds.indices || toIndex !in current.trackIds.indices) return@update current
            val ids = current.trackIds.toMutableList()
            val item = ids.removeAt(fromIndex)
            ids.add(toIndex, item)
            val currentId = current.trackIds.getOrNull(current.currentIndex)
            val newIndex = ids.indexOf(currentId).coerceAtLeast(0)
            current.copy(trackIds = ids, currentIndex = newIndex)
        }
    }

    fun removeAt(index: Int) {
        update(activeQueueId) { current ->
            if (index !in current.trackIds.indices) return@update current
            val ids = current.trackIds.toMutableList().apply { removeAt(index) }
            val newIndex = when {
                ids.isEmpty() -> 0
                index < current.currentIndex -> current.currentIndex - 1
                index == current.currentIndex -> current.currentIndex.coerceAtMost(ids.lastIndex)
                else -> current.currentIndex
            }
            current.copy(trackIds = ids, currentIndex = newIndex, positionMs = if (index == current.currentIndex) 0L else current.positionMs)
        }
    }

    fun nextIndex(fromEnded: Boolean = true): Int? {
        val current = active()
        if (current.trackIds.isEmpty()) return null
        if (current.repeatMode == RepeatMode.ONE && fromEnded) return current.currentIndex
        val order = playbackOrder(current)
        val pos = order.indexOf(current.currentIndex).let { if (it < 0) 0 else it }
        val nextPos = pos + 1
        return when {
            nextPos < order.size -> order[nextPos]
            current.repeatMode == RepeatMode.ALL -> order.first()
            else -> null
        }
    }

    fun previousIndex(): Int? {
        val current = active()
        if (current.trackIds.isEmpty()) return null
        val order = playbackOrder(current)
        val pos = order.indexOf(current.currentIndex).let { if (it < 0) 0 else it }
        val prevPos = pos - 1
        return when {
            prevPos >= 0 -> order[prevPos]
            current.repeatMode == RepeatMode.ALL -> order.last()
            else -> current.currentIndex
        }
    }

    fun restore(snapshots: List<QueueSnapshot>, activeId: Long) {
        require(snapshots.isNotEmpty()) { "Backup must contain at least one queue" }
        queues.clear()
        val ordered = snapshots.sortedBy { it.sortOrder }
        val audiobook = ordered.filter { it.name == AudiobookCatalog.QUEUE_NAME }
        val users = ordered.filter { it.name != AudiobookCatalog.QUEUE_NAME }.take(maxQueues)
        queues += users + audiobook
        activeQueueId = queues.firstOrNull { it.id == activeId }?.id ?: queues.first().id
    }

    private fun playbackOrder(snapshot: QueueSnapshot): List<Int> {
        if (!snapshot.shuffleEnabled || snapshot.shuffleOrder.size != snapshot.trackIds.size) {
            return snapshot.trackIds.indices.toList()
        }
        return snapshot.shuffleOrder
    }

    private fun shuffledOrder(size: Int, currentIndex: Int): List<Int> {
        if (size <= 0) return emptyList()
        val rest = (0 until size).filter { it != currentIndex }.shuffled()
        return listOf(currentIndex.coerceIn(0, size - 1)) + rest
    }

    private fun newQueue(name: String) = QueueSnapshot(
        id = idGenerator(),
        name = name,
        trackIds = emptyList(),
        currentIndex = 0,
        positionMs = 0L,
        shuffleEnabled = false,
        repeatMode = RepeatMode.OFF,
        shuffleOrder = emptyList(),
        sortOrder = queues.size,
    )

    private fun update(id: Long, transform: (QueueSnapshot) -> QueueSnapshot) {
        val index = queues.indexOfFirst { it.id == id }
        require(index >= 0) { "Unknown queue $id" }
        queues[index] = transform(queues[index])
    }

    companion object {
        fun incrementalIds(start: Long = 1L): () -> Long {
            var next = start
            return { next++ }
        }
    }
}
