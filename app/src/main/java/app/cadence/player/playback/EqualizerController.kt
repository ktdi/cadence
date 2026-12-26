package app.cadence.player.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import app.cadence.player.domain.EqPreset

class EqualizerController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var reverb: PresetReverb? = null
    var bandCount: Int = 5
        private set
    var bandRange: IntRange = -1500..1500
        private set
    var centerFreqs: List<Int> = emptyList()
        private set
    var presetNames: List<String> = emptyList()
        private set

    fun attach(audioSessionId: Int) {
        release()
        if (audioSessionId == 0) return
        runCatching {
            equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
            bassBoost = BassBoost(0, audioSessionId).apply { enabled = true }
            virtualizer = Virtualizer(0, audioSessionId).apply { enabled = true }
            reverb = PresetReverb(0, audioSessionId).apply { enabled = true }
            equalizer?.let { eq ->
                bandCount = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                bandRange = range[0].toInt()..range[1].toInt()
                centerFreqs = (0 until bandCount).map { eq.getCenterFreq(it.toShort()) / 1000 }
                presetNames = (0 until eq.numberOfPresets).map { eq.getPresetName(it.toShort()) }
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        equalizer?.enabled = enabled
        bassBoost?.enabled = enabled
        virtualizer?.enabled = enabled
        reverb?.enabled = enabled
    }

    fun setBand(index: Int, levelMb: Int) {
        val eq = equalizer ?: return
        if (index in 0 until bandCount) {
            eq.setBandLevel(index.toShort(), levelMb.coerceIn(bandRange).toShort())
        }
    }

    fun levels(): List<Int> {
        val eq = equalizer ?: return List(bandCount) { 0 }
        return (0 until bandCount).map { eq.getBandLevel(it.toShort()).toInt() }
    }

    fun usePreset(index: Int) {
        equalizer?.usePreset(index.toShort())
    }

    fun applyPreset(preset: EqPreset) {
        preset.bandLevels.forEachIndexed { index, level -> setBand(index, level) }
        setBassBoost(preset.bassBoost)
        setVirtualizer(preset.virtualizer)
        setReverb(preset.reverb)
    }

    fun setBassBoost(strength: Int) {
        bassBoost?.setStrength(strength.coerceIn(0, 1000).toShort())
    }

    fun setVirtualizer(strength: Int) {
        virtualizer?.setStrength(strength.coerceIn(0, 1000).toShort())
    }

    fun setReverb(preset: Int) {
        reverb?.preset = preset.coerceIn(0, 6).toShort()
    }

    fun builtInPresets(): List<EqPreset> {
        val names = if (presetNames.isEmpty()) listOf("Flat") else presetNames
        return names.mapIndexed { index, name ->
            EqPreset(
                id = -(index + 1).toLong(),
                name = name,
                bandLevels = List(bandCount) { 0 },
                bassBoost = 0,
                virtualizer = 0,
                reverb = 0,
                builtIn = true,
            )
        } + EqPreset(-100, "Flat", List(bandCount) { 0 }, 0, 0, 0, true)
    }

    fun release() {
        equalizer?.release()
        bassBoost?.release()
        virtualizer?.release()
        reverb?.release()
        equalizer = null
        bassBoost = null
        virtualizer = null
        reverb = null
    }
}
