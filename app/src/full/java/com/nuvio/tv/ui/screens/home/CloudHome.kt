package com.nuvio.tv.ui.screens.home

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import com.nuvio.tv.ui.theme.NuvioTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.key.onPreviewKeyEvent
import android.view.KeyEvent
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.nuvio.tv.core.runtime.DeviceMemoryProfile
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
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
import com.nuvio.tv.LocalHomeProvider
import com.nuvio.tv.domain.model.ScraperInfo
import com.nuvio.tv.ui.components.LocalStartupLoadingState
import com.nuvio.tv.ui.screens.search.*
import com.nuvio.tv.ui.screens.player.CloudMark

private val ice = Color(0xFF89E4F8)
private val secondary = Color(0xFFACBBD3)

@Composable
internal fun CloudHome(onSearch: () -> Unit, onManage: () -> Unit, onPlay: (String) -> Unit,
    standard: @Composable () -> Unit) {
    val model: CloudBrowserModel = hiltViewModel()
    val safeMode by model.loader.safeMode.collectAsState()
    if (safeMode) {
        LaunchedEffect(model) { model.recentCatalogs.release() }
        standard()
        return
    }
    val profile by model.profiles.activeProfileId.collectAsState()
    val context = LocalContext.current
    val prefs = remember(profile) { context.getSharedPreferences("cloud_browser_$profile", 0) }
    val entries = model.sources.collectAsState(initial = null).value
    var key by remember(profile) { mutableStateOf(prefs.getString("home", "").orEmpty()) }
    if (entries == null) {
        Box(Modifier.fillMaxSize().background(NuvioTheme.palette.background), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }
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
    var loaded by remember(profile, source, retry) { mutableStateOf<List<MainAPI>?>(null) }
    val api = loaded?.getOrNull(index) ?: loaded?.firstOrNull()
    val providerSlot = LocalHomeProvider.current
    val ordinary = if (id) "Beranda standar" else "Standard home"
    fun select(value: String, position: Int) {
        key = value
        index = position
        prefs.edit().putString("home", value).putInt("homeIndex", position)
            .putString("source", value).putInt("api_$value", position).apply()
        picker = false
    }
    LaunchedEffect(profile, source, retry) {
        if (source != null) loaded = providerCall {
            val result = model.loader.loadExtension(source.id)
            if (result.isEmpty() && model.loader.failedToLink(source.id) &&
                model.loader.previousVersion(source.id) != null) {
                model.manager.rollbackCloud(source.id, source.version)
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(context, if (id) "Ekstensi dipulihkan. Pembaruan otomatis repo dijeda."
                        else "Extension restored. Repository auto-update paused.", android.widget.Toast.LENGTH_LONG).show()
                }
                model.loader.loadExtension(source.id)
            } else result
        }.orEmpty()
    }
    val immersive = com.nuvio.tv.LocalProviderBackdrop.current
    DisposableEffect(source, immersive) {
        immersive?.value = source != null
        onDispose { immersive?.value = false }
    }
    val topInset = LocalTopBarHeight.current
    Box(Modifier.fillMaxSize()) {
        val hideSelector = com.nuvio.tv.LocalCloudMenuHidden.current?.value == true && topInset == 0.dp
        val provider: @Composable () -> Unit = {
            var focus by remember { mutableStateOf(false) }
            val pill = RoundedCornerShape(50)
            Row(Modifier.widthIn(max = 180.dp).clip(pill)
                .background(if (focus) Color.White else Color(0x96122137))
                .border(1.dp, if (focus) Color.White else Color(0xFF395978), pill)
                .onFocusChanged { focus = it.isFocused }.clickable { picker = true }
                .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ProviderLogo(source)
                val ink = if (focus) Color.Black else Color.White
                if (source != null) {
                    val status = when (prefs.getInt("last_${source.id}", 0)) {
                        1 -> if (prefs.getLong("latency_${source.id}", 0) > 4000) Color(0xFFFFBB55) else Color(0xFF40CC96)
                        -1 -> Color(0xFFFF6060)
                        else -> Color.Gray
                    }
                    Box(Modifier.size(7.dp).clip(pill).background(status))
                }
                Text(api?.name ?: source?.name ?: "Provider", color = ink, fontSize = 13.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                androidx.compose.material3.Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp), tint = ink)
            }
        }
        val latestProvider = rememberUpdatedState(provider)
        DisposableEffect(providerSlot) {
            val render: @Composable () -> Unit = { latestProvider.value.invoke() }
            providerSlot?.value = render
            onDispose { if (providerSlot != null && providerSlot.value === render) providerSlot.value = null }
        }
        val hasMix = !prefs.getStringSet("pins", emptySet()).isNullOrEmpty()
        if (api == null && !hideSelector && (hasMix || source != null || providerSlot == null)) {
            Row(Modifier.align(Alignment.TopEnd).zIndex(3f).padding(top = topInset + 6.dp, end = 32.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (providerSlot == null) provider()
                if (hasMix) CloudButton("Mix") { mix = true }
                if (source != null) CloudButton(if (id) "Muat ulang" else "Reload") { retry++ }
            }
        }
        if (source == null) {
            standard()
        } else {
            val startup = LocalStartupLoadingState.current
            LaunchedEffect(startup) { startup?.complete = true }
            ReportDrawnWhen { loaded != null }
            if (api == null) {
                Text(if (loaded == null) "CloudStream…" else if (id) "Katalog tidak tersedia. Pilih provider lain."
                    else "Catalog unavailable. Choose another provider.", color = secondary, modifier = Modifier.align(Alignment.Center))
            } else androidx.compose.runtime.key(profile, source, api, index, retry) {
                ProviderShelf(api, model, prefs, source, profile, index, id, onPlay, if (providerSlot == null) provider else null, hasMix, { mix = true }, { picker = true }, {
                    key = prefs.getString("home", "").orEmpty()
                    index = prefs.getInt("homeIndex", 0)
                    retry++
                }) { ok, start ->
                    prefs.recordHealth(source.id, ok, start)
                }
            }
        }
    }
    if (mix) CloudMix(model, prefs, sources, "", id, { mix = false }, onPlay)
    if (picker) {
        ProviderDrawer(sources, repos.associate { it.id to it.name }, source, ordinary, id,
            { key -> model.loader.loadExtension(key).map { it.name } }, { model.recentCatalogs.clear(it, profile) }, prefs,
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
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal fun ProviderDrawer(sources: List<ScraperInfo>, repos: Map<String, String>, current: ScraperInfo?,
    ordinary: String, id: Boolean, providerNames: suspend (String) -> List<String>, clearCache: (String) -> Unit, prefs: android.content.SharedPreferences, onDismiss: () -> Unit, onManage: () -> Unit,
    onSelect: (String, Int) -> Unit) {
    var pins by remember { mutableStateOf(prefs.getStringSet("pins", emptySet()).orEmpty()) }
    var hidden by remember { mutableStateOf(prefs.getStringSet("muted", emptySet()).orEmpty()) }
    var first by remember { mutableStateOf(prefs.getString("priority", "")) }
    var actions by remember { mutableStateOf<ScraperInfo?>(null) }
    var search by remember { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }
    actions?.let { item ->
        CloudList(item.name, { actions = null }, listOf(
            (if (item.id in pins) "− " else "+ ") + if (id) "Favorit" else "Favorite",
            if (id) "Pindah ke atas" else "Move to top",
            if (item.id in hidden) (if (id) "Tampilkan" else "Show") else (if (id) "Sembunyikan" else "Hide"),
            if (id) "Bersihkan cache katalog" else "Clear catalog cache"
        )) { action ->
            when (action) {
                0 -> { pins = if (item.id in pins) pins - item.id else pins + item.id
                    prefs.edit().putStringSet("pins", pins).apply() }
                1 -> { first = item.id; prefs.edit().putString("priority", item.id).apply() }
                2 -> { hidden = if (item.id in hidden) hidden - item.id else hidden + item.id
                    prefs.edit().putStringSet("muted", hidden).apply() }
                3 -> clearCache(item.id)
            }
            actions = null
        }
    }
    var chosen by remember { mutableStateOf<ScraperInfo?>(null) }
    var names by remember(chosen) { mutableStateOf<List<String>?>(null) }
    if (search) CloudList("CloudStream", { search = false }, sources.map { it.name },
        hint = if (id) "Cari provider" else "Find provider") { chosen = sources[it]; search = false }
    val selection = chosen
    LaunchedEffect(selection) {
        if (selection != null) {
            val options = providerCall { providerNames(selection.id) }.orEmpty()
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
                    CloudButton(if (id) "Cari" else "Find") { search = true }
                    if (hidden.isNotEmpty()) CloudButton("…", active = showHidden) { showHidden = !showHidden }
                    CloudButton(if (id) "Kelola" else "Manage", click = onManage)
                }
                val available = repos.filterKeys { repo -> sources.any { it.repositoryId == repo } }
                val filters = listOf("" to if (id) "Semua" else "All") + available.map { it.key to it.value }
                var repoId by remember {
                    mutableStateOf(prefs.getString("repoFilter", "")?.takeIf { it in available }.orEmpty())
                }
                val filtered = sources.filter { (repoId !in available || it.repositoryId == repoId) &&
                    (showHidden || it.id !in hidden || it.id == current?.id) }
                    .sortedWith(compareByDescending<ScraperInfo> { it.id == first }.thenByDescending { it.id in pins })
                val options = listOf<ScraperInfo?>(null) + filtered
                val scope = rememberCoroutineScope()
                val last = remember { mutableStateMapOf<String, String>() }
                val target = last[repoId] ?: current?.id
                val start = options.indexOfFirst { it?.id.orEmpty() == target }.takeIf { it >= 0 }
                    ?: if (options.size > 1) 1 else 0
                val state = rememberLazyListState(start)
                val filterState = rememberLazyListState(filters.indexOfFirst { it.first == repoId }.coerceAtLeast(0))
                val rows = remember { mutableMapOf<String, FocusRequester>() }
                val chips = remember { mutableMapOf<String, FocusRequester>() }
                var lastChip by remember { mutableStateOf(repoId) }
                var crossing by remember { mutableStateOf<Int?>(null) }
                fun focusRow() {
                    scope.launch {
                        if (state.layoutInfo.visibleItemsInfo.none { it.index == start }) state.scrollToItem(start)
                        withFrameNanos { }
                        runCatching { rows[options[start]?.id.orEmpty()]?.requestFocus() }
                    }
                }
                fun focusFilter() {
                    scope.launch {
                        val i = filters.indexOfFirst { it.first == lastChip }.coerceAtLeast(0)
                        if (filterState.layoutInfo.visibleItemsInfo.none { it.index == i }) filterState.scrollToItem(i)
                        withFrameNanos { }
                        runCatching { chips[filters[i].first]?.requestFocus() }
                    }
                }
                if (available.size > 1) {
                    LazyRow(state = filterState, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        itemsIndexed(filters, key = { _, pair -> pair.first }) { _, (repo, label) ->
                            CloudButton(label, Modifier.focusRequester(remember(repo) { chips.getOrPut(repo) { FocusRequester() } })
                                .onFocusChanged { if (it.isFocused) lastChip = repo }
                                .onPreviewKeyEvent {
                                    val event = it.nativeKeyEvent
                                    if (event.keyCode != KeyEvent.KEYCODE_DPAD_DOWN) false else {
                                        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) focusRow()
                                        true
                                    }
                                }, active = repoId == repo) {
                                repoId = repo
                                prefs.edit().putString("repoFilter", repo).apply()
                            }
                        }
                    }
                }
                LazyColumn(Modifier.weight(1f), state = state, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    itemsIndexed(options, key = { _, entry -> entry?.id.orEmpty() }) { i, item ->
                        var focus by remember { mutableStateOf(false) }
                        val active = item?.id == current?.id
                        val ink = if (focus) Color.Black else Color.White
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (focus) Color.White else if (active) Color(0xFF284C71) else Color.Transparent)
                            .focusRequester(remember(item?.id) { rows.getOrPut(item?.id.orEmpty()) { FocusRequester() } })
                            .onPreviewKeyEvent {
                                val event = it.nativeKeyEvent
                                val step = when (event.keyCode) {
                                    KeyEvent.KEYCODE_DPAD_LEFT -> -1
                                    KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                                    else -> 0
                                }
                                val up = i == 0 && event.keyCode == KeyEvent.KEYCODE_DPAD_UP
                                if (available.size < 2 || (!up && step == 0)) false else {
                                    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                                        if (up) focusFilter() else {
                                            val column = filters.indexOfFirst { it.first == repoId }.coerceAtLeast(0)
                                            val next = filters[(column + step + filters.size) % filters.size].first
                                            crossing = i
                                            lastChip = next
                                            repoId = next
                                            prefs.edit().putString("repoFilter", next).apply()
                                        }
                                    }
                                    true
                                }
                            }
                            .onFocusChanged {
                                focus = it.isFocused
                                if (focus) last[repoId] = item?.id.orEmpty()
                            }
                            .combinedClickable(onLongClick = { if (item != null) actions = item },
                                onClick = { if (item == null) onSelect("", 0) else chosen = item })
                            .padding(9.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProviderLogo(item)
                            Column(Modifier.weight(1f)) {
                                Text(if (item != null && item.id in pins) "★  ${item.name}" else item?.name ?: ordinary, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                if (item != null) Text(listOfNotNull(prefs.health(item.id), repos[item.repositoryId], item.contentLanguage.firstOrNull(),
                                    prefs.getLong("success:${item.id}", 0L).takeIf { it > 0L }?.let {
                                        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(it))
                                    })
                                    .joinToString("  ·  "), color = if (focus) Color.DarkGray else secondary, maxLines = 1, fontSize = 11.sp)
                            }
                            Text(if (active) "✓" else "›", color = if (focus) Color.Black else ice)
                        }
                    }
                }
                var initial by remember { mutableStateOf(true) }
                LaunchedEffect(repoId) {
                    val index = (crossing ?: start).coerceIn(options.indices)
                    val focus = initial || crossing != null
                    if (available.size > 1) {
                        val chip = filters.indexOfFirst { it.first == repoId }.coerceAtLeast(0)
                        if (filterState.layoutInfo.visibleItemsInfo.none { it.index == chip }) filterState.scrollToItem(chip)
                    }
                    state.scrollToItem(index)
                    if (focus) {
                        withFrameNanos { }
                        if (runCatching { rows[options[index]?.id.orEmpty()]?.requestFocus() }.getOrNull() != true) focusFilter()
                    }
                    initial = false
                    crossing = null
                }
                if (selection != null) Text(if (names == null) "CloudStream…" else if (id) "Katalog tidak tersedia."
                    else "Catalog unavailable.", color = ice, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ProviderShelf(api: MainAPI, model: CloudBrowserModel, prefs: android.content.SharedPreferences, source: ScraperInfo, activeId: Int, slot: Int, id: Boolean, onPlay: (String) -> Unit, provider: (@Composable () -> Unit)?, hasMix: Boolean, openMix: () -> Unit, switch: () -> Unit, reload: () -> Unit, health: (Boolean, Long) -> Unit) {
    val sourceId = source.id
    val context = LocalContext.current.applicationContext
    val locale = LocalConfiguration.current.locales[0].toLanguageTag()
    val disk = remember(context) { lazy { CatalogDiskCache(context.cacheDir, DeviceMemoryProfile.isLowRam) } }
    var categories by remember { mutableStateOf<List<String>?>(null) }
    var selected by remember { mutableStateOf<SearchResponse?>(null) }
    val sections = remember { mutableStateMapOf<Int, ProviderSection>() }
    val scope = rememberCoroutineScope()
    // A provider can share mutable HTTP/session state between its categories.
    val gate = remember { Semaphore(1) }
    var categoryError by remember { mutableStateOf(false) }
    var categoryRetry by remember { mutableIntStateOf(0) }
    fun fetch(index: Int) {
        val label = categories?.getOrNull(index) ?: return
        val snapshot = CatalogSnapshotKey(activeId, sourceId, source.repositoryId, source.version,
            api.name, slot, index, label, locale)
        val key = CatalogKey(activeId, sourceId, api, index, label, snapshot)
        val generation = model.recentCatalogs.generation
        val current = sections[index] ?: model.recentCatalogs.get(key, android.os.SystemClock.elapsedRealtime())
        var previous = current ?: ProviderSection()
        if (previous.loading || (!previous.more && previous.rows.isNotEmpty() && !previous.stale)) return
        val first = if (previous.stale || previous.rows.isEmpty()) 1 else previous.next
        sections[index] = previous.copy(loading = true, failed = false)
        scope.launch {
            if (current == null) {
                val cached = withContext(CatalogDiskCache.io) {
                    disk.value.read(snapshot, System.currentTimeMillis())
                }
                if (cached != null && model.recentCatalogs.generation == generation) {
                    previous = cached
                    sections[index] = cached.copy(loading = true)
                }
            }
            val start = android.os.SystemClock.elapsedRealtime()
            val batch = recoverCatalog(first) { page ->
                gate.withPermit { loadProviderBatch(api, index, page) }
            }
            if (first == 1 || batch == null || batch.usable) health(batch?.usable == true, start)
            val updated = previous.afterRequest(batch)
            sections[index] = updated
            if (first == 1 && batch?.usable == true && model.recentCatalogs.generation == generation) {
                model.recentCatalogs.save(key, updated, android.os.SystemClock.elapsedRealtime())
                withContext(CatalogDiskCache.io) {
                    disk.value.save(snapshot, updated, System.currentTimeMillis())
                }
            }
        }
    }
    LaunchedEffect(api, categoryRetry) {
        categoryError = false
        categories = null
        val names = providerCall {
            if (api.hasMainPage) api.mainPage.map { it.name }.ifEmpty { listOf(api.name) } else emptyList()
        }
        categoryError = names == null
        categories = names.orEmpty()
    }
    val storage = "$sourceId/${api.name}"
    var shelf by rememberSaveable { mutableIntStateOf(0) }
    val locks by model.profileLocks.pinEnabled.collectAsState(initial = emptyMap())
    val profiles by model.profiles.profiles.collectAsState()
    val active = profiles.find { it.id == activeId }
    var kids by rememberSaveable(storage, activeId) { mutableStateOf(false) }
    var favorites by remember(storage) { mutableStateOf(prefs.getStringSet("titles:$storage", emptySet()).orEmpty()) }
    var allowed by remember(storage) { mutableStateOf(prefs.getStringSet("family:$storage", emptySet()).orEmpty()) }
    var recentType by remember(storage) { mutableStateOf(prefs.getString("type:$storage", null)) }
    fun ref(hit: SearchResponse) = java.util.UUID.nameUUIDFromBytes(hit.url.toByteArray()).toString()
    val names = categories.orEmpty()
    var customize by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val observer = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, field ->
            if (field?.startsWith("resume:") == true) revision++
        }
        prefs.registerOnSharedPreferenceChangeListener(observer)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(observer) }
    }
    val (watchEntries, history) = remember(revision, prefs) {
        val snapshot = prefs.all
        val latest = mutableMapOf<String, Long>()
        val entries = mutableListOf<WatchEntry>()
        for ((key, value) in snapshot) {
            if (!key.startsWith("resume:")) continue
            val mark = CloudMark.parse(value as? String) ?: continue
            val prefix = key.substringBeforeLast(':').substringBeforeLast(':') + ":"
            latest[prefix] = maxOf(latest[prefix] ?: 0L, mark.time)
            val label = snapshot["label:$key"] as? String ?: continue
            if (label.isNotBlank()) entries += WatchEntry(key, label, mark)
        }
        entries.sortedByDescending { it.mark.time } to latest
    }
    var savedTitle by remember { mutableStateOf<WatchEntry?>(null) }
    var resumeHit by remember { mutableStateOf<Pair<SearchResponse, String>?>(null) }
    resumeHit?.let { (hit, bookmark) ->
        CloudDetails(hit, api, model.runner, id, { resumeHit = null }, bookmark) { route ->
            resumeHit = null
            onPlay(route)
        }
    }
    savedTitle?.let { entry ->
        ResumeLookup(api, entry, id, { savedTitle = null }, {
            prefs.edit().remove(entry.key).remove("label:${entry.key}").apply()
            savedTitle = null
        }, { savedTitle = null; switch() }) {
            resumeHit = it to entry.key
            savedTitle = null
        }
    }
    val visible = remember(customize, names) {
        val hidden = prefs.getStringSet("hidden:$storage", emptySet()).orEmpty()
        categoryOrder(prefs, storage, names.size).filterNot { it.toString() in hidden }
    }
    val loadedRows = visible.flatMap { sections[it]?.rows.orEmpty() }
    val loadedHits = remember(loadedRows) { loadedRows.flatMap { it.hits }.distinctBy { it.url } }
    val family = remember(loadedHits, allowed) { loadedHits.filter { ref(it) in allowed } }
    if (kids && active != null) {
        FamilySession(model, api, id, family, onPlay, { kids = false })
        return
    }
    val continuing = remember(history, loadedHits) {
        loadedHits.mapNotNull { hit -> history[hit.progressPrefix()]?.let { it to hit } }
            .sortedByDescending { it.first }.map { it.second }
    }
    val filtered = remember(loadedHits, shelf, favorites, family, recentType, continuing) {
        when (shelf) {
            1 -> loadedHits.filter { ref(it) in favorites }
            2 -> family
            4 -> continuing
            3 -> loadedHits.filter { recentType != null && it.type?.name == recentType }
            else -> emptyList()
        }
    }
    var focusedHit by remember(shelf) { mutableStateOf<SearchResponse?>(null) }
    val highlights = remember(loadedHits, filtered, shelf) {
        (if (shelf == 0) loadedHits else filtered).take(8)
    }
    var slide by remember(highlights) { mutableIntStateOf(0) }
    var onPoster by remember { mutableStateOf(false) }
    val menuHidden = com.nuvio.tv.LocalCloudMenuHidden.current
    val rails = rememberLazyListState()
    DisposableEffect(menuHidden) { onDispose { menuHidden?.value = false } }
    val hideMenu by remember { derivedStateOf { rails.firstVisibleItemIndex > 0 && onPoster } }
    LaunchedEffect(hideMenu) { menuHidden?.value = hideMenu }
    val hero = if (onPoster && focusedHit != null) focusedHit else highlights.getOrNull(slide)
    val options = LocalContext.current.getSharedPreferences("tv_options", 0)
    val saver = options.getBoolean("saver", false)
    val interval = options.getInt("interval", if (DeviceMemoryProfile.isLowRam) 14 else 9)
    val autoRotate = com.nuvio.tv.core.runtime.TvPerformance.current(context).autoRotate
    LaunchedEffect(highlights, onPoster, selected, customize, saver, autoRotate, interval) {
        if (autoRotate && !saver && !onPoster && selected == null && !customize && highlights.size > 1 &&
            prefs.getBoolean("rotate", true)) {
            while (true) {
                kotlinx.coroutines.delay(interval.coerceIn(6, 30) * 1000L)
                slide = (slide + 1) % highlights.size
            }
        }
    }
    if (customize) CatalogSettings(prefs, storage, names, id, {
        customize = false
        shelf = 0
        focusedHit = null
    }, reload)
    val inset = LocalTopBarHeight.current
    val tabs = if (id) listOf("Semua", "★ Favorit", "Keluarga", "Untuk Anda", "Lanjut nonton")
        else listOf("All", "★ Favorites", "Family", "For you", "Continue watching")
    Box(Modifier.fillMaxSize().background(NuvioTheme.palette.background)) {
        if (!saver && hero?.posterUrl != null) {
            val art = Modifier.fillMaxWidth(0.69f).fillMaxHeight(0.75f).align(Alignment.TopEnd)
            if (DeviceMemoryProfile.isLowRam) {
                AsyncImage(hero.posterUrl, null, art, contentScale = ContentScale.Crop)
            } else {
                androidx.compose.animation.Crossfade(targetState = hero.posterUrl, modifier = art,
                    label = "cloudArt") { url ->
                    AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        Box(Modifier.fillMaxSize()
            .background(Brush.horizontalGradient(0f to NuvioTheme.palette.background, 0.32f to NuvioTheme.palette.background, 1f to NuvioTheme.palette.background.copy(alpha = .14f)))
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.37f to NuvioTheme.palette.background.copy(alpha = .34f),
                0.68f to NuvioTheme.palette.background, 1f to NuvioTheme.palette.background)))
        Column(Modifier.fillMaxSize().padding(top = inset + 4.dp)) {
            Column(Modifier.fillMaxWidth(0.8f).padding(horizontal = 32.dp, vertical = 6.dp)) {
                Text(hero?.type?.name ?: api.name, color = ice, fontSize = 12.sp, maxLines = 1)
                Text(hero?.name ?: api.name, color = Color.White, fontWeight = FontWeight.Bold,
                    fontSize = 25.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth().padding(start = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                provider?.invoke()
                val contentFocus = LocalContentFocusRequester.current
                LazyRow(Modifier.weight(1f).then(if (contentFocus == FocusRequester.Default) Modifier
                    else Modifier.focusRequester(contentFocus)), contentPadding = PaddingValues(start = 8.dp, end = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (hasMix) item { CloudButton("Mix", click = openMix) }
                    itemsIndexed(tabs) { i, label -> CloudButton(label, active = shelf == i) {
                        shelf = i; scope.launch { rails.scrollToItem(0) }
                    } }
                    item { CloudButton(if (id) "Atur beranda" else "Customize") { customize = true } }
                    if (shelf == 2 && family.isNotEmpty() && active != null && locks[activeId] == true)
                        item { CloudButton(if (id) "Mulai sesi anak" else "Start kids session") { kids = true } }
                    item { CloudButton(if (id) "Muat ulang" else "Reload", click = reload) }
                }
            }
            if (shelf == 4 && watchEntries.isNotEmpty()) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    itemsIndexed(watchEntries, key = { _, entry -> entry.key }) { _, entry ->
                        CloudButton(entry.label(), Modifier.fillMaxWidth()) { savedTitle = entry }
                    }
                }
            } else if (categoryError) {
                Text(if (id) "Daftar kategori gagal dimuat." else "Could not load categories.",
                    color = secondary, modifier = Modifier.padding(24.dp))
                CloudButton(if (id) "Coba lagi" else "Retry") { categoryRetry++ }
            } else if (names.isEmpty()) {
                Text(if (categories == null) "CloudStream…" else if (id) "Provider ini hanya mendukung pencarian. Gunakan Cari judul."
                    else "No home catalog. Use Search titles.", color = secondary, modifier = Modifier.padding(32.dp))
                if (categories != null) CloudButton(if (id) "Ganti provider" else "Switch provider", click = switch)
            } else key(shelf) {
                LazyColumn(state = rails, modifier = Modifier.fillMaxSize().onFocusChanged { onPoster = it.hasFocus },
                    contentPadding = PaddingValues(top = 10.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (shelf != 0) {
                        item {
                            if (filtered.isEmpty()) Text(if (id) "Belum ada judul yang cocok dalam katalog yang dimuat."
                                else "No matching titles in loaded catalogs.", color = secondary, modifier = Modifier.padding(32.dp))
                            else MovieRail(ProviderRow(tabs[shelf], filtered), { focusedHit = it }, { selected = it })
                        }
                    } else {
                        if (options.getBoolean("featured", false) && highlights.isNotEmpty()) item(key = "featured") {
                            val picks = highlights.take(5)
                            FeaturedCard(picks.map { FeatureSlide(it.name, it.posterUrl, it.type?.name ?: api.name) },
                                Modifier.padding(horizontal = 32.dp).height(176.dp),
                                changed = { i, focused -> if (focused) focusedHit = picks[i] }) { selected = picks[it] }
                        }
                        if (continuing.isNotEmpty()) item(key = "resume") {
                            MovieRail(ProviderRow(tabs[4], continuing), { focusedHit = it }, { selected = it })
                        }
                        if (visible.isEmpty()) item {
                            CloudButton(if (id) "Tampilkan kategori" else "Show categories") { customize = true }
                        }
                        visible.forEach { index ->
                            val label = names[index]
                            val section = sections[index]
                            if (section == null || section.rows.isEmpty()) {
                                item(key = "placeholder-$index") {
                                    LaunchedEffect(index) { if (sections[index] == null) fetch(index) }
                                    Column(Modifier.padding(horizontal = 32.dp).heightIn(min = 82.dp)) {
                                        Text(label.ifBlank { api.name }, color = Color.White, fontSize = 16.sp, maxLines = 1)
                                        when {
                                            section?.loading == true -> Text(if (id) "Memuat…" else "Loading…", color = secondary)
                                            section?.failed == true || section?.more == false -> {
                                                val message = if (section?.failed == true) {
                                                    if (id) "Gagal memuat kategori" else "Category unavailable"
                                                } else if (id) "Kategori kosong" else "Empty category"
                                                CloudButton(message + if (id) "  ·  Coba lagi" else "  ·  Retry") { fetch(index) }
                                            }
                                            else -> Text(if (id) "Memuat…" else "Loading…", color = secondary)
                                        }
                                    }
                                }
                            } else {
                                section.rows.forEach { row ->
                                    item(key = "$index/${row.name}") {
                                        if (section.stale && row === section.rows.first()) {
                                            if (section.loading) Text(if (id) "Memperbarui katalog…" else "Refreshing catalog…",
                                                color = secondary, modifier = Modifier.padding(horizontal = 32.dp))
                                            else CloudButton(if (id) "Katalog tersimpan  ·  Coba lagi" else "Cached catalog  ·  Retry",
                                                Modifier.padding(horizontal = 32.dp)) { fetch(index) }
                                        }
                                        MovieRail(row, { focusedHit = it }, { selected = it },
                                            loading = section.loading, retry = section.failed && !section.stale,
                                            more = section.more && !section.stale, fetch = { fetch(index) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    selected?.let { hit ->
        val token = ref(hit)
        CloudDetails(hit, api, model.runner, id, { selected = null }, actions = {
            CloudButton((if (token in favorites) "− " else "+ ") + if (id) "Favorit" else "Favorites") {
                favorites = if (token in favorites) favorites - token else favorites + token
                prefs.edit().putStringSet("titles:$storage", favorites).apply()
            }
            CloudButton((if (token in allowed) "− " else "+ ") + if (id) "Keluarga" else "Family") {
                allowed = if (token in allowed) allowed - token else allowed + token
                prefs.edit().putStringSet("family:$storage", allowed).apply()
            }
            CloudButton(if (id) "Ganti provider" else "Switch provider") { selected = null; switch() }
        }, related = { selected = it }) { route ->
            hit.type?.name?.let { recentType = it; prefs.edit().putString("type:$storage", it).apply() }
            selected = null
            onPlay(route)
        }
    }
}

@Composable
private fun MovieRail(row: ProviderRow, focus: (SearchResponse) -> Unit, select: (SearchResponse) -> Unit,
    loading: Boolean = false, retry: Boolean = false, more: Boolean = false, fetch: () -> Unit = {}) {
    val width = LocalContext.current.getSharedPreferences("tv_options", 0).getInt("poster", 120).coerceIn(90, 154)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(row.name, fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 32.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 32.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(row.hits, key = { _, hit -> hit.url }) { index, hit ->
                var focused by remember { mutableStateOf(false) }
                LaunchedEffect(focused, hit.url) {
                    if (focused) {
                        focus(hit)
                        if (more && !loading && !retry && index >= row.hits.size - 3) fetch()
                    }
                }
                val scale by androidx.compose.animation.core.animateFloatAsState(
                    if (focused) 1.045f else 1f, label = "posterFocus")
                val shape = RoundedCornerShape(13.dp)
                Box(Modifier.width(width.dp).height((width * 1.43f).dp).graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(shape).background(Color(0xFF1B2A3F))
                    .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else Color(0x302F5273), shape)
                    .onFocusChanged { focused = it.isFocused }.clickable { select(hit) }) {
                    AsyncImage(hit.posterUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Text(hit.name, modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFA040B15))))
                        .padding(start = 9.dp, end = 9.dp, top = 26.dp, bottom = 10.dp),
                        fontSize = 12.sp, color = if (focused) ice else Color.White, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
            }
            if (retry) item { CloudButton("↻", click = fetch) }
            else if (loading) item { Text("…", color = secondary) }
        }
    }
}

private data class WatchEntry(val key: String, val title: String, val mark: CloudMark) {
    val prefix get() = key.substringBeforeLast(':').substringBeforeLast(':') + ":"
    fun label(): String {
        val season = key.substringBeforeLast(':').substringAfterLast(':')
        val episode = key.substringAfterLast(':')
        val suffix = if (episode == "0") "" else "  S$season E$episode"
        return "▶  ${mark.percent}%    $title$suffix"
    }
}

@Composable
private fun ResumeLookup(api: MainAPI, entry: WatchEntry, id: Boolean, close: () -> Unit,
    forget: () -> Unit, switch: () -> Unit, play: (SearchResponse) -> Unit) {
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(searching) {
        if (!searching) return@LaunchedEffect
        val found = providerCall {
            browseCloud(api, entry.title, 0, 1).hits.firstOrNull { it.progressPrefix() == entry.prefix }
        }
        if (found == null) {
            searching = false
            failed = true
        } else play(found)
    }
    val action = when {
        searching -> if (id) "Mencari…" else "Searching…"
        failed -> if (id) "Belum cocok · Coba lagi" else "No match · Retry"
        else -> (if (id) "Cari di " else "Find on ") + api.name
    }
    CloudList(entry.label(), close, listOf(action, if (id) "Ganti provider" else "Switch provider",
        if (id) "Hapus dari riwayat" else "Remove from history")) {
        when (it) {
            0 -> searching = true
            1 -> switch()
            2 -> forget()
        }
    }
}
