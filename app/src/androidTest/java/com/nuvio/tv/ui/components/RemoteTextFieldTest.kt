package com.nuvio.tv.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test

class RemoteTextFieldTest {
    @get:Rule val compose = createComposeRule()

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
        compose.runOnIdle { start.requestFocus() }
        fun press(tag: String, key: Key) {
            compose.onNodeWithTag(tag).assertIsFocused().performKeyInput { pressKey(key) }
            compose.waitForIdle()
        }
        press("above", Key.DirectionDown)
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        press("field", Key.DirectionDown)
        press("below", Key.DirectionUp)
        press("field", Key.DirectionRight)
        press("right", Key.DirectionLeft)
        press("field", Key.DirectionCenter)
        compose.onNode(hasSetTextAction()).performTextInput("0751")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitForIdle()
        compose.onNodeWithText("0751").assertIsDisplayed()
        press("field", Key.DirectionCenter)
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }
}
