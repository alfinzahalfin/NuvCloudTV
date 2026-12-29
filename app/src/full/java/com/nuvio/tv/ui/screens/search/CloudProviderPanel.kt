package com.nuvio.tv.ui.screens.search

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
    val runner: ExternalExtensionRunner
) : ViewModel() {
    val sources = combine(manager.enabledScrapers, manager.repositories) { entries, repos ->
        val enabled = repos.filter { it.enabled }.map { it.id }.toSet()
        entries.filter { it.type == RepositoryType.EXTERNAL_DEX && it.repositoryId in enabled }.sortedBy { it.name.lowercase() }
    }
    val repositories = manager.repositories
    val recentCatalogs = com.nuvio.tv.ui.screens.home.RecentCatalogs(
        if (com.nuvio.tv.core.runtime.DeviceMemoryProfile.isLowRam) 4 else 10
    )
}

internal data class CloudPage(val hits: List<SearchResponse>, val more: Boolean, val loadedPage: Int? = null)

internal suspend fun browseCloud(api: MainAPI, query: String, category: Int, page: Int): CloudPage {
    if (query.isNotBlank()) {
        val result = api.search(query.trim(), page)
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

private data class Part(val data: String, val label: String, val season: Int? = null, val number: Int? = null)

private fun partsOf(response: LoadResponse): List<Part> {
    fun episode(e: Episode, index: Int, track: String = ""): Part {
        val label = listOfNotNull(track.takeIf { it.isNotEmpty() }, e.season?.let { "S$it" },
            "E${e.episode ?: index + 1}", e.name).joinToString("  ")
        return Part(e.data, label, e.season, e.episode ?: index + 1)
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

internal suspend fun <T> providerCall(block: suspend () -> T): T? = try {
    withContext(Dispatchers.IO) { withTimeoutOrNull(65_000) { block() } }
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
            vm.loader.ensureExtractorsLoaded(listOf(source.id))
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
    Box(modifier.clip(RoundedCornerShape(18.dp))
        .background(if (focus) Color.White else if (active) Color(0xFF215879) else Color(0xFF262B35))
        .onFocusChanged { focus = it.isFocused }.clickable(onClick = click)
        .padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, color = if (focus) Color.Black else Color.White)
    }
}

@Composable
internal fun CloudList(title: String, close: () -> Unit, options: List<String>, start: Int = 0, hint: String? = null, pick: (Int) -> Unit) {
    Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF121823)).padding(22.dp),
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
    id: Boolean, close: () -> Unit, bookmark: String? = null, onPlay: (String) -> Unit) {
    val profile by hiltViewModel<CloudBrowserModel>().profiles.activeProfileId.collectAsState()
    val prefs = LocalContext.current.getSharedPreferences("cloud_browser_$profile", 0)
    val prefix = remember(hit) { hit.progressPrefix() }
    fun markKey(item: Part) = "$prefix${item.season ?: 0}:${item.number ?: 0}"
    var summary by remember(hit) { mutableStateOf<String?>(null) }
    var parts by remember(hit) { mutableStateOf<List<Part>?>(null) }
    var part by remember(hit) { mutableStateOf<Part?>(null) }
    var links by remember(part) { mutableStateOf<List<LocalScraperResult>?>(null) }
    LaunchedEffect(hit) {
        val info = providerCall { api.load(hit.url)?.let { partsOf(it) to it.plot } }
        summary = info?.second
        val items = info?.first.orEmpty()
        parts = items
        part = items.singleOrNull { markKey(it) == bookmark } ?: items.singleOrNull()
    }
    LaunchedEffect(part) {
        val episode = part ?: return@LaunchedEffect
        links = providerCall { runner.linksForSelection(api, episode.data) }.orEmpty()
    }
    val back = { if (part != null && parts.orEmpty().size > 1) part = null else close() }
    val episodes = part == null
    val resume = remember(parts) {
        parts.orEmpty().indices.maxByOrNull { prefs.cloudMark(markKey(parts.orEmpty()[it]))?.time ?: 0L } ?: 0
    }
    val titles = if (episodes) parts?.map { item ->
        item.label + (prefs.cloudMark(markKey(item))?.let { "   ▶ ${it.percent}%" } ?: "")
    } else links?.map {
        listOfNotNull(it.title, it.quality).joinToString("  ·  ")
    }
    val message = if (titles == null) {
        if (id) "Memuat…" else "Loading…"
    } else if (id) "Tidak ada sumber yang dapat diputar" else "No playable sources"
    key(part, titles == null) {
        val mark = part?.let { prefs.cloudMark(markKey(it)) }
        val caption = listOfNotNull(api.name, hit.type?.name, hit.releaseYear()?.toString(),
            mark?.let { (if (id) "Lanjut " else "Resume ") + "${it.percent}%" }).joinToString("   ·   ")
        CloudDetailSheet(hit, caption, summary, back, titles?.takeIf { it.isNotEmpty() } ?: listOf(message),
            if (episodes) resume else 0) { i ->
            when {
                titles == null -> Unit
                titles.isEmpty() -> back()
                episodes -> part = parts?.getOrNull(i)
                else -> links?.getOrNull(i)?.let { link ->
                    val episode = part
                    ProviderSources.set(profile, link.url, links.orEmpty().map {
                        it.toStream("cloudstream/${api.name}", api.name)
                    }, episode?.let { markKey(it) })
                    StreamSidecarSubtitles.set(link.url, link.subtitles)
                    val route = Screen.Player.createRoute(streamUrl = link.url, title = hit.name,
                        profileId = profile, clearKeys = link.clearKeys,
                        contentName = hit.name, poster = hit.posterUrl, addonName = api.name,
                        streamName = link.title, headers = link.headers, streamType = link.type,
                        season = episode?.season, episode = episode?.number, episodeTitle = episode?.label)
                    close()
                    onPlay(route)
                }
            }
        }
    }
}

@Composable
private fun CloudDetailSheet(hit: SearchResponse, caption: String, plot: String?, close: () -> Unit,
    options: List<String>, start: Int, select: (Int) -> Unit) {
    Dialog(onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        val initial = remember { FocusRequester() }
        Row(Modifier.fillMaxWidth(.86f).fillMaxHeight(.79f).clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF0E1726)), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.fillMaxHeight().weight(.32f)) {
                AsyncImage(hit.posterUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0x500E1726)))))
            }
            Column(Modifier.weight(.68f).padding(22.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(caption, color = Color(0xFF96E6FA), fontSize = 12.sp, maxLines = 1)
                Text(hit.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!plot.isNullOrBlank()) Text(plot, color = Color(0xFFBCCADD), fontSize = 13.sp,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                LazyColumn(Modifier.weight(1f), state = androidx.compose.foundation.lazy.rememberLazyListState(start),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(options) { index, label ->
                        val focus = if (index == start) Modifier.focusRequester(initial) else Modifier
                        CloudButton(label, focus.fillMaxWidth()) { select(index) }
                    }
                }
            }
        }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { initial.requestFocus() }
        }
    }
}
