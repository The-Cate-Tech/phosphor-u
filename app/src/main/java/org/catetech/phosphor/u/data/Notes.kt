// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import kotlinx.serialization.Serializable
import org.catetech.phosphor.u.engine.approxTokens

/** A brain dump: what you said, word for word, and what the model made of it. */
@Serializable data class Note(
    val id: String, val title: String = "", val said: String = "", val text: String = "",
    val created: Long = System.currentTimeMillis(), val updated: Long = System.currentTimeMillis())

object Notes {
    const val SYSTEM = "You sort spoken notes. You get a transcript of someone thinking out loud, and put each thing they said " +
        "in one place only. Use only what they said. Leave out filler. Keep names, numbers and dates as they were said."

    fun ask(part: String, n: Int, of: Int) =
        (if (of > 1) "Part $n of $of of the transcript:\n" else "") + "<text>\n$part\n</text>\n\nAnswer in this form:\n" +
        "TITLE: what it's about, in two to six words\nTO DO:\n- each thing they need to do, one per line, or \"none\"\nDATES:\n" +
        "- each date or time with what happens then, or \"none\"\nNOTES:\n- everything else they said, one per line, or \"none\""

    data class Sorted(val title: String = "", val notes: List<String> = emptyList(),
                      val todo: List<String> = emptyList(), val dates: List<String> = emptyList()) {
        val empty get() = notes.isEmpty() && todo.isEmpty() && dates.isEmpty()
        operator fun plus(o: Sorted) = Sorted(title.ifBlank { o.title }, join(notes, o.notes), join(todo, o.todo), join(dates, o.dates))
        private fun join(a: List<String>, b: List<String>) = (a + b).distinctBy { it.lowercase().filter(Char::isLetterOrDigit) }
    }

    /** The model likes to say a thing twice, and with nothing to list it may copy its own
     *  instructions. Anything with hardly a word of what was said goes. A note that repeats a
     *  task takes its place when it says more ("before Saturday"), and goes when it doesn't. */
    fun check(s: Sorted, said: String): Sorted {
        val spoken = Docs.terms(said).toSet()
        val filler = setOf("need", "i'm", "got", "think", "thing", "lik", "just", "okay")
        fun words(i: String) = Docs.terms(i).toSet() - filler
        fun real(i: String): Boolean { val t = words(i); return t.isNotEmpty() && t.count { it in spoken } * 2 >= t.size }
        fun shared(a: Set<String>, b: Set<String>) = a.count { it in b }
        val todo = s.todo.filter(::real).toMutableList()
        val dates = s.dates.filter(::real)
        val notes = s.notes.filter(::real).filter { n ->
            val w = words(n)
            val at = todo.indices.firstOrNull { i -> val t = words(todo[i]); shared(t, w) * 10 >= minOf(t.size, w.size) * 6 && shared(t, w) >= 2 }
            if (at != null && w.size > words(todo[at]).size) todo[at] = n
            at == null && dates.none { shared(w, words(it)) * 10 >= w.size * 6 }
        }
        return s.copy(todo = todo.distinct(), dates = dates + lostDates(said, todo + dates + notes), notes = notes)
    }

    /** The lines of a sorted dump that name a day (today or later), with the day: for the calendar. */
    fun dated(text: String, today: java.time.LocalDate = java.time.LocalDate.now(), locale: java.util.Locale = java.util.Locale.getDefault()): List<Pair<String, java.time.LocalDate>> =
        text.lines().mapNotNull { l ->
            val what = l.trim().removePrefix("- [ ] ").removePrefix("- [x] ").removePrefix("- ").trim()
            if (what.isEmpty() || what.startsWith("#")) null else Instant.dateIn(what, today, locale)?.let { what to it }
        }.distinctBy { it.first.lowercase() }.take(8)

    private const val DAYS = "monday|tuesday|wednesday|thursday|friday|saturday|sunday"
    private const val MONTHS = "january|february|april|june|july|august|september|october|november|december|(?<=in |on |by |of |this |next |last )march|(?<=in |on |by |this |next |last )may(?= \\w*(?:\\d|first|second|third|th)\\b)"
    private val WHEN = Regex("\\b($DAYS|$MONTHS|tomorrow|tonight|next (?:week|month|year)|\\d{1,2}/\\d{1,2}|\\d{1,2}(?:st|nd|rd|th)|\\d{1,2}(?::\\d\\d)? ?(?:am|pm|a\\.m\\.|p\\.m\\.|o'clock))", RegexOption.IGNORE_CASE)

