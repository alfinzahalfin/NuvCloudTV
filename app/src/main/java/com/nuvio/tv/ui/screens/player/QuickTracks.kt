package com.nuvio.tv.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.Text

private data class TrackChoice(val name: String, val selected: Boolean, val event: PlayerEvent)

@Composable
internal fun QuickTracks(state: PlayerUiState, close: () -> Unit, choose: (PlayerEvent) -> Unit) {
    val id = LocalConfiguration.current.locales[0].language in setOf("id", "in")
    val audio = state.serverAudioTracks.ifEmpty { state.audioTracks }
    val subs = state.serverSubtitleTracks.ifEmpty { state.subtitleTracks }
    val audioIndex = state.serverAudioTracks.firstOrNull { it.isSelected }?.index ?: state.selectedAudioTrackIndex
    val subIndex = if (state.serverSubtitleTracks.isEmpty()) state.selectedSubtitleTrackIndex
        else subs.firstOrNull { it.isSelected }?.index ?: -1
    val advanced = if (id) "Pengaturan lainnya  ›" else "More settings  ›"
    val left = audio.map {
        TrackChoice(it.name, it.index == audioIndex, PlayerEvent.OnSelectAudioTrack(it.index))
    } + TrackChoice(advanced, false, PlayerEvent.OnShowAudioOverlay)
    val right = buildList {
        add(TrackChoice(if (id) "Nonaktif" else "Off", subIndex < 0 && state.selectedAddonSubtitle == null,
            PlayerEvent.OnDisableSubtitles))
        subs.forEach {
            add(TrackChoice(it.name, it.index == subIndex && state.selectedAddonSubtitle == null,
                PlayerEvent.OnSelectSubtitleTrack(it.index)))
        }
        add(TrackChoice(advanced, false, PlayerEvent.OnShowSubtitleOverlay))
        state.addonSubtitles.forEach {
            add(TrackChoice("${it.lang}   ·   ${it.addonName}", it == state.selectedAddonSubtitle,
                PlayerEvent.OnSelectAddonSubtitle(it)))
        }
    }
    Popup(alignment = Alignment.BottomCenter, onDismissRequest = close,
        properties = PopupProperties(focusable = true)) {
        val first = remember { FocusRequester() }
        val shape = RoundedCornerShape(22.dp)
        Row(Modifier.fillMaxWidth(.85f).fillMaxHeight(.4f).padding(bottom = 12.dp)
            .background(Color(0xED0D1624), shape).border(1.dp, Color(0x404F7099), shape)
            .padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            listOf(left, right).forEachIndexed { column, choices ->
                Column(Modifier.weight(1f)) {
                    Text(if (column == 0) "Audio" else "Subtitle", color = Color(0xFFAADDFB),
                        fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        itemsIndexed(choices) { index, item ->
                            var focus by remember { mutableStateOf(false) }
                            val target = if (column == 1 && index == 0) Modifier.focusRequester(first) else Modifier
                            Text((if (item.selected) "✓  " else "") + item.name, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, fontSize = 14.sp,
                                color = if (focus) Color.Black else if (item.selected) Color(0xFF8FE8FF) else Color.White,
                                modifier = target.fillMaxWidth().background(if (focus) Color.White else Color.Transparent,
                                    RoundedCornerShape(12.dp)).onFocusChanged { focus = it.isFocused }
                                    .clickable { choose(item.event) }.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
            }
        }
        LaunchedEffect(Unit) { withFrameNanos { }; runCatching { first.requestFocus() } }
    }
}
