package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemePreset(
    val key: String,
    val title: String,
    val subtitle: String,
    val previewPrimary: Color,
    val previewAccent: Color
) {
    RAILWAY_CLASSIC(
        key = "RAILWAY_CLASSIC",
        title = "Railway Classic",
        subtitle = "Heritage Navy & Burnished Gold",
        previewPrimary = RailNavy,
        previewAccent = RailGoldBright
    ),
    VANDE_BHARAT(
        key = "VANDE_BHARAT",
        title = "Vande Bharat",
        subtitle = "Express Electric Blue & Saffron",
        previewPrimary = VandeBlue,
        previewAccent = VandeAmberBright
    ),
    TRICOLOR_PRIDE(
        key = "TRICOLOR_PRIDE",
        title = "Shatabdi Tricolor",
        subtitle = "Royal Cobalt, Saffron & Emerald",
        previewPrimary = TriCobalt,
        previewAccent = TriSaffron
    ),
    TEJAS_EMERALD(
        key = "TEJAS_EMERALD",
        title = "Tejas Emerald",
        subtitle = "Signal Green & Warm Gold",
        previewPrimary = TejasEmerald,
        previewAccent = TejasGoldBright
    );

    companion object {
        fun fromKey(key: String?): AppThemePreset =
            entries.firstOrNull { it.key == key } ?: RAILWAY_CLASSIC
    }
}

enum class AppDarkMode(val key: String, val label: String) {
    SYSTEM("SYSTEM", "System Auto"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark");

    companion object {
        fun fromKey(key: String?): AppDarkMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppBackgroundStyle(
    val key: String,
    val title: String,
    val subtitle: String
) {
    PLAIN(
        key = "PLAIN",
        title = "Default (Plain)",
        subtitle = "Abhi jaisa simple & clean background"
    ),
    SOFT_GRADIENT(
        key = "SOFT_GRADIENT",
        title = "Express Silk",
        subtitle = "Soft ambient gradient matching your theme"
    ),
    RAIL_TRACKS(
        key = "RAIL_TRACKS",
        title = "Railway Tracks",
        subtitle = "Subtle rail lines & express track art"
    ),
    SUNSET_AURORA(
        key = "SUNSET_AURORA",
        title = "Sunset Aurora",
        subtitle = "Warm golden & royal glowing backdrop"
    ),
    BLUEPRINT_GRID(
        key = "BLUEPRINT_GRID",
        title = "Station Blueprint",
        subtitle = "Clean railway grid & compass curves"
    );

    companion object {
        fun fromKey(key: String?): AppBackgroundStyle =
            entries.firstOrNull { it.key == key } ?: PLAIN
    }
}

@Immutable
data class RailPalette(
    val brandPrimary: Color,
    val brandMid: Color,
    val brandDeep: Color,
    val brandAccent: Color,
    val brandAccentSoft: Color,
    val onBrand: Color,
    val summarySurface: Color,
    val summaryOnSurface: Color
)

private val DefaultRailPalette = RailPalette(
    brandPrimary = RailNavy,
    brandMid = RailNavyMid,
    brandDeep = Color(0xFF0A192F),
    brandAccent = RailGoldBright,
    brandAccentSoft = RailGoldSoft,
    onBrand = Color.White,
    summarySurface = Color(0xFFEFF6FF),
    summaryOnSurface = RailNavy
)

val LocalRailPalette = staticCompositionLocalOf { DefaultRailPalette }
val LocalAppBackgroundStyle = staticCompositionLocalOf { AppBackgroundStyle.PLAIN }

val MaterialTheme.railPalette: RailPalette
    @Composable get() = LocalRailPalette.current

private fun buildLightColorScheme(preset: AppThemePreset): ColorScheme = when (preset) {
    AppThemePreset.RAILWAY_CLASSIC -> lightColorScheme(
        primary = RailNavy,
        onPrimary = Color.White,
        primaryContainer = RailNavyLight,
        onPrimaryContainer = RailNavy,
        secondary = RailGold,
        onSecondary = Color.White,
        secondaryContainer = BentoCream,
        onSecondaryContainer = Color(0xFF3B2800),
        tertiary = RailEmerald,
        onTertiary = Color.White,
        tertiaryContainer = BentoMint,
        onTertiaryContainer = Color(0xFF052E16),
        background = LightBackground,
        onBackground = Color(0xFF0F172A),
        surface = LightSurface,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFFCBD5E1)
    )

    AppThemePreset.VANDE_BHARAT -> lightColorScheme(
        primary = VandeBlue,
        onPrimary = Color.White,
        primaryContainer = VandeBlueLight,
        onPrimaryContainer = VandeBlue,
        secondary = VandeSaffron,
        onSecondary = Color.White,
        secondaryContainer = VandeAmberSoft,
        onSecondaryContainer = Color(0xFF4E2600),
        tertiary = RailEmerald,
        onTertiary = Color.White,
        tertiaryContainer = BentoCyan,
        onTertiaryContainer = Color(0xFF042F2E),
        background = Color(0xFFF3F7FE),
        onBackground = Color(0xFF0F172A),
        surface = LightSurface,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE2ECFA),
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFFBFD4F2)
    )

