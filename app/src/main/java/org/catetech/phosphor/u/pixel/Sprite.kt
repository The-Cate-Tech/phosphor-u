// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.pixel

import kotlinx.serialization.Serializable
import java.util.Random

/** A picture you made: a 16x16 sprite (px: 256 colours, 0 is see-through) or a drawing (its
 *  list of things, drawn again each time it's shown). */
@Serializable data class Art(val id: String, val prompt: String, val px: List<Int> = emptyList(), val scene: String = "",
                             val updated: Long = System.currentTimeMillis()) {
    val sprite get() = px.size == Sprite.SIZE * Sprite.SIZE
}

/** What can be done to a sprite's 256 pixels. */
object Sprite {
    const val SIZE = 16

    fun set(px: List<Int>, x: Int, y: Int, c: Int): List<Int> =
        if (x !in 0 until SIZE || y !in 0 until SIZE || px[y * SIZE + x] == c) px else px.toMutableList().also { it[y * SIZE + x] = c }

    fun fill(px: List<Int>, x: Int, y: Int, c: Int): List<Int> {
        if (x !in 0 until SIZE || y !in 0 until SIZE) return px
        val from = px[y * SIZE + x]
        if (from == c) return px
        val out = px.toMutableList()
        val todo = ArrayDeque(listOf(y * SIZE + x))
        while (todo.isNotEmpty()) {
            val i = todo.removeLast()
            if (out[i] != from) continue
            out[i] = c
            if (i % SIZE > 0) todo += i - 1
            if (i % SIZE < SIZE - 1) todo += i + 1
            if (i >= SIZE) todo += i - SIZE
            if (i < SIZE * (SIZE - 1)) todo += i + SIZE
        }
        return out
    }

    fun flip(px: List<Int>) = List(px.size) { px[it / SIZE * SIZE + (SIZE - 1 - it % SIZE)] }

    /** The same picture in one colour, dark to bright: phosphor green, or grey. */
    fun tint(px: List<Int>, bright: Int, dark: Int = 0xFF0B0D10.toInt()) = px.map { c ->
        if (c ushr 24 == 0) 0 else {
            val l = (0.3f * (c shr 16 and 255) + 0.59f * (c shr 8 and 255) + 0.11f * (c and 255)) / 255f
            fun mix(s: Int) = ((dark shr s and 255) + ((bright shr s and 255) - (dark shr s and 255)) * l).toInt().coerceIn(0, 255) shl s
            0xFF000000.toInt() or mix(16) or mix(8) or mix(0)
        }
    }

    /** The colours in it, most used first: the ones to paint with. */
    fun colours(px: List<Int>, most: Int) = px.filter { it != 0 }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(most).map { it.key }
}

/** Phosphor Pixel's sprite model: mini-pixel-art (AnticPan, MIT), 4.35 million numbers, 16x16
 *  pictures from a few words. It starts from noise and cleans it up in 16 steps. The steps are
 *  here; run() is one pass through the model (SpriteNative on the phone). */
class SpriteMaker(private val vocab: Map<String, Int>, private val palette: ByteArray,
                  private val run: (z: FloatArray, t: Float, ids: LongArray) -> FloatArray) {
    init { require(palette.size % 3 == 0 && palette.size >= 6 && vocab.isNotEmpty()) { "the sprite model's word list or colours are damaged" } }

    /** The words of a caption it was never taught: it leaves them out, and the screen says so. */
    fun unknown(caption: String) = words(caption).filter { it !in vocab }.distinct()

    fun ids(caption: String): LongArray {
        val w = words(caption).take(WORDS).map { (vocab[it] ?: UNKNOWN).toLong() }
        return LongArray(WORDS) { w.getOrElse(it) { NOTHING } }
    }

    /** n pictures; null when it was called off. */
    fun make(caption: String, n: Int, seed: Long, step: (Float) -> Boolean = { true }): List<List<Int>>? {
        val one = ids(caption)
        val none = LongArray(WORDS) { if (it == 0) NO_CAPTION else NOTHING }
        // each picture twice, with the caption and without: the difference is what the words add
        val ids = LongArray(2 * n * WORDS) { if (it < n * WORDS) one[it % WORDS] else none[it % WORDS] }
        val dice = Random(seed)
        val z = FloatArray(n * PX) { dice.nextGaussian().toFloat() }
        val both = FloatArray(2 * n * PX)
        for (s in 0 until STEPS) {
            if (!step(s.toFloat() / STEPS)) return null
            val t = 1f - (1f - T_STOP) * s / (STEPS - 1)
            val next = if (s == STEPS - 1) 0f else 1f - (1f - T_STOP) * (s + 1) / (STEPS - 1)
            z.copyInto(both); z.copyInto(both, n * PX)
            val x = run(both, t, ids)
            require(x.size == both.size) { "that isn't the sprite model" }
            val r = next / t
            for (i in z.indices) {
                val plain = x[n * PX + i]
                z[i] = r * z[i] + (1 - r) * (plain + GUIDE * (x[i] - plain))
            }
        }
        return List(n) { k -> List(SIDE * SIDE) { i -> colour(z[k * PX + i], z[k * PX + SIDE * SIDE + i], z[k * PX + 2 * SIDE * SIDE + i], z[k * PX + 3 * SIDE * SIDE + i]) } }
    }

    /** The nearest of its 4,096 colours. */
    private fun colour(r: Float, g: Float, b: Float, a: Float): Int {
        if (a < 0) return 0
        var best = 1; var dist = Float.MAX_VALUE
        for (i in 1 until palette.size / 3) {
            val dr = r - level(i * 3); val dg = g - level(i * 3 + 1); val db = b - level(i * 3 + 2)
            val d = dr * dr + dg * dg + db * db
            if (d < dist) { dist = d; best = i }
        }
        fun c(k: Int) = palette[best * 3 + k].toInt() and 255
        return 0xFF000000.toInt() or (c(0) shl 16) or (c(1) shl 8) or c(2)
    }
    private val levels = FloatArray(palette.size) { (palette[it].toInt() and 255) / 127.5f - 1f }
    private fun level(i: Int) = levels[i]

    companion object {
        const val STEPS = 16
        const val WORDS = 12
        const val SIDE = Sprite.SIZE
        const val PX = 4 * SIDE * SIDE
        private const val T_STOP = 0.05f   // its card: steps below this make it worse
        private const val GUIDE = 1.5f
        private const val NOTHING = 0L; private const val UNKNOWN = 1; private const val NO_CAPTION = 2L
        private val WORD = Regex("[a-z0-9]+(?:[-'][a-z0-9]+)*")
        fun words(caption: String) = WORD.findAll(caption.lowercase()).map { it.value }.toList()
    }
}

/** The native side (src/main/cpp/u_sprite.cpp): the model on ONNX Runtime. */
object SpriteNative {
    init { System.loadLibrary("onnxruntime"); System.loadLibrary("phosphor_u") }
    /** "" when loaded, else why not. */
    @JvmStatic external fun load(h: Long, model: String, threads: Int): String
    @JvmStatic external fun create(): Long
    @JvmStatic external fun destroy(h: Long)
    /** Throws IllegalStateException with the reason when it can't. */
    @JvmStatic external fun run(h: Long, z: FloatArray, t: Float, ids: LongArray): FloatArray
}
