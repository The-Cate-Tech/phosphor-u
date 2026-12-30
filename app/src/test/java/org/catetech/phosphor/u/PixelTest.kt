// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import org.catetech.phosphor.u.data.PixelCatalog
import org.catetech.phosphor.u.data.json
import org.catetech.phosphor.u.pixel.Sketch
import org.catetech.phosphor.u.pixel.Sprite
import org.catetech.phosphor.u.pixel.SpriteMaker
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.security.MessageDigest

/** Phosphor Pixel: the painting, the drawing, and the sprite model's steps. */
class PixelTest {
    private val blank = List(256) { 0 }

    @Test fun paintingAndFilling() {
        val p = Sprite.set(blank, 3, 2, -1)
        assertEquals(-1, p[35]); assertSame(p, Sprite.set(p, 3, 2, -1)); assertSame(p, Sprite.set(p, 16, 0, 5)); assertSame(p, Sprite.fill(p, -1, 0, 5))
        var wall = blank; for (y in 0 until 16) wall = Sprite.set(wall, 8, y, 7)
        val f = Sprite.fill(wall, 0, 0, 9)
        assertEquals(128, f.count { it == 9 }); assertEquals(112, f.count { it == 0 })
        assertEquals(7, Sprite.flip(wall)[7]); assertEquals(wall, Sprite.flip(Sprite.flip(wall)))
    }
    @Test fun tintingKeepsWhatsSeeThrough() {
        val t = Sprite.tint(listOf(0, 0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0xFF33FF8A.toInt())
        assertEquals(0, t[0]); assertEquals(0xFF0B0D10.toInt(), t[2]); assertTrue((t[1] shr 8 and 255) > 250)
    }

    // -- drawings
    private fun kinds(t: String, model: Boolean = true) = Sketch.read(t, model).items.map { it.kind }
    @Test fun theModelsListIsRead() {
        val s = Sketch.read("- sun\n1. person, wave, happy, \"Hello, you!\"\ndog\ntreasure chest\n")
        assertEquals(listOf("sun", "person", "dog", "thing"), s.items.map { it.kind })
        assertEquals("wave", s.items[1].pose); assertEquals("happy", s.items[1].mood); assertEquals("Hello, you!", s.items[1].words); assertEquals("treasure chest", s.items[3].words)
        assertEquals(s, Sketch.read(Sketch.write(s)))
        assertEquals(listOf("sun"), kinds("Here is the picture you asked for:\nsun"))
    }
    @Test fun plainWordsAreReadWithNoModel() {
        val s = Sketch.read("two people, one waving, and a dog in front of a house", false)
        assertEquals(listOf("person", "person", "dog", "house"), s.items.map { it.kind }); assertEquals(1, s.items.count { it.pose == "wave" })
        assertEquals("run", Sketch.read("a running man", false).items[0].pose)
        assertTrue(Sketch.read("quantum entanglement", false).empty)
        assertEquals(8, Sketch.read("6 trees and 99 cats", false).items.size)
    }
    @Test fun whatTheModelForgotIsPutBack() {  // what Qwen3 1.7B did on 29 December 2026
        val s = Sketch.plan("computer, sit, happy, \"Working at my computer\"\ncup, drink, happy", "a woman working at her computer with a cup")
        assertEquals(listOf("person", "computer", "cup"), s.items.map { it.kind }); assertTrue(s.items.all { it.words.isEmpty() })
        assertEquals("Hi!", Sketch.plan("person, \"Hi!\"", "a man saying hi").items[0].words)
        assertTrue("->" in Sketch.system("how to back up a phone")); assertFalse("->" in Sketch.system("a cat"))
        assertEquals(1, Sketch.plan("kite\nperson\nkite", "a kid with a kite").items.count { it.kind == "thing" })
    }
    @Test fun stepsBecomeAFlow() {
        val s = Sketch.read("Wake up -> Coffee -> Work")
        assertEquals(listOf("Wake up", "Coffee", "Work"), s.flow); assertEquals(s, Sketch.read(Sketch.write(s)))
    }
    @Test fun everythingItKnowsIsDrawnInsideThePicture() {
        val words = Regex("Things you can use: (.*?)\\.\n").find(Sketch.SYSTEM)!!.groupValues[1].split(", ")
        val scenes = words.map { it } + listOf("stand", "wave", "walk", "run", "sit", "jump", "cheer", "point", "sleep", "kneel").map { "person, $it, happy, \"Hi <there> & you\"" } +
            "sun\ncloud\nperson, cheer, \"Long words, long words, long words, long words\"\nperson, \"Me too\"\nhouse" + (1..8).joinToString(" -> ") { "Step $it with a rather long name" }
        for (w in scenes) {
            val p = Sketch.draw(Sketch.read(w)); assertTrue(w, p.shapes.size > (if ("->" in w) 5 else 1))
            for (s in p.shapes) {
                val (xs, ys) = when (s) {
                    is Sketch.Shape.Path -> s.d.filter { it.op != 'Z' }.let { d -> d.map { it.x } to d.map { it.y } }
                    is Sketch.Shape.Circle -> listOf(s.x - s.r, s.x + s.r) to listOf(s.y - s.r, s.y + s.r)
                    is Sketch.Shape.Words -> listOf(s.x - s.text.length * s.size * 0.27f, s.x + s.text.length * s.size * 0.27f) to listOf(s.y - s.size, s.y)
                }
                assertTrue("$w: $s in ${p.w}x${p.h}", xs.all { it in 0f..p.w } && ys.all { it in 0f..p.h })
            }
            val svg = Sketch.svg(p)
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg.byteInputStream())
            File("build/sketches").apply { mkdirs() }.resolve(w.take(24).filter { it.isLetterOrDigit() } + ".svg").writeText(svg)
        }
    }

