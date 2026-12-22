package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.example.domain.model.AudioDeviceProfile
import com.example.domain.model.AudioOutputType
import com.example.domain.model.MoodCategory

data class EqualizerPresetSpec(
    val nameHe: String,
    val bandLevelsMb: List<Int>
)

data class EqualizerUiState(
    val isSupported: Boolean = true,
    val enabled: Boolean = false,
    val selectedPresetIndex: Int = 0,
    val bandLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val minLevelMb: Int = -1200,
    val maxLevelMb: Int = 1200,
    val bassBoostStrength: Int = 0,
    val vocalBoostEnabled: Boolean = false,
    val activeOutputDevice: AudioOutputType = AudioOutputType.SPEAKER
)

/** Manages Android Equalizer and BassBoost effects for an ExoPlayer audio session. */
class EqualizerManager {

    val presets: List<EqualizerPresetSpec> = listOf(
        EqualizerPresetSpec("רגיל (מאוזן)", listOf(0, 0, 0, 0, 0)),
        EqualizerPresetSpec("בס מודגש", listOf(750, 480, 0, 150, 300)),
        EqualizerPresetSpec("שירה וקול (ווקאלי)", listOf(-200, 180, 680, 560, 180)),
        EqualizerPresetSpec("פופ", listOf(-100, 320, 520, 360, -100)),
        EqualizerPresetSpec("רוק", listOf(520, 220, -100, 380, 620)),
        EqualizerPresetSpec("אקוסטי ורגוע", listOf(220, 260, 120, 360, 220)),
        EqualizerPresetSpec("רכב (נהיגה)", listOf(600, 300, 200, 450, 500))
    )

    fun presetIndexForMood(mood: MoodCategory): Int = when (mood) {
        MoodCategory.WORKOUT -> 1
        MoodCategory.UPBEAT -> 4
        MoodCategory.HAPPY -> 3
        MoodCategory.EMOTIONAL -> 2
        MoodCategory.CALM, MoodCategory.NIGHT, MoodCategory.FOCUS -> 5
    }

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = -1
    private var cachedBassStrength: Int = 0
    private var cachedVocalBoost: Boolean = false
    private var cachedOutput: AudioOutputType = AudioOutputType.SPEAKER

    fun attachToSession(audioSessionId: Int): EqualizerUiState {
        if (audioSessionId <= 0) return EqualizerUiState(isSupported = false, activeOutputDevice = cachedOutput)
        if (attachedSessionId == audioSessionId && equalizer != null) return currentSnapshot()
        release()
        return runCatching {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            attachedSessionId = audioSessionId
            currentSnapshot()
        }.getOrElse {
            EqualizerUiState(isSupported = false, activeOutputDevice = cachedOutput)
        }
    }

    fun setActiveOutputDevice(output: AudioOutputType): EqualizerUiState {
        cachedOutput = output
        return currentSnapshot()
    }

