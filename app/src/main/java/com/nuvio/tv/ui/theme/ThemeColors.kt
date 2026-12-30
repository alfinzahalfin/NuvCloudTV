package com.nuvio.tv.ui.theme

import androidx.compose.ui.graphics.Color
import com.nuvio.tv.domain.model.AppTheme
import com.nuvio.tv.domain.model.CustomThemeColors

data class ThemeColorPalette(
    val secondary: Color,
    val secondaryVariant: Color,
    val onSecondary: Color = NuvioPrimitives.white,
    val onSecondaryVariant: Color = NuvioPrimitives.white,
    val accentGradient: List<Color> = listOf(secondary),
    val focusRing: Color,
    val focusRingGradient: List<Color> = listOf(focusRing),
    val focusBackground: Color,
    val background: Color = NuvioPrimitives.neutral950,
    val backgroundElevated: Color = NuvioPrimitives.neutral900,
    val backgroundCard: Color = NuvioPrimitives.neutral825,
    val surface: Color = NuvioPrimitives.neutral875,
    val surfaceVariant: Color = NuvioPrimitives.neutral800,
    val panel: Color = NuvioPrimitives.neutral900,
    val overlay: Color = Color(0xD9000000),
    val field: Color = NuvioPrimitives.neutral850,
    val menu: Color = NuvioPrimitives.neutral875,
    val modal: Color = NuvioPrimitives.neutral900,
    val playerOverlay: Color = Color(0xCC000000)
)

object ThemeColors {
    val Crimson = ThemeColorPalette(
        secondary = NuvioPrimitives.red500,
        secondaryVariant = NuvioPrimitives.red600,
        focusRing = NuvioPrimitives.red300,
        focusBackground = Color(0xFF3D1A1A),
        backgroundCard = Color(0xFF241A1A)
    )

    val Ocean = ThemeColorPalette(
        secondary = NuvioPrimitives.blue500,
        secondaryVariant = NuvioPrimitives.blue700,
        focusRing = NuvioPrimitives.blue300,
        focusBackground = Color(0xFF1A2D3D),
        background = Color(0xFF0D0D0F),
        backgroundElevated = Color(0xFF1A1A1E),
        backgroundCard = Color(0xFF1A1F24)
    )

    val Violet = ThemeColorPalette(
        secondary = NuvioPrimitives.violet500,
        secondaryVariant = NuvioPrimitives.violet700,
        focusRing = NuvioPrimitives.violet300,
        focusBackground = Color(0xFF2D1A3D),
        background = Color(0xFF0D0D0F),
        backgroundElevated = Color(0xFF1A1A1E),
        backgroundCard = Color(0xFF1F1A24)
    )

    val Emerald = ThemeColorPalette(
        secondary = NuvioPrimitives.green500,
        secondaryVariant = NuvioPrimitives.green700,
        focusRing = NuvioPrimitives.green300,
        focusBackground = Color(0xFF1A3D1E),
        backgroundCard = Color(0xFF1A241A)
    )

    val Amber = ThemeColorPalette(
        secondary = NuvioPrimitives.amber500,
        secondaryVariant = NuvioPrimitives.amber700,
        focusRing = NuvioPrimitives.amber300,
        focusBackground = Color(0xFF3D2D1A),
        background = Color(0xFF0F0D0D),
        backgroundElevated = Color(0xFF1E1A1A),
        backgroundCard = Color(0xFF24201A)
    )

    val Rose = ThemeColorPalette(
        secondary = NuvioPrimitives.rose500,
        secondaryVariant = NuvioPrimitives.rose700,
        focusRing = NuvioPrimitives.rose300,
        focusBackground = Color(0xFF3D1A2D),
        backgroundCard = Color(0xFF241A1F)
    )

    val White = ThemeColorPalette(
        secondary = NuvioPrimitives.neutral100,
        secondaryVariant = NuvioPrimitives.neutral200,
        onSecondary = NuvioPrimitives.neutral925,
        onSecondaryVariant = NuvioPrimitives.neutral925,
        focusRing = NuvioPrimitives.white,
        focusBackground = Color(0xFF2C2C36),
        background = NuvioPrimitives.neutral950,
        backgroundElevated = NuvioPrimitives.neutral900,
        backgroundCard = Color(0xFF1C1C23),
        surface = NuvioPrimitives.neutral875,
        surfaceVariant = NuvioPrimitives.neutral800,
        panel = NuvioPrimitives.neutral900,
        overlay = Color(0xD9040406),
        field = NuvioPrimitives.neutral850,
        menu = NuvioPrimitives.neutral875,
        modal = NuvioPrimitives.neutral900,
        playerOverlay = Color(0xCC040406)
    )

    val Midnight = White.copy(
        background = Color(0xFF070E1B), backgroundElevated = Color(0xFF101C30),
        backgroundCard = Color(0xFF162439), focusBackground = Color(0xFF28405A),
        focusRingGradient = listOf(Color.White, Color(0xFF8CEBFF))
    )
    val Obsidian = White.copy(
        background = Color.Black, backgroundElevated = Color(0xFF090909),
        backgroundCard = Color(0xFF141414), panel = Color(0xFF0D0D0D), menu = Color(0xFF101010)
    )
    val Aurora = Midnight.copy(
        secondary = Color(0xFF7BE6FF), secondaryVariant = Color(0xFFBCA2FF),
        accentGradient = listOf(Color(0xFF7BE6FF), Color(0xFFBCA2FF)),
        focusRingGradient = listOf(Color(0xFF74EEFF), Color(0xFFBD9EFF)),
        background = Color(0xFF100D20), backgroundCard = Color(0xFF261D3A)
    )
    val Frost = White.copy(
        background = Color(0xFF151E29), backgroundElevated = Color(0xFF263340),
        backgroundCard = Color(0xFF344455), focusBackground = Color(0xFF43576B),
        secondary = Color(0xFFE1F6FF), accentGradient = listOf(Color.White, Color(0xFFB9E8FC))
    )
    val Dynamic = Midnight.copy(
        secondary = Color(0xFF82F4F2), accentGradient = listOf(Color(0xFF82F4F2), Color.White)
    )

    fun getColorPalette(
        theme: AppTheme,
        customColors: CustomThemeColors = CustomThemeColors.Default
    ): ThemeColorPalette {
        return when (theme) {
            AppTheme.CUSTOM -> customColors.toColorPalette()
            AppTheme.GOLD -> SupporterThemeColors.Gold
            AppTheme.JADE -> SupporterThemeColors.Jade
            AppTheme.ROSE_GOLD -> SupporterThemeColors.RoseGold
            AppTheme.ARCTIC_BLUE -> SupporterThemeColors.ArcticBlue
            AppTheme.GRAPHITE -> SupporterThemeColors.Graphite
            AppTheme.CRIMSON -> Crimson
            AppTheme.OCEAN -> Ocean
            AppTheme.VIOLET -> Violet
            AppTheme.EMERALD -> Emerald
            AppTheme.AMBER -> Amber
            AppTheme.ROSE -> Rose
            AppTheme.WHITE -> White
            AppTheme.MIDNIGHT -> Midnight
            AppTheme.OBSIDIAN -> Obsidian
            AppTheme.AURORA -> Aurora
            AppTheme.FROST -> Frost
            AppTheme.DYNAMIC -> Dynamic
        }
    }
}
