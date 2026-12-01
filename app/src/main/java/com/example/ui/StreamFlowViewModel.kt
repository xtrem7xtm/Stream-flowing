package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AspectRatioMode
import com.example.data.local.BufferProfile
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.PlaylistEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.StreamFlowDatabase
import com.example.data.local.VideoQualityCap
import com.example.data.repository.StreamRepository
import com.example.player.PlayerUiState
import com.example.player.StreamPlayerManager
import com.example.player.TrackOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    LIVE_TV("Live TV"),
    CHANNELS("Channels"),
    EPG_GUIDE("TV Guide"),
    PLAYLISTS("Playlists"),
    SETTINGS("Settings")
}

sealed class SyncStatus {
    data object Idle : SyncStatus()
    data class Loading(val message: String) : SyncStatus()
    data class Success(val message: String) : SyncStatus()
    data class Error(val message: String) : SyncStatus()
}

class StreamFlowViewModel(application: Application) : AndroidViewModel(application) {
    private val db = StreamFlowDatabase.getInstance(application)
    private val repository = StreamRepository(
        context = application,
        playlistDao = db.playlistDao(),
        channelDao = db.channelDao(),
        epgDao = db.epgDao()
    )
    private val settingsRepo = SettingsRepository(application)
    val playerManager = StreamPlayerManager(application, repository.okHttpClient)

    private val _selectedDestination = MutableStateFlow(AppDestination.LIVE_TV)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val _isFullscreenPlayer = MutableStateFlow(false)
    val isFullscreenPlayer: StateFlow<Boolean> = _isFullscreenPlayer.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All Channels")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    val playlists: StateFlow<List<PlaylistEntity>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allChannels: StateFlow<List<ChannelEntity>> = repository.observeActiveChannels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategorySummary>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<PlayerPreferences> = settingsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerPreferences())

    val playerState: StateFlow<PlayerUiState> = playerManager.state

