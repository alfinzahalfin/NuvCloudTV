package com.nuvio.tv.ui.screens.plugin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.domain.model.*
import com.nuvio.tv.ui.screens.search.CloudBrowserModel
import com.nuvio.tv.ui.screens.search.CloudButton
import com.nuvio.tv.ui.screens.search.CloudList
import kotlinx.coroutines.*

private val muted = Color(0xFFA8B6CB)
private val mint = Color(0xFF70E5C2)
private val panel: Color @Composable get() = com.nuvio.tv.ui.theme.NuvioTheme.palette.surface

internal data class ExtensionCard(
    val repo: PluginRepository,
    val entry: ExternalPluginEntry?,
    val installed: ScraperInfo?
) {
    val key = entry?.let { "${repo.id}:${it.internalName}" } ?: requireNotNull(installed).id
    val name = entry?.name ?: installed?.name.orEmpty()
    val language = entry?.language ?: installed?.contentLanguage?.firstOrNull() ?: "—"
    val types = entry?.tvTypes ?: installed?.supportedTypes.orEmpty()
    val update = entry != null && installed != null && entry.version > (installed.version.toIntOrNull() ?: 0)
    fun matches(type: Int): Boolean = when (type) {
        0 -> true
        1 -> types.any { it.contains("movie", true) }
        2 -> types.any { it.equals("tv", true) || it.contains("series", true) }
        3 -> types.any { it.contains("anime", true) }
        4 -> types.any { it.contains("live", true) }
        else -> (1..4).none { matches(it) }
    }
}

internal fun extensionCards(repos: List<PluginRepository>, installed: List<ScraperInfo>): List<ExtensionCard> {
    val local = installed.associateBy { it.id }.toMutableMap()
    return repos.flatMap { repo ->
        val known = repo.catalog.distinctBy { it.internalName }.map {
            ExtensionCard(repo, it, local.remove("${repo.id}:${it.internalName}"))
        }
        known + local.values.filter { it.repositoryId == repo.id }.map { ExtensionCard(repo, null, it) }
    }.sortedBy { it.name.lowercase() }
}

