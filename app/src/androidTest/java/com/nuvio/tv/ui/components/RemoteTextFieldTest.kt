package com.nuvio.tv.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import android.view.KeyEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.screens.player.PlayerEvent
import com.nuvio.tv.ui.screens.player.PlayerUiState
import com.nuvio.tv.ui.screens.player.QuickTracks
import com.nuvio.tv.ui.screens.player.TrackInfo
import org.junit.Rule
import org.junit.Test

class RemoteTextFieldTest {
    @get:Rule val compose = createComposeRule()

    @Test fun snapshotHistoryIsBounded() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val archive = com.nuvio.tv.ui.screens.settings.TvArchive(ctx, 98272)
        try {
            repeat(7) { archive.save(archive.create(false)); android.os.SystemClock.sleep(4) }
            org.junit.Assert.assertEquals(5, archive.list().size)
        } finally { archive.list().forEach { it.delete() } }
    }

    @Test fun tvSnapshotRoundTripWithoutDocumentPicker() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = ctx.getSharedPreferences("viewing_98271", 0)
        val profile = ctx.getSharedPreferences("cloud_browser_98271", 0)
        val archive = com.nuvio.tv.ui.screens.settings.TvArchive(ctx, 98271)
        prefs.edit().putString("theme", "Glass").apply()
        profile.edit().putString("private_token", "do-not-copy").putString("home", "demo").apply()
        val raw = archive.create(true)
        org.junit.Assert.assertFalse(raw.contains("do-not-copy"))
        archive.save(raw)
        val copy = archive.list().first().readText()
        prefs.edit().putString("theme", "Lite").apply()
        archive.accept(copy, false)
        org.junit.Assert.assertEquals("Lite", prefs.getString("theme", ""))
        org.junit.Assert.assertTrue(runCatching { archive.accept(copy.replace("Glass", "invalid"), true) }.isFailure)
        org.junit.Assert.assertEquals("Lite", prefs.getString("theme", ""))
        archive.accept(copy, true)
        org.junit.Assert.assertEquals("Glass", prefs.getString("theme", ""))
    }

    @Test fun remoteCanMoveBetweenAudioAndSubtitleColumns() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val state = PlayerUiState(
            audioTracks = listOf(TrackInfo(7, "Stereo", "en")),
            subtitleTracks = listOf(TrackInfo(9, "Indonesia", "id"))
        )
        val chosen = mutableListOf<PlayerEvent>()
        compose.setContent { QuickTracks(state, {}) { chosen.add(it) } }
        compose.waitForIdle()
        fun press(key: Int) {
            instrumentation.sendKeyDownUpSync(key)
            compose.waitForIdle()
        }
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Stereo").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Indonesia").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle {
            org.junit.Assert.assertEquals(listOf(PlayerEvent.OnSelectAudioTrack(7),
                PlayerEvent.OnSelectSubtitleTrack(9)), chosen)
        }
    }

    @Test fun arrowsPassThroughAndOkCanReopenEditor() {
        val start = FocusRequester()
        compose.setContent {
            var text by remember { mutableStateOf("") }
            Column {
                Box(Modifier.size(56.dp).testTag("above").focusRequester(start).focusable())
                Row {
                    RemoteTextField(text, "Shortcode", Modifier.width(220.dp).testTag("field")) { text = it }
                    Box(Modifier.size(56.dp).testTag("right").focusable())
                }
                Box(Modifier.size(56.dp).testTag("below").focusable())
            }
        }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_UP)
        compose.runOnIdle { start.requestFocus() }
        fun press(tag: String, key: Int) {
            try {
                compose.onNodeWithTag(tag).assertIsFocused()
            } catch (failure: AssertionError) {
                throw AssertionError("Expected focus on $tag before ${KeyEvent.keyCodeToString(key)}", failure)
            }
            instrumentation.sendKeyDownUpSync(key)
            compose.waitForIdle()
        }
        press("above", KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        press("field", KeyEvent.KEYCODE_DPAD_DOWN)
        press("below", KeyEvent.KEYCODE_DPAD_UP)
        press("field", KeyEvent.KEYCODE_DPAD_RIGHT)
        press("right", KeyEvent.KEYCODE_DPAD_LEFT)
        press("field", KeyEvent.KEYCODE_DPAD_CENTER)
        compose.waitUntil(5000) { compose.onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size == 1 }
        compose.onNode(hasSetTextAction()).performTextInput("0751")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitForIdle()
        compose.waitUntil(5000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("0751").assertIsDisplayed()
        press("field", KeyEvent.KEYCODE_DPAD_CENTER)
        compose.waitUntil(5000) { compose.onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size == 1 }
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }
}
