// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A chat or a story as one Markdown document: readable anywhere, editable in anything.
 *
 *  A story uses the same headings as Phosphor on the computer (phosphor/story.py there),
 *  so one begun on the phone loads in Phosphor's character box, and one from the computer
 *  imports here. The file is the only link between the two: nothing is sent. */
object Handoff {
    data class Story(val character: Character, val memory: String, val messages: List<Msg>)

    fun fileName(title: String, now: Date = Date()): String {
        val slug = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFKD).lowercase(Locale.ROOT)
            .replace(Regex("\\p{M}+"), "").replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(48).trim('-')
        return slug.ifBlank { "chat" } + "-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.ROOT).format(now) + ".md"
    }

    /** A line that would read as one of the document's own headings or turns is moved in by
     *  a space: it looks the same, and the document still reads back whole. */
    private fun body(s: String) = s.trim().lines().joinToString("\n") {
        if (it.startsWith("# ") || it.startsWith("## ") || TURN.matches(it)) " $it" else it
    }

    fun story(c: Character, memory: String, messages: List<Msg>, now: Date = Date()): String = buildString {
        append("# ${c.name}: a story, ${SimpleDateFormat("dd MMMM yyyy", Locale.ENGLISH).format(now)}\n\n")
        append("- Mode: role-play\n- You play: (the writer)\n- Character: ${c.name}\n\n")
        append("<!-- A Phosphor character card. Edit anything; Phosphor reads the headings. -->\n\n")
        fun part(heading: String, text: String) = append("## $heading\n\n${body(Characters.fill(text, c.name))}\n\n")
        part("Who they are", c.about)
        part("How they talk", c.examples)
        part("Scene", c.scene)
        part("You", c.you)
        part("Opening line", c.greeting)
        part("Story so far", memory)
        append("## Transcript\n\n")
        // the opening line has its own heading: not said twice
        val said = if (messages.firstOrNull()?.role == "assistant" &&
            messages.first().content.trim() == Characters.fill(c.greeting, c.name)) messages.drop(1) else messages
        append(turns(said, c.name))
    }.trimEnd() + "\n"

    fun chat(title: String, who: String, messages: List<Msg>, now: Date = Date()): String =
        "# $title\n\n- From: Phosphor U, on this phone\n- Personality: $who\n- Saved: " +
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(now) + "\n\n## Transcript\n\n" + turns(messages, who).trimEnd() + "\n"

    private fun turns(messages: List<Msg>, who: String) = buildString {
        for (m in messages) if (m.content.isNotBlank())
            append("**${if (m.role == "user") "You" else who}:** ${body(m.content)}\n\n")
    }

    private val TURN = Regex("""^\*\*(.+?):\*\*\s?(.*)$""")
    private val META = Regex("""^\s*[-*]\s*(Mode|You play|Character)\s*:\s*(.*?)\s*$""", RegexOption.IGNORE_CASE)

    /** A Phosphor card, or a whole story, from its Markdown; null when it isn't one. */
    fun parse(text: String, id: String): Story? {
        val clean = text.replace("\r\n", "\n").replace(Regex("(?s)<!--.*?-->"), "")
        var title = ""
        var name = ""
        var youName = ""
        var section: String? = null
        val parts = LinkedHashMap<String, StringBuilder>()
        for (line in clean.split("\n")) {
            if (line.startsWith("# ") && title.isEmpty() && section == null) { title = line.drop(2).trim(); continue }
            if (line.startsWith("## ")) { section = line.drop(3).trim().lowercase(); continue }
            val s = section
            if (s == null) {
                META.matchEntire(line)?.let {
                    when (it.groupValues[1].lowercase()) {
                        "character" -> name = it.groupValues[2]
                        "you play" -> youName = it.groupValues[2].takeUnless { v -> v.startsWith("(") }.orEmpty()
                    }
                }
            } else parts.getOrPut(s) { StringBuilder() }.append(line).append('\n')
        }
        if (parts.keys.none { it == "who they are" || it == "scene" || it == "opening line" }) return null
        name = name.ifBlank { title }.ifBlank { return null }
        fun part(h: String) = parts[h]?.toString()?.trim().orEmpty()
        fun joined(vararg p: Pair<String, String>) = p.filter { it.second.isNotBlank() }.joinToString("\n\n") { it.first + it.second }
        val c = Character(id = id, name = name,
            about = joined("" to part("who they are"), "What they want: " to part("what they want"),
                           "What they never do: " to part("what they never do")),
            scene = joined("" to part("world"), "" to part("scene")),
            you = joined("" to youName, "" to part("you")),
            greeting = part("opening line"), examples = part("how they talk"))
        val you = setOf("you", "user", youName.lowercase())
        val msgs = ArrayList<Msg>()
        for (line in parts["transcript"]?.lines().orEmpty()) {
            val m = TURN.matchEntire(line)
            if (m != null) msgs += Msg(if (m.groupValues[1].trim().lowercase() in you) "user" else "assistant", m.groupValues[2])
            else if (msgs.isNotEmpty()) msgs[msgs.size - 1] = msgs.last().copy(content = msgs.last().content + "\n" + line)
        }
        return Story(c, part("story so far"), msgs.map { it.copy(content = it.content.trim()) }.filter { it.content.isNotEmpty() })
    }
}
