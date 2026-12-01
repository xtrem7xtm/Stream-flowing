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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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

    private val _isAppReady = MutableStateFlow(false)
    val isAppReady: StateFlow<Boolean> = _isAppReady.asStateFlow()

    val playlists: StateFlow<List<PlaylistEntity>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val rawActiveChannels: StateFlow<List<ChannelEntity>> = repository.observeActiveChannels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val groupedChannelsAndMirrors: StateFlow<ChannelGroupingResult> =
        rawActiveChannels.map { rawList ->
            ChannelOrganizer.separateRealAndBackupChannels(rawList)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChannelGroupingResult())

    val allChannels: StateFlow<List<ChannelEntity>> = groupedChannelsAndMirrors
        .map { it.realChannels }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backupChannels: StateFlow<List<ChannelEntity>> = groupedChannelsAndMirrors
        .map { it.backupChannels }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backupUrlsByChannelId: StateFlow<Map<Long, List<String>>> = groupedChannelsAndMirrors
        .map { it.backupUrlsByChannelId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val categories: StateFlow<List<CategorySummary>> = allChannels
        .map { channels ->
            channels.groupBy { it.groupTitle }
                .map { (group, items) -> CategorySummary(group, items.size) }
                .sortedWith(compareByDescending<CategorySummary> { it.channelCount }.thenBy { it.groupTitle })
        }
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
        backupChannels,
        selectedCategory,
        searchQuery
    ) { realList, backupList, category, query ->
        val trimmedQuery = query.trim()
        val combinedAll = realList + backupList
        val baseList = when (category) {
            "All Channels" -> realList.ifEmpty { backupList }
            "Backup" -> backupList
            "Favorites" -> combinedAll.filter { it.isFavorite }
            "Recent" -> combinedAll.filter { it.lastWatchedAt > 0L }.sortedByDescending { it.lastWatchedAt }
            "Catch-Up TV" -> realList.filter { it.supportsCatchUp }
            else -> realList.filter { it.groupTitle.equals(category, ignoreCase = true) }
        }
        if (trimmedQuery.isEmpty()) {
            baseList
        } else {
            baseList.filter { ch ->
                ch.name.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteChannels: StateFlow<List<ChannelEntity>> = combine(allChannels, backupChannels) { realList, backupList ->
        (realList + backupList).filter { it.isFavorite }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentChannels: StateFlow<List<ChannelEntity>> = combine(allChannels, backupChannels) { realList, backupList ->
        (realList + backupList).filter { it.lastWatchedAt > 0L }.sortedByDescending { it.lastWatchedAt }.take(12)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            val prefs = settingsRepo.preferencesFlow.first()
            playerManager.applyBufferProfile(prefs.bufferProfile)
            playerManager.applyQualityCap(prefs.qualityCap)
            playerManager.setAutoReconnect(prefs.autoReconnect)

            val raw = repository.observeActiveChannels().first()
            val grouped = ChannelOrganizer.separateRealAndBackupChannels(raw)
            val allCandidates = grouped.realChannels + grouped.backupChannels

            val targetChannel = if (prefs.lastChannelId > 0) {
                allCandidates.firstOrNull { it.id == prefs.lastChannelId }
            } else {
                null
            } ?: grouped.realChannels.firstOrNull() ?: grouped.backupChannels.firstOrNull()

            if (targetChannel != null) {
                val backups = grouped.backupUrlsByChannelId[targetChannel.id].orEmpty()
                playerManager.playChannel(targetChannel, backups)
                if (prefs.lastChannelId != targetChannel.id) {
                    settingsRepo.setLastChannelId(targetChannel.id)
                }
                withTimeoutOrNull(1200L) {
                    playerManager.state.first { !it.isBuffering || it.errorMessage != null || it.isPlaying }
                }
            }

            val elapsed = System.currentTimeMillis() - startMs
            val minSplashMs = 1500L
            if (elapsed < minSplashMs) {
                delay(minSplashMs - elapsed)
            }
            _isAppReady.value = true
        }
        viewModelScope.launch {
            preferences.collect { prefs ->
                playerManager.applyBufferProfile(prefs.bufferProfile)
                playerManager.applyQualityCap(prefs.qualityCap)
                playerManager.setAutoReconnect(prefs.autoReconnect)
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
        val backups = backupUrlsByChannelId.value[channel.id].orEmpty()
        playerManager.playChannel(channel, backups)
        if (openFull) {
            _isFullscreenPlayer.value = true
        }
        viewModelScope.launch {
            repository.markChannelWatched(channel.id)
            settingsRepo.setLastChannelId(channel.id)
        }
    }

    fun switchBackupServer() {
        playerManager.switchServer()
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

    private suspend fun autoStartFirstChannelIfNeeded() {
        if (playerState.value.currentChannel != null) return
        val raw = repository.observeActiveChannels().first()
        val grouped = ChannelOrganizer.separateRealAndBackupChannels(raw)
        val firstCh = grouped.realChannels.firstOrNull() ?: grouped.backupChannels.firstOrNull()
        if (firstCh != null) {
            val backups = grouped.backupUrlsByChannelId[firstCh.id].orEmpty()
            playerManager.playChannel(firstCh, backups)
            settingsRepo.setLastChannelId(firstCh.id)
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
                    autoStartFirstChannelIfNeeded()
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
                    autoStartFirstChannelIfNeeded()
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
                    autoStartFirstChannelIfNeeded()
                }
                .onFailure { err ->
                    _syncStatus.value = SyncStatus.Error(err.message ?: "Could not read M3U file")
                }
        }
    }

    fun syncPlaylist(playlistId: Long) {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.Loading("Syncing playlist...")
            repository.syncPlaylist(playlistId)
                .onSuccess { count ->
                    _syncStatus.value = SyncStatus.Success("Synced $count channels")
                    autoStartFirstChannelIfNeeded()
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
            autoStartFirstChannelIfNeeded()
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
    fun selectVideoTrack(option: TrackOption?) = playerManager.selectVideoTrack(option)

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }

}

internal data class ChannelGroupingResult(
    val realChannels: List<ChannelEntity> = emptyList(),
    val backupChannels: List<ChannelEntity> = emptyList(),
    val backupUrlsByChannelId: Map<Long, List<String>> = emptyMap()
)

internal object ChannelOrganizer {
    private val backupGroupRegex = Regex("""\b(backups?|mirrors?)\b""", RegexOption.IGNORE_CASE)
    private val backupNameRegex = Regex("""\b(backups?|mirrors?)\b""", RegexOption.IGNORE_CASE)
    private val trailingServerRegex = Regex("""\s*[-|(\[]?\s*(backup|mirror|server\s*\d+|alt\s*\d*)\s*[\)\]]?$""", RegexOption.IGNORE_CASE)

    fun separateRealAndBackupChannels(rawList: List<ChannelEntity>): ChannelGroupingResult {
        if (rawList.isEmpty()) return ChannelGroupingResult()

        val uniqueByStream = rawList.distinctBy { it.streamUrl.trim() }
        val (rawBackups, rawReals) = uniqueByStream.partition { isBackupChannel(it) }

        val backupUrlsByKey = HashMap<String, MutableList<String>>()
        for (bk in rawBackups) {
            val key = normalizeChannelKey(bk.name, bk.streamUrl)
            backupUrlsByKey.getOrPut(key) { mutableListOf() }.add(bk.streamUrl.trim())
        }

        // Deduplicate real channels by normalized name
        val groupedReals = linkedMapOf<String, MutableList<ChannelEntity>>()
        for (ch in rawReals) {
            val key = normalizeChannelKey(ch.name, ch.streamUrl)
            groupedReals.getOrPut(key) { mutableListOf() }.add(ch)
        }

        val mergedReals = ArrayList<ChannelEntity>(groupedReals.size)
        val mirrorMap = HashMap<Long, List<String>>(groupedReals.size)

        var realNum = 1
        for ((key, group) in groupedReals) {
            val primary = group.first()
            val anyFavorite = group.any { it.isFavorite }
            val latestWatched = group.maxOf { it.lastWatchedAt }
            val ownUrls = group.map { it.streamUrl.trim() }
            val linkedBackupUrls = backupUrlsByKey[key].orEmpty()
            val allUrls = (ownUrls + linkedBackupUrls).distinct()

            val resolvedChannel = primary.copy(
                channelNumber = realNum++,
                isFavorite = anyFavorite,
                lastWatchedAt = latestWatched
            )
            mergedReals.add(resolvedChannel)
            if (allUrls.size > 1) {
                mirrorMap[resolvedChannel.id] = allUrls
            }
        }

        // Keep all backup channels in a dedicated list with server numbering per channel name
        val backupCountByKey = HashMap<String, Int>()
        for (bk in rawBackups) {
            val key = normalizeChannelKey(bk.name, bk.streamUrl)
            backupCountByKey[key] = (backupCountByKey[key] ?: 0) + 1
        }

        val backupSeenByKey = HashMap<String, Int>()
        val organizedBackups = ArrayList<ChannelEntity>(rawBackups.size)
        rawBackups.forEachIndexed { index, bk ->
            val key = normalizeChannelKey(bk.name, bk.streamUrl)
            val totalForKey = backupCountByKey[key] ?: 1
            val seq = (backupSeenByKey[key] ?: 0) + 1
            backupSeenByKey[key] = seq

            val displayGroup = if (totalForKey > 1) "Backup • Server $seq" else "Backup"
            organizedBackups.add(
                bk.copy(
                    channelNumber = index + 1,
                    groupTitle = displayGroup
                )
            )
        }

        return ChannelGroupingResult(
            realChannels = mergedReals,
            backupChannels = organizedBackups,
            backupUrlsByChannelId = mirrorMap
        )
    }

    fun isBackupChannel(channel: ChannelEntity): Boolean {
        return backupGroupRegex.containsMatchIn(channel.groupTitle) ||
            backupNameRegex.containsMatchIn(channel.name) ||
            trailingServerRegex.containsMatchIn(channel.name)
    }

    private fun normalizeChannelKey(name: String, streamUrl: String): String {
        val cleaned = name
            .replace(trailingServerRegex, "")
            .replace(backupNameRegex, "")
            .trim()
            .lowercase()
        return cleaned.ifEmpty { streamUrl.trim() }
    }
}