    /** A date you spoke that's nowhere in the model's list is the worst thing it can lose
     *  (Gemma 4 E2B dropped a recital): it goes in as you said it. */
    private fun lostDates(said: String, kept: List<String>): List<String> {
        val all = kept.joinToString("\n").lowercase()
        return said.split(Regex("(?<=[.!?])\\s+|\\n+")).filter { s -> WHEN.findAll(s).any { it.value.lowercase() !in all } }.map { s ->
            if (s.length <= 200) s.trim() else WHEN.find(s)!!.range.let { "…" + s.substring(maxOf(0, it.first - 90), minOf(s.length, it.last + 90)).trim() + "…" }
        }
    }

    /** What you said, in parts the model can read with room to answer; cut between sentences. */
    fun parts(said: String, context: Int): List<String> {
        val room = maxOf((context - 300) / 2, 300)
        val out = ArrayList<String>()
        val now = StringBuilder()
        fun flush() { if (now.isNotBlank()) out += now.toString().trim(); now.clear() }
        for (s in said.trim().split(Regex("(?<=[.!?])\\s+|\\n+"))) {
            for (piece in s.chunked(room * 3)) {  // someone who never pauses still gets cut
                if (approxTokens(now.toString()) + approxTokens(piece) > room) flush()
                now.append(piece).append(' ')
            }
        }
        flush()
        return out
    }

    /** Reads the model's answer, forgiving about how it wrote the headings. */
    fun parse(answer: String): Sorted {
        var title = ""
        val lists = mapOf("notes" to ArrayList<String>(), "todo" to ArrayList(), "dates" to ArrayList())
        var at = "notes"
        for (raw in answer.lines()) {
            val line = raw.trim().trim('*', '#', ' ').trim()
            if (line.isEmpty()) continue
            val head = Regex("^(title|notes?|to[ -]?dos?|to-do list|tasks?|dates?)\\s*\\**\\s*:\\**\\s*(.*)$", RegexOption.IGNORE_CASE).find(line)
            var rest = line
            // "- Date: Friday" inside a list isn't a heading
            if (head != null && !Regex("^([-•]|\\d+[.)])\\s").containsMatchIn(raw.trim())) {
                val h = head.groupValues[1].lowercase()
                rest = head.groupValues[2].trim()
                when {
                    h == "title" -> { title = rest.trim('"', '*', ' '); continue }
                    h.startsWith("note") -> at = "notes"
                    h.startsWith("to") || h.startsWith("task") -> at = "todo"
                    else -> at = "dates"
                }
            }
            val item = rest.replace(Regex("^([-•*]|\\d+[.)])\\s*(\\[[ xX]?]\\s*)?"), "").trim()
            if (item.isEmpty() || Regex("^\\W*(none|n/?a|nothing|empty|no (tasks|dates|notes)( mentioned)?)\\W*$", RegexOption.IGNORE_CASE).matches(item)) continue
            if (Regex("^\\W*(none|nothing)\\b.{0,30}$", RegexOption.IGNORE_CASE).matches(item)) continue
            lists[at]!! += item
        }
        return Sorted(title, lists["notes"]!!, lists["todo"]!!, lists["dates"]!!)
    }

    fun write(s: Sorted) = buildString {
        fun part(name: String, items: List<String>, mark: String) {
            if (items.isEmpty()) return
            if (isNotEmpty()) append("\n")
            append("## $name\n\n")
            items.forEach { append(mark).append(it).append('\n') }
        }
        part("To do", s.todo, "- [ ] ")
        part("Dates", s.dates, "- ")
        part("Notes", s.notes, "- ")
    }.trim()

    fun markdown(n: Note) = "# ${n.title.ifBlank { "Brain dump" }}\n\n" +
        (if (n.text.isNotBlank()) n.text.trim() + "\n\n## What I said\n\n" else "") + n.said.trim() + "\n"
}
