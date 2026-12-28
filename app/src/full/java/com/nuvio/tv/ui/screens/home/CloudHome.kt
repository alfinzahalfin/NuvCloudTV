package com.nuvio.tv.ui.screens.home

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.SearchResponse
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.LocalTopBarHeight
import com.nuvio.tv.LocalTopTab
import com.nuvio.tv.domain.model.ScraperInfo
import com.nuvio.tv.ui.components.LocalStartupLoadingState
import com.nuvio.tv.ui.screens.search.*

private val ice = Color(0xFF89E4F8)
private val secondary = Color(0xFFACBBD3)

@Composable
internal fun CloudHome(onSearch: () -> Unit, onManage: () -> Unit, onPlay: (String) -> Unit,
    standard: @Composable () -> Unit) {
    val model: CloudBrowserModel = hiltViewModel()
    val profile by model.profiles.activeProfileId.collectAsState()
    val context = LocalContext.current
    val prefs = remember(profile) { context.getSharedPreferences("cloud_browser_$profile", 0) }
    val entries = model.sources.collectAsState(initial = null).value
    var key by remember(profile) { mutableStateOf(prefs.getString("home", "").orEmpty()) }
    if (entries == null) return
    if (entries.isEmpty()) {
        standard()
        return
    }
    val repos by model.repositories.collectAsState(initial = emptyList())
    val id = LocalConfiguration.current.locales[0].language in listOf("in", "id")
    val sources = orderedSources(entries, prefs, id)
    var mix by remember(profile) { mutableStateOf(false) }
    val source = sources.find { it.id == key }
    var index by remember(profile) { mutableIntStateOf(prefs.getInt("homeIndex", 0)) }
    var picker by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var loaded by remember(source, retry) { mutableStateOf<List<MainAPI>?>(null) }
    val api = loaded?.getOrNull(index) ?: loaded?.firstOrNull()
    val selector = remember { FocusRequester() }
    val bar = LocalTopTab.current
    val target = LocalContentFocusRequester.current
    val ordinary = if (id) "Beranda standar" else "Standard home"
    fun select(value: String, position: Int) {
        key = value
        index = position
        prefs.edit().putString("home", value).putInt("homeIndex", position)
            .putString("source", value).putInt("api_$value", position).apply()
        picker = false
    }
    LaunchedEffect(source, retry) {
        if (source != null) loaded = providerCall {
            model.loader.ensureExtractorsLoaded(listOf(source.id))
            model.loader.loadExtension(source.id)
        }.orEmpty()
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 32.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            var focus by remember { mutableStateOf(false) }
            val pill = RoundedCornerShape(50)
            Row(Modifier.widthIn(max = 260.dp).clip(pill)
                .background(if (focus) Color.White else Color(0xFF1B293D))
                .border(1.dp, if (focus) Color.White else Color(0xFF395978), pill)
                .focusRequester(selector)
                .then(if (source != null && target != FocusRequester.Default) Modifier.focusRequester(target) else Modifier)
                .focusProperties { up = bar }
                .onFocusChanged { focus = it.isFocused }.clickable { picker = true }
                .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ProviderLogo(source)
                val ink = if (focus) Color.Black else Color.White
                Text(api?.name ?: source?.name ?: "Provider", color = ink, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                Text("▾", color = ink, fontSize = 15.sp)
            }
            if (!prefs.getStringSet("pins", emptySet()).isNullOrEmpty()) CloudButton("★ Mix") { mix = true }
            if (source != null) {
                Text(repos.firstOrNull { it.id == source.repositoryId }?.name.orEmpty(), color = secondary,
                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 156.dp))
                Spacer(Modifier.weight(1f))
                CloudButton(if (id) "Cari judul" else "Search titles") {
                    prefs.edit().putString("source", key).putInt("api_$key", index).apply()
                    onSearch()
                }
                CloudButton(if (id) "Muat ulang" else "Reload") { retry++ }
            } else Text(ordinary, color = secondary, fontSize = 12.sp)
        }
        if (source == null) {
            CompositionLocalProvider(LocalTopTab provides selector,
                LocalTopBarHeight provides LocalTopBarHeight.current + 46.dp) { standard() }
        } else {
            val startup = LocalStartupLoadingState.current
            LaunchedEffect(startup) { startup?.complete = true }
            ReportDrawnWhen { loaded != null }
            if (api == null) {
                Text(if (loaded == null) "CloudStream…" else if (id) "Katalog tidak tersedia. Pilih provider lain."
                    else "Catalog unavailable. Choose another provider.", color = secondary, modifier = Modifier.padding(32.dp))
            } else androidx.compose.runtime.key(api, retry) {
                ProviderShelf(api, model, prefs, source.id, id, onPlay, { picker = true }) { ok ->
                    prefs.edit().putInt("last_${source.id}", if (ok) 1 else -1).apply()
                }
            }
        }
    }
    if (mix) CloudMix(model, prefs, sources, "", id, { mix = false }, onPlay)
    if (picker) {
        ProviderDrawer(sources, repos.associate { it.id to it.name }, source, ordinary, id, model, prefs,
            onDismiss = { picker = false }, onManage = { picker = false; onManage() }, onSelect = ::select)
    }
}

