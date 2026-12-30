package com.nuvio.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lightweight, zero-blur Apple TV (tvOS)-inspired frosted dark glass surfaces and specular
 * hairline borders. Pure gradients + 1dp strokes render in a single GPU pass with zero
 * RenderEffect/offscreen blur cost, making them ideal for 1 GB and 2 GB RAM TV hardware.
 */
@Immutable
object AppleGlass {
    val ObsidianCanvas = Color(0xFF060608)
    val ElevatedTop = Color(0xEB1D1D24)      // ~92% dark cool slate
    val ElevatedBottom = Color(0xF5111116)   // ~96% obsidian slate
    val SubtleFillTop = Color(0xE018181F)
    val SubtleFillBottom = Color(0xEC101014)
    val PillTop = Color(0xD922222A)
    val PillBottom = Color(0xE616161C)

    val SpecularTop = Color(0x38FFFFFF)      // ~22% crisp top highlight
    val SpecularMid = Color(0x14FFFFFF)      // ~8% mid glass edge
    val SpecularBottom = Color(0x1AFFFFFF)   // ~10% soft bottom rim

    val SurfaceBrush: Brush = Brush.verticalGradient(
        colors = listOf(ElevatedTop, ElevatedBottom)
    )

    val PanelBrush: Brush = Brush.verticalGradient(
        colors = listOf(SubtleFillTop, SubtleFillBottom)
    )

    val PillBrush: Brush = Brush.verticalGradient(
        colors = listOf(PillTop, PillBottom)
    )

    val SpecularBorderBrush: Brush = Brush.verticalGradient(
        colors = listOf(SpecularTop, SpecularMid, SpecularBottom)
    )

    val SubtleSpecularBorderBrush: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0x28FFFFFF),
            Color(0x0DFFFFFF),
            Color(0x12FFFFFF)
        )
    )

    val ChipFill: Color = Color(0x1FFFFFFF)
    val ChipBorder: Color = Color(0x33FFFFFF)
    val FocusPillFill: Color = Color(0x26FFFFFF)
}

fun Modifier.appleGlassSurface(
    shape: Shape,
    brush: Brush = AppleGlass.SurfaceBrush,
    borderBrush: Brush = AppleGlass.SpecularBorderBrush,
    borderWidth: Dp = 1.dp
): Modifier = this
    .background(brush = brush, shape = shape)
    .border(width = borderWidth, brush = borderBrush, shape = shape)
