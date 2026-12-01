package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "streamflow_settings"
)

enum class BufferProfile(
    val label: String,
    val description: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val liveTargetOffsetMs: Long
) {
    TURBO_LIVE(
        label = "Turbo Live",
        description = "Instant channel zapping & low latency for fast Wi-Fi",
        minBufferMs = 4_000,
        maxBufferMs = 20_000,
        bufferForPlaybackMs = 650,
        bufferForPlaybackAfterRebufferMs = 1_500,
        liveTargetOffsetMs = 5_000L
    ),
    BALANCED(
        label = "Balanced Smart",
        description = "Fast startup with resilient adaptive buffering",
        minBufferMs = 12_000,
        maxBufferMs = 40_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 3_000,
        liveTargetOffsetMs = 10_000L
    ),
    ANTI_FREEZE(
        label = "Anti-Freeze (Slow Net)",
        description = "Deep buffer & smooth adaptive recovery for unstable connections",
        minBufferMs = 25_000,
        maxBufferMs = 75_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 5_000,
        liveTargetOffsetMs = 18_000L
    )
}

enum class VideoQualityCap(
    val label: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxBitrate: Int
) {
    AUTO("Auto (Adaptive ABR)", Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE),
    HD_1080("Max 1080p Full HD", 2560, 1080, 6_500_000),
    HD_720("Max 720p HD", 1920, 720, 3_200_000),
    SD_480("Max 480p (Save Data)", 1280, 480, 1_500_000),
    LOW_360("Max 360p (Ultra Weak Net)", 960, 360, 800_000)
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit Screen"),
    FILL("Fill / Stretch"),
    ZOOM("Zoom Crop")
}

data class PlayerPreferences(
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val qualityCap: VideoQualityCap = VideoQualityCap.AUTO,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val autoReconnect: Boolean = true,
    val hardwareAcceleration: Boolean = true,
    val lastChannelId: Long = -1L,
    val customGlobalEpgUrl: String = ""
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
        val QUALITY_CAP = stringPreferencesKey("quality_cap")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val HARDWARE_ACCEL = booleanPreferencesKey("hardware_accel")
        val LAST_CHANNEL_ID = longPreferencesKey("last_channel_id")
        val CUSTOM_EPG_URL = stringPreferencesKey("custom_epg_url")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.settingsDataStore.data.map { prefs ->
        PlayerPreferences(
            bufferProfile = prefs[Keys.BUFFER_PROFILE]
                ?.let { runCatching { BufferProfile.valueOf(it) }.getOrNull() }
                ?: BufferProfile.BALANCED,
            qualityCap = prefs[Keys.QUALITY_CAP]
                ?.let { runCatching { VideoQualityCap.valueOf(it) }.getOrNull() }
                ?: VideoQualityCap.AUTO,
            aspectRatioMode = prefs[Keys.ASPECT_RATIO]
                ?.let { runCatching { AspectRatioMode.valueOf(it) }.getOrNull() }
                ?: AspectRatioMode.FIT,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            hardwareAcceleration = prefs[Keys.HARDWARE_ACCEL] ?: true,
            lastChannelId = prefs[Keys.LAST_CHANNEL_ID] ?: -1L,
            customGlobalEpgUrl = prefs[Keys.CUSTOM_EPG_URL] ?: ""
        )
    }

    suspend fun setBufferProfile(profile: BufferProfile) {
        context.settingsDataStore.edit { it[Keys.BUFFER_PROFILE] = profile.name }
    }

    suspend fun setQualityCap(cap: VideoQualityCap) {
        context.settingsDataStore.edit { it[Keys.QUALITY_CAP] = cap.name }
    }

    suspend fun setAspectRatioMode(mode: AspectRatioMode) {
        context.settingsDataStore.edit { it[Keys.ASPECT_RATIO] = mode.name }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setLastChannelId(channelId: Long) {
        context.settingsDataStore.edit { it[Keys.LAST_CHANNEL_ID] = channelId }
    }

    suspend fun setCustomGlobalEpgUrl(url: String) {
        context.settingsDataStore.edit { it[Keys.CUSTOM_EPG_URL] = url.trim() }
    }
}
