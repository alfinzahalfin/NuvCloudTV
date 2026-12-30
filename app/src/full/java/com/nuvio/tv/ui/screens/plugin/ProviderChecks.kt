package com.nuvio.tv.ui.screens.plugin

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.nuvio.tv.core.network.CatalogDns
import com.nuvio.tv.ui.screens.search.CloudBrowserModel
import com.nuvio.tv.ui.screens.search.CloudList
import com.nuvio.tv.ui.screens.search.providerCall
import com.nuvio.tv.ui.screens.search.recordHealth
import com.lagradost.cloudstream3.MainPageRequest
import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private data class Check(val name: String, val host: String?, val state: String, val usable: Boolean?)

internal fun problem(error: Throwable): String = when (error) {
    is java.net.UnknownHostException -> "DNS"
    is java.net.SocketTimeoutException -> "Timeout"
    is java.net.ConnectException -> "Offline"
    is javax.net.ssl.SSLException -> "TLS"
    is LinkageError, is NotImplementedError -> "API"
    else -> Regex("""\b[45]\d\d\b""").find(error.message.orEmpty())?.let { "HTTP ${it.value}" } ?: "Error"
}

@Composable
internal fun ProviderChecks(cards: List<ExtensionCard>, model: CloudBrowserModel, prefs: SharedPreferences,
    id: Boolean, close: () -> Unit) {
    val settings = LocalContext.current.getSharedPreferences("catalog_dns", 0)
    val results = remember { mutableStateListOf<Check>() }
    var active by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Check?>(null) }
    var finished by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var run by remember { mutableStateOf<Job?>(null) }
    fun t(a: String, b: String) = if (id) a else b
    fun start(search: Boolean) {
        if (run?.isActive == true) return
        results.clear()
        finished = false
        run = scope.launch {
            try {
                for (card in cards) {
                    ensureActive()
                    active = card.name
                    val start = SystemClock.elapsedRealtime()
                    val apis = withTimeoutOrNull(15000) {
                        providerCall { model.loader.loadExtension(card.key) }
                    }.orEmpty()
                    val checks = mutableListOf<Check>()
                    if (apis.isEmpty()) checks += Check(card.name, null, t("Tidak ada provider", "No provider"), null)
                    for (api in apis) {
                        ensureActive()
                        val name = runCatching { api.name }.getOrDefault(card.name)
                        active = name
                        val host = runCatching { api.mainUrl.toHttpUrlOrNull()?.host }.getOrNull()
                        val time = SystemClock.elapsedRealtime()
                        val result = withTimeoutOrNull(15000) {
                            providerCall {
                                try {
                                    if (search) {
                                        val count = api.search("home", 1)?.items?.count { it.url.isNotBlank() }
                                        Check(name, host, when (count) {
                                            null -> t("Tanpa respons", "No response")
                                            0 -> t("Tanpa hasil", "No matches")
                                            else -> "$count"
                                        }, when (count) { null -> false; 0 -> null; else -> true })
                                    } else if (!api.hasMainPage) Check(name, host, t("Tanpa beranda", "No home"), null)
                                    else {
                                        val row = api.mainPage.firstOrNull()
                                        val request = if (row != null) MainPageRequest(row.name, row.data, row.horizontalImages)
                                            else MainPageRequest("", "", false)
                                        val page = api.getMainPage(1, request)
                                        val count = page?.items?.sumOf { group -> group.list.count { it.url.isNotBlank() } }
                                        when (count) {
                                            null -> Check(name, host, t("Tanpa respons", "No response"), false)
                                            0 -> Check(name, host, t("Kategori kosong", "Empty category"), false)
                                            else -> Check(name, host, "✓ $count", true)
                                        }
                                    }
                                } catch (e: CancellationException) { throw e }
                                catch (e: Exception) { Check(name, host, problem(e), false) }
                                catch (e: LinkageError) { Check(name, host, problem(e), false) }
                                catch (e: NotImplementedError) { Check(name, host, problem(e), false) }
                            }
                        } ?: Check(name, host, "Timeout / API", false)
                        checks += result.copy(state = result.state + " · ${SystemClock.elapsedRealtime() - time} ms")
                        delay(250)
                    }
                    results.addAll(checks)
                    if (checks.any { it.usable != null }) prefs.recordHealth(card.key, checks.any { it.usable == true }, start)
                    prefs.edit().putString("check:${card.key}", checks.joinToString(" / ") { it.state }.take(180)).apply()
                }
            } finally { active = ""; finished = true }
        }
    }
    val choice = selected
    if (choice?.host != null) {
        val key = CatalogDns.hostKey(choice.host)
        val choices = listOf(t("Ikuti pengaturan", "Default")) + CatalogDns.options.filter {
            it != "Custom" || CatalogDns.validAddress(settings.getString("custom", "").orEmpty())
        }
        CloudList("DNS · ${choice.host}", { selected = null }, choices,
            choices.indexOf(settings.getString(key, "").orEmpty()).coerceAtLeast(0)) { index ->
            if (index == 0) settings.edit().remove(key).apply()
            else settings.edit().putString(key, choices[index]).apply()
            CatalogDns.reset()
            selected = null
        }
    } else {
        val button = if (active.isNotEmpty()) t("Hentikan", "Stop") else if (finished) t("Tes ulang", "Retry")
            else t("Tes kategori pertama", "Test first category")
        CloudList(if (active.isBlank()) "CloudStream · ${cards.size}" else "… $active",
            { run?.cancel(); close() }, listOf(button, t("Tes pencarian · home", "Test search · home"), t("Tutup", "Close")) +
                results.map { "${it.name} · ${it.state}" + if (it.host != null) "  › DNS" else "" }) { index ->
            when (index) {
                0 -> if (active.isBlank()) start(false) else run?.cancel()
                1 -> if (active.isBlank()) start(true)
                2 -> { run?.cancel(); close() }
                else -> selected = results.getOrNull(index - 3)
            }
        }
    }
}
