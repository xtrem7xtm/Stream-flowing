package com.example.data.parser

import android.util.Xml
import com.example.data.local.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object XmltvParser {
    private val formatsWithTz = listOf(
        "yyyyMMddHHmmss Z",
        "yyyyMMddHHmmssZ",
        "yyyyMMddHHmm Z",
        "yyyyMMddHHmmZ"
    )
    private val formatsNoTz = listOf(
        "yyyyMMddHHmmss",
        "yyyyMMddHHmm"
    )

    fun parse(inputStream: InputStream, maxPrograms: Int = 25_000): List<EpgProgramEntity> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(inputStream, null)
        }

        val programs = ArrayList<EpgProgramEntity>(1024)
        var eventType = parser.eventType

        var inProgramme = false
        var currentChannelId = ""
        var currentStartMs = 0L
        var currentEndMs = 0L
        var currentTitle: String? = null
        var currentDesc: String? = null
        var currentCategory: String? = null

        val nowMs = System.currentTimeMillis()
        // Retain up to 7 days back for catch-up TV & 4 days forward
        val minKeepMs = nowMs - 7L * 24 * 60 * 60 * 1000
        val maxKeepMs = nowMs + 4L * 24 * 60 * 60 * 1000

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name?.lowercase(Locale.US)) {
                        "programme" -> {
                            inProgramme = true
                            currentChannelId = parser.getAttributeValue(null, "channel")?.trim().orEmpty()
                            currentStartMs = parseXmltvTime(parser.getAttributeValue(null, "start"))
                            currentEndMs = parseXmltvTime(parser.getAttributeValue(null, "stop"))
                            currentTitle = null
                            currentDesc = null
                            currentCategory = null
                        }
                        "title" -> if (inProgramme && currentTitle == null) {
                            currentTitle = readTagText(parser)
                        }
                        "desc" -> if (inProgramme && currentDesc == null) {
                            currentDesc = readTagText(parser)
                        }
                        "category" -> if (inProgramme && currentCategory == null) {
                            currentCategory = readTagText(parser)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("programme", ignoreCase = true) && inProgramme) {
                        inProgramme = false
                        if (currentChannelId.isNotEmpty() &&
                            !currentTitle.isNullOrBlank() &&
                            currentStartMs > 0L &&
                            currentEndMs >= currentStartMs &&
                            currentEndMs >= minKeepMs &&
                            currentStartMs <= maxKeepMs
                        ) {
                            programs.add(
                                EpgProgramEntity(
                                    channelTvgId = currentChannelId,
                                    title = currentTitle!!.trim(),
                                    description = currentDesc?.trim()?.takeIf { it.isNotEmpty() },
                                    category = currentCategory?.trim()?.takeIf { it.isNotEmpty() },
                                    startTimeMs = currentStartMs,
                                    endTimeMs = currentEndMs
                                )
                            )
                            if (programs.size >= maxPrograms) {
                                return programs
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return programs
    }

    private fun readTagText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.TEXT -> sb.append(parser.text)
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return sb.toString()
    }

    fun parseXmltvTime(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val trimmed = raw.trim()
        for (pattern in formatsWithTz) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.parse(trimmed)?.let { return it.time }
            } catch (_: Exception) {
            }
        }
        val dateOnly = trimmed.substringBefore(" ")
        for (pattern in formatsNoTz) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(dateOnly)?.let { return it.time }
            } catch (_: Exception) {
            }
        }
        return 0L
    }
}