    fun setEnabled(enabled: Boolean): EqualizerUiState {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled && cachedBassStrength > 0 }
        return currentSnapshot().copy(enabled = enabled)
    }

    fun applyPreset(presetIndex: Int): EqualizerUiState {
        val safeIdx = presetIndex.coerceIn(0, presets.lastIndex)
        val preset = presets[safeIdx]
        val eq = equalizer
        if (eq != null) runCatching {
            eq.enabled = safeIdx != 0 || cachedBassStrength > 0 || cachedVocalBoost
            val count = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            for (i in 0 until minOf(count, preset.bandLevelsMb.size)) {
                val level = preset.bandLevelsMb[i].coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                eq.setBandLevel(i.toShort(), level)
            }
        }
        return currentSnapshot().copy(
            enabled = safeIdx != 0 || cachedBassStrength > 0 || cachedVocalBoost,
            selectedPresetIndex = safeIdx,
            bandLevelsMb = preset.bandLevelsMb
        )
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int, currentLevels: List<Int>): EqualizerUiState {
        val updated = currentLevels.toMutableList()
        if (bandIndex in updated.indices) updated[bandIndex] = levelMb.coerceIn(-1200, 1200)
        runCatching {
            val eq = equalizer
            if (eq != null && bandIndex < eq.numberOfBands) {
                eq.enabled = true
                val range = eq.bandLevelRange
                eq.setBandLevel(bandIndex.toShort(), levelMb.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
        }
        return currentSnapshot().copy(enabled = true, selectedPresetIndex = -1, bandLevelsMb = updated)
    }

    fun setBassBoostStrength(strength: Int): EqualizerUiState {
        val clamped = strength.coerceIn(0, 1000)
        cachedBassStrength = clamped
        runCatching {
            bassBoost?.let { bb ->
                bb.setStrength(clamped.toShort())
                bb.enabled = clamped > 0
            }
        }
        return currentSnapshot().copy(
            enabled = (equalizer?.enabled == true) || clamped > 0,
            bassBoostStrength = clamped
        )
    }

    fun setVocalBoost(enabled: Boolean, currentLevels: List<Int>): EqualizerUiState {
        cachedVocalBoost = enabled
        val adjusted = currentLevels.toMutableList()
        if (adjusted.size >= 4) {
            if (enabled) {
                adjusted[2] = (adjusted[2] + 350).coerceIn(-1200, 1200)
                adjusted[3] = (adjusted[3] + 300).coerceIn(-1200, 1200)
            } else {
                adjusted[2] = (adjusted[2] - 350).coerceIn(-1200, 1200)
                adjusted[3] = (adjusted[3] - 300).coerceIn(-1200, 1200)
            }
            applyRawBandLevels(adjusted, enabled = true)
        }
        return currentSnapshot().copy(enabled = true, vocalBoostEnabled = enabled, bandLevelsMb = adjusted)
    }

    fun applyDeviceProfile(profile: AudioDeviceProfile): EqualizerUiState {
        cachedBassStrength = profile.bassBoostStrength.coerceIn(0, 1000)
        cachedVocalBoost = profile.vocalBoostEnabled
        applyRawBandLevels(profile.bandLevelsMb, enabled = profile.eqEnabled)
        runCatching {
            bassBoost?.let { bb ->
                bb.setStrength(cachedBassStrength.toShort())
                bb.enabled = profile.eqEnabled && cachedBassStrength > 0
            }
        }
        return currentSnapshot().copy(
            enabled = profile.eqEnabled,
            selectedPresetIndex = profile.presetIndex,
            bandLevelsMb = profile.bandLevelsMb,
            bassBoostStrength = cachedBassStrength,
            vocalBoostEnabled = cachedVocalBoost
        )
    }

    private fun applyRawBandLevels(levels: List<Int>, enabled: Boolean) {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = enabled
            val count = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            for (i in 0 until minOf(count, levels.size)) {
                eq.setBandLevel(i.toShort(), levels[i].coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
        }
    }

    private fun currentSnapshot(): EqualizerUiState {
        val eq = equalizer ?: return EqualizerUiState(
            isSupported = false,
            bassBoostStrength = cachedBassStrength,
            vocalBoostEnabled = cachedVocalBoost,
            activeOutputDevice = cachedOutput
        )
        return runCatching {
            val count = eq.numberOfBands.toInt().coerceAtMost(5)
            val range = eq.bandLevelRange
            val labels = (0 until count).map { idx ->
                val hz = eq.getCenterFreq(idx.toShort()) / 1000
                if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz"
            }
            val levels = (0 until count).map { idx -> eq.getBandLevel(idx.toShort()).toInt() }
            EqualizerUiState(
                isSupported = true,
                enabled = eq.enabled,
                bandLabels = labels.ifEmpty { listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz") },
                bandLevelsMb = levels.ifEmpty { listOf(0, 0, 0, 0, 0) },
                minLevelMb = range[0].toInt(),
                maxLevelMb = range[1].toInt(),
                bassBoostStrength = cachedBassStrength,
                vocalBoostEnabled = cachedVocalBoost,
                activeOutputDevice = cachedOutput
            )
        }.getOrElse {
            EqualizerUiState(
                isSupported = false,
                bassBoostStrength = cachedBassStrength,
                vocalBoostEnabled = cachedVocalBoost,
                activeOutputDevice = cachedOutput
            )
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        attachedSessionId = -1
    }
}