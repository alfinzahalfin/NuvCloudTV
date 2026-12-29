package com.nuvio.tv.ui.screens.home

import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.nuvio.tv.ui.screens.search.CloudList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import com.nuvio.tv.ui.screens.settings.exportProfile
import com.nuvio.tv.ui.screens.settings.restoreProfile
import com.nuvio.tv.ui.screens.settings.catalogLimit as maxBytes

@Composable
internal fun CatalogSettings(prefs: SharedPreferences, storage: String, labels: List<String>,
    id: Boolean, close: () -> Unit, reload: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf<Int?>(null) }
    var list by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val hidden = remember(revision) { prefs.getStringSet("hidden:$storage", emptySet()).orEmpty() }
    val order = remember(revision) { categoryOrder(prefs, storage, labels.size) }
    fun report(ok: Boolean) {
        val message = if (ok) (if (id) "Berhasil" else "Done")
            else if (id) "Gagal. Periksa file atau pemilih dokumen TV." else "Check the file or TV document picker."
        Toast.makeText(ctx, message, Toast.LENGTH_LONG).show()
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            report(withContext(Dispatchers.IO) { runCatching {
                val bytes = exportProfile(prefs)
                checkNotNull(ctx.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
            }.isSuccess })
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching {
                val bytes = ByteArray(maxBytes + 1)
                var count = 0
                checkNotNull(ctx.contentResolver.openInputStream(uri)).use { input ->
                    while (count < bytes.size) {
                        val n = input.read(bytes, count, bytes.size - count)
                        if (n < 0) break
                        require(n > 0)
                        count += n
                    }
                }
                require(count <= maxBytes)
                restoreProfile(prefs, String(bytes, 0, count, Charsets.UTF_8))
            }.isSuccess }
            report(ok)
            if (ok) reload()
        }
    }
    fun status(key: String) = if (prefs.getBoolean(key, true)) "✓  " else "–  "
    val index = category
    key(index, list, revision) {
        if (index != null) {
            val hide = index.toString() !in hidden
            CloudList(labels[index], { category = null }, listOf(
                if (id) "Pindah ke paling atas" else "Move to top",
                if (hide) (if (id) "Sembunyikan" else "Hide") else (if (id) "Tampilkan" else "Show")
            )) { action ->
                if (action == 0) prefs.edit().putString("order:$storage",
                    (listOf(index) + (order - index)).joinToString(",")).apply()
                else prefs.edit().putStringSet("hidden:$storage",
                    if (hide) hidden + index.toString() else hidden - index.toString()).apply()
                revision++
                category = null
            }
        } else if (list) {
            CloudList(if (id) "Kategori" else "Categories", { list = false }, order.map {
                (if (it.toString() in hidden) "–  " else "✓  ") + labels[it]
            }) { category = order[it] }
        } else CloudList(if (id) "Atur beranda" else "Customize home", close, listOf(
            if (id) "Urutan dan visibilitas kategori" else "Order and visibility",
            status("rotate") + if (id) "Ganti sorotan otomatis" else "Rotate highlights",
            status("fallback") + if (id) "Coba sumber lain jika gagal" else "Retry with another source",
            if (id) "Cadangkan katalog profil" else "Export profile catalog",
            if (id) "Gabungkan dari cadangan" else "Merge from backup"
        )) { action ->
            when (action) {
                0 -> if (labels.isNotEmpty()) list = true
                1, 2 -> {
                    val flag = if (action == 1) "rotate" else "fallback"
                    prefs.edit().putBoolean(flag, !prefs.getBoolean(flag, true)).apply()
                    revision++
                }
                3 -> runCatching { save.launch("NuvCloudTV-catalog.json") }.onFailure { report(false) }
                4 -> runCatching { restore.launch(arrayOf("application/json", "text/plain")) }.onFailure { report(false) }
            }
        }
    }
}

internal fun categoryOrder(prefs: SharedPreferences, storage: String, size: Int): List<Int> {
    val saved = prefs.getString("order:$storage", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }
    return (saved.filter { it in 0 until size } + (0 until size)).distinct()
}
