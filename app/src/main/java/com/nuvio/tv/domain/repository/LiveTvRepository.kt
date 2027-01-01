package com.nuvio.tv.domain.repository

import com.nuvio.tv.domain.model.LiveChannel
import com.nuvio.tv.domain.model.LivePlaylist
import kotlinx.coroutines.flow.Flow

data class LiveChannelState(
    val channels: List<LiveChannel>,
    val hasPlaylists: Boolean,
    val isLoading: Boolean
)

/**
 * Provides Live TV channels aggregated from the user's enabled M3U playlists.
 *
 * Playlists are stored per-profile (see [LiveTvPlaylistDataStore]); this
 * repository fetches each enabled playlist, parses it and exposes the merged
 * channel list grouped by [LiveChannel.group]. Failures of a single playlist
 * never block the others, matching the agent.md rule that a failing source
 * must not cancel results from other sources.
 */
interface LiveTvRepository {
    val playlists: Flow<List<LivePlaylist>>
    val channels: Flow<LiveChannelState>
    val liveTvEnabled: Flow<Boolean>

    suspend fun setLiveTvEnabled(enabled: Boolean)
    suspend fun addPlaylist(name: String, url: String, source: com.nuvio.tv.domain.model.LivePlaylistSource)
    suspend fun removePlaylist(id: String)
    suspend fun togglePlaylist(id: String, enabled: Boolean)
    suspend fun refreshChannels()
}
