package com.nuvio.tv.ui.screens.home

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.nuvio.tv.ui.screens.search.providerCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal data class ProviderRow(val name: String, val hits: List<SearchResponse>)
internal data class ProviderBatch(val rows: List<ProviderRow>, val more: Boolean, val page: Int? = null) {
    val usable get() = rows.any { row -> row.hits.any { it.url.isNotBlank() } }
}

internal data class ProviderSection(
    val rows: List<ProviderRow> = emptyList(),
    val next: Int = 1,
    val more: Boolean = true,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val stale: Boolean = false
) {
    // Each provider request can return several named carousels. Preserve their order and
    // retain existing items when a server returns overlapping pages or repeats the last one.
    fun append(batch: ProviderBatch?): ProviderSection {
        if (batch == null) return copy(loading = false, failed = true)
        val merged = rows.associateByTo(linkedMapOf()) { it.name }
        var added = false
        for (row in batch.rows) {
            val old = merged[row.name]?.hits.orEmpty()
            val known = old.mapTo(hashSetOf()) { it.url }
            val extra = row.hits.filter { it.url.isNotBlank() && known.add(it.url) }
            if (extra.isNotEmpty()) {
                merged[row.name] = row.copy(hits = old + extra)
                added = true
            }
        }
        return ProviderSection(merged.values.toList(), (batch.page ?: next) + 1, more = added && batch.more)
    }
}

internal suspend fun loadProviderBatch(api: MainAPI, section: Int, page: Int): ProviderBatch? = providerCall {
    val row = api.mainPage.getOrNull(section)
    val request = if (row == null) MainPageRequest("", "", false)
        else MainPageRequest(row.name, row.data, row.horizontalImages)
    val data = api.getMainPage(page, request) ?: return@providerCall null
    ProviderBatch(data.items.map { group ->
        ProviderRow(group.name.ifBlank { row?.name?.ifBlank { api.name } ?: api.name }, group.list)
    }, data.hasNext == true, page)
}

// Retry empty first responses, but never walk past a page the provider did not advertise.
// A duplicate or empty terminal page after valid rows still ends normal pagination.
internal suspend fun recoverCatalog(
    first: Int,
    pause: suspend (Long) -> Unit = { delay(it) },
    request: suspend (Int) -> ProviderBatch?
): ProviderBatch? = withTimeoutOrNull(65_000L) {
    var page = first
    var result: ProviderBatch? = null
    for (attempt in 0..2) {
        if (attempt > 0) pause(600L * attempt)
        val batch = request(page)
        result = batch
        if (batch?.usable == true) break
        if (batch?.more == true) page++
        else if (first > 1 || page != first) break
    }
    result
}

internal data class CatalogKey(val profile: Int, val extension: String, val api: MainAPI,
    val category: Int, val label: String, val snapshot: CatalogSnapshotKey? = null)

internal class RecentCatalogs(private val capacity: Int) {
    private val entries = linkedMapOf<CatalogKey, Pair<Long, ProviderSection>>()

    var generation = 0L
        private set

    fun release() {
        generation++
        entries.clear()
    }

    fun clear(extension: String, profile: Int? = null) {
        generation++
        entries.keys.removeAll { it.extension == extension && (profile == null || it.profile == profile) }
        val context = com.lagradost.cloudstream3.AcraApplication.context ?: return
        // Finish even if the drawer or its ViewModel is dismissed immediately.
        CoroutineScope(CatalogDiskCache.io).launch {
            CatalogDiskCache(context.cacheDir, com.nuvio.tv.core.runtime.DeviceMemoryProfile.isLowRam)
                .clear(extension, profile)
        }
    }

    fun save(key: CatalogKey, section: ProviderSection, now: Long) {
        if (section.rows.isEmpty() || section.failed || section.stale) return
        // Retain only whole small first pages so their next cursor stays accurate.
        entries.remove(key)
        if (section.rows.sumOf { it.hits.size } > 100) return
        entries[key] = now to section
        if (entries.size > capacity) entries.remove(entries.keys.first())
    }

    fun get(key: CatalogKey, now: Long): ProviderSection? {
        entries.entries.removeAll { now - it.value.first !in 0L..600_000L }
        return entries[key]?.second?.copy(stale = true)
    }
}

internal fun ProviderSection.afterRequest(batch: ProviderBatch?): ProviderSection {
    if (!stale) return append(batch)
    if (batch?.usable == true) return ProviderSection().append(batch)
    return copy(loading = false, failed = true)
}