    // Window around now (-6 hours for catch-up, +12 hours upcoming)
    private val epgNowMs = System.currentTimeMillis()
    val epgPrograms: StateFlow<List<EpgProgramEntity>> = repository.observeEpgWindow(
        fromTimeMs = epgNowMs - 6 * 3_600_000L,
        toTimeMs = epgNowMs + 12 * 3_600_000L
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredChannels: StateFlow<List<ChannelEntity>> = combine(
        allChannels,
        selectedCategory,
        searchQuery
    ) { channels, category, query ->
        val trimmedQuery = query.trim()
        channels.filter { ch ->
            val matchesCategory = when (category) {
                "All Channels" -> true
                "Favorites" -> ch.isFavorite
                "Recent" -> ch.lastWatchedAt > 0L
                "Catch-Up TV" -> ch.supportsCatchUp
                else -> ch.groupTitle.equals(category, ignoreCase = true)
            }
            val matchesSearch = trimmedQuery.isEmpty() ||
                ch.name.contains(trimmedQuery, ignoreCase = true) ||
                ch.groupTitle.contains(trimmedQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }.let { list ->
            if (category == "Recent") list.sortedByDescending { it.lastWatchedAt } else list
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteChannels: StateFlow<List<ChannelEntity>> = combine(allChannels) { (list) ->
        list.filter { it.isFavorite }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentChannels: StateFlow<List<ChannelEntity>> = combine(allChannels) { (list) ->
        list.filter { it.lastWatchedAt > 0L }.sortedByDescending { it.lastWatchedAt }.take(12)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                playerManager.applyBufferProfile(prefs.bufferProfile)
                playerManager.applyQualityCap(prefs.qualityCap)
                playerManager.setAutoReconnect(prefs.autoReconnect)
            }
        }
        viewModelScope.launch {
            val prefs = settingsRepo.preferencesFlow.first()
            if (prefs.lastChannelId > 0) {
                val channels = repository.observeActiveChannels().first()
                channels.firstOrNull { it.id == prefs.lastChannelId }?.let { ch ->
                    playerManager.playChannel(ch)
                }
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _selectedDestination.value = destination
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openFullscreen() {
        if (playerState.value.currentChannel != null) {
            _isFullscreenPlayer.value = true
        }
    }

    fun closeFullscreen() {
        _isFullscreenPlayer.value = false
    }

    fun playChannel(channel: ChannelEntity, openFull: Boolean = false) {
        playerManager.playChannel(channel)
        if (openFull) {
            _isFullscreenPlayer.value = true
        }
        viewModelScope.launch {
            repository.markChannelWatched(channel.id)
            settingsRepo.setLastChannelId(channel.id)
        }
    }

    fun playCatchUpProgram(channel: ChannelEntity, program: EpgProgramEntity) {
        playerManager.playCatchUp(channel, program)
        _isFullscreenPlayer.value = true
        viewModelScope.launch {
            repository.markChannelWatched(channel.id)
        }
    }

    fun zapNextChannel() {
        val list = filteredChannels.value.ifEmpty { allChannels.value }
        if (list.isEmpty()) return
        val currentId = playerState.value.currentChannel?.id
        val idx = list.indexOfFirst { it.id == currentId }
        val next = list[(idx + 1).mod(list.size)]
        playChannel(next, openFull = _isFullscreenPlayer.value)
    }

    fun zapPreviousChannel() {
        val list = filteredChannels.value.ifEmpty { allChannels.value }
        if (list.isEmpty()) return
        val currentId = playerState.value.currentChannel?.id
        val idx = list.indexOfFirst { it.id == currentId }
        val prevIdx = if (idx <= 0) list.lastIndex else idx - 1
        playChannel(list[prevIdx], openFull = _isFullscreenPlayer.value)
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(channel)
            // Keep playerState.currentChannel in sync
            if (playerState.value.currentChannel?.id == channel.id) {
                playerManager.state.value.currentChannel?.let {
                    // Refresh via DB emission in UI or direct update handled by allChannels
                }
            }
        }
    }

    fun addPlaylistFromUrl(name: String, url: String, epgUrl: String?) {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.Loading("Fetching M3U channels...")
            repository.addPlaylistFromUrl(name, url, epgUrl)
                .onSuccess { playlist ->
                    _syncStatus.value = SyncStatus.Success(
                        "Loaded ${playlist.channelCount} channels from ${playlist.name}"
                    )
                    // Auto-start first channel if nothing playing
                    if (playerState.value.currentChannel == null) {
                        val firstCh = repository.observeActiveChannels().first().firstOrNull()
                        if (firstCh != null) playChannel(firstCh, openFull = false)
                    }
                }
                .onFailure { err ->
                    _syncStatus.value = SyncStatus.Error(err.message ?: "Failed to load M3U URL")
                }
        }
    }

    fun addPlaylistFromText(name: String, rawText: String, epgUrl: String?) {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.Loading("Parsing M3U channels...")
            repository.addPlaylistFromRawText(name, rawText, customEpgUrl = epgUrl)
                .onSuccess { playlist ->
                    _syncStatus.value = SyncStatus.Success(
                        "Imported ${playlist.channelCount} channels into ${playlist.name}"
                    )
                }
                .onFailure { err ->
                    _syncStatus.value = SyncStatus.Error(err.message ?: "Failed to parse M3U text")
                }
        }
    }

    fun addPlaylistFromFile(name: String, uri: Uri, epgUrl: String?) {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.Loading("Reading M3U file...")
            repository.addPlaylistFromDocumentUri(name, uri, epgUrl)
                .onSuccess { playlist ->
                    _syncStatus.value = SyncStatus.Success(
                        "Imported ${playlist.channelCount} channels from file"
                    )
                }
                .onFailure { err ->
                    _syncStatus.value = SyncStatus.Error(err.message ?: "Could not read M3U file")
                }
        }
    }

    fun loadPublicTestStreams() {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.Loading("Loading public HLS test channels...")
            repository.loadPublicTestStreamsPlaylist()
                .onSuccess { playlist ->
                    _syncStatus.value = SyncStatus.Success(
                        "Loaded ${playlist.channelCount} public HLS channels + EPG guide"
                    )
                    if (playerState.value.currentChannel == null) {
                        val firstCh = repository.observeActiveChannels().first().firstOrNull()
                        if (firstCh != null) playChannel(firstCh, openFull = false)
                    }
                }
                .onFailure { err ->
                    _syncStatus.value = SyncStatus.Error(err.message ?: "Failed to load test streams")
                }
        }
    }

    fun syncPlaylist(playlistId: Long) {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.Loading("Syncing playlist...")
            repository.syncPlaylist(playlistId)
                .onSuccess { count ->
                    _syncStatus.value = SyncStatus.Success("Synced $count channels")
                }
                .onFailure { err ->
                    _syncStatus.value = SyncStatus.Error(err.message ?: "Sync failed")
                }
        }
    }

    fun syncEpgUrl(epgUrl: String) {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.Loading("Downloading XMLTV EPG guide...")
            settingsRepo.setCustomGlobalEpgUrl(epgUrl)
            repository.syncEpgFromUrl(epgUrl)
                .onSuccess { count ->
                    _syncStatus.value = SyncStatus.Success("Updated TV Guide ($count programs)")
                }
                .onFailure { err ->
                    _syncStatus.value = SyncStatus.Error(err.message ?: "EPG download failed")
                }
        }
    }

    fun togglePlaylistActive(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repository.togglePlaylistActive(playlist.id, !playlist.isActive)
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
        }
    }

    fun clearSyncStatus() {
        _syncStatus.value = SyncStatus.Idle
    }

    fun setBufferProfile(profile: BufferProfile) {
        viewModelScope.launch { settingsRepo.setBufferProfile(profile) }
    }

    fun setQualityCap(cap: VideoQualityCap) {
        viewModelScope.launch { settingsRepo.setQualityCap(cap) }
    }

    fun setAspectRatioMode(mode: AspectRatioMode) {
        viewModelScope.launch { settingsRepo.setAspectRatioMode(mode) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoReconnect(enabled) }
    }

    fun selectAudioTrack(option: TrackOption) = playerManager.selectAudioTrack(option)
    fun selectSubtitleTrack(option: TrackOption?) = playerManager.selectSubtitleTrack(option)

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }
}
