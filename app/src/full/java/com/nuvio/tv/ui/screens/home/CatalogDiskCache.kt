package com.nuvio.tv.ui.screens.home

import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.TvType
import com.nuvio.tv.ui.screens.search.releaseYear
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers

internal data class CatalogSnapshotKey(
    val profile: Int, val extension: String, val repository: String, val version: String,
    val provider: String, val slot: Int, val category: Int, val label: String, val locale: String
)

/** Call on [io]. Only plain display metadata and provider item URLs enter the app-private cache;
 * never serialize extension classes, HTTP headers, or resolved streams. */
internal class CatalogDiskCache(root: File, lowRam: Boolean) {
    companion object {
        val io = Dispatchers.IO.limitedParallelism(1)
        const val TTL = 24 * 60 * 60 * 1000L
    }

    private val directory = File(root, "cloud-catalog-v1")
    private val capacity = if (lowRam) 8 else 24
    private val maxHits = if (lowRam) 40 else 100
    private val maxBytes = if (lowRam) 64 * 1024L else 192 * 1024L

    private fun digest(value: String) = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }

    private fun file(key: CatalogSnapshotKey): File {
        val identity = listOf(key.repository, key.version, key.provider, key.slot, key.category,
            key.label, key.locale).joinToString { value -> "${value.toString().length}:$value" }
        return File(directory, "${digest(key.extension)}-${key.profile}-${digest(identity)}")
    }

    fun clear(extension: String, profile: Int?) {
        val prefix = digest(extension) + "-" + (profile?.let { "$it-" } ?: "")
        directory.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() }
    }

    fun save(key: CatalogSnapshotKey, section: ProviderSection, now: Long) {
        if (section.stale || section.failed || section.loading || section.rows.isEmpty()) return
        val target = file(key)
        val temp = File(directory, "pending")
        try {
            directory.mkdirs()
            // A stale snapshot always refreshes from page one; a bounded preview needs no cursor.
            DataOutputStream(temp.outputStream().buffered()).use { out ->
                out.writeLong(now)
                var remaining = maxHits
                for (row in section.rows) {
                    if (remaining == 0 || temp.length() > maxBytes) break
                    val hits = row.hits.take(remaining)
                    if (hits.isEmpty()) continue
                    out.writeInt(hits.size)
                    out.writeUTF(row.name)
                    for (hit in hits) {
                        out.writeUTF(hit.name)
                        out.writeUTF(hit.url)
                        out.writeUTF(hit.posterUrl.orEmpty())
                        out.writeUTF(hit.type?.name.orEmpty())
                        out.writeInt(hit.releaseYear() ?: 0)
                    }
                    remaining -= hits.size
                }
                check(remaining != maxHits)
                out.writeInt(0)
            }
            if (temp.length() > maxBytes || !temp.renameTo(target)) return
            // Keep the just-written entry even on filesystems with coarse modification times.
            val files = directory.listFiles().orEmpty().sortedByDescending {
                if (it == target) Long.MAX_VALUE else it.lastModified()
            }
            // Bound one profile as well as the aggregate across profile switches.
            files.filter { it.name.substringAfter('-').startsWith("${key.profile}-") }
                .drop(capacity).forEach { it.delete() }
            files.drop(2 * capacity).forEach { it.delete() }
        } catch (_: Exception) {
            // Cache failures must not fail an otherwise successful provider request.
        } finally {
            temp.delete()
        }
    }

    @Suppress("DEPRECATION", "DEPRECATION_ERROR") // Preserve opaque item URLs without fixUrl().
    fun read(key: CatalogSnapshotKey, now: Long): ProviderSection? {
        val target = file(key)
        if (!target.isFile) return null
        return try {
            require(target.length() in 1..maxBytes)
            DataInputStream(target.inputStream().buffered()).use { input ->
                require(now - input.readLong() in 0L..TTL)
                val rows = mutableListOf<ProviderRow>()
                var remaining = maxHits
                while (true) {
                    val count = input.readInt()
                    if (count == 0) break
                    require(count in 1..remaining)
                    remaining -= count
                    val label = input.readUTF()
                    val hits = List(count) {
                        val title = input.readUTF()
                        val url = input.readUTF().also { require(it.isNotBlank()) }
                        val poster = input.readUTF().ifEmpty { null }
                        val type = input.readUTF().takeIf { it.isNotEmpty() }?.let { TvType.valueOf(it) }
                        val storedYear = input.readInt().takeIf { it != 0 }
                        // CloudStream 4.7's legacy constructor swaps year and id. Use the setter.
                        MovieSearchResponse(name = title, url = url, apiName = key.provider,
                            type = type, posterUrl = poster).apply { year = storedYear }
                    }
                    require(hits.distinctBy { it.url }.size == count)
                    rows += ProviderRow(label, hits)
                }
                require(rows.isNotEmpty() && rows.distinctBy { it.name }.size == rows.size && input.read() == -1)
                ProviderSection(rows, stale = true, more = false)
            }
        } catch (_: Exception) {
            target.delete()
            null
        }
    }
}
