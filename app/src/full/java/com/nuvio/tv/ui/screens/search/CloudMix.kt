package com.nuvio.tv.ui.screens.search

import android.content.SharedPreferences
import androidx.compose.runtime.*
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.SearchResponse
import androidx.compose.ui.platform.LocalContext
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.TvType
import com.nuvio.tv.core.runtime.TvPerformance
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.toStream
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

internal data class Match(val api: MainAPI, val hit: SearchResponse, val extension: String = "")

// Keep the same title/type/year convention as cloudTitleKey. Unknown dates must
// never join two providers automatically (remakes, live channels, specials).
private val spaces = Regex("""\s+""")
private data class ContentKey(val name: String, val type: TvType?, val year: Int?, val local: Pair<MainAPI, String>?)
private fun Match.identity(): ContentKey {
    val name = hit.name.trim().lowercase().replace(spaces, " ")
    val year = hit.releaseYear()?.takeIf { it in 1800..2999 }
    val local = if (name.isBlank() || year == null || hit.type == null) api to hit.url else null
    return ContentKey(name, hit.type, year, local)
}

/** Append in arrival order: a late provider can add options but never move the focused title. */
internal class MixIndex {
    private val groups = linkedMapOf<ContentKey, MutableList<Match>>()
    fun add(page: List<Match>) {
        for (match in page) {
            if (match.hit.url.isBlank()) continue
            val group = groups.getOrPut(match.identity()) { mutableListOf() }
            if (group.none { it.api === match.api && it.hit.url == match.hit.url }) group.add(match)
        }
    }
    fun snapshot() = groups.values.map { it.toList() }
}

internal fun groupMatches(lists: List<List<Match>>): List<List<Match>> {
    val index = MixIndex()
    for (i in 0 until (lists.maxOfOrNull { it.size } ?: 0)) index.add(lists.mapNotNull { it.getOrNull(i) })
    return index.snapshot()
}

@Composable
internal fun CloudMix(model: CloudBrowserModel, prefs: SharedPreferences, sources: List<ScraperInfo>,
    query: String, id: Boolean, close: () -> Unit, onPlay: (String) -> Unit) {
    val policy = TvPerformance.current(LocalContext.current)
    val pins = prefs.getStringSet("pins", emptySet()).orEmpty()
    val eligible = sources.filter { it.id in pins }.distinctBy { it.id }
    // Health writes can reorder sources during recomposition. Freeze this search's selection.
    key(prefs, query, eligible.map { it.id }.toSet(), policy.maxSources, policy.parallelism) {
        val selected = remember { eligible.take(policy.maxSources) }
        val index = remember { MixIndex() }
        var groups by remember { mutableStateOf(emptyList<List<Match>>()) }
        var active by remember { mutableIntStateOf(-1) }
        var last by remember { mutableIntStateOf(0) }
        var failed by remember { mutableStateOf(emptySet<String>()) }
        var pending by remember { mutableIntStateOf(selected.size) }
        var attempt by remember { mutableIntStateOf(0) }
        LaunchedEffect(attempt) {
            val targets = if (attempt == 0) selected else selected.filter { it.id in failed }
            failed = emptySet()
            pending = targets.size
            val gate = Semaphore(policy.parallelism)
            val loadGate = Semaphore(1)
            targets.map { item -> async {
                gate.withPermit {
                    val started = android.os.SystemClock.elapsedRealtime()
                    val apis = loadGate.withPermit {
                        providerCall {
                            model.loader.loadExtension(item.id)
                        }.orEmpty()
                    }
                    var responded = false
                    var ok = false
                    for (api in apis) {
                        val page = providerCall {
                            withTimeoutOrNull(16_000) { browseCloud(api, query, 0, 1, requireResponse = true) }
                        } ?: continue
                        ensureActive()
                        responded = true
                        val hits = page.hits.filter { it.url.isNotBlank() }.take(40)
                        if (hits.isEmpty()) continue
                        ok = true
                        // providerCall returns to the composition dispatcher before mutating the index.
                        index.add(hits.map { Match(api, it, item.id) })
                        groups = index.snapshot()
                    }
                    if (ok || !responded || query.isBlank()) prefs.recordHealth(item.id, ok, started)
                    if (!responded) failed = failed + item.id
                    pending--
                }
            } }.awaitAll()
        }
        val group = groups.getOrNull(active)
        if (group != null) {
            key(active) {
                MixDetails(model, prefs, group, id, { active = -1 }) { close(); onPlay(it) }
            }
        } else if (selected.isEmpty()) {
            CloudList("CloudStream", close, listOf(if (id) "Tandai ★ Favorit di menu Plugin" else "Mark ★ Favorites in Plugins")) { close() }
        } else {
            val retry = pending == 0 && failed.isNotEmpty()
            val labels = remember(groups, retry, id, pending == 0) {
                buildList {
                    groups.forEach { matches ->
                        val hit = matches.first().hit
                        add(listOfNotNull(hit.name, hit.releaseYear()?.toString(),
                            matches.map { it.api.name }.distinct().joinToString(" / ")).joinToString("  ·  "))
                    }
                    if (retry) add(if (id) "Ulangi yang gagal" else "Retry failed")
                    if (groups.isEmpty()) add(when {
                        pending > 0 -> if (id) "Batalkan" else "Cancel"
                        else -> if (id) "Tidak ada hasil · Kembali" else "No matches · Back"
                    })
                }
            }
            val progress = "${selected.size - pending}/${selected.size}"
            val errors = if (failed.isEmpty()) "" else if (id) " · ${failed.size} gagal" else " · ${failed.size} failed"
            CloudList("★  ${groups.size}  ·  $progress$errors", close, labels, last) { i ->
                when {
                    i in groups.indices -> { last = i; active = i }
                    retry && i == groups.size -> { pending = failed.size; attempt++ }
                    else -> close()
                }
            }
        }
    }
}

