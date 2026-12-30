package com.nuvio.tv.ui.screens.home

import android.view.KeyEvent
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.nuvio.tv.domain.model.ScraperInfo
import org.junit.Rule
import org.junit.Test

class ProviderRemoteTest {
    @get:Rule val compose = createComposeRule()
    private val device = InstrumentationRegistry.getInstrumentation()
    private fun press(key: Int) {
        device.sendKeyDownUpSync(key)
        compose.waitForIdle()
    }

    @Test fun testAndChangeDnsWithoutLosingFocus() {
        val context = device.targetContext
        compose.setContent {
            com.nuvio.tv.ui.theme.NuvioTheme {
                androidx.compose.foundation.layout.Column {
                    com.nuvio.tv.ui.screens.settings.NetworkPanel(context, false)
                }
            }
        }
        val button = compose.onNodeWithText("Network & DNS test")
        button.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNode(hasText("Testing…") or hasText("Network & DNS test")).assertIsFocused()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Google"))
        compose.onNodeWithText("Google").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithText("Extension DNS · Google").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("System"))
        compose.onNodeWithText("System").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithText("Extension DNS · System").assertExists()
        org.junit.Assert.assertEquals("System", context.getSharedPreferences("catalog_dns", 0).getString("resolver", null))
    }

    @Test fun moveAcrossRepositoriesAtRowFive() {
        val prefs = device.targetContext.getSharedPreferences("testProviderDrawer", 0)
        prefs.edit().clear().putString("repoFilter", "A").commit()
        val repos = listOf("A","B","C").associateWith { "Repo $it" }
        val items = repos.keys.flatMap { repo -> (1..(if (repo == "C") 2 else 7)).map { i ->
            ScraperInfo("$repo$i", "Provider $repo$i", "", "1", "", emptyList(), true, true, null, emptyList(), repo, null)
        } }
        compose.setContent {
            ProviderDrawer(items, repos, items[4], "Standard", false, { emptyList() }, {}, prefs, {}, {}, { _, _ -> })
        }
        fun expect(name: String) {
            compose.waitUntil(5000) {
                compose.onAllNodes(hasText("Provider $name") and isFocused()).fetchSemanticsNodes().isNotEmpty()
            }
        }
        expect("A5")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        expect("B5")
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        expect("A5")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        expect("B5")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        expect("C2")
    }

    @Test fun featuredWrapsAndOpensTheDisplayedSlide() {
        val requester = FocusRequester()
        var choice = -1
        compose.setContent {
            FeaturedCard(listOf(FeatureSlide("First", null, ""), FeatureSlide("Second", null, "")),
                Modifier.focusRequester(requester)) { choice = it }
        }
        press(KeyEvent.KEYCODE_DPAD_UP)
        compose.runOnIdle { requester.requestFocus() }
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Second").assertIsDisplayed()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle { org.junit.Assert.assertEquals(1, choice) }
    }
}
