package com.nuvio.tv.ui.screens.settings

import org.junit.Assert.*
import org.junit.Test
import android.content.Context
import android.content.SharedPreferences
import io.mockk.*
import org.json.JSONObject
import java.io.File

class TvArchiveTest {
    private val editor = mockk<SharedPreferences.Editor>(relaxed = true) {
        every { commit() } returns true
    }
    private val prefs = mockk<SharedPreferences> {
        every { all } returns mapOf("performanceMode" to "BALANCED", "family:one" to setOf("title"))
        every { edit() } returns editor
    }
    private val context = mockk<Context> {
        every { noBackupFilesDir } returns File(".")
        every { getSharedPreferences(any(), any()) } returns prefs
    }
    private val archive = TvArchive(context, 1)

    @Test fun roundTripWithFutureKeys() {
        val json = JSONObject(archive.create(true))
        json.getJSONObject("settings").put("future", 7)
        json.getJSONObject("catalog").getJSONObject("data").put("future", true)
        archive.accept(json.toString(), true)
        verify { editor.putString("performanceMode", "BALANCED") }
        verify { editor.putStringSet("family:one", setOf("title")) }
        verify(exactly = 0) { editor.putInt("future", any()) }
    }

    @Test fun rejectInvalidValuesBeforeCommit() {
        val json = JSONObject(archive.create(true))
        json.getJSONObject("settings").put("performanceMode", "BROKEN")
        assertTrue(runCatching { archive.accept(json.toString(), true) }.isFailure)
        assertTrue(runCatching { archive.accept("x".repeat(1200001), true) }.isFailure)
        assertTrue(runCatching { restoreProfile(prefs, "{") }.isFailure)
        assertTrue(runCatching { restoreProfile(prefs, " ".repeat(catalogLimit + 1)) }.isFailure)
        verify(exactly = 0) { editor.commit() }
    }
}
