package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelEntity
import com.example.ui.components.CatchUpBadge
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.EmptyPlaylistHero
import com.example.ui.components.LiveBadge
import com.example.ui.components.TvFocusCard
import com.example.ui.components.TvFocusChip
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ChannelsScreen(
    allChannels: List<ChannelEntity>,
    backupChannels: List<ChannelEntity>,
    favoriteChannels: List<ChannelEntity>,
    recentChannels: List<ChannelEntity>,
    categories: List<CategorySummary>,
    activeChannelId: Long?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onOpenAddPlaylist: () -> Unit,
    onOpenFileImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (allChannels.isEmpty() && backupChannels.isEmpty()) {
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

    var isSectionsMode by remember { mutableStateOf(true) }
    var selectedGroup by remember { mutableStateOf("All Sections") }

    val matchingChannels = remember(allChannels, backupChannels, searchQuery, selectedGroup) {
        val q = searchQuery.trim()
        val sourceList = when (selectedGroup) {
            "Backup" -> backupChannels
            "Favorites" -> (allChannels + backupChannels).filter { it.isFavorite }
            "Catch-Up" -> allChannels.filter { it.supportsCatchUp }
            "All Sections" -> allChannels.ifEmpty { backupChannels }
            else -> allChannels.filter { it.groupTitle.equals(selectedGroup, ignoreCase = true) }
        }
        if (q.isEmpty()) {
            sourceList
        } else {
            sourceList.filter { ch ->
                ch.name.contains(q, ignoreCase = true)
            }
        }
    }

    val groupedSections = remember(matchingChannels) {
        matchingChannels.groupBy { it.groupTitle }
    }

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
                    text = "Channel Sections",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = if (backupChannels.isNotEmpty()) {
                        "${allChannels.size} channels • ${backupChannels.size} backup separate"
                    } else {
                        "${allChannels.size} channels across ${categories.size} categories"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Surface(
                color = ElevatedCardSurface,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    IconButton(onClick = { isSectionsMode = true }) {
                        Icon(
                            imageVector = Icons.Default.ViewAgenda,
                            contentDescription = "TV Category Shelves",
                            tint = if (isSectionsMode) ElectricCyan else TextSecondary
                        )
                    }
                    IconButton(onClick = { isSectionsMode = false }) {
                        Icon(
                            imageVector = Icons.Default.GridView,
                            contentDescription = "Grid View",
                            tint = if (!isSectionsMode) ElectricCyan else TextSecondary
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search channels by name...", color = TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ElectricCyan) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            text = "${matchingChannels.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                }
            },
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
                .fillMaxWidth()
                .testTag("channels_search_input")
        )

        val filterChips = remember(categories, backupChannels.size) {
            buildList {
                add("All Sections")
                add("Favorites")
                add("Catch-Up")
                if (backupChannels.isNotEmpty()) {
                    add("Backup")
                }
                categories.forEach { add(it.groupTitle) }
            }.distinct()
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filterChips, key = { it }) { chip ->
                TvFocusChip(
                    label = chip,
                    selected = chip == selectedGroup,
                    onClick = { selectedGroup = chip }
                )
            }
        }

        if (isSectionsMode && searchQuery.isBlank() && selectedGroup == "All Sections") {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (favoriteChannels.isNotEmpty()) {
                    item(key = "section_favorites") {
                        ChannelShelfSection(
                            title = "Favorites",
                            count = favoriteChannels.size,
                            channels = favoriteChannels,
                            activeChannelId = activeChannelId,
                            onPlayChannel = onPlayChannel,
                            onToggleFavorite = onToggleFavorite
                        )
                    }
                }
                if (recentChannels.isNotEmpty()) {
                    item(key = "section_recent") {
                        ChannelShelfSection(
                            title = "Recently Watched",
                            count = recentChannels.size,
                            channels = recentChannels,
                            activeChannelId = activeChannelId,
                            onPlayChannel = onPlayChannel,
                            onToggleFavorite = onToggleFavorite
                        )
                    }
                }
                items(groupedSections.entries.toList(), key = { "group_${it.key}" }) { (groupName, groupChannels) ->
                    ChannelShelfSection(
                        title = groupName,
                        count = groupChannels.size,
                        channels = groupChannels,
                        activeChannelId = activeChannelId,
                        onPlayChannel = onPlayChannel,
                        onToggleFavorite = onToggleFavorite
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(matchingChannels, key = { it.id }) { channel ->
                    TvChannelGridTile(
                        channel = channel,
                        isPlaying = channel.id == activeChannelId,
                        onClick = { onPlayChannel(channel) },
                        onToggleFavorite = { onToggleFavorite(channel) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelShelfSection(
    title: String,
    count: Int,
    channels: List<ChannelEntity>,
    activeChannelId: Long?,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Surface(
                color = CyanContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(channels, key = { "${title}_${it.id}" }) { channel ->
                TvChannelGridTile(
                    channel = channel,
                    isPlaying = channel.id == activeChannelId,
                    onClick = { onPlayChannel(channel) },
                    onToggleFavorite = { onToggleFavorite(channel) },
                    modifier = Modifier.width(210.dp)
                )
            }
        }
    }
}

@Composable
private fun TvChannelGridTile(
    channel: ChannelEntity,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    TvFocusCard(
        onClick = onClick,
        isSelected = isPlaying,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                ChannelLogoBox(
                    name = channel.name,
                    logoUrl = channel.logoUrl,
                    size = 48.dp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPlaying) {
                        LiveBadge()
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (channel.isFavorite) LiveCrimson else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "CH %02d • %s".format(channel.channelNumber, channel.groupTitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (channel.supportsCatchUp) {
                CatchUpBadge(days = channel.catchupDays)
            } else {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
