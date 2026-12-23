// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/** The little Markdown that chat models write, and no more: headings, lists, bold, italics,
 *  `code` and code blocks. Anything else shows as it was written. No links are opened and
 *  nothing is fetched. */
sealed interface Block {
    data class Words(val text: AnnotatedString, val heading: Boolean = false, val bullet: String = "",
                     val indent: Int = 0) : Block
    data class Code(val text: String) : Block
}

private val BULLET = Regex("""^(\s*)[-*•+]\s+(.*)$""")
private val NUMBER = Regex("""^(\s*)(\d{1,3}[.)])\s+(.*)$""")
private val HEADING = Regex("""^#{1,6}\s+(.*?)\s*#*$""")
private val INLINE = Regex("""`([^`\n]+)`|\*\*(?=\S)(.+?)(?<=\S)\*\*|(?<![\w*])\*(?=[^\s*])([^*\n]+?)(?<=[^\s*])\*(?![\w*])|(?<!\w)_(?=[^\s_])([^_\n]+?)(?<=[^\s_])_(?!\w)""")

fun blocks(text: String): List<Block> {
    val out = ArrayList<Block>()
    val para = StringBuilder()
    var code: StringBuilder? = null
    fun flush() { if (para.isNotBlank()) out += Block.Words(inline(para.toString().trim('\n'))); para.clear() }
    for (line in text.split("\n")) {
        val c = code
        if (line.trimStart().startsWith("```")) {
            if (c == null) { flush(); code = StringBuilder() }
            else { out += Block.Code(c.toString().trimEnd('\n')); code = null }
            continue
        }
        if (c != null) { c.append(line).append('\n'); continue }
        val h = HEADING.matchEntire(line)
        val b = BULLET.matchEntire(line)
        val n = NUMBER.matchEntire(line)
        when {
            line.isBlank() -> flush()
            h != null -> { flush(); out += Block.Words(inline(h.groupValues[1]), heading = true) }
            b != null -> { flush(); out += Block.Words(inline(b.groupValues[2]), bullet = "•", indent = b.groupValues[1].length / 2) }
            n != null -> { flush(); out += Block.Words(inline(n.groupValues[3]), bullet = n.groupValues[2], indent = n.groupValues[1].length / 2) }
            else -> { if (para.isNotEmpty()) para.append('\n'); para.append(line) }
        }
    }
    flush()
    code?.let { if (it.isNotBlank()) out += Block.Code(it.toString().trimEnd('\n')) }  // still being written
    return out
}

fun inline(s: String): AnnotatedString = buildAnnotatedString {
    var at = 0
    for (m in INLINE.findAll(s)) {
        append(s.substring(at, m.range.first))
        val (code, bold, star, under) = m.destructured
        when {
            code.isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Modern.input)) { append(code) }
            bold.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(inline(bold)) }
            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(star.ifEmpty { under }) }
        }
        at = m.range.last + 1
    }
    append(s.substring(at))
}
