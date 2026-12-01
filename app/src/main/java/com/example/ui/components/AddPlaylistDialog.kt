package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onAddUrl: (name: String, url: String, epgUrl: String?) -> Unit,
    onAddRawText: (name: String, rawText: String, epgUrl: String?) -> Unit,
    onPickLocalFile: (name: String, epgUrl: String?) -> Unit,
    onLoadPublicTest: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var playlistName by remember { mutableStateOf("") }
    var playlistUrl by remember { mutableStateOf("") }
    var rawM3uText by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricCyan,
        unfocusedBorderColor = SubtleBorder,
        focusedLabelColor = ElectricCyan,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = ElectricCyan
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = DeepSlateSurface,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Add IPTV Playlist",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Add unlimited M3U / M3U8 links, local playlist files, or direct stream URLs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("M3U URL", "Paste Text", "M3U File").forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = CyanContainer,
                                activeContentColor = ElectricCyan,
                                inactiveContainerColor = ObsidianBg,
                                inactiveContentColor = TextSecondary
                            )
                        ) {
                            Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text("Playlist Name (Optional)") },
                    placeholder = { Text("e.g. Sports HD, Home TV") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playlist_name_input")
                )

                when (selectedTab) {
                    0 -> {
                        OutlinedTextField(
                            value = playlistUrl,
                            onValueChange = { playlistUrl = it },
                            label = { Text("M3U / M3U8 URL *") },
                            placeholder = { Text("https://example.com/playlist.m3u") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("playlist_url_input")
                        )
                    }
                    1 -> {
                        OutlinedTextField(
                            value = rawM3uText,
                            onValueChange = { rawM3uText = it },
                            label = { Text("Raw M3U Content *") },
                            placeholder = { Text("#EXTM3U\n#EXTINF:-1 group-title=\"News\",Channel 1\nhttps://...") },
                            minLines = 4,
                            maxLines = 7,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("playlist_raw_input")
                        )
                    }
                    2 -> {
                        OutlinedButton(
                            onClick = {
                                onPickLocalFile(
                                    playlistName,
                                    epgUrl.takeIf { it.isNotBlank() }
                                )
                                onDismiss()
                            },
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("pick_m3u_file_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ElectricCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("Choose .m3u / .m3u8 File from Device", color = TextPrimary)
                        }
                    }
                }

                OutlinedTextField(
                    value = epgUrl,
                    onValueChange = { epgUrl = it },
                    label = { Text("XMLTV EPG Guide URL (Optional)") },
                    placeholder = { Text("https://example.com/epg.xml.gz") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playlist_epg_input")
                )

                OutlinedButton(
                    onClick = {
                        onLoadPublicTest()
                        onDismiss()
                    },
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, tint = ElectricCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Try Free Public Legal HLS Test Streams", color = TextSecondary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (selectedTab != 2) {
                        Button(
                            onClick = {
                                if (selectedTab == 0 && playlistUrl.isNotBlank()) {
                                    onAddUrl(
                                        playlistName,
                                        playlistUrl,
                                        epgUrl.takeIf { it.isNotBlank() }
                                    )
                                    onDismiss()
                                } else if (selectedTab == 1 && rawM3uText.isNotBlank()) {
                                    onAddRawText(
                                        playlistName,
                                        rawM3uText,
                                        epgUrl.takeIf { it.isNotBlank() }
                                    )
                                    onDismiss()
                                }
                            },
                            enabled = (selectedTab == 0 && playlistUrl.isNotBlank()) ||
                                (selectedTab == 1 && rawM3uText.isNotBlank()),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("confirm_add_playlist_button")
                        ) {
                            Icon(Icons.Default.AddLink, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Load Channels", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
