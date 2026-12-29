package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.Stream

/** Pass resolved episode links once, without writing signed URLs or headers to disk. */
internal object ProviderSources {
    private data class Pending(val profile: Int, val url: String, val streams: List<Stream>, val created: Long)
    private var pending: Pending? = null

    @Synchronized
    fun set(profile: Int, url: String, streams: List<Stream>) {
        pending = Pending(profile, url, streams, System.nanoTime())
    }

    @Synchronized
    fun take(profile: Int, url: String): List<Stream> {
        val entry = pending ?: return emptyList()
        pending = null
        return if (entry.profile == profile && entry.url == url &&
            System.nanoTime() - entry.created in 0L..120_000_000_000L
        ) entry.streams else emptyList()
    }
}
