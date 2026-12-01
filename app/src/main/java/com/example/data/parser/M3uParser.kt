package com.example.data.parser

import com.example.data.local.ChannelEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

data class ParsedM3uPlaylist(
    val epgUrl: String?,
    val channels: List<ParsedM3uChannel>
)

data class ParsedM3uChannel(
    val name: String,
    val streamUrl: String,
    val groupTitle: String,
    val logoUrl: String?,
    val tvgId: String?,
    val tvgName: String?,
    val channelNumber: Int,
    val catchupType: String?,
    val catchupDays: Int,
    val catchupSource: String?,
    val userAgent: String?,
    val referrer: String?
) {
    fun toEntity(playlistId: Long): ChannelEntity {
        return ChannelEntity(
            playlistId = playlistId,
            name = name,
            streamUrl = streamUrl,
            groupTitle = groupTitle.ifBlank { "General" },
            logoUrl = logoUrl?.takeIf { it.isNotBlank() },
            tvgId = tvgId?.takeIf { it.isNotBlank() },
            tvgName = tvgName?.takeIf { it.isNotBlank() },
            channelNumber = channelNumber,
            catchupType = catchupType?.takeIf { it.isNotBlank() },
            catchupDays = catchupDays,
            catchupSource = catchupSource?.takeIf { it.isNotBlank() },
            userAgent = userAgent?.takeIf { it.isNotBlank() },
            referrer = referrer?.takeIf { it.isNotBlank() }
        )
    }
}

object M3uParser {
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")

    fun parse(inputStream: InputStream, fallbackName: String = "Live Stream", sourceUrl: String? = null): ParsedM3uPlaylist {
        val reader = BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8))
        return parseReader(reader, fallbackName, sourceUrl)
    }

    fun parseText(content: String, fallbackName: String = "Live Stream", sourceUrl: String? = null): ParsedM3uPlaylist {
        return parseReader(content.reader().buffered(), fallbackName, sourceUrl)
    }

    private fun parseReader(
        reader: BufferedReader,
        fallbackName: String,
        sourceUrl: String?
    ): ParsedM3uPlaylist {
        var playlistEpgUrl: String? = null
        val channels = ArrayList<ParsedM3uChannel>()
        val seenStreamUrls = HashSet<String>()

        var isHlsMediaPlaylist = false
        var currentName: String? = null
        var currentGroup = "General"
        var currentLogo: String? = null
        var currentTvgId: String? = null
        var currentTvgName: String? = null
        var currentChNo: Int? = null
        var currentCatchup: String? = null
        var currentCatchupDays = 0
        var currentCatchupSource: String? = null
        var currentUserAgent: String? = null
        var currentReferrer: String? = null
        var autoNumber = 1

        reader.useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim().removePrefix("\uFEFF")
                if (line.isEmpty()) continue

                when {
                    line.startsWith("#EXTM3U", ignoreCase = true) -> {
                        val attrs = parseAttributes(line)
                        playlistEpgUrl = attrs["url-tvg"]
                            ?: attrs["x-tvg-url"]
                            ?: attrs["tvg-url"]
                    }

                    // If user pasted a direct HLS media/master m3u8 playlist URL instead of an IPTV channel list
                    line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) ||
                        line.startsWith("#EXT-X-TARGETDURATION", ignoreCase = true) -> {
                        isHlsMediaPlaylist = true
                        break
                    }

                    line.startsWith("#EXTINF:", ignoreCase = true) -> {
                        val commaIndex = findChannelTitleCommaIndex(line)
                        val metaPart = if (commaIndex != -1) line.substring(0, commaIndex) else line
                        val titlePart = if (commaIndex != -1) line.substring(commaIndex + 1).trim() else ""

                        val attrs = parseAttributes(metaPart)
                        currentTvgId = attrs["tvg-id"]
                        currentTvgName = attrs["tvg-name"]
                        currentLogo = attrs["tvg-logo"] ?: attrs["logo"]
                        currentGroup = attrs["group-title"]?.ifBlank { null } ?: currentGroup
                        currentChNo = attrs["tvg-chno"]?.toIntOrNull()
                        currentCatchup = attrs["catchup"]
                        currentCatchupDays = attrs["catchup-days"]?.toIntOrNull()
                            ?: attrs["timeshift"]?.toIntOrNull()
                            ?: 0
                        currentCatchupSource = attrs["catchup-source"]
                        currentName = titlePart.ifBlank { currentTvgName ?: "Channel $autoNumber" }
                    }

                    line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = line.substringAfter(":").trim()
                        if (grp.isNotBlank()) currentGroup = grp
                    }

                    line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        val opt = line.substringAfter(":").trim()
                        when {
                            opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                                currentUserAgent = opt.substringAfter("=").trim()
                            }
                            opt.startsWith("http-referrer=", ignoreCase = true) -> {
                                currentReferrer = opt.substringAfter("=").trim()
                            }
                        }
                    }

                    line.startsWith("#") -> {
                        // Ignore other directives
                    }

                    else -> {
                        if (isValidStreamLine(line)) {
                            val normalizedUrlKey = line.trim()
                            if (seenStreamUrls.add(normalizedUrlKey)) {
                                val resolvedNumber = currentChNo ?: autoNumber
                                channels.add(
                                    ParsedM3uChannel(
                                        name = currentName ?: "$fallbackName #$resolvedNumber",
                                        streamUrl = normalizedUrlKey,
                                        groupTitle = currentGroup.ifBlank { "General" },
                                        logoUrl = currentLogo,
                                        tvgId = currentTvgId,
                                        tvgName = currentTvgName,
                                        channelNumber = resolvedNumber,
                                        catchupType = currentCatchup,
                                        catchupDays = currentCatchupDays,
                                        catchupSource = currentCatchupSource,
                                        userAgent = currentUserAgent,
                                        referrer = currentReferrer
                                    )
                                )
                                autoNumber++
                            }
                            currentName = null
                            currentGroup = "General"
                            currentLogo = null
                            currentTvgId = null
                            currentTvgName = null
                            currentChNo = null
                            currentCatchup = null
                            currentCatchupDays = 0
                            currentCatchupSource = null
                            currentUserAgent = null
                            currentReferrer = null
                        }
                    }
                }
            }
        }

        if (isHlsMediaPlaylist && !sourceUrl.isNullOrBlank()) {
            channels.clear()
            channels.add(
                ParsedM3uChannel(
                    name = fallbackName.ifBlank { "Direct HLS Stream" },
                    streamUrl = sourceUrl,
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
        }

        return ParsedM3uPlaylist(
            epgUrl = playlistEpgUrl,
            channels = channels
        )
    }

    private fun parseAttributes(header: String): Map<String, String> {
        val result = HashMap<String, String>()
        for (match in attrRegex.findAll(header)) {
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            if (value.isNotEmpty()) {
                result[key] = value.trim()
            }
        }
        return result
    }

    private fun findChannelTitleCommaIndex(line: String): Int {
        var inDoubleQuotes = false
        var inSingleQuotes = false
        for (i in line.indices) {
            when (val ch = line[i]) {
                '"' -> if (!inSingleQuotes) inDoubleQuotes = !inDoubleQuotes
                '\'' -> if (!inDoubleQuotes) inSingleQuotes = !inSingleQuotes
                ',' -> if (!inDoubleQuotes && !inSingleQuotes) return i
            }
        }
        return -1
    }

    private fun isValidStreamLine(line: String): Boolean {
        val lower = line.lowercase()
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("udp://") ||
            lower.startsWith("rtp://")
    }
}
