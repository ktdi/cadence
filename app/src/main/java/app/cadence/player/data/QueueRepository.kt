package app.cadence.player.data

import app.cadence.player.data.db.CadenceDatabase
import app.cadence.player.data.db.MetaEntity
import app.cadence.player.data.db.QueueEntity
import app.cadence.player.data.db.QueueItemEntity
import app.cadence.player.domain.QueueEngine
import app.cadence.player.domain.QueueSnapshot
import app.cadence.player.domain.RepeatMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class QueueRepository(private val db: CadenceDatabase) {
    private val mutex = Mutex()
    private val engine = QueueEngine(idGenerator = { System.currentTimeMillis() + (idBump++) })
    private var idBump = 0
    private val loaded = CompletableDeferred<Unit>()
    private val _queues = MutableStateFlow(engine.userQueues())
    val queues: StateFlow<List<QueueSnapshot>> = _queues.asStateFlow()
    private val _active = MutableStateFlow(engine.active())
    val active: StateFlow<QueueSnapshot> = _active.asStateFlow()

    suspend fun load() = mutex.withLock {
        try {
            val stored = db.queueDao().getQueues()
            if (stored.isEmpty()) {
                persistLocked()
                publishLocked()
                return
            }
            val items = db.queueDao().getAllItems().groupBy { it.queueId }
            val snapshots = stored.map { entity ->
                QueueSnapshot(
                    id = entity.id,
                    name = entity.name,
                    trackIds = items[entity.id].orEmpty().sortedBy { it.position }.map { it.trackId },
                    currentIndex = entity.currentIndex,
                    positionMs = entity.positionMs,
                    shuffleEnabled = entity.shuffleEnabled,
                    repeatMode = runCatching { RepeatMode.valueOf(entity.repeatMode) }.getOrDefault(RepeatMode.OFF),
                    shuffleOrder = entity.shuffleOrder.split(',').mapNotNull { it.toIntOrNull() },
                    sortOrder = entity.sortOrder,
                )
            }
            val activeId = db.metaDao().get(KEY_ACTIVE)?.toLongOrNull() ?: snapshots.first().id
            engine.restore(snapshots, activeId)
            publishLocked()
        } finally {
            loaded.complete(Unit)
        }
    }

    suspend fun ensureLoaded() {
        loaded.await()
    }

    suspend fun mutate(block: QueueEngine.() -> Unit): QueueSnapshot {
        ensureLoaded()
        return mutex.withLock {
            engine.block()
            persistLocked()
            publishLocked()
            engine.active()
        }
    }

    suspend fun snapshot(): QueueSnapshot {
        ensureLoaded()
        return mutex.withLock { engine.active() }
    }

    suspend fun updatePlaybackPosition(positionMs: Long) {
        ensureLoaded()
        mutex.withLock {
            engine.setPosition(positionMs)
            db.queueDao().updatePosition(engine.activeQueueId, engine.active().positionMs)
            publishLocked()
        }
    }

    suspend fun updatePlaybackIndex(index: Int, positionMs: Long) {
        ensureLoaded()
        mutex.withLock {
            engine.setCurrentIndex(index, positionMs)
            val active = engine.active()
            db.queueDao().updateIndex(active.id, active.currentIndex, active.positionMs)
            publishLocked()
        }
    }

    fun all(): List<QueueSnapshot> = engine.allQueues
    fun engine(): QueueEngine = engine

    private suspend fun persistLocked() {
        val existing = db.queueDao().getQueues().map { it.id }.toSet()
        val current = engine.allQueues
        existing.filter { id -> current.none { it.id == id } }.forEach { id ->
            db.queueDao().deleteItems(id)
            db.queueDao().deleteQueue(id)
        }
        current.forEach { snapshot ->
            db.queueDao().replaceQueue(
                QueueEntity(
                    id = snapshot.id,
                    name = snapshot.name,
                    currentIndex = snapshot.currentIndex,
                    positionMs = snapshot.positionMs,
                    shuffleEnabled = snapshot.shuffleEnabled,
                    repeatMode = snapshot.repeatMode.name,
                    shuffleOrder = snapshot.shuffleOrder.joinToString(","),
                    sortOrder = snapshot.sortOrder,
                ),
                snapshot.trackIds.mapIndexed { index, trackId ->
                    QueueItemEntity(snapshot.id, index, trackId)
                },
            )
        }
        db.metaDao().put(MetaEntity(KEY_ACTIVE, engine.activeQueueId.toString()))
    }

    private fun publishLocked() {
        _queues.value = engine.userQueues()
        _active.value = engine.active()
    }

    companion object {
        private const val KEY_ACTIVE = "active_queue_id"
    }
}
