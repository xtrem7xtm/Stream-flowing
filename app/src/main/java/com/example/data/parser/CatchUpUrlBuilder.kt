package com.example.data.parser

import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CatchUpUrlBuilder {
    fun buildCatchUpUrl(channel: ChannelEntity, program: EpgProgramEntity): String {
        val startSec = program.startTimeMs / 1000L
        val endSec = program.endTimeMs / 1000L
        val durationSec = ((program.endTimeMs - program.startTimeMs) / 1000L).coerceAtLeast(60L)
        val utcNowSec = System.currentTimeMillis() / 1000L

        val template = channel.catchupSource
        val type = channel.catchupType?.lowercase(Locale.US).orEmpty()

        if (!template.isNullOrBlank()) {
            val formatted = replacePlaceholders(template, startSec, endSec, durationSec, utcNowSec)
            return if (type == "append") {
                val separator = if (channel.streamUrl.contains("?")) "&" else "?"
                val cleanFragment = formatted.removePrefix("?").removePrefix("&")
                "${channel.streamUrl}$separator$cleanFragment"
            } else if (formatted.startsWith("http://") || formatted.startsWith("https://")) {
                formatted
            } else {
                val separator = if (channel.streamUrl.contains("?")) "&" else "?"
                "${channel.streamUrl}$separator${formatted.removePrefix("?")}"
            }
        }

        // Standard IPTV timeshift / flussonic / xc query fallback
        val separator = if (channel.streamUrl.contains("?")) "&" else "?"
        return when (type) {
            "flussonic", "flussonic-hls", "fs" ->
                "${channel.streamUrl}${separator}utc=$startSec&lutc=$utcNowSec"
            "shift", "default" ->
                "${channel.streamUrl}${separator}utc=$startSec&lutc=$utcNowSec&duration=$durationSec"
            else ->
                "${channel.streamUrl}${separator}utc=$startSec&end=$endSec"
        }
    }

    private fun replacePlaceholders(
        template: String,
        startSec: Long,
        endSec: Long,
        durationSec: Long,
        utcNowSec: Long
    ): String {
        val startDate = Date(startSec * 1000L)
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val yearFmt = SimpleDateFormat("yyyy", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val monthFmt = SimpleDateFormat("MM", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val dayFmt = SimpleDateFormat("dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val hourFmt = SimpleDateFormat("HH", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val minFmt = SimpleDateFormat("mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

        return template
            .replace("\${start}", startSec.toString())
            .replace("{start}", startSec.toString())
            .replace("\${end}", endSec.toString())
            .replace("{end}", endSec.toString())
            .replace("\${timestamp}", startSec.toString())
            .replace("{utc}", startSec.toString())
            .replace("\${utc}", startSec.toString())
            .replace("{utcend}", endSec.toString())
            .replace("\${utcend}", endSec.toString())
            .replace("{lutc}", utcNowSec.toString())
            .replace("\${lutc}", utcNowSec.toString())
            .replace("\${duration}", durationSec.toString())
            .replace("{duration}", durationSec.toString())
            .replace("\${offset}", (utcNowSec - startSec).coerceAtLeast(0L).toString())
            .replace("{Y}", yearFmt.format(startDate))
            .replace("{m}", monthFmt.format(startDate))
            .replace("{d}", dayFmt.format(startDate))
            .replace("{H}", hourFmt.format(startDate))
            .replace("{M}", minFmt.format(startDate))
            .replace("{start_iso}", isoFormatter.format(startDate))
    }
}
