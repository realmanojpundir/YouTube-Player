/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
open class PreferencesManager @Inject constructor(@ApplicationContext context: Context) {
    private val dataStore = context.dataStore

    open val isHistoryEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[HISTORY_ENABLED] ?: true
        }

    open val isSearchHistoryPaused: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[SEARCH_HISTORY_PAUSED] ?: false
        }

    open val isPipEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[PIP_ENABLED] ?: false
        }

    open val isBackgroundPlayEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[BACKGROUND_PLAY_ENABLED] ?: false
        }

    open val isSubtitlesEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[SUBTITLES_ENABLED] ?: false
        }

    open val isOnboardingCompleted: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[ONBOARDING_COMPLETED] ?: false
        }

    open val isSearchGridView: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[SEARCH_GRID_VIEW] ?: false
        }

    open val isAutoUpdateEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[AUTO_UPDATE_ENABLED] ?: true
        }

    open val isDynamicColorEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[DYNAMIC_COLOR_ENABLED] ?: false
        }

    open val isBlockAiContentEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[BLOCK_AI_CONTENT_ENABLED] ?: true
        }

    open val equalizerPreset: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[EQUALIZER_PRESET] ?: "Normal"
        }

    open val effectPreset: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[EFFECT_PRESET] ?: "None"
        }

    open val trendingPreset: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[TRENDING_PRESET] ?: "Normal"
        }

    open val customEqBands: Flow<List<Float>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            val raw = preferences[CUSTOM_EQ_BANDS] ?: "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0"
            raw.split(",").mapNotNull { it.toFloatOrNull() }.let { list ->
                if (list.size == 15) list else List(15) { 0f }
            }
        }

    open val preampGain: Flow<Float> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[PREAMP_GAIN] ?: 0f
        }

    open val isMonoAudioEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[MONO_AUDIO_ENABLED] ?: false
        }

    open val stereoBalance: Flow<Float> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[STEREO_BALANCE] ?: 0f
        }

    open val isLoudnessNormalizerEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[LOUDNESS_NORMALIZER_ENABLED] ?: false
        }

    open val isVocalEnhancerEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[VOCAL_ENHANCER_ENABLED] ?: false
        }

    open val savedCustomEqProfilesJson: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[SAVED_CUSTOM_EQ_PROFILES] ?: "{}"
        }

    open val appThemeColor: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[APP_THEME_COLOR] ?: "RED"
        }

    open val appThemeMode: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[APP_THEME_MODE] ?: "SYSTEM"
        }

    open val isRecommendationsPaused: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[RECOMMENDATIONS_PAUSED] ?: false
        }

    open val isAutoplayEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[AUTOPLAY_ENABLED] ?: true
        }

    open val isIncognitoMode: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[INCOGNITO_MODE] ?: false
        }

    open val isPlayerGesturesEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[PLAYER_GESTURES_ENABLED] ?: true
        }

    open val preferredSubtitleLanguage: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[PREFERRED_SUBTITLE_LANGUAGE]
        }

    open val preferredQuality: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }.map { preferences ->
            preferences[PREFERRED_QUALITY] ?: "Auto"
        }

    open val subtitleFontSize: Flow<Float> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[SUBTITLE_FONT_SIZE] ?: 16f
        }

    open val subtitleBackgroundOpacity: Flow<Float> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[SUBTITLE_BACKGROUND_OPACITY] ?: 0.65f
        }

    open val appLanguage: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[APP_LANGUAGE]
        }

    open val lastAppVersion: Flow<Int> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }.map { preferences ->
            preferences[LAST_APP_VERSION] ?: 0
        }

    open val lastPlayedVideoId: Flow<String?> = dataStore.data.map { it[LAST_PLAYED_VIDEO_ID] }
    open val lastPlayedPosition: Flow<Long> = dataStore.data.map { it[LAST_PLAYED_POSITION] ?: 0L }
    open val lastPlayedIsLocal: Flow<Boolean> = dataStore.data.map { it[LAST_PLAYED_IS_LOCAL] ?: false }

    open val playbackSpeed: Flow<Float> = dataStore.data.map { it[PLAYBACK_SPEED] ?: 1.0f }
    open val playbackPitch: Flow<Float> = dataStore.data.map { it[PLAYBACK_PITCH] ?: 1.0f }

    open val isProxyEnabled: Flow<Boolean> = dataStore.data.map { it[PROXY_ENABLED] ?: false }
    open val proxyHost: Flow<String> = dataStore.data.map { it[PROXY_HOST] ?: "" }
    open val proxyPort: Flow<Int> = dataStore.data.map { it[PROXY_PORT] ?: 8080 }
    open val repeatMode: Flow<String> = dataStore.data.map { it[REPEAT_MODE] ?: "PLAY_NEXT" }

    suspend fun setHistoryEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[HISTORY_ENABLED] = enabled
        }
    }

    suspend fun setSearchHistoryPaused(paused: Boolean) {
        dataStore.edit { preferences ->
            preferences[SEARCH_HISTORY_PAUSED] = paused
        }
    }

    suspend fun setPipEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PIP_ENABLED] = enabled
        }
    }

    suspend fun setBackgroundPlayEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[BACKGROUND_PLAY_ENABLED] = enabled
        }
    }

    suspend fun setSubtitlesEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SUBTITLES_ENABLED] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setSearchGridView(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SEARCH_GRID_VIEW] = enabled
        }
    }

    suspend fun setAutoUpdateEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[AUTO_UPDATE_ENABLED] = enabled
        }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[DYNAMIC_COLOR_ENABLED] = enabled
        }
    }

    suspend fun setBlockAiContentEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[BLOCK_AI_CONTENT_ENABLED] = enabled
        }
    }

    suspend fun setAppThemeColor(colorName: String) {
        dataStore.edit { preferences ->
            preferences[APP_THEME_COLOR] = colorName
        }
    }

    suspend fun setAppThemeMode(mode: String) {
        dataStore.edit { preferences ->
            preferences[APP_THEME_MODE] = mode
        }
    }

    suspend fun setRecommendationsPaused(paused: Boolean) {
        dataStore.edit { preferences ->
            preferences[RECOMMENDATIONS_PAUSED] = paused
        }
    }

    suspend fun setAutoplayEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[AUTOPLAY_ENABLED] = enabled
        }
    }

    suspend fun setIncognitoMode(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[INCOGNITO_MODE] = enabled
        }
    }

    suspend fun setPlayerGesturesEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PLAYER_GESTURES_ENABLED] = enabled
        }
    }

    suspend fun setPreferredSubtitleLanguage(language: String?) {
        dataStore.edit { preferences ->
            if (language == null) preferences.remove(PREFERRED_SUBTITLE_LANGUAGE)
            else preferences[PREFERRED_SUBTITLE_LANGUAGE] = language
        }
    }

    suspend fun setPreferredQuality(quality: String) {
        dataStore.edit { preferences ->
            preferences[PREFERRED_QUALITY] = quality
        }
    }

    suspend fun setSubtitleFontSize(size: Float) {
        dataStore.edit { preferences ->
            preferences[SUBTITLE_FONT_SIZE] = size
        }
    }

    suspend fun setSubtitleBackgroundOpacity(opacity: Float) {
        dataStore.edit { preferences ->
            preferences[SUBTITLE_BACKGROUND_OPACITY] = opacity
        }
    }

    suspend fun setAppLanguage(tag: String?) {
        dataStore.edit { preferences ->
            if (tag == null) preferences.remove(APP_LANGUAGE)
            else preferences[APP_LANGUAGE] = tag
        }
    }

    suspend fun setLastAppVersion(version: Int) {
        dataStore.edit { preferences ->
            preferences[LAST_APP_VERSION] = version
        }
    }

    suspend fun setLastPlayedSession(videoId: String, position: Long, isLocal: Boolean) {
        dataStore.edit { preferences ->
            preferences[LAST_PLAYED_VIDEO_ID] = videoId
            preferences[LAST_PLAYED_POSITION] = position
            preferences[LAST_PLAYED_IS_LOCAL] = isLocal
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        dataStore.edit { preferences ->
            preferences[PLAYBACK_SPEED] = speed
        }
    }

    suspend fun setPlaybackPitch(pitch: Float) {
        dataStore.edit { preferences ->
            preferences[PLAYBACK_PITCH] = pitch
        }
    }

    suspend fun setRepeatMode(mode: String) {
        dataStore.edit { preferences ->
            preferences[REPEAT_MODE] = mode
        }
    }

    suspend fun setProxySettings(enabled: Boolean, host: String, port: Int) {
        dataStore.edit { preferences ->
            preferences[PROXY_ENABLED] = enabled
            preferences[PROXY_HOST] = host
            preferences[PROXY_PORT] = port
        }
    }

    suspend fun setEqualizerPreset(preset: String) {
        dataStore.edit { preferences ->
            preferences[EQUALIZER_PRESET] = preset
        }
    }

    suspend fun setEffectPreset(preset: String) {
        dataStore.edit { preferences ->
            preferences[EFFECT_PRESET] = preset
        }
    }

    suspend fun setTrendingPreset(preset: String) {
        dataStore.edit { preferences ->
            preferences[TRENDING_PRESET] = preset
        }
    }

    suspend fun setCustomEqBands(bands: List<Float>) {
        dataStore.edit { preferences ->
            preferences[CUSTOM_EQ_BANDS] = bands.joinToString(",")
        }
    }

    suspend fun setPreampGain(gain: Float) {
        dataStore.edit { preferences ->
            preferences[PREAMP_GAIN] = gain
        }
    }

    suspend fun setMonoAudioEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[MONO_AUDIO_ENABLED] = enabled
        }
    }

    suspend fun setStereoBalance(balance: Float) {
        dataStore.edit { preferences ->
            preferences[STEREO_BALANCE] = balance
        }
    }

    suspend fun setLoudnessNormalizerEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[LOUDNESS_NORMALIZER_ENABLED] = enabled
        }
    }

    suspend fun setVocalEnhancerEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[VOCAL_ENHANCER_ENABLED] = enabled
        }
    }

    suspend fun setSavedCustomEqProfilesJson(json: String) {
        dataStore.edit { preferences ->
            preferences[SAVED_CUSTOM_EQ_PROFILES] = json
        }
    }

    val djDisk1QueueJson: Flow<String?> = dataStore.data.map { preferences ->
        preferences[DJ_DISK1_QUEUE_JSON]
    }

    val djDisk2QueueJson: Flow<String?> = dataStore.data.map { preferences ->
        preferences[DJ_DISK2_QUEUE_JSON]
    }

    val djCustomFxJson: Flow<String?> = dataStore.data.map { preferences ->
        preferences[DJ_CUSTOM_FX_JSON]
    }

    suspend fun setDjDisk1QueueJson(json: String) {
        dataStore.edit { preferences ->
            preferences[DJ_DISK1_QUEUE_JSON] = json
        }
    }

    suspend fun setDjDisk2QueueJson(json: String) {
        dataStore.edit { preferences ->
            preferences[DJ_DISK2_QUEUE_JSON] = json
        }
    }

    suspend fun setDjCustomFxJson(json: String) {
        dataStore.edit { preferences ->
            preferences[DJ_CUSTOM_FX_JSON] = json
        }
    }

    companion object {
        val HISTORY_ENABLED = booleanPreferencesKey("history_enabled")
        val SEARCH_HISTORY_PAUSED = booleanPreferencesKey("search_history_paused")
        val PIP_ENABLED = booleanPreferencesKey("pip_enabled")
        val BACKGROUND_PLAY_ENABLED = booleanPreferencesKey("background_play_enabled")
        val SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SEARCH_GRID_VIEW = booleanPreferencesKey("search_grid_view")
        val AUTO_UPDATE_ENABLED = booleanPreferencesKey("auto_update_enabled")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val BLOCK_AI_CONTENT_ENABLED = booleanPreferencesKey("block_ai_content_enabled")
        val EQUALIZER_PRESET = stringPreferencesKey("equalizer_preset")
        val EFFECT_PRESET = stringPreferencesKey("effect_preset")
        val TRENDING_PRESET = stringPreferencesKey("trending_preset")
        val CUSTOM_EQ_BANDS = stringPreferencesKey("custom_eq_bands")
        val PREAMP_GAIN = floatPreferencesKey("preamp_gain")
        val MONO_AUDIO_ENABLED = booleanPreferencesKey("mono_audio_enabled")
        val STEREO_BALANCE = floatPreferencesKey("stereo_balance")
        val LOUDNESS_NORMALIZER_ENABLED = booleanPreferencesKey("loudness_normalizer_enabled")
        val VOCAL_ENHANCER_ENABLED = booleanPreferencesKey("vocal_enhancer_enabled")
        val SAVED_CUSTOM_EQ_PROFILES = stringPreferencesKey("saved_custom_eq_profiles")
        val APP_THEME_COLOR = stringPreferencesKey("app_theme_color")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val RECOMMENDATIONS_PAUSED = booleanPreferencesKey("recommendations_paused")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
        val INCOGNITO_MODE = booleanPreferencesKey("incognito_mode")
        val PLAYER_GESTURES_ENABLED = booleanPreferencesKey("player_gestures_enabled")
        val PREFERRED_SUBTITLE_LANGUAGE = stringPreferencesKey("preferred_subtitle_language")
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val SUBTITLE_FONT_SIZE = floatPreferencesKey("subtitle_font_size")
        val SUBTITLE_BACKGROUND_OPACITY = floatPreferencesKey("subtitle_background_opacity")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LAST_APP_VERSION = intPreferencesKey("last_app_version")
        
        val LAST_PLAYED_VIDEO_ID = stringPreferencesKey("last_played_video_id")
        val LAST_PLAYED_POSITION = longPreferencesKey("last_played_position")
        val LAST_PLAYED_IS_LOCAL = booleanPreferencesKey("last_played_is_local")

        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")

        val PROXY_ENABLED = booleanPreferencesKey("proxy_enabled")
        val PROXY_HOST = stringPreferencesKey("proxy_host")
        val PROXY_PORT = intPreferencesKey("proxy_port")

        val DJ_DISK1_QUEUE_JSON = stringPreferencesKey("dj_disk1_queue_json")
        val DJ_DISK2_QUEUE_JSON = stringPreferencesKey("dj_disk2_queue_json")
        val DJ_CUSTOM_FX_JSON = stringPreferencesKey("dj_custom_fx_json")
    }
}
