package com.nuvio.tv.ui.screens.search

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.*
import com.nuvio.tv.core.plugin.PluginManager
import com.nuvio.tv.core.plugin.cloudstream.LinkIssue
import com.nuvio.tv.core.plugin.cloudstream.providerTimeout
import com.nuvio.tv.core.plugin.cloudstream.ExternalExtensionLoader
import com.nuvio.tv.core.plugin.cloudstream.ExternalExtensionRunner
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.domain.model.LocalScraperResult
import com.nuvio.tv.domain.model.RepositoryType
import com.nuvio.tv.ui.navigation.Screen
import com.nuvio.tv.domain.model.toStream
import com.nuvio.tv.ui.screens.home.loadProviderBatch
import com.nuvio.tv.ui.screens.home.recoverCatalog
import com.nuvio.tv.ui.screens.player.cloudTitleKey
import com.nuvio.tv.ui.screens.player.cloudMark
import com.nuvio.tv.ui.screens.player.CloudPlayback
import com.nuvio.tv.ui.screens.player.ProviderSources
import com.nuvio.tv.ui.screens.player.StreamSidecarSubtitles
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine

@HiltViewModel
internal class CloudBrowserModel @Inject constructor(
    val manager: PluginManager,
    val profiles: ProfileManager,
    val profileLocks: com.nuvio.tv.data.local.ProfileLockStateDataStore,
    val profileSync: com.nuvio.tv.core.sync.ProfileSyncService,
    val loader: ExternalExtensionLoader,
    val runner: ExternalExtensionRunner,
    val metadata: CloudMetadata
) : ViewModel() {
    val sources = combine(manager.enabledScrapers, manager.repositories, loader.safeMode) { entries, repos, safe ->
        if (safe) return@combine emptyList()
        val enabled = repos.filter { it.enabled }.map { it.id }.toSet()
        entries.filter { it.type == RepositoryType.EXTERNAL_DEX && it.repositoryId in enabled }.sortedBy { it.name.lowercase() }
    }
    val repositories = manager.repositories
    val recentCatalogs = com.nuvio.tv.ui.screens.home.RecentCatalogs(
        if (com.nuvio.tv.core.runtime.DeviceMemoryProfile.isLowRam) 4 else 10
    )
}

internal data class CloudPage(val hits: List<SearchResponse>, val more: Boolean, val loadedPage: Int? = null)

internal suspend fun browseCloud(api: MainAPI, query: String, category: Int, page: Int, requireResponse: Boolean = false): CloudPage {
    if (query.isNotBlank()) {
        val result = api.search(query.trim(), page)
        if (requireResponse && result == null) error("Provider returned no response")
        return CloudPage(result?.items.orEmpty(), result?.hasNext == true)
    }
    if (!api.hasMainPage) return CloudPage(emptyList(), false)
    if (category != 0 && category !in api.mainPage.indices) return CloudPage(emptyList(), false)
    val batch = recoverCatalog(page) { loadProviderBatch(api, category, it) }
        ?: error("Catalog unavailable")
    val hits = batch.rows.flatMap { it.hits }.filter { it.url.isNotBlank() }.distinctBy { it.url }
    return CloudPage(hits, batch.more && hits.isNotEmpty(), batch.page)
}

private data class ProviderOption(val api: MainAPI, val label: String, val sections: List<String>)

internal fun SearchResponse.releaseYear(): Int? = when (this) {
    is MovieSearchResponse -> year
    is TvSeriesSearchResponse -> year
    is AnimeSearchResponse -> year
    else -> null
}
internal fun SearchResponse.progressPrefix() = cloudTitleKey(name, type?.name, releaseYear(), url) + ":"

internal data class EpisodeKey(val season: Int, val number: Int, val track: String)
internal fun shouldAutoPlay(mode: String?, count: Int, busy: Boolean): Boolean =
    !busy && count > 0 && (mode == "auto" || (mode == "smart" && count == 1))

internal data class Part(val data: String, val label: String, val season: Int? = null, val number: Int? = null,
    val exact: EpisodeKey? = null)
private val resolution = Regex("""(?i)\b(2160|1440|1080|720|480|360)p?\b""")
internal fun qualityHeight(label: String): Int =
    if (label.contains("4K", true)) 2160 else resolution.find(label)?.groupValues?.get(1)?.toIntOrNull() ?: 0

private val dolbyVideo = Regex("""(?i)\b(dolby[ ._-]?vision|dovi|dv)\b""")
private val hdrVideo = Regex("""(?i)\bhdr(10\+?)?\b""")

