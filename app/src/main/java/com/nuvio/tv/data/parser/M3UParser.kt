package com.nuvio.tv.data.parser

import com.nuvio.tv.domain.model.LiveChannel

/**
 * Parses an M3U / M3U8 playlist text into [LiveChannel]s.
 *
 * Supports the extended M3U format used by iptv-org and most desktop players:
 *
 * ```
 * #EXTM3U
 * #EXTINF:-1 tvg-id="ANTV.id" tvg-logo="https://..." group-title="General" http-referrer="https://...",ANTV (720p)
 * #EXTVLCOPT:http-referrer=https://...
 * http://stream.example/live.m3u8
 * ```
 *
 * The parser is intentionally tolerant: malformed lines, missing attributes,
 * blank lines and CRLF endings are handled without throwing, so a single bad
 * entry never drops the rest of the playlist.
 */
object M3UParser {

    private val attributeRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    /**
     * @param text the raw playlist text.
     * @param playlistId tagged onto every parsed channel for grouping in the UI.
     */
    fun parse(text: String, playlistId: String = ""): List<LiveChannel> {
        if (text.isBlank()) return emptyList()

        val lines = text.lines()
        val channels = mutableListOf<LiveChannel>()
        var index = 0

        while (index < lines.size) {
            val line = lines[index].trim()
            if (!line.startsWith("#EXTINF", ignoreCase = true)) {
                index++
                continue
            }

            val parsed = parseExtInfLine(line)
            val headersFromExtInf = parsed.headers

            // Walk forward collecting #EXTVLCOPT headers and the first URL line.
            val optHeaders = mutableMapOf<String, String>()
            var url: String? = null
            var scan = index + 1
            while (scan < lines.size) {
                val scanLine = lines[scan].trim()
                when {
                    scanLine.isEmpty() -> { /* skip blank lines between metadata and url */ }
                    scanLine.startsWith("#EXTINF", ignoreCase = true) -> {
                        // Another entry starts here, so the current one has no URL.
                        break
                    }
                    scanLine.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        // Format: #EXTVLCOPT:key=value  (e.g. http-referrer=https://site/)
                        val pair = scanLine.substringAfter(":")
                        val rawKey = pair.substringBefore("=").trim()
                        val value = pair.substringAfter("=", "").trim()
                        val headerKey = normalizeHeaderKey(rawKey)
                        if (headerKey != null && value.isNotEmpty()) {
                            optHeaders[headerKey] = value
                        }
                    }
                    scanLine.startsWith("#", ignoreCase = true) -> {
                        // Other directives (e.g. #EXTGRP) are ignored for now.
                    }
                    else -> {
                        url = scanLine
                        break
                    }
                }
                scan++
            }

            if (url.isNullOrBlank()) {
                index++
                continue
            }

            val mergedHeaders = (headersFromExtInf + optHeaders)
                .filterValues { it.isNotBlank() }

            channels.add(
                LiveChannel(
                    id = parsed.tvgId.ifBlank { "${parsed.name}-$url" },
                    name = parsed.name,
                    logo = parsed.tvgLogo?.takeIf { it.isNotBlank() },
                    group = parsed.groupTitle.ifBlank { "Other" },
                    url = url,
                    headers = mergedHeaders,
                    quality = extractQuality(parsed.name),
                    playlistId = playlistId
                )
            )
            index = scan + 1
        }

        return channels
    }

    private data class ExtInf(
        val tvgId: String,
        val name: String,
        val tvgLogo: String?,
        val groupTitle: String,
        val headers: Map<String, String>
    )

    private fun parseExtInfLine(line: String): ExtInf {
        // #EXTINF:-1 tvg-id="..." ... ,Channel Name (720p)
        val commaIndex = line.indexOf(',')
        val name = if (commaIndex >= 0 && commaIndex < line.length - 1) {
            line.substring(commaIndex + 1).trim()
        } else {
            "Unknown channel"
        }

        val attrPart = if (commaIndex >= 0) line.substring(0, commaIndex) else line
        val attrs = attributeRegex.findAll(attrPart).associate { match ->
            match.groupValues[1].lowercase() to match.groupValues[2]
        }

        val headers = buildMap {
            attrs["http-referrer"]?.let { put("Referer", it) }
            attrs["http-user-agent"]?.let { put("User-Agent", it) }
        }

        return ExtInf(
            tvgId = attrs["tvg-id"].orEmpty(),
            name = name,
            tvgLogo = attrs["tvg-logo"],
            groupTitle = attrs["group-title"].orEmpty(),
            headers = headers
        )
    }

    /**
     * Maps VLC-style attribute names to the HTTP header names the player expects.
     * Unknown keys return null and are dropped.
     */
    private fun normalizeHeaderKey(rawKey: String): String? = when (rawKey.lowercase()) {
        "http-referrer", "referrer" -> "Referer"
        "http-user-agent", "user-agent" -> "User-Agent"
        else -> null
    }

    /** Pulls a quality token like "1080p", "720p", "4K" out of the channel name, if present. */
    private fun extractQuality(name: String): String? {
        val match = Regex("""(?i)\b(4K|2160P|1080P|720P|480P|SD|HD|FHD|UHD)\b""").find(name)
        return match?.value?.uppercase()
    }
}
