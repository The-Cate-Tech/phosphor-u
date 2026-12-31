// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import kotlinx.serialization.Serializable
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One thing you've told Phosphor U about yourself. */
@Serializable data class Fact(val id: String, val text: String, val added: Long = System.currentTimeMillis())

/** "About you": a short list you can read and change, given to the model with each chat so
 *  you needn't say it again. It's your own words, kept on the phone; nothing is worked out
 *  about you behind your back. */
object Memory {
    const val MOST = 60          // things kept
    const val LONGEST = 240      // characters each
    private const val ROOM = 1400  // characters given to the model: about a tenth of a 4K context

    fun clean(text: String) = text.trim().replace(Regex("\\s+"), " ").take(LONGEST).trim()

    /** With this added: nothing twice, the newest last. Null when the list is full. */
    fun add(facts: List<Fact>, text: String, id: String): List<Fact>? {
        val t = clean(text).ifEmpty { return facts }
        fun key(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        if (facts.any { key(it.text) == key(t) }) return facts
        return if (facts.size >= MOST) null else facts + Fact(id, t)
    }

    /** A personality's instructions with today's date (a model has no clock) and what you've
     *  told it about yourself: the newest things first, as many as fit in the room. */
    fun frame(base: String, facts: List<Fact>, now: ZonedDateTime? = ZonedDateTime.now(), locale: Locale = Locale.getDefault()): String = buildString {
        append(base.trim())
        if (now != null) {
            if (isNotEmpty()) append("\n\n")
            append("Today is ${now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", locale))}.")
        }
        var room = ROOM
        val fit = facts.asReversed().takeWhile { room -= it.text.length + 3; room >= 0 }.asReversed()
        if (fit.isNotEmpty()) {
            if (isNotEmpty()) append("\n\n")
            append("What the person you're talking to has told you about themselves. Use it when it helps; don't recite it:\n")
            fit.forEach { append("- ").append(it.text).append('\n') }
        }
    }.trim()
}