private fun sourceLabel(source: SourceLink, selectedProvider: String): String {
    val result = source.result
    val label = listOfNotNull(result.title, result.quality?.takeUnless { result.title.contains(it, true) },
        source.provider.takeIf { it != selectedProvider }).joinToString("  ·  ")
    val metadata = result.title + " " + result.quality.orEmpty()
    val badges = buildList {
        if (qualityHeight(metadata) == 2160) add("4K")
        if (dolbyVideo.containsMatchIn(metadata)) add("Dolby Vision")
        if (hdrVideo.containsMatchIn(metadata)) add("HDR")
    }
    return if (badges.isEmpty()) label else badges.joinToString(" · ", "[", "]  ") + label
}

internal data class SourceLink(val provider: String, val result: LocalScraperResult)

private fun reloadLinks(api: MainAPI, runner: ExternalExtensionRunner, data: String):
    suspend () -> List<com.nuvio.tv.domain.model.Stream> = {
    providerCall(125_000L) {
        runner.linksForSelection(api, data).distinctBy { it.url }.map {
            it.toStream("cloudstream/${api.name}", api.name)
        }
    }.orEmpty()
}

private fun refreshLink(api: MainAPI, runner: ExternalExtensionRunner, data: String,
                        original: LocalScraperResult): suspend () -> com.nuvio.tv.domain.model.Stream? = {
    providerCall(16_000L) {
        runner.linksForSelection(api, data).singleOrNull {
            it.title == original.title && it.quality == original.quality && it.type == original.type
        }?.takeIf { it.url != original.url }?.toStream("cloudstream/${api.name}", api.name)
    }
}

internal fun episodeKey(season: Int?, number: Int?, track: String): EpisodeKey? =
    if (season != null && season > 0 && number != null && number > 0) EpisodeKey(season, number, track) else null

internal fun partsOf(response: LoadResponse): List<Part> {
    fun episode(e: Episode, index: Int, track: String = ""): Part {
        val label = listOfNotNull(track.takeIf { it.isNotEmpty() }, e.season?.let { "S$it" },
            "E${e.episode ?: index + 1}", e.name).joinToString("  ")
        return Part(e.data, label, e.season, e.episode ?: index + 1, episodeKey(e.season, e.episode, track))
    }
    return when (response) {
        is MovieLoadResponse -> listOf(Part(response.dataUrl, response.name))
        is LiveStreamLoadResponse -> listOf(Part(response.dataUrl, response.name))
        is TvSeriesLoadResponse -> response.episodes.mapIndexed { i, e -> episode(e, i) }
        is AnimeLoadResponse -> response.episodes.flatMap { (track, eps) ->
            eps.mapIndexed { i, e -> episode(e, i, track.toString()) }
        }
        else -> emptyList()
    }
}

internal suspend fun <T> providerCall(timeoutMs: Long = 65_000L, block: suspend () -> T): T? = try {
    withContext(Dispatchers.IO) { withTimeoutOrNull(timeoutMs) { block() } }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
} catch (_: LinkageError) {
    null
} catch (_: NotImplementedError) {
    null
}

