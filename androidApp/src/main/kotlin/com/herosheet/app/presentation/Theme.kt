package com.herosheet.app.presentation

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.herosheet.domain.settings.ThemeMode

/*
 * "Lantern" palettes (docs/design/lantern.md): dark-first, one warm amber accent, fixed colours instead of wallpaper-derived
 * ones so contrast is predictable at a gaming table. Roles carry game meaning, so screens use them consistently:
 *   primary   = accent (selection, proficiency, HP bar)      secondary = magic (spell slots, temp HP, concentration)
 *   tertiary  = healing                                       error     = damage and warnings
 * Measured WCAG contrast (docs/accessibility.md): text >= 11.9:1 on cards, secondary text >= 5.8:1, every accent >= 6.0:1.
 */
private val LightColors =
    lightColorScheme(
        primary = Color(0xFF8A4B10),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDDBD),
        onPrimaryContainer = Color(0xFF2E1500),
        inversePrimary = Color(0xFFF0A35B),
        secondary = Color(0xFF2F5BB0),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDCE6FF),
        onSecondaryContainer = Color(0xFF0E1E3D),
        tertiary = Color(0xFF1E6B47),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBDEED3),
        onTertiaryContainer = Color(0xFF002112),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        background = Color(0xFFF7F6F3),
        onBackground = Color(0xFF1B1C20),
        surface = Color(0xFFF7F6F3),
        onSurface = Color(0xFF1B1C20),
        surfaceVariant = Color(0xFFE0DDD5),
        onSurfaceVariant = Color(0xFF4E525B),
        surfaceTint = Color(0xFF8A4B10),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1EFEA),
        surfaceContainer = Color(0xFFECEAE4),
        surfaceContainerHigh = Color(0xFFE6E3DC),
        surfaceContainerHighest = Color(0xFFE0DDD5),
        inverseSurface = Color(0xFF2F3036),
        inverseOnSurface = Color(0xFFF1EFEA),
        outline = Color(0xFF737782),
        outlineVariant = Color(0xFFC9C6BE),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFFF0A35B),
        onPrimary = Color(0xFF2A1A08),
        primaryContainer = Color(0xFF3A2E1F),
        onPrimaryContainer = Color(0xFFF7C08A),
        inversePrimary = Color(0xFF8A4B10),
        secondary = Color(0xFF8FB4FF),
        onSecondary = Color(0xFF0E1E3D),
        secondaryContainer = Color(0xFF22304A),
        onSecondaryContainer = Color(0xFFDCE6FF),
        tertiary = Color(0xFF86D8AE),
        onTertiary = Color(0xFF0E2A1D),
        tertiaryContainer = Color(0xFF1F3A2E),
        onTertiaryContainer = Color(0xFFA8E8C6),
        error = Color(0xFFF59A9C),
        onError = Color(0xFF2A1214),
        errorContainer = Color(0xFF3A2326),
        onErrorContainer = Color(0xFFFFC9CA),
        background = Color(0xFF14161B),
        onBackground = Color(0xFFECEAE4),
        surface = Color(0xFF14161B),
        onSurface = Color(0xFFECEAE4),
        surfaceVariant = Color(0xFF262A33),
        onSurfaceVariant = Color(0xFFA3A7B0),
        surfaceTint = Color(0xFFF0A35B),
        surfaceContainerLowest = Color(0xFF0F1115),
        surfaceContainerLow = Color(0xFF1A1C22),
        surfaceContainer = Color(0xFF1D2027),
        surfaceContainerHigh = Color(0xFF22252D),
        surfaceContainerHighest = Color(0xFF262A33),
        inverseSurface = Color(0xFFECEAE4),
        inverseOnSurface = Color(0xFF1D2027),
        outline = Color(0xFF6D727D),
        outlineVariant = Color(0xFF343944),
    )

/** Rounder than the Material defaults: cards 14dp, sheets and dialogs 24dp (matches the Lantern mockups). */
private val LanternShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )

/** Tabular figures for every style that shows numbers (HP, AC, modifiers), so values do not shift width as they change. */
private val LanternTypography =
    Typography().let { t ->
        fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")
        fun TextStyle.label() = copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
        t.copy(
            displayLarge = t.displayLarge.tabular(),
            displayMedium = t.displayMedium.tabular(),
            displaySmall = t.displaySmall.tabular(),
            headlineLarge = t.headlineLarge.tabular().copy(fontWeight = FontWeight.Bold),
            headlineMedium = t.headlineMedium.tabular().copy(fontWeight = FontWeight.Bold),
            headlineSmall = t.headlineSmall.tabular().copy(fontWeight = FontWeight.Bold),
            titleLarge = t.titleLarge.tabular().copy(fontWeight = FontWeight.SemiBold),
            titleMedium = t.titleMedium.tabular().copy(fontWeight = FontWeight.SemiBold),
            titleSmall = t.titleSmall.tabular(),
            bodyLarge = t.bodyLarge.tabular(),
            bodyMedium = t.bodyMedium.tabular(),
            labelLarge = t.labelLarge.tabular(),
            labelMedium = t.labelMedium.tabular().label(),
            labelSmall = t.labelSmall.tabular().label(),
        )
    }

@Composable
fun HeroSheetTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark =
        when (mode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    val view = LocalView.current
    if (!view.isInEditMode) {
        // Status/navigation bar icons must follow the in-app choice, not just the system setting.
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        shapes = LanternShapes,
        typography = LanternTypography,
        content = content,
    )
}
