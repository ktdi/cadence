package app.cadence.player.playback

import android.net.Uri
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.mp3.Mp3Extractor
import app.cadence.player.data.mp3.Mp3IndexStore
import app.cadence.player.domain.mp3.Mp3SeekIndex

class CadenceExtractorsFactory(
    private val delegate: ExtractorsFactory,
    private val indexes: Mp3IndexStore,
) : ExtractorsFactory {
    override fun createExtractors(): Array<Extractor> = wrap(delegate.createExtractors(), uri = null)

    override fun createExtractors(
        uri: Uri,
        responseHeaders: MutableMap<String, MutableList<String>>,
    ): Array<Extractor> = wrap(delegate.createExtractors(uri, responseHeaders), uri.toString())

    private fun wrap(extractors: Array<Extractor>, uri: String?): Array<Extractor> =
        extractors.map { extractor ->
            if (extractor is Mp3Extractor) IndexedMp3Extractor(extractor, uri, indexes) else extractor
        }.toTypedArray()
}

private class IndexedMp3Extractor(
    private val inner: Mp3Extractor,
    private val uri: String?,
    private val indexes: Mp3IndexStore,
) : Extractor {
    private var output: ExtractorOutput? = null
    @Volatile private var pendingIndex: Mp3SeekIndex? = null
    @Volatile private var released = false

    init {
        indexes.addListener { readyUri ->
            if (!released && readyUri == uri) pendingIndex = indexes.indexFor(readyUri)
        }
    }

    override fun sniff(input: ExtractorInput): Boolean = inner.sniff(input)

    override fun init(output: ExtractorOutput) {
        this.output = output
        inner.init(IndexAwareOutput(output))
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        publishPending()
        return inner.read(input, seekPosition)
    }

    override fun seek(position: Long, timeUs: Long) {
        publishPending()
        inner.seek(position, timeUs)
    }

    override fun release() {
        released = true
        output = null
        pendingIndex = null
        inner.release()
    }

    override fun getUnderlyingImplementation(): Extractor = inner

    private fun publishPending() {
        val index = pendingIndex ?: return
        pendingIndex = null
        val safe = index.sanitized(Long.MAX_VALUE) ?: return
        try {
            output?.seekMap(Mp3IndexSeekMap(safe))
        } catch (_: RuntimeException) {
            // Keep the extractor's own seek map if publishing ours fails.
        }
    }

    private inner class IndexAwareOutput(
        private val delegate: ExtractorOutput,
    ) : ExtractorOutput {
        override fun track(id: Int, type: Int) = delegate.track(id, type)
        override fun endTracks() = delegate.endTracks()
        override fun seekMap(seekMap: SeekMap) {
            val index = uri?.let(indexes::indexFor)?.sanitized(Long.MAX_VALUE)
            try {
                delegate.seekMap(if (index != null) Mp3IndexSeekMap(index) else seekMap)
            } catch (_: RuntimeException) {
                delegate.seekMap(seekMap)
            }
        }
    }
}

private class Mp3IndexSeekMap(
    private val index: Mp3SeekIndex,
) : SeekMap {
    override fun isSeekable(): Boolean = true
    override fun getDurationUs(): Long = index.durationUs
    override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
        val clampedTime = timeUs.coerceIn(0L, index.durationUs.coerceAtLeast(0L))
        val point = index.pointAtOrBefore(clampedTime)
        val safeTime = point.timeUs.coerceIn(0L, index.durationUs.coerceAtLeast(0L))
        val safeOffset = point.offset.coerceAtLeast(0L)
        return SeekMap.SeekPoints(SeekPoint(safeTime, safeOffset))
    }
}