@Composable
internal fun CloudProviderPanel(
    query: String,
    sourceFocus: FocusRequester,
    onMode: (Boolean, Boolean) -> Unit,
    onPlay: (String) -> Unit
) {
    val vm: CloudBrowserModel = hiltViewModel()
    val entries = vm.sources.collectAsState(initial = null).value ?: return
    val repos by vm.repositories.collectAsState(initial = emptyList())
    val profile by vm.profiles.activeProfileId.collectAsState()
    val context = LocalContext.current
    val id = LocalConfiguration.current.locales[0].language in listOf("in", "id")
    val prefs = remember(profile) { context.getSharedPreferences("cloud_browser_$profile", 0) }
    val sources = orderedSources(entries, prefs, id)
    var mix by remember(profile) { mutableStateOf(false) }
    var sourceId by remember(profile) { mutableStateOf(prefs.getString("source", "").orEmpty()) }
    val source = sources.firstOrNull { it.id == sourceId }
    SideEffect { onMode(sources.isNotEmpty(), source != null) }
    if (sources.isEmpty()) {
        if (repos.any { it.type == RepositoryType.EXTERNAL_DEX }) {
            Text(if (id) "CloudStream · Aktifkan plugin dan provider di Pengaturan → Plugin."
                else "CloudStream · Enable plugins and a provider in Settings → Plugins.",
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 8.dp), color = Color.LightGray)
        }
        return
    }
    var picker by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var apis by remember(source, retry) { mutableStateOf<List<ProviderOption>?>(null) }
    var index by remember(source) { mutableIntStateOf(prefs.getInt("api_$sourceId", 0)) }
    val option = apis?.getOrNull(index) ?: apis?.firstOrNull()
    val api = option?.api
    val sections = option?.sections.orEmpty()
    var category by remember(api) { mutableIntStateOf(0) }
    var page by remember(api, category, query) { mutableIntStateOf(1) }
    val priorPages = remember(api, category, query) { mutableListOf<Int>() }
    var results by remember(api, category, query, page, retry) { mutableStateOf<CloudPage?>(null) }
    var failed by remember(api, category, query, page, retry) { mutableStateOf(false) }
    var selected by remember(results) { mutableStateOf<SearchResponse?>(null) }
    LaunchedEffect(source, retry) {
        if (source != null) apis = providerCall {
            vm.loader.loadExtension(source.id).map { entry ->
                val names = providerCall {
                    if (entry.hasMainPage) entry.mainPage.map { it.name }.ifEmpty { listOf(entry.name) } else emptyList()
                }.orEmpty()
                ProviderOption(entry, entry.name, names)
            }
        }.orEmpty()
    }
    LaunchedEffect(api, query, category, page, retry) {
        val started = android.os.SystemClock.elapsedRealtime()
        if (api == null) return@LaunchedEffect
        if (query.isNotBlank()) delay(450)
        val response = providerCall { browseCloud(api, query, category, page) }
        // A missing search match is neutral. An empty first catalog is not a healthy response.
        if (response == null || response.hits.isNotEmpty() || (query.isBlank() && sections.isNotEmpty() && page == 1)) {
            source?.let { prefs.recordHealth(it.id, !response?.hits.isNullOrEmpty(), started) }
        }
        failed = response == null
        results = response
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CloudButton("CloudStream  ·  " + (source?.name ?: if (id) "Pilih provider" else "Choose provider"),
                Modifier.focusRequester(sourceFocus).widthIn(max = 310.dp), source != null) { picker = true }
            CloudButton(if (query.isBlank()) "★ Mix" else if (id) "★ Cari bersama" else "★ Search all") { mix = true }
            if (source != null) {
                CloudButton(if (id) "Katalog biasa" else "Standard catalogs") {
                    sourceId = ""
                    prefs.edit().remove("source").apply()
                }
                CloudButton(if (id) "Muat ulang" else "Reload") { retry++ }
            }
        }
        if (source != null) {
            val choices = apis.orEmpty()
            if (choices.size > 1) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(choices) { i, provider ->
                    CloudButton(provider.label, active = provider === option) {
                        index = i
                        prefs.edit().putInt("api_$sourceId", i).apply()
                    }
                }
            }
            if (query.isBlank() && sections.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(sections) { i, section ->
                        CloudButton(section.ifBlank { "#${i + 1}" }, active = category == i) { category = i }
                    }
                }
            }
            val status = when {
                apis?.isEmpty() == true -> if (id) "Plugin tidak menyediakan katalog atau gagal dimuat. Pilih provider lain." else "No catalog or plugin could not load. Choose a different provider."
                failed -> if (id) "Provider tidak merespons atau fitur ini tidak didukung." else "Provider unavailable or operation unsupported."
                api != null && query.isBlank() && sections.isEmpty() -> if (id) "Ketik judul untuk mencari di ${api.name}." else "Type a title to search ${api.name}."
                results == null -> if (id) "Memuat…" else "Loading…"
                results?.hits.isNullOrEmpty() -> if (id) "Tidak ada hasil. Ganti provider atau kata kunci." else "No results. Try another provider or title."
                else -> null
            }
            if (status != null) Text(status, color = Color.LightGray, fontSize = 14.sp)
            val current = results
            if (current != null) key(current, page) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(current.hits) { _, hit ->
                        var focus by remember { mutableStateOf(false) }
                        Column(Modifier.width(112.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (focus) Color.White else Color(0xFF202632))
                            .onFocusChanged { focus = it.isFocused }.clickable { selected = hit }.padding(4.dp)) {
                            AsyncImage(model = hit.posterUrl, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(134.dp).clip(RoundedCornerShape(9.dp)))
                            Text(hit.name, color = if (focus) Color.Black else Color.White, maxLines = 2,
                                overflow = TextOverflow.Ellipsis, fontSize = 12.sp, modifier = Modifier.padding(5.dp))
                        }
                    }
                }
            }
            if (page > 1 || current?.more == true) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (priorPages.isNotEmpty()) CloudButton("‹  ${priorPages.last()}") { page = priorPages.removeAt(priorPages.lastIndex) }
                if (current?.more == true) {
                    val nextPage = (current.loadedPage ?: page) + 1
                    CloudButton("$nextPage  ›") { priorPages.add(page); page = nextPage }
                }
            }
        }
    }
    if (mix) CloudMix(vm, prefs, sources, query, id, { mix = false }, onPlay)
    if (picker) CloudList(if (id) "Pilih provider" else "Choose provider", { picker = false },
        sources.map { item ->
            listOfNotNull(prefs.health(item.id), item.name, repos.find { it.id == item.repositoryId }?.name,
                item.contentLanguage.firstOrNull()).joinToString("   ·   ")
        }, sources.indexOfFirst { it.id == sourceId }.coerceAtLeast(0), if (id) "Cari provider atau repositori" else "Find provider or repository") { i ->
        sourceId = sources[i].id
        prefs.edit().putString("source", sourceId).apply()
        picker = false
    }
    selected?.let { hit ->
        if (api != null) CloudDetails(hit, api, vm.runner, id, { selected = null }, onPlay = onPlay)
    }
}

