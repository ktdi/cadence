package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class QueueEngineTest {
    private lateinit var engine: QueueEngine

    @Before
    fun setUp() {
        engine = QueueEngine()
    }

    @Test
    fun startsWithOneEmptyQueue() {
        assertThat(engine.queueCount).isEqualTo(1)
        assertThat(engine.active().name).isEqualTo("Queue 1")
        assertThat(engine.active().trackIds).isEmpty()
    }

    @Test
    fun createRenameDuplicateAndCapAtTwenty() {
        val second = engine.createQueue("Road trip")
        engine.renameQueue(second.id, "Night drive")
        assertThat(engine.queue(second.id).name).isEqualTo("Night drive")

        engine.replace(second.id, listOf(1L, 2L, 3L), startIndex = 1, positionMs = 1500L)
        engine.setShuffle(false)
        val copy = engine.duplicateQueue(second.id)
        assertThat(copy.trackIds).containsExactly(1L, 2L, 3L).inOrder()
        assertThat(copy.currentIndex).isEqualTo(1)
        assertThat(copy.positionMs).isEqualTo(1500L)
        assertThat(copy.name).isEqualTo("Night drive copy")

        repeat(17) { engine.createQueue("Q$it") }
        assertThat(engine.queueCount).isEqualTo(20)
        assertThrows(IllegalStateException::class.java) { engine.createQueue("overflow") }
    }

    @Test
    fun switchClearDeleteAndReorder() {
        val a = engine.activeQueueId
        val b = engine.createQueue("B").id
        engine.replace(a, listOf(10L, 11L))
        engine.replace(b, listOf(20L))
        engine.switchQueue(b)
        assertThat(engine.active().trackIds).containsExactly(20L)

        engine.clearQueue(b)
        assertThat(engine.active().trackIds).isEmpty()

        engine.reorderQueues(0, 1)
        assertThat(engine.allQueues.map { it.id }).containsExactly(b, a).inOrder()

        engine.deleteQueue(b)
        assertThat(engine.queueCount).isEqualTo(1)
        assertThat(engine.activeQueueId).isEqualTo(a)
        assertThrows(IllegalStateException::class.java) { engine.deleteQueue(a) }
    }

    @Test
    fun playNextAddAndSendToAnotherQueue() {
        engine.replaceActive(listOf(1L, 2L, 3L), startIndex = 0)
        engine.playNext(listOf(9L))
        assertThat(engine.active().trackIds).containsExactly(1L, 9L, 2L, 3L).inOrder()

        engine.addToQueue(listOf(8L))
        assertThat(engine.active().trackIds.last()).isEqualTo(8L)

        val other = engine.createQueue("Other")
        engine.sendToQueue(other.id, listOf(4L, 5L))
        assertThat(engine.queue(other.id).trackIds).containsExactly(4L, 5L).inOrder()
        assertThat(engine.active().trackIds).contains(1L)
    }

    @Test
    fun nextAndPreviousHonorRepeatAndShuffleOff() {
        engine.replaceActive(listOf(1L, 2L, 3L), startIndex = 2)
        engine.setRepeat(RepeatMode.OFF)
        assertThat(engine.nextIndex()).isNull()
        assertThat(engine.previousIndex()).isEqualTo(1)

        engine.setRepeat(RepeatMode.ALL)
        assertThat(engine.nextIndex()).isEqualTo(0)

        engine.setCurrentIndex(1)
        engine.setRepeat(RepeatMode.ONE)
        assertThat(engine.nextIndex(fromEnded = true)).isEqualTo(1)
    }

    @Test
    fun shuffleKeepsCurrentTrackFirst() {
        engine.replaceActive(listOf(1L, 2L, 3L, 4L), startIndex = 2)
        engine.setShuffle(true)
        val order = engine.active().shuffleOrder
        assertThat(order).hasSize(4)
        assertThat(order.first()).isEqualTo(2)
        assertThat(order.toSet()).containsExactly(0, 1, 2, 3)
        val next = engine.nextIndex()
        assertThat(next).isNotNull()
        assertThat(next).isNotEqualTo(2)
    }

    @Test
    fun moveAndRemoveKeepCurrentTrack() {
        engine.replaceActive(listOf(1L, 2L, 3L, 4L), startIndex = 2)
        engine.moveTrack(2, 0)
        assertThat(engine.active().trackIds).containsExactly(3L, 1L, 2L, 4L).inOrder()
        assertThat(engine.active().currentIndex).isEqualTo(0)

        engine.removeAt(0)
        assertThat(engine.active().trackIds).containsExactly(1L, 2L, 4L).inOrder()
        assertThat(engine.active().trackIds[engine.active().currentIndex]).isEqualTo(1L)
    }

    @Test
    fun restoreReplacesState() {
        val restored = listOf(
            QueueSnapshot(7, "Saved", listOf(5L, 6L), 1, 42L, true, RepeatMode.ALL, listOf(1, 0), 0),
        )
        engine.restore(restored, 7)
        assertThat(engine.active().name).isEqualTo("Saved")
        assertThat(engine.active().positionMs).isEqualTo(42L)
        assertThat(engine.active().repeatMode).isEqualTo(RepeatMode.ALL)
    }
}
