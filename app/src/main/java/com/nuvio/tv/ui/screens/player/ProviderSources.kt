package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.Stream

/** Pass resolved episode links once, without writing signed URLs or headers to disk. */
internal object ProviderSources {
    data class Pending(val profile: Int, val url: String, val streams: List<Stream>, val created: Long, val key: String?,
        val refresh: (suspend () -> Stream?)?,
        val reload: (suspend () -> List<Stream>)?)
    private var pending: Pending? = null

    @Synchronized
    fun set(profile: Int, url: String, streams: List<Stream>, key: String? = null,
            refresh: (suspend () -> Stream?)? = null,
            reload: (suspend () -> List<Stream>)? = null) {
        pending = Pending(profile, url, streams, System.nanoTime(), key, refresh, reload)
    }

    @Synchronized
    fun take(profile: Int, url: String) = consume(profile, url)?.streams.orEmpty()

    @Synchronized
    fun consume(profile: Int, url: String): Pending? {
        val entry = pending ?: return null
        pending = null
        return if (entry.profile == profile && entry.url == url &&
            System.nanoTime() - entry.created in 0L..120_000_000_000L
        ) entry else null
    }
}