@Composable
internal fun CloudButton(text: String, modifier: Modifier = Modifier, active: Boolean = false, click: () -> Unit) {
    var focus by remember { mutableStateOf(false) }
    val palette = com.nuvio.tv.ui.theme.NuvioTheme.palette
    Box(modifier.clip(RoundedCornerShape(18.dp))
        .background(if (focus) Color.White else if (active) palette.secondary else palette.surfaceVariant)
        .onFocusChanged { focus = it.isFocused }.clickable(onClick = click)
        .padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, color = if (focus) Color.Black else if (active) palette.onSecondary else Color.White)
    }
}

@Composable
internal fun CloudList(title: String, close: () -> Unit, options: List<String>, start: Int = 0, hint: String? = null, pick: (Int) -> Unit) {
    Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(com.nuvio.tv.ui.theme.NuvioTheme.palette.modal).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Color.White, fontSize = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            var filter by remember { mutableStateOf("") }
            if (hint != null) {
                com.nuvio.tv.ui.components.RemoteTextField(filter, hint, Modifier.fillMaxWidth()) { filter = it }
            }
            val visible = remember(options, filter) { options.indices.filter { options[it].contains(filter.trim(), true) } }
            val initial = remember { FocusRequester() }
            key(filter) {
                val state = androidx.compose.foundation.lazy.rememberLazyListState(if (filter.isEmpty()) start else 0)
                LazyColumn(Modifier.heightIn(max = 270.dp), state = state, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    itemsIndexed(visible) { _, i ->
                        val modifier = if (i == start) Modifier.focusRequester(initial) else Modifier
                        CloudButton(options[i], modifier.fillMaxWidth(), hint != null && i == start) { pick(i) }
                    }
                }
            }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                if (options.isNotEmpty()) runCatching { initial.requestFocus() }
            }
        }
    }
}

