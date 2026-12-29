package com.nuvio.tv.ui.screens.search

import android.content.SharedPreferences
import androidx.compose.runtime.*
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.SearchResponse
import com.nuvio.tv.core.runtime.DeviceMemoryProfile
import com.nuvio.tv.domain.model.ScraperInfo
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal fun orderedSources(list: List<ScraperInfo>, prefs: SharedPreferences, preferId: Boolean): List<ScraperInfo> {
    val pinned = prefs.getStringSet("pins", emptySet()).orEmpty()
    return list.sortedWith(compareByDescending<ScraperInfo> { it.id in pinned }
        .thenByDescending { prefs.getInt("score_${it.id}", 65) }
        .thenByDescending { preferId && it.contentLanguage.any { code -> code.lowercase() in setOf("id","in","ind","indonesian") } })
}

internal fun providerScore(previous: Int, success: Boolean, millis: Long): Int {
    val sample = if (success) 100 - (millis.coerceIn(0, 12000) / 240).toInt() else 0
    return (previous * 2 + sample) / 3
}

internal fun SharedPreferences.recordHealth(key: String, ok: Boolean, start: Long) {
    val elapsed = (android.os.SystemClock.elapsedRealtime() - start).coerceAtLeast(0)
    if (ok) edit().putLong("success:$key", System.currentTimeMillis()).apply()
    edit().putInt("last_$key", if (ok) 1 else -1).putLong("latency_$key", elapsed)
        .putInt("score_$key", providerScore(getInt("score_$key", 65), ok, elapsed)).apply()
}

internal fun SharedPreferences.health(key: String): String = when (getInt("last_$key", 0)) {
    1 -> getLong("latency_$key", -1).let { ms ->
        if (ms < 0) "✓" else (if (ms > 4000) "◷ " else "✓ ") + "$ms ms"
    }
    -1 -> "!"
    else -> "–"
}

internal data class Match(val api: MainAPI, val hit: SearchResponse)
internal fun groupMatches(lists: List<List<Match>>): List<List<Match>> {
    val groups = linkedMapOf<Triple<String, Any?, Int?>, MutableList<Match>>()
    val space = Regex("""\s+""")
    for (i in 0 until (lists.maxOfOrNull { it.size } ?: 0)) {
        for (list in lists) {
            val result = list.getOrNull(i) ?: continue
            val hit = result.hit
            val key = Triple(hit.name.trim().lowercase().replace(space, " "), hit.type, when (hit) {
                is com.lagradost.cloudstream3.MovieSearchResponse -> hit.year
                is com.lagradost.cloudstream3.TvSeriesSearchResponse -> hit.year
                is com.lagradost.cloudstream3.AnimeSearchResponse -> hit.year
                else -> null
            })
            val group = groups.getOrPut(key) { mutableListOf() }
            if (group.none { it.api === result.api && it.hit.url == hit.url }) group.add(result)
        }
    }
    return groups.values.toList()
}

@Composable
internal fun CloudMix(model: CloudBrowserModel, prefs: SharedPreferences, sources: List<ScraperInfo>,
    query: String, id: Boolean, close: () -> Unit, onPlay: (String) -> Unit) {
    var chosen by remember { mutableStateOf<Match?>(null) }
    var alternatives by remember { mutableStateOf<List<Match>?>(null) }
    var results by remember { mutableStateOf<List<List<Match>>?>(null) }
    var done by remember { mutableIntStateOf(0) }
    var failed by remember { mutableIntStateOf(0) }
    val pins = prefs.getStringSet("pins", emptySet()).orEmpty()
    val selected = sources.filter { it.id in pins }.take(if (DeviceMemoryProfile.isLowRam) 3 else 8)
    LaunchedEffect(selected, query) {
        val limit = if (DeviceMemoryProfile.isLowRam) 1 else 3
        val gate = Semaphore(limit)
        val pages = mutableListOf<List<Match>>()
        results = null
        val loadGate = Semaphore(1)
        done = 0
        failed = 0
        selected.map { item -> async {
            gate.withPermit {
                val started = android.os.SystemClock.elapsedRealtime()
                // Provider registration mutates the shared CloudStream registry.
                val apis = loadGate.withPermit {
                    providerCall {
                        model.loader.ensureExtractorsLoaded(listOf(item.id))
                        model.loader.loadExtension(item.id)
                    }.orEmpty()
                }
                var ok = false
                var responded = false
                for (api in apis) {
                    val page = providerCall { withTimeoutOrNull(16000) { browseCloud(api, query, 0, 1) } }
                    if (page != null) responded = true
                    if (page != null && page.hits.isNotEmpty()) {
                        ok = true
                        pages.add(page.hits.take(40).map { Match(api, it) })
                    }
                }
                if (ok || !responded || query.isBlank()) prefs.recordHealth(item.id, ok, started)
                if (!responded) failed++
                done++
                if (done == selected.size) results = groupMatches(pages)
            }
        } }.awaitAll()
    }
    val detail = chosen
    val options = alternatives
    val groups = results
    when {
        detail != null -> CloudDetails(detail.hit, detail.api, model.runner, id, { chosen = null }) {
            close()
            onPlay(it)
        }
        options != null -> CloudList(options.first().hit.name, { alternatives = null },
            options.map { it.api.name + "  ·  " + it.hit.name }) { chosen = options[it] }
        selected.isEmpty() -> CloudList("CloudStream", close,
            listOf(if (id) "Tandai ★ Favorit di menu Plugin" else "Mark ★ Favorites in Plugins")) { close() }
        groups == null -> CloudList("CloudStream  ·  $done / ${selected.size}", close,
            listOf(if (id) "Batalkan" else "Cancel")) { close() }
        groups.isEmpty() -> CloudList("CloudStream  ·  $failed !", close,
            listOf(if (id) "Tidak ada hasil. Ganti provider." else "No matches. Switch provider.")) { close() }
        else -> CloudList("★  ${groups.size}   ·   $failed !", close,
            groups.map { it.first().hit.name + "  ·  " + it.joinToString(" / ") { match -> match.api.name } }) {
            val group = groups[it]
            if (group.size == 1) chosen = group.first() else alternatives = group
        }
    }
}
