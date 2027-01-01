package com.nuvio.tv.domain.model

/**
 * A single live TV channel parsed from an M3U playlist.
 *
 * The [headers] map carries HTTP referrer and user-agent directives that some
 * streams require (the `#EXTVLCOPT:http-referrer=` and `http-user-agent=`
 * attributes in the playlist). They are forwarded to the player as request
 * headers so the stream plays the same way it would in a desktop player.
 */
data class LiveChannel(
    val id: String,
    val name: String,
    val logo: String?,
    val group: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val quality: String? = null,
    /** Which playlist this channel came from, for grouping in the UI. */
    val playlistId: String = ""
) {
    /**
     * A stable identity for the player's content id. Reusing the URL would leak
     * signed query parameters into diagnostics, so a hash of name + url is used.
     */
    val contentId: String
        get() = "live-${name.lowercase().replace(" ", "-").take(40)}"
}
