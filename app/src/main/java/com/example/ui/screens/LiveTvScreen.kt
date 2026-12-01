package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlayerPreferences
import com.example.player.PlayerUiState
import com.example.ui.components.CatchUpBadge
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.EmptyPlaylistHero
import com.example.ui.components.LiveBadge
import com.example.ui.components.SignalStatChip
import com.example.ui.components.TvFocusCard
import com.example.ui.components.TvFocusChip
import com.example.ui.components.TvFocusIconButton
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.theme.CatchUpAmber
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveTvScreen(
    channels: List<ChannelEntity>,
    allChannelsCount: Int,
    categories: List<CategorySummary>,
    selectedCategory: String,
    searchQuery: String,
    epgPrograms: List<EpgProgramEntity>,
    player: Player,
    playerState: PlayerUiState,
    preferences: PlayerPreferences,
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPlayChannel: (ChannelEntity, Boolean) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextChannel: () -> Unit,
    onPreviousChannel: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onPlayCatchUp: (ChannelEntity, EpgProgramEntity) -> Unit,
    onOpenAddPlaylist: () -> Unit,
    onOpenFileImport: () -> Unit,
    onLoadPublicTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (allChannelsCount == 0) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyPlaylistHero(
                onAddPlaylistClick = onOpenAddPlaylist,
                onImportFileClick = onOpenFileImport,
                onLoadPublicTestClick = onLoadPublicTest,
                modifier = Modifier.widthIn(max = 640.dp)
            )
        }
        return
    }

    val nowMs = System.currentTimeMillis()
    val currentProgramsByTvgId = remember(epgPrograms, nowMs / 30_000L) {
        epgPrograms.filter { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
            .associateBy { it.channelTvgId }
    }

    val categoryPills = remember(categories) {
        buildList {
            add("All Channels")
            add("Favorites")
            add("Catch-Up TV")
            add("Recent")
            categories.forEach { add(it.groupTitle) }
        }.distinct()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideTvLayout = maxWidth >= 700.dp

        if (isWideTvLayout) {
            // TV / Tablet Dual-Pane Broadcast Console
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Pane: Search + Category Chips + Channel List
                Column(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeaderAndSearchRow(
                        searchQuery = searchQuery,
                        onSearchQueryChange = onSearchQueryChange,
                        onAddPlaylistClick = onOpenAddPlaylist
                    )
                    CategoryFilterBar(
                        categories = categoryPills,
                        selectedCategory = selectedCategory,
                        onSelectCategory = onSelectCategory
                    )
                    ChannelListColumn(
                        channels = channels,
                        activeChannelId = playerState.currentChannel?.id,
                        currentProgramsByTvgId = currentProgramsByTvgId,
                        onPlayChannel = onPlayChannel,
                        onToggleFavorite = onToggleFavorite,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Right Pane: Live Preview Player Stage + EPG & Catch-Up Deck
                Column(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LivePreviewStage(
                        player = player,
                        playerState = playerState,
                        preferences = preferences,
                        currentProgram = playerState.currentChannel?.tvgId?.let { currentProgramsByTvgId[it] },
                        onTogglePlayPause = onTogglePlayPause,
                        onNextChannel = onNextChannel,
                        onPreviousChannel = onPreviousChannel,
                        onOpenFullscreen = onOpenFullscreen,
                        onSelectFirstChannel = {
                            channels.firstOrNull()?.let { onPlayChannel(it, false) }
                        }
                    )

                    val activeChannel = playerState.currentChannel
                    if (activeChannel != null) {
                        val channelEpg = remember(epgPrograms, activeChannel.tvgId) {
                            val id = activeChannel.tvgId
                            if (id.isNullOrBlank()) emptyList()
                            else epgPrograms.filter { it.channelTvgId == id }.sortedBy { it.startTimeMs }
                        }
                        ChannelEpgCatchUpDeck(
                            channel = activeChannel,
                            programs = channelEpg,
                            onPlayCatchUp = { prog -> onPlayCatchUp(activeChannel, prog) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            // Mobile Portrait Layout: Pinned Preview + Categories + Channel List
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LivePreviewStage(
                    player = player,
                    playerState = playerState,
                    preferences = preferences,
                    currentProgram = playerState.currentChannel?.tvgId?.let { currentProgramsByTvgId[it] },
                    onTogglePlayPause = onTogglePlayPause,
                    onNextChannel = onNextChannel,
                    onPreviousChannel = onPreviousChannel,
                    onOpenFullscreen = onOpenFullscreen,
                    onSelectFirstChannel = {
                        channels.firstOrNull()?.let { onPlayChannel(it, false) }
                    }
                )
                HeaderAndSearchRow(
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    onAddPlaylistClick = onOpenAddPlaylist
                )
                CategoryFilterBar(
                    categories = categoryPills,
                    selectedCategory = selectedCategory,
                    onSelectCategory = onSelectCategory
                )
                ChannelListColumn(
                    channels = channels,
                    activeChannelId = playerState.currentChannel?.id,
                    currentProgramsByTvgId = currentProgramsByTvgId,
                    onPlayChannel = onPlayChannel,
                    onToggleFavorite = onToggleFavorite,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeaderAndSearchRow(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAddPlaylistClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search channels...", color = TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ElectricCyan) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = SubtleBorder,
                focusedContainerColor = DeepSlateSurface,
                unfocusedContainerColor = DeepSlateSurface,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("live_tv_search_input")
        )
        TvFocusCard(
            onClick = onAddPlaylistClick,
            containerColor = CyanContainer,
            modifier = Modifier
                .size(52.dp)
                .testTag("quick_add_playlist_button")
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Playlist", tint = ElectricCyan)
            }
        }
    }
}

@Composable
private fun CategoryFilterBar(
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(categories, key = { it }) { category ->
            TvFocusChip(
                label = category,
                selected = category == selectedCategory,
                onClick = { onSelectCategory(category) }
            )
        }
    }
}

@Composable
private fun ChannelListColumn(
    channels: List<ChannelEntity>,
    activeChannelId: Long?,
    currentProgramsByTvgId: Map<String, EpgProgramEntity>,
    onPlayChannel: (ChannelEntity, Boolean) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (channels.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = "No channels match your filter.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        items(channels, key = { it.id }) { channel ->
            val isPlaying = channel.id == activeChannelId
            val currentProg = channel.tvgId?.let { currentProgramsByTvgId[it] }

            TvFocusCard(
                onClick = { onPlayChannel(channel, isPlaying) },
                isSelected = isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_card_${channel.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ChannelLogoBox(
                        name = channel.name,
                        logoUrl = channel.logoUrl,
                        size = 46.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "%02d".format(channel.channelNumber),
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isPlaying) ElectricCyan else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (currentProg != null) {
                            Text(
                                text = currentProg.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = channel.groupTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (channel.supportsCatchUp) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Catch-Up Supported",
                            tint = CatchUpAmber,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (isPlaying) {
                        LiveBadge()
                    }
                    IconButton(
                        onClick = { onToggleFavorite(channel) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Toggle Favorite",
                            tint = if (channel.isFavorite) LiveCrimson else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePreviewStage(
    player: Player,
    playerState: PlayerUiState,
    preferences: PlayerPreferences,
    currentProgram: EpgProgramEntity?,
    onTogglePlayPause: () -> Unit,
    onNextChannel: () -> Unit,
    onPreviousChannel: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onSelectFirstChannel: () -> Unit
) {
    val activeChannel = playerState.currentChannel

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Black,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clickable {
                        if (activeChannel != null) onOpenFullscreen() else onSelectFirstChannel()
                    }
                    .testTag("live_preview_player_box")
            ) {
                if (activeChannel != null) {
                    VideoPlayerSurface(
                        player = player,
                        aspectRatioMode = preferences.aspectRatioMode,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (playerState.isBuffering || playerState.isReconnecting) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianBg.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ElectricCyan, modifier = Modifier.size(32.dp))
                        }
                    }

                    // Top telemetry badges
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (playerState.isCatchUpMode) CatchUpBadge() else LiveBadge()
                            if (playerState.videoHeight > 0) {
                                SignalStatChip("${playerState.videoHeight}p", ElectricCyan)
                            }
                            SignalStatChip("BUF ${playerState.bufferedSeconds}s", SignalEmerald)
                        }
                        Surface(
                            color = ObsidianBg.copy(alpha = 0.72f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .clickable(onClick = onOpenFullscreen)
                                .testTag("enter_fullscreen_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Fullscreen,
                                    contentDescription = "Fullscreen",
                                    tint = ElectricCyan
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(listOf(DeepSlateSurface, ObsidianBg))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.LiveTv,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(42.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Select any channel to start streaming",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Preview Control Bar
            if (activeChannel != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ElevatedCardSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activeChannel.channelNumber}. ${activeChannel.name}",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentProgram?.title ?: "${activeChannel.groupTitle} • ${preferences.bufferProfile.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TvFocusIconButton(onClick = onPreviousChannel) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous Channel", tint = TextPrimary)
                        }
                        TvFocusIconButton(onClick = onTogglePlayPause) {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play or Pause",
                                tint = ElectricCyan
                            )
                        }
                        TvFocusIconButton(onClick = onNextChannel) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next Channel", tint = TextPrimary)
                        }
                        TvFocusIconButton(onClick = onOpenFullscreen) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen", tint = ElectricCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelEpgCatchUpDeck(
    channel: ChannelEntity,
    programs: List<EpgProgramEntity>,
    onPlayCatchUp: (EpgProgramEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DeepSlateSurface,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Program Schedule & Catch-Up",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                if (channel.supportsCatchUp) {
                    CatchUpBadge(days = channel.catchupDays)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (programs.isEmpty()) {
                Text(
                    text = "No EPG guide loaded for this channel yet. Add an XMLTV EPG URL in TV Guide or Playlists.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                val nowMs = System.currentTimeMillis()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(programs, key = { it.id }) { prog ->
                        val isLive = prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs
                        val isPast = prog.endTimeMs <= nowMs
                        val canCatchUp = isPast && channel.supportsCatchUp

                        TvFocusCard(
                            onClick = {
                                if (canCatchUp) onPlayCatchUp(prog)
                            },
                            isSelected = isLive,
                            containerColor = ElevatedCardSurface
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${formatClock(prog.startTimeMs)} - ${formatClock(prog.endTimeMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricCyan
                                    )
                                    when {
                                        isLive -> LiveBadge()
                                        canCatchUp -> SignalStatChip("TAP TO REPLAY", CatchUpAmber)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = prog.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isLive) {
                                    val total = (prog.endTimeMs - prog.startTimeMs).coerceAtLeast(1L)
                                    val progress = ((nowMs - prog.startTimeMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = ElectricCyan,
                                        trackColor = SubtleBorder,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatClock(epochMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
