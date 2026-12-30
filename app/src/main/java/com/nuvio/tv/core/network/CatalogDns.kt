package com.nuvio.tv.core.network

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.launch
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Resolver for shared extension traffic only. Keep accounts, private LAN names and the
 * update/signing path on the device resolver. No global Android DNS changes. */
object CatalogDns : Dns {
    val options = listOf("System", "Cloudflare", "Google", "Quad9", "Custom")
    private val services = mapOf(
        "Cloudflare" to ("https://cloudflare-dns.com/dns-query" to "1.1.1.1"),
        "Google" to ("https://dns.google/dns-query" to "8.8.8.8"),
        "Quad9" to ("https://dns.quad9.net/dns-query" to "9.9.9.9")
    )
    @Volatile private var prefs: SharedPreferences? = null
    @Volatile private var resolvers = java.util.concurrent.ConcurrentHashMap<String, Dns>()
    private val cleanup = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)
    private val bootstrap by lazy {
        OkHttpClient.Builder().dns(Dns.SYSTEM).callTimeout(6, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build()
    }
    fun initialize(context: Context) { prefs = context.getSharedPreferences("catalog_dns", 0) }
    fun reset() {
        // In-flight lookups can finish against their old cache without blocking the UI.
        resolvers = java.util.concurrent.ConcurrentHashMap()
        cleanup.launch {
            try { bootstrap.connectionPool.evictAll() }
            catch (e: Exception) { android.util.Log.w("CatalogDns", "Pool cleanup failed", e) }
        }
    }

    internal fun hostKey(host: String) = "host:${host.lowercase()}"
    internal fun alternate(primary: String) = if (primary == "Cloudflare") "Google" else "Cloudflare"

    fun validAddress(address: String): Boolean {
        val url = address.toHttpUrlOrNull() ?: return false
        return url.isHttps && url.username.isEmpty() && url.password.isEmpty() && url.fragment == null
    }

    internal fun local(host: String): Boolean {
        val name = host.lowercase().trimEnd('.')
        return '.' !in name || ':' in name || name.all { it.isDigit() || it == '.' } ||
            listOf(".local", ".localhost", ".lan", ".internal", ".home", ".arpa").any { name.endsWith(it) }
    }

    private fun resolver(option: String): Dns {
        val cache = resolvers
        val service = services[option]
        val address = service?.first ?: prefs?.getString("custom", "").orEmpty()
        if (!validAddress(address)) throw UnknownHostException("Invalid DoH endpoint")
        return cache.getOrPut(address) {
            val builder = DnsOverHttps.Builder().client(bootstrap).url(address.toHttpUrl()).post(true)
            if (service != null) builder.bootstrapDnsHosts(InetAddress.getByName(service.second))
            IPv4FirstDns(builder.build())
        }
    }

    // OkHttp expects DNS failures to be IOExceptions, including on its async dispatcher.
    internal fun checkedLookup(host: String, lookup: () -> List<InetAddress>): List<InetAddress> =
        try {
            lookup()
        } catch (failure: RuntimeException) {
            throw UnknownHostException(host).apply { initCause(failure) }
        } catch (failure: LinkageError) {
            throw UnknownHostException(host).apply { initCause(failure) }
        }

    fun resolve(option: String, host: String): List<InetAddress> = checkedLookup(host) {
        if (option == "System" || local(host)) Dns.SYSTEM.lookup(host) else resolver(option).lookup(host)
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val settings = prefs ?: return Dns.SYSTEM.lookup(hostname)
        val primary = settings.getString(hostKey(hostname), null)
            ?: settings.getString("resolver", "System") ?: "System"
        return try {
            resolve(primary, hostname)
        } catch (failure: UnknownHostException) {
            if (!settings.getBoolean("fallback", false) || local(hostname)) throw failure
            resolve(alternate(primary), hostname)
        }
    }
}
