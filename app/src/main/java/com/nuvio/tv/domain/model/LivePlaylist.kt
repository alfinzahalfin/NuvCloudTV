package com.nuvio.tv.domain.model

/**
 * A user-added M3U playlist that feeds the Live TV channel list.
 *
 * Playlists are stored per-profile so each viewer keeps their own channels,
 * mirroring the plugin and collections stores. The [source] flag distinguishes
 * a custom URL entered by the viewer from a built-in iptv-org country playlist
 * offered by the app, so the UI can show the latter with its country name and
 * keep it from being deleted by accident.
 */
data class LivePlaylist(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val source: LivePlaylistSource = LivePlaylistSource.CUSTOM
)

enum class LivePlaylistSource {
    /** A URL the viewer pasted themselves. */
    CUSTOM,

    /** A free iptv-org playlist selected by country code. */
    IPTV_ORG
}