internal fun nextMixMovie(matches: List<Match>, unavailable: Set<Match>, score: (Match) -> Int): Match? {
    if (unavailable.isEmpty() || unavailable.size >= 3) return null
    val first = unavailable.first()
    if (first.hit.type != TvType.Movie || first.identity().local != null) return null
    return matches.filter { candidate ->
        candidate.identity() == first.identity() && unavailable.none { it.api === candidate.api }
    }.maxByOrNull(score)
}

@Composable
private fun MixDetails(model: CloudBrowserModel, prefs: SharedPreferences, matches: List<Match>, id: Boolean,
                       back: () -> Unit, onPlay: (String) -> Unit) {
    fun score(match: Match) = prefs.getInt("score_${match.extension}", 65)
    var current by remember { mutableStateOf(matches.maxByOrNull { score(it) } ?: matches.first()) }
    val initial = remember { current }
    val context = LocalContext.current
    var picker by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(false) }
    var continuePlayback by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(emptySet<Match>()) }
    val auto = !manual && prefs.getBoolean("fallback", true)
    LaunchedEffect(unavailable, matches, auto, picker) {
        if (auto && current in unavailable && !picker) {
            nextMixMovie(matches, unavailable, ::score)?.let {
                val name = it.api.name
                android.widget.Toast.makeText(context, if (id) "Beralih ke $name" else "Switched to $name",
                    android.widget.Toast.LENGTH_SHORT).show()
                current = it
            }
        }
    }
    key(current) {
        val detail = current
        var extras by remember { mutableStateOf(emptyList<Stream>()) }
        var preparing by remember { mutableStateOf(false) }
        var checked by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        CloudDetails(detail.hit, detail.api, model.runner, id, back,
            autoEpisodes = auto,
            episodeBackup = if (matches.size < 2) null else { loaded, episode ->
                episodeLinks(model, detail, matches.sortedByDescending { score(it) }, loaded, episode)
            },
            sourcePicker = {
                if (!manual && current != initial) {
                    CloudButton(if (id) "Kembali ke ${initial.api.name}" else "Back to ${initial.api.name}") {
                        manual = true
                        current = initial
                    }
                }
                if (matches.size > 1) {
                    CloudButton(if (id) "Sumber (${matches.size})" else "Sources (${matches.size})") { picker = true }
                    if (detail.hit.type == TvType.Movie && matches.any { it.api !== detail.api }) {
                        val label = when {
                            preparing -> if (id) "Mencari cadangan…" else "Checking backups…"
                            extras.isNotEmpty() -> if (id) "${extras.size} tautan cadangan" else "${extras.size} backup links"
                            checked -> if (id) "Ulangi pencarian cadangan" else "Retry backup search"
                            else -> if (id) "Siapkan cadangan" else "Prepare backup links"
                        }
                        CloudButton(label) {
                            if (!preparing && extras.isEmpty()) {
                                preparing = true
                                scope.launch {
                                    try {
                                        extras = prepareBackup(model, detail, matches.sortedByDescending { score(it) })
                                    } finally { checked = true; preparing = false }
                                }
                            }
                        }
                    }
                }
            }, onMovieUnavailable = { requested ->
                continuePlayback = requested
                unavailable = unavailable + detail
            }, continueMovieRequest = auto && current != initial && continuePlayback, extraMovieStreams = extras,
            onPlay = onPlay)
    }
    if (picker) {
        CloudList(current.hit.name, { picker = false }, matches.map {
            (if (it == current) "✓  " else "") + it.api.name + "  ·  " + it.hit.name + "  ·  " + prefs.health(it.extension)
        }, matches.indexOf(current).coerceAtLeast(0)) { i ->
            manual = true
            current = matches[i]
            picker = false
        }
    }
}


