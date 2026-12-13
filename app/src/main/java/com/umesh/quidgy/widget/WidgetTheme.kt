package com.umesh.quidgy.widget

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily as ComposeFontFamily
import androidx.glance.text.FontFamily as GlanceFontFamily

enum class WidgetTheme(
    val displayName: String,
    val backgroundColorInt: Int,
    val inkColorInt: Int,
    val mutedInkColorInt: Int,
    val borderColorInt: Int,
    val accentColorInt: Int,
    val trackColorInt: Int,
) {
    EDITORIAL_LIGHT(
        displayName = "Paper",
        backgroundColorInt = AndroidColor.parseColor("#F5F2EB"),
        inkColorInt = AndroidColor.parseColor("#1C1917"),
        mutedInkColorInt = AndroidColor.parseColor("#6B655E"),
        borderColorInt = AndroidColor.parseColor("#E5E0D5"),
        accentColorInt = AndroidColor.parseColor("#1C1917"),
        trackColorInt = AndroidColor.parseColor("#DED8CB"),
    ),
    EDITORIAL_DARK(
        displayName = "Espresso",
        backgroundColorInt = AndroidColor.parseColor("#1A1816"),
        inkColorInt = AndroidColor.parseColor("#F5F0E6"),
        mutedInkColorInt = AndroidColor.parseColor("#A89F91"),
        borderColorInt = AndroidColor.parseColor("#2E2A26"),
        accentColorInt = AndroidColor.parseColor("#F5F0E6"),
        trackColorInt = AndroidColor.parseColor("#332E2A"),
    ),
    NOTHING_MONO(
        displayName = "Nothing",
        backgroundColorInt = AndroidColor.parseColor("#0D0D0D"),
        inkColorInt = AndroidColor.parseColor("#FFFFFF"),
        mutedInkColorInt = AndroidColor.parseColor("#8E8E93"),
        borderColorInt = AndroidColor.parseColor("#262626"),
        accentColorInt = AndroidColor.parseColor("#FF3B30"),
        trackColorInt = AndroidColor.parseColor("#242424"),
    ),
    SAGE_MATTE(
        displayName = "Sage",
        backgroundColorInt = AndroidColor.parseColor("#DCE5DD"),
        inkColorInt = AndroidColor.parseColor("#1B2E22"),
        mutedInkColorInt = AndroidColor.parseColor("#4B6354"),
        borderColorInt = AndroidColor.parseColor("#C2D0C4"),
        accentColorInt = AndroidColor.parseColor("#1B2E22"),
        trackColorInt = AndroidColor.parseColor("#C2D0C4"),
    ),
    TERRACOTTA(
        displayName = "Clay",
        backgroundColorInt = AndroidColor.parseColor("#EBD8CE"),
        inkColorInt = AndroidColor.parseColor("#3B231A"),
        mutedInkColorInt = AndroidColor.parseColor("#785649"),
        borderColorInt = AndroidColor.parseColor("#D9C0B3"),
        accentColorInt = AndroidColor.parseColor("#8C3B2B"),
        trackColorInt = AndroidColor.parseColor("#D8BFB3"),
    ),
    PHOTO_OVERLAY(
        displayName = "Photo",
        backgroundColorInt = AndroidColor.parseColor("#181615"),
        inkColorInt = AndroidColor.parseColor("#FAF8F5"),
        mutedInkColorInt = AndroidColor.parseColor("#D6D1C9"),
        borderColorInt = AndroidColor.parseColor("#40FFFFFF"),
        accentColorInt = AndroidColor.parseColor("#FFFFFF"),
        trackColorInt = AndroidColor.parseColor("#45FFFFFF"),
    );

    val backgroundComposeColor: Color
        get() = Color(backgroundColorInt)

    val inkComposeColor: Color
        get() = Color(inkColorInt)

    val mutedInkComposeColor: Color
        get() = Color(mutedInkColorInt)

    val borderComposeColor: Color
        get() = Color(borderColorInt)

    val accentComposeColor: Color
        get() = Color(accentColorInt)

    companion object {
        val selectableMattePresets: List<WidgetTheme> = listOf(
            EDITORIAL_LIGHT,
            EDITORIAL_DARK,
            NOTHING_MONO,
            SAGE_MATTE,
            TERRACOTTA,
        )

        fun fromName(raw: String?): WidgetTheme {
            if (raw.isNullOrBlank()) return EDITORIAL_DARK
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
                ?: EDITORIAL_DARK
        }
    }
}

enum class WidgetFontStyle(val displayLabel: String) {
    SERIF("Serif"),
    SANS("Sans"),
    MONO("Mono"),
    CURSIVE("Script");

    fun toGlanceFontFamily(): GlanceFontFamily = when (this) {
        SERIF -> GlanceFontFamily.Serif
        SANS -> GlanceFontFamily.SansSerif
        MONO -> GlanceFontFamily.Monospace
        CURSIVE -> GlanceFontFamily.Cursive
    }

    fun toComposeFontFamily(): ComposeFontFamily = when (this) {
        SERIF -> ComposeFontFamily.Serif
        SANS -> ComposeFontFamily.SansSerif
        MONO -> ComposeFontFamily.Monospace
        CURSIVE -> ComposeFontFamily.Cursive
    }

    companion object {
        fun fromName(raw: String?): WidgetFontStyle {
            if (raw.isNullOrBlank()) return SERIF
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: SERIF
        }
    }
}
