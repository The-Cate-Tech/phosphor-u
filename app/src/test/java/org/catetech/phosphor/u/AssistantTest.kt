// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.app.KeyguardManager
import android.net.Uri
import android.os.Looper
import android.os.PowerManager
import android.provider.AlarmClock
import androidx.test.core.app.ApplicationProvider
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Settings
import org.catetech.phosphor.u.data.Store
import org.catetech.phosphor.u.data.Vault
import org.catetech.phosphor.u.engine.ChatEngine
import org.catetech.phosphor.u.engine.GenOptions
import org.catetech.phosphor.u.engine.GenResult
import kotlinx.coroutines.launch
import org.catetech.phosphor.u.ui.Home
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.ZoneId
import java.util.concurrent.Semaphore

/** 0.22.0: what the app answers itself, what it remembers, the assistant window, the lock and
 *  the locked backup, with a stand-in for the model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AssistantTest {
    private class Fake : ChatEngine {
        val systems = ArrayList<String>()
        val asked = ArrayList<String>()
        var gate: Semaphore? = null
        @Volatile var stopped = false
        override val name = "fake"
        override fun load(model: ModelFile, settings: Settings, cacheDir: String): String? = null
        override fun describe() = "fake"
        override fun thinks() = false
        override fun generate(chatId: String, system: String, history: List<Msg>, opts: GenOptions, onPiece: (String, String) -> Unit): GenResult {
            stopped = false
            synchronized(systems) { systems += system; asked += history.last().content }
            for (w in listOf("From ", "the ", "model.")) { gate?.acquire(); if (stopped) return GenResult("stopped"); onPiece("answer", w) }
            return GenResult("eos", genTokens = 3)
        }
        override fun stop() { stopped = true; gate?.release(100) }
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
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) {
            shadowOf(Looper.getMainLooper()).idle()
            if (System.currentTimeMillis() > end) throw AssertionError("never: $what")
            Thread.sleep(5)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }
    private fun ready() = UViewModel(app, null) { fake }.also { vm -> until("loaded") { vm.state.value.loaded != null && vm.state.value.started } }
    private fun bare(): UViewModel {  // a phone with no model at all
        File(store.modelsDir, "m.gguf").delete(); store.save(Settings())
        return UViewModel(app, null) { fake }.also { vm -> until("started") { vm.state.value.started && vm.state.value.ready } }
    }
    private fun UViewModel.last() = state.value.chat!!.messages.last()
    private fun UViewModel.settle() = until("answered") { state.value.live == null && state.value.working == null }

    // -- worked out by the app

    @Test fun aSumNeedsNoModelAndIsKept() {
        val vm = bare()
        vm.ask("15% of 84")
        assertEquals("chat", vm.state.value.screen)
        assertEquals("app", vm.last().by); assertTrue(vm.last().content, vm.last().content.contains("12.6"))
        until("saved") { store.chats().size == 1 }
        assertEquals("15% of 84", store.chats()[0].title); assertEquals(0, fake.asked.size)
        // what the app can't work out waits in the box, and says why
        vm.ask("why is the sky blue?")
        assertEquals(0, vm.state.value.chat!!.messages.size); assertEquals("why is the sky blue?", vm.draftsState.value[vm.state.value.chat!!.id])
        assertTrue(vm.state.value.error!!.contains("No model"))
    }

    @Test fun theModelCanBeAskedInstead() {
        val vm = ready()
        vm.newChat("assistant"); assertTrue(vm.send("what is 2 + 2"))
        assertEquals("app", vm.last().by); assertEquals(0, fake.asked.size)
        vm.tryAgain(); vm.settle()
        assertEquals("From the model.", vm.last().content); assertEquals("", vm.last().by)
        assertEquals(2, vm.state.value.chat!!.messages.size); assertEquals(listOf("what is 2 + 2"), fake.asked)
    }

    @Test fun switchedOffEverythingGoesToTheModel() {
        store.save(Settings(model = "m.gguf", instant = false))
        val vm = ready()
        vm.newChat("assistant"); vm.send("what is 2 + 2"); vm.settle()
        assertEquals("", vm.last().by); assertEquals(1, fake.asked.size)
    }

    @Test fun aStoryIsNeverInterruptedByArithmetic() {
        val vm = ready()
        vm.startScene(vm.state.value.characters.first()); vm.send("what is 2 + 2"); vm.settle()
        assertEquals(1, fake.asked.size); assertEquals("", vm.last().by)
        assertFalse("a story isn't told what day it is", fake.systems.last().contains("Today is"))
    }

    @Test fun aTimerAndAnAlarmGoToTheClockApp() {
        val vm = ready()
        vm.newChat("assistant"); vm.send("set a timer for 10 minutes")
        var i = shadowOf(app).nextStartedActivity
        assertEquals(AlarmClock.ACTION_SET_TIMER, i.action); assertEquals(600, i.getIntExtra(AlarmClock.EXTRA_LENGTH, 0))
        assertTrue(i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)); assertEquals("app", vm.last().by)
        vm.send("wake me at 6:30 am")
        i = shadowOf(app).nextStartedActivity
        assertEquals(AlarmClock.ACTION_SET_ALARM, i.action); assertEquals(6, i.getIntExtra(AlarmClock.EXTRA_HOUR, -1)); assertEquals(30, i.getIntExtra(AlarmClock.EXTRA_MINUTES, -1))
        assertEquals(0, fake.asked.size)
    }

    // -- About you

    @Test fun whatYouTellItIsKeptAndGivenToTheModel() {
        val vm = ready()
        vm.newChat("assistant"); vm.send("Remember that I'm vegetarian")
        assertEquals("app", vm.last().by); assertEquals(listOf("I'm vegetarian"), vm.state.value.facts.map { it.text })
        until("saved") { store.facts().size == 1 }
        vm.send("What should I cook tonight?"); vm.settle()
        assertTrue(fake.systems.last(), fake.systems.last().contains("I'm vegetarian")); assertTrue(fake.systems.last().contains("Today is"))
        // the same thing twice is kept once; changed and forgotten as you say
        assertTrue(vm.remember("i'm vegetarian.")); assertEquals(1, vm.state.value.facts.size)
        vm.saveFact(vm.state.value.facts[0].copy(text = "I'm vegan")); assertEquals("I'm vegan", vm.state.value.facts[0].text)
        vm.forget(vm.state.value.facts[0].id); assertTrue(vm.state.value.facts.isEmpty())
        until("forgotten") { store.facts().isEmpty() }
        vm.send("And tomorrow?"); vm.settle()
        assertFalse(fake.systems.last().contains("vegan"))
    }

    @Test fun switchedOffItIsNeitherKeptNorGiven() {
        store.saveFacts(listOf(org.catetech.phosphor.u.data.Fact("f1", "I live in Oxford")))
        store.save(Settings(model = "m.gguf", remember = false))
        val vm = ready()
        vm.newChat("assistant"); vm.send("Remember that I'm vegetarian"); vm.settle()
        assertEquals("the model was asked, since the app isn't keeping things", 1, fake.asked.size)
        assertEquals(1, vm.state.value.facts.size)
        assertFalse(fake.systems.last().contains("Oxford")); assertTrue(fake.systems.last().contains("Today is"))
    }

    @Test fun aFullListSaysSoAndLosesNothing() {
        store.saveFacts((1..org.catetech.phosphor.u.data.Memory.MOST).map { org.catetech.phosphor.u.data.Fact("f$it", "fact number $it") })
        val vm = ready()
        vm.newChat("assistant"); vm.send("remember that the sky is blue")
        assertTrue(vm.last().content, vm.last().content.contains("full")); assertEquals(org.catetech.phosphor.u.data.Memory.MOST, vm.state.value.facts.size)
    }

    // -- the assistant window

    @Test fun theAssistantAnswersSumsItselfAndTheRestWithTheModel() {
        val vm = ready()
        vm.remember("My name is Dana")
        vm.tools.assistOpen(); vm.tools.assistAsk("how many days until Easter")
        var a = vm.tools.state.value.assist!!
        assertTrue(a.byApp); assertTrue(a.answer, a.answer.contains("Easter") || a.answer.contains("day")); assertEquals(0, fake.asked.size)
        vm.tools.assistAsk("why is the sky blue?")
        until("answered") { vm.tools.state.value.assist?.working == false }
        a = vm.tools.state.value.assist!!
        assertEquals("From the model.", a.answer); assertFalse(a.byApp)
        assertTrue(fake.systems.last().contains("one quick question")); assertTrue(fake.systems.last().contains("My name is Dana"))
        // carried on as a chat
        vm.adopt(a.asked, a.answer, a.byApp)
        assertEquals(listOf("why is the sky blue?", "From the model."), vm.state.value.chat!!.messages.map { it.content })
        until("saved") { store.chats().any { it.title.startsWith("why is the sky") } }
        vm.tools.assistClose(); assertNull(vm.tools.state.value.assist)
    }

    @Test fun closingTheAssistantStopsTheModel() {
        fake.gate = Semaphore(0)
        val vm = ready()
        vm.tools.assistOpen(); vm.tools.assistAsk("tell me a long story")
        until("begun") { fake.asked.size == 1 }
        vm.tools.assistClose()
        until("let go") { vm.state.value.working == null }
        assertTrue(fake.stopped)
    }

    @Test fun withTheLockOnTheAssistantIsToldNothingAboutYou() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        val vm = ready()
        vm.remember("My name is Dana"); vm.setLock(true)
        vm.tools.assistOpen(); vm.tools.assistAsk("who am I?")
        until("answered") { vm.tools.state.value.assist?.working == false }
        assertFalse(fake.systems.last().contains("Dana")); assertTrue(fake.systems.last().contains("Today is"))
    }

    // -- the lock

    @Test fun theLockNeedsAScreenLockAndAsksAgainAfterAWhileAway() {
        val vm = ready()
        vm.setLock(true)
        assertFalse(vm.state.value.settings.lock); assertTrue(vm.state.value.error!!.contains("screen lock")); vm.dismissError()
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        vm.setLock(true); assertTrue(vm.state.value.settings.lock)
        assertFalse("turning it on doesn't lock you out of what you're doing", vm.state.value.locked)
        vm.backgrounded(); vm.foregrounded(); assertFalse("a moment away isn't asked about", vm.state.value.locked)
        vm.lockAfter = -1
        vm.backgrounded(); vm.foregrounded(); assertTrue(vm.state.value.locked)
        vm.unlocked(); assertFalse(vm.state.value.locked)
        vm.foregrounded(); assertFalse("turning the phone isn't time away", vm.state.value.locked)
        until("saved") { store.settings().lock }
        // the next start is locked in the same step that makes it ready to draw: there's no moment between
        val again = UViewModel(app, null) { fake }
        val seen = java.util.Collections.synchronizedList(ArrayList<UState>())
        val watch = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch { again.state.collect { seen += it } }
        until("read") { again.state.value.ready }
        watch.cancel()
        assertTrue(again.state.value.locked); assertTrue(seen.none { it.ready && !it.locked })
        // the phone's screen lock was removed: there's nothing to ask for, so it opens and says so
        again.lockImpossible()
        assertFalse(again.state.value.locked); assertFalse(again.state.value.settings.lock); assertNotNull(again.state.value.notice)
    }

    // -- the backup

    @Test fun aLockedBackupOpensOnlyWithItsPassphrase() {
        val vm = ready()
        vm.remember("My name is Dana")
        vm.newChat("assistant"); vm.send("hello there"); vm.settle()
        until("saved") { store.chats().size == 1 && store.facts().size == 1 }
        val out = ByteArrayOutputStream(); val uri = Uri.parse("content://test/backup.locked")
        shadowOf(app.contentResolver).registerOutputStream(uri, out)
        vm.backUp(uri, "correct horse battery")
        until("written") { vm.state.value.notice?.contains("locked") == true }
        val file = out.toByteArray()
        assertTrue(Vault.isLocked(file)); assertFalse("no word of yours is readable in it", String(file, Charsets.ISO_8859_1).contains("hello there"))

        app.filesDir.deleteRecursively(); app.filesDir.mkdirs()      // a new phone
        store = Store(app.filesDir); File(store.modelsDir, "m.gguf").writeText("GGUF"); store.save(Settings(model = "m.gguf"))
        val fresh = ready()
        shadowOf(app.contentResolver).registerInputStream(uri, file.inputStream())
        fresh.restore(uri)
        until("asked") { fresh.state.value.askPass }
        assertEquals(0, store.chats().size)
        shadowOf(app.contentResolver).registerInputStream(uri, file.inputStream())
        fresh.restoreWith("wrong horse")
        until("refused") { fresh.state.value.error != null }
        assertTrue(fresh.state.value.askPass); assertEquals(0, store.chats().size); fresh.dismissError()
        shadowOf(app.contentResolver).registerInputStream(uri, file.inputStream())
        fresh.restoreWith("correct horse battery")
        until("restored") { fresh.state.value.notice?.startsWith("Restored 1 chats") == true }
        assertFalse(fresh.state.value.askPass)
        assertEquals("hello there", store.chats()[0].messages[0].content)
        until("shown") { fresh.state.value.facts.map { it.text } == listOf("My name is Dana") }
    }

    @Test fun aPlainBackupStillWorksAndCarriesWhatYouToldIt() {
        val vm = ready()
        vm.remember("I'm vegetarian")
        until("saved") { store.facts().size == 1 }
        val out = ByteArrayOutputStream(); val uri = Uri.parse("content://test/backup.zip")
        shadowOf(app.contentResolver).registerOutputStream(uri, out)
        vm.backUp(uri); until("written") { vm.state.value.notice?.contains("isn't locked") == true }
        assertFalse(Vault.isLocked(out.toByteArray()))
        vm.forgetAll(); vm.remember("I have a dog"); until("saved") { store.facts().map { it.text } == listOf("I have a dog") }
        shadowOf(app.contentResolver).registerInputStream(uri, out.toByteArray().inputStream())
        vm.restore(uri); until("restored") { vm.state.value.notice?.startsWith("Restored") == true }
        until("shown") { vm.state.value.facts.size == 2 }
        assertEquals(listOf("I have a dog", "I'm vegetarian"), vm.state.value.facts.map { it.text })   // added, nothing lost, nothing twice
        shadowOf(app.contentResolver).registerInputStream(uri, out.toByteArray().inputStream())
        vm.restore(uri); until("restored again") { vm.state.value.notice?.startsWith("Restored") == true }; Thread.sleep(50); shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, store.facts().size)
    }

    // -- the rest

    @Test fun aHotPhoneStopsTheAnswer() {
        fake.gate = Semaphore(0)
        val vm = ready()
        vm.newChat("assistant"); vm.send("tell me a long story")
        until("begun") { fake.asked.size == 1 }
        vm.heat(PowerManager.THERMAL_STATUS_SEVERE); assertTrue(vm.state.value.notice!!.contains("getting hot")); assertNotNull(vm.state.value.live)
        vm.heat(PowerManager.THERMAL_STATUS_CRITICAL)
        vm.settle()
        assertTrue(fake.stopped); assertTrue(vm.state.value.notice!!.contains("too hot"))
    }

    @Test fun pinnedChatsLeadAndTheRestGoByDay() {
        val vm = ready()
        val zone = ZoneId.of("UTC"); val now = 1_800_000_000_000L; val day = 86_400_000L
        fun chat(id: String, at: Long, pinned: Boolean = false) = Chat(id, id, messages = listOf(Msg("user", "x $id")), updated = at, pinned = pinned)
        val g = Home.groups(listOf(chat("old", now - 9 * day), chat("yesterday", now - day), chat("today", now - 1000), chat("kept", now - 30 * day, true)), now, zone)
        assertEquals(listOf("Pinned", "Today", "Yesterday", "Earlier"), g.map { it.first }); assertEquals(listOf("kept"), g[0].second.map { it.id })
        assertEquals("…" , Home.find(listOf(chat("a", now).copy(messages = listOf(Msg("user", "word ".repeat(20) + "needle in here")))), "needle")[0].second.take(1))
        assertTrue(Home.find(listOf(chat("a", now)), "absent").isEmpty())
        // pinning is kept
        vm.newChat("assistant"); vm.send("2 + 2"); until("saved") { store.chats().size == 1 }
        vm.pin(vm.state.value.chat!!, true); until("pinned") { store.chats()[0].pinned }
        assertTrue(vm.state.value.chat!!.pinned)
    }

    @Test fun aSortedDumpOffersItsDatesToTheCalendar() {
        val today = java.time.LocalDate.of(2026, 12, 31)
        val d = org.catetech.phosphor.u.data.Notes.dated("## To do\n- [ ] Buy flowers for the recital on January 14th\n- [x] Call the plumber\n## Dates\n- Dentist tomorrow at 3 pm\n- Buy flowers for the recital on January 14th",
                                                         today, java.util.Locale.US)
        assertEquals(listOf("Buy flowers for the recital on January 14th" to java.time.LocalDate.of(2027, 1, 14), "Dentist tomorrow at 3 pm" to today.plusDays(1)), d)
        // speech is written down in words
        val said = org.catetech.phosphor.u.data.Notes.dated("- January fourteenth at six: the recital\n- The twenty-third of March, the dentist\n- Wait a second before the third try",
                                                            today, java.util.Locale.US)
        assertEquals(listOf(java.time.LocalDate.of(2027, 1, 14), java.time.LocalDate.of(2027, 3, 23)), said.map { it.second })
        assertEquals("16 days until Saturday, January 16, 2027 (2 weeks and 2 days).", org.catetech.phosphor.u.data.Instant.answer("how many days until January sixteenth",
            java.time.ZonedDateTime.of(2026, 12, 31, 12, 0, 0, 0, java.time.ZoneId.of("UTC")), java.util.Locale.US)!!.text)
    }
}
