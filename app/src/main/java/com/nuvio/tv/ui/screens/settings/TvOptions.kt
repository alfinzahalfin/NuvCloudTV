package com.nuvio.tv.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.nuvio.tv.MainActivity
import com.nuvio.tv.core.qr.QrCodeGenerator
import com.nuvio.tv.core.server.DeviceIpAddress
import com.nuvio.tv.core.server.TvRemote
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
internal fun TvOptions(activity: MainActivity?) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("tv_options", 0) }
    val id = LocalConfiguration.current.locales[0].language in listOf("in", "id")
    fun t(ind: String, en: String) = if (id) ind else en
    val cacheOptions = listOf(0, 64, 128, 256)
    val rewindOptions = listOf(0, 5, 10, 15)
    var cache by remember { mutableIntStateOf(prefs.getInt("cache", 0)) }
    var rewind by remember { mutableIntStateOf(prefs.getInt("rewind", 0)) }
    var saver by remember { mutableStateOf(prefs.getBoolean("saver", false)) }
    val profile = activity?.profileManager?.activeProfileId?.value ?: 0
    var backups by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val scope = rememberCoroutineScope()
    fun notifyUser(success: Boolean) {
        val text = if (success) t("Selesai", "Done") else t("Gagal. Periksa perangkat dan berkas.", "Device or file unavailable")
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val data = JSONObject().put("format", "nuvcloud-options-1").put("cache", cache)
                .put("rewind", rewind).put("saver", saver).toString()
            notifyUser(withContext(Dispatchers.IO) {
                try {
                    requireNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(data) }
                    true
                } catch (_: Exception) { false }
            })
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val config = withContext(Dispatchers.IO) {
                try {
                    val text = requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use {
                        val result = StringBuilder()
                        while (result.length < 4096) {
                            val next = it.read()
                            if (next == -1) break
                            result.append(next.toChar())
                        }
                        require(result.length < 4096)
                        result.toString()
                    }
                    val data = JSONObject(text)
                    require(data.getString("format") == "nuvcloud-options-1")
                    val c = data.get("cache") as Int
                    val r = data.get("rewind") as Int
                    val s = data.get("saver") as Boolean
                    require(c in cacheOptions && r in rewindOptions)
                    Triple(c, r, s)
                } catch (_: Exception) { null }
            }
            if (config != null) {
                cache = config.first
                rewind = config.second
                saver = config.third
                prefs.edit().putInt("cache", cache).putInt("rewind", rewind).putBoolean("saver", saver).apply()
            }
            notifyUser(config != null)
        }
    }
    if (backups) TvBackups(profile, id, { backups = false }) {
        cache = prefs.getInt("cache", 0)
        rewind = prefs.getInt("rewind", 0)
        saver = prefs.getBoolean("saver", false)
        backups = false
    }
    val description = t("Hemat data, cache gambar dan posisi lanjut", "Data saver, image cache and resume offset")
    SettingsGroupCard(modifier = Modifier.fillMaxWidth(), title = "NuvCloudTV", subtitle = description) {
        if (activity != null) TvControls(activity.profileManager.activeProfileId.value, id, prefs)
        SettingsToggleRow(title = t("Hemat data", "Data saver"), subtitle = t("Batasi video adaptif ke 720p jika tersedia dan matikan trailer otomatis", "Prefer up to 720p on adaptive streams and disable automatic trailers"),
            checked = saver, onToggle = { saver = !saver; prefs.edit().putBoolean("saver", saver).apply() })
        SettingsActionRow(title = t("Batas cache gambar", "Image cache limit"),
            subtitle = t("Mengikuti batas RAM setelah aplikasi dimulai ulang", "Capped by RAM tier after app restart"),
            value = if (cache == 0) "Auto" else "$cache MiB", onClick = {
                cache = cacheOptions[(cacheOptions.indexOf(cache) + 1) % cacheOptions.size]
                prefs.edit().putInt("cache", cache).apply()
            })
        SettingsActionRow(title = t("Mundur saat melanjutkan", "Resume rewind"), subtitle = null, value = "$rewind s",
            onClick = {
                rewind = rewindOptions[(rewindOptions.indexOf(rewind) + 1) % rewindOptions.size]
                prefs.edit().putInt("rewind", rewind).apply()
            })
        SettingsActionRow(title = t("Cadangkan opsi TV", "Back up TV options"),
            subtitle = t("Simpan lokal, riwayat, unduhan dan QR", "Local copies, history, downloads and QR"),
            onClick = { backups = true })
        SettingsActionRow(title = t("Ekspor opsi TV ke berkas / USB", "Export TV options to file / USB"), subtitle = description,
            onClick = { try { save.launch("NuvCloudTV.json") } catch (_: Exception) { backups = true } })
        SettingsActionRow(title = t("Pulihkan opsi TV", "Restore TV options"), subtitle = description, onClick = { backups = true })
        SettingsActionRow(title = t("Impor opsi lama dari berkas / USB", "Import legacy options from file / USB"), subtitle = description,
            onClick = { try { restore.launch(arrayOf("application/json", "text/plain")) } catch (_: Exception) { backups = true } })
        if (activity != null) {
            val remote = activity.tvRemote
            SettingsActionRow(title = if (remote == null) t("Remote HP", "Phone remote") else t("Hentikan remote HP", "Stop phone remote"),
                subtitle = t("Hanya Wi-Fi tepercaya · HTTP lokal · 15 menit", "Trusted Wi-Fi only · local HTTP · 15 minutes"),
                onClick = {
                    if (remote != null) activity.stopRemote()
                    else {
                        val ip = runCatching { DeviceIpAddress.get(context) }.getOrNull()
                        if (ip == null) notifyUser(false)
                        else {
                            val server = TvRemote(activity, ip)
                            try {
                                server.begin()
                                qr = QrCodeGenerator.generate(server.url, 512)
                                activity.tvRemote = server
                            } catch (_: Exception) { server.end(); notifyUser(false) }
                        }
                    }
                })
        }
    }
    qr?.let { bitmap ->
        Dialog(onDismissRequest = { qr = null }) {
            Column(Modifier.background(Color(0xFF122034)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(bitmap.asImageBitmap(), null, Modifier.size(220.dp))
                Text(t("Pindai lalu tekan OK di TV", "Scan and press OK on TV"), color = Color.White)
                Button(onClick = { qr = null }) { Text("OK") }
            }
        }
    }
}