    // -- the sprite model
    private val palette = ByteArray(9) { if (it >= 6) -1 else 0 }  // see-through, black, white
    @Test fun theStepsAreTheModelsOwn() {
        val ts = ArrayList<Float>()
        val m = SpriteMaker(mapOf("cat" to 9), palette) { z, t, ids -> ts += t; assertEquals(2 * 2 * 12, ids.size); assertEquals(9L, ids[0]); assertEquals(2L, ids[24]); FloatArray(z.size) { 1f } }
        val made = m.make("Cat", 2, 1)!!
        assertEquals(16, ts.size); assertEquals(1f, ts.first(), 0f); assertEquals(0.05f, ts.last(), 1e-6f)
        assertEquals(2, made.size); assertTrue(made.flatten().all { it == 0xFFFFFFFF.toInt() })
        assertNull(m.make("cat", 1, 1) { false }); assertEquals(listOf("purple"), m.unknown("purple cat purple"))
    }

    /** The app's own steps on the real model; the pictures are left in app/build/sprites to look at.
     *  PIXEL_DIR: a folder with model.onnx, vocab.json and palette.bin. Skipped without it. */
    @Test fun theRealModelDraws() {
        val dir = System.getenv("PIXEL_DIR")?.let(::File); assumeTrue(dir != null)
        for (p in PixelCatalog.parts) assertEquals(p.sha256, MessageDigest.getInstance("SHA-256").digest(File(dir, p.name).readBytes()).joinToString("") { "%02x".format(it) })
        val env = OrtEnvironment.getEnvironment()
        env.createSession(File(dir, "model.onnx").path).use { s ->
            val m = SpriteMaker(json.decodeFromString<Map<String, Int>>(File(dir, "vocab.json").readText()), File(dir, "palette.bin").readBytes()) { z, t, ids ->
                val n = (z.size / 1024).toLong()
                OnnxTensor.createTensor(env, FloatBuffer.wrap(z), longArrayOf(n, 4, 16, 16)).use { a -> OnnxTensor.createTensor(env, FloatBuffer.wrap(FloatArray(n.toInt()) { t }), longArrayOf(n)).use { b ->
                    OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(n, 12)).use { c ->
                        s.run(mapOf("z" to a, "t" to b, "cap_ids" to c)).use { r -> FloatArray(z.size).also { (r[0] as OnnxTensor).floatBuffer.get(it) } } } } }
            }
            val out = File("build/sprites").apply { mkdirs() }
            for (w in listOf("black cat", "red potion bottle", "skull", "wooden cross")) {
                val made = m.make(w, 4, 42)!!
                File(out, "$w.ppm").outputStream().use { o ->  // the plainest picture file there is
                    o.write("P6 512 128 255\n".toByteArray())
                    for (y in 0 until 128) for (x in 0 until 512) { val c = made[x / 128][y / 8 * 16 + x % 128 / 8].let { if (it == 0) -1 else it }; o.write(byteArrayOf((c shr 16).toByte(), (c shr 8).toByte(), c.toByte())) }
                }
                assertTrue(w, made.all { p -> p.count { it != 0 } in 25..250 })
            }
        }
    }
}
