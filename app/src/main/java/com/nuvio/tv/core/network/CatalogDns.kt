package com.nuvio.tv.core.network

import android.content.Context
import android.content.SharedPreferences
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
    private val resolvers = mutableMapOf<String, Dns>()
    private val bootstrap by lazy {
        OkHttpClient.Builder().dns(Dns.SYSTEM).callTimeout(6, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build()
    }
    fun initialize(context: Context) { prefs = context.getSharedPreferences("catalog_dns", 0) }
    @Synchronized fun reset() { resolvers.clear(); bootstrap.connectionPool.evictAll() }

    fun validAddress(address: String): Boolean {
        val url = address.toHttpUrlOrNull() ?: return false
        return url.isHttps && url.username.isEmpty() && url.password.isEmpty() && url.fragment == null
    }

    internal fun local(host: String): Boolean {
        val name = host.lowercase().trimEnd('.')
        return '.' !in name || ':' in name || name.all { it.isDigit() || it == '.' } ||
            listOf(".local", ".localhost", ".lan", ".internal", ".home", ".arpa").any { name.endsWith(it) }
    }

    @Synchronized private fun resolver(option: String): Dns {
        val service = services[option]
        val address = service?.first ?: prefs?.getString("custom", "").orEmpty()
        if (!validAddress(address)) throw UnknownHostException("Invalid DoH endpoint")
        return resolvers.getOrPut(address) {
            val builder = DnsOverHttps.Builder().client(bootstrap).url(address.toHttpUrl()).post(true)
            if (service != null) builder.bootstrapDnsHosts(InetAddress.getByName(service.second))
            IPv4FirstDns(builder.build())
        }
    }

    fun resolve(option: String, host: String): List<InetAddress> =
        if (option == "System" || local(host)) Dns.SYSTEM.lookup(host) else resolver(option).lookup(host)

    override fun lookup(hostname: String): List<InetAddress> {
        val settings = prefs ?: return Dns.SYSTEM.lookup(hostname)
        val primary = settings.getString("host:${hostname.lowercase()}", null)
            ?: settings.getString("resolver", "System") ?: "System"
        return try {
            resolve(primary, hostname)
        } catch (failure: UnknownHostException) {
            if (!settings.getBoolean("fallback", false) || local(hostname)) throw failure
            resolve(if (primary == "Cloudflare") "Google" else "Cloudflare", hostname)
        }
    }
}
