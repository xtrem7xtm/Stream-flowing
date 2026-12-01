package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.AspectRatioMode
import com.example.data.local.BufferProfile
import com.example.data.local.PlayerPreferences
import com.example.data.local.VideoQualityCap
import com.example.ui.components.TvFocusCard
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    preferences: PlayerPreferences,
    onSelectBufferProfile: (BufferProfile) -> Unit,
    onSelectQualityCap: (VideoQualityCap) -> Unit,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                text = "Streaming & TV Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Tune adaptive buffering for slow or unstable internet connections",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        // Buffer Profile Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = DeepSlateSurface,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = ElectricCyan)
                    Text(
                        text = "High-Speed Buffer Profile",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                BufferProfile.entries.forEach { profile ->
                    val selected = profile == preferences.bufferProfile
                    TvFocusCard(
                        onClick = { onSelectBufferProfile(profile) },
                        isSelected = selected,
                        containerColor = if (selected) CyanContainer else ElevatedCardSurface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (selected) ElectricCyan else TextSecondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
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
                }
            }
        }

        // Adaptive Bitrate Quality Cap
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = DeepSlateSurface,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Adaptive Quality Cap (Slow Network Saver)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                VideoQualityCap.entries.forEach { cap ->
                    val selected = cap == preferences.qualityCap
                    TvFocusCard(
                        onClick = { onSelectQualityCap(cap) },
                        isSelected = selected,
                        containerColor = if (selected) CyanContainer else ElevatedCardSurface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cap.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) ElectricCyan else TextPrimary
                            )
                            Icon(
                                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (selected) ElectricCyan else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Auto-Reconnect & Aspect Ratio
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = DeepSlateSurface,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Reconnect on Drop",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Automatically recover live streams if mobile data or Wi-Fi drops briefly",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = preferences.autoReconnect,
                        onCheckedChange = onSetAutoReconnect,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = ElectricCyan,
                            uncheckedTrackColor = SubtleBorder
                        )
                    )
                }

                Text(
                    text = "Default Video Aspect Ratio",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AspectRatioMode.entries.forEach { mode ->
                        val selected = mode == preferences.aspectRatioMode
                        TvFocusCard(
                            onClick = { onSelectAspectRatio(mode) },
                            isSelected = selected,
                            containerColor = if (selected) CyanContainer else ElevatedCardSurface,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ElectricCyan else TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        // TV Remote Guide Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ElevatedCardSurface,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.SettingsRemote, contentDescription = null, tint = ElectricCyan)
                    Text(
                        text = "TV Remote & D-Pad Controls",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Text("• D-Pad Up / Down or CH+/CH-: Zap next/previous channel in fullscreen", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("• D-Pad Left: Open Quick Channel Zapper Drawer", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("• OK / Center: Toggle broadcast OSD overlay", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("• Menu: Open Buffer Speed, Quality & Audio/Subtitle tracks", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}
