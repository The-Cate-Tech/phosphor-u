// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.pixel

import kotlin.math.cos
import kotlin.math.sin

/** Stick figures and simple diagrams, drawn by code. An image model this small can't draw a
 *  clean line; a chat model can say what's in the picture. So the model writes a list
 *  ("person, waving", "house"), and this draws it: sharp at any size, and an SVG you can edit. */
object Sketch {
    enum class Fill { NONE, INK, PAPER }
    sealed class Shape {
        data class Path(val d: List<Seg>, val fill: Fill = Fill.NONE, val width: Float = 1.6f) : Shape()
        data class Circle(val x: Float, val y: Float, val r: Float, val fill: Fill = Fill.NONE, val width: Float = 1.6f) : Shape()
        data class Words(val x: Float, val y: Float, val size: Float, val text: String) : Shape()  // centred on x, y: the baseline
    }
    /** A piece of a path. op: M move, L line, Q curve (cx, cy: its pull), Z close. */
    data class Seg(val op: Char, val x: Float = 0f, val y: Float = 0f, val cx: Float = 0f, val cy: Float = 0f)
    class Picture(val w: Float, val h: Float, val shapes: List<Shape>)

    data class Item(val kind: String, val pose: String = "stand", val mood: String = "", val words: String = "")
    data class Scene(val items: List<Item> = emptyList(), val flow: List<String> = emptyList(), val title: String = "") {
        val empty get() = items.isEmpty() && flow.isEmpty()
    }

