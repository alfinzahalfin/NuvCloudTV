package com.nuvio.tv.ui.screens.settings

import android.content.ContentValues
import com.nuvio.tv.core.runtime.TvPerformance
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text
import com.nuvio.tv.core.qr.QrCodeGenerator
import com.nuvio.tv.core.server.DeviceIpAddress
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.UUID

private const val limit = 1200000
private fun InputStream.bounded(): String {
    val bytes = ByteArray(limit + 1)
    var size = 0
    while (size <= limit) {
        val n = read(bytes, size, bytes.size - size)
        if (n == -1) break
        require(n > 0)
        size += n
    }
    require(size in 1..limit)
    return String(bytes, 0, size, Charsets.UTF_8)
}

internal class TvArchive(private val context: Context, profile: Int) {
    private val directory = File(context.noBackupFilesDir, "snapshots/$profile")
    private val tv = context.getSharedPreferences("tv_options", 0)
    private val player = context.getSharedPreferences("viewing_$profile", 0)
    private val catalog = context.getSharedPreferences("cloud_browser_$profile", 0)
    private val ranges = mapOf("cache" to listOf(0,64,128,256), "rewind" to listOf(0,5,10,15),
        "interval" to listOf(6,9,14,20,30), "poster" to listOf(98,120,148), "hide" to listOf(2,3,5,7,10),
        "seek" to listOf(5,10,15,30), "opacity" to listOf(0,10,35,55,75,100), "barHeight" to listOf(3,5,7))
    private val themes = listOf("Spotlight","Cinema","Glass","Classic","Lite")
    private val playerKeys = setOf("hide","seek","opacity","okMenu","theme","confirmLeave")
    private fun store(key: String) = if (key in playerKeys) player else tv
    fun create(includeHistory: Boolean): String {
        val settings = JSONObject()
        for (k in ranges.keys + listOf(TvPerformance.KEY,"featured","navigation","saver","barColor","okMenu","theme","confirmLeave")) store(k).all[k]?.let { settings.put(k,it) }
        val root = JSONObject().put("format","NuvCloudTV/2").put("settings",settings)
            .put("time", System.currentTimeMillis())
        if (includeHistory) root.put("catalog", JSONObject(String(exportProfile(catalog), Charsets.UTF_8)))
        return root.toString().also { require(it.toByteArray().size <= limit) }
    }
    fun accept(raw: String, apply: Boolean): String {
        require(raw.toByteArray().size <= limit)
        val root = JSONObject(raw)
        require(root.getString("format") == "NuvCloudTV/2")
        val time = root.getLong("time")
        require(time > 0)
        val data = root.getJSONObject("settings")
        val content = if (root.has("catalog")) root.getJSONObject("catalog") else null
        val a = tv.edit()
        val b = player.edit()
        for (k in data.keys()) {
            val edit = if (k in playerKeys) b else a
            val value = data.get(k)
            when (k) {
                TvPerformance.KEY -> edit.putString(k, (value as String).also { mode -> require(TvPerformance.Mode.entries.any { it.name == mode }) })
                "theme" -> edit.putString(k, (value as String).also { require(it in themes) })
                "barColor" -> edit.putString(k, (value as String).also { require(it in listOf("Auto","Ice","Red","White")) })
                "navigation" -> edit.putString(k, (value as String).also { require(it == "Tabs" || it == "Glass") })
                "featured", "okMenu", "saver", "confirmLeave" -> edit.putBoolean(k, value as Boolean)
                in ranges.keys -> edit.putInt(k, (value as Int).also { require(it in ranges.getValue(k)) })
            }
        }
        if (content != null) restoreProfile(catalog, content.toString(), validateOnly = !apply)
        if (apply) check(a.commit() && b.commit())
        return java.text.DateFormat.getDateTimeInstance().format(java.util.Date(time)) +
            "   ·   TV ${data.length()}   ·   CloudStream ${content?.getJSONObject("data")?.length() ?: 0}"
    }
    fun list() = directory.listFiles()?.filter { it.name.matches(Regex("[0-9]+[.]json")) }
        ?.sortedByDescending { it.name }.orEmpty()
    @Synchronized fun save(raw: String) {
        directory.mkdirs()
        val file = File(directory, "${System.currentTimeMillis()}.json")
        val pending = File.createTempFile("save", ".tmp", directory)
        try {
            pending.writeText(raw)
            check(pending.renameTo(file))
            list().drop(5).forEach { it.delete() }
        } finally { pending.delete() }
    }
    fun downloads(raw: String) {
        if (Build.VERSION.SDK_INT < 29) error("Downloads requires Android 10")
        val cr = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "NuvCloudTV-${System.currentTimeMillis()}.json")
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = checkNotNull(cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
        try {
            checkNotNull(cr.openOutputStream(uri)).use { it.write(raw.toByteArray()) }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            check(cr.update(uri, values, null, null) == 1)
        } catch (e: Exception) {
            cr.delete(uri, null, null)
            throw e
        }
    }
}

