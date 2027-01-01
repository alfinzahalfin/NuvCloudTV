@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Public
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.LivePlaylist
import com.nuvio.tv.domain.model.LivePlaylistSource
import com.nuvio.tv.domain.repository.LiveTvRepository
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LiveTvSettingsViewModel @Inject constructor(
    private val repository: LiveTvRepository
) : ViewModel() {

    data class UiState(
        val playlists: List<LivePlaylist> = emptyList(),
        val liveTvEnabled: Boolean = true
    )

    val uiState: StateFlow<UiState> = combine(
        repository.playlists,
        repository.liveTvEnabled
    ) { playlists, enabled ->
        UiState(playlists = playlists, liveTvEnabled = enabled)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState())

    fun addCustomPlaylist(name: String, url: String) {
        if (name.isBlank() || url.isBlank()) return
        viewModelScope.launch {
            repository.addPlaylist(name, url, LivePlaylistSource.CUSTOM)
        }
    }

    fun addIptvOrgCountry(countryCode: String) {
        val code = countryCode.trim().lowercase()
        if (code.isBlank()) return
        val url = "https://iptv-org.github.io/iptv/countries/$code.m3u"
        viewModelScope.launch {
            repository.addPlaylist("iptv-org: $code", url, LivePlaylistSource.IPTV_ORG)
        }
    }

    fun removePlaylist(id: String) {
        viewModelScope.launch { repository.removePlaylist(id) }
    }

    fun togglePlaylist(id: String, enabled: Boolean) {
        viewModelScope.launch { repository.togglePlaylist(id, enabled) }
    }

    fun setLiveTvEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setLiveTvEnabled(enabled) }
    }

    fun refresh() {
        viewModelScope.launch { repository.refreshChannels() }
    }
}

@Composable
fun LiveTvSettingsContent(
    viewModel: LiveTvSettingsViewModel = hiltViewModel(),
    initialFocusRequester: FocusRequester? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ownFocusRequester = remember { FocusRequester() }
    val focusRequester = initialFocusRequester ?: ownFocusRequester

    var showAddUrlDialog by remember { mutableStateOf(false) }
    var showAddCountryDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
    ) {
        item {
            SettingsSectionLabel(
                text = stringResource(R.string.live_tv_playlists),
                description = stringResource(R.string.settings_live_tv_subtitle)
            )
        }

        item {
            SettingsToggleRow(
                title = stringResource(R.string.live_tv_enable_live_tv),
                subtitle = null,
                checked = state.liveTvEnabled,
                onToggle = { viewModel.setLiveTvEnabled(!state.liveTvEnabled) },
                modifier = Modifier.focusRequester(focusRequester)
            )
        }

        item {
            SettingsActionRow(
                title = stringResource(R.string.live_tv_add_playlist_url),
                subtitle = null,
                value = "",
                onClick = { showAddUrlDialog = true },
                leadingIcon = Icons.Default.Add
            )
        }

        item {
            SettingsActionRow(
                title = stringResource(R.string.live_tv_free_channels),
                subtitle = stringResource(R.string.live_tv_free_channels_desc),
                value = "",
                onClick = { showAddCountryDialog = true },
                leadingIcon = Icons.Default.Public
            )
        }

        if (state.playlists.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.live_tv_no_playlists),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NuvioTheme.colors.TextTertiary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }
        } else {
            items(state.playlists, key = { it.id }) { playlist ->
                PlaylistRow(
                    playlist = playlist,
                    onToggle = { viewModel.togglePlaylist(playlist.id, it) },
                    onRemove = { viewModel.removePlaylist(playlist.id) }
                )
            }
        }
    }

    if (showAddUrlDialog) {
        AddPlaylistUrlDialog(
            onAdd = { name, url ->
                viewModel.addCustomPlaylist(name, url)
                showAddUrlDialog = false
            },
            onDismiss = { showAddUrlDialog = false }
        )
    }

    if (showAddCountryDialog) {
        AddCountryDialog(
            onAdd = { code ->
                viewModel.addIptvOrgCountry(code)
                showAddCountryDialog = false
            },
            onDismiss = { showAddCountryDialog = false }
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: LivePlaylist,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyLarge,
                color = NuvioTheme.colors.TextPrimary,
                maxLines = 1
            )
            Text(
                text = playlist.url,
                style = MaterialTheme.typography.bodySmall,
                color = NuvioTheme.colors.TextTertiary,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(12.dp))
        Button(
            onClick = { onToggle(!playlist.enabled) },
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
        ) {
            Text(
                text = if (playlist.enabled) "ON" else "OFF",
                style = MaterialTheme.typography.labelSmall
            )
        }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onRemove,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = stringResource(R.string.live_tv_remove)
            )
        }
    }
}

@Composable
private fun AddPlaylistUrlDialog(
    onAdd: (name: String, url: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.live_tv_add_playlist_url)
    ) {
        LabeledTextField(
            label = stringResource(R.string.live_tv_playlist_name),
            value = name,
            onValueChange = { name = it }
        )
        LabeledTextField(
            label = stringResource(R.string.live_tv_playlist_url),
            value = url,
            onValueChange = { url = it }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.live_tv_cancel))
            }
            Button(
                onClick = { onAdd(name, url) },
                enabled = name.isNotBlank() && url.isNotBlank()
            ) {
                Text(stringResource(R.string.live_tv_add))
            }
        }
    }
}

@Composable
private fun AddCountryDialog(
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }

    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.live_tv_free_channels),
        subtitle = stringResource(R.string.live_tv_free_channels_desc)
    ) {
        LabeledTextField(
            label = stringResource(R.string.live_tv_country_hint),
            value = code,
            onValueChange = { code = it }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.live_tv_cancel))
            }
            Button(
                onClick = { onAdd(code) },
                enabled = code.isNotBlank()
            ) {
                Text(stringResource(R.string.live_tv_add_country))
            }
        }
    }
}

@Composable
private fun LabeledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NuvioTheme.colors.TextSecondary
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = NuvioTheme.colors.TextPrimary,
                fontSize = 15.sp
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(NuvioTheme.palette.field)
                .padding(horizontal = 12.dp)
        )
    }
}
