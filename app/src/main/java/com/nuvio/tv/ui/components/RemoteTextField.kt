package com.nuvio.tv.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text

// Directional navigation never enters the editor. Only an explicit click opens an IME window.
@Composable
internal fun RemoteTextField(value: String, hint: String, modifier: Modifier, change: (String) -> Unit) {
    val trigger = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.focusRequester(trigger).onFocusChanged { focused = it.isFocused }
        .background(if (focused) Color.White else Color(0xFF192434), shape)
        .border(1.dp, if (focused) Color.White else Color(0xFF40526D), shape)
        .clickable { editing = true }.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(value.ifEmpty { hint }, color = if (focused) Color.Black else Color(0xFFD3DFEF),
            fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    LaunchedEffect(editing, restore) {
        if (!editing && restore) {
            withFrameNanos { }
            trigger.requestFocus()
            restore = false
        }
    }
    if (!editing) return
    var draft by remember { mutableStateOf(value) }
    fun close() { restore = true; editing = false }
    Dialog(onDismissRequest = { close() }) {
        val input = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        fun save() {
            keyboard?.hide()
            change(draft.trim())
            close()
        }
        Column(Modifier.fillMaxWidth().background(Color(0xFF111B2C), RoundedCornerShape(22.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(hint, color = Color.White, fontSize = 17.sp)
            BasicTextField(value = draft, onValueChange = { draft = it }, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { save() }), cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth().focusRequester(input)
                    .background(Color(0xFF24364F), shape).padding(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.tv.material3.Button(onClick = { save() }) { Text("OK") }
                androidx.tv.material3.Button(onClick = { close() }) { Text(androidx.compose.ui.res.stringResource(android.R.string.cancel)) }
            }
        }
        LaunchedEffect(Unit) { input.requestFocus(); keyboard?.show() }
    }
}
