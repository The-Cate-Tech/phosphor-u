// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.catetech.phosphor.u.data.*
import org.catetech.phosphor.u.engine.ChatEngine
import org.catetech.phosphor.u.engine.GenOptions
import org.catetech.phosphor.u.engine.GenResult
import org.catetech.phosphor.u.ui.ActionWindow
import org.catetech.phosphor.u.ui.PhosphorTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.Semaphore

/** 0.21.0's tools inside the app, whole, with a stand-in for the model that says what it's
 *  told to. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ToolsTest {
    private val screen = createAndroidComposeRule<ComponentActivity>()
    private val known = object : ExternalResource() {  // the test's own empty activity
        override fun before() { shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name)) }
    }
    @get:Rule val chain: RuleChain = RuleChain.outerRule(known).around(screen)

    private class Fake(var say: (system: String, asked: String) -> String) : ChatEngine {
        val calls = ArrayList<Pair<String, List<Msg>>>()
        val ids = ArrayList<String>()
        var end = "eos"
        var gate: Semaphore? = null
        @Volatile var stopped = false
        override val name = "fake"
        override fun load(model: ModelFile, settings: Settings, cacheDir: String): String? = null
        override fun describe() = "fake"
        override fun thinks() = false
        override fun generate(chatId: String, system: String, history: List<Msg>, opts: GenOptions, onPiece: (String, String) -> Unit): GenResult {
            stopped = false
            synchronized(calls) { calls += system to history; ids += chatId }
            for (w in say(system, history.last().content).split(Regex("(?<= )"))) {
                gate?.acquire()
                if (stopped) return GenResult("stopped")
                onPiece("answer", w)
            }
            return GenResult(end, genTokens = 5)
        }
        override fun stop() { stopped = true; gate?.release(100) }
        override fun unload() {}
    }

    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val fake = Fake { _, _ -> "Fine." }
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
    private fun UViewModel.quick() = tools.state.value.quick!!

    // -- over another app
    @Test fun anActionsAnswerTakesTheTextsPlace() {
        val vm = ready(); fake.say = { _, _ -> "\"Hello there.\"" }
        vm.tools.pick("helo ther", false)
        var back = ""
        screen.setContent { PhosphorTheme { ActionWindow(vm, { back = it }, {}, {}) } }
        screen.onNodeWithText("Fix mistakes").performClick()
        until("answered") { screen.waitForIdle(); vm.quick().done }
        screen.onNodeWithText("Hello there.").assertExists()
        screen.onNodeWithText("Replace").assertIsEnabled().performClick()
        assertEquals("Hello there.", back)
        assertTrue("helo ther" in fake.calls.single().second.single().content)
        assertTrue(vm.state.value.chats.isEmpty()); assertNull(vm.state.value.working)
    }
    @Test fun halfAnAnswerCantReplaceAnything() {
        val vm = ready(); fake.end = "length"
        vm.tools.pick("some text", false)
        screen.setContent { PhosphorTheme { ActionWindow(vm, { fail("replaced") }, {}, {}) } }
        screen.onNodeWithText("Rewrite").performClick()
        until("answered") { screen.waitForIdle(); !vm.quick().working }
        screen.onNodeWithText("Replace").assertIsNotEnabled(); screen.onNodeWithText("Copy").assertIsEnabled()
        assertTrue("the end is missing" in vm.quick().problem)
    }
    @Test fun textThatCantBeChangedHasNoReplace() {
        val vm = ready(); vm.tools.pick("a web page", true)
        screen.setContent { PhosphorTheme { ActionWindow(vm, {}, {}, {}) } }
        screen.onNodeWithText("Explain").performClick()
        until("answered") { screen.waitForIdle(); vm.quick().done }
        screen.onNodeWithText("Replace").assertDoesNotExist()
    }
    @Test fun aTextTooLongIsRefusedBeforeTheModelSeesIt() {
        val vm = ready(); vm.tools.pick("word ".repeat(3000), false); vm.tools.run(Actions.builtIn[0])
        until("refused") { !vm.quick().working }
        assertTrue("too long" in vm.quick().problem); assertTrue(fake.calls.isEmpty())
    }
    @Test fun closingTheWindowStopsTheModel() {
        val vm = ready(); fake.gate = Semaphore(0)
        vm.tools.pick("text", false); vm.tools.run(Actions.builtIn[0]); until("begun") { fake.calls.size == 1 }
        vm.newChat("assistant"); assertFalse(vm.send("Hi")); assertTrue("busy with some text" in vm.state.value.error!!)
        vm.tools.quickDone(); until("free") { vm.state.value.working == null }
        assertNull(vm.tools.state.value.quick); fake.gate = null
        assertTrue(vm.send("Hi")); until("answered") { vm.state.value.live == null }
        assertEquals("Fine.", vm.state.value.chat!!.messages.last().content)
    }
    @Test fun withNoModelItSaysSo() {
        store.save(Settings(model = ""))
        val vm = UViewModel(app, null) { fake }
        vm.tools.pick("text", false); vm.tools.run(Actions.builtIn[0])
        until("told") { !vm.quick().working }
        assertTrue("No model is loaded" in vm.quick().problem)
    }
    // -- brain dump
    @Test fun aDumpIsSortedAndYourWordsStay() {
        fake.say = { _, _ -> "TITLE: Shed\nTO DO:\n- Call the roofer\nDATES:\nNOTES:\n- none" }
        store.notes.save(Note("n1", "Brain dump", "I should call the roofer. The recital is January fourteenth."))
        val vm = ready(); until("read") { vm.tools.state.value.notes.isNotEmpty() }
        vm.tools.sort(vm.tools.state.value.notes[0])
        until("sorted") { store.notes.get("n1")!!.text.isNotEmpty() }
        val n = store.notes.get("n1")!!
        assertEquals("Shed", n.title); assertTrue("- [ ] I should call the roofer" in n.text || "- [ ] Call the roofer" in n.text); assertTrue("January fourteenth" in n.text)
        assertEquals("I should call the roofer. The recital is January fourteenth.", n.said)
    }
    @Test fun aSortThatFailsChangesNothing() {
        fake.end = "length"
        store.notes.save(Note("n1", "T", "Words.", "- [x] mine"))
        val vm = ready(); until("read") { vm.tools.state.value.notes.isNotEmpty() }
        vm.tools.sort(vm.tools.state.value.notes[0]); until("told") { vm.state.value.error != null }
        assertEquals("- [x] mine", store.notes.get("n1")!!.text); assertNull(vm.tools.state.value.sorting)
    }

    // -- asking a file
    private fun pdf(vararg pages: String, password: String? = null): ByteArray {
        PDFBoxResourceLoader.init(app)
        PDDocument().use { d ->
            for (p in pages) PDPage().also(d::addPage).let { page -> PDPageContentStream(d, page).use { c ->
                if (p.isNotEmpty()) { c.beginText(); c.setFont(PDType1Font.HELVETICA, 11f); c.setLeading(14f); c.newLineAtOffset(50f, 740f); p.chunked(90).forEach { c.showText(it); c.newLine() }; c.endText() } } }
            if (password != null) d.protect(StandardProtectionPolicy("owner", password, AccessPermission()).apply { encryptionKeyLength = 128 })
            return ByteArrayOutputStream().also { d.save(it) }.toByteArray()
        }
    }
    @Test fun aPdfIsReadPageByPage() {
        val p = PdfText.pages(app, pdf("The rent is 1,250 dollars.", "Pets are welcome."))
        assertEquals(2, p.size); assertEquals("The rent is 1,250 dollars.", p[0].trim()); assertEquals("Pets are welcome.", p[1].trim())
        assertEquals("Open to all.", PdfText.pages(app, pdf("Open to all.", password = ""))[0].trim())  // locked against printing only
    }
    @Test fun aLockedOrBrokenPdfIsRefusedInWords() {
        assertTrue("password" in assertThrows(IOException::class.java) { PdfText.pages(app, pdf("Secret", password = "x")) }.message!!)
        val good = pdf("Some words here", "And more")
        for (cut in listOf(6, 60, good.size / 2)) try { PdfText.pages(app, good.copyOf(cut)) } catch (_: IOException) {}
        val dice = java.util.Random(4)
        repeat(60) { val b = good.copyOf(); repeat(12) { b[dice.nextInt(b.size)] = dice.nextInt().toByte() }; try { PdfText.pages(app, b) } catch (_: IOException) {} }
    }
    @Test fun aQuestionAboutAFileGetsItsPageAndTheChatStaysClean() {
        val pages = (1..50).map { "General terms number $it about the premises. ".repeat(20) + if (it == 33) "Animals: one dog is allowed with a deposit of 300 dollars." else "" }
        val uri = Uri.parse("content://test/lease.pdf")
        shadowOf(app.contentResolver).registerInputStream(uri, pdf(*pages.toTypedArray()).inputStream())
        fake.say = { system, _ -> if (system == Docs.WORDS_SYSTEM) "animals, pet, dog" else "One dog, for 300 dollars [2]." }
        val vm = ready(); vm.receiveFile(uri)
        until("read") { vm.state.value.chat?.doc?.isNotEmpty() == true && vm.state.value.reading == null }
        assertNull(vm.state.value.error)
        assertTrue(vm.send("Can I keep a cat?")); until("answered") { vm.state.value.live == null }
        val c = vm.state.value.chat!!
        assertEquals(listOf("Can I keep a cat?", "One dog, for 300 dollars [2]."), c.messages.map { it.content })
        assertTrue(c.messages[1].sources.any { it.where == "page 33" && "one dog" in it.text }); assertTrue("of the file's" in c.messages[1].read)
        assertEquals(2, fake.calls.size); assertTrue("one dog" in fake.calls[1].second.last().content); assertEquals(Docs.SYSTEM + (if (Edition.GUARD.isEmpty()) "" else "\n\n" + Edition.GUARD), fake.calls[1].first)
        vm.send("And how much?"); until("answered") { vm.state.value.live == null }
        assertEquals("Can I keep a cat?", fake.calls.last().second.first().content)  // the first turn's pages aren't sent again
        assertEquals(fake.ids.size, fake.ids.toSet().size)
        until("kept") { store.chat(c.id)?.messages?.size == 4 }
        assertNotNull(store.docs.get(c.doc)); vm.deleteChat(vm.state.value.chat!!); until("gone") { store.docs.get(c.doc) == null }
    }
    @Test fun aFileThatCantBeReadSaysWhy() {
        val uri = Uri.parse("content://test/scan.pdf")
        shadowOf(app.contentResolver).registerInputStream(uri, pdf("", "").inputStream())
        val vm = ready(); vm.receiveFile(uri); until("told") { vm.state.value.error != null && vm.state.value.reading == null }
        assertTrue(vm.state.value.error!!, "a scan" in vm.state.value.error!!); assertEquals("", vm.state.value.chat!!.doc)
    }

    // -- Pixel
    @Test fun aDrawingIsPlannedKeptAndExported() {
        fake.say = { _, _ -> "sun\nperson, wave, happy\nhouse" }
        val vm = ready(); vm.tools.draw("a man waving at his dog"); until("drawn") { vm.tools.state.value.made.isNotEmpty() }
        val a = vm.tools.state.value.made.single()
        assertEquals("sun\nperson, wave, happy\nhouse\ndog", a.scene)
        vm.tools.saveArt(a); until("kept") { store.arts.get(a.id) != null }
        val f = vm.tools.shareable(a); assertTrue(f.name.endsWith(".png")); assertEquals("PNG", f.readBytes().copyOfRange(1, 4).decodeToString())
    }
    @Test fun withNoModelTheWordsThemselvesAreDrawn() {
        store.save(Settings(model = ""))
        val vm = UViewModel(app, null) { fake }; until("started") { vm.state.value.started }
        vm.tools.draw("two cats and a tree"); assertEquals("cat\ncat\ntree", vm.tools.state.value.made.single().scene)
        vm.tools.draw("wake up -> coffee"); assertEquals("wake up -> coffee", vm.tools.state.value.made.single().scene)
        vm.tools.draw("entropy"); assertNotNull(vm.state.value.error)
    }
}
