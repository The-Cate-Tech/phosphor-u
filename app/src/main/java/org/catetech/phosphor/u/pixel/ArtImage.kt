// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.pixel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import org.catetech.phosphor.u.data.Handoff
import java.io.ByteArrayOutputStream

/** Art as Android bitmaps: for the screen, and for PNG files. */
object ArtImage {
    /** Every pixel a clean square: sizes are whole multiples of 16. */
    fun sprite(px: List<Int>, scale: Int): Bitmap {
        val s = Bitmap.createBitmap(px.toIntArray(), Sprite.SIZE, Sprite.SIZE, Bitmap.Config.ARGB_8888)
        return if (scale == 1) s else Bitmap.createScaledBitmap(s, Sprite.SIZE * scale, Sprite.SIZE * scale, false)
    }

    fun sketch(p: Sketch.Picture, width: Int, ink: Int = 0xFF111318.toInt(), paper: Int = 0xFFFFFFFF.toInt()): Bitmap {
        val k = width / p.w
        val b = Bitmap.createBitmap(width, maxOf(1, (p.h * k).toInt()), Bitmap.Config.ARGB_8888)
        val c = Canvas(b).apply { drawColor(paper); scale(k, k) }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        val inside = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textAlign = Paint.Align.CENTER }
        for (s in p.shapes) when (s) {
            is Sketch.Shape.Path -> {
                val d = Path()
                s.d.forEach { when (it.op) { 'M' -> d.moveTo(it.x, it.y); 'L' -> d.lineTo(it.x, it.y); 'Q' -> d.quadTo(it.cx, it.cy, it.x, it.y); else -> d.close() } }
                if (s.fill != Sketch.Fill.NONE) c.drawPath(d, inside.apply { color = if (s.fill == Sketch.Fill.INK) ink else paper })
                c.drawPath(d, line.apply { strokeWidth = s.width })
            }
            is Sketch.Shape.Circle -> {
                if (s.fill != Sketch.Fill.NONE) c.drawCircle(s.x, s.y, s.r, inside.apply { color = if (s.fill == Sketch.Fill.INK) ink else paper })
                c.drawCircle(s.x, s.y, s.r, line.apply { strokeWidth = if (s.fill == Sketch.Fill.INK) 0.4f else s.width })
            }
            is Sketch.Shape.Words -> c.drawText(s.text, s.x, s.y, words.apply { textSize = s.size })
        }
        return b
    }

    fun of(a: Art, big: Boolean): Bitmap = if (a.sprite) sprite(a.px, if (big) 32 else 8)
        else sketch(Sketch.draw(Sketch.read(a.scene)), if (big) 1200 else 480)

    fun png(b: Bitmap): ByteArray = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    fun fileName(a: Art, ending: String) = Handoff.fileName(a.prompt.ifBlank { "picture" }).removeSuffix(".md") + ending
}