    // ---------------------------------------------------------------- the words it knows
    private val KINDS: Map<String, List<String>> = mapOf(
        "person" to "person people man men woman women boy girl kid kids child children guy figure figures friend friends stickman mom dad mother father teacher worker student baby monk nun priest nurse doctor knight".split(' '),
        "dog" to "dog dogs puppy".split(' '), "cat" to "cat cats kitten".split(' '), "bird" to "bird birds".split(' '), "fish" to listOf("fish"),
        "house" to "house houses home cabin hut".split(' '), "building" to "building buildings office tower skyscraper school hospital store shop".split(' '),
        "church" to "church churches chapel cathedral".split(' '), "cross" to "cross crucifix grave".split(' '),
        "tree" to "tree trees".split(' '), "flower" to "flower flowers rose".split(' '), "mountain" to "mountain mountains hill hills".split(' '),
        "car" to "car cars truck van".split(' '), "boat" to "boat boats ship sailboat".split(' '), "bike" to "bike bicycle motorcycle".split(' '), "rocket" to listOf("rocket", "spaceship"),
        "table" to "table desk".split(' '), "chair" to "chair seat".split(' '), "computer" to "computer laptop pc monitor tv".split(' '),
        "server" to "server servers nas rack".split(' '), "phone" to "phone smartphone cellphone".split(' '), "book" to "book books bible".split(' '),
        "cup" to "cup coffee mug tea".split(' '), "ball" to listOf("ball"), "box" to "box boxes package gift present".split(' '),
        "door" to listOf("door"), "candle" to "candle candles".split(' '), "camera" to listOf("camera"), "clock" to "clock watch".split(' '), "lock" to "lock padlock".split(' '),
        "heart" to "heart hearts love".split(' '), "star" to "star stars".split(' '), "sun" to listOf("sun", "sunny"), "moon" to listOf("moon", "night"),
        "cloud" to "cloud clouds".split(' '), "rain" to "rain raining rainy".split(' '), "arrow" to listOf("arrow"),
    )
    private val POSES: Map<String, List<String>> = mapOf(
        "wave" to "wave waves waving".split(' '), "walk" to "walk walks walking".split(' '), "run" to "run runs running".split(' '),
        "sit" to "sit sits sitting seated".split(' '), "jump" to "jump jumps jumping".split(' '), "cheer" to "cheer cheering celebrate celebrating arms-up dance dancing".split(' '),
        "point" to "point points pointing".split(' '), "sleep" to "sleep sleeps sleeping lying".split(' '), "kneel" to "kneel kneels kneeling pray prays praying".split(' '),
        "stand" to "stand stands standing".split(' '),
    )
    private val MOODS: Map<String, List<String>> = mapOf(
        "happy" to "happy smile smiles smiling glad laughing".split(' '), "sad" to "sad crying unhappy".split(' '),
        "angry" to "angry mad furious".split(' '), "surprised" to "surprised shocked scared amazed".split(' '),
    )
    private fun invert(m: Map<String, List<String>>) = m.flatMap { (k, v) -> v.map { it to k } }.toMap()
    private val kindOf = invert(KINDS); private val poseOf = invert(POSES); private val moodOf = invert(MOODS)
    private val NUMBERS = mapOf("two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "couple" to 2)
    private val SKY = setOf("sun", "moon", "cloud", "star", "bird", "rain")
    private const val MOST = 8

    val SYSTEM = "You plan a simple stick-figure picture. Answer only with a list, one thing per line, left to right, at most " +
        "$MOST lines.\nThings you can use: ${KINDS.keys.joinToString(", ")}.\nA person can have a pose (${POSES.keys.joinToString(", ")}) " +
        "and a mood (${MOODS.keys.joinToString(", ")}). Put what a person says in quotation marks on that person's line, only when asked " +
        "for words. Use only what was asked for.\n\nExample: a man waving at his dog in front of a house on a sunny day\nsun\nhouse\n" +
        "person, wave, happy\ndog\n\nExample: a woman saying good morning\nperson, stand, happy, \"Good morning!\""

    private const val STEPS = "You turn a task into three to seven short steps for a flowchart. Answer with one line only, the steps " +
        "joined by ->, at most five words each.\n\nExample: how to make tea\nBoil water -> Add tea -> Wait 3 minutes -> Pour"

    private val TASK = Regex("\\b(how to|steps?|process|flow ?chart|workflow|routine|procedure)\\b", RegexOption.IGNORE_CASE)
    fun system(caption: String) = if (TASK.containsMatchIn(caption)) STEPS else SYSTEM

    /** The model's plan, held against what was asked: a thing you named that it forgot is put
     *  back, and nobody speaks unless you asked for words. */
    fun plan(answer: String, caption: String): Scene {
        val s = read(answer)
        if (s.flow.isNotEmpty() || s.items.isEmpty()) return s
        val yours = read(caption, fromModel = false).items
        val speech = Regex("[\"“]|\\b(says?|saying|said|tells?|telling|asks?|asking|shouts?|shouting|yells?|yelling|words?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(caption)
        val list = s.items.filterNot { i -> i.kind == "thing" && s.items.first { it.kind == "thing" && it.words.equals(i.words, true) } !== i }
            .map { if (it.kind != "thing" && (!speech || it.kind != "person")) it.copy(words = "") else it }
        val lost = yours.filter { y -> list.none { it.kind == y.kind } }.distinctBy { it.kind }
        return Scene((lost.filter { it.kind == "person" } + list + lost.filter { it.kind != "person" }).take(MOST))
    }

    /** Reads the model's list, or your own words when no model is loaded. A line of the
     *  model's with a thing it can't draw becomes a box with the word in it. */
    fun read(text: String, fromModel: Boolean = true): Scene {
        val items = ArrayList<Item>()
        for (raw in text.lines()) {
            val line = raw.trim().removePrefix("```").trim().replace(Regex("^([-*•]|\\d+[.)])\\s+"), "")
            if (line.isEmpty()) continue
            if ("->" in line || "→" in line) {
                val steps = line.split(Regex("\\s*(->|→)\\s*")).map { it.trim().trim('"', '.', '*') }.filter { it.isNotEmpty() }
                if (steps.size > 1) return Scene(flow = steps.take(MOST))
            }
            val before = items.size
            scan(line, items)
            val plain = line.trim('.', ',', '*', ' ')
            if (fromModel && items.size == before && ':' !in plain && plain.split(' ').size <= 3 && plain.any { it.isLetter() } &&
                plain.lowercase() !in poseOf && plain.lowercase() !in moodOf) items += Item("thing", words = plain.substringBefore(',').trim())
        }
        return Scene(items.take(MOST))
    }

    /** A scene as the list read() takes: what's kept, and what you can edit. */
    fun write(s: Scene) = if (s.flow.isNotEmpty()) s.flow.joinToString(" -> ") else s.items.joinToString("\n") {
        if (it.kind == "thing") it.words
        else it.kind + (if (it.pose != "stand") ", ${it.pose}" else "") + (if (it.mood.isNotEmpty()) ", ${it.mood}" else "") +
            (if (it.words.isNotEmpty()) ", \"${it.words}\"" else "")
    }

    private fun scan(line: String, out: ArrayList<Item>) {
        var words = ""
        val rest = Regex("[\"“]([^\"”]*)[\"”]").replace(line) { words = it.groupValues[1].trim(); " " }
        var count = 1
        var one = false
        var from = out.size  // the things the words after them are about
        var pose = ""; var mood = ""
        for (w in Regex("[\\p{L}\\d-]+").findAll(rest.lowercase()).map { it.value }) {
            val kind = kindOf[w]
            val p = poseOf[w]; val m = moodOf[w]
            when {
                kind != null -> {
                    from = out.size
                    repeat(count.coerceIn(1, 6)) { out += Item(kind, pose.ifEmpty { "stand" }, mood) }
                    count = 1; one = false; pose = ""; mood = ""
                }
                p != null || m != null -> {
                    val group = (from until out.size).filter { out[it].kind == "person" }
                    if (group.isEmpty()) { if (p != null) pose = p; if (m != null) mood = m }  // "a waving man"
                    else for (i in if (one) group.filter { if (p != null) out[it].pose == "stand" else out[it].mood.isEmpty() }.take(1) else group)
                        out[i] = out[i].copy(pose = p ?: out[i].pose, mood = m ?: out[i].mood)
                }
                w == "one" || w == "other" || w == "another" -> one = true
                w in NUMBERS -> count = NUMBERS[w]!!
                w.toIntOrNull() != null -> count = w.toInt()
            }
        }
        if (words.isNotEmpty()) {
            val i = (out.indices.reversed()).firstOrNull { it >= 0 && out[it].kind == "person" && out[it].words.isEmpty() } ?: out.lastIndex
            if (i >= 0) out[i] = out[i].copy(words = words.take(80))
        }
    }

    // ---------------------------------------------------------------- drawing
    private class Pen(val ox: Float) {
        val out = ArrayList<Shape>()
        fun line(vararg p: Float, close: Boolean = false, fill: Fill = Fill.NONE) {
            val d = ArrayList<Seg>()
            for (i in p.indices step 2) d += Seg(if (i == 0) 'M' else 'L', ox + p[i], p[i + 1])
            if (close) d += Seg('Z')
            out += Shape.Path(d, fill)
        }
        fun rect(x: Float, y: Float, w: Float, h: Float, fill: Fill = Fill.PAPER) = line(x, y, x + w, y, x + w, y + h, x, y + h, close = true, fill = fill)
        fun curve(x: Float, y: Float, cx: Float, cy: Float, x2: Float, y2: Float) { out += Shape.Path(listOf(Seg('M', ox + x, y), Seg('Q', ox + x2, y2, ox + cx, cy))) }
        fun shape(vararg s: Seg, fill: Fill = Fill.PAPER) { out += Shape.Path(s.map { it.copy(x = it.x + ox, cx = it.cx + ox) }, fill) }
        fun dot(x: Float, y: Float, r: Float, fill: Fill = Fill.NONE) { out += Shape.Circle(ox + x, y, r, fill) }
        fun words(x: Float, y: Float, size: Float, t: String) { out += Shape.Words(ox + x, y, size, t) }
    }

    private const val G = 88f  // the ground
    private fun width(i: Item): Float = when (i.kind) {
        "person" -> if (i.pose == "sleep") 56f else 34f
        "house", "church", "mountain" -> 52f
        "car", "boat", "bike" -> 48f
        "building" -> 38f; "tree" -> 34f; "table" -> 40f; "dog" -> 34f; "cat" -> 30f; "server" -> 26f
        "thing" -> maxOf(30f, i.words.length * 4.2f + 10f)
        else -> 26f
    }

    fun draw(scene: Scene): Picture = if (scene.flow.isNotEmpty()) flow(scene.flow) else {
        val ground = scene.items.filter { it.kind !in SKY }
        val sky = scene.items.filter { it.kind in SKY }
        val gap = 8f
        // speech needs its own width, or two people's bubbles would run into each other
        val widths = ground.map { maxOf(width(it), if (it.kind == "person" && it.words.isNotBlank()) bubble(it.words).second + 4f else 0f) }
        val need = widths.sum() + gap * (ground.size + 1)
        val w = maxOf(need, sky.size * 30f + 20f, 100f)
        val top = if (sky.isNotEmpty()) 30f else if (ground.any { it.words.isNotBlank() && it.kind == "person" }) 26f else 8f
        val lift = top - 8f  // the whole ground row moves down to make room above it
        val talkers = ground.any { it.kind == "person" && it.words.isNotBlank() }
        val low = lift + if (talkers && sky.isNotEmpty()) 24f else 0f  // the sky above, the bubbles under it
        val shapes = ArrayList<Shape>()
        shapes += Shape.Path(listOf(Seg('M', 4f, G + low), Seg('L', w - 4f, G + low)))
        var x = (w - need) / 2 + gap
        ground.forEachIndexed { i, it ->
            val pen = Pen(x + (widths[i] - width(it)) / 2)
            thing(pen, it)
            shapes += pen.out.map { s -> down(s, low) }
            x += widths[i] + gap
        }
        sky.forEachIndexed { i, it ->
            val pen = Pen(w * (i + 1f) / (sky.size + 1) - 13f)
            above(pen, it)
            shapes += pen.out.map { s -> down(s, 2f) }
        }
        Picture(w, G + low + 8f, shapes)
    }

    private fun down(s: Shape, by: Float): Shape = when (s) {
        is Shape.Path -> s.copy(d = s.d.map { it.copy(y = it.y + by, cy = it.cy + by) })
        is Shape.Circle -> s.copy(y = s.y + by)
        is Shape.Words -> s.copy(y = s.y + by)
    }

    private fun wrap(t: String, most: Int): List<String> {
        val out = ArrayList<String>(); var now = ""
        for (w in t.split(Regex("\\s+")).flatMap { it.chunked(most) }) {
            if (now.isNotEmpty() && now.length + 1 + w.length > most) { out += now; now = w } else now = if (now.isEmpty()) w else "$now $w"
        }
        return if (now.isNotEmpty()) out + now else out
    }

    private fun bubble(t: String): Pair<List<String>, Float> {
        val lines = wrap(t, 16).let { if (it.size > 3) wrap(t, 28) else it }
        return lines to maxOf(18f, lines.maxOf { it.length } * 3.5f + 8f)
    }

    private fun person(p: Pen, i: Item) {
        val c = if (i.pose == "sleep") 8f else 17f
        if (i.pose == "sleep") {
            p.dot(8f, G - 7f, 6f, Fill.PAPER); p.line(14f, G - 5f, 36f, G - 5f); p.line(20f, G - 5f, 30f, G - 2f)
            p.line(36f, G - 5f, 53f, G - 3f); p.line(36f, G - 5f, 52f, G - 8f)
            p.line(5f, G - 8f, 7f, G - 8f); p.line(9f, G - 8f, 11f, G - 8f)
            p.words(16f, G - 16f, 6f, "z"); p.words(22f, G - 22f, 8f, "Z")
            return
        }
        val up = when (i.pose) { "sit" -> -12f; "jump" -> 10f; "kneel" -> -10f; else -> 0f }
        val hip = G - 21f - up; val neck = hip - 19f; val head = neck - 6.5f; val sh = neck + 4f
        p.line(c, neck, c, hip)
        fun arm(ex: Float, ey: Float, hx: Float, hy: Float) = p.line(c, sh, c + ex, sh + ey, c + hx, sh + hy)
        fun leg(kx: Float, ky: Float, fx: Float, fy: Float) = p.line(c, hip, c + kx, hip + ky, c + fx, fy)
        when (i.pose) {
            "wave" -> { arm(8f, -1f, 12f, -12f); arm(-6f, 7f, -8f, 14f); leg(-4f, 10f, -7f, G); leg(4f, 10f, 7f, G) }
            "walk" -> { arm(6f, 6f, 10f, 11f); arm(-6f, 6f, -9f, 12f); leg(6f, 10f, 11f, G); leg(-3f, 11f, -10f, G) }
            "run" -> { arm(8f, 5f, 14f, -1f); arm(-8f, 4f, -12f, 11f); leg(10f, 5f, 9f, hip + 16f); leg(-5f, 9f, -15f, hip + 13f) }
            "sit" -> { arm(6f, 7f, 11f, 11f); arm(-5f, 7f, -3f, 13f); p.line(c, hip, c + 13f, hip, c + 13f, G); p.line(c, hip, c + 10f, hip + 1f, c + 9f, G); p.line(c - 6f, hip + 2f, c + 6f, hip + 2f, c + 6f, G); p.line(c - 6f, hip + 2f, c - 6f, G) }
            "jump" -> { arm(8f, -5f, 13f, -13f); arm(-8f, -5f, -13f, -13f); leg(8f, 5f, 5f, hip + 15f); leg(-8f, 5f, -5f, hip + 15f) }
            "cheer" -> { arm(7f, -5f, 10f, -15f); arm(-7f, -5f, -10f, -15f); leg(-4f, 10f, -7f, G); leg(4f, 10f, 7f, G) }
            "point" -> { arm(8f, 0f, 16f, -2f); arm(-6f, 7f, -8f, 14f); leg(-4f, 10f, -7f, G); leg(4f, 10f, 7f, G) }
            "kneel" -> { arm(7f, 5f, 10f, -1f); arm(6f, 6f, 9f, 0f); p.line(c, hip, c + 5f, G, c - 9f, G) }
            else -> { arm(6f, 7f, 8f, 14f); arm(-6f, 7f, -8f, 14f); leg(-4f, 10f, -7f, G); leg(4f, 10f, 7f, G) }
        }
        p.dot(c, head, 6.5f, Fill.PAPER)
        p.dot(c - 2.2f, head - 1f, .5f, Fill.INK); p.dot(c + 2.2f, head - 1f, .5f, Fill.INK)
        when (i.mood) {
            "sad" -> p.curve(c - 2.6f, head + 3.6f, c, head + 1f, c + 2.6f, head + 3.6f)
            "angry" -> { p.line(c - 2.5f, head + 3f, c + 2.5f, head + 3f); p.line(c - 3.8f, head - 3.4f, c - 1.2f, head - 2.4f); p.line(c + 3.8f, head - 3.4f, c + 1.2f, head - 2.4f) }
            "surprised" -> p.dot(c, head + 2.8f, 1.2f)
            "happy" -> p.curve(c - 2.8f, head + 1.6f, c, head + 5f, c + 2.8f, head + 1.6f)
            else -> p.curve(c - 2.2f, head + 2.4f, c, head + 3.8f, c + 2.2f, head + 2.4f)
        }
        if (i.words.isNotBlank()) {
            val (lines, bw) = bubble(i.words)
            val bh = lines.size * 6.5f + 5f
            val by = head - 9f - 5f - bh
            p.shape(Seg('M', c - bw / 2, by), Seg('L', c + bw / 2, by), Seg('L', c + bw / 2, by + bh), Seg('L', c + 5f, by + bh),
                Seg('L', c, by + bh + 5f), Seg('L', c - 1f, by + bh), Seg('L', c - bw / 2, by + bh), Seg('Z'))
            lines.forEachIndexed { n, l -> p.words(c, by + 7.5f + n * 6.5f, 6f, l) }
        }
    }

    private fun thing(p: Pen, i: Item) { when (i.kind) {
        "person" -> person(p, i)
        "house" -> { p.rect(6f, G - 30f, 40f, 30f); p.line(2f, G - 30f, 26f, G - 52f, 50f, G - 30f, close = true, fill = Fill.PAPER)
            p.rect(21f, G - 17f, 10f, 17f); p.rect(10f, G - 24f, 8f, 8f); p.rect(34f, G - 24f, 8f, 8f) }
        "church" -> { p.rect(16f, G - 28f, 32f, 28f); p.rect(4f, G - 40f, 14f, 40f); p.line(2f, G - 40f, 11f, G - 58f, 20f, G - 40f, close = true, fill = Fill.PAPER)
            p.line(11f, G - 58f, 11f, G - 68f); p.line(7.5f, G - 65f, 14.5f, G - 65f)
            p.shape(Seg('M', 28f, G), Seg('L', 28f, G - 11f), Seg('Q', 36f, G - 11f, 32f, G - 20f), Seg('L', 36f, G)); p.line(8f, G - 24f, 8f, G - 30f, 11f, G - 34f, 14f, G - 30f, 14f, G - 24f, close = true) }
        "building" -> { p.rect(5f, G - 56f, 28f, 56f); for (r in 0..3) for (c in 0..1) p.rect(10f + c * 11f, G - 51f + r * 10f, 7f, 6f); p.rect(15f, G - 10f, 8f, 10f) }
        "tree" -> { p.rect(14f, G - 20f, 6f, 20f); p.dot(17f, G - 32f, 14f, Fill.PAPER) }
        "flower" -> { p.line(13f, G, 13f, G - 16f); p.curve(13f, G - 4f, 20f, G - 6f, 20f, G - 11f); for (k in 0..4) { val a = k * 1.2566f; p.dot(13f + 4.5f * sin(a), G - 21f - 4.5f * cos(a), 2.8f, Fill.PAPER) }; p.dot(13f, G - 21f, 2.4f, Fill.INK) }
        "mountain" -> { p.line(1f, G, 20f, G - 46f, 34f, G - 14f, close = false, fill = Fill.PAPER); p.line(26f, G - 32f, 36f, G - 44f, 51f, G); p.line(14.5f, G - 33f, 18f, G - 29f, 21f, G - 33f, 25.5f, G - 33f) }
        "car" -> { p.line(2f, G - 5f, 2f, G - 15f, 11f, G - 16f, 17f, G - 26f, 33f, G - 26f, 39f, G - 16f, 46f, G - 14f, 46f, G - 5f, close = true, fill = Fill.PAPER); p.line(11f, G - 16f, 39f, G - 16f); p.line(25f, G - 26f, 25f, G - 16f); p.dot(12f, G - 5f, 5f, Fill.PAPER); p.dot(36f, G - 5f, 5f, Fill.PAPER) }
        "boat" -> { p.line(3f, G - 12f, 45f, G - 12f, 37f, G, 11f, G, close = true, fill = Fill.PAPER); p.line(23f, G - 12f, 23f, G - 44f, 41f, G - 17f, 23f, G - 17f); p.line(20f, G - 38f, 8f, G - 17f, 20f, G - 17f, close = true) }
        "bike" -> { p.dot(10f, G - 9f, 9f); p.dot(38f, G - 9f, 9f); p.line(10f, G - 9f, 18f, G - 22f, 32f, G - 22f, 22f, G - 9f, 10f, G - 9f); p.line(22f, G - 9f, 17f, G - 25f); p.line(13f, G - 25f, 21f, G - 25f); p.line(38f, G - 9f, 31f, G - 27f, 36f, G - 28f) }
        "rocket" -> { p.shape(Seg('M', 7f, G - 10f), Seg('L', 7f, G - 34f), Seg('Q', 13f, G - 54f, 7f, G - 46f), Seg('Q', 19f, G - 34f, 19f, G - 46f), Seg('L', 19f, G - 10f), Seg('Z')); p.dot(13f, G - 32f, 3.4f); p.line(7f, G - 20f, 1f, G - 8f, 7f, G - 10f); p.line(19f, G - 20f, 25f, G - 8f, 19f, G - 10f); p.line(9f, G - 10f, 13f, G, 17f, G - 10f) }
        "table" -> { p.line(2f, G - 20f, 38f, G - 20f); p.line(6f, G - 20f, 6f, G); p.line(34f, G - 20f, 34f, G) }
        "chair" -> { p.line(7f, G - 30f, 7f, G); p.line(7f, G - 14f, 20f, G - 14f, 20f, G) }
        "computer" -> { p.rect(1f, G - 26f, 24f, 17f); p.rect(3.5f, G - 23.5f, 19f, 12f); p.line(13f, G - 9f, 13f, G - 2f); p.line(6f, G - 2f, 20f, G - 2f); p.line(6f, G - 20f, 9f, G - 17.5f, 6f, G - 15f); p.line(11f, G - 15f, 16f, G - 15f) }
        "server" -> { p.rect(2f, G - 40f, 22f, 40f); for (r in 0..3) { p.line(2f, G - 40f + r * 10f, 24f, G - 40f + r * 10f); p.dot(6f, G - 35f + r * 10f, 1f, Fill.INK); p.line(11f, G - 35f + r * 10f, 21f, G - 35f + r * 10f) } }
        "phone" -> { p.rect(6f, G - 28f, 14f, 28f); p.rect(8f, G - 25f, 10f, 19f); p.dot(13f, G - 3f, 1f) }
        "book" -> { p.shape(Seg('M', 13f, G - 14f), Seg('Q', 1f, G - 16f, 7f, G - 19f), Seg('L', 1f, G - 2f), Seg('Q', 13f, G, 7f, G - 5f), Seg('Q', 25f, G - 2f, 19f, G - 5f), Seg('L', 25f, G - 16f), Seg('Q', 13f, G - 14f, 19f, G - 19f), Seg('Z')); p.line(13f, G - 14f, 13f, G) }
        "cup" -> { p.line(5f, G - 16f, 18f, G - 16f, 16f, G, 7f, G, close = true, fill = Fill.PAPER); p.curve(17.6f, G - 13f, 25f, G - 9f, 16.6f, G - 5f); p.curve(9f, G - 19f, 6f, G - 22f, 9f, G - 25f); p.curve(14f, G - 19f, 11f, G - 22f, 14f, G - 25f) }
        "ball" -> { p.dot(13f, G - 8f, 8f, Fill.PAPER); p.curve(5f, G - 8f, 13f, G - 3f, 21f, G - 8f) }
        "box" -> { p.rect(3f, G - 18f, 20f, 18f); p.rect(1f, G - 22f, 24f, 5f); p.line(13f, G - 22f, 13f, G); p.curve(13f, G - 22f, 5f, G - 30f, 7f, G - 23f); p.curve(13f, G - 22f, 21f, G - 30f, 19f, G - 23f) }
        "door" -> { p.rect(4f, G - 38f, 18f, 38f); p.dot(18f, G - 18f, 1.2f, Fill.INK) }
        "candle" -> { p.rect(9f, G - 20f, 8f, 20f); p.line(13f, G - 20f, 13f, G - 23f); p.shape(Seg('M', 13f, G - 33f), Seg('Q', 13f, G - 23f, 19f, G - 26f), Seg('Q', 13f, G - 33f, 7f, G - 26f)) }
        "camera" -> { p.rect(2f, G - 17f, 22f, 15f); p.rect(8f, G - 21f, 9f, 4f); p.dot(13f, G - 9.5f, 5f); p.dot(13f, G - 9.5f, 2.2f); p.dot(21f, G - 14f, .8f, Fill.INK) }
        "clock" -> { p.dot(13f, G - 13f, 12f, Fill.PAPER); p.line(13f, G - 21f, 13f, G - 13f, 19f, G - 10f) }
        "lock" -> { p.shape(Seg('M', 7f, G - 16f), Seg('L', 7f, G - 21f), Seg('Q', 19f, G - 21f, 13f, G - 32f), Seg('L', 19f, G - 16f)); p.rect(4f, G - 16f, 18f, 16f); p.dot(13f, G - 9f, 1.8f, Fill.INK); p.line(13f, G - 9f, 13f, G - 4.5f) }
        "heart" -> p.shape(Seg('M', 13f, G - 4f), Seg('Q', 3f, G - 22f, -4f, G - 16f), Seg('Q', 13f, G - 21f, 10f, G - 29f), Seg('Q', 23f, G - 22f, 16f, G - 29f), Seg('Q', 13f, G - 4f, 30f, G - 16f), Seg('Z'))
        "cross" -> p.line(10f, G, 10f, G - 24f, 2f, G - 24f, 2f, G - 30f, 10f, G - 30f, 10f, G - 40f, 16f, G - 40f, 16f, G - 30f, 24f, G - 30f, 24f, G - 24f, 16f, G - 24f, 16f, G, close = true, fill = Fill.PAPER)
        "arrow" -> { p.line(2f, G - 24f, 24f, G - 24f); p.line(17f, G - 30f, 24f, G - 24f, 17f, G - 18f) }
        "dog" -> { p.line(5f, G - 14f, 23f, G - 14f); p.line(6f, G - 14f, 4f, G); p.line(8f, G - 14f, 9f, G); p.line(21f, G - 14f, 19f, G); p.line(23f, G - 14f, 24f, G); p.curve(5f, G - 14f, 0f, G - 16f, 1f, G - 23f); p.line(23f, G - 14f, 25f, G - 18f); p.dot(26f, G - 21f, 4.5f, Fill.PAPER); p.line(29f, G - 22.5f, 33.5f, G - 20f, 29.5f, G - 18.5f); p.curve(23.5f, G - 24.5f, 18f, G - 22f, 22f, G - 17f); p.dot(27f, G - 22f, .6f, Fill.INK) }
        "cat" -> { p.shape(Seg('M', 8f, G), Seg('Q', 15f, G - 16f, 7f, G - 14f), Seg('Q', 22f, G, 23f, G - 14f), Seg('Z')); p.curve(22f, G - 2f, 31f, G - 2f, 27f, G - 14f); p.line(9.5f, G - 24f, 9.5f, G - 31f, 13.5f, G - 27f); p.line(20.5f, G - 24f, 20.5f, G - 31f, 16.5f, G - 27f); p.dot(15f, G - 21f, 6f, Fill.PAPER); p.dot(13f, G - 22f, .6f, Fill.INK); p.dot(17f, G - 22f, .6f, Fill.INK); p.line(13.5f, G - 18.5f, 15f, G - 19.5f, 16.5f, G - 18.5f); p.line(6f, G - 20f, 10.5f, G - 19.5f); p.line(24f, G - 20f, 19.5f, G - 19.5f) }
        "fish" -> { p.shape(Seg('M', 6f, G - 10f), Seg('Q', 25f, G - 10f, 15f, G - 21f), Seg('Q', 6f, G - 10f, 15f, G + 1f)); p.line(6f, G - 10f, 0f, G - 15f, 0f, G - 5f, close = true); p.dot(20f, G - 12f, .7f, Fill.INK) }
        else -> { val w = width(i); p.rect(1f, G - 22f, w - 2f, 22f); p.words(w / 2, G - 9f, 6f, i.words.ifBlank { i.kind }) }
    } }

    private fun above(p: Pen, i: Item) { when (i.kind) {
        "sun" -> { p.dot(13f, 13f, 5.5f, Fill.PAPER); for (k in 0..7) { val a = k * .7854f; p.line(13f + 7.5f * cos(a), 13f + 7.5f * sin(a), 13f + 11f * cos(a), 13f + 11f * sin(a)) } }
        "moon" -> p.shape(Seg('M', 16f, 4f), Seg('Q', 16f, 22f, 0f, 13f), Seg('Q', 16f, 4f, 9f, 13f), Seg('Z'))
        "star" -> { val pts = FloatArray(20); for (k in 0..9) { val a = k * .62832f; val r = if (k % 2 == 0) 8f else 3.4f; pts[k * 2] = 13f + r * sin(a); pts[k * 2 + 1] = 12f - r * cos(a) }; p.line(*pts, close = true, fill = Fill.PAPER) }
        "bird" -> { p.curve(3f, 11f, 8f, 5f, 13f, 12f); p.curve(13f, 12f, 18f, 5f, 23f, 11f) }
        else -> { p.shape(Seg('M', 5f, 16f), Seg('Q', 7f, 9f, -1f, 11f), Seg('Q', 18f, 8f, 12f, 0f), Seg('Q', 22f, 16f, 28f, 9f), Seg('Z')); if (i.kind == "rain") for (k in 0..3) p.line(8f + k * 4f, 19f, 6.5f + k * 4f, 24f) }
    } }

    /** Steps, one under another: a phone is tall. */
    private fun flow(steps: List<String>): Picture {
        val lines = steps.map { wrap(it, 24) }
        val w = 110f
        val shapes = ArrayList<Shape>()
        var y = 6f
        lines.forEachIndexed { i, l ->
            val h = l.size * 8f + 8f
            val p = Pen(0f)
            p.rect(8f, y, w - 16f, h)
            l.forEachIndexed { n, t -> p.words(w / 2, y + 10f + n * 8f, 7f, t) }
            y += h
            if (i < lines.lastIndex) { p.line(w / 2, y, w / 2, y + 11f); p.line(w / 2 - 3f, y + 8f, w / 2, y + 11.5f, w / 2 + 3f, y + 8f); y += 12f }
            shapes += p.out
        }
        return Picture(w, y + 6f, shapes)
    }

    // ---------------------------------------------------------------- SVG
    fun svg(p: Picture, ink: String = "#111318", paper: String = "#ffffff"): String = buildString {
        fun n(v: Float) = String.format(java.util.Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.')
        fun col(f: Fill) = when (f) { Fill.NONE -> "none"; Fill.INK -> ink; Fill.PAPER -> paper }
        append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ${n(p.w)} ${n(p.h)}\" width=\"${n(p.w * 8)}\" height=\"${n(p.h * 8)}\">\n")
        append("<rect width=\"100%\" height=\"100%\" fill=\"$paper\"/>\n<g stroke=\"$ink\" stroke-linecap=\"round\" stroke-linejoin=\"round\">\n")
        for (s in p.shapes) when (s) {
            is Shape.Path -> append("<path d=\"${s.d.joinToString(" ") { when (it.op) { 'Z' -> "Z"; 'Q' -> "Q${n(it.cx)} ${n(it.cy)} ${n(it.x)} ${n(it.y)}"; else -> "${it.op}${n(it.x)} ${n(it.y)}" } }}\" fill=\"${col(s.fill)}\" stroke-width=\"${n(s.width)}\"/>\n")
            is Shape.Circle -> append("<circle cx=\"${n(s.x)}\" cy=\"${n(s.y)}\" r=\"${n(s.r)}\" fill=\"${col(s.fill)}\" stroke-width=\"${n(if (s.fill == Fill.INK) 0.4f else s.width)}\"/>\n")
            is Shape.Words -> append("<text x=\"${n(s.x)}\" y=\"${n(s.y)}\" font-family=\"sans-serif\" font-size=\"${n(s.size)}\" text-anchor=\"middle\" fill=\"$ink\" stroke=\"none\">${s.text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")}</text>\n")
        }
        append("</g>\n</svg>\n")
    }
}
