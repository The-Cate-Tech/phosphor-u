// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.voice

/** Streamed answer text, cut into what the voice should say: whole sentences, no code
 *  blocks, no markdown marks or emoji, and nothing so long that the voice falls silent
 *  while it works on it. One thread at a time (Speaker locks it). */
class SpeechText {
    private val pending = StringBuilder()
    private var inCode = false

    fun feed(piece: String): List<String> {
        pending.append(piece)
        val out = ArrayList<String>()
        while (true) {
            val fence = pending.indexOf("```")
            if (inCode) {
                if (fence < 0) {  // code isn't read out; keep only what could be half a fence
                    if (pending.length > 2) pending.delete(0, pending.length - 2)
                    return out
                }
                pending.delete(0, fence + 3)
                inCode = false
                continue
            }
            val m = END.find(pending)
            if (fence >= 0 && (m == null || m.range.first >= fence)) {
                out += lines(pending.substring(0, fence))
                pending.delete(0, fence + 3)
                inCode = true
                continue
            }
            if (m == null) {
                if (pending.length <= MAX) return out
                val at = cut(pending)  // a run-on: say the first part of it now
                out += lines(pending.substring(0, at))
                pending.delete(0, at)
                continue
            }
            out += lines(pending.substring(0, m.range.last + 1))
            pending.delete(0, m.range.last + 1)
        }
    }

    fun finish(): List<String> {
        val rest = if (inCode) "" else pending.toString()
        clear()
        return lines(rest)
    }

    fun clear() { pending.clear(); inCode = false }

    private fun lines(text: String): List<String> {
        var t = say(text)
        if (t.none { it.isLetterOrDigit() }) return emptyList()
        val out = ArrayList<String>()
        while (t.length > MAX) { val at = cut(t); out += t.substring(0, at).trim(); t = t.substring(at).trim() }
        if (t.isNotEmpty()) out += t
        return out
    }

    companion object {
        private const val MAX = 280
        // an end only when something follows it, so "3." waiting for "14" isn't one
        private val END = Regex("""[.!?…]+["'”’)\]*_]*\s|\n\s*\n|:\s*\n""")

        fun say(text: String) = text.replace(Regex("""\s*\[\d{1,2}(?:, ?\d{1,2})*](?!\()"""), "")  // [2]: which passage of a file
            .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
            .replace(Regex("""[*_`#>|~]"""), "").replace(Regex("""\p{So}|\p{Cs}|\uFE0F|\u200D"""), "")
            .replace(Regex("""\s+"""), " ").trim()

        private fun cut(t: CharSequence): Int {
            val head = t.substring(0, MAX)
            val soft = head.lastIndexOfAny(charArrayOf(',', ';', ':', '\n'))
            if (soft > MAX / 3) return soft + 1
            val space = head.lastIndexOf(' ')
            return if (space > MAX / 3) space + 1 else MAX
        }
    }
}
