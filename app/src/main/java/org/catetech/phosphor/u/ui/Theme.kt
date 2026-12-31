// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.catetech.phosphor.u.R
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Phosphor's MODERN look (phosphor/ui/theme.py, _MODERN), colour for colour. */
object Modern {
    val bg = Color(0xFF111318)        // VIEW_BG
    val panel = Color(0xFF0D0F13)     // PANEL_BG
    val face = Color(0xFF171A21)      // PANEL_FACE: the AI's bubbles, cards
    val edge = Color(0xFF262B35)      // PANEL_EDGE
    val input = Color(0xFF14171D)     // INPUT_BG
    val text = Color(0xFFE3E6EC)      // DEFAULT_FG
    val label = Color(0xFFC4C9D4)     // LABEL
    val dim = Color(0xFF737B8A)       // DIM
    val accent = Color(0xFF8AB4FF)    // ACCENT
    val select = Color(0xFF24314A)    // SELECT_BG: your bubbles
    val amber = Color(0xFFF2B25C)     // AMBER
    val green = Color(0xFF4ADE80)     // GREEN
    val red = Color(0xFFF26B6B)       // RED
    val search = Color(0xFF56B6C2)    // SEARCH: tool steps
    val disabled = Color(0xFF4B515D)  // DISABLED
    val phosphor = Color(0xFF33FF8A)  // the icon's green, for the brand mark only
}

/** Inter, the suite's typeface (OFL), inside the app: the same letters on every phone. */
val Inter = FontFamily(Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium),
                       Font(R.font.inter_semibold, FontWeight.SemiBold), Font(R.font.inter_bold, FontWeight.Bold))

private val type = Typography().let { t ->
    // the line height goes with the size of the text (1.45 of it), so small print set with fontSize alone isn't spread over a big line's height
    fun TextStyle.inter() = copy(fontFamily = Inter, lineHeight = 1.45.em, letterSpacing = 0.sp)
    t.copy(t.displayLarge.inter(), t.displayMedium.inter(), t.displaySmall.inter(), t.headlineLarge.inter(), t.headlineMedium.inter(),
           t.headlineSmall.inter(), t.titleLarge.inter(), t.titleMedium.inter(), t.titleSmall.inter(), t.bodyLarge.inter(),
           t.bodyMedium.inter(), t.bodySmall.inter(), t.labelLarge.inter(), t.labelMedium.inter(), t.labelSmall.inter())
}

@Composable
fun PhosphorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Modern.accent, onPrimary = Modern.panel,
            secondary = Modern.amber, background = Modern.bg, onBackground = Modern.text,
            surface = Modern.bg, onSurface = Modern.text, surfaceVariant = Modern.face,
            onSurfaceVariant = Modern.label, outline = Modern.edge, error = Modern.red,
            surfaceContainer = Modern.face, surfaceContainerHigh = Modern.face,
            surfaceContainerHighest = Modern.input, surfaceContainerLow = Modern.panel,
        ),
        typography = type,
        content = content,
    )
}
