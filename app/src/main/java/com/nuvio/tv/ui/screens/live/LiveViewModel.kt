package com.nuvio.tv.ui.screens.live

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.domain.model.LiveChannel
import com.nuvio.tv.domain.repository.LiveTvRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class LiveTvUiState(
    val groups: List<LiveChannelGroup> = emptyList(),
    val hasPlaylists: Boolean = false,
    val isLoading: Boolean = false,
    val searchQuery: String = ""
)

@Immutable
data class LiveChannelGroup(
    val title: String,
    val channels: List<LiveChannel>
)

@HiltViewModel
class LiveViewModel @Inject constructor(
    private val repository: LiveTvRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val refreshTick = MutableStateFlow(0L)

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun refresh() {
        viewModelScope.launch {
            repository.refreshChannels()
            refreshTick.value += 1
        }
    }

    val uiState: StateFlow<LiveTvUiState> = combine(
        repository.channels,
        repository.playlists,
        searchQuery,
        refreshTick
    ) { channels, playlists, query, _ ->
        val filtered = if (query.isBlank()) {
            channels
        } else {
            channels.filter { it.name.contains(query, ignoreCase = true) }
        }
        val groups = filtered
            .groupBy { it.group }
            .toSortedMap()
            .map { (title, list) ->
                LiveChannelGroup(
                    title = title,
                    channels = list.sortedBy { it.name.lowercase() }
                )
            }
            .filter { it.channels.isNotEmpty() }
        LiveTvUiState(
            groups = groups,
            hasPlaylists = playlists.isNotEmpty(),
            isLoading = channels.isEmpty() && playlists.any { it.enabled },
            searchQuery = query
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LiveTvUiState()
    )
}