@Composable
internal fun CloudCatalog(state: PluginUiState, vm: PluginViewModel, more: () -> Unit,
    browse: () -> Unit, addons: () -> Unit, remove: (PluginRepository) -> Unit) {
    val model: CloudBrowserModel = hiltViewModel()
    val manager = model.manager
    val safeMode by model.loader.safeMode.collectAsState()
    val profile by model.profiles.activeProfileId.collectAsState()
    val context = LocalContext.current
    val id = LocalConfiguration.current.locales[0].language in listOf("in", "id")
    fun t(ind: String, en: String) = if (id) ind else en
    val prefs = remember(profile) { context.getSharedPreferences("cloud_browser_$profile", 0) }
    var pins by remember(profile) { mutableStateOf(prefs.getStringSet("pins", emptySet()).orEmpty()) }
    val repos = state.repositories.filter { it.type == RepositoryType.EXTERNAL_DEX }
    val cards = remember(repos, state.scrapers, vm.isReadOnly) {
        extensionCards(repos, state.scrapers).filter { !vm.isReadOnly || it.installed != null }
    }
    var checks by remember { mutableStateOf<List<ExtensionCard>?>(null) }
    if (!safeMode) checks?.let { sample -> ProviderChecks(sample, model, prefs, id) { checks = null } }
    val languages = cards.map { it.language }.distinct().sorted()
    var url by remember { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var repoId by rememberSaveable { mutableStateOf("") }
    var lang by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableIntStateOf(0) }
    var status by rememberSaveable { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var providers by remember { mutableStateOf<List<String>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val chosen = cards.find { it.key == selected }
    val repo = repos.find { it.id == repoId }
    val language = lang.takeIf { it in languages }.orEmpty()
    val visible = cards.filter { card ->
        (repo == null || card.repo.id == repo.id) && (language.isEmpty() || card.language == language) &&
            card.name.contains(query.trim(), true) && card.matches(type) &&
            when (status) { 1 -> card.installed != null; 2 -> card.update; else -> true }
    }
    fun work(task: suspend () -> String) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try { message = task() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = t("Proses gagal. Periksa koneksi dan status kartu.", "Failed. Check connection and card status.") }
            finally { busy = false }
        }
    }
    val allRepos = t("Semua repo", "All repos")
    val allLang = t("Semua bahasa", "All languages")
    val installed = t("Terpasang", "Installed")
    val updates = t("Pembaruan", "Updates")
    val all = t("Semua", "All")
    val install = t("Pasang", "Install")
    val update = t("Perbarui", "Update")
    val cancel = t("Batal", "Cancel")
    val open = t("Pilih provider", "Choose provider")
    val uninstall = t("Copot", "Uninstall")
    val loaded = cards.sumOf { model.loader.loadedProviderCount(it.key) }
    val span: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    LazyVerticalGrid(columns = GridCells.Adaptive(200.dp), modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 40.dp)) {
        item(span = span) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { CloudButton("CloudStream", active = true) { repoId = ""; lang = ""; query = ""; status = 0; type = 0 } }
                item { CloudButton("Stremio", click = addons) }
                if (!vm.isReadOnly) item {
                    val label = if (safeMode) t("Mode aman: aktif", "Plugin Safe Mode: on")
                        else t("Mode aman: nonaktif", "Plugin Safe Mode: off")
                    CloudButton(label, active = safeMode) { dialog = "safeMode" }
                }
                if (!safeMode && state.pluginsEnabled && !vm.isReadOnly) item {
                    CloudButton(t("Tes provider", "Test providers")) {
                        checks = cards.filter { it.repo.enabled && it.installed?.enabled == true }
                    }
                }
                item { CloudButton(t("Pengaturan & QR", "Settings & QR"), click = more) }
                if (!vm.isReadOnly) item {
                    CloudButton(if (state.pluginsEnabled) t("Plugin aktif", "Plugins on") else t("Plugin nonaktif", "Plugins off"),
                        active = state.pluginsEnabled) { vm.onEvent(PluginUiEvent.SetPluginsEnabled(!state.pluginsEnabled)) }
                }
            }
        }
        if (safeMode) item(span = span) {
            Text(t("Mode aman: ekstensi CloudStream dijeda untuk semua profil. Mulai ulang aplikasi untuk menghentikan kode yang sudah berjalan. Nonaktifkan mode aman untuk melanjutkan.",
                "Plugin Safe Mode: CloudStream extensions are paused for all profiles. Restart the app to stop code already running. Turn off Safe Mode to resume."),
                color = mint, fontSize = 14.sp)
        }
        item(span = span) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(t("Ekstensi", "Extensions"), fontWeight = FontWeight.Bold, color = Color.White, fontSize = 23.sp)
                    val count = cards.count { it.installed != null }
                    Text(t("${cards.size} tersedia   ·   $count terpasang   ·   $loaded provider dimuat",
                        "${cards.size} available   ·   $count installed   ·   $loaded providers loaded"), color = muted, fontSize = 12.sp)
                }
                val pending = cards.count { it.update }
                if (pending != 0) CloudButton("↑ $pending") { status = 2 }
                if (!vm.isReadOnly && repos.isNotEmpty()) {
                    CloudButton(t("Cek versi", "Check versions")) {
                        work { repos.forEach { manager.refreshRepository(it.id).getOrThrow() }; t("Daftar diperbarui", "List refreshed") }
                    }
                    CloudButton(t("Perbarui semua", "Update all")) {
                        work {
                            var count = 0
                            for (r in repos) {
                                manager.refreshRepository(r.id).getOrThrow()
                                count += manager.installCloud(r.id, updatesOnly = true)
                            }
                            "$updates · $count"
                        }
                    }
                }
            }
        }
        if (!vm.isReadOnly) item(span = span) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.nuvio.tv.ui.components.RemoteTextField(url, t("URL repositori atau shortcode", "Repository URL or shortcode"), Modifier.weight(1f)) { url = it }
                    CloudButton(t("+ Tambah repo", "+ Add repo")) {
                        if (!state.isAddingRepo && url.isNotBlank() && !busy) {
                            vm.onEvent(PluginUiEvent.AddRepository(url.trim()))
                            url = ""
                        }
                    }
                }
                Text(t("Ekstensi menjalankan kode di TV. Pasang hanya dari sumber tepercaya.",
                    "Extensions run code on your TV. Install only from trusted sources."), color = muted, fontSize = 11.sp)
            }
        }
        if (busy || state.isAddingRepo || message.isNotBlank()) item(span = span) {
            Text(if (busy || state.isAddingRepo) t("Memproses…", "Working…") else message, color = mint, fontSize = 13.sp)
        }
        items(repos, key = { "repo/" + it.id }, span = { GridItemSpan(maxLineSpan) }) { r ->
            Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(15.dp)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(r.url.substringBefore('?'), color = muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                CloudButton("${cards.count { it.repo.id == r.id && it.installed != null }} / ${r.scraperCount}", active = repo == r) {
                    repoId = if (repo == r) "" else r.id
                }
                if (!vm.isReadOnly) {
                    CloudButton(if (r.autoUpdateInstalled) "Auto ✓" else "Auto –", active = r.autoUpdateInstalled) {
                        if (!busy) { selected = r.id; dialog = "auto" }
                    }
                    CloudButton(t("Pasang semua", "Install all")) {
                        if (!busy) { selected = r.id; dialog = "batch" }
                    }
                    CloudButton(t("Hapus", "Remove")) { if (!busy) remove(r) }
                }
            }
        }
        if (repos.isNotEmpty()) {
            item(span = span) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.nuvio.tv.ui.components.RemoteTextField(query, t("Cari ekstensi", "Filter extensions"), Modifier.weight(1f)) { query = it }
                    CloudButton(repo?.name ?: allRepos, Modifier.widthIn(max = 150.dp), repo != null) { dialog = "repo" }
                    CloudButton(language.ifEmpty { allLang }, Modifier.widthIn(max = 130.dp), language.isNotBlank()) { dialog = "lang" }
                    listOf(all, installed, updates).forEachIndexed { i, label ->
                        CloudButton(label, active = status == i) { status = i }
                    }
                }
            }
            item(span = span) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(t("Semua jenis", "All types"), t("Film", "Movies"), "TV", "Anime", "Live", t("Lainnya", "Other"))
                        .forEachIndexed { i, label -> item { CloudButton(label, active = type == i) { type = i } } }
                }
            }
            if (visible.isEmpty()) item(span = span) {
                Text(t("Tidak ada hasil. Ubah filter atau cek versi.", "No results. Change filters or check versions."), color = muted)
            }
        }
        items(visible, key = { it.key }) { card ->
            var focus by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(16.dp)
            val local = card.installed
            val version = card.entry?.version?.toString() ?: local?.version.orEmpty()
            val warning = if (local != null) model.loader.apiWarning(card.key) else null
            val label = when {
                (card.entry?.apiVersion ?: 1) > 1 -> t("Periksa versi API", "Check API version")
                warning != null -> t("Cek API · $warning", "Check API · $warning")
                local == null -> "+ $install"
                card.update -> "$update   v${local.version} → v$version"
                !local.enabled -> t("Nonaktif", "Disabled")
                else -> "✓  $installed"
            }
            Column(Modifier.fillMaxWidth().height(144.dp).clip(shape)
                .background(if (focus) Color(0xFF23486A) else panel)
                .border(if (focus) 2.dp else 1.dp, if (focus) Color.White else Color(0xFF293341), shape)
                .onFocusChanged { focus = it.isFocused }
                .clickable { if (!busy) { selected = card.key; dialog = "card" } }.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2C4865)),
                        contentAlignment = Alignment.Center) {
                        Text(card.name.take(1), color = Color.White, fontWeight = FontWeight.Bold)
                        AsyncImage((card.entry?.iconUrl ?: local?.logo)?.replace("%size%", "96"), null, Modifier.fillMaxSize())
                    }
                    Column {
                        Text(card.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${card.language} · v$version · ${card.repo.name}", color = muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(card.entry?.description ?: local?.description.orEmpty(), fontSize = 11.sp,
                    color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(card.types.joinToString("   ·   "), color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.weight(1f))
                Text((if (card.key in pins) "★  " else "") + label, color = if (card.update) Color(0xFFFFD483) else mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    val close = { dialog = "" }
    fun choose(key: String, index: Int) {
        context.getSharedPreferences("cloud_browser_$profile", 0).edit()
            .putString("source", key).putInt("api_$key", index).apply()
        close()
        browse()
    }
    when (dialog) {
        "safeMode" -> {
            val prompt = if (safeMode) t("Lanjutkan ekstensi CloudStream untuk semua profil?", "Resume CloudStream extensions for all profiles?")
                else t("Jeda ekstensi CloudStream untuk semua profil tanpa menghapus data?", "Pause CloudStream extensions for all profiles without deleting data?")
            val action = if (safeMode) t("Nonaktifkan mode aman", "Turn off Plugin Safe Mode")
                else t("Aktifkan mode aman", "Turn on Plugin Safe Mode")
            CloudList(prompt, close, listOf(cancel, action)) { i ->
                close()
                if (i == 1 && !vm.isReadOnly) {
                    checks = null
                    model.loader.setSafeMode(!safeMode)
                }
            }
        }
        "lang" -> CloudList(allLang, close, listOf(allLang) + languages) { lang = languages.getOrNull(it - 1).orEmpty(); close() }
        "repo" -> CloudList(allRepos, close, listOf(allRepos) + repos.map { it.name }) { repoId = repos.getOrNull(it - 1)?.id.orEmpty(); close() }
        "auto" -> repos.find { it.id == selected }?.let { r ->
            val label = if (r.autoUpdateInstalled) t("Matikan pembaruan otomatis", "Disable auto updates")
                else t("Percayai repo dan perbarui otomatis ekstensi aktif", "Trust repo and auto-update enabled extensions")
            CloudList(r.name, close, listOf(cancel, label)) { i ->
                close()
                if (i == 1 && !vm.isReadOnly) work { manager.setCloudUpdates(r.id, !r.autoUpdateInstalled); r.name }
            }
        }
        "batch" -> repos.find { it.id == selected }?.let { r ->
            CloudList("${r.name} · ${r.scraperCount}", close, listOf(cancel, t("Pasang semua ekstensi", "Install all extensions"))) { i ->
                close()
                if (i == 1) work {
                    if (r.catalog.isEmpty()) manager.refreshRepository(r.id).getOrThrow()
                    "$installed · ${manager.installCloud(r.id)}"
                }
            }
        }
        "rollback" -> chosen?.let { card ->
            CloudList(t("Auto update repo ini akan dimatikan", "Auto update for this repo will be turned off"), close,
                listOf(cancel, t("Pulihkan versi sebelumnya", "Restore previous version"))) { i ->
                close()
                if (i == 1 && !vm.isReadOnly) work {
                    manager.rollbackCloud(card.key)
                    model.recentCatalogs.clear(card.key)
                    t("Dipulihkan. Buka ulang aplikasi.", "Restored. Restart the app.")
                }
            }
        }
        "remove" -> chosen?.let { card ->
            CloudList(card.name, close, listOf(cancel, uninstall)) { i ->
                close()
                if (i == 1 && !vm.isReadOnly) work { manager.uninstallCloud(card.key); "$uninstall · ${card.name}" }
            }
        }
        "providers" -> if (!safeMode) chosen?.let { card ->
            CloudList(card.name, close, providers) { i -> choose(card.key, i) }
        }
        "card" -> chosen?.let { card ->
            val local = card.installed
            val actions = mutableListOf<Pair<String, () -> Unit>>()
            if (!safeMode && local != null && local.enabled && state.pluginsEnabled) actions.add(open to {
                work {
                    val names = com.nuvio.tv.ui.screens.search.providerCall {
                        model.loader.loadExtension(card.key).map { it.name }
                    }.orEmpty()
                    if (names.isEmpty()) t("Tidak ada provider katalog atau gagal dimuat.", "No catalog provider or load failed.")
                    else {
                        providers = names
                        dialog = "providers"
                        ""
                    }
                }
            })
            if (local != null) {
                if (!safeMode && state.pluginsEnabled && local.enabled && card.repo.enabled && !vm.isReadOnly) {
                    actions.add(t("Tes provider & DNS", "Provider test & DNS") to { checks = listOf(card) })
                }
                val pinned = card.key in pins
                actions.add((if (pinned) t("Hapus favorit", "Unpin") else t("★ Favorit", "★ Favorite")) to {
                    pins = if (pinned) pins - card.key else pins + card.key
                    prefs.edit().putStringSet("pins", pins).apply()
                })
            }
            if (!vm.isReadOnly) {
                if (local == null || card.update) actions.add((if (local == null) install else update) to {
                    work {
                        manager.installCloud(card.repo.id, requireNotNull(card.entry).internalName)
                        model.loader.apiWarning(card.key)?.let { t("API mungkin tidak tersedia · $it", "API may be missing · $it") }
                            ?: "$installed · ${card.name}"
                    }
                })
                if (local != null) {
                    if (!state.pluginsEnabled) actions.add(t("Aktifkan plugin", "Enable plugins") to {
                        vm.onEvent(PluginUiEvent.SetPluginsEnabled(true))
                    })
                    actions.add((if (local.enabled) t("Nonaktifkan", "Disable") else t("Aktifkan", "Enable")) to {
                        vm.onEvent(PluginUiEvent.ToggleScraper(card.key, !local.enabled))
                    })
                    model.loader.previousVersion(card.key)?.takeIf { it != local.version }?.let { old ->
                        actions.add("Rollback · v$old" to { dialog = "rollback" })
                    }
                    actions.add(uninstall to { dialog = "remove" })
                }
            }
            actions.add(cancel to close)
            CloudList(card.name, close, actions.map { it.first }) { i -> close(); actions[i].second() }
        }
    }
}
