package com.nuvio.tv.ui.screens.player

import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

internal fun resumeWithContext(ms: Long, seconds: Int): Long =
    if (ms <= 0 || seconds !in 1..30) ms.coerceAtLeast(0) else (ms - seconds * 1000L).coerceAtLeast(0)

internal data class ExtraCue(val start: Long, val end: Long, val text: String)

internal fun readSrt(text: String): List<ExtraCue> {
    val time = Regex("""(\d{1,2}):([0-5]\d):([0-5]\d)[,.](\d{3})""")
    fun millis(value: String): Long? {
        val m = time.matchEntire(value.trim())?.groupValues ?: return null
        return (m[1].toLong() * 3600 + m[2].toLong() * 60 + m[3].toLong()) * 1000 + m[4].toLong()
    }
    return text.replace("\r", "").splitToSequence("\n\n").mapNotNull { block ->
        val lines = block.lines()
        val index = lines.indexOfFirst { "-->" in it }
        if (index < 0) return@mapNotNull null
        val start = millis(lines[index].substringBefore("-->")) ?: return@mapNotNull null
        val end = millis(lines[index].substringAfter("-->")) ?: return@mapNotNull null
        val label = lines.drop(index + 1).joinToString("\n").trim().take(400)
        if (end > start && label.isNotBlank()) ExtraCue(start, end, label) else null
    }.take(20000).sortedBy { it.start }.toList()
}

internal fun viewingMonth(): String = SimpleDateFormat("yyyy-MM", Locale.ROOT).format(Date())

@Composable
internal fun BoxScope.ViewingTools(vm: PlayerViewModel, state: PlayerUiState, open: Boolean, theme: String, choose: (String) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val id = LocalConfiguration.current.locales[0].language in listOf("in", "id")
    val prefs = remember(vm) { context.getSharedPreferences("viewing_" + vm.controller.profileId, 0) }
    var deadline by remember(vm) { mutableLongStateOf(0L) }
    var remaining by remember { mutableLongStateOf(0L) }
    val playing by rememberUpdatedState(state.isPlaying && !state.isBuffering)
    LaunchedEffect(vm) {
        var seconds = 0L
        fun flush() {
            val month = viewingMonth()
            if (seconds > 0) prefs.edit().putLong(month, prefs.getLong(month, 0) + seconds).apply()
            seconds = 0
        }
        try {
            while (isActive) {
                delay(1000)
                if (playing && ++seconds >= 30L) flush()
                if (deadline > 0L) {
                    remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
                    if (remaining == 0L) {
                        deadline = 0L
                        vm.onEvent(PlayerEvent.OnSetPlaybackPaused(true))
                    }
                }
            }
        } finally { flush() }
    }
    val scope = rememberCoroutineScope()
    var cues by remember(state.title, state.currentStreamUrl) { mutableStateOf(emptyList<ExtraCue>()) }
    var error by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { input ->
                        val out = StringBuilder()
                        val buffer = CharArray(8192)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            require(out.length + n <= 1_000_000)
                            out.append(buffer, 0, n)
                        }
                        readSrt(out.toString())
                    }.orEmpty()
                } catch (_: Exception) { emptyList() }
            }
            error = parsed.isEmpty()
            if (!error) { cues = parsed; close() }
        }
    }
    if (cues.isNotEmpty() && !state.showControls) {
        val timeline by vm.playbackTimeline.collectAsState()
        val now = timeline.currentPosition
        val pos = cues.binarySearchBy(now) { it.start }.let { if (it >= 0) it else -it - 2 }
        cues.getOrNull(pos)?.takeIf { now < it.end }?.let { cue ->
            Text(cue.text, color = Color.White, fontSize = 21.sp, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 28.dp)
                    .background(Color(0xBF000000), RoundedCornerShape(6.dp)).padding(6.dp))
        }
    }
    if (!open) return
    Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().background(Color(0xFF111A2A), RoundedCornerShape(24.dp)).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { close(); vm.onEvent(PlayerEvent.OnShowAudioOverlay) }) { Text("Audio") }
                Button(onClick = { close(); vm.onEvent(PlayerEvent.OnShowSubtitleOverlay) }) { Text("Subtitle") }
            }
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(4.dp)) {
                listOf("Spotlight", "Cinema", "Glass", "Classic", "Lite").forEach { style ->
                    item { Button(onClick = { choose(style) }) { Text(if (style == theme) "✓ $style" else style) } }
                }
            }
            vm.controller.previousCloudSource?.let { previous ->
                Button(onClick = { close(); vm.onEvent(PlayerEvent.OnSourceStreamSelected(previous)) }) {
                    Text(if (id) "Sumber sebelumnya" else "Previous source")
                }
            }
            Text(if (id) "Jeda otomatis" else "Sleep timer", color = Color.White, fontSize = 20.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15, 30, 60, 0).forEach { minutes ->
                    Button(onClick = {
                        deadline = if (minutes == 0) 0 else SystemClock.elapsedRealtime() + minutes * 60000L
                        remaining = minutes * 60000L
                        close()
                    }) { Text(if (minutes == 0) "Off" else "$minutes min") }
                }
            }
            if (deadline > 0) Text("${(remaining + 59999) / 60000} min", color = Color.White)
            Button(onClick = {
                try { picker.launch(arrayOf("*/*")) } catch (_: android.content.ActivityNotFoundException) { error = true }
            }) { Text(if (id) "Subtitle kedua · SRT lokal" else "Second subtitle · Local SRT") }
            if (cues.isNotEmpty()) Button(onClick = { cues = emptyList(); close() }) { Text("SRT · Off") }
            if (error) Text(if (id) "SRT gagal dibuka" else "Cannot open SRT", color = Color.White)
            Text((if (id) "Bulan ini" else "This month") + " · " + prefs.getLong(viewingMonth(), 0) / 60 + " min",
                color = Color.LightGray)
        }
    }
}

@Composable
internal fun ConfirmLeave(cancel: () -> Unit, exit: () -> Unit) {
    val id = LocalConfiguration.current.locales[0].language in listOf("in", "id")
    Dialog(onDismissRequest = cancel) {
        Row(Modifier.background(Color(0xFF111A2A), RoundedCornerShape(20.dp)).padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = cancel) { Text(if (id) "Lanjutkan" else "Continue") }
            Button(onClick = exit) { Text(if (id) "Keluar" else "Exit") }
        }
    }
}
