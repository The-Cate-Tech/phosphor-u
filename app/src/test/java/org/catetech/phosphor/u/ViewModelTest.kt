// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Settings
import org.catetech.phosphor.u.data.Store
import org.catetech.phosphor.u.engine.ChatEngine
import org.catetech.phosphor.u.engine.GenOptions
import org.catetech.phosphor.u.engine.GenResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.Semaphore

/** The app's own logic, whole, with a stand-in for the model: it says a word each time the
 *  test lets it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ViewModelTest {
    private class Fake : ChatEngine {
        val go = Semaphore(0)
        @Volatile var stopped = false
        @Volatile var asked: List<Msg> = emptyList()
        @Volatile var begun = 0
        var words = 3
        var end = "eos"
        override val name = "fake"
        override fun load(model: ModelFile, settings: Settings, cacheDir: String): String? = null
        override fun describe() = "fake"
        override fun thinks() = false
        override fun generate(chatId: String, system: String, history: List<Msg>, opts: GenOptions, onPiece: (String, String) -> Unit): GenResult {
            stopped = false; asked = history; begun++
            for (i in 1..words) {
                go.acquire()
                if (stopped) return GenResult("stopped", genTokens = i - 1)
                onPiece("answer", "w$i ")
            }
            return GenResult(end, genTokens = words)
        }
        override fun stop() { stopped = true; go.release() }
        override fun unload() {}
    }

    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val fake = Fake()
    private lateinit var store: Store

    @Before fun fresh() {
        app.filesDir.deleteRecursively(); app.filesDir.mkdirs()
        store = Store(app.filesDir)
        File(store.modelsDir, "m.gguf").writeText("GGUF")
        store.save(Settings(model = "m.gguf"))
    }

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!ok()) {
            shadowOf(Looper.getMainLooper()).idle()
            if (System.currentTimeMillis() > end) throw AssertionError("never: $what")
            Thread.sleep(5)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun ready() = UViewModel(app, null) { fake }.also { vm -> until("loaded") { vm.state.value.loaded != null } }
    private fun UViewModel.finish() { fake.go.release(50); until("answered") { state.value.live == null }; fake.go.drainPermits() }
    private fun stored(id: String, ok: (Chat) -> Boolean) = until("stored") { store.chat(id)?.let(ok) == true }

    @Test fun aQuestionIsAnsweredAndKept() {
        val vm = ready()
        vm.newChat("assistant"); assertTrue(vm.send("Hello there")); vm.finish()
        val c = vm.state.value.chat!!
        assertEquals(listOf("Hello there", "w1 w2 w3"), c.messages.map { it.content }); assertEquals("Hello there", c.title)
        stored(c.id) { it.messages.size == 2 }
    }

    @Test fun whatYouChangeWhileItAnswersIsKept() {  // the answer's save put the old story memory back
        val vm = ready()
        vm.startScene(vm.state.value.characters.first())
        vm.send("Go in."); until("begun") { fake.begun == 1 }
        vm.setMemory("We found the log."); vm.renameChat(vm.state.value.chat!!, "The Low Tide")
        val id = vm.state.value.chat!!.id
        vm.go("chats"); vm.newChat("assistant")
        vm.finish()
        stored(id) { it.messages.size == 3 && it.memory == "We found the log." && it.title == "The Low Tide" }
    }

    @Test fun stoppedBeforeAWordThenAskedAgain() {
        val vm = ready()
        vm.newChat("assistant"); vm.send("First"); vm.stop(); vm.finish()
        assertEquals(1, vm.state.value.chat!!.messages.size); assertNull(vm.state.value.error)
        vm.send("Second"); vm.finish()
        assertEquals(listOf("user", "user", "assistant"), vm.state.value.chat!!.messages.map { it.role })
        assertFalse(vm.state.value.chat!!.messages.last().stopped)
    }

    @Test fun tryAgainKeepsTheOldAnswerUntilThereIsANewOne() {
        val vm = ready()
        vm.newChat("assistant"); vm.send("Q"); vm.finish()
        vm.tryAgain(); until("begun") { fake.begun == 2 }; vm.stop(); vm.finish()
        assertEquals("w1 w2 w3", vm.state.value.chat!!.messages.last().content)
        fake.words = 1; vm.tryAgain(); vm.finish()
        assertEquals(listOf("Q", "w1"), vm.state.value.chat!!.messages.map { it.content })
        assertEquals(1, fake.asked.size)
    }

    @Test fun anAnswerThatRanOutSaysSoAndGoesOn() {
        val vm = ready(); fake.end = "length"
        vm.newChat("assistant"); vm.send("Tell me"); vm.finish()
        assertEquals("length", vm.state.value.chat!!.messages.last().cut); assertNull(vm.state.value.error)
        fake.end = "eos"; vm.goOn(); vm.finish()
        assertEquals(4, vm.state.value.chat!!.messages.size)
    }

    @Test fun editingTheLastMessagePutsItBackInTheBox() {
        val vm = ready()
        vm.newChat("assistant"); vm.send("Teh question"); vm.finish()
        val id = vm.state.value.chat!!.id
        stored(id) { it.messages.size == 2 }
        vm.editLast()
        assertEquals("Teh question", vm.draftsState.value[id]); assertTrue(vm.state.value.chat!!.messages.isEmpty())
        assertEquals(2, store.chat(id)!!.messages.size)  // still there until the new one is sent
    }

    @Test fun aModelThatEndedTheAppIsNotLoadedAgainByItself() {
        store.markLoading("m.gguf")
        val vm = UViewModel(app, null) { fake }
        until("told") { vm.state.value.error != null }
        assertNull(vm.state.value.loaded); assertTrue(vm.state.value.error!!.contains("closed while it was loading"))
        vm.dismissError(); vm.load(vm.state.value.models.first()); until("loaded") { vm.state.value.loaded != null }
        assertNull(store.wasLoading())
    }

    @Test fun sharedTextIsOnlyADraft() {
        val vm = ready()
        vm.receive("  something from another app "); shadowOf(Looper.getMainLooper()).idle()
        assertEquals("something from another app", vm.draftsState.value[vm.state.value.chat!!.id])
        assertEquals(0, fake.begun); assertNotNull(vm.state.value.chat)
    }

    @Test fun nothingIsAskedWithoutAModel() {
        File(store.modelsDir, "m.gguf").delete()
        val vm = UViewModel(app, null) { fake }
        until("started") { vm.state.value.settings.model == "m.gguf" }
        vm.newChat("assistant"); assertFalse(vm.send("Hello")); assertTrue(vm.state.value.error!!.contains("No model"))
        vm.dismissError(); vm.listen(); assertFalse(vm.state.value.listening)  // no recording that can't be answered
    }
}
