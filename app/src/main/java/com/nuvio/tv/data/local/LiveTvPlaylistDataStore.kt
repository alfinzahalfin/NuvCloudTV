package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.domain.model.LivePlaylist
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores the user's saved Live TV playlists per profile, mirroring the
 * [PluginDataStore] pattern. Each profile keeps its own M3U URLs so a kids
 * profile, for instance, does not inherit an adult's channels.
 */
@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class LiveTvPlaylistDataStore @Inject constructor(
    private val moshi: Moshi,
    private val factory: ProfileDataStoreFactory,
    private val profileManager: ProfileManager
) {
    companion object {
        internal const val FEATURE = "live_tv_playlists"
    }

    private val playlistListType = Types.newParameterizedType(
        List::class.java,
        LivePlaylist::class.java
    )
    private val playlistAdapter get() = moshi.adapter<List<LivePlaylist>>(playlistListType)
    private val playlistsKey = stringPreferencesKey("playlists")
    private val liveTvEnabledKey = booleanPreferencesKey("live_tv_enabled")

    private fun store() = factory.get(profileManager.activeProfileId.value, FEATURE)

    private val profilePlaylists: Flow<List<LivePlaylist>> = profileManager.activeProfileId
        .distinctUntilChanged()
        .flatMapLatest { pid ->
            factory.get(pid, FEATURE).data.map { prefs ->
                prefs[playlistsKey]?.let { json ->
                    try {
                        playlistAdapter.fromJson(json).orEmpty()
                    } catch (_: Exception) {
                        emptyList()
                    }
                } ?: emptyList()
            }
        }

    val playlists: Flow<List<LivePlaylist>> = profilePlaylists

    val liveTvEnabled: Flow<Boolean> = profileManager.activeProfileId
        .distinctUntilChanged()
        .flatMapLatest { pid ->
            factory.get(pid, FEATURE).data.map { p ->
                p[liveTvEnabledKey] ?: true
            }
        }

    suspend fun setLiveTvEnabled(enabled: Boolean) {
        store().edit { prefs ->
            prefs[liveTvEnabledKey] = enabled
        }
    }

    suspend fun addPlaylist(playlist: LivePlaylist) {
        val current = playlists.first().toMutableList()
        current.removeAll { it.id == playlist.id }
        current.add(playlist)
        savePlaylists(current)
    }

    suspend fun removePlaylist(id: String) {
        val current = playlists.first().toMutableList()
        current.removeAll { it.id == id }
        savePlaylists(current)
    }

    suspend fun updatePlaylist(playlist: LivePlaylist) {
        val current = playlists.first().toMutableList()
        val index = current.indexOfFirst { it.id == playlist.id }
        if (index >= 0) {
            current[index] = playlist
            savePlaylists(current)
        }
    }

    suspend fun togglePlaylist(id: String, enabled: Boolean) {
        val current = playlists.first().toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index >= 0) {
            current[index] = current[index].copy(enabled = enabled)
            savePlaylists(current)
        }
    }

    private suspend fun savePlaylists(playlists: List<LivePlaylist>) {
        val json = playlistAdapter.toJson(playlists)
        store().edit { prefs ->
            prefs[playlistsKey] = json
        }
    }
}