    AppThemePreset.TRICOLOR_PRIDE -> lightColorScheme(
        primary = TriCobalt,
        onPrimary = Color.White,
        primaryContainer = TriContainer,
        onPrimaryContainer = TriCobalt,
        secondary = TriSaffron,
        onSecondary = Color.White,
        secondaryContainer = TriAccentSoft,
        onSecondaryContainer = Color(0xFF431407),
        tertiary = TriEmerald,
        onTertiary = Color.White,
        tertiaryContainer = BentoMint,
        onTertiaryContainer = Color(0xFF064E3B),
        background = Color(0xFFF6F7FB),
        onBackground = Color(0xFF0F172A),
        surface = LightSurface,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE8ECF7),
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFFCBD5E1)
    )

    AppThemePreset.TEJAS_EMERALD -> lightColorScheme(
        primary = TejasEmerald,
        onPrimary = Color.White,
        primaryContainer = TejasEmeraldLight,
        onPrimaryContainer = TejasEmerald,
        secondary = TejasGold,
        onSecondary = Color.White,
        secondaryContainer = TejasGoldSoft,
        onSecondaryContainer = Color(0xFF451A03),
        tertiary = VandeBlue,
        onTertiary = Color.White,
        tertiaryContainer = BentoSky,
        onTertiaryContainer = Color(0xFF0C4A6E),
        background = Color(0xFFF2F8F5),
        onBackground = Color(0xFF0F172A),
        surface = LightSurface,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE1EFE8),
        onSurfaceVariant = Color(0xFF3F564D),
        outline = Color(0xFFBBD7C9)
    )
}

private fun buildDarkColorScheme(preset: AppThemePreset): ColorScheme = when (preset) {
    AppThemePreset.RAILWAY_CLASSIC -> darkColorScheme(
        primary = RailGoldBright,
        onPrimary = RailNavy,
        primaryContainer = RailNavyMid,
        onPrimaryContainer = RailGoldSoft,
        secondary = RailGold,
        onSecondary = RailNavy,
        secondaryContainer = Color(0xFF3A2D0C),
        onSecondaryContainer = RailGoldBright,
        tertiary = RailEmeraldContainer,
        onTertiary = Color(0xFF00382B),
        background = DarkBackground,
        onBackground = Color(0xFFF1F5F9),
        surface = DarkSurface,
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = Color(0xFFCBD5E1),
        outline = Color(0xFF3B5578)
    )

    AppThemePreset.VANDE_BHARAT -> darkColorScheme(
        primary = VandeAmberBright,
        onPrimary = VandeBlueDeep,
        primaryContainer = Color(0xFF143C7A),
        onPrimaryContainer = Color(0xFFDBEAFE),
        secondary = VandeSaffron,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFF4D2400),
        onSecondaryContainer = VandeAmberSoft,
        tertiary = Color(0xFF7DD3FC),
        onTertiary = Color(0xFF082F49),
        background = Color(0xFF071226),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF0E2040),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF17315E),
        onSurfaceVariant = Color(0xFFCBD5E1),
        outline = Color(0xFF355994)
    )

    AppThemePreset.TRICOLOR_PRIDE -> darkColorScheme(
        primary = TriAccentBright,
        onPrimary = Color(0xFF2B1200),
        primaryContainer = Color(0xFF1D3575),
        onPrimaryContainer = Color(0xFFDBEAFE),
        secondary = Color(0xFF34D399),
        onSecondary = Color(0xFF022C22),
        secondaryContainer = Color(0xFF064E3B),
        onSecondaryContainer = Color(0xFFA7F3D0),
        tertiary = Color(0xFF93C5FD),
        onTertiary = Color(0xFF0F172A),
        background = Color(0xFF091124),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF111D3B),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1E2F5C),
        onSurfaceVariant = Color(0xFFCBD5E1),
        outline = Color(0xFF3E548E)
    )

    AppThemePreset.TEJAS_EMERALD -> darkColorScheme(
        primary = TejasGoldBright,
        onPrimary = TejasEmeraldDeep,
        primaryContainer = Color(0xFF0B4F3C),
        onPrimaryContainer = TejasEmeraldLight,
        secondary = Color(0xFF34D399),
        onSecondary = TejasEmeraldDeep,
        secondaryContainer = Color(0xFF3A2D0C),
        onSecondaryContainer = TejasGoldBright,
        tertiary = Color(0xFF93C5FD),
        onTertiary = Color(0xFF0F172A),
        background = Color(0xFF041712),
        onBackground = Color(0xFFECFDF5),
        surface = Color(0xFF092820),
        onSurface = Color(0xFFECFDF5),
        surfaceVariant = Color(0xFF123D32),
        onSurfaceVariant = Color(0xFFB6D7C9),
        outline = Color(0xFF2B6B58)
    )
}