// Resolve a bounded number of alternatives only on an explicit user action.
private suspend fun prepareBackup(model: CloudBrowserModel, detail: Match, ranked: List<Match>): List<Stream> {
    val expected = detail.identity()
    if (expected.local != null || expected.type != TvType.Movie) return emptyList()
    val candidates = ranked.filter { it.api !== detail.api && it.identity() == expected }
    for (other in candidates.distinctBy { it.extension }.take(2)) {
        currentCoroutineContext().ensureActive()
        if (model.loader.safeMode.value) break
        val streams = providerCall {
            withTimeoutOrNull(16_000) {
                val movie = other.api.load(other.hit.url) as? MovieLoadResponse
                    ?: return@withTimeoutOrNull emptyList<Stream>()
                val title = movie.name.trim().lowercase().replace(spaces, " ")
                if (movie.year != expected.year || title != expected.name) return@withTimeoutOrNull emptyList<Stream>()
                model.runner.linksForSelection(other.api, movie.dataUrl)
                    .filter { it.url.startsWith("https://", true) || it.url.startsWith("http://", true) }
                    .distinctBy { it.url }.take(12).map { it.toStream("cloudstream/${other.api.name}", other.api.name) }
            }
        }.orEmpty()
        if (streams.isNotEmpty()) return streams
    }
    return emptyList()
}

private suspend fun episodeLinks(model: CloudBrowserModel, detail: Match, ranked: List<Match>,
    original: com.lagradost.cloudstream3.LoadResponse, key: EpisodeKey): List<SourceLink> {
    val expected = detail.identity()
    if (expected.local != null || expected.type !in listOf(TvType.TvSeries, TvType.Anime, TvType.AsianDrama, TvType.Cartoon))
        return emptyList()
    fun sameTitle(item: com.lagradost.cloudstream3.LoadResponse) =
        item.year == expected.year && item.type == expected.type &&
            item.name.trim().lowercase().replace(spaces, " ") == expected.name
    if (!sameTitle(original)) return emptyList()
    val candidates = ranked.filter { it.api !== detail.api && it.identity() == expected }
    for (other in candidates.distinctBy { it.api }.take(2)) {
        currentCoroutineContext().ensureActive()
        if (model.loader.safeMode.value) break
        val links = providerCall {
            withTimeoutOrNull(16_000) {
                val loaded = other.api.load(other.hit.url) ?: return@withTimeoutOrNull null
                if (!sameTitle(loaded)) return@withTimeoutOrNull null
                val part = partsOf(loaded).singleOrNull { it.exact == key } ?: return@withTimeoutOrNull null
                model.runner.linksForSelection(other.api, part.data)
                    .filter { it.url.startsWith("https://", true) || it.url.startsWith("http://", true) }
                    .distinctBy { it.url }.take(12).map { SourceLink(other.api.name, it) }
            }
        }.orEmpty()
        if (links.isNotEmpty()) return links
    }
    return emptyList()
}
