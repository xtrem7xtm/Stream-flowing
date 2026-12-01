package com.example.ui.player

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.media3.common.Player
import com.example.data.local.AspectRatioMode
import com.example.data.local.BufferProfile
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlayerPreferences
import com.example.data.local.VideoQualityCap
import com.example.player.PlayerUiState
import com.example.player.TrackOption
import com.example.ui.components.CatchUpBadge
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.LiveBadge
import com.example.ui.components.MorphingStreamLoader
import com.example.ui.components.SignalStatChip
import com.example.ui.components.TvFocusCard
import com.example.ui.components.TvFocusIconButton
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.theme.CatchUpAmber
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FullscreenPlayerOverlay(
    player: Player,
    playerState: PlayerUiState,
    preferences: PlayerPreferences,
    channels: List<ChannelEntity>,
    currentProgram: EpgProgramEntity?,
    nextProgram: EpgProgramEntity?,
    onCloseFullscreen: () -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit,
    onNextChannel: () -> Unit,
    onPreviousChannel: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onSeekBy: (Long) -> Unit,
    onReturnToLive: () -> Unit,
    onRetry: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onEnterPip: (() -> Unit)?,
    onSwitchServer: () -> Unit,
    onSelectBufferProfile: (BufferProfile) -> Unit,
    onSelectQualityCap: (VideoQualityCap) -> Unit,
    onSelectVideoTrack: (TrackOption?) -> Unit,
    onSelectAudioTrack: (TrackOption) -> Unit,
    onSelectSubtitleTrack: (TrackOption?) -> Unit
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var channelDrawerOpen by remember { mutableStateOf(false) }
    var streamOptionsOpen by remember { mutableStateOf(false) }
    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val drawerFocusRequester = remember { FocusRequester() }

    val channel = playerState.currentChannel

    LaunchedEffect(controlsVisible, channelDrawerOpen, streamOptionsOpen, channel?.id) {
        if (controlsVisible && !channelDrawerOpen && !streamOptionsOpen) {
            delay(5000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(controlsVisible, channelDrawerOpen, streamOptionsOpen) {
        when {
            channelDrawerOpen -> runCatching { drawerFocusRequester.requestFocus() }
            controlsVisible && !streamOptionsOpen -> runCatching { playPauseFocusRequester.requestFocus() }
            !controlsVisible && !channelDrawerOpen && !streamOptionsOpen ->
                runCatching { rootFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        when {
            streamOptionsOpen -> streamOptionsOpen = false
            channelDrawerOpen -> channelDrawerOpen = false
            controlsVisible -> controlsVisible = false
            else -> onCloseFullscreen()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_CHANNEL_UP -> {
                        onNextChannel()
                        controlsVisible = true
                        true
                    }
                    KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        onPreviousChannel()
                        controlsVisible = true
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (!channelDrawerOpen && !streamOptionsOpen && !controlsVisible) {
                            onNextChannel()
                            controlsVisible = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!channelDrawerOpen && !streamOptionsOpen && !controlsVisible) {
                            onPreviousChannel()
                            controlsVisible = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!channelDrawerOpen && !controlsVisible) {
                            channelDrawerOpen = true
                            controlsVisible = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (!channelDrawerOpen && !streamOptionsOpen) {
                            if (!controlsVisible) {
                                controlsVisible = true
                            } else if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                                onTogglePlayPause()
                            } else {
                                controlsVisible = false
                            }
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_MENU -> {
                        streamOptionsOpen = !streamOptionsOpen
                        true
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
            }
    ) {
        VideoPlayerSurface(
            player = player,
            aspectRatioMode = preferences.aspectRatioMode,
            modifier = Modifier.fillMaxSize()
        )

        // Compact YouTube-sized Play-Store-style morphing loader (zero verbose text)
        if ((playerState.isBuffering || playerState.isReconnecting) && playerState.errorMessage == null) {
            MorphingStreamLoader(
                size = 44.dp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Error State Overlay
        if (playerState.errorMessage != null) {
            Surface(
                color = DeepSlateSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Stream Playback Interrupted",
                        style = MaterialTheme.typography.titleMedium,
                        color = LiveCrimson
                    )
                    Text(
                        text = playerState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianBg
                            )
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Stream", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { channelDrawerOpen = true }) {
                            Text("Switch Channel", color = TextPrimary)
                        }
                    }
                }
            }
        }

        // Top & Bottom Broadcast OSD Controls
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                // Top Gradient & Channel Info Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.9f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onCloseFullscreen,
                            modifier = Modifier.testTag("player_exit_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit Fullscreen",
                                tint = TextPrimary
                            )
                        }
                        if (channel != null) {
                            ChannelLogoBox(
                                name = channel.name,
                                logoUrl = channel.logoUrl,
                                size = 42.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "CH ${channel.channelNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricCyan
                                    )
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (playerState.isCatchUpMode) {
                                        CatchUpBadge()
                                    } else {
                                        LiveBadge()
                                    }
                                    if (playerState.videoHeight > 0) {
                                        SignalStatChip(
                                            text = "${playerState.videoHeight}p",
                                            accent = ElectricCyan
                                        )
                                    }
                                    SignalStatChip(
                                        text = "BUF ${playerState.bufferedSeconds}s",
                                        accent = SignalEmerald
                                    )
                                    if (playerState.totalServers > 1) {
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                                            modifier = Modifier.clickable(onClick = onSwitchServer)
                                        ) {
                                            Text(
                                                text = "Server ${playerState.activeServerIndex + 1}/${playerState.totalServers}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ElectricCyan,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (channel != null) {
                            IconButton(onClick = { onToggleFavorite(channel) }) {
                                Icon(
                                    imageVector = if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite Channel",
                                    tint = if (channel.isFavorite) LiveCrimson else TextPrimary
                                )
                            }
                        }
                        if (onEnterPip != null) {
                            IconButton(onClick = onEnterPip) {
                                Icon(
                                    imageVector = Icons.Default.PictureInPictureAlt,
                                    contentDescription = "Picture in Picture",
                                    tint = TextPrimary
                                )
                            }
                        }
                        IconButton(
                            onClick = { streamOptionsOpen = true },
                            modifier = Modifier.testTag("player_stream_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Quality & Audio Options",
                                tint = ElectricCyan
                            )
                        }
                    }
                }

                // Bottom Gradient & Broadcast Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.94f))
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Now & Next EPG Ribbon
                    if (playerState.isCatchUpMode && !playerState.catchUpProgramTitle.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CATCH-UP REPLAY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CatchUpAmber
                                )
                                Text(
                                    text = playerState.catchUpProgramTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onReturnToLive,
                                border = BorderStroke(1.dp, LiveCrimson)
                            ) {
                                Text("Go Live", color = LiveCrimson)
                            }
                        }
                    } else if (currentProgram != null) {
                        val now = System.currentTimeMillis()
                        val total = (currentProgram.endTimeMs - currentProgram.startTimeMs).coerceAtLeast(1L)
                        val progress = ((now - currentProgram.startTimeMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "NOW: ${currentProgram.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (nextProgram != null) {
                                    Text(
                                        text = "NEXT (${formatTimeShort(nextProgram.startTimeMs)}): ${nextProgram.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 12.dp)
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = ElectricCyan,
                                trackColor = SubtleBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                            )
                        }
                    }

                    // Control Buttons Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TvFocusIconButton(
                                onClick = { channelDrawerOpen = true },
                                modifier = Modifier.testTag("player_channels_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.List,
                                    contentDescription = "Channel List",
                                    tint = ElectricCyan
                                )
                            }
                            TvFocusIconButton(onClick = onPreviousChannel) {
                                Icon(
                                    imageVector = Icons.Default.SkipPrevious,
                                    contentDescription = "Previous Channel",
                                    tint = TextPrimary
                                )
                            }
                            TvFocusIconButton(onClick = { onSeekBy(-10_000L) }) {
                                Icon(
                                    imageVector = Icons.Default.Replay10,
                                    contentDescription = "Rewind 10s",
                                    tint = TextPrimary
                                )
                            }
                            TvFocusIconButton(
                                onClick = onTogglePlayPause,
                                containerColor = ElectricCyan,
                                modifier = Modifier.focusRequester(playPauseFocusRequester)
                            ) {
                                Icon(
                                    imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                    tint = ObsidianBg,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            TvFocusIconButton(onClick = { onSeekBy(10_000L) }) {
                                Icon(
                                    imageVector = Icons.Default.Forward10,
                                    contentDescription = "Forward 10s",
                                    tint = TextPrimary
                                )
                            }
                            TvFocusIconButton(onClick = onNextChannel) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "Next Channel",
                                    tint = TextPrimary
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TvFocusIconButton(onClick = onToggleMute) {
                                Icon(
                                    imageVector = if (playerState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Toggle Mute",
                                    tint = TextPrimary
                                )
                            }
                            TvFocusIconButton(onClick = onCycleAspectRatio) {
                                Icon(
                                    imageVector = Icons.Default.AspectRatio,
                                    contentDescription = "Aspect Ratio: ${preferences.aspectRatioMode.label}",
                                    tint = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Slide-out Quick Channel Zapper Drawer
        AnimatedVisibility(
            visible = channelDrawerOpen,
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
            modifier = Modifier
                .fillMaxHeight()
                .width(320.dp)
                .align(Alignment.CenterStart)
        ) {
            Surface(
                color = DeepSlateSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    var drawerSearch by remember { mutableStateOf("") }
                    val drawerChannels = remember(channels, drawerSearch) {
                        val q = drawerSearch.trim()
                        if (q.isEmpty()) channels
                        else channels.filter { it.name.contains(q, ignoreCase = true) }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Quick Channel Zapper",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        IconButton(onClick = { channelDrawerOpen = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close Drawer", tint = TextSecondary)
                        }
                    }
                    OutlinedTextField(
                        value = drawerSearch,
                        onValueChange = { drawerSearch = it },
                        placeholder = { Text("Search channel name...", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ElectricCyan) },
                        trailingIcon = {
                            if (drawerSearch.isNotEmpty()) {
                                IconButton(onClick = { drawerSearch = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = SubtleBorder,
                            focusedContainerColor = ObsidianBg,
                            unfocusedContainerColor = ObsidianBg,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("drawer_search_input")
                    )
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.focusRequester(drawerFocusRequester)
                    ) {
                        items(drawerChannels, key = { it.id }) { item ->
                            val isSelected = item.id == channel?.id
                            TvFocusCard(
                                onClick = {
                                    onSelectChannel(item)
                                    channelDrawerOpen = false
                                },
                                isSelected = isSelected
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ChannelLogoBox(
                                        name = item.name,
                                        logoUrl = item.logoUrl,
                                        size = 38.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.channelNumber}. ${item.name}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSelected) ElectricCyan else TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.groupTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSelected) {
                                        LiveBadge()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stream Tuning & Track Selector Modal
        if (streamOptionsOpen) {
            StreamOptionsDialog(
                preferences = preferences,
                videoTracks = playerState.videoTracks,
                audioTracks = playerState.audioTracks,
                subtitleTracks = playerState.subtitleTracks,
                onDismiss = { streamOptionsOpen = false },
                onSelectBufferProfile = onSelectBufferProfile,
                onSelectQualityCap = onSelectQualityCap,
                onCycleAspectRatio = onCycleAspectRatio,
                onSelectVideoTrack = onSelectVideoTrack,
                onSelectAudioTrack = onSelectAudioTrack,
                onSelectSubtitleTrack = onSelectSubtitleTrack
            )
        }
    }
}

@Composable
private fun StreamOptionsDialog(
    preferences: PlayerPreferences,
    videoTracks: List<TrackOption>,
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    onDismiss: () -> Unit,
    onSelectBufferProfile: (BufferProfile) -> Unit,
    onSelectQualityCap: (VideoQualityCap) -> Unit,
    onCycleAspectRatio: () -> Unit,
    onSelectVideoTrack: (TrackOption?) -> Unit,
    onSelectAudioTrack: (TrackOption) -> Unit,
    onSelectSubtitleTrack: (TrackOption?) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeepSlateSurface,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Stream Speed & Tracks",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                Text(
                    text = "Network Buffer Profile",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
                BufferProfile.entries.forEach { profile ->
                    val selected = profile == preferences.bufferProfile
                    TvFocusCard(
                        onClick = { onSelectBufferProfile(profile) },
                        isSelected = selected,
                        containerColor = if (selected) CyanContainer else ObsidianBg
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = profile.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) ElectricCyan else TextPrimary
                            )
                            Text(
                                text = profile.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Text(
                    text = "Adaptive Quality Cap",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
                VideoQualityCap.entries.forEach { cap ->
                    val selected = cap == preferences.qualityCap
                    TvFocusCard(
                        onClick = { onSelectQualityCap(cap) },
                        isSelected = selected,
                        containerColor = if (selected) CyanContainer else ObsidianBg
                    ) {
                        Text(
                            text = cap.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) ElectricCyan else TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                if (videoTracks.size > 1) {
                    Text(
                        text = "Stream Resolutions (This Channel)",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                    TvFocusCard(
                        onClick = { onSelectVideoTrack(null) },
                        isSelected = false,
                        containerColor = ObsidianBg
                    ) {
                        Text(
                            text = "Auto (Follow Quality Cap)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    videoTracks.forEach { vTrack ->
                        TvFocusCard(
                            onClick = { onSelectVideoTrack(vTrack) },
                            isSelected = vTrack.isSelected,
                            containerColor = if (vTrack.isSelected) CyanContainer else ObsidianBg
                        ) {
                            Text(
                                text = vTrack.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (vTrack.isSelected) ElectricCyan else TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                } else if (videoTracks.size == 1) {
                    Text(
                        text = "Channel broadcasts single resolution (${videoTracks.first().label})",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    OutlinedButton(onClick = onCycleAspectRatio) {
                        Text(preferences.aspectRatioMode.label, color = TextPrimary)
                    }
                }

                if (audioTracks.isNotEmpty()) {
                    Text("Audio Tracks", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    audioTracks.forEach { track ->
                        TvFocusCard(
                            onClick = { onSelectAudioTrack(track) },
                            isSelected = track.isSelected,
                            containerColor = ObsidianBg
                        ) {
                            Text(
                                text = track.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (track.isSelected) ElectricCyan else TextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                if (subtitleTracks.isNotEmpty()) {
                    Text("Subtitles / CC", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    TvFocusCard(
                        onClick = { onSelectSubtitleTrack(null) },
                        isSelected = subtitleTracks.none { it.isSelected },
                        containerColor = ObsidianBg
                    ) {
                        Text(
                            text = "Off",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    subtitleTracks.forEach { track ->
                        TvFocusCard(
                            onClick = { onSelectSubtitleTrack(track) },
                            isSelected = track.isSelected,
                            containerColor = ObsidianBg
                        ) {
                            Text(
                                text = track.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (track.isSelected) ElectricCyan else TextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTimeShort(epochMs: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(epochMs))
}
