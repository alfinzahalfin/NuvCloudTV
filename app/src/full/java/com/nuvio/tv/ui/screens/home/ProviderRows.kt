package com.nuvio.tv.ui.screens.home

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.nuvio.tv.ui.screens.search.providerCall

internal data class ProviderRow(val name: String, val hits: List<SearchResponse>)
internal data class ProviderBatch(val rows: List<ProviderRow>, val more: Boolean)

internal data class ProviderSection(
    val rows: List<ProviderRow> = emptyList(),
    val next: Int = 1,
    val more: Boolean = true,
    val loading: Boolean = false,
    val failed: Boolean = false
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
        return ProviderSection(merged.values.toList(), next + 1, more = added && batch.more)
    }
}

internal suspend fun loadProviderBatch(api: MainAPI, section: Int, page: Int): ProviderBatch? = providerCall {
    val row = api.mainPage.getOrNull(section)
    val request = if (row == null) MainPageRequest("", "", false)
        else MainPageRequest(row.name, row.data, row.horizontalImages)
    val data = api.getMainPage(page, request) ?: return@providerCall null
    ProviderBatch(data.items.map { group ->
        ProviderRow(group.name.ifBlank { row?.name?.ifBlank { api.name } ?: api.name }, group.list)
    }, data.hasNext == true)
}
