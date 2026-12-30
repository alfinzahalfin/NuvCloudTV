package com.nuvio.tv.ui.screens.search

import com.lagradost.cloudstream3.TvType
import com.nuvio.tv.core.tmdb.TmdbEnrichment
import com.nuvio.tv.core.tmdb.TmdbMetadataService
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import com.nuvio.tv.data.remote.api.TmdbDiscoverResponse
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.TmdbSettings
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

// Use the existing TMDB client and response model; TmdbApi only exposes TV title search.
internal interface CloudTitleSearch {
    @GET("search/{kind}")
    suspend fun search(
        @Path("kind") kind: String,
        @Query("api_key") key: String,
        @Query("query") title: String,
        @Query("language") language: String,
        @Query("year") movieYear: Int?,
        @Query("first_air_date_year") seriesYear: Int?
    ): TmdbDiscoverResponse
}

private val spaces = Regex("\\s+")
private fun String.titleKey() = trim().lowercase().replace(spaces, " ")

internal fun TmdbDiscoverResponse.exactCloudId(title: String, year: Int, movie: Boolean): Int? {
    val expected = title.titleKey()
    if (expected.isBlank() || year !in 1800..2199 || (totalPages ?: 1) > 1) return null
    return results.orEmpty().filter { row ->
        val date = if (movie) row.releaseDate else row.firstAirDate
        val names = if (movie) listOf(row.title, row.originalTitle) else listOf(row.name, row.originalName)
        row.id > 0 && date?.substringBefore('-') == year.toString() && names.any { it?.titleKey() == expected }
    }.singleOrNull()?.id
}

internal class CloudMetadata @Inject constructor(
    @Named("tmdb") private val retrofit: Retrofit,
    private val tmdb: TmdbService,
    private val metadata: TmdbMetadataService,
    preferences: TmdbSettingsDataStore
) {
    val settings = preferences.settings
    private val search by lazy { retrofit.create(CloudTitleSearch::class.java) }

    private data class Key(val title: String, val year: Int, val movie: Boolean, val language: String)
    private val cache = android.util.LruCache<Key, TmdbEnrichment>(50)

    suspend fun lookup(title: String, year: Int?, type: TvType?, options: TmdbSettings): TmdbEnrichment? {
        if (!options.enabled || title.isBlank() || year == null || year !in 1800..2199) return null
        if (!options.useArtwork && !options.useBasicInfo && !options.useDetails && !options.useCredits) return null
        val movie = when (type) {
            TvType.Movie, TvType.AnimeMovie -> true
            TvType.TvSeries, TvType.Anime, TvType.AsianDrama, TvType.Cartoon -> false
            else -> return null
        }
        val key = Key(title.titleKey(), year, movie, options.language)
        cache.get(key)?.let { return it }
        return withTimeoutOrNull(8_000) {
            providerCall {
                val response = search.search(if (movie) "movie" else "tv", tmdb.apiKey(), title.trim(), options.language,
                    year.takeIf { movie }, year.takeUnless { movie })
                val id = response.exactCloudId(title, year, movie) ?: return@providerCall null
                metadata.fetchEnrichment(id.toString(), if (movie) ContentType.MOVIE else ContentType.SERIES, options.language)?.also { cache.put(key, it) }
            }
        }
    }
}
