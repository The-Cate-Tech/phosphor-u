// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The app's own icons: thin lines on a 24-unit grid, drawn by the app, in the suite's look
 *  (white lines for structure). No icon font and no emoji, so they look the same on every
 *  phone and take the colour of what they sit in. */
enum class Glyph { Mic, Wave, File, Grid, Pencil, Person, Smile, Chip, Sliders, Search, Plus, Send, Stop, Speaker, SpeakerOff,
                   Pin, Lock, Shield, Help, Calendar, Bolt, Globe, Clip, Back, Close, Bubble, Flag, Check, Dots }

@Composable
fun Icon(g: Glyph, modifier: Modifier = Modifier, tint: Color = Modern.label, size: Dp = 22.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val w = 1.7f * u
        val pen = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun path(build: Path.() -> Unit) = drawPath(Path().apply(build), tint, style = pen)
        fun Path.m(x: Float, y: Float) = moveTo(x * u, y * u)
        fun Path.l(x: Float, y: Float) = lineTo(x * u, y * u)
        fun Path.q(cx: Float, cy: Float, x: Float, y: Float) = quadraticTo(cx * u, cy * u, x * u, y * u)
        fun Path.c(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float) = cubicTo(ax * u, ay * u, bx * u, by * u, x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tint, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), w, StrokeCap.Round)
        fun ring(x: Float, y: Float, r: Float) = drawCircle(tint, r * u, Offset(x * u, y * u), style = pen)
        fun dot(x: Float, y: Float, r: Float) = drawCircle(tint, r * u, Offset(x * u, y * u))
        fun box(x: Float, y: Float, bw: Float, bh: Float, r: Float) = drawRoundRect(tint, Offset(x * u, y * u), Size(bw * u, bh * u), CornerRadius(r * u), style = pen)
        fun speaker() = path { m(4.5f, 10f); l(8f, 10f); l(12f, 6f); l(12f, 18f); l(8f, 14f); l(4.5f, 14f); close() }
        when (g) {
            Glyph.Mic -> { box(9f, 3f, 6f, 11f, 3f); path { m(6f, 11f); c(6f, 18.5f, 18f, 18.5f, 18f, 11f) }; line(12f, 17f, 12f, 21f); line(9f, 21f, 15f, 21f) }
            Glyph.Wave -> { line(4f, 10f, 4f, 14f); line(8f, 7f, 8f, 17f); line(12f, 4f, 12f, 20f); line(16f, 8f, 16f, 16f); line(20f, 10f, 20f, 14f) }
            Glyph.File -> { path { m(6f, 3f); l(13.5f, 3f); l(18f, 7.5f); l(18f, 21f); l(6f, 21f); close() }; path { m(13.5f, 3f); l(13.5f, 7.5f); l(18f, 7.5f) }
                            line(9f, 13f, 15f, 13f); line(9f, 17f, 15f, 17f) }
            Glyph.Grid -> { box(4f, 4f, 16f, 16f, 3f); line(12f, 4f, 12f, 20f); line(4f, 12f, 20f, 12f)
                            drawRect(tint, Offset(13.7f * u, 13.7f * u), Size(4.6f * u, 4.6f * u)); drawRect(tint, Offset(5.7f * u, 5.7f * u), Size(4.6f * u, 4.6f * u)) }
            Glyph.Pencil -> { path { m(5f, 19f); l(6f, 15f); l(16f, 5f); l(19f, 8f); l(9f, 18f); close() }; line(14f, 7f, 17f, 10f) }
            Glyph.Person -> { ring(12f, 8.5f, 3.5f); path { m(5f, 20f); c(5f, 15.5f, 8f, 14f, 12f, 14f); c(16f, 14f, 19f, 15.5f, 19f, 20f) } }
            Glyph.Smile -> { ring(12f, 12f, 8.5f); dot(9f, 10f, 1f); dot(15f, 10f, 1f); path { m(8.5f, 14f); q(12f, 17.5f, 15.5f, 14f) } }
            Glyph.Chip -> { box(7f, 7f, 10f, 10f, 2f)
                            for (x in listOf(10f, 14f)) { line(x, 3.5f, x, 7f); line(x, 17f, x, 20.5f) }
                            for (y in listOf(10f, 14f)) { line(3.5f, y, 7f, y); line(17f, y, 20.5f, y) } }
            Glyph.Sliders -> { line(4f, 7f, 12.3f, 7f); ring(15f, 7f, 2.2f); line(17.7f, 7f, 20f, 7f); line(4f, 12f, 6.3f, 12f); ring(9f, 12f, 2.2f); line(11.7f, 12f, 20f, 12f)
                               line(4f, 17f, 11.3f, 17f); ring(14f, 17f, 2.2f); line(16.7f, 17f, 20f, 17f) }
            Glyph.Search -> { ring(11f, 11f, 6f); line(15.5f, 15.5f, 20f, 20f) }
            Glyph.Plus -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
            Glyph.Send -> { line(12f, 19f, 12f, 5.5f); path { m(6f, 11f); l(12f, 5f); l(18f, 11f) } }
            Glyph.Stop -> drawRoundRect(tint, Offset(7f * u, 7f * u), Size(10f * u, 10f * u), CornerRadius(2f * u))
            Glyph.Speaker -> { speaker(); path { m(15.5f, 9.5f); q(17.5f, 12f, 15.5f, 14.5f) }; path { m(18f, 7f); q(21.5f, 12f, 18f, 17f) } }
            Glyph.SpeakerOff -> { speaker(); line(16f, 9.5f, 20.5f, 14.5f); line(20.5f, 9.5f, 16f, 14.5f) }
            Glyph.Pin -> { path { m(9f, 4f); l(15f, 4f); l(14f, 10f); l(17f, 13.5f); l(7f, 13.5f); l(10f, 10f); close() }; line(12f, 13.5f, 12f, 20f) }
            Glyph.Lock -> { box(6f, 11f, 12f, 9f, 2f); path { m(8.5f, 11f); l(8.5f, 8f); c(8.5f, 3.4f, 15.5f, 3.4f, 15.5f, 8f); l(15.5f, 11f) } }
            Glyph.Shield -> path { m(12f, 3f); l(19f, 6f); l(19f, 11f); c(19f, 16f, 16f, 19.3f, 12f, 21f); c(8f, 19.3f, 5f, 16f, 5f, 11f); l(5f, 6f); close() }
            Glyph.Help -> { ring(12f, 12f, 8.5f); path { m(9.6f, 9.8f); c(9.6f, 6.6f, 14.6f, 6.6f, 14.6f, 9.8f); c(14.6f, 11.6f, 12f, 11.6f, 12f, 13.8f) }; dot(12f, 16.6f, 1f) }
            Glyph.Calendar -> { box(4f, 6f, 16f, 14f, 2.5f); line(4f, 10.5f, 20f, 10.5f); line(8f, 4f, 8f, 7.5f); line(16f, 4f, 16f, 7.5f) }
            Glyph.Bolt -> path { m(13f, 3f); l(6f, 13.5f); l(11f, 13.5f); l(10f, 21f); l(18f, 10.5f); l(13f, 10.5f); close() }
            Glyph.Globe -> { ring(12f, 12f, 8.5f); drawOval(tint, Offset(8.5f * u, 3.5f * u), Size(7f * u, 17f * u), style = pen); line(3.5f, 12f, 20.5f, 12f) }
            Glyph.Clip -> path { m(8f, 12.5f); l(8f, 7.5f); c(8f, 2.2f, 16f, 2.2f, 16f, 7.5f); l(16f, 16.5f); c(16f, 20f, 10.8f, 20f, 10.8f, 16.5f); l(10.8f, 8.5f) }
            Glyph.Back -> path { m(14.5f, 5f); l(8f, 12f); l(14.5f, 19f) }
            Glyph.Close -> { line(6.5f, 6.5f, 17.5f, 17.5f); line(17.5f, 6.5f, 6.5f, 17.5f) }
            Glyph.Bubble -> { box(4f, 5f, 16f, 11f, 3.5f); path { m(8f, 16f); l(8f, 20f); l(12.5f, 16f) } }
            Glyph.Flag -> { line(6f, 3.5f, 6f, 20.5f); path { m(6f, 4.5f); l(18f, 4.5f); l(15f, 8.5f); l(18f, 12.5f); l(6f, 12.5f) } }
            Glyph.Check -> path { m(5f, 12.5f); l(10f, 17.5f); l(19f, 7f) }
            Glyph.Dots -> { dot(12f, 5.5f, 1.4f); dot(12f, 12f, 1.4f); dot(12f, 18.5f, 1.4f) }
        }
    }
}

/** The round button beside a message box: send, stop. */
@Composable
internal fun RoundBtn(g: Glyph, says: String, fill: Color, tint: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.size(48.dp).clip(CircleShape).background(if (enabled) fill else Modern.face).clickable(enabled = enabled, onClick = onClick).says(says),
        contentAlignment = Alignment.Center) { Icon(g, tint = if (enabled) tint else Modern.disabled) }
}

/** A round button made of an icon; says: what TalkBack reads for it. */
@Composable
internal fun IconBtn(g: Glyph, says: String, modifier: Modifier = Modifier, tint: Color = Modern.label, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick).says(says), contentAlignment = Alignment.Center) {
        Icon(g, tint = if (enabled) tint else Modern.disabled)
    }
}
