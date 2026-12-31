package com.nuvio.tv.ui.screens.settings

import androidx.compose.runtime.*
import com.nuvio.tv.updater.UpdateChannel
import com.nuvio.tv.updater.UpdateViewModel
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.nuvio.tv.updater.model.AppUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun OtherVersions(viewModel: UpdateViewModel, channel: UpdateChannel) = key(channel) {
    val id = LocalConfiguration.current.locales[0].language in listOf("id", "in")
    val scope = rememberCoroutineScope()
    var choices by remember { mutableStateOf(emptyList<AppUpdate>()) }
    var selected by remember { mutableStateOf<AppUpdate?>(null) }
    var pending by remember { mutableStateOf<AppUpdate?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun runTask(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message = if (id) "Gagal. Periksa internet, penyimpanan dan akses berkas."
                    else "Failed. Check connection, storage and file access."
            } finally {
                busy = false
            }
        }
    }

    fun save(update: AppUpdate, uri: android.net.Uri?) = runTask {
        message = if (id) "Mengunduh dan memverifikasi APK…" else "Downloading and verifying APK…"
        viewModel.exportOlder(update, uri)
        val path = if (uri == null) "Downloads/" else ""
        message = if (id) "Tersimpan di $path${update.tag}-${update.assetName}"
            else "Saved $path${update.tag}-${update.assetName}"
    }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        val update = pending
        pending = null
        if (update != null && uri != null) save(update, uri)
    }
    SettingsActionRow(
        title = "Other Version",
        subtitle = message ?: if (id) "Unduh versi lama sesuai saluran pembaruan"
            else "Download older versions for this channel",
        onClick = {
            runTask {
                message = if (id) "Memuat…" else "Loading…"
                choices = viewModel.history(channel)
                message = if (choices.isNotEmpty()) null else if (id) "Tidak ada versi lama yang cocok"
                    else "No compatible older versions"
            }
        }
    )
    val item = selected
    if (item != null) {
        val cancel = if (id) "Batal" else "Cancel"
        val download = if (id) "Unduh APK" else "Download APK"
        SettingsSingleChoiceDialog(
            title = "Other Version · ${item.tag}",
            subtitle = if (id) "Hanya mengunduh APK. Cadangkan data di luar aplikasi. Untuk downgrade, copot aplikasi lalu pasang APK lama. Data lokal akan terhapus."
                else "Download only. Back up outside the app. To downgrade, uninstall and reinstall the older APK. Local data will be erased.",
            options = listOf(SettingsPickerOption(false, cancel), SettingsPickerOption(true, download)),
            selectedValue = false,
            onOptionSelected = { yes ->
                selected = null
                if (yes) {
                    choices = emptyList()
                    if (Build.VERSION.SDK_INT >= 29) save(item, null)
                    else {
                        pending = item
                        runCatching { picker.launch(item.tag + "-" + item.assetName) }.onFailure {
                            pending = null
                            message = if (id) "Pemilih berkas tidak tersedia" else "No file picker available"
                        }
                    }
                }
            },
            onDismiss = { selected = null },
            width = 550.dp
        )
    } else if (choices.isNotEmpty()) {
        SettingsSingleChoiceDialog(
            title = "Other Version",
            subtitle = if (id) "Pilih versi untuk diunduh" else "Choose a version to download",
            options = choices.map { SettingsPickerOption(it.tag, it.tag, it.assetName) },
            selectedValue = "",
            onOptionSelected = { tag -> selected = choices.firstOrNull { it.tag == tag } },
            onDismiss = { choices = emptyList() },
            width = 540.dp
        )
    }
}
