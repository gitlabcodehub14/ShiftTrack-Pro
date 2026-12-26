package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemePalette(
    val title: String,
    val subtitle: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val surfaceColor: Color
) {
    INDUSTRIAL_CRIMSON(
        title = "Crimson & Pearlescent Purple",
        subtitle = "Dark Velvet Crimson Blood Red with Pearlescent Tinted Purple Trimming",
        primaryColor = Color(0xFF9F1239),
        secondaryColor = Color(0xFF7E22CE),
        surfaceColor = Color(0xFF1E1524)
    ),
    MIDNIGHT_EMERALD(
        title = "Midnight Emerald",
        subtitle = "Soothing Deep Pine & Mint green tones",
        primaryColor = Color(0xFF10B981),
        secondaryColor = Color(0xFF34D399),
        surfaceColor = Color(0xFF13221B)
    ),
    DEEP_OCEAN(
        title = "Deep Ocean",
        subtitle = "Calm Navy Slate with Sky Blue accents",
        primaryColor = Color(0xFF38BDF8),
        secondaryColor = Color(0xFF6366F1),
        surfaceColor = Color(0xFF131D2E)
    ),
    AMBER_OBSIDIAN(
        title = "Amber Obsidian",
        subtitle = "Warm Amber Gold on Charcoal Black",
        primaryColor = Color(0xFFF59E0B),
        secondaryColor = Color(0xFFFB923C),
        surfaceColor = Color(0xFF211D18)
    ),
    SLATE_ROYAL(
        title = "Slate Royal",
        subtitle = "Soft Lavender Violet on Slate Gray",
        primaryColor = Color(0xFFA855F7),
        secondaryColor = Color(0xFF818CF8),
        surfaceColor = Color(0xFF1E1B2E)
    )
}

fun getThemeColorScheme(palette: AppThemePalette): ColorScheme {
    return when (palette) {
        AppThemePalette.INDUSTRIAL_CRIMSON -> darkColorScheme(
            primary = BloodRed,
            onPrimary = Color.White,
            primaryContainer = BloodRedDark,
            onPrimaryContainer = Color(0xFFFFD1DC),
            secondary = RoyalPurple,
            onSecondary = Color.White,
            secondaryContainer = RoyalPurpleDark,
            onSecondaryContainer = LavenderPurpleLight,
            tertiary = LavenderPurple,
            onTertiary = Color.White,
            tertiaryContainer = RoyalPurpleDark,
            onTertiaryContainer = LavenderPurpleLight,
            background = GunmetalDarkest,
            onBackground = GunmetalTextLight,
            surface = GunmetalDark,
            onSurface = GunmetalTextLight,
            surfaceVariant = GunmetalSurface,
            onSurfaceVariant = GunmetalTextMuted,
            outline = PearlescentPurpleTrim,
            outlineVariant = GunmetalBorder,
            error = CrimsonAlert,
            onError = Color.White
        )
        AppThemePalette.MIDNIGHT_EMERALD -> darkColorScheme(
            primary = Color(0xFF10B981),
            onPrimary = Color(0xFF042F1E),
            primaryContainer = Color(0xFF065F46),
            onPrimaryContainer = Color(0xFFA7F3D0),
            secondary = Color(0xFF1E3A2F),
            onSecondary = Color(0xFFD1FAE5),
            secondaryContainer = Color(0xFF132A22),
            onSecondaryContainer = Color(0xFFE2E8F0),
            tertiary = Color(0xFF34D399),
            onTertiary = Color(0xFF064E3B),
            tertiaryContainer = Color(0xFF047857),
            onTertiaryContainer = Color(0xFFD1FAE5),
            background = Color(0xFF0A1410),
            onBackground = Color(0xFFE2E8F0),
            surface = Color(0xFF101F18),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF162B21),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF264E3C),
            outlineVariant = Color(0xFF162B21),
            error = CrimsonAlert,
            onError = Color.White
        )
        AppThemePalette.DEEP_OCEAN -> darkColorScheme(
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF082F49),
            primaryContainer = Color(0xFF0369A1),
            onPrimaryContainer = Color(0xFFE0F2FE),
            secondary = Color(0xFF1E293B),
            onSecondary = Color(0xFFE2E8F0),
            secondaryContainer = Color(0xFF0F172A),
            onSecondaryContainer = Color(0xFFCBD5E1),
            tertiary = Color(0xFF818CF8),
            onTertiary = Color(0xFF1E1B4B),
            tertiaryContainer = Color(0xFF4338CA),
            onTertiaryContainer = Color(0xFFE0E7FF),
            background = Color(0xFF080D1A),
            onBackground = Color(0xFFE2E8F0),
            surface = Color(0xFF0F172A),
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = Color(0xFF1E293B),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF334155),
            outlineVariant = Color(0xFF1E293B),
            error = CrimsonAlert,
            onError = Color.White
        )
        AppThemePalette.AMBER_OBSIDIAN -> darkColorScheme(
            primary = Color(0xFFF59E0B),
            onPrimary = Color(0xFF451A03),
            primaryContainer = Color(0xFF92400E),
            onPrimaryContainer = Color(0xFFFEF3C7),
            secondary = Color(0xFF292524),
            onSecondary = Color(0xFFF5F5F4),
            secondaryContainer = Color(0xFF1C1917),
            onSecondaryContainer = Color(0xFFE7E5E4),
            tertiary = Color(0xFFFB923C),
            onTertiary = Color(0xFF431407),
            tertiaryContainer = Color(0xFF9A3412),
            onTertiaryContainer = Color(0xFFFFEDD5),
            background = Color(0xFF110F0D),
            onBackground = Color(0xFFF5F5F4),
            surface = Color(0xFF1C1917),
            onSurface = Color(0xFFFAFAF9),
            surfaceVariant = Color(0xFF292524),
            onSurfaceVariant = Color(0xFFA8A29E),
            outline = Color(0xFF44403C),
            outlineVariant = Color(0xFF292524),
            error = CrimsonAlert,
            onError = Color.White
        )
        AppThemePalette.SLATE_ROYAL -> darkColorScheme(
            primary = Color(0xFFA855F7),
            onPrimary = Color(0xFF3B0764),
            primaryContainer = Color(0xFF6B21A8),
            onPrimaryContainer = Color(0xFFF3E8FF),
            secondary = Color(0xFF231F33),
            onSecondary = Color(0xFFE2E8F0),
            secondaryContainer = Color(0xFF181524),
            onSecondaryContainer = Color(0xFFCBD5E1),
            tertiary = Color(0xFF818CF8),
            onTertiary = Color(0xFF1E1B4B),
            tertiaryContainer = Color(0xFF4338CA),
            onTertiaryContainer = Color(0xFFE0E7FF),
            background = Color(0xFF0F0D17),
            onBackground = Color(0xFFE2E8F0),
            surface = Color(0xFF181524),
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = Color(0xFF231F33),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF3D3754),
            outlineVariant = Color(0xFF231F33),
            error = CrimsonAlert,
            onError = Color.White
        )
    }
}

@Composable
fun ShiftTrackTheme(
    palette: AppThemePalette = AppThemePalette.INDUSTRIAL_CRIMSON,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = getThemeColorScheme(palette),
        typography = Typography,
        content = content
    )
}
