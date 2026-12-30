package com.nuvio.tv.ui.screens.home

import androidx.compose.runtime.Composable

@Composable
internal fun CloudHome(onSearch: () -> Unit, onManage: () -> Unit, onPlay: (String) -> Unit,
    standard: @Composable () -> Unit) = standard()
