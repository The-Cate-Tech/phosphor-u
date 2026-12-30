// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.engine

import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Settings

data class GenOptions(val temperature: Float, val topP: Float, val topK: Int = 40,
                      val maxTokens: Int, val thinking: String)

/** How the answer ended, and how fast it was. */
data class GenResult(val stop: String, val promptTokens: Int = 0, val reused: Int = 0,
                     val genTokens: Int = 0, val promptS: Double = 0.0, val genS: Double = 0.0,
                     val error: String = "") {
    fun summary(): String {
        val tps = if (genS > 0) genTokens / genS else 0.0
        return buildString {
            if (genTokens > 0) append("%.1f tok/s · %d tokens".format(tps, genTokens))
            if (promptTokens > 0) append(" · read %d in %.1f s".format(promptTokens, promptS))
            if (reused > 0) append(" · %d remembered".format(reused))
        }
    }
}

/** One engine: llama.cpp for GGUF, LiteRT-LM for .litertlm. One model loaded at a time. */
interface ChatEngine {
    val name: String
    /** null when loaded, else why not, in words. */
    fun load(model: ModelFile, settings: Settings, cacheDir: String): String?
    fun describe(): String
    /** Whether the loaded model thinks (and so whether the levels mean anything). */
    fun thinks(): Boolean
    /** How many tokens it holds, which can be fewer than Settings asks for. */
    fun context(): Int = 4096
    fun generate(chatId: String, system: String, history: List<Msg>, opts: GenOptions,
                 onPiece: (kind: String, text: String) -> Unit): GenResult
    fun stop()
    fun unload()
}

/** What of a conversation the model is given. start: the first of the chat's messages in it. */
data class Fit(val messages: List<Msg>, val start: Int)

/** The conversation that fits the model's context, with room left for the answer; the
 *  oldest messages go first.
 *
 *  They go in blocks, not one each turn: when it's full, it's cut to about half, and then
 *  grows again. Cutting one message every turn would change the start of what the model
 *  reads every turn, and it would read the whole conversation again each time, which on a
 *  phone is a minute's wait. The same chat always cuts at the same places.
 *
 *  Two messages in a row from one side (an answer stopped before its first word leaves
 *  two of yours) are joined: some models' templates, Gemma's among them, refuse them. */
fun fitHistory(history: List<Msg>, system: String, context: Int, maxTokens: Int): Fit {
    if (history.isEmpty()) return Fit(emptyList(), 0)
    // a long "longest answer" mustn't push out the conversation it's about
    val room = minOf(maxTokens, context / 3)
    val budget = maxOf(context - room - 64 - approxTokens(system), 128)
    val cost = history.map { approxTokens(it.content) + 8 }
    var start = 0
    var used = 0
    for (i in history.indices) {
        used += cost[i]
        if (used > budget) while (used > budget * 55 / 100 && start < i) used -= cost[start++]
    }
    // a conversation starts with you: drop a leading answer whose question fell off
    while (start < history.lastIndex && history[start].role == "assistant") start++
    val out = ArrayList<Msg>()
    for (m in history.subList(start, history.size)) {
        val last = out.lastOrNull()
        when {
            m.content.isBlank() -> {}
            last != null && last.role == m.role -> out[out.size - 1] = last.copy(content = last.content + "\n\n" + m.content)
            else -> out += m
        }
    }
    return Fit(out, start)
}

/** About right for English with most tokenizers: 3.5 characters a token. */
fun approxTokens(text: String) = (text.length / 3.5).toInt() + 1
