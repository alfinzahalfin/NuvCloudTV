package com.nuvio.tv.ui.screens.player

import android.content.SharedPreferences
import com.nuvio.tv.domain.model.WatchProgress
import java.util.UUID

internal fun cloudTitleKey(name: String, type: String?, year: Int?, url: String): String {
    val title = name.trim().lowercase().replace(Regex("\\s+"), " ")
    // Without a year and type a title alone can conflate unrelated remakes.
    val identity = if (year != null && type != null && title.isNotBlank()) "$title|$type|$year" else url
    return "resume:" + UUID.nameUUIDFromBytes(identity.toByteArray(Charsets.UTF_8))
}

internal data class CloudMark(val position: Long, val duration: Long, val time: Long) {
    val percent get() = (position.toDouble() * 100 / duration).toInt()
    fun encode() = "$position,$duration,$time"
    companion object {
        fun parse(raw: String?): CloudMark? {
            val fields = raw?.split(',') ?: return null
            if (fields.size != 3) return null
            val pos = fields[0].toLongOrNull() ?: return null
            val length = fields[1].toLongOrNull() ?: return null
            val time = fields[2].toLongOrNull() ?: return null
            return if (pos in 1L until length && time > 0L) CloudMark(pos, length, time) else null
        }
    }
}

internal fun SharedPreferences.cloudMark(key: String) = CloudMark.parse(getString(key, null))

internal fun PlayerRuntimeController.loadCloudMark(key: String) {
    val mark = context.getSharedPreferences("cloud_browser_$profileId", 0).cloudMark(key) ?: return
    pendingResumeProgress = WatchProgress(
        contentId = key, contentType = if (currentEpisode == null) "movie" else "series",
        name = "", poster = null, backdrop = null, logo = null, videoId = key,
        season = currentSeason, episode = currentEpisode, episodeTitle = null,
        position = mark.position, duration = mark.duration, lastWatched = mark.time
    )
}

internal fun PlayerRuntimeController.saveCloudMark(key: String, position: Long, duration: Long, ended: Boolean) {
    val prefs = context.getSharedPreferences("cloud_browser_$profileId", 0)
    if (ended || (duration > 0 && position >= duration * 0.96)) {
        prefs.edit().remove(key).remove("label:$key").putBoolean("done:$key", true).apply()
    } else if (position in 5000L until duration) {
        val title = _uiState.value.contentName ?: _uiState.value.title
        prefs.edit().remove("done:$key").putString(key, CloudMark(position, duration, System.currentTimeMillis()).encode())
            .putString("label:$key", title.take(240)).apply()
    }
}
