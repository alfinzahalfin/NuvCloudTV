package com.nuvio.tv.data.repository

import com.nuvio.tv.data.local.LiveTvPlaylistDataStore
import com.nuvio.tv.data.parser.M3UParser
import com.nuvio.tv.domain.model.LiveChannel
import com.nuvio.tv.domain.model.LivePlaylist
import com.nuvio.tv.domain.model.LivePlaylistSource
import com.nuvio.tv.domain.repository.LiveChannelState
import com.nuvio.tv.domain.repository.LiveTvRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class LiveTvRepositoryImpl @Inject constructor(
    private val store: LiveTvPlaylistDataStore,
    @Named("addonPermissive") private val httpClient: OkHttpClient
) : LiveTvRepository {

    /**
     * Cached channel list keyed by playlist id, so switching profiles or
     * toggling a playlist does not refetch every URL. Cleared on [refreshChannels].
     */
    private val channelCache = MutableStateFlow<Map<String, List<LiveChannel>>>(emptyMap())
    private val playlistDispatcher = Dispatchers.IO.limitedParallelism(3)
    private val refreshTrigger = MutableStateFlow(0L)

    override val playlists: Flow<List<LivePlaylist>> = store.playlists

    override val liveTvEnabled: Flow<Boolean> = store.liveTvEnabled

    /**
     * Aggregates channels from every enabled playlist. When the playlist list
     * changes or [refreshChannels] is called, [flatMapLatest] cancels any
     * in-flight fetch and starts fresh. Each playlist is fetched concurrently
     * inside a [supervisorScope] so a failing playlist is skipped without
     * dropping the others, matching the agent.md rule that a failing source
     * must not cancel results from other sources.
     */
    override val channels: Flow<LiveChannelState> = combine(
        store.playlists,
        refreshTrigger
    ) { playlistList, _ -> playlistList }
        .flatMapLatest { playlistList ->
            flow {
                val enabled = playlistList.filter { it.enabled }
                val keepIds = enabled.map { it.id }.toSet()
                val cache = channelCache.value.filterKeys { it in keepIds }
                val missing = enabled.filter { it.id !in cache }
                val hasPlaylists = playlistList.isNotEmpty()
                val updated = if (missing.isEmpty()) {
                    cache
                } else {
                    emit(LiveChannelState(cache.values.flatten(), hasPlaylists, isLoading = true))
                    cache + fetchPlaylistsConcurrently(missing).filterValues { it.isNotEmpty() }
                }
                channelCache.value = updated
                emit(LiveChannelState(updated.values.flatten(), hasPlaylists, isLoading = false))
            }
        }
        .flowOn(Dispatchers.IO)

    override suspend fun setLiveTvEnabled(enabled: Boolean) = store.setLiveTvEnabled(enabled)

    override suspend fun addPlaylist(name: String, url: String, source: LivePlaylistSource) {
        val playlist = LivePlaylist(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            url = url.trim(),
            enabled = true,
            source = source
        )
        store.addPlaylist(playlist)
    }

    override suspend fun removePlaylist(id: String) {
        store.removePlaylist(id)
        channelCache.value = channelCache.value.toMutableMap().apply { remove(id) }
    }

    override suspend fun togglePlaylist(id: String, enabled: Boolean) {
        store.togglePlaylist(id, enabled)
    }

    override suspend fun refreshChannels() {
        channelCache.value = emptyMap()
        refreshTrigger.value = refreshTrigger.value + 1
    }

    private suspend fun fetchPlaylistsConcurrently(
        playlists: List<LivePlaylist>
    ): Map<String, List<LiveChannel>> = supervisorScope {
        playlists.map { playlist ->
            async(playlistDispatcher) {
                playlist.id to fetchPlaylist(playlist)
            }
        }.awaitAll().toMap()
    }

    private fun fetchPlaylist(playlist: LivePlaylist): List<LiveChannel> {
        return try {
            val request = Request.Builder()
                .url(playlist.url)
                .header("User-Agent", "NuvCloudTV")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                M3UParser.parse(body, playlist.id)
            }
        } catch (_: Exception) {
            // A single broken playlist must not cancel the others.
            emptyList()
        }
    }
}