private class BackupTransfer(private val ip: String, private val data: String,
    private val receive: (String) -> Unit) : NanoHTTPD(ip, 0) {
    private val token = UUID.randomUUID().toString()
    val url get() = "http://$ip:$listeningPort/#$token"
    override fun serve(session: IHTTPSession): Response {
        fun reply(code: Response.Status, body: String, type: String = "text/plain") =
            newFixedLengthResponse(code, type, body).apply {
                addHeader("Cache-Control", "no-store")
                addHeader("X-Frame-Options", "DENY")
                addHeader("Referrer-Policy", "no-referrer")
            }
        val deny = Response.Status.FORBIDDEN
        if (session.headers["host"] != "$ip:$listeningPort") return reply(deny, "Unavailable")
        if (session.uri == "/" && session.method == Method.GET) return reply(Response.Status.OK, """
            <!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>body{background:#0e1726;color:white;font:18px system-ui;padding:24px}button,input{padding:14px;margin:8px}</style>
            <h2>NuvCloudTV</h2><button id="save">Download backup</button><hr>
            <input id="file" type="file" accept=".json"><button id="send">Send to TV</button><p id="status"></p>
            <script>
            const headers={'X-TV':location.hash.slice(1)};
            document.querySelector('#save').onclick=async()=>{
              let r=await fetch('/backup',{headers}); if(!r.ok)return;
              let a=document.createElement('a');a.href=URL.createObjectURL(await r.blob());
              a.download='NuvCloudTV.json';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),10000)
            };
            document.querySelector('#send').onclick=async()=>{
              let f=document.querySelector('#file').files[0];if(!f||f.size>1200000)return;
              let r=await fetch('/restore',{method:'POST',headers,body:f});
              document.querySelector('#status').textContent=r.ok?'Confirm on TV':'Invalid file'
            };
            </script>""", "text/html; charset=utf-8")
        if (session.headers["x-tv"] != token) return reply(deny,"Unavailable")
        if (session.uri == "/backup" && session.method == Method.GET) return reply(Response.Status.OK,data,"application/json")
        if (session.uri == "/restore" && session.method == Method.POST) {
            val n = session.headers["content-length"]?.toIntOrNull() ?: return reply(deny,"Size")
            if (n !in 1..limit) return reply(deny,"Size")
            val bytes = ByteArray(n)
            java.io.DataInputStream(session.inputStream).readFully(bytes)
            receive(String(bytes, Charsets.UTF_8))
            return reply(Response.Status.OK,"OK")
        }
        return reply(deny,"Unavailable")
    }
}