private fun buildRailPalette(preset: AppThemePreset, isDark: Boolean): RailPalette = when (preset) {
    AppThemePreset.RAILWAY_CLASSIC -> RailPalette(
        brandPrimary = RailNavy,
        brandMid = RailNavyMid,
        brandDeep = Color(0xFF0A192F),
        brandAccent = RailGoldBright,
        brandAccentSoft = RailGoldSoft,
        onBrand = Color.White,
        summarySurface = if (isDark) Color(0xFF172D4F) else Color(0xFFEFF6FF),
        summaryOnSurface = if (isDark) RailGoldBright else RailNavy
    )

    AppThemePreset.VANDE_BHARAT -> RailPalette(
        brandPrimary = VandeBlue,
        brandMid = VandeBlueMid,
        brandDeep = VandeBlueDeep,
        brandAccent = VandeAmberBright,
        brandAccentSoft = VandeAmberSoft,
        onBrand = Color.White,
        summarySurface = if (isDark) Color(0xFF153466) else Color(0xFFE8F1FF),
        summaryOnSurface = if (isDark) VandeAmberBright else VandeBlue
    )

    AppThemePreset.TRICOLOR_PRIDE -> RailPalette(
        brandPrimary = TriCobalt,
        brandMid = Color(0xFF9A3412),
        brandDeep = TriDeep,
        brandAccent = TriAccentBright,
        brandAccentSoft = TriAccentSoft,
        onBrand = Color.White,
        summarySurface = if (isDark) Color(0xFF1E2D59) else Color(0xFFEEF2FF),
        summaryOnSurface = if (isDark) TriAccentBright else TriCobalt
    )

    AppThemePreset.TEJAS_EMERALD -> RailPalette(
        brandPrimary = TejasEmerald,
        brandMid = TejasEmeraldMid,
        brandDeep = TejasEmeraldDeep,
        brandAccent = TejasGoldBright,
        brandAccentSoft = TejasGoldSoft,
        onBrand = Color.White,
        summarySurface = if (isDark) Color(0xFF0E382D) else Color(0xFFECFDF5),
        summaryOnSurface = if (isDark) TejasGoldBright else TejasEmerald
    )
}

val RailwayShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun RailwayTaTheme(
    themePreset: AppThemePreset = AppThemePreset.RAILWAY_CLASSIC,
    darkMode: AppDarkMode = AppDarkMode.SYSTEM,
    backgroundStyle: AppBackgroundStyle = AppBackgroundStyle.PLAIN,
    content: @Composable () -> Unit
) {
    val isDark = when (darkMode) {
        AppDarkMode.SYSTEM -> isSystemInDarkTheme()
        AppDarkMode.LIGHT -> false
        AppDarkMode.DARK -> true
    }
    val colorScheme = remember(themePreset, isDark) {
        if (isDark) buildDarkColorScheme(themePreset) else buildLightColorScheme(themePreset)
    }
    val railPalette = remember(themePreset, isDark) {
        buildRailPalette(themePreset, isDark)
    }

    CompositionLocalProvider(
        LocalRailPalette provides railPalette,
        LocalAppBackgroundStyle provides backgroundStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = RailwayShapes,
            content = content
        )
    }
}
