package com.nuvio.tv.ui.screens.settings

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.network.CatalogDns
import com.nuvio.tv.core.runtime.DeviceMemoryProfile
import com.nuvio.tv.core.runtime.TvPerformance
import com.nuvio.tv.ui.components.RemoteTextField
import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Composable
private fun Option(prefs: SharedPreferences, field: String, label: String, values: List<String>, initial: String,
                   unit: String = "", detail: String? = null) {
    var selected by remember(prefs, field) { mutableStateOf(prefs.all[field]?.toString() ?: initial) }
    SettingsActionRow(label, detail, selected + unit, onClick = {
        val next = values[(values.indexOf(selected) + 1) % values.size]
        selected = next
        if (initial.toIntOrNull() != null) prefs.edit().putInt(field, next.toInt()).apply()
        else prefs.edit().putString(field, next).apply()
    })
}

@Composable
internal fun TvControls(profile: Int, id: Boolean, prefs: SharedPreferences) {
    val context = LocalContext.current
    val cloud = remember(profile) { context.getSharedPreferences("cloud_browser_$profile", 0) }
    val player = remember(profile) { context.getSharedPreferences("viewing_$profile", 0) }
    var panel by remember { mutableStateOf("") }
    fun t(a: String, b: String) = if (id) a else b
    var mode by remember(prefs) { mutableStateOf(TvPerformance.Mode.from(prefs.getString(TvPerformance.KEY, null))) }
    val limits = TvPerformance.resolve(mode, DeviceMemoryProfile.isLowRam)
    val rotation = if (limits.autoRotate) "" else t(" · Rotasi sorotan manual", " · Manual featured rotation")
    SettingsActionRow(t("Mode performa", "Performance mode"),
        t("CloudMix: hingga ${limits.maxSources} sumber · ${limits.parallelism} paralel",
            "CloudMix: up to ${limits.maxSources} sources · ${limits.parallelism} at once") + rotation,
        mode.label, onClick = {
            val modes = TvPerformance.Mode.entries
            mode = modes[(mode.ordinal + 1) % modes.size]
            prefs.edit().putString(TvPerformance.KEY, mode.name).apply()
        })
    SettingsActionRow(t("Pemutar dan beranda", "Player and home"), "Spotlight · Cinema · Glass · Classic · Lite", onClick = { panel = "player" })
    SettingsActionRow(t("Jaringan dan diagnostik", "Network and diagnostics"), "CloudStream · DNS over HTTPS", onClick = { panel = "dns" })
    if (panel.isEmpty()) return
    Dialog(onDismissRequest = { panel = "" }) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.92f).background(com.nuvio.tv.ui.theme.NuvioTheme.palette.modal,
            RoundedCornerShape(22.dp)).padding(18.dp)) {
            if (panel == "player") {
                var menu by remember { mutableStateOf(player.getBoolean("okMenu", false)) }
                var confirm by remember { mutableStateOf(player.getBoolean("confirmLeave", false)) }
                Text(t("Pemutar dan beranda", "Player and home"), color = Color.White, fontSize = 20.sp)
                LazyColumn(Modifier.weight(1f)) {
                    item {
                        val keys = listOf("smart", "manual", "auto")
                        val labels = listOf(t("Cerdas", "Smart"), "Manual", t("Otomatis", "Automatic"))
                        var sourceMode by remember(cloud) {
                            mutableIntStateOf(keys.indexOf(cloud.getString("sourceMode", "smart")).coerceAtLeast(0))
                        }
                        SettingsActionRow(t("Sumber CloudStream dan Mix", "CloudStream and Mix sources"),
                            when (sourceMode) {
                                1 -> t("Selalu pilih sumber sendiri", "Always choose a source")
                                2 -> t("Putar sumber terbaik", "Play the highest ranked source")
                                else -> t("Langsung putar jika hanya ada satu sumber", "Play directly when only one source is found")
                            }, labels[sourceMode], onClick = {
                                sourceMode = (sourceMode + 1) % keys.size
                                cloud.edit().putString("sourceMode", keys[sourceMode]).apply()
                            })
                    }
                    item { Option(player,"theme", t("Tema pemutar", "Player theme"), listOf("Spotlight","Cinema","Glass","Classic","Lite"), "Cinema") }
                    item { Option(player,"hide", t("Sembunyikan kontrol", "Hide controls"), listOf("2","3","5","7","10"), "3"," s") }
                    item { Option(player,"seek", t("Langkah arah kiri / kanan", "Arrow seek step"), listOf("5","10","15","30"), "10"," s") }
                    item { Option(player,"opacity", t("Opasitas Cinema / Glass", "Cinema / Glass opacity"), listOf("0","10","35","55","75","100"), "75","%") }
                    item { SettingsToggleRow(t("OK membuka kontrol", "OK opens controls"),
                        t("Jika mati, OK memutar atau menjeda", "Off uses play/pause"), menu, {
                            menu = !menu; player.edit().putBoolean("okMenu", menu).apply()
                        }) }
                    item { SettingsToggleRow(t("Konfirmasi keluar", "Confirm before leaving"), null, confirm, {
                        confirm = !confirm; player.edit().putBoolean("confirmLeave", confirm).apply()
                    }) }
                    item { Option(prefs,"barHeight",t("Ketebalan progres","Progress bar thickness"), listOf("3","5","7"), "5"," dp") }
                    item { Option(prefs,"barColor",t("Warna progres","Progress color"), listOf("Auto","Ice","Red","White"), "Auto") }
                    item { Option(prefs,"navigation",t("Gaya navigasi","Navigation style"), listOf("Glass","Tabs"), "Glass") }
                    item {
                        var featured by remember { mutableStateOf(prefs.getBoolean("featured", false)) }
                        SettingsToggleRow("Featured carousels", t("Di atas Lanjutkan menonton","Above Continue watching"), featured, {
                            featured = !featured
                            prefs.edit().putBoolean("featured", featured).apply()
                        })
                    }
                    item { Option(prefs,"interval", t("Rotasi sorotan CloudStream", "CloudStream rotation"),
                        listOf("6","9","14","20","30"), if (com.nuvio.tv.core.runtime.DeviceMemoryProfile.isLowRam) "14" else "9"," s") }
                    item { Option(prefs,"poster", t("Lebar poster CloudStream", "CloudStream poster width"),
                        listOf("98","120","148"), "120"," dp") }
                }
            } else NetworkPanel(context, id)
        }
    }
}