@Composable
internal fun CloudDetails(hit: SearchResponse, api: MainAPI, runner: ExternalExtensionRunner,
    id: Boolean, close: () -> Unit, bookmark: String? = null,
    actions: (@Composable () -> Unit)? = null, related: ((SearchResponse) -> Unit)? = null,
    sourcePicker: (@Composable () -> Unit)? = null,
    onMovieUnavailable: ((Boolean) -> Unit)? = null,
    continueMovieRequest: Boolean = false,
    episodeBackup: (suspend (LoadResponse, EpisodeKey) -> List<SourceLink>)? = null,
    autoEpisodes: Boolean = false,
    extraMovieStreams: List<com.nuvio.tv.domain.model.Stream> = emptyList(),
    onPlay: (String) -> Unit) {
    val model = hiltViewModel<CloudBrowserModel>()
    val safeMode by model.loader.safeMode.collectAsState()
    if (safeMode) {
        LaunchedEffect(Unit) { close() }
        return
    }
    val profile by model.profiles.activeProfileId.collectAsState()
    val prefs = LocalContext.current.getSharedPreferences("cloud_browser_$profile", 0)
    val prefix = remember(hit) { hit.progressPrefix() }
    fun markKey(item: Part) = "$prefix${item.season ?: 0}:${item.number ?: 0}"
    var info by remember(hit) { mutableStateOf<LoadResponse?>(null) }
    var retry by remember(hit) { mutableIntStateOf(0) }
    var season by remember(hit) { mutableStateOf<Int?>(null) }
    var descending by remember(hit) { mutableStateOf(false) }
    var parts by remember(hit) { mutableStateOf<List<Part>?>(null) }
    var part by remember(profile, hit) { mutableStateOf<Part?>(null) }
    var links by remember(profile, hit, part, retry) { mutableStateOf<List<SourceLink>?>(null) }
    var issue by remember(hit, part) { mutableStateOf<LinkIssue?>(null) }
    var requestBackup by remember(hit, part) { mutableStateOf(false) }
    var searching by remember(hit, part) { mutableStateOf(false) }
    var checking by remember(hit, part) { mutableStateOf(false) }
    val context = LocalContext.current
    val settings by model.metadata.settings.collectAsState()
    var enrichment by remember(profile, hit, info, settings) { mutableStateOf<com.nuvio.tv.core.tmdb.TmdbEnrichment?>(null) }
    LaunchedEffect(profile, hit, info, settings) {
        val loaded = info ?: return@LaunchedEffect
        val year = hit.releaseYear()
        if (year != null && loaded.year != null && year != loaded.year) return@LaunchedEffect
        if (loaded is MovieLoadResponse && hit.type !in listOf(TvType.Movie, TvType.AnimeMovie)) return@LaunchedEffect
        if (loaded !is MovieLoadResponse && loaded !is AnimeLoadResponse && loaded !is TvSeriesLoadResponse) return@LaunchedEffect
        if (loaded !is MovieLoadResponse && hit.type in listOf(TvType.Movie, TvType.AnimeMovie)) return@LaunchedEffect
        enrichment = model.metadata.lookup(hit.name, year ?: loaded.year, hit.type, settings)
    }
    val basic = enrichment?.takeIf { settings.useBasicInfo }
    val artwork = enrichment?.takeIf { settings.useArtwork }
    val plot = basic?.description?.takeIf { it.isNotBlank() } ?: info?.plot
    val cast = enrichment?.takeIf { settings.useCredits }?.castMembers?.map { it.name }.orEmpty()
        .ifEmpty { info?.actors.orEmpty().map { it.actor.name } }
    LaunchedEffect(hit, retry) {
        if (part != null) return@LaunchedEffect
        parts = null
        val loaded = providerCall(125_000L) {
            withTimeoutOrNull(providerTimeout(api.loadTimeoutMs, 65_000L)) {
                api.load(hit.url)?.let { it to partsOf(it) }
            }
        }
        info = loaded?.first
        val items = loaded?.second.orEmpty()
        parts = items
        // Only continue an explicit Play request on a matching Mix fallback.
        if (continueMovieRequest && loaded?.first is MovieLoadResponse) part = items.singleOrNull()
    }
    LaunchedEffect(hit, part, retry) {
        val episode = part ?: return@LaunchedEffect
        links = null
        requestBackup = false
        searching = true
        val queue = java.util.concurrent.ConcurrentLinkedQueue<LocalScraperResult>()
        val ordered = linkedMapOf<String, SourceLink>()
        val last = prefs.getInt("lastPlayedHost", 0)
        fun publish(batch: List<LocalScraperResult>) {
            // Rank new batches only. Never move the user's focused source.
            val ranked = batch.distinctBy { it.url }.sortedWith(
                compareByDescending<LocalScraperResult> { CloudPlayback.rank(it.url, last) }
                    .thenByDescending { qualityHeight(it.quality.orEmpty() + " " + it.title) })
            for (link in ranked) ordered[link.url] = SourceLink(api.name, link)
            if (ordered.isNotEmpty()) links = ordered.values.toList()
        }
        try {
            val pending = async {
                providerCall(125_000L) { runner.selectionResult(api, episode.data) { queue.add(it) } }
            }
            while (pending.isActive) {
                delay(350)
                if (queue.isNotEmpty()) publish(generateSequence { queue.poll() }.toList())
            }
            val selection = pending.await()
            publish(selection?.links.orEmpty())
            issue = if (selection == null) LinkIssue.FAILURE else selection.issue
            if (ordered.isEmpty()) links = emptyList()
            requestBackup = autoEpisodes && ordered.isEmpty()
        } finally { searching = false }
    }
    val exact = part?.exact?.takeIf { key -> parts.orEmpty().count { it.exact == key } == 1 }
    LaunchedEffect(hit, part, requestBackup, retry) {
        val loaded = info ?: return@LaunchedEffect
        val resolve = episodeBackup ?: return@LaunchedEffect
        if (!requestBackup || exact == null) return@LaunchedEffect
        checking = true
        try {
            val extra = resolve(loaded, exact)
            if (extra.isNotEmpty()) {
                if (links.isNullOrEmpty()) {
                    val name = extra.first().provider
                    android.widget.Toast.makeText(context, if (id) "Beralih ke $name" else "Switched to $name",
                        android.widget.Toast.LENGTH_SHORT).show()
                }
                links = (links.orEmpty() + extra).distinctBy { it.result.url }
            }
        } finally {
            checking = false
            requestBackup = false
        }
    }
    var launched by remember(hit, part) { mutableStateOf(false) }
    val mode = prefs.getString("sourceMode", "smart")
    fun bestIndex(): Int {
        val choices = links.orEmpty()
        val lastHost = prefs.getInt("lastPlayedHost", 0)
        return choices.indices.maxWithOrNull(
            compareBy<Int> { CloudPlayback.rank(choices[it].result.url, lastHost) }
                .thenBy { choices[it].result.let { link -> qualityHeight(link.quality.orEmpty() + " " + link.title) } }
        ) ?: 0
    }
    fun launchSource(i: Int) {
        if (launched || part == null) return
        val selected = links?.getOrNull(i) ?: return
        launched = true
        val link = selected.result
        val episode = part
        val streams = links.orEmpty().map { it.result.toStream("cloudstream/${it.provider}", it.provider) }
        val choices = if (episode?.number == null && hit.type == TvType.Movie && info is MovieLoadResponse) {
            (streams + extraMovieStreams).distinctBy { it.url }
        } else streams
        val refresh = if (selected.provider == api.name && episode != null) {
            refreshLink(api, runner, episode.data, link)
        } else null
        val reload = episode?.let { reloadLinks(api, runner, it.data) }
        ProviderSources.set(profile, link.url, choices, episode?.let { markKey(it) }, refresh, reload)
        StreamSidecarSubtitles.set(link.url, link.subtitles)
        val route = Screen.Player.createRoute(streamUrl = link.url, title = hit.name,
            profileId = profile, clearKeys = link.clearKeys,
            contentName = hit.name, poster = hit.posterUrl, addonName = selected.provider,
            streamName = link.title, headers = link.headers, streamType = link.type,
            season = episode?.season, episode = episode?.number, episodeTitle = episode?.label)
        close()
        onPlay(route)
    }
    LaunchedEffect(hit, part, links, searching, checking, requestBackup, retry) {
        if (shouldAutoPlay(mode, links.orEmpty().size, searching || checking || requestBackup)) {
            launchSource(bestIndex())
        }
    }
    val movieUnavailable = hit.type == TvType.Movie && (info == null || info is MovieLoadResponse) &&
        (parts?.isEmpty() == true || (parts?.size == 1 && part != null && links?.isEmpty() == true))
    LaunchedEffect(hit, movieUnavailable) {
        if (movieUnavailable) onMovieUnavailable?.invoke(part != null || continueMovieRequest)
    }
    val back = { if (part != null) part = null else close() }
    val movie = info is MovieLoadResponse || info is LiveStreamLoadResponse
    val episodes = part == null
    val seasons = remember(parts) { parts.orEmpty().mapNotNull { it.season }.distinct().sorted() }
    val shown = remember(parts, season, descending) {
        parts?.filter { season == null || it.season == season }?.let { if (descending) it.reversed() else it }
    }
    val resume = remember(profile, shown, bookmark) {
        shown?.indexOfFirst { markKey(it) == bookmark }?.takeIf { it >= 0 } ?: run {
            shown.orEmpty().indices.maxByOrNull { index ->
                prefs.cloudMark(markKey(shown.orEmpty()[index]))?.time ?: 0L
            } ?: 0
        }
    }
    val readyMovie = episodes && movie && !shown.isNullOrEmpty()
    val titles = if (episodes) shown?.map { item ->
        val key = markKey(item)
        item.label + (prefs.cloudMark(key)?.let { "   ▶ ${it.percent}%" }
            ?: if (prefs.getBoolean("done:$key", false)) "    ✓" else "")
    } else links?.map {
        sourceLabel(it, api.name)
    }
    val message = when {
        part != null && titles == null -> if (id) "Mencari sumber…" else "Finding sources…"
        titles == null -> if (id) "Memuat…" else "Loading…"
        checking -> if (id) "Mencari cadangan…" else "Checking backups…"
        info == null -> if (id) "Detail gagal dimuat" else "Could not load details"
        episodes -> if (id) "Daftar episode kosong" else "No episodes returned"
        issue == LinkIssue.TIMEOUT -> if (id) "Pencarian sumber kehabisan waktu" else "Source lookup timed out"
        issue == LinkIssue.DNS -> if (id) "DNS gagal menemukan server" else "DNS lookup failed"
        issue == LinkIssue.INCOMPATIBLE -> if (id) "Ekstensi tidak kompatibel" else "Incompatible extension"
        issue == LinkIssue.FAILURE -> if (id) "Ekstensi gagal memuat sumber" else "Source lookup failed"
        issue == LinkIssue.UNSUPPORTED -> if (id) "Tautan tidak didukung" else "Unsupported links"
        else -> if (id) "Provider tidak mengirim tautan" else "Provider returned no links"
    }
    key(hit, part, season, descending, titles == null) {
        val mark = (part ?: shown?.getOrNull(resume))?.let { prefs.cloudMark(markKey(it)) }
        val caption = listOfNotNull(api.name,
            links?.let { list -> "${list.size} " + (if (id) "sumber" else "sources") + if (searching) "…" else "" },
            hit.type?.name, (info?.year ?: hit.releaseYear())?.toString(),
            (enrichment?.takeIf { settings.useDetails }?.runtimeMinutes ?: info?.duration)?.takeIf { it > 0 }?.let { "$it min" },
            basic?.rating?.takeIf { it > 0 }?.let { "★ %.1f".format(it) } ?: info?.score?.let { "★ $it" },
            (basic?.genres?.takeIf { it.isNotEmpty() } ?: info?.tags)?.take(3)?.joinToString(" / "),
            part?.takeIf { it.number != null }?.label
        ).joinToString("   ·   ")
        CloudDetailPage(hit, info, plot, cast, artwork?.poster, artwork?.backdrop, caption, back,
            if (readyMovie) emptyList() else titles?.takeIf { it.isNotEmpty() } ?: listOf(message),
            if (episodes) resume else 0, id, mark?.percent, related, related != null || sourcePicker != null, controls = { play ->
                if (part != null && (searching || checking || requestBackup || titles == null)) {
                    CloudButton(if (id) "Batalkan" else "Cancel", click = back)
                } else if (!titles.isNullOrEmpty()) {
                    val last = if (episodes) shown?.getOrNull(resume) else part
                    val hasProgress = last?.let { prefs.cloudMark(markKey(it)) } != null
                    val primary = when {
                        hasProgress -> if (id) "Lanjutkan" else "Resume"
                        episodes && !movie -> if (id) "Pilih episode" else "Episodes"
                        else -> if (id) "Putar" else "Play"
                    }
                    val time = mark?.position?.div(1000)?.let {
                        "  %02d:%02d:%02d".format(it / 3600, it / 60 % 60, it % 60)
                    }.orEmpty()
                    CloudButton("▶  $primary$time", active = true) { play() }
                } else if (titles != null) CloudButton(if (id) "Coba lagi" else "Retry") { retry++ }
                if (!episodes && !searching && !checking && !links.isNullOrEmpty()) {
                    CloudButton(if (id) "Cari ulang" else "Refresh links") { retry++ }
                }
                if (!searching && exact != null && episodeBackup != null && links != null && links.orEmpty().none { it.provider != api.name }) {
                    CloudButton(if (checking) "…" else if (id) "Cari cadangan" else "Find backups") {
                        requestBackup = true
                    }
                }
                sourcePicker?.invoke()
                actions?.invoke()
                if (episodes && seasons.size > 1) {
                    CloudButton(if (season == null) (if (id) "Semua musim" else "All seasons") else "S$season") {
                        season = seasons.getOrNull(seasons.indexOfFirst { it == season } + 1)
                    }
                }
                if (episodes && shown.orEmpty().size > 1) CloudButton(if (descending) "↓  9–1" else "↑  1–9") {
                    descending = !descending
                }
            }) { i ->
            when {
                titles == null -> Unit
                titles.isEmpty() -> if (!checking && !requestBackup) retry++
                episodes -> part = shown?.getOrNull(i)
                else -> launchSource(i)
            }
        }
    }
}

