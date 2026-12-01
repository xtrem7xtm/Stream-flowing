package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.CategorySummary
import com.example.data.local.ChannelDao
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgDao
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.parser.M3uParser
import com.example.data.parser.ParsedM3uChannel
import com.example.data.parser.XmltvParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

class StreamRepository(
    private val context: Context,
    private val playlistDao: PlaylistDao,
    private val channelDao: ChannelDao,
    private val epgDao: EpgDao
) {
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .build()

    fun observePlaylists(): Flow<List<PlaylistEntity>> = playlistDao.observeAllPlaylists()
    fun observeActiveChannels(): Flow<List<ChannelEntity>> = channelDao.observeActiveChannels()
    fun observeCategories(): Flow<List<CategorySummary>> = channelDao.observeCategories()
    fun observeEpgCount(): Flow<Int> = epgDao.observeProgramCount()

    fun observeEpgWindow(fromTimeMs: Long, toTimeMs: Long): Flow<List<EpgProgramEntity>> =
        epgDao.observeProgramsInWindow(fromTimeMs, toTimeMs)

    fun observeChannelEpg(tvgId: String, fromTimeMs: Long): Flow<List<EpgProgramEntity>> =
        epgDao.observeProgramsForChannel(tvgId, fromTimeMs)

    suspend fun addPlaylistFromUrl(
        name: String,
        url: String,
        customEpgUrl: String? = null
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = normalizeStreamOrPlaylistUrl(url)
            val parsed = fetchAndParseM3u(normalizedUrl, name)
            val channels = parsed.channels
            if (channels.isEmpty()) {
                throw IllegalStateException("No playable channels found in that URL. Check the M3U/M3U8 link.")
            }

            val resolvedEpgUrl = customEpgUrl?.takeIf { it.isNotBlank() } ?: parsed.epgUrl
            val playlist = PlaylistEntity(
                name = name.ifBlank { inferPlaylistName(normalizedUrl) },
                sourceUrl = normalizedUrl,
                epgUrl = resolvedEpgUrl,
                channelCount = channels.size,
                lastSyncedAt = System.currentTimeMillis(),
                isActive = true
            )
            val playlistId = playlistDao.insertPlaylist(playlist)
            channelDao.replacePlaylistChannels(
                playlistId = playlistId,
                channels = channels.map { it.toEntity(playlistId) }
            )

            if (!resolvedEpgUrl.isNullOrBlank()) {
                runCatching { syncEpgFromUrlInternal(resolvedEpgUrl) }
            }

            playlist.copy(id = playlistId)
        }
    }

    suspend fun addPlaylistFromRawText(
        name: String,
        rawM3uText: String,
        sourceLabel: String = "pasted://m3u",
        customEpgUrl: String? = null
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawM3uText.trim()
            val parsed = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                M3uParser.parseText("#EXTM3U\n#EXTINF:-1,${name.ifBlank { "Live Stream" }}\n$trimmed")
            } else {
                M3uParser.parseText(trimmed, fallbackName = name.ifBlank { "Live Channel" })
            }
            if (parsed.channels.isEmpty()) {
                throw IllegalStateException("No valid streams found in M3U content.")
            }
            val resolvedEpgUrl = customEpgUrl?.takeIf { it.isNotBlank() } ?: parsed.epgUrl
            val playlist = PlaylistEntity(
                name = name.ifBlank { "Custom M3U List" },
                sourceUrl = sourceLabel,
                epgUrl = resolvedEpgUrl,
                channelCount = parsed.channels.size,
                lastSyncedAt = System.currentTimeMillis(),
                isActive = true
            )
            val playlistId = playlistDao.insertPlaylist(playlist)
            channelDao.replacePlaylistChannels(
                playlistId = playlistId,
                channels = parsed.channels.map { it.toEntity(playlistId) }
            )
            if (!resolvedEpgUrl.isNullOrBlank()) {
                runCatching { syncEpgFromUrlInternal(resolvedEpgUrl) }
            }
            playlist.copy(id = playlistId)
        }
    }

    suspend fun addPlaylistFromDocumentUri(
        name: String,
        uri: Uri,
        customEpgUrl: String? = null
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader().readText()
            } ?: throw IOException("Unable to read selected file")
            addPlaylistFromRawText(
                name = name.ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "Local M3U" },
                rawM3uText = content,
                sourceLabel = "local://${uri.lastPathSegment ?: "file.m3u"}",
                customEpgUrl = customEpgUrl
            ).getOrThrow()
        }
    }

    suspend fun syncPlaylist(playlistId: Long): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = playlistDao.getPlaylistById(playlistId)
                ?: throw IllegalArgumentException("Playlist not found")
            if (!existing.sourceUrl.startsWith("http://") && !existing.sourceUrl.startsWith("https://")) {
                throw IllegalStateException("Local or pasted playlists cannot be auto-fetched from a URL")
            }
            val parsed = fetchAndParseM3u(existing.sourceUrl, existing.name)
            if (parsed.channels.isEmpty()) {
                throw IllegalStateException("Synced playlist returned 0 channels")
            }
            val resolvedEpg = existing.epgUrl ?: parsed.epgUrl
            channelDao.replacePlaylistChannels(
                playlistId = existing.id,
                channels = parsed.channels.map { it.toEntity(existing.id) }
            )
            playlistDao.updatePlaylist(
                existing.copy(
                    epgUrl = resolvedEpg,
                    channelCount = parsed.channels.size,
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            if (!resolvedEpg.isNullOrBlank()) {
                runCatching { syncEpgFromUrlInternal(resolvedEpg) }
            }
            parsed.channels.size
        }
    }

    suspend fun syncEpgFromUrl(epgUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            syncEpgFromUrlInternal(normalizeStreamOrPlaylistUrl(epgUrl))
        }
    }

    suspend fun loadPublicTestStreamsPlaylist(): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            // Public legal open-source HLS adaptive test streams + live clock test channels with EPG & catch-up demo schedule
            val publicChannels = listOf(
                ParsedM3uChannel(
                    name = "Mux Adaptive Live Demo",
                    streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    groupTitle = "Featured 4K/HD",
                    logoUrl = null,
                    tvgId = "mux.demo.hd",
                    tvgName = "Mux Adaptive Live Demo",
                    channelNumber = 1,
                    catchupType = "default",
                    catchupDays = 3,
                    catchupSource = null,
                    userAgent = null,
                    referrer = null
                ),
                ParsedM3uChannel(
                    name = "Unified Live Timecode",
                    streamUrl = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
                    groupTitle = "Cinema & Sci-Fi",
                    logoUrl = null,
                    tvgId = "unified.cinema.1",
                    tvgName = "Unified Live Timecode",
                    channelNumber = 2,
                    catchupType = "default",
                    catchupDays = 3,
                    catchupSource = null,
                    userAgent = null,
                    referrer = null
                ),
                ParsedM3uChannel(
                    name = "Apple Bipbop Multi-Audio",
                    streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
                    groupTitle = "Tech & Broadcast",
                    logoUrl = null,
                    tvgId = "apple.bipbop.1",
                    tvgName = "Apple Bipbop Multi-Audio",
                    channelNumber = 3,
                    catchupType = "shift",
                    catchupDays = 7,
                    catchupSource = null,
                    userAgent = null,
                    referrer = null
                ),
                ParsedM3uChannel(
                    name = "Google Angel One Multi-Track",
                    streamUrl = "https://storage.googleapis.com/shaka-demo-assets/angel-one-hls/hls.m3u8",
                    groupTitle = "Cinema & Sci-Fi",
                    logoUrl = null,
                    tvgId = "shaka.angel.1",
                    tvgName = "Google Angel One Multi-Track",
                    channelNumber = 4,
                    catchupType = null,
                    catchupDays = 0,
                    catchupSource = null,
                    userAgent = null,
                    referrer = null
                ),
                ParsedM3uChannel(
                    name = "Sintel Open Cinema HD",
                    streamUrl = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
                    groupTitle = "Animation & Family",
                    logoUrl = null,
                    tvgId = "sintel.family.1",
                    tvgName = "Sintel Open Cinema HD",
                    channelNumber = 5,
                    catchupType = "default",
                    catchupDays = 2,
                    catchupSource = null,
                    userAgent = null,
                    referrer = null
                )
            )
            val playlist = PlaylistEntity(
                name = "Public Legal HLS Test Pack",
                sourceUrl = "preset://public-hls-demo",
                epgUrl = null,
                channelCount = publicChannels.size,
                lastSyncedAt = System.currentTimeMillis(),
                isActive = true
            )
            val id = playlistDao.insertPlaylist(playlist)
            channelDao.replacePlaylistChannels(id, publicChannels.map { it.toEntity(id) })

            // Seed real time-aligned guide blocks for the public test channels so EPG & Catch-Up can be explored immediately
            val now = System.currentTimeMillis()
            val hour = 3_600_000L
            val roundedHour = (now / hour) * hour
            val sampleGuide = listOf(
                EpgProgramEntity(
                    channelTvgId = "mux.demo.hd",
                    title = "Previous Broadcast: Big Buck Bunny Replay",
                    description = "Catch-up archived adaptive stream session.",
                    category = "Animation",
                    startTimeMs = roundedHour - hour,
                    endTimeMs = roundedHour
                ),
                EpgProgramEntity(
                    channelTvgId = "mux.demo.hd",
                    title = "Live Adaptive ABR Showcase",
                    description = "Multi-bitrate HLS demonstration with instant resolution scaling.",
                    category = "Featured",
                    startTimeMs = roundedHour,
                    endTimeMs = roundedHour + hour
                ),
                EpgProgramEntity(
                    channelTvgId = "mux.demo.hd",
                    title = "Late Night Cinema Feed",
                    description = "Continuous HLS broadcast test programming.",
                    category = "Featured",
                    startTimeMs = roundedHour + hour,
                    endTimeMs = roundedHour + 2 * hour
                ),
                EpgProgramEntity(
                    channelTvgId = "unified.cinema.1",
                    title = "Sci-Fi Classics: Tears of Steel (Replay)",
                    description = "Available via Catch-Up TV replay.",
                    category = "Sci-Fi",
                    startTimeMs = roundedHour - hour,
                    endTimeMs = roundedHour
                ),
                EpgProgramEntity(
                    channelTvgId = "unified.cinema.1",
                    title = "Tears of Steel — Live Cinema Feed",
                    description = "Blender Foundation open-source sci-fi short in 1080p.",
                    category = "Movies",
                    startTimeMs = roundedHour,
                    endTimeMs = roundedHour + hour
                ),
                EpgProgramEntity(
                    channelTvgId = "apple.bipbop.1",
                    title = "Broadcast Timecode & Multi-Audio",
                    description = "fMP4 HLS reference broadcast with multiple audio & subtitle tracks.",
                    category = "Tech",
                    startTimeMs = roundedHour,
                    endTimeMs = roundedHour + hour
                ),
                EpgProgramEntity(
                    channelTvgId = "sintel.family.1",
                    title = "Sintel — Open Movie Showcase",
                    description = "High-definition open cinema stream.",
                    category = "Family",
                    startTimeMs = roundedHour,
                    endTimeMs = roundedHour + hour
                )
            )
            epgDao.insertPrograms(sampleGuide)
            playlist.copy(id = id)
        }
    }

    suspend fun togglePlaylistActive(playlistId: Long, isActive: Boolean) {
        playlistDao.setPlaylistActive(playlistId, isActive)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun toggleFavorite(channel: ChannelEntity) {
        channelDao.setFavorite(channel.id, !channel.isFavorite)
    }

    suspend fun markChannelWatched(channelId: Long) {
        channelDao.updateLastWatched(channelId, System.currentTimeMillis())
    }

    private fun fetchAndParseM3u(url: String, fallbackName: String): com.example.data.parser.ParsedM3uPlaylist {
        val lower = url.lowercase().substringBefore('?')
        val directExtensions = listOf(".ts", ".mp4", ".mkv", ".flv", ".webm", ".aac", ".mp3")
        if (directExtensions.any { lower.endsWith(it) }) {
            return com.example.data.parser.ParsedM3uPlaylist(
                epgUrl = null,
                channels = listOf(
                    ParsedM3uChannel(
                        name = fallbackName.ifBlank { "Live Stream" },
                        streamUrl = url,
                        groupTitle = "Direct Streams",
                        logoUrl = null,
                        tvgId = null,
                        tvgName = null,
                        channelNumber = 1,
                        catchupType = null,
                        catchupDays = 0,
                        catchupSource = null,
                        userAgent = null,
                        referrer = null
                    )
                )
            )
        }

        return okHttpClient.newCall(
            Request.Builder()
                .url(url)
                .header("User-Agent", "StreamFlow-IPTV/1.0 (Android)")
                .build()
        ).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Server returned HTTP ${response.code}")
            }
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (contentType.startsWith("video/") ||
                contentType.startsWith("audio/") ||
                contentType == "application/octet-stream"
            ) {
                return@use com.example.data.parser.ParsedM3uPlaylist(
                    epgUrl = null,
                    channels = listOf(
                        ParsedM3uChannel(
                            name = fallbackName.ifBlank { "Live Stream" },
                            streamUrl = url,
                            groupTitle = "Direct Streams",
                            logoUrl = null,
                            tvgId = null,
                            tvgName = null,
                            channelNumber = 1,
                            catchupType = null,
                            catchupDays = 0,
                            catchupSource = null,
                            userAgent = null,
                            referrer = null
                        )
                    )
                )
            }
            val body = response.body ?: throw IOException("Empty response body")
            M3uParser.parse(body.byteStream(), fallbackName = fallbackName, sourceUrl = url)
        }
    }

    private suspend fun syncEpgFromUrlInternal(url: String): Int {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "StreamFlow-IPTV/1.0 (Android)")
            .build()
        val programs = okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("EPG HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("Empty EPG response")
            val contentType = response.header("Content-Type").orEmpty()
            val isGzip = url.endsWith(".gz", ignoreCase = true) ||
                contentType.contains("gzip", ignoreCase = true)
            val stream = if (isGzip) GZIPInputStream(body.byteStream()) else body.byteStream()
            stream.use { XmltvParser.parse(it) }
        }
        epgDao.replaceAllPrograms(programs)
        return programs.size
    }

    private fun normalizeStreamOrPlaylistUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            "https://$trimmed"
        } else {
            trimmed
        }
    }

    private fun inferPlaylistName(url: String): String {
        val host = Uri.parse(url).host?.removePrefix("www.") ?: "IPTV Playlist"
        return host.replaceFirstChar { it.uppercase() }
    }
}
