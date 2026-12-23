package com.ipvio.remote.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeId(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val swatch: Color
) {
    IPVIO_NAVY("navy", "IPVIO كحلي", "IPVIO Navy", Color(0xFF4ADE80)),
    OLED_BLACK("oled", "سينما OLED", "OLED Cinema", Color(0xFFFF3B30)),
    MIDNIGHT_AMBER("amber", "ذهبي ليلي", "Midnight Amber", Color(0xFFFFB020)),
    OCEAN_SLATE("ocean", "أزرق سماوي", "Ocean Slate", Color(0xFF38BDF8)),
    GRAPHITE_EMERALD("graphite", "زمردي هادئ", "Graphite Emerald", Color(0xFF1DC954));

    companion object {
        fun fromId(id: String?): AppThemeId =
            entries.firstOrNull { it.id == id } ?: IPVIO_NAVY
    }
}

data class IpvioPalette(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceOverlay: Color = Color(0x14FFFFFF),
    val surfaceOverlayStrong: Color = Color(0x24FFFFFF),
    val hairline: Color = Color(0x1EFFFFFF),
    val focusFill: Color = Color(0xFFFFFFFF),
    val focusInk: Color = Color(0xFF0B0F19),
    val textPrimary: Color = Color(0xFFFFFFFF),
    val textSecondary: Color = Color(0xFF9AA4B8),
    val textMuted: Color = Color(0xFF667085),
    val accent: Color,
    val accentSoft: Color,
    val accentTint: Color,
    val danger: Color = Color(0xFFFF4D4F),
    val warning: Color = Color(0xFFFFB020),
    val keyRed: Color = Color(0xFFEF4444),
    val keyGreen: Color = Color(0xFF22C55E),
    val keyYellow: Color = Color(0xFFEAB308),
    val keyBlue: Color = Color(0xFF3B82F6)
)

fun paletteFor(theme: AppThemeId): IpvioPalette = when (theme) {
    AppThemeId.IPVIO_NAVY -> IpvioPalette(
        background = Color(0xFF070B14),
        surface = Color(0xFF0D1422),
        surfaceRaised = Color(0xFF141D2F),
        accent = Color(0xFF4ADE80),
        accentSoft = Color(0xFF86EFAC),
        accentTint = Color(0x1F4ADE80)
    )
    AppThemeId.OLED_BLACK -> IpvioPalette(
        background = Color(0xFF000000),
        surface = Color(0xFF0C0C0E),
        surfaceRaised = Color(0xFF16161A),
        hairline = Color(0x26FFFFFF),
        accent = Color(0xFFFF3B30),
        accentSoft = Color(0xFFFF6961),
        accentTint = Color(0x22FF3B30)
    )
    AppThemeId.MIDNIGHT_AMBER -> IpvioPalette(
        background = Color(0xFF0F1014),
        surface = Color(0xFF17181F),
        surfaceRaised = Color(0xFF20222B),
        accent = Color(0xFFFFB020),
        accentSoft = Color(0xFFFFD166),
        accentTint = Color(0x22FFB020)
    )
    AppThemeId.OCEAN_SLATE -> IpvioPalette(
        background = Color(0xFF0B1220),
        surface = Color(0xFF111B2E),
        surfaceRaised = Color(0xFF19273E),
        accent = Color(0xFF38BDF8),
        accentSoft = Color(0xFF7DD3FC),
        accentTint = Color(0x2238BDF8)
    )
    AppThemeId.GRAPHITE_EMERALD -> IpvioPalette(
        background = Color(0xFF121212),
        surface = Color(0xFF181818),
        surfaceRaised = Color(0xFF222222),
        textSecondary = Color(0xFFA7B0B7),
        accent = Color(0xFF1DC954),
        accentSoft = Color(0xFF53E27D),
        accentTint = Color(0x221DC954)
    )
}

val LocalIpvioPalette = staticCompositionLocalOf { paletteFor(AppThemeId.IPVIO_NAVY) }

object IpvioColors {
    val current: IpvioPalette
        @Composable @ReadOnlyComposable get() = LocalIpvioPalette.current

    val Background @Composable @ReadOnlyComposable get() = current.background
    val Surface @Composable @ReadOnlyComposable get() = current.surface
    val SurfaceRaised @Composable @ReadOnlyComposable get() = current.surfaceRaised
    val SurfaceOverlay @Composable @ReadOnlyComposable get() = current.surfaceOverlay
    val SurfaceOverlayStrong @Composable @ReadOnlyComposable get() = current.surfaceOverlayStrong
    val Hairline @Composable @ReadOnlyComposable get() = current.hairline
    val FocusFill @Composable @ReadOnlyComposable get() = current.focusFill
    val FocusInk @Composable @ReadOnlyComposable get() = current.focusInk
    val TextPrimary @Composable @ReadOnlyComposable get() = current.textPrimary
    val TextSecondary @Composable @ReadOnlyComposable get() = current.textSecondary
    val TextMuted @Composable @ReadOnlyComposable get() = current.textMuted
    val Accent @Composable @ReadOnlyComposable get() = current.accent
    val AccentSoft @Composable @ReadOnlyComposable get() = current.accentSoft
    val AccentTint @Composable @ReadOnlyComposable get() = current.accentTint
    val Danger @Composable @ReadOnlyComposable get() = current.danger
    val Warning @Composable @ReadOnlyComposable get() = current.warning
    val KeyRed @Composable @ReadOnlyComposable get() = current.keyRed
    val KeyGreen @Composable @ReadOnlyComposable get() = current.keyGreen
    val KeyYellow @Composable @ReadOnlyComposable get() = current.keyYellow
    val KeyBlue @Composable @ReadOnlyComposable get() = current.keyBlue
}

object IpvioRadius {
    val Card = 18.dp
    val Pill = 999.dp
    val Button = 14.dp
}

@Composable
fun IpvioRemoteTheme(
    themeId: AppThemeId = AppThemeId.IPVIO_NAVY,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themeId)
    val colorScheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = palette.focusInk,
        secondary = palette.accentSoft,
        onSecondary = palette.focusInk,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceRaised,
        onSurfaceVariant = palette.textSecondary,
        error = palette.danger,
        outline = palette.hairline
    )
    CompositionLocalProvider(LocalIpvioPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
