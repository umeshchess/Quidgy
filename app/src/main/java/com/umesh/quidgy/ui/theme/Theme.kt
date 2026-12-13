package com.umesh.quidgy.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppColorPalette(
    val displayLabel: String,
    val previewColor: Color,
) {
    QUIDGY_ORANGE("Quidgy Orange (Default)", Color(0xFFFF6B1A)),
    CLASSIC_BLUE("Classic Blue", Color(0xFF2563EB)),
    EMERALD("Emerald", Color(0xFF10B981)),
    MONOCHROME("Monochrome", Color(0xFF52525B));

    companion object {
        fun fromName(raw: String?): AppColorPalette =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: QUIDGY_ORANGE
    }
}

private val QuidgyOrangeDarkScheme = darkColorScheme(
    primary = Color(0xFFFF6B1A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF3A1E0E),
    onPrimaryContainer = Color(0xFFFFB685),
    secondary = Color(0xFFFF944D),
    onSecondary = Color(0xFF1A0D04),
    secondaryContainer = Color(0xFF281B14),
    onSecondaryContainer = Color(0xFFFFC199),
    tertiary = Color(0xFFFFB685),
    background = Color(0xFF0B0C0E),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF15171B),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF1C1F24),
    onSurfaceVariant = Color(0xFFA9B0BC),
    surfaceContainerLowest = Color(0xFF0B0C0E),
    surfaceContainerLow = Color(0xFF1C1F24),
    surfaceContainer = Color(0xFF1C1F24),
    surfaceContainerHigh = Color(0xFF242830),
    surfaceContainerHighest = Color(0xFF2D323B),
    outline = Color(0xFF343842),
    outlineVariant = Color(0xFF272A32),
)

private val QuidgyOrangeLightScheme = lightColorScheme(
    primary = Color(0xFFEA580C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFEDE4),
    onPrimaryContainer = Color(0xFF7C2D12),
    secondary = Color(0xFFFB923C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFF1E8),
    onSecondaryContainer = Color(0xFF9A3412),
    tertiary = Color(0xFFC2410C),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF111317),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111317),
    surfaceVariant = Color(0xFFF2F3F5),
    onSurfaceVariant = Color(0xFF5A606B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F3F5),
    surfaceContainer = Color(0xFFF2F3F5),
    surfaceContainerHigh = Color(0xFFE8EAEE),
    surfaceContainerHighest = Color(0xFFDFE2E7),
    outline = Color(0xFFD0D4DC),
    outlineVariant = Color(0xFFE5E7EB),
)

private val ClassicBlueDarkScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF071B36),
    primaryContainer = Color(0xFF172554),
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF0B1F3A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFDBEAFE),
    background = Color(0xFF0B0E14),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111622),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1A2233),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLow = Color(0xFF1A2233),
    surfaceContainer = Color(0xFF1A2233),
    surfaceContainerHigh = Color(0xFF232D42),
)

private val ClassicBlueLightScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF3B82F6),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFF6FF),
    onSecondaryContainer = Color(0xFF1D4ED8),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
)

private val EmeraldDarkScheme = darkColorScheme(
    primary = Color(0xFF10B981),
    onPrimary = Color(0xFF022C22),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Color(0xFF0B2922),
    onSecondaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFF090E0C),
    onBackground = Color(0xFFECFDF5),
    surface = Color(0xFF101815),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF18241F),
    onSurfaceVariant = Color(0xFF9CAFA6),
    surfaceContainerLow = Color(0xFF18241F),
    surfaceContainer = Color(0xFF18241F),
    surfaceContainerHigh = Color(0xFF203029),
)

private val EmeraldLightScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECFDF5),
    onSecondaryContainer = Color(0xFF047857),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF0F1A16),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1A16),
    surfaceVariant = Color(0xFFF0F4F2),
    onSurfaceVariant = Color(0xFF4A5D54),
    surfaceContainerLow = Color(0xFFF0F4F2),
    surfaceContainer = Color(0xFFF0F4F2),
    surfaceContainerHigh = Color(0xFFE2EAE6),
)

private val MonochromeDarkScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF0A0A0A),
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFFD4D4D8),
    onSecondary = Color(0xFF09090B),
    secondaryContainer = Color(0xFF1F1F23),
    onSecondaryContainer = Color(0xFFE4E4E7),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF121215),
    onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF1C1C21),
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceContainerLow = Color(0xFF1C1C21),
    surfaceContainer = Color(0xFF1C1C21),
    surfaceContainerHigh = Color(0xFF27272A),
)

private val MonochromeLightScheme = lightColorScheme(
    primary = Color(0xFF18181B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E4E7),
    onPrimaryContainer = Color(0xFF09090B),
    secondary = Color(0xFF52525B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF4F4F5),
    onSecondaryContainer = Color(0xFF27272A),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF09090B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF09090B),
    surfaceVariant = Color(0xFFF4F4F5),
    onSurfaceVariant = Color(0xFF52525B),
    surfaceContainerLow = Color(0xFFF4F4F5),
    surfaceContainer = Color(0xFFF4F4F5),
    surfaceContainerHigh = Color(0xFFE4E4E7),
)

private fun resolveColorScheme(
    darkTheme: Boolean,
    colorPalette: AppColorPalette,
): ColorScheme {
    return when (colorPalette) {
        AppColorPalette.QUIDGY_ORANGE ->
            if (darkTheme) QuidgyOrangeDarkScheme else QuidgyOrangeLightScheme
        AppColorPalette.CLASSIC_BLUE ->
            if (darkTheme) ClassicBlueDarkScheme else ClassicBlueLightScheme
        AppColorPalette.EMERALD ->
            if (darkTheme) EmeraldDarkScheme else EmeraldLightScheme
        AppColorPalette.MONOCHROME ->
            if (darkTheme) MonochromeDarkScheme else MonochromeLightScheme
    }
}

@Composable
fun QuidgyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorPalette: AppColorPalette = AppColorPalette.QUIDGY_ORANGE,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = resolveColorScheme(darkTheme = darkTheme, colorPalette = colorPalette),
        typography = Typography,
        content = content,
    )
}
