// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import org.catetech.phosphor.u.ui.BrandMark
import org.catetech.phosphor.u.ui.Glyph
import org.catetech.phosphor.u.ui.Icon
import org.catetech.phosphor.u.ui.Modern
import org.catetech.phosphor.u.ui.PhosphorTheme
import org.junit.Rule
import org.junit.Test

/** Google Play's "feature graphic": 1024 by 500, drawn with the app's own colours, type and
 *  icons, so it changes when they do. scripts/play-graphics.sh copies it to docs/play/graphics/. */
class StoreArt {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig(screenHeight = 500, screenWidth = 1024, xdpi = 160, ydpi = 160, orientation = ScreenOrientation.LANDSCAPE,
                                                         density = Density.MEDIUM, softButtons = false), theme = "android:Theme.Material.NoActionBar",
                              showSystemUi = false, useDeviceResolution = true)

    @Test fun feature() = paparazzi.snapshot("x-feature") { PhosphorTheme {
        Row(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Modern.panel, Modern.bg, Modern.face))).padding(horizontal = 72.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandMark(84)
                    Text("Phosphor U", color = Modern.text, fontSize = 68.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 24.dp))
                }
                Text("Local AI on your phone itself.", color = Modern.label, fontSize = 30.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 26.dp))
                Text("Private. Offline. No account.", color = Modern.dim, fontSize = 24.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(listOf(Glyph.Bubble, Glyph.Wave, Glyph.Mic), listOf(Glyph.File, Glyph.Grid, Glyph.Shield)).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { row.forEach { g ->
                        Box(Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)).background(Modern.face).border(1.dp, Modern.edge, RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center) { Icon(g, tint = Modern.text, size = 38.dp) }
                    } }
                }
            }
        }
    } }
}
