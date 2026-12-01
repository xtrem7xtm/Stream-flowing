package com.example

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AspectRatioMode
import com.example.ui.AppDestination
import com.example.ui.StreamFlowViewModel
import com.example.ui.SyncStatus
import com.example.ui.components.AddPlaylistDialog
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.LiveBadge
import com.example.ui.components.StreamFlowLaunchScreen
import com.example.ui.player.FullscreenPlayerOverlay
import com.example.ui.screens.ChannelsScreen
import com.example.ui.screens.EpgGuideScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StreamFlowTheme
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: StreamFlowViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StreamFlowTheme {
                StreamFlowApp(
                    viewModel = viewModel,
                    onEnterPip = if (canUsePip()) ({ enterPipMode() }) else null
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (viewModel.isFullscreenPlayer.value &&
            viewModel.playerState.value.isPlaying &&
            canUsePip()
        ) {
            enterPipMode()
        }
    }

    private fun canUsePip(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }
}

@Composable
private fun StreamFlowApp(
    viewModel: StreamFlowViewModel,
    onEnterPip: (() -> Unit)?
) {
    val destination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val isFullscreen by viewModel.isFullscreenPlayer.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val backupChannels by viewModel.backupChannels.collectAsStateWithLifecycle()
    val filteredChannels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val favoriteChannels by viewModel.favoriteChannels.collectAsStateWithLifecycle()
    val recentChannels by viewModel.recentChannels.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val epgPrograms by viewModel.epgPrograms.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val player by viewModel.playerManager.playerFlow.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isAppReady by viewModel.isAppReady.collectAsStateWithLifecycle()

    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var pendingFilePlaylistName by remember { mutableStateOf("") }
    var pendingFileEpgUrl by remember { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addPlaylistFromFile(
                name = pendingFilePlaylistName,
                uri = uri,
                epgUrl = pendingFileEpgUrl
            )
        }
    }

    val openFileImport: (String, String?) -> Unit = { name, epg ->
        pendingFilePlaylistName = name
        pendingFileEpgUrl = epg
        filePickerLauncher.launch(arrayOf("*/*"))
    }

    // Auto-dismiss success sync banner
    LaunchedEffect(syncStatus) {
        if (syncStatus is SyncStatus.Success) {
            delay(3500L)
            viewModel.clearSyncStatus()
        }
    }

    if (destination != AppDestination.LIVE_TV && !isFullscreen) {
        BackHandler {
            viewModel.navigateTo(AppDestination.LIVE_TV)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            if (useRail) {
                // TV / Tablet / Landscape Remote-Friendly Layout with Left Navigation Rail
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    NavigationRail(
                        containerColor = DeepSlateSurface,
                        contentColor = TextSecondary,
                        header = {
                            Surface(
                                color = ElevatedCardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LiveTv,
                                    contentDescription = "StreamFlow",
                                    tint = ElectricCyan,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(22.dp)
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .focusGroup()
                            .padding(vertical = 8.dp)
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = destinationIcon(dest, selected),
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = TextPrimary,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = com.example.ui.theme.AzureBlue.copy(alpha = 0.25f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_rail_${dest.name.lowercase()}")
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        StreamFlowMainContent(
                            destination = destination,
                            viewModel = viewModel,
                            playlists = playlists,
                            allChannels = allChannels,
                            backupChannels = backupChannels,
                            filteredChannels = filteredChannels,
                            favoriteChannels = favoriteChannels,
                            recentChannels = recentChannels,
                            categories = categories,
                            selectedCategory = selectedCategory,
                            searchQuery = searchQuery,
                            epgPrograms = epgPrograms,
                            preferences = preferences,
                            player = player,
                            playerState = playerState,
                            onOpenAddPlaylist = { showAddPlaylistDialog = true },
                            onOpenFileImport = { openFileImport("", null) }
                        )
                    }
                }
            } else {
                // Mobile Portrait Layout with Bottom Navigation Bar & Mini-Player
                Scaffold(
                    containerColor = ObsidianBg,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        Surface(
                            color = DeepSlateSurface,
                            tonalElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LiveTv,
                                        contentDescription = null,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = "StreamFlow",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary
                                    )
                                }
                                Text(
                                    text = "${allChannels.size} CH",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                        }
                    },
                    bottomBar = {
                        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                            val activeCh = playerState.currentChannel
                            if (activeCh != null && destination != AppDestination.LIVE_TV) {
                                Surface(
                                    color = ElevatedCardSurface,
                                    border = BorderStroke(1.dp, SubtleBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.openFullscreen() }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ChannelLogoBox(
                                            name = activeCh.name,
                                            logoUrl = activeCh.logoUrl,
                                            size = 36.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = activeCh.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                LiveBadge()
                                                Text(
                                                    text = activeCh.groupTitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        IconButton(onClick = { viewModel.playerManager.togglePlayPause() }) {
                                            Icon(
                                                imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = "Play or Pause",
                                                tint = ElectricCyan
                                            )
                                        }
                                        IconButton(onClick = { viewModel.openFullscreen() }) {
                                            Icon(
                                                imageVector = Icons.Default.Fullscreen,
                                                contentDescription = "Open Fullscreen",
                                                tint = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            NavigationBar(
                                containerColor = DeepSlateSurface,
                                windowInsets = WindowInsets(0.dp)
                            ) {
                                AppDestination.entries.forEach { dest ->
                                    val selected = dest == destination
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.navigateTo(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = destinationIcon(dest, selected),
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                maxLines = 1,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ElectricCyan,
                                            selectedTextColor = ElectricCyan,
                                            indicatorColor = CyanContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_bar_${dest.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        StreamFlowMainContent(
                            destination = destination,
                            viewModel = viewModel,
                            playlists = playlists,
                            allChannels = allChannels,
                            backupChannels = backupChannels,
                            filteredChannels = filteredChannels,
                            favoriteChannels = favoriteChannels,
                            recentChannels = recentChannels,
                            categories = categories,
                            selectedCategory = selectedCategory,
                            searchQuery = searchQuery,
                            epgPrograms = epgPrograms,
                            preferences = preferences,
                            player = player,
                            playerState = playerState,
                            onOpenAddPlaylist = { showAddPlaylistDialog = true },
                            onOpenFileImport = { openFileImport("", null) }
                        )
                    }
                }
            }
        }

        // Floating Sync Status Banner
        AnimatedVisibility(
            visible = syncStatus !is SyncStatus.Idle,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        ) {
            SyncStatusBanner(
                status = syncStatus,
                onDismiss = { viewModel.clearSyncStatus() }
            )
        }

        // Fullscreen Broadcast Cinema Player
        if (isFullscreen) {
            val now = System.currentTimeMillis()
            val activeTvgId = playerState.currentChannel?.tvgId
            val currentProg = activeTvgId?.let { id ->
                epgPrograms.firstOrNull { it.channelTvgId == id && it.startTimeMs <= now && it.endTimeMs > now }
            }
            val nextProg = activeTvgId?.let { id ->
                epgPrograms.firstOrNull { it.channelTvgId == id && it.startTimeMs > now }
            }

            FullscreenPlayerOverlay(
                player = player,
                playerState = playerState,
                preferences = preferences,
                channels = filteredChannels.ifEmpty { allChannels.ifEmpty { backupChannels } },
                currentProgram = currentProg,
                nextProgram = nextProg,
                onCloseFullscreen = { viewModel.closeFullscreen() },
                onSelectChannel = { ch -> viewModel.playChannel(ch, openFull = true) },
                onNextChannel = { viewModel.zapNextChannel() },
                onPreviousChannel = { viewModel.zapPreviousChannel() },
                onTogglePlayPause = { viewModel.playerManager.togglePlayPause() },
                onToggleMute = { viewModel.playerManager.toggleMute() },
                onToggleFavorite = { ch -> viewModel.toggleFavorite(ch) },
                onSeekBy = { delta -> viewModel.playerManager.seekBy(delta) },
                onReturnToLive = { viewModel.playerManager.returnToLiveEdge() },
                onRetry = { viewModel.playerManager.retryCurrentChannel() },
                onCycleAspectRatio = {
                    val modes = AspectRatioMode.entries
                    val next = modes[(modes.indexOf(preferences.aspectRatioMode) + 1) % modes.size]
                    viewModel.setAspectRatioMode(next)
                },
                onEnterPip = onEnterPip,
                onSwitchServer = { viewModel.switchBackupServer() },
                onSelectBufferProfile = { viewModel.setBufferProfile(it) },
                onSelectQualityCap = { viewModel.setQualityCap(it) },
                onSelectVideoTrack = { viewModel.selectVideoTrack(it) },
                onSelectAudioTrack = { viewModel.selectAudioTrack(it) },
                onSelectSubtitleTrack = { viewModel.selectSubtitleTrack(it) }
            )
        }

        // Add Unlimited Playlist Dialog
        if (showAddPlaylistDialog) {
            AddPlaylistDialog(
                onDismiss = { showAddPlaylistDialog = false },
                onAddUrl = { name, url, epg -> viewModel.addPlaylistFromUrl(name, url, epg) },
                onAddRawText = { name, raw, epg -> viewModel.addPlaylistFromText(name, raw, epg) },
                onPickLocalFile = { name, epg -> openFileImport(name, epg) }
            )
        }

        // Seamless Launch Animation Overlay (eliminates startup black screen)
        AnimatedVisibility(
            visible = !isAppReady,
            exit = fadeOut(animationSpec = tween(durationMillis = 420)) +
                scaleOut(targetScale = 1.04f, animationSpec = tween(durationMillis = 420)),
            modifier = Modifier.fillMaxSize()
        ) {
            StreamFlowLaunchScreen()
        }
    }
}

@Composable
private fun StreamFlowMainContent(
    destination: AppDestination,
    viewModel: StreamFlowViewModel,
    playlists: List<com.example.data.local.PlaylistEntity>,
    allChannels: List<com.example.data.local.ChannelEntity>,
    backupChannels: List<com.example.data.local.ChannelEntity>,
    filteredChannels: List<com.example.data.local.ChannelEntity>,
    favoriteChannels: List<com.example.data.local.ChannelEntity>,
    recentChannels: List<com.example.data.local.ChannelEntity>,
    categories: List<com.example.data.local.CategorySummary>,
    selectedCategory: String,
    searchQuery: String,
    epgPrograms: List<com.example.data.local.EpgProgramEntity>,
    preferences: com.example.data.local.PlayerPreferences,
    player: androidx.media3.common.Player,
    playerState: com.example.player.PlayerUiState,
    onOpenAddPlaylist: () -> Unit,
    onOpenFileImport: () -> Unit
) {
    when (destination) {
        AppDestination.LIVE_TV -> {
            LiveTvScreen(
                channels = filteredChannels,
                allChannelsCount = allChannels.size,
                backupChannelsCount = backupChannels.size,
                categories = categories,
                selectedCategory = selectedCategory,
                searchQuery = searchQuery,
                epgPrograms = epgPrograms,
                player = player,
                playerState = playerState,
                preferences = preferences,
                onSelectCategory = { viewModel.selectCategory(it) },
                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                onPlayChannel = { ch, openFull -> viewModel.playChannel(ch, openFull) },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onTogglePlayPause = { viewModel.playerManager.togglePlayPause() },
                onNextChannel = { viewModel.zapNextChannel() },
                onPreviousChannel = { viewModel.zapPreviousChannel() },
                onOpenFullscreen = { viewModel.openFullscreen() },
                onPlayCatchUp = { ch, prog -> viewModel.playCatchUpProgram(ch, prog) },
                onOpenAddPlaylist = onOpenAddPlaylist,
                onOpenFileImport = onOpenFileImport,
                onSwitchServer = { viewModel.switchBackupServer() }
            )
        }
        AppDestination.CHANNELS -> {
            ChannelsScreen(
                allChannels = allChannels,
                backupChannels = backupChannels,
                favoriteChannels = favoriteChannels,
                recentChannels = recentChannels,
                categories = categories,
                activeChannelId = playerState.currentChannel?.id,
                searchQuery = searchQuery,
                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                onPlayChannel = { ch -> viewModel.playChannel(ch, openFull = true) },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onOpenAddPlaylist = onOpenAddPlaylist,
                onOpenFileImport = onOpenFileImport
            )
        }
        AppDestination.EPG_GUIDE -> {
            EpgGuideScreen(
                channels = allChannels,
                epgPrograms = epgPrograms,
                savedEpgUrl = preferences.customGlobalEpgUrl,
                onSyncEpgUrl = { viewModel.syncEpgUrl(it) },
                onPlayLiveChannel = { ch -> viewModel.playChannel(ch, openFull = true) },
                onPlayCatchUp = { ch, prog -> viewModel.playCatchUpProgram(ch, prog) }
            )
        }
        AppDestination.PLAYLISTS -> {
            PlaylistsScreen(
                playlists = playlists,
                onOpenAddPlaylist = onOpenAddPlaylist,
                onOpenFileImport = onOpenFileImport,
                onSyncPlaylist = { viewModel.syncPlaylist(it) },
                onToggleActive = { viewModel.togglePlaylistActive(it) },
                onDeletePlaylist = { viewModel.deletePlaylist(it) }
            )
        }
        AppDestination.SETTINGS -> {
            SettingsScreen(
                preferences = preferences,
                onSelectBufferProfile = { viewModel.setBufferProfile(it) },
                onSelectQualityCap = { viewModel.setQualityCap(it) },
                onSelectAspectRatio = { viewModel.setAspectRatioMode(it) },
                onSetAutoReconnect = { viewModel.setAutoReconnect(it) }
            )
        }
    }
}

@Composable
private fun SyncStatusBanner(
    status: SyncStatus,
    onDismiss: () -> Unit
) {
    val (borderColor, textColor, msg) = when (status) {
        is SyncStatus.Loading -> Triple(ElectricCyan, TextPrimary, status.message)
        is SyncStatus.Success -> Triple(SignalEmerald, SignalEmerald, status.message)
        is SyncStatus.Error -> Triple(LiveCrimson, LiveCrimson, status.message)
        SyncStatus.Idle -> return
    }
    Surface(
        color = DeepSlateSurface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (status is SyncStatus.Loading) {
                CircularProgressIndicator(
                    color = ElectricCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (status !is SyncStatus.Loading) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = TextSecondary)
                }
            }
        }
    }
}

private fun destinationIcon(dest: AppDestination, selected: Boolean) = when (dest) {
    AppDestination.LIVE_TV -> if (selected) Icons.Filled.LiveTv else Icons.Outlined.LiveTv
    AppDestination.CHANNELS -> if (selected) Icons.Filled.GridView else Icons.Outlined.GridView
    AppDestination.EPG_GUIDE -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
    AppDestination.PLAYLISTS -> if (selected) Icons.Filled.PlaylistPlay else Icons.Outlined.PlaylistPlay
    AppDestination.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