@Composable
private fun ProviderLogo(item: ScraperInfo?) {
    Box(Modifier.size(26.dp).clip(RoundedCornerShape(9.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF2677BE), Color(0xFF514CAD)))),
        contentAlignment = Alignment.Center) {
        Text(item?.name?.take(2)?.uppercase() ?: "N", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (item != null) AsyncImage(item.logo?.replace("%size%", "96"), null, Modifier.fillMaxSize())
    }
}

@Composable
private fun ProviderDrawer(sources: List<ScraperInfo>, repos: Map<String, String>, current: ScraperInfo?,
    ordinary: String, id: Boolean, model: CloudBrowserModel, prefs: android.content.SharedPreferences, onDismiss: () -> Unit, onManage: () -> Unit,
    onSelect: (String, Int) -> Unit) {
    val pins = prefs.getStringSet("pins", emptySet()).orEmpty()
    var chosen by remember { mutableStateOf<ScraperInfo?>(null) }
    var names by remember(chosen) { mutableStateOf<List<String>?>(null) }
    val selection = chosen
    LaunchedEffect(selection) {
        if (selection != null) {
            val options = providerCall { model.loader.loadExtension(selection.id).map { it.name } }.orEmpty()
            if (options.size == 1) onSelect(selection.id, 0) else names = options
        }
    }
    if (selection != null && !names.isNullOrEmpty()) {
        CloudList(selection.name, { chosen = null }, names.orEmpty()) { onSelect(selection.id, it) }
        return
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(start = 30.dp, top = 38.dp, bottom = 30.dp)) {
            Column(Modifier.width(320.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1C2C44), Color(0xFF10141F))))
                .border(1.dp, Color(0xFF3D526B), RoundedCornerShape(24.dp)).padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("CloudStream", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    CloudButton(if (id) "Kelola" else "Manage", click = onManage)
                }
                var repoId by remember { mutableStateOf("") }
                val available = repos.filterKeys { repo -> sources.any { it.repositoryId == repo } }
                if (available.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        item { CloudButton(if (id) "Semua" else "All", active = repoId.isEmpty()) { repoId = "" } }
                        available.forEach { (repo, label) ->
                            item { CloudButton(label, active = repoId == repo) { repoId = repo } }
                        }
                    }
                }
                val filtered = sources.filter { repoId !in available || it.repositoryId == repoId }
                val start = filtered.indexOfFirst { it.id == current?.id } + 1
                val initial = remember { FocusRequester() }
                val state = rememberLazyListState(start)
                val options = listOf<ScraperInfo?>(null) + filtered
                LazyColumn(Modifier.weight(1f), state = state, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    itemsIndexed(options) { i, item ->
                        var focus by remember { mutableStateOf(false) }
                        val active = item?.id == current?.id
                        val ink = if (focus) Color.Black else Color.White
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (focus) Color.White else if (active) Color(0xFF284C71) else Color.Transparent)
                            .then(if (i == start) Modifier.focusRequester(initial) else Modifier)
                            .onFocusChanged { focus = it.isFocused }
                            .clickable { if (item == null) onSelect("", 0) else chosen = item }
                            .padding(9.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProviderLogo(item)
                            Column(Modifier.weight(1f)) {
                                Text(if (item != null && item.id in pins) "★  ${item.name}" else item?.name ?: ordinary, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                if (item != null) Text(listOfNotNull(prefs.health(item.id), repos[item.repositoryId], item.contentLanguage.firstOrNull())
                                    .joinToString("  ·  "), color = if (focus) Color.DarkGray else secondary, maxLines = 1, fontSize = 11.sp)
                            }
                            Text(if (active) "✓" else "›", color = if (focus) Color.Black else ice)
                        }
                    }
                }
                LaunchedEffect(repoId) { if (repoId.isNotEmpty()) state.scrollToItem(0) }
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    runCatching { initial.requestFocus() }
                }
                if (selection != null) Text(if (names == null) "CloudStream…" else if (id) "Katalog tidak tersedia."
                    else "Catalog unavailable.", color = ice, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ProviderShelf(api: MainAPI, model: CloudBrowserModel, prefs: android.content.SharedPreferences, sourceId: String, id: Boolean, onPlay: (String) -> Unit, switch: () -> Unit, health: (Boolean) -> Unit) {
    var categories by remember { mutableStateOf<List<String>?>(null) }
    var category by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable(category) { mutableIntStateOf(1) }
    var results by remember(category, page) { mutableStateOf<CloudPage?>(null) }
    var failed by remember(category, page) { mutableStateOf(false) }
    var selected by remember(category, page) { mutableStateOf<SearchResponse?>(null) }
    LaunchedEffect(api) {
        categories = providerCall { if (api.hasMainPage) api.mainPage.map { it.name } else emptyList() }.orEmpty()
        if (category !in categories.orEmpty().indices) category = 0
    }
    LaunchedEffect(categories, category, page) {
        if (categories.isNullOrEmpty()) return@LaunchedEffect
        val response = providerCall { browseCloud(api, "", category, page) }
        health(response != null)
        failed = response == null
        results = response
    }
    val storage = "$sourceId/${api.name}"
    var shelf by rememberSaveable { mutableIntStateOf(0) }
    val locks by model.profileLocks.pinEnabled.collectAsState(initial = emptyMap())
    val activeId by model.profiles.activeProfileId.collectAsState()
    val profiles by model.profiles.profiles.collectAsState()
    val active = profiles.find { it.id == activeId }
    var kids by rememberSaveable(storage, activeId) { mutableStateOf(false) }
    var favorites by remember(storage) { mutableStateOf(prefs.getStringSet("titles:$storage", emptySet()).orEmpty()) }
    var allowed by remember(storage) { mutableStateOf(prefs.getStringSet("family:$storage", emptySet()).orEmpty()) }
    var recentType by remember(storage) { mutableStateOf(prefs.getString("type:$storage", null)) }
    fun ref(hit: SearchResponse) = java.util.UUID.nameUUIDFromBytes(hit.url.toByteArray()).toString()
    var details by remember(selected) { mutableStateOf(false) }
    val current = results
    val itemsToShow = remember(current, shelf, favorites, allowed, recentType) {
        val hits = current?.hits.orEmpty()
        when (shelf) {
            1 -> hits.filter { ref(it) in favorites }
            2 -> hits.filter { ref(it) in allowed }
            3 -> hits.filter { it.type?.name == recentType }
            else -> hits
        }
    }
    if (kids && active != null) {
        FamilySession(model, api, id, current?.hits.orEmpty().filter { ref(it) in allowed },
            onPlay, { kids = false })
        return
    }
    var spotlight by remember(itemsToShow) { mutableStateOf(itemsToShow.firstOrNull()) }
    Column(Modifier.fillMaxSize().padding(horizontal = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!categories.isNullOrEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                itemsIndexed(categories.orEmpty()) { i, name ->
                    CloudButton(name.ifBlank { "#${i + 1}" }, active = i == category) { category = i }
                }
            }
        }
        val label = when {
            failed -> if (id) "Provider tidak merespons. Coba muat ulang." else "Provider unavailable. Try reloading."
            categories?.isEmpty() == true -> if (id) "Tanpa katalog beranda. Gunakan Cari judul atau ganti provider."
                else "No home catalog. Search titles or switch provider."
            current == null -> if (id) "Memuat katalog…" else "Loading catalog…"
            current.hits.isEmpty() -> if (id) "Tidak ada judul di kategori ini." else "No titles in this category."
            else -> null
        }
        if (label != null) Text(label, color = secondary, fontSize = 15.sp)
        if (failed || current?.hits?.isEmpty() == true || categories?.isEmpty() == true)
            CloudButton(if (id) "Ganti provider" else "Switch provider", click = switch)
        if (page > 1 || current?.more == true) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page > 1) CloudButton("‹  ${page - 1}") { page-- }
                Text(if (id) "Halaman $page" else "Page $page", color = secondary, fontSize = 12.sp)
                if (current?.more == true) CloudButton("${page + 1}  ›") { page++ }
            }
        }
        if (current != null) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val tabs = if (id) listOf("Semua", "★ Favorit", "Keluarga", "Untuk Anda")
                    else listOf("All", "★ Favorites", "Family", "For you")
                itemsIndexed(tabs) { i, text -> CloudButton(text, active = shelf == i) { shelf = i } }
                if (shelf == 2 && itemsToShow.isNotEmpty() && active != null && locks[activeId] == true)
                    item { CloudButton(if (id) "Mulai sesi anak" else "Start kids session") { kids = true } }
            }
            if (itemsToShow.isEmpty() && current.hits.isNotEmpty()) {
                Text(if (id) "Belum ada judul yang cocok di halaman ini." else "No matching titles on this page.", color = secondary)
            }
            val hero = spotlight
            if (hero != null && !com.nuvio.tv.core.runtime.DeviceMemoryProfile.isLowRam &&
                !LocalContext.current.getSharedPreferences("tv_options", 0).getBoolean("saver", false)) {
                Box(Modifier.fillMaxWidth().height(94.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF132339))) {
                    androidx.compose.animation.Crossfade(targetState = hero.posterUrl, label = "posterWash") { url ->
                        AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Column(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xFF0C1829),
                        Color(0xE7142032), Color(0x381A3150)))).padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
                        Text(api.name + "   ·   " + categories.orEmpty().getOrNull(category).orEmpty(),
                            color = ice, fontSize = 12.sp, maxLines = 1)
                        Text(hero.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            LazyVerticalGrid(columns = GridCells.Adaptive(122.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp)) {
                items(itemsToShow) { hit ->
                    var focused by remember { mutableStateOf(false) }
                    val shape = RoundedCornerShape(15.dp)
                    Box(Modifier.fillMaxWidth().aspectRatio(0.69f).clip(shape).background(Color(0xFF172942))
                        .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else Color(0xFF2A384B), shape)
                        .onFocusChanged { focused = it.isFocused; if (it.isFocused) spotlight = hit }
                        .clickable { selected = hit }) {
                        AsyncImage(hit.posterUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Text(hit.name, modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF0050C18))))
                            .padding(start = 10.dp, end = 10.dp, top = 34.dp, bottom = 12.dp),
                            fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            color = if (focused) ice else Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    selected?.let { hit ->
        val token = ref(hit)
        if (details) CloudDetails(hit, api, model.runner, id, { details = false }) { route ->
            hit.type?.name?.let { recentType = it; prefs.edit().putString("type:$storage", it).apply() }
            selected = null
            onPlay(route)
        } else {
            val labels = buildList {
                add(if (id) "Lihat episode dan sumber" else "Episodes and sources")
                add((if (token in favorites) "− " else "+ ") + if (id) "Favorit" else "Favorites")
                add((if (token in allowed) "− " else "+ ") + if (id) "Keluarga" else "Family")
                add(if (id) "Ganti provider" else "Switch provider")
            }
            CloudList(hit.name, { selected = null }, labels) { action ->
                when (action) {
                    0 -> details = true
                    1 -> {
                        favorites = if (token in favorites) favorites - token else favorites + token
                        prefs.edit().putStringSet("titles:$storage", favorites).apply()
                    }
                    2 -> {
                        allowed = if (token in allowed) allowed - token else allowed + token
                        prefs.edit().putStringSet("family:$storage", allowed).apply()
                    }
                    else -> { selected = null; switch() }
                }
            }
        }
    }
}
