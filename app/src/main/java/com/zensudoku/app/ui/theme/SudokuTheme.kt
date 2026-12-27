package com.zensudoku.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.zensudoku.app.data.AppTheme

data class SudokuColorPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val boardSurface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val givenText: Color,
    val userText: Color,
    val noteText: Color,
    val noteHighlightText: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val cellSelected: Color,
    val cellSelectedBorder: Color,
    val cellPeer: Color,
    val cellSameDigit: Color,
    val cellHint: Color,
    val cellHintBorder: Color,
    val cellErrorBg: Color,
    val errorText: Color,
    val gridThin: Color,
    val gridBold: Color,
    val cardBorder: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color
)

private val PaperPalette = SudokuColorPalette(
    isDark = false,
    background = Color(0xFFF7F4EE),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEEE9DF),
    boardSurface = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF1E293B),
    textSecondary = Color(0xFF64748B),
    givenText = Color(0xFF1E293B),
    userText = Color(0xFF2563EB),
    noteText = Color(0xFF64748B),
    noteHighlightText = Color(0xFF1D4ED8),
    accent = Color(0xFF2563EB),
    accentSoft = Color(0xFFDBEAFE),
    onAccent = Color(0xFFFFFFFF),
    cellSelected = Color(0xFFBFDBFE),
    cellSelectedBorder = Color(0xFF2563EB),
    cellPeer = Color(0xFFEDF4FF),
    cellSameDigit = Color(0xFFD6E7FF),
    cellHint = Color(0xFFDCFCE7),
    cellHintBorder = Color(0xFF16A34A),
    cellErrorBg = Color(0xFFFEE2E2),
    errorText = Color(0xFFDC2626),
    gridThin = Color(0xFFD6D3CD),
    gridBold = Color(0xFF334155),
    cardBorder = Color(0xFFE5DFD3),
    success = Color(0xFF15803D),
    successSoft = Color(0xFFDCFCE7),
    warning = Color(0xFFD97706)
)

private val DarkPalette = SudokuColorPalette(
    isDark = true,
    background = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    surfaceAlt = Color(0xFF273549),
    boardSurface = Color(0xFF1B2537),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    givenText = Color(0xFFF1F5F9),
    userText = Color(0xFF60A5FA),
    noteText = Color(0xFF94A3B8),
    noteHighlightText = Color(0xFF93C5FD),
    accent = Color(0xFF60A5FA),
    accentSoft = Color(0xFF1E3A5F),
    onAccent = Color(0xFF0B1120),
    cellSelected = Color(0xFF254B7C),
    cellSelectedBorder = Color(0xFF60A5FA),
    cellPeer = Color(0xFF24334B),
    cellSameDigit = Color(0xFF1D3E68),
    cellHint = Color(0xFF143D2B),
    cellHintBorder = Color(0xFF4ADE80),
    cellErrorBg = Color(0xFF451A1A),
    errorText = Color(0xFFF87171),
    gridThin = Color(0xFF334155),
    gridBold = Color(0xFF94A3B8),
    cardBorder = Color(0xFF334155),
    success = Color(0xFF4ADE80),
    successSoft = Color(0xFF143D2B),
    warning = Color(0xFFFBBF24)
)

private val SagePalette = SudokuColorPalette(
    isDark = false,
    background = Color(0xFFEEF4EF),
    surface = Color(0xFFFAFDFB),
    surfaceAlt = Color(0xFFE0EBE2),
    boardSurface = Color(0xFFFAFDFB),
    textPrimary = Color(0xFF1B3B2B),
    textSecondary = Color(0xFF567365),
    givenText = Color(0xFF1B3B2B),
    userText = Color(0xFF0F766E),
    noteText = Color(0xFF567365),
    noteHighlightText = Color(0xFF0F766E),
    accent = Color(0xFF0F766E),
    accentSoft = Color(0xFFCCFBF1),
    onAccent = Color(0xFFFFFFFF),
    cellSelected = Color(0xFFB5E3D8),
    cellSelectedBorder = Color(0xFF0F766E),
    cellPeer = Color(0xFFE3F0E7),
    cellSameDigit = Color(0xFFC9E8DC),
    cellHint = Color(0xFFFEF3C7),
    cellHintBorder = Color(0xFFD97706),
    cellErrorBg = Color(0xFFFEE2E2),
    errorText = Color(0xFFDC2626),
    gridThin = Color(0xFFC6D6CB),
    gridBold = Color(0xFF284D3B),
    cardBorder = Color(0xFFD4E2D8),
    success = Color(0xFF15803D),
    successSoft = Color(0xFFDCFCE7),
    warning = Color(0xFFD97706)
)

val LocalSudokuColors = staticCompositionLocalOf { PaperPalette }

fun paletteForTheme(theme: AppTheme): SudokuColorPalette = when (theme) {
    AppTheme.PAPER -> PaperPalette
    AppTheme.DARK -> DarkPalette
    AppTheme.SAGE -> SagePalette
}

@Composable
fun ZenSudokuTheme(
    appTheme: AppTheme,
    content: @Composable () -> Unit
) {
    val palette = paletteForTheme(appTheme)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.textPrimary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = palette.errorText
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.textPrimary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = palette.errorText
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !palette.isDark
                controller.isAppearanceLightNavigationBars = !palette.isDark
            }
        }
    }

    CompositionLocalProvider(LocalSudokuColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
