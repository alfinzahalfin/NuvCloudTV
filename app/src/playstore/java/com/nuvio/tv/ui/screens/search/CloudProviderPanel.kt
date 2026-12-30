package com.nuvio.tv.ui.screens.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester

@Composable
internal fun CloudProviderPanel(
    query: String,
    sourceFocus: FocusRequester,
    onMode: (Boolean, Boolean) -> Unit,
    onPlay: (String) -> Unit
) = Unit
