package com.nuvio.tv.ui.screens.player

import android.content.Context

/** Only retain a hash of the server host. Signed URLs, paths and headers stay in memory. */
internal object CloudPlayback {
    private fun host(url: String) = runCatching { java.net.URI(url).host?.lowercase()?.hashCode() }.getOrNull()
    private val failed = android.util.LruCache<Int, Long>(32)

    fun record(context: Context, profile: Int, url: String, success: Boolean) {
        val server = host(url) ?: return
        if (success) {
            failed.remove(server)
            context.getSharedPreferences("cloud_browser_$profile", 0).edit().putInt("lastPlayedHost", server).apply()
        } else failed.put(server, android.os.SystemClock.elapsedRealtime())
    }

    fun rank(url: String, last: Int): Int {
        val server = host(url) ?: return 0
        val time = failed.get(server)
        return when {
            time != null && android.os.SystemClock.elapsedRealtime() - time < 300_000L -> -1
            server == last -> 1
            else -> 0
        }
    }

    fun report(context: Context, engine: String, mime: String?, code: String, codec: String? = null) {
        val format = mime?.substringBefore(';')?.takeIf { it.matches(Regex("[a-zA-Z0-9.+/-]{1,64}")) } ?: "?"
        val video = codec?.takeIf { it.matches(Regex("[A-Za-z0-9./_-]{1,48}")) } ?: "?"
        val status = code.takeIf { it.matches(Regex("[A-Z0-9_]{1,80}")) } ?: "ERROR"
        val text = "${com.nuvio.tv.BuildConfig.VERSION_NAME} · Android ${android.os.Build.VERSION.SDK_INT}\n$engine · $format · Video $video\n$status"
        context.getSharedPreferences("tv_options", 0).edit().putString("playbackReport", text).apply()
    }
}