@Composable
internal fun TvBackups(profile: Int, id: Boolean, close: () -> Unit, restored: () -> Unit) {
    val ctx = LocalContext.current
    val auto = remember { ctx.getSharedPreferences("snapshot_options", 0) }
    var weekly by remember { mutableStateOf(auto.getBoolean("weekly:$profile", false)) }
    var before by remember { mutableStateOf(auto.getBoolean("before:$profile", false)) }
    val archive = remember(profile) { TvArchive(ctx, profile) }
    val scope = rememberCoroutineScope()
    var include by remember { mutableStateOf(false) }
    var files by remember { mutableStateOf(emptyList<File>()) }
    var notice by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<Pair<String,String>?>(null) }
    var transfer by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun t(a: String,b: String) = if (id) a else b
    val failed = t("Gagal. Periksa berkas atau gunakan cadangan lokal.", "Check the file or use a local snapshot.")
    LaunchedEffect(archive) { files = withContext(Dispatchers.IO) { archive.list() } }
    fun runTask(task: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { task() } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = failed } finally { busy = false }
        }
    }
    fun inspect(raw: String) = runTask {
        preview = raw to withContext(Dispatchers.IO) { archive.accept(raw, false) }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runTask {
            preview = withContext(Dispatchers.IO) {
                val raw = checkNotNull(ctx.contentResolver.openInputStream(uri)).use { it.bounded() }
                raw to archive.accept(raw, false)
            }
        }
    }
    Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.92f).background(com.nuvio.tv.ui.theme.NuvioTheme.palette.modal, RoundedCornerShape(22.dp))
            .padding(18.dp)) {
            Text(t("Cadangan TV", "TV backups"), color = Color.White, fontSize = 20.sp)
            if (notice.isNotEmpty() || busy) Text(if (busy) "…" else notice, color = Color(0xFF97DBF9))
            val pending = preview
            if (pending != null) {
                Text(pending.second, color = Color.White)
                SettingsActionRow(t("Pulihkan ke profil aktif", "Restore to active profile"),
                    t("Pengaturan yang sama akan ditimpa.", "Matching settings will be overwritten."), onClick = {
                        runTask { withContext(Dispatchers.IO) { archive.accept(pending.first, true) }; restored() }
                    })
                SettingsActionRow(t("Batal", "Cancel"), null, onClick = { preview = null })
            } else LazyColumn {
                item { SettingsToggleRow(t("Sertakan katalog dan riwayat", "Include catalog and history"),
                    t("Tanpa akun, PIN dan ekstensi", "Excludes accounts, PINs and extensions"), include, { include = !include }) }
                item { SettingsToggleRow(t("Cadangan mingguan", "Weekly snapshot"), t("Opsi saja, saat membuka aplikasi", "Options only, on app launch"), weekly,
                    { weekly = !weekly; auto.edit().putBoolean("weekly:$profile", weekly).apply() }) }
                item { SettingsToggleRow(t("Cadangkan sebelum update", "Snapshot before update"), t("Opsi saja, setelah unduhan terverifikasi", "Options only, after verified download"), before,
                    { before = !before; auto.edit().putBoolean("before:$profile", before).apply() }) }
                item { SettingsActionRow(t("Simpan di TV", "Save on TV"),
                    t("Lima salinan terakhir. Terhapus jika aplikasi dicopot.", "Last five copies. Removed on uninstall."),
                    onClick = { runTask {
                        files = withContext(Dispatchers.IO) { archive.save(archive.create(include)); archive.list() }
                        notice = t("Tersimpan di TV", "Saved on TV")
                    } }) }
                if (Build.VERSION.SDK_INT >= 29) item { SettingsActionRow("Download / JSON", null, onClick = { runTask {
                    withContext(Dispatchers.IO) { archive.downloads(archive.create(include)) }
                    notice = t("Tersimpan di Download", "Saved to Downloads")
                } }) }
                item { SettingsActionRow(t("Transfer HP lewat QR", "Phone transfer by QR"),
                    t("HTTP lokal tanpa enkripsi · Wi-Fi tepercaya saja · 2 menit", "Unencrypted HTTP · trusted Wi-Fi only · 2 min"),
                    onClick = { transfer = true }) }
                item { SettingsActionRow(t("Buka berkas / USB", "Open file / USB"), "JSON", onClick = {
                    runCatching { load.launch(arrayOf("application/json","text/plain")) }.onFailure { notice = failed }
                }) }
                items(files) { file ->
                    SettingsActionRow(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(file.lastModified())),
                        t("Lihat sebelum pulihkan", "Preview before restoring"), onClick = { runTask {
                            preview = withContext(Dispatchers.IO) {
                                val raw = file.inputStream().use { it.bounded() }
                                raw to archive.accept(raw, false)
                            }
                        } })
                }
            }
        }
    }
    if (transfer) {
        val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        DisposableEffect(owner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) transfer = false
            }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
        var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
        LaunchedEffect(Unit) {
            var server: BackupTransfer? = null
            try {
                val endpoint = withContext(Dispatchers.IO) {
                    BackupTransfer(checkNotNull(DeviceIpAddress.get(ctx)), archive.create(include)) { raw ->
                        scope.launch { if (transfer) { transfer = false; inspect(raw) } }
                    }
                }
                server = endpoint
                bitmap = withContext(Dispatchers.IO) {
                    endpoint.start(5000, true)
                    QrCodeGenerator.generate(endpoint.url, 512)
                }
                delay(120000)
            } catch (e: CancellationException) { throw e } catch (_: Exception) { notice = failed }
            finally {
                transfer = false
                withContext(NonCancellable + Dispatchers.IO) { server?.stop() }
            }
        }
        Dialog(onDismissRequest = { transfer = false }) {
            Column(Modifier.background(Color.White, RoundedCornerShape(18.dp)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NuvCloudTV · Wi-Fi · 120s", color = Color.Black)
                bitmap?.let { Image(it.asImageBitmap(), "QR", Modifier.size(245.dp)) }
            }
        }
    }
}

internal fun snapshotBeforeUpdate(context: Context) {
    val prefs = context.getSharedPreferences("snapshot_options", 0)
    prefs.all.filter { it.key.startsWith("before:") && it.value == true }.keys.forEach { key ->
        val profile = key.substringAfter(':').toIntOrNull() ?: return@forEach
        runCatching { TvArchive(context, profile).run { save(create(false)) } }
    }
}

internal fun weeklySnapshot(context: Context, profile: Int) {
    val prefs = context.getSharedPreferences("snapshot_options", 0)
    val now = System.currentTimeMillis()
    if (prefs.getBoolean("weekly:$profile", false) && now - prefs.getLong("time:$profile", 0) >= 604800000L) {
        runCatching {
            TvArchive(context, profile).run { save(create(false)) }
            prefs.edit().putLong("time:$profile", now).apply()
        }
    }
}