@Composable
internal fun NetworkPanel(ctx: Context, id: Boolean) {
    val prefs = remember { ctx.getSharedPreferences("catalog_dns", 0) }
    fun t(a: String, b: String) = if (id) a else b
    var selected by remember { mutableStateOf(prefs.getString("resolver", "System") ?: "System") }
    var address by remember { mutableStateOf(prefs.getString("custom", "").orEmpty()) }
    var fallback by remember { mutableStateOf(prefs.getBoolean("fallback", false)) }
    var result by remember { mutableStateOf("") }
    var testJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val testing = testJob != null
    val scope = rememberCoroutineScope()
    val stats = remember {
        val mem = ActivityManager.MemoryInfo()
        ctx.getSystemService(ActivityManager::class.java)?.getMemoryInfo(mem)
        "${BuildConfig.VERSION_NAME}   ·   Android ${android.os.Build.VERSION.RELEASE}   ·   " +
            "${android.os.Build.SUPPORTED_ABIS.firstOrNull()}\nRAM ${mem.availMem/1048576} MiB   ·   Disk ${ctx.filesDir.usableSpace/1048576} MiB"
    }
    fun apply(name: String) {
        if (name == "Custom" && !CatalogDns.validAddress(address)) {
            result = t("Masukkan URL DoH HTTPS yang valid", "Enter a valid HTTPS DoH URL")
            return
        }
        testJob?.cancel()
        selected = name
        prefs.edit().putString("resolver", name).apply {
            if (name == "Custom") putString("custom", address)
        }.apply()
        CatalogDns.reset()
        result = t("Berlaku untuk koneksi baru.", "Applies to new connections.")
    }
    val report = remember(ctx) { ctx.getSharedPreferences("tv_options", 0).getString("playbackReport", null) }
    val export = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && report != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { checkNotNull(ctx.contentResolver.openOutputStream(uri)).use { it.write(report.toByteArray()) } }.isSuccess
            }
            result = if (ok) t("Tersimpan", "Saved") else t("Gagal menyimpan", "Save failed")
        }
    }
    Text(stats, color = Color(0xFFB9DFFF), fontSize = 14.sp)
    Text(t("DNS ekstensi · $selected", "Extension DNS · $selected"), color = Color.White, fontSize = 18.sp)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { SettingsActionRow(if (testing) t("Menguji…", "Testing…") else t("Tes jaringan & DNS", "Network & DNS test"),
            t("Uji github.com dengan DNS sistem dan tiap layanan di bawah", "Lookup github.com on system and listed DNS services"),
            onClick = test@{
                if (testing) return@test
                testJob = scope.launch {
                    try {
                        val online = withContext(Dispatchers.IO) {
                            runCatching {
                                val cm = ctx.getSystemService(ConnectivityManager::class.java)
                                cm?.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                            }.getOrNull()
                        }
                        result = if (online == true)
                            "Online" else t("Internet belum terverifikasi", "Internet unverified")
                        for (name in CatalogDns.options.filter { it != "Custom" || selected == it }) {
                            val start = SystemClock.elapsedRealtime()
                            val ok = withContext(Dispatchers.IO) {
                                runCatching { CatalogDns.resolve(name, "github.com").isNotEmpty() }.getOrDefault(false)
                            }
                            result += "\n$name   " + if (ok) "${SystemClock.elapsedRealtime() - start} ms" else "DNS !"
                        }
                    } finally { testJob = null }
                }
            }) }
        if (result.isNotEmpty()) item { Text(result, color = Color.White, fontSize = 13.sp) }
        items(CatalogDns.options.dropLast(1), key = { it }) { name ->
            SettingsActionRow(name, if (name == "System") null else "DNS over HTTPS", if (name == selected) "✓" else null,
                onClick = { apply(name) })
        }
        item { RemoteTextField(address, "https://…/dns-query", Modifier.fillMaxWidth()) { address = it.trim() } }
        item { SettingsActionRow(t("Gunakan DNS kustom", "Use custom DNS"), "HTTPS", onClick = { apply("Custom") }) }
        item { SettingsToggleRow(t("DNS cadangan", "DNS fallback"),
            t("Jika gagal, coba Cloudflare atau Google bila Cloudflare aktif", "Retry via Cloudflare, or Google when Cloudflare is selected"),
            fallback, { fallback = !fallback; prefs.edit().putBoolean("fallback", fallback).apply() }) }
        if (report != null) item {
            SettingsActionRow(t("Ekspor diagnostik pemutaran", "Export playback diagnostics"), report, onClick = {
                runCatching { export.launch("NuvCloudTV-playback.txt") }.onFailure {
                    result = t("Pemilih berkas tidak tersedia", "File picker unavailable")
                }
            })
        }
        item { SettingsActionRow(t("Reset DNS ekstensi", "Reset extension DNS"), null, onClick = {
            prefs.edit().clear().apply()
            fallback = false
            address = ""
            apply("System")
        }) }
    }
}
