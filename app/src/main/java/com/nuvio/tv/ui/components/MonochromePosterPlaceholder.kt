package com.nuvio.tv.ui.components

import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.tv.material3.Icon

@Composable
fun MonochromePosterPlaceholder(
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val base = NuvioTheme.colors.BackgroundCard
    val backgroundGradient = remember(base) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF202028),
                base.copy(alpha = 0.98f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                contentDescription?.let { description ->
                    Modifier.semantics { this.contentDescription = description }
                } ?: Modifier
            )
            .background(backgroundGradient)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(44.dp)
                .background(AppleGlass.ChipFill, CircleShape)
                .border(BorderStroke(NuvioTheme.spacing.hairline, AppleGlass.ChipBorder), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier
                    .size(NuvioTheme.spacing.xl)
                    .offset(x = NuvioTheme.spacing.hairline)
            )
        }
    }
}
