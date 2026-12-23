// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Personas
import org.catetech.phosphor.u.data.Store
import org.catetech.phosphor.u.engine.LlamaEngine
import org.catetech.phosphor.u.engine.ThinkSplitter
import org.catetech.phosphor.u.engine.fitHistory
import org.catetech.phosphor.u.voice.Ears
import org.catetech.phosphor.u.data.Characters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun split(vararg pieces: String): Pair<String, String> {
        val t = StringBuilder(); val a = StringBuilder()
        val s = ThinkSplitter { kind, text -> (if (kind == "thought") t else a).append(text) }
        pieces.forEach(s::feed)
        s.flush()
        return t.toString() to a.toString()
    }

    @Test fun thinkTagsSplitEvenWhenCutAcrossPieces() {
        assertEquals("hmm" to "Paris", split("<think>hmm</think>\nParis"))
        assertEquals("a b" to "Answer.", split("<thi", "nk>a ", "b</th", "ink>", "Answer."))
        assertEquals("" to "No tags at all.", split("No tags ", "at all."))
        // a "<" that turns out not to be a tag is not swallowed
        assertEquals("" to "1 < 2 and <b>", split("1 <", " 2 and <b>"))
    }

    @Test fun theNewestMessagesThatFitAreKept() {
        val long = "word ".repeat(400)  // ~570 tokens each
        val h = (1..10).flatMap { listOf(Msg("user", "$it $long"), Msg("assistant", "a$it $long")) } +
            Msg("user", "the question")
        val fit = fitHistory(h, "be brief", context = 2048, maxTokens = 512)
        assertEquals("the question", fit.messages.last().content)
        assertEquals("user", fit.messages.first().role)  // never starts with an orphaned answer
        assertTrue(fit.messages.size in 2..4)
        // a single message larger than the context is still sent (the engine says it's too long)
        assertEquals(1, fitHistory(listOf(Msg("user", "x".repeat(50_000))), "", 2048, 512).messages.size)
    }

    @Test fun theEngineSaysHowItEnded() {
        val r = LlamaEngine.parseResult("eos|37|120|42|0.5|3.0")
        assertEquals("eos", r.stop); assertEquals(42, r.genTokens); assertEquals(120, r.reused)
        assertTrue(r.summary().startsWith("14.0 tok/s · 42 tokens"))
        assertTrue(LlamaEngine.parseResult("context|0|0|0|0|0").error.contains("longer than"))
    }

    @Test fun modelFilesAreKnownByTheirEnding() {
        assertEquals("gguf", Store.kindOf("Qwen3-4B-Q4_K_M.gguf"))
        assertEquals("litertlm", Store.kindOf("gemma3-1b-it-int4.litertlm"))
        assertEquals(null, Store.kindOf("notes.txt"))
    }

    @Test fun builtInPersonalitiesHaveUniqueIds() {
        val ids = Personas.builtIn.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(Personas.builtIn.first().id == "assistant")
    }

    @Test fun titlesAreCutAtAWord() {
        assertEquals("short one", UViewModel.titleFrom("short one\nsecond line"))
        assertTrue(UViewModel.titleFrom("a ".repeat(40)).endsWith("…"))
    }
}

class CatalogTest {
    @Test fun theStarterIsPinnedAndFirst() {
        val s = org.catetech.phosphor.u.data.Catalog.starter
        assertEquals(s, org.catetech.phosphor.u.data.Catalog.entries.first())
        assertEquals(64, s.sha256!!.length)
        assertTrue(s.url.startsWith("https://huggingface.co/") && !s.gated)
    }

    @Test fun catalogFilesAreUnique() {
        val files = org.catetech.phosphor.u.data.Catalog.entries.map { it.file }
        assertEquals(files.size, files.toSet().size)
    }

    @Test fun sha256OfAFile() {
        val f = java.io.File.createTempFile("phosphor-u", ".bin")
        f.writeText("abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                     org.catetech.phosphor.u.data.Downloader.sha256Of(f))
        f.delete()
    }

    @Test fun nearSilenceIsNotWords() {
        assertEquals("", Ears.clean("[BLANK_AUDIO]"))
        assertEquals("", Ears.clean(" . "))
        assertEquals("", Ears.clean("(wind blowing) a"))
        assertEquals("Turn it up.", Ears.clean("Turn it up."))
        assertEquals("ok", Ears.clean("ok"))
    }

    @Test fun characterCardsAreRead() {
        // V2: the card in "data"
        val v2 = """{"spec":"chara_card_v2","data":{"name":"Iris","description":"A lighthouse keeper.",
            "personality":"Calm.","scenario":"A storm.","first_mes":"You made it, {{user}}.","mes_example":""}}"""
        val c = Characters.parseCard(v2.toByteArray(), "x")!!
        assertEquals("Iris", c.name)
        assertEquals("A lighthouse keeper.\n\nCalm.", c.about)
        assertEquals("A storm.", c.scene)
        // V1: at the top
        assertEquals("Bo", Characters.parseCard("""{"name":"Bo","description":"d"}""".toByteArray(), "y")!!.name)
        // a PNG with the card in a tEXt chunk named "chara"
        val png = java.io.ByteArrayOutputStream().apply {
            write(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10))
            val data = "chara".toByteArray() + byteArrayOf(0) + java.util.Base64.getEncoder().encode(v2.toByteArray())
            write(java.nio.ByteBuffer.allocate(4).putInt(data.size).array()); write("tEXt".toByteArray())
            write(data); write(ByteArray(4))
            write(ByteArray(4)); write("IEND".toByteArray()); write(ByteArray(4))
        }.toByteArray()
        assertEquals("Iris", Characters.parseCard(png, "z")!!.name)
        // not a card
        assertEquals(null, Characters.parseCard("hello".toByteArray(), "n"))
        assertEquals(null, Characters.parseCard("""{"description":"no name"}""".toByteArray(), "n"))
    }

    @Test fun theCharacterPromptHoldsTheStory() {
        val c = Characters.builtIn.first()
        val typed = Characters.prompt(c, "We found the log.", spoken = false)
        assertTrue(typed.contains("You are ${c.name}"))
        assertTrue(typed.contains("We found the log."))
        assertTrue(typed.contains("*asterisks*"))
        assertTrue(Characters.prompt(c, "", spoken = true).contains("no asterisks"))
        val card = Characters.parseCard("""{"name":"Iris","first_mes":"Hi {{user}}, I'm {{char}}."}""".toByteArray(), "x")!!
        assertTrue(Characters.prompt(card, "", false).contains("Hi you, I'm Iris."))
        assertEquals(Characters.builtIn.size, Characters.builtIn.map { it.id }.toSet().size)
        // a card's first line is shown in the chat as it is: no {{user}} left in it
        assertEquals("You made it, you. I'm Iris.", Characters.fill("You made it, {{user}}. I'm {{char}}.", "Iris"))
    }
}
