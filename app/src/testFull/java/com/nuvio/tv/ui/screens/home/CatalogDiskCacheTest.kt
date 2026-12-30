package com.nuvio.tv.ui.screens.home

import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.TvType
import com.nuvio.tv.ui.screens.search.releaseYear
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CatalogDiskCacheTest {
    @get:Rule val folder = TemporaryFolder()
    private val key = CatalogSnapshotKey(1, "../extension", "repo", "1", "Provider", 0, 3, "Movies", "id-ID")
    private fun cache() = CatalogDiskCache(folder.root, lowRam = true)

    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    private fun page(size: Int = 1) = ProviderSection(rows = listOf(ProviderRow("Film", List(size) {
        MovieSearchResponse(name = "Film $it", url = "opaque:$it", apiName = key.provider,
            type = TvType.TvSeries, posterUrl = "https://example.org/poster").apply { year = 2020 }
    })), next = 2)

    @Test fun restartRestoresOnlyStalePreviewAndPreservesIdentity() {
        val original = page(55)
        assertEquals(2020, original.rows.single().hits.first().releaseYear())
        cache().save(key, original, 100L)
        val restored = requireNotNull(cache().read(key, 101L))
        assertTrue(restored.stale)
        assertFalse(restored.more)
        assertEquals(1, restored.next)
        val hits = restored.rows.single().hits
        assertEquals(40, hits.size)
        assertEquals("opaque:0", hits.first().url)
        assertEquals("Film 0", hits.first().name)
        assertEquals("https://example.org/poster", hits.first().posterUrl)
        assertEquals(TvType.TvSeries, hits.first().type)
        assertEquals(2020, hits.first().releaseYear())
        assertNull(hits.first().id)
        assertTrue(restored.afterRequest(null).failed)
        assertFalse(restored.afterRequest(ProviderBatch(page().rows, true)).stale)
    }

    @Test fun isolatesKeysAndClearRemovesOnlyOneProfileAndExtension() {
        val disk = cache()
        disk.save(key, page(), 100L)
        val other = key.copy(profile = 2)
        val sibling = key.copy(extension = "other")
        for (different in listOf(other, sibling, key.copy(version = "2"), key.copy(repository = "B"),
            key.copy(provider = "B"), key.copy(slot = 1), key.copy(category = 2),
            key.copy(label = "Family"), key.copy(locale = "en-US"))) {
            assertNull(disk.read(different, 101L))
        }
        disk.save(other, page(), 100L)
        disk.save(sibling, page(), 100L)
        disk.clear(key.extension, key.profile)
        assertNull(disk.read(key, 101L))
        assertNotNull(disk.read(other, 101L))
        disk.clear(key.extension, null)
        assertNull(disk.read(other, 101L))
        assertNotNull(disk.read(sibling, 101L))
    }

    @Test fun staleOrFailedRequestsCannotExtendLifetimeAndCorruptionIsAMiss() {
        val disk = cache()
        disk.save(key, page(), 1L)
        disk.save(key, page().copy(stale = true), 100L)
        disk.save(key, page().copy(failed = true), 100L)
        assertNull(disk.read(key, CatalogDiskCache.TTL + 2))
        disk.save(key, page(), 100L)
        assertNull(disk.read(key, 99L))
        disk.save(key, page(), 100L)
        val file = folder.root.walk().single { it.isFile }
        file.writeBytes(file.readBytes().dropLast(1).toByteArray())
        assertNull(disk.read(key, 100L))
        assertFalse(file.exists())
    }

    @Test fun boundsBothPerProfileAndTotalEntries() {
        val disk = cache()
        repeat(12) { disk.save(key.copy(category = it), page(), 1L) }
        assertEquals(8, folder.root.walk().count { it.isFile })
        repeat(16) { disk.save(key.copy(profile = it + 2), page(), 1L) }
        assertEquals(16, folder.root.walk().count { it.isFile })
    }
}
