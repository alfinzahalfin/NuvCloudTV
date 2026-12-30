package com.nuvio.tv.ui.screens.settings

import android.content.SharedPreferences
import com.nuvio.tv.ui.screens.player.CloudMark
import org.json.JSONArray
import org.json.JSONObject

private fun kind(key: String): String? = when {
    key.startsWith("done:resume:") || key in setOf("fallback", "rotate") -> "flag"
    key in setOf("home", "source", "priority", "repoFilter") || key.startsWith("type:") || key.startsWith("order:") -> "text"
    key == "homeIndex" || key.startsWith("api_") -> "index"
    key in setOf("muted","pins") || key.startsWith("family:") || key.startsWith("titles:") || key.startsWith("hidden:") -> "set"
    key.startsWith("label:resume:") -> "text"
    key.startsWith("resume:") -> "mark"
    else -> null
}

internal const val catalogLimit = 1_048_576

internal fun exportProfile(prefs: SharedPreferences): ByteArray {
    val data = JSONObject()
    prefs.all.forEach { (key, value) ->
        if (kind(key) != null) data.put(key, if (value is Set<*>) JSONArray(value.toList()) else value)
    }
    return JSONObject().put("format", "NuvCloudTV/catalog/1").put("data", data)
        .toString().toByteArray().also { require(it.size <= catalogLimit) }
}

internal fun restoreProfile(prefs: SharedPreferences, json: String, validateOnly: Boolean = false) {
    require(json.toByteArray().size <= catalogLimit)
    val root = JSONObject(json)
    require(root.getString("format") == "NuvCloudTV/catalog/1")
    val data = root.getJSONObject("data")
    require(data.length() <= 10000)
    val editor = prefs.edit()
    for (key in data.keys()) {
        require(key.length <= 1024)
        val value = data.get(key)
        when (kind(key)) {
            "flag" -> editor.putBoolean(key, value as Boolean)
            "index" -> editor.putInt(key, (value as Int).also { require(it in 0..9999) })
            "text" -> editor.putString(key, (value as String).also { require(it.length <= 8192) })
            "mark" -> editor.putString(key, (value as String).also { require(CloudMark.parse(it) != null) })
            "set" -> {
                val array = value as JSONArray
                require(array.length() <= 10000)
                editor.putStringSet(key, (0 until array.length()).map {
                    (array.get(it) as String).also { item -> require(item.length <= 1024) }
                }.toSet())
            }
            else -> continue
        }
    }
    if (!validateOnly) check(editor.commit())
}
