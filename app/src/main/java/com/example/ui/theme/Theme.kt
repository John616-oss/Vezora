package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.ThemeModes

data class VezoraExtraColors(
    val income: Color = IncomeGreen,
    val expense: Color = ExpenseRed,
    val warning: Color = WarningAmber,
    val goldPrimary: Color = GoldPrimary,
    val goldSecondary: Color = GoldSecondary,
    val cardElevated: Color = NavyElevatedBg,
    val borderSubtle: Color = NavyBorder
)

val LocalVezoraColors = staticCompositionLocalOf { VezoraExtraColors() }

private val DarkNavyColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = NavyPrimaryBg,
    primaryContainer = GoldSoft,
    onPrimaryContainer = GoldPrimary,
    secondary = GoldSecondary,
    onSecondary = NavyPrimaryBg,
    secondaryContainer = NavyElevatedBg,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = IncomeGreen,
    onTertiary = NavyPrimaryBg,
    background = NavyPrimaryBg,
    onBackground = TextPrimaryDark,
    surface = NavySecondaryBg,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavyCardBg,
    onSurfaceVariant = TextSecondaryDark,
    outline = NavyBorder,
    error = ExpenseRed,
    onError = NavyPrimaryBg
)

private val RoyalObsidianColorScheme = darkColorScheme(
    primary = ObsidianGold,
    onPrimary = ObsidianPrimaryBg,
    primaryContainer = GoldSoft,
    onPrimaryContainer = ObsidianGold,
    secondary = GoldSecondary,
    onSecondary = ObsidianPrimaryBg,
    secondaryContainer = ObsidianCardBg,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = IncomeGreen,
    onTertiary = ObsidianPrimaryBg,
    background = ObsidianPrimaryBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSecondaryBg,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianCardBg,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFF28324B),
    error = ExpenseRed,
    onError = ObsidianPrimaryBg
)

private val LightLuxuryColorScheme = lightColorScheme(
    primary = NavyPrimaryBg,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF4EBD1),
    onPrimaryContainer = NavyPrimaryBg,
    secondary = GoldSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryBg,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = Color(0xFF1F9A64),
    onTertiary = Color.White,
    background = LightPrimaryBg,
    onBackground = TextPrimaryLight,
    surface = LightSecondaryBg,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightCardBg,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightBorder,
    error = Color(0xFFD64545),
    onError = Color.White
)

private val VezoraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun VezoraTheme(
    themeMode: String = ThemeModes.DARK_NAVY,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeModes.LIGHT -> LightLuxuryColorScheme
        ThemeModes.ROYAL_OBSIDIAN -> RoyalObsidianColorScheme
        else -> DarkNavyColorScheme
    }

    val extraColors = when (themeMode) {
        ThemeModes.LIGHT -> VezoraExtraColors(
            income = Color(0xFF1F9A64),
            expense = Color(0xFFD64545),
            warning = Color(0xFFD97706),
            goldPrimary = Color(0xFFB58C35),
            goldSecondary = Color(0xFF8C6B23),
            cardElevated = Color(0xFFEEF1F7),
            borderSubtle = LightBorder
        )
        ThemeModes.ROYAL_OBSIDIAN -> VezoraExtraColors(
            goldPrimary = ObsidianGold,
            goldSecondary = GoldSecondary,
            cardElevated = Color(0xFF1D263F),
            borderSubtle = Color(0xFF28324B)
        )
        else -> VezoraExtraColors()
    }

    CompositionLocalProvider(LocalVezoraColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VezoraTypography,
            shapes = VezoraShapes,
            content = content
        )
    }
}
