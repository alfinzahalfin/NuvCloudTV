package com.nuvio.tv.core.plugin.cloudstream

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import java.net.SocketTimeoutException
import java.net.UnknownHostException

internal enum class LinkIssue { TIMEOUT, DNS, INCOMPATIBLE, FAILURE, UNSUPPORTED, EMPTY }

internal fun providerTimeout(hint: Long?, fallback: Long): Long =
    hint?.takeIf { it > 0 }?.coerceAtMost(120_000L) ?: fallback

internal fun playbackUrl(raw: String): String? {
    val value = raw.trim()
    val url = when {
        value.startsWith("//") -> "https:$value"
        value.startsWith("https://", true) -> "https://" + value.substring(8)
        value.startsWith("http://", true) -> "http://" + value.substring(7)
        else -> return null
    }
    val host = url.substringAfter("://").takeWhile { it !in "/?#" }
    return url.takeIf { host.isNotBlank() && host.none(Char::isWhitespace) }
}

// The provider may emit usable links before one of its other servers fails.
internal suspend fun runLinkSession(timeout: Long, load: suspend () -> Unit): LinkIssue? = try {
    if (withTimeoutOrNull(timeout) { load(); true } == true) null else LinkIssue.TIMEOUT
} catch (e: CancellationException) {
    currentCoroutineContext().ensureActive()
    LinkIssue.TIMEOUT
} catch (_: UnknownHostException) {
    LinkIssue.DNS
} catch (_: SocketTimeoutException) {
    LinkIssue.TIMEOUT
} catch (_: LinkageError) {
    LinkIssue.INCOMPATIBLE
} catch (_: NotImplementedError) {
    LinkIssue.INCOMPATIBLE
} catch (_: Exception) {
    LinkIssue.FAILURE
}
