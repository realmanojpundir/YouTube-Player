/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.utils

import android.media.audiofx.BassBoost
import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.realmanojpundir.youtubepro.data.local.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class AudioEffectManager @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val player: ExoPlayer
) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var equalizer: Equalizer? = null
    private var presetReverb: PresetReverb? = null
    private var environmentalReverb: EnvironmentalReverb? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentSessionId: Int = 0

    init {
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0 && audioSessionId != currentSessionId) {
                    currentSessionId = audioSessionId
                    rebindEffects(audioSessionId)
                }
            }
        })

        scope.launch {
            combine(
                combine(
                    preferencesManager.equalizerPreset,
                    preferencesManager.effectPreset,
                    preferencesManager.trendingPreset,
                    preferencesManager.customEqBands
                ) { eq, fx, trend, customBands ->
                    Tuple4(eq, fx, trend, customBands)
                },
                combine(
                    preferencesManager.preampGain,
                    preferencesManager.isMonoAudioEnabled,
                    preferencesManager.stereoBalance,
                    preferencesManager.isLoudnessNormalizerEnabled,
                    preferencesManager.isVocalEnhancerEnabled
                ) { preamp, mono, balance, normalizer, vocal ->
                    Tuple5(preamp, mono, balance, normalizer, vocal)
                }
            ) { t4, t5 ->
                AudioSettingsState(
                    eqPreset = t4.v1,
                    fxPreset = t4.v2,
                    trendPreset = t4.v3,
                    customBands = t4.v4,
                    preampGain = t5.v1,
                    isMonoAudio = t5.v2,
                    stereoBalance = t5.v3,
                    isLoudnessNormalizer = t5.v4,
                    isVocalEnhancer = t5.v5
                )
            }.collect { state ->
                if (currentSessionId == 0 && player.audioSessionId > 0) {
                    currentSessionId = player.audioSessionId
                    rebindEffects(currentSessionId)
                } else {
                    applyAudioEffects(state)
                }
            }
        }
    }

    private data class Tuple4<A, B, C, D>(val v1: A, val v2: B, val v3: C, val v4: D)
    private data class Tuple5<A, B, C, D, E>(val v1: A, val v2: B, val v3: C, val v4: D, val v5: E)

    private data class AudioSettingsState(
        val eqPreset: String,
        val fxPreset: String,
        val trendPreset: String,
        val customBands: List<Float>,
        val preampGain: Float,
        val isMonoAudio: Boolean,
        val stereoBalance: Float,
        val isLoudnessNormalizer: Boolean,
        val isVocalEnhancer: Boolean
    )

    private fun rebindEffects(sessionId: Int) {
        releaseEffects()
        try {
            equalizer = Equalizer(0, sessionId).apply { enabled = true }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "Equalizer init failed: ${e.message}")
        }

        try {
            presetReverb = PresetReverb(0, sessionId).apply { enabled = true }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "PresetReverb init failed: ${e.message}")
        }

        try {
            environmentalReverb = EnvironmentalReverb(0, sessionId).apply { enabled = true }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "EnvironmentalReverb init failed: ${e.message}")
        }

        try {
            bassBoost = BassBoost(0, sessionId).apply { enabled = true }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "BassBoost init failed: ${e.message}")
        }

        try {
            virtualizer = Virtualizer(0, sessionId).apply { enabled = true }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "Virtualizer init failed: ${e.message}")
        }

        try {
            loudnessEnhancer = LoudnessEnhancer(sessionId).apply { enabled = true }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "LoudnessEnhancer init failed: ${e.message}")
        }

        scope.launch {
            val eq = preferencesManager.equalizerPreset.first()
            val fx = preferencesManager.effectPreset.first()
            val trend = preferencesManager.trendingPreset.first()
            val bands = preferencesManager.customEqBands.first()
            val preamp = preferencesManager.preampGain.first()
            val mono = preferencesManager.isMonoAudioEnabled.first()
            val balance = preferencesManager.stereoBalance.first()
            val normalizer = preferencesManager.isLoudnessNormalizerEnabled.first()
            val vocal = preferencesManager.isVocalEnhancerEnabled.first()

            applyAudioEffects(
                AudioSettingsState(eq, fx, trend, bands, preamp, mono, balance, normalizer, vocal)
            )
        }
    }

    private fun applyAudioEffects(state: AudioSettingsState) {
        applyPreampAndLoudness(state.preampGain, state.isLoudnessNormalizer)

        val eqPresetToUse = if (state.isVocalEnhancer && state.eqPreset == "Normal") "Vocal Boost" else state.eqPreset

        when (state.trendPreset) {
            "Slowed + Reverb" -> {
                setSpeedAndPitch(0.85f, 0.85f)
                applyReverbParameters(
                    roomLevel = 0,
                    reverbLevel = 1800,
                    decayTimeMs = 4200,
                    virtualizerStrength = 750,
                    presetReverbFallback = PresetReverb.PRESET_MEDIUMHALL
                )
                applyEqualizer(eqPresetToUse, state.customBands)
            }
            "Nightcore" -> {
                setSpeedAndPitch(1.28f, 1.28f)
                applyReverbParameters(
                    roomLevel = -9000,
                    reverbLevel = -9000,
                    decayTimeMs = 100,
                    presetReverbFallback = PresetReverb.PRESET_NONE
                )
                applyEqualizer(eqPresetToUse, state.customBands)
            }
            "Lo-Fi" -> {
                setSpeedAndPitch(0.90f, 0.90f)
                applyReverbParameters(
                    roomLevel = -1000,
                    reverbLevel = 1000,
                    decayTimeMs = 2000,
                    bassBoostStrength = 800,
                    presetReverbFallback = PresetReverb.PRESET_SMALLROOM
                )
                applyEqualizer(eqPresetToUse, state.customBands)
            }
            "8D Audio" -> {
                setSpeedAndPitch(1.0f, 1.0f)
                applyReverbParameters(
                    roomLevel = 0,
                    reverbLevel = 1700,
                    decayTimeMs = 3800,
                    virtualizerStrength = 1000,
                    presetReverbFallback = PresetReverb.PRESET_MEDIUMHALL
                )
                applyEqualizer(eqPresetToUse, state.customBands)
            }
            else -> {
                setSpeedAndPitch(1.0f, 1.0f)
                applyEffectsPreset(state.fxPreset)
                applyEqualizer(eqPresetToUse, state.customBands)
            }
        }
    }

    private fun applyPreampAndLoudness(preampGainDb: Float, isNormalizerEnabled: Boolean) {
        val le = loudnessEnhancer ?: return
        try {
            var targetGainMb = (preampGainDb * 100f).toInt()
            if (isNormalizerEnabled) {
                targetGainMb += 400
            }
            if (targetGainMb != 0) {
                le.enabled = true
                le.setTargetGain(targetGainMb.coerceIn(-1200, 2000))
            } else {
                le.enabled = false
            }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "Failed setting LoudnessEnhancer: ${e.message}")
        }
    }

    private fun setSpeedAndPitch(speed: Float, pitch: Float) {
        try {
            val currentParams = player.playbackParameters
            if (currentParams.speed != speed || currentParams.pitch != pitch) {
                player.playbackParameters = PlaybackParameters(speed, pitch)
            }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "Failed to set playback parameters: ${e.message}")
        }
    }

    private fun applyEffectsPreset(fxPreset: String) {
        when (fxPreset) {
            "Room" -> applyReverbParameters(
                roomLevel = -1000,
                reverbLevel = 800,
                decayTimeMs = 1500,
                virtualizerStrength = 300,
                presetReverbFallback = PresetReverb.PRESET_SMALLROOM
            )
            "Tile Room" -> applyReverbParameters(
                roomLevel = -500,
                reverbLevel = 1200,
                decayTimeMs = 2200,
                virtualizerStrength = 500,
                presetReverbFallback = PresetReverb.PRESET_MEDIUMROOM
            )
            "Studio" -> applyReverbParameters(
                roomLevel = -800,
                reverbLevel = 1000,
                decayTimeMs = 1800,
                bassBoostStrength = 400,
                presetReverbFallback = PresetReverb.PRESET_LARGEROOM
            )
            "Concert Hall" -> applyReverbParameters(
                roomLevel = 0,
                reverbLevel = 1600,
                decayTimeMs = 3800,
                virtualizerStrength = 700,
                presetReverbFallback = PresetReverb.PRESET_MEDIUMHALL
            )
            "Cathedral" -> applyReverbParameters(
                roomLevel = 0,
                reverbLevel = 1800,
                decayTimeMs = 5500,
                virtualizerStrength = 850,
                presetReverbFallback = PresetReverb.PRESET_LARGEHALL
            )
            "Stadium" -> applyReverbParameters(
                roomLevel = 0,
                reverbLevel = 2000,
                decayTimeMs = 7500,
                virtualizerStrength = 1000,
                bassBoostStrength = 500,
                presetReverbFallback = PresetReverb.PRESET_LARGEHALL
            )
            "Tunnel" -> applyReverbParameters(
                roomLevel = -200,
                reverbLevel = 1700,
                decayTimeMs = 4500,
                virtualizerStrength = 800,
                presetReverbFallback = PresetReverb.PRESET_PLATE
            )
            else -> applyReverbParameters(
                roomLevel = -9000,
                reverbLevel = -9000,
                decayTimeMs = 100,
                virtualizerStrength = 0,
                bassBoostStrength = 0,
                presetReverbFallback = PresetReverb.PRESET_NONE
            )
        }
    }

    private fun applyReverbParameters(
        roomLevel: Short,
        reverbLevel: Short,
        decayTimeMs: Int,
        virtualizerStrength: Short = 0,
        bassBoostStrength: Short = 0,
        presetReverbFallback: Short = PresetReverb.PRESET_NONE
    ) {
        val env = environmentalReverb
        if (env != null) {
            try {
                env.enabled = (reverbLevel > -9000)
                if (reverbLevel > -9000) {
                    env.roomLevel = roomLevel
                    env.reverbLevel = reverbLevel
                    env.decayTime = decayTimeMs
                }
            } catch (e: Exception) {
                PTLog.w("AudioEffectManager", "Failed to set EnvironmentalReverb: ${e.message}")
            }
        }

        val pr = presetReverb
        if (pr != null) {
            try {
                pr.enabled = (presetReverbFallback != PresetReverb.PRESET_NONE)
                pr.preset = presetReverbFallback
            } catch (e: Exception) {
                PTLog.w("AudioEffectManager", "Failed to set PresetReverb: ${e.message}")
            }
        }

        val virt = virtualizer
        if (virt != null) {
            try {
                virt.enabled = (virtualizerStrength > 0)
                if (virtualizerStrength > 0) {
                    virt.setStrength(virtualizerStrength)
                }
            } catch (e: Exception) {
                PTLog.w("AudioEffectManager", "Failed to set Virtualizer: ${e.message}")
            }
        }

        val bb = bassBoost
        if (bb != null) {
            try {
                bb.enabled = (bassBoostStrength > 0)
                if (bassBoostStrength > 0) {
                    bb.setStrength(bassBoostStrength)
                }
            } catch (e: Exception) {
                PTLog.w("AudioEffectManager", "Failed to set BassBoost: ${e.message}")
            }
        }
    }

    private fun applyEqualizer(preset: String, customBands: List<Float>) {
        val eq = equalizer ?: return
        try {
            if (preset.equals("Custom", ignoreCase = true)) {
                applyCustomEq15Bands(eq, customBands)
                return
            }

            if (!preset.equals("Bass Boost", ignoreCase = true) && !preset.equals("Lo-Fi", ignoreCase = true)) {
                try {
                    bassBoost?.enabled = false
                } catch (_: Exception) {}
            }

            val numPresets = eq.numberOfPresets
            var matched = false
            for (i in 0 until numPresets) {
                val presetName = eq.getPresetName(i.toShort())
                if (presetName.equals(preset, ignoreCase = true)) {
                    eq.usePreset(i.toShort())
                    matched = true
                    break
                }
            }
            if (!matched) {
                applyCustomEqBands(eq, preset)
            }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "Failed to set equalizer preset: ${e.message}")
        }
    }

    private fun applyCustomEq15Bands(eq: Equalizer, customBands: List<Float>) {
        try {
            eq.enabled = true
            val numHardwareBands = eq.numberOfBands
            val range = eq.bandLevelRange ?: shortArrayOf(-1500, 1500)
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            val uiFreqs = floatArrayOf(
                31f, 62f, 125f, 250f, 500f, 750f, 1000f, 1500f,
                2000f, 3000f, 4000f, 6000f, 8000f, 12000f, 16000f
            )

            val bassDb = ((customBands.getOrElse(0) { 0f } +
                           customBands.getOrElse(1) { 0f } +
                           customBands.getOrElse(2) { 0f } +
                           customBands.getOrElse(3) { 0f }) / 4f).coerceIn(-12f, 12f)

            if (bassDb > 0f) {
                try {
                    bassBoost?.enabled = true
                    val strength = ((bassDb / 12f) * 1000f).toInt().coerceIn(0, 1000).toShort()
                    bassBoost?.setStrength(strength)
                } catch (_: Exception) {}
            } else if (bassDb < 0f) {
                try {
                    bassBoost?.enabled = false
                } catch (_: Exception) {}
            }

            for (hwBand in 0 until numHardwareBands) {
                val hwFreqHz = (eq.getCenterFreq(hwBand.toShort()) / 1000f)

                var totalWeight = 0f
                var weightedDbSum = 0f
                for (i in 0 until minOf(15, customBands.size)) {
                    val uiFreq = uiFreqs[i]
                    val db = customBands[i]
                    val dist = kotlin.math.abs(kotlin.math.log10((hwFreqHz / uiFreq).toDouble())).toFloat()
                    val weight = 1f / (dist + 0.1f)
                    weightedDbSum += db * weight
                    totalWeight += weight
                }

                val targetDb = if (totalWeight > 0f) weightedDbSum / totalWeight else 0f
                val targetMb = (targetDb * 100f).toInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(hwBand.toShort(), targetMb)
            }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "Failed applying 15-band Custom EQ: ${e.message}")
        }
    }

    private fun applyCustomEqBands(eq: Equalizer, preset: String) {
        try {
            eq.enabled = true
            val numBands = eq.numberOfBands
            val range = eq.bandLevelRange ?: shortArrayOf(-1500, 1500)
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            fun setBandMb(bandIndex: Int, targetMb: Int) {
                if (bandIndex in 0 until numBands) {
                    val clamped = targetMb.coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(bandIndex.toShort(), clamped)
                }
            }

            when (preset) {
                "Bass Boost" -> {
                    try { bassBoost?.enabled = true; bassBoost?.setStrength(800.toShort()) } catch (_: Exception) {}
                    setBandMb(0, 1200)
                    if (numBands > 1) setBandMb(1, 1000)
                    if (numBands > 2) setBandMb(2, 600)
                }
                "Treble Boost" -> {
                    setBandMb(numBands - 1, 1200)
                    if (numBands > 1) setBandMb(numBands - 2, 1000)
                    if (numBands > 2) setBandMb(numBands - 3, 600)
                }
                "Vocal Boost" -> {
                    val mid = numBands / 2
                    setBandMb(mid, 1200)
                    if (mid - 1 >= 0) setBandMb(mid - 1, 800)
                    if (mid + 1 < numBands) setBandMb(mid + 1, 800)
                }
                "Pop" -> {
                    setBandMb(0, 600)
                    if (numBands > 1) setBandMb(1, 800)
                    if (numBands > 2) setBandMb(2, 1000)
                }
                "Rock" -> {
                    setBandMb(0, 1200)
                    if (numBands > 1) setBandMb(1, 600)
                    setBandMb(numBands - 1, 1200)
                }
                else -> {
                    for (i in 0 until numBands) {
                        eq.setBandLevel(i.toShort(), 0.toShort())
                    }
                }
            }
        } catch (e: Exception) {
            PTLog.w("AudioEffectManager", "Failed custom band gains: ${e.message}")
        }
    }

    private fun releaseEffects() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { presetReverb?.release() } catch (_: Exception) {}
        try { environmentalReverb?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        try { virtualizer?.release() } catch (_: Exception) {}
        try { loudnessEnhancer?.release() } catch (_: Exception) {}
        equalizer = null
        presetReverb = null
        environmentalReverb = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }
}