@Composable
internal fun CloudDetailPage(hit: SearchResponse, info: LoadResponse?, plot: String?, cast: List<String>,
    poster: String?, backdrop: String?, caption: String, close: () -> Unit,
    options: List<String>, start: Int, id: Boolean, progress: Int?, related: ((SearchResponse) -> Unit)?, showTrailer: Boolean,
    controls: @Composable (() -> Unit) -> Unit, select: (Int) -> Unit) {
    val ctx = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val art = backdrop ?: info?.backgroundPosterUrl ?: poster ?: info?.posterUrl ?: hit.posterUrl
    val initial = remember { FocusRequester() }
    val detailBackground = com.nuvio.tv.ui.theme.NuvioTheme.palette.background
    val brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
        listOf(detailBackground, detailBackground.copy(alpha = .94f), detailBackground.copy(alpha = .31f)))
    Dialog(onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(detailBackground)) {
            AsyncImage(art, null, Modifier.fillMaxWidth(.74f).fillMaxHeight().align(Alignment.CenterEnd),
                contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(brush).background(androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(Color.Transparent, detailBackground.copy(alpha = .24f), detailBackground))))
            Column(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    AsyncImage(poster ?: info?.posterUrl ?: hit.posterUrl, null,
                        Modifier.width(91.dp).height(134.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(caption, color = Color(0xFF99E2FF), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(info?.name ?: hit.name, color = Color.White, fontWeight = FontWeight.Bold,
                            fontSize = 28.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        plot?.takeIf { it.isNotBlank() }?.let {
                            Text(it, Modifier.fillMaxWidth(.85f), color = Color(0xFFE6EAF2),
                                fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        if (progress != null) Box(Modifier.fillMaxWidth(.6f).height(4.dp).background(Color.DarkGray)) {
                            Box(Modifier.fillMaxWidth(progress / 100f).fillMaxHeight().background(Color(0xFF72DBFF)))
                        }
                    }
                }
                // A horizontal scroller needs a bounded width. Keep it directly in the detail column.
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(if (options.isEmpty()) Modifier.focusRequester(initial) else Modifier) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            controls { select(start) }
                        }
                    }
                    if (!plot.isNullOrBlank()) CloudButton(if (id) "Sinopsis" else "Synopsis") { expanded = true }
                    if (showTrailer) info?.trailers?.firstOrNull { it.extractorUrl.startsWith("https://") }?.let { trailer ->
                        CloudButton("Trailer") {
                            runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(trailer.extractorUrl))) }.onFailure {
                                android.widget.Toast.makeText(ctx, "Trailer unavailable", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    CloudButton(if (id) "Kembali" else "Back", click = close)
                }
                val actors = cast.take(8)
                if (actors.isNotEmpty()) Text(actors.joinToString("   ·   "),
                    color = Color(0xFFCCD6E9), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LazyColumn(Modifier.weight(1f).fillMaxWidth(.75f),
                    state = androidx.compose.foundation.lazy.rememberLazyListState(start),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(options) { index, label ->
                        val focus = if (index == start) Modifier.focusRequester(initial) else Modifier
                        CloudButton(label, focus.fillMaxWidth()) { select(index) }
                    }
                    val similar = info?.recommendations.orEmpty().filter { it.url != hit.url }.take(14)
                    if (related != null && similar.isNotEmpty()) item {
                        Column {
                            Text(if (id) "Serupa" else "More like this", color = Color.White, fontSize = 16.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(similar) { _, film ->
                                    Column(Modifier.width(108.dp).padding(vertical = 4.dp)) {
                                        AsyncImage(film.posterUrl, null, Modifier.fillMaxWidth().height(136.dp)
                                            .clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                                        CloudButton(film.name, Modifier.fillMaxWidth()) { related(film) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        LaunchedEffect(Unit) { withFrameNanos { }; runCatching { initial.requestFocus() } }
        if (expanded) Dialog(onDismissRequest = { expanded = false }) {
            LazyColumn(Modifier.fillMaxWidth().background(Color(0xFF101927), RoundedCornerShape(16.dp))
                .padding(18.dp)) {
                item { CloudButton(if (id) "Tutup" else "Close") { expanded = false } }
                itemsIndexed(plot.orEmpty().chunked(320)) { _, paragraph ->
                    Text(paragraph, color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }
}
