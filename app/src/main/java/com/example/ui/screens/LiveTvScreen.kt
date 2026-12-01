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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.MorphingStreamLoader
import com.example.ui.components.SignalStatChip
import com.example.ui.components.TvFocusCard
import com.example.ui.components.TvFocusChip
import com.example.ui.components.TvFocusIconButton
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.theme.CatchUpAmber
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveTvScreen(
    channels: List<ChannelEntity>,
    allChannelsCount: Int,
    backupChannelsCount: Int,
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
    onSwitchServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (allChannelsCount == 0 && backupChannelsCount == 0) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyPlaylistHero(
                onAddPlaylistClick = onOpenAddPlaylist,
                onImportFileClick = onOpenFileImport,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }
        return
    }

    val nowMs = System.currentTimeMillis()
    val currentProgramsByTvgId = remember(epgPrograms, nowMs / 30_000L) {
        epgPrograms.filter { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
            .associateBy { it.channelTvgId }
    }

    val categoryPills = remember(categories, backupChannelsCount) {
        buildList {
            add("All Channels")
            add("Favorites")
            add("Catch-Up TV")
            add("Recent")
            if (backupChannelsCount > 0) {
                add("Backup")
            }
            categories.forEach { add(it.groupTitle) }
        }.distinct()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideTvLayout = maxWidth >= 700.dp

        if (isWideTvLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Left Pane: High-density Broadcast Channel Zapper
                Column(
                    modifier = Modifier
                        .weight(0.42f)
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

                // Right Pane: Cinema Live Video Stage + Program Info
                Column(
                    modifier = Modifier
                        .weight(0.58f)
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
                        onSwitchServer = onSwitchServer,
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
                    onSwitchServer = onSwitchServer,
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
            placeholder = { Text("Search channels by name...", color = TextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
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
            containerColor = ElevatedCardSurface,
            modifier = Modifier
                .size(52.dp)
                .testTag("quick_add_playlist_button")
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Playlist", tint = TextPrimary)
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
        contentPadding = PaddingValues(vertical = 2.dp)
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

    val nowMs = System.currentTimeMillis()
    val listState = rememberLazyListState()
    LaunchedEffect(activeChannelId, channels.size) {
        if (activeChannelId != null && channels.isNotEmpty()) {
            val idx = channels.indexOfFirst { it.id == activeChannelId }
            if (idx >= 0) {
                val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == idx }
                if (!visible) {
                    listState.scrollToItem(idx)
                }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        items(channels, key = { it.id }) { channel ->
            val isPlaying = channel.id == activeChannelId
            val currentProg = channel.tvgId?.let { currentProgramsByTvgId[it] }

            TvFocusCard(
                onClick = { onPlayChannel(channel, isPlaying) },
                isSelected = isPlaying,
                shape = RoundedCornerShape(10.dp),
                containerColor = DeepSlateSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_card_${channel.id}")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Text(
                            text = "%03d".format(channel.channelNumber),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isPlaying) ElectricCyan else TextMuted
                        )
                        ChannelLogoBox(
                            name = channel.name,
                            logoUrl = channel.logoUrl,
                            size = 40.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isPlaying) ElectricCyan else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentProg?.title ?: channel.groupTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (channel.supportsCatchUp) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Catch-Up Supported",
                                tint = CatchUpAmber,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        if (isPlaying) {
                            LiveBadge()
                        }
                        IconButton(
                            onClick = { onToggleFavorite(channel) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Toggle Favorite",
                                tint = if (channel.isFavorite) LiveCrimson else TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (currentProg != null) {
                        val total = (currentProg.endTimeMs - currentProg.startTimeMs).coerceAtLeast(1L)
                        val progress = ((nowMs - currentProg.startTimeMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (isPlaying) ElectricCyan else TextMuted,
                            trackColor = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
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
    onSwitchServer: () -> Unit,
    onSelectFirstChannel: () -> Unit
) {
    val activeChannel = playerState.currentChannel

    Surface(
        shape = RoundedCornerShape(14.dp),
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
                                .background(ObsidianBg.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            MorphingStreamLoader(size = 34.dp)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .padding(10.dp)
                            .align(Alignment.TopStart),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (playerState.isCatchUpMode) CatchUpBadge() else LiveBadge()
                        if (playerState.videoHeight > 0) {
                            SignalStatChip("${playerState.videoHeight}p", TextPrimary)
                        }
                        SignalStatChip("${playerState.bufferedSeconds}s", SignalEmerald)
                        if (playerState.totalServers > 1) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier.clickable(onClick = onSwitchServer)
                            ) {
                                Text(
                                    text = "SRV ${playerState.activeServerIndex + 1}/${playerState.totalServers}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier
                            .padding(10.dp)
                            .size(36.dp)
                            .align(Alignment.BottomEnd)
                            .clickable(onClick = onOpenFullscreen)
                            .testTag("enter_fullscreen_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "Fullscreen",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(DeepSlateSurface, ObsidianBg))),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.LiveTv,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Select a channel to begin playback",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            if (activeChannel != null) {
                HorizontalDivider(color = SubtleBorder, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DeepSlateSurface)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "%03d  %s".format(activeChannel.channelNumber, activeChannel.name),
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
                                tint = TextPrimary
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
        shape = RoundedCornerShape(14.dp),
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
                    text = "Program Guide",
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
                    text = "No EPG schedule linked for this channel yet. Sync an XMLTV EPG URL in TV Guide.",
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
                            onClick = { if (canCatchUp) onPlayCatchUp(prog) },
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
                                        text = "${formatClock(prog.startTimeMs)} – ${formatClock(prog.endTimeMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isLive) ElectricCyan else TextSecondary
                                    )
                                    when {
                                        isLive -> LiveBadge()
                                        canCatchUp -> SignalStatChip("REPLAY", CatchUpAmber)
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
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
                                            .height(2.5.dp)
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
