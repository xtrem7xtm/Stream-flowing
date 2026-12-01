package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.ui.components.CatchUpBadge
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.LiveBadge
import com.example.ui.components.SignalStatChip
import com.example.ui.components.TvFocusCard
import com.example.ui.theme.CatchUpAmber
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EpgGuideScreen(
    channels: List<ChannelEntity>,
    epgPrograms: List<EpgProgramEntity>,
    savedEpgUrl: String,
    onSyncEpgUrl: (String) -> Unit,
    onPlayLiveChannel: (ChannelEntity) -> Unit,
    onPlayCatchUp: (ChannelEntity, EpgProgramEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var epgInputUrl by remember(savedEpgUrl) { mutableStateOf(savedEpgUrl) }
    val programsByTvgId = remember(epgPrograms) {
        epgPrograms.groupBy { it.channelTvgId }
    }
    val nowMs = System.currentTimeMillis()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "TV Guide (EPG) & Catch-Up",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "${epgPrograms.size} guide events indexed • Tap LIVE to watch or past programs to Replay",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // XMLTV EPG URL Sync Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = epgInputUrl,
                onValueChange = { epgInputUrl = it },
                placeholder = { Text("XMLTV EPG URL (.xml or .xml.gz)", color = TextSecondary) },
                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = ElectricCyan) },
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
                    .testTag("epg_url_input")
            )
            Button(
                onClick = { if (epgInputUrl.isNotBlank()) onSyncEpgUrl(epgInputUrl) },
                enabled = epgInputUrl.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("sync_epg_button")
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sync EPG", fontWeight = FontWeight.Bold)
            }
        }

        if (channels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Add a playlist first to view channel schedules and catch-up replays.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(channels, key = { it.id }) { channel ->
                val channelPrograms = channel.tvgId?.let { programsByTvgId[it] } ?: emptyList()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DeepSlateSurface,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                ChannelLogoBox(
                                    name = channel.name,
                                    logoUrl = channel.logoUrl,
                                    size = 40.dp
                                )
                                Column {
                                    Text(
                                        text = "${channel.channelNumber}. ${channel.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = channel.tvgId ?: channel.groupTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (channel.supportsCatchUp) {
                                    CatchUpBadge(days = channel.catchupDays)
                                }
                                Button(
                                    onClick = { onPlayLiveChannel(channel) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanContainer,
                                        contentColor = ElectricCyan
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Watch Live", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        if (channelPrograms.isEmpty()) {
                            Text(
                                text = "No EPG program listings matched for ${channel.tvgId ?: "this channel"}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(channelPrograms, key = { it.id }) { prog ->
                                    val isLive = prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs
                                    val isPast = prog.endTimeMs <= nowMs
                                    val canCatchUp = isPast && channel.supportsCatchUp

                                    TvFocusCard(
                                        onClick = {
                                            when {
                                                isLive -> onPlayLiveChannel(channel)
                                                canCatchUp -> onPlayCatchUp(channel, prog)
                                            }
                                        },
                                        isSelected = isLive,
                                        containerColor = ElevatedCardSurface,
                                        modifier = Modifier.width(230.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${formatTime(prog.startTimeMs)} - ${formatTime(prog.endTimeMs)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = ElectricCyan
                                                )
                                                when {
                                                    isLive -> LiveBadge()
                                                    canCatchUp -> SignalStatChip("REPLAY", CatchUpAmber)
                                                }
                                            }
                                            Text(
                                                text = prog.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!prog.description.isNullOrBlank()) {
                                                Text(
                                                    text = prog.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isLive) {
                                                val total = (prog.endTimeMs - prog.startTimeMs).coerceAtLeast(1L)
                                                val pct = ((nowMs - prog.startTimeMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                                LinearProgressIndicator(
                                                    progress = { pct },
                                                    color = ElectricCyan,
                                                    trackColor = SubtleBorder,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                )
                                            } else if (canCatchUp) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.History,
                                                        contentDescription = null,
                                                        tint = CatchUpAmber,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "Catch-Up Ready",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = CatchUpAmber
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
            }
        }
    }
}

private fun formatTime(epochMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
