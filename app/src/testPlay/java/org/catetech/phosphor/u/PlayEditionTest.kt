// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.catetech.phosphor.u.data.Catalog
import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Settings
import org.catetech.phosphor.u.data.Store
import org.catetech.phosphor.u.engine.ChatEngine
import org.catetech.phosphor.u.engine.GenOptions
import org.catetech.phosphor.u.engine.GenResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** What only the Play Edition does: its own model list, its rules on every prompt, and a way
 *  to flag an answer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PlayEditionTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val systems = ArrayList<String>()
    private val fake = object : ChatEngine {
        override val name = "fake"
        override fun load(model: ModelFile, settings: Settings, cacheDir: String): String? = null
        override fun describe() = "fake"
        override fun thinks() = false
        override fun generate(chatId: String, system: String, history: List<Msg>, opts: GenOptions, onPiece: (String, String) -> Unit): GenResult {
            synchronized(systems) { systems += system }; onPiece("answer", "Something rude."); return GenResult("eos", genTokens = 2)
        }
        override fun stop() {}
        override fun unload() {}
    }
    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) { shadowOf(Looper.getMainLooper()).idle(); if (System.currentTimeMillis() > end) throw AssertionError("never: $what"); Thread.sleep(5) }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun itIsThePlayEditionWithItsOwnId() {
        assertTrue(Edition.PLAY); assertEquals("Play Edition", Edition.NAME)
        assertEquals("org.catetech.phosphor.u.play", BuildConfig.APPLICATION_ID)
        // the address given to Google Play for the privacy policy is this edition's own repository
        assertEquals("https://github.com/The-Cate-Tech/phosphor-u-play/blob/main/PRIVACY.md", Edition.PRIVACY_URL)
    }

    @Test fun noModelItOffersHasItsRefusalsRemoved() {
        assertTrue(Catalog.entries.isNotEmpty()); assertEquals(1, Catalog.entries.count { it.starter })
        for (e in Catalog.entries) {
            val all = (e.name + " " + e.repo + " " + e.file + " " + e.about).lowercase()
            for (w in listOf("heretic", "uncensored", "abliterat")) assertFalse("${e.name}: $w", all.contains(w))
            if (e.gated) continue  // one you fetch yourself, signed in at Hugging Face: the app downloads nothing for it
            assertEquals("${e.name} is pinned to a commit", 40, e.revision.length); assertEquals("${e.name} has its checksum", 64, e.sha256.orEmpty().length)
        }
    }

    @Test fun everyPromptCarriesItsLineAndAnAnswerCanBeFlagged() {
        app.filesDir.deleteRecursively(); app.filesDir.mkdirs()
        val store = Store(app.filesDir)
        File(store.modelsDir, "m.gguf").writeText("GGUF"); store.save(Settings(model = "m.gguf"))
        val vm = UViewModel(app, null) { fake }
        until("loaded") { vm.state.value.loaded != null && vm.state.value.started }
        vm.newChat("assistant"); vm.send("say something"); until("answered") { vm.state.value.live == null }
        assertTrue(systems.last(), systems.last().endsWith(Edition.GUARD))
        vm.startScene(vm.state.value.characters.first()); vm.send("hello"); until("answered") { vm.state.value.live == null }
        assertTrue("a story too", systems.last().endsWith(Edition.GUARD))
        vm.tools.assistOpen(); vm.tools.assistAsk("why?"); until("answered") { vm.tools.state.value.assist?.working == false }
        assertTrue("and the assistant", systems.last().endsWith(Edition.GUARD))

        val at = vm.state.value.chat!!.messages.lastIndex
        vm.report(at, "Hateful or harassing")
        assertEquals("Hateful or harassing", vm.state.value.chat!!.messages[at].reported)
        until("kept") { store.reports().size == 1 }
        val r = store.reports()[0]
        assertEquals("Something rude.", r.answer); assertEquals("hello", r.asked); assertEquals(vm.state.value.loaded!!.name, r.model)
        until("saved with the chat") { store.chat(vm.state.value.chat!!.id)?.messages?.get(at)?.reported == "Hateful or harassing" }
        vm.deleteReport(r.id); until("gone") { store.reports().isEmpty() }
        vm.unreport(at); assertEquals("", vm.state.value.chat!!.messages[at].reported)
    }
}
