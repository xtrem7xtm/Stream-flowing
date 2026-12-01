package com.example.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLivePlaybackSpeedControl
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.data.local.BufferProfile
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.VideoQualityCap
import com.example.data.parser.CatchUpUrlBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean
)

data class PlayerUiState(
    val currentChannel: ChannelEntity? = null,
    val activeStreamUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isReconnecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val errorMessage: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val bufferedSeconds: Int = 0,
    val isLiveStream: Boolean = true,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isCatchUpMode: Boolean = false,
    val catchUpProgramTitle: String? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val isMuted: Boolean = false,
    val playbackSpeed: Float = 1.0f
)

@OptIn(UnstableApi::class)
class StreamPlayerManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentBufferProfile = BufferProfile.BALANCED
    private var currentQualityCap = VideoQualityCap.AUTO
    private var autoReconnectEnabled = true

    private var trackSelector: DefaultTrackSelector = createTrackSelector(currentQualityCap)
    private var _exoPlayer: ExoPlayer? = null

    val player: ExoPlayer
        get() {
            if (_exoPlayer == null) {
                _exoPlayer = buildPlayer(currentBufferProfile, trackSelector)
            }
            return _exoPlayer!!
        }

    private val telemetryRunnable = object : Runnable {
        override fun run() {
            val p = _exoPlayer
            if (p != null) {
                val bufferedMs = (p.bufferedPosition - p.currentPosition).coerceAtLeast(0L)
                _state.update {
                    it.copy(
                        bufferedSeconds = (bufferedMs / 1000L).toInt(),
                        currentPositionMs = p.currentPosition.coerceAtLeast(0L),
                        durationMs = if (p.duration == C.TIME_UNSET) 0L else p.duration.coerceAtLeast(0L),
                        isLiveStream = p.isCurrentMediaItemLive || p.duration == C.TIME_UNSET
                    )
                }
            }
            mainHandler.postDelayed(this, 1000L)
        }
    }

    private val reconnectRunnable = Runnable {
        val p = _exoPlayer ?: return@Runnable
        val channel = _state.value.currentChannel ?: return@Runnable
        val url = _state.value.activeStreamUrl ?: channel.streamUrl
        prepareStream(
            channel = channel,
            streamUrl = url,
            isCatchUp = _state.value.isCatchUpMode,
            catchUpTitle = _state.value.catchUpProgramTitle,
            resetReconnectCount = false
        )
        p.playWhenReady = true
    }

    init {
        mainHandler.postDelayed(telemetryRunnable, 1000L)
    }

    private fun createTrackSelector(qualityCap: VideoQualityCap): DefaultTrackSelector {
        return DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setMaxVideoSize(qualityCap.maxWidth, qualityCap.maxHeight)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .build()
        }
    }

    private fun buildPlayer(
        bufferProfile: BufferProfile,
        selector: DefaultTrackSelector
    ): ExoPlayer {
        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("StreamFlow-IPTV/1.0 (Android; Media3)")
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                bufferProfile.minBufferMs,
                bufferProfile.maxBufferMs,
                bufferProfile.bufferForPlaybackMs,
                bufferProfile.bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        return ExoPlayer.Builder(context)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(dataSourceFactory)
                    .setLiveTargetOffsetMs(4_000)
            )
            .setLivePlaybackSpeedControl(
                DefaultLivePlaybackSpeedControl.Builder()
                    .setFallbackMaxPlaybackSpeed(1.04f)
                    .build()
            )
            .build()
            .apply {
                addListener(playerListener)
                playWhenReady = true
            }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isReconnecting = if (playbackState == Player.STATE_READY) false else it.isReconnecting,
                    reconnectAttempt = if (playbackState == Player.STATE_READY) 0 else it.reconnectAttempt,
                    errorMessage = if (playbackState == Player.STATE_READY) null else it.errorMessage
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _state.update {
                    it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val audioList = mutableListOf<TrackOption>()
            val subtitleList = mutableListOf<TrackOption>()

            tracks.groups.forEachIndexed { groupIdx, group ->
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        for (i in 0 until group.length) {
                            if (group.isTrackSupported(i)) {
                                val fmt = group.getTrackFormat(i)
                                val lang = fmt.language?.uppercase() ?: "UND"
                                val label = fmt.label ?: "$lang (${fmt.channelCount}ch)"
                                audioList.add(
                                    TrackOption(
                                        groupIndex = groupIdx,
                                        trackIndex = i,
                                        label = label,
                                        isSelected = group.isTrackSelected(i)
                                    )
                                )
                            }
                        }
                    }
                    C.TRACK_TYPE_TEXT -> {
                        for (i in 0 until group.length) {
                            if (group.isTrackSupported(i)) {
                                val fmt = group.getTrackFormat(i)
                                val label = fmt.label ?: fmt.language?.uppercase() ?: "Track ${i + 1}"
                                subtitleList.add(
                                    TrackOption(
                                        groupIndex = groupIdx,
                                        trackIndex = i,
                                        label = label,
                                        isSelected = group.isTrackSelected(i)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            _state.update {
                it.copy(audioTracks = audioList, subtitleTracks = subtitleList)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                _exoPlayer?.seekToDefaultPosition()
                _exoPlayer?.prepare()
                return
            }

            val attempts = _state.value.reconnectAttempt
            if (autoReconnectEnabled && attempts < 3) {
                val nextAttempt = attempts + 1
                _state.update {
                    it.copy(
                        isReconnecting = true,
                        reconnectAttempt = nextAttempt,
                        errorMessage = null
                    )
                }
                mainHandler.removeCallbacks(reconnectRunnable)
                mainHandler.postDelayed(reconnectRunnable, nextAttempt * 1500L)
            } else {
                _state.update {
                    it.copy(
                        isReconnecting = false,
                        isBuffering = false,
                        errorMessage = error.localizedMessage ?: "Stream connection failed (${error.errorCodeName})"
                    )
                }
            }
        }
    }

    fun playChannel(channel: ChannelEntity) {
        prepareStream(
            channel = channel,
            streamUrl = channel.streamUrl,
            isCatchUp = false,
            catchUpTitle = null,
            resetReconnectCount = true
        )
    }

    fun playCatchUp(channel: ChannelEntity, program: EpgProgramEntity) {
        val catchUpUrl = CatchUpUrlBuilder.buildCatchUpUrl(channel, program)
        prepareStream(
            channel = channel,
            streamUrl = catchUpUrl,
            isCatchUp = true,
            catchUpTitle = program.title,
            resetReconnectCount = true
        )
    }

    fun retryCurrentChannel() {
        val ch = _state.value.currentChannel ?: return
        val url = _state.value.activeStreamUrl ?: ch.streamUrl
        prepareStream(
            channel = ch,
            streamUrl = url,
            isCatchUp = _state.value.isCatchUpMode,
            catchUpTitle = _state.value.catchUpProgramTitle,
            resetReconnectCount = true
        )
    }

    fun returnToLiveEdge() {
        val ch = _state.value.currentChannel ?: return
        playChannel(ch)
    }

    private fun prepareStream(
        channel: ChannelEntity,
        streamUrl: String,
        isCatchUp: Boolean,
        catchUpTitle: String?,
        resetReconnectCount: Boolean
    ) {
        mainHandler.removeCallbacks(reconnectRunnable)
        val p = player

        _state.update {
            it.copy(
                currentChannel = channel,
                activeStreamUrl = streamUrl,
                isBuffering = true,
                isReconnecting = !resetReconnectCount,
                reconnectAttempt = if (resetReconnectCount) 0 else it.reconnectAttempt,
                errorMessage = null,
                isCatchUpMode = isCatchUp,
                catchUpProgramTitle = catchUpTitle,
                videoWidth = 0,
                videoHeight = 0
            )
        }

        val itemBuilder = MediaItem.Builder()
            .setUri(streamUrl)
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setMaxPlaybackSpeed(1.03f)
                    .setMinPlaybackSpeed(0.97f)
                    .build()
            )

        val lowerUrl = streamUrl.lowercase()
        when {
            lowerUrl.contains(".m3u8") -> itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lowerUrl.contains(".mpd") -> itemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
        }

        // Apply custom User-Agent / Referer headers if specified in M3U #EXTVLCOPT
        if (!channel.userAgent.isNullOrBlank() || !channel.referrer.isNullOrBlank()) {
            val headers = mutableMapOf<String, String>()
            channel.userAgent?.let { headers["User-Agent"] = it }
            channel.referrer?.let { headers["Referer"] = it }
            val customHttp = OkHttpDataSource.Factory(okHttpClient)
                .setDefaultRequestProperties(headers)
            val customFactory = DefaultMediaSourceFactory(
                DefaultDataSource.Factory(context, customHttp)
            ).setLiveTargetOffsetMs(4_000)
            p.setMediaSource(customFactory.createMediaSource(itemBuilder.build()))
        } else {
            p.setMediaItem(itemBuilder.build())
        }

        p.prepare()
        p.playWhenReady = true
    }

    fun applyBufferProfile(profile: BufferProfile) {
        if (profile == currentBufferProfile) return
        currentBufferProfile = profile
        val currentCh = _state.value.currentChannel
        val activeUrl = _state.value.activeStreamUrl
        val isCatchUp = _state.value.isCatchUpMode
        val catchUpTitle = _state.value.catchUpProgramTitle

        _exoPlayer?.removeListener(playerListener)
        _exoPlayer?.release()
        trackSelector = createTrackSelector(currentQualityCap)
        _exoPlayer = buildPlayer(profile, trackSelector)

        if (currentCh != null && activeUrl != null) {
            prepareStream(currentCh, activeUrl, isCatchUp, catchUpTitle, resetReconnectCount = true)
        }
    }

    fun applyQualityCap(cap: VideoQualityCap) {
        currentQualityCap = cap
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setMaxVideoSize(cap.maxWidth, cap.maxHeight)
            .build()
    }

    fun setAutoReconnect(enabled: Boolean) {
        autoReconnectEnabled = enabled
    }

    fun togglePlayPause() {
        val p = _exoPlayer ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            if (p.playbackState == Player.STATE_IDLE || p.playbackState == Player.STATE_ENDED) {
                p.prepare()
            }
            p.play()
        }
    }

    fun toggleMute() {
        val p = _exoPlayer ?: return
        val newMuted = !_state.value.isMuted
        p.volume = if (newMuted) 0f else 1f
        _state.update { it.copy(isMuted = newMuted) }
    }

    fun seekBy(deltaMs: Long) {
        val p = _exoPlayer ?: return
        val target = (p.currentPosition + deltaMs).coerceAtLeast(0L)
        p.seekTo(target)
    }

    fun setPlaybackSpeed(speed: Float) {
        _exoPlayer?.setPlaybackSpeed(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun selectAudioTrack(option: TrackOption) {
        val p = _exoPlayer ?: return
        val groups = p.currentTracks.groups
        val group = groups.getOrNull(option.groupIndex) ?: return
        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        val p = _exoPlayer ?: return
        val builder = p.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = p.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        p.trackSelectionParameters = builder.build()
    }

    fun release() {
        mainHandler.removeCallbacks(telemetryRunnable)
        mainHandler.removeCallbacks(reconnectRunnable)
        _exoPlayer?.removeListener(playerListener)
        _exoPlayer?.release()
        _exoPlayer = null
    }
}
