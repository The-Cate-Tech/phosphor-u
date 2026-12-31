// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.content.ComponentName
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Settings
import org.catetech.phosphor.u.data.Store
import org.catetech.phosphor.u.engine.ChatEngine
import org.catetech.phosphor.u.engine.GenOptions
import org.catetech.phosphor.u.engine.GenResult
import org.catetech.phosphor.u.ui.App
import org.catetech.phosphor.u.ui.AssistWindow
import org.catetech.phosphor.u.ui.PhosphorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** 0.22.0's screens, touched the way a person would, on a computer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp")
class ScreensTest {
    private val screen = createAndroidComposeRule<ComponentActivity>()
    private val known = object : ExternalResource() {
        override fun before() { shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name)) }
    }
    @get:Rule val chain: RuleChain = RuleChain.outerRule(known).around(screen)

    private val fake = object : ChatEngine {
        override val name = "fake"
        override fun load(model: ModelFile, settings: Settings, cacheDir: String): String? = null
        override fun describe() = "fake"
        override fun thinks() = false
        override fun generate(chatId: String, system: String, history: List<Msg>, opts: GenOptions, onPiece: (String, String) -> Unit): GenResult {
            onPiece("answer", "Because of the way air scatters light."); return GenResult("eos", genTokens = 7)
        }
        override fun stop() {}
        override fun unload() {}
    }
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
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

    @Test fun fromHomeAQuestionBecomesAChatAndASumIsAnsweredAtOnce() {
        val vm = ready()
        screen.setContent { PhosphorTheme { App(vm) } }
        for (t in listOf("Talk", "Brain dump", "Ask a file", "Pixel", "Characters", "Actions")) screen.onNodeWithText(t).assertIsDisplayed()
        screen.onNodeWithContentDescription("Ask").assertIsNotEnabled()
        screen.onNode(hasSetTextAction()).performTextInput("15% of 84")
        screen.onNodeWithContentDescription("Ask").assertIsEnabled().performClick()
        screen.waitForIdle()
        assertEquals("chat", vm.state.value.screen)
        screen.onNodeWithText("12.6", substring = true).assertIsDisplayed()
        screen.onNodeWithText("Worked out by the app, not a model", substring = true).assertIsDisplayed()
        // the model is a tap away when the app's answer isn't what was wanted
        screen.onNodeWithText("Ask the model instead").performClick()
        until("answered") { screen.waitForIdle(); vm.state.value.live == null && vm.state.value.chat!!.messages.last().by == "" }
        screen.onNodeWithText("Because of the way air scatters light.").assertIsDisplayed()
        screen.onAllNodesWithText("Ask the model instead").assertCountEquals(0)
    }

    @Test fun aNewChatOffersWaysToBegin() {
        val vm = ready()
        screen.setContent { PhosphorTheme { App(vm) } }
        screen.onNodeWithContentDescription("New chat").performClick(); screen.waitForIdle()
        screen.onNodeWithText("Explain").assertIsDisplayed()
        screen.onNodeWithText("5 miles in km", substring = true).assertDoesNotExist()
        screen.onNodeWithText("72 f in c").performClick(); screen.waitForIdle()
        screen.onNodeWithText("22.2 °C", substring = true).assertIsDisplayed()
    }

    @Test fun whatItKnowsAboutYouIsYoursToReadAndRemove() {
        val vm = ready()
        screen.setContent { PhosphorTheme { App(vm) } }
        screen.onNodeWithContentDescription("Settings").performClick(); screen.waitForIdle()
        screen.onNodeWithText("About you").performClick(); screen.waitForIdle()
        screen.onNode(hasSetTextAction()).performTextInput("I'm vegetarian")
        screen.onNodeWithText("Add").performClick(); screen.waitForIdle()
        assertEquals(listOf("I'm vegetarian"), vm.state.value.facts.map { it.text })
        screen.onNodeWithText("1 of 60").assertIsDisplayed()
        screen.onNodeWithContentDescription("Forget: I'm vegetarian").performClick(); screen.waitForIdle()
        assertTrue(vm.state.value.facts.isEmpty())
        screen.onNodeWithContentDescription("Back").performClick(); screen.waitForIdle()
        assertEquals("Back from a settings page goes to Settings", "settings", vm.state.value.screen)
    }

    @Test fun lockedItShowsNothingOfYours() {
        val vm = UViewModel(app, UState(locked = true, chats = listOf(Chat("a", "A private chat", messages = listOf(Msg("user", "secret"))))))
        var asked = 0
        screen.setContent { PhosphorTheme { App(vm) { asked++ } } }
        screen.waitForIdle()
        screen.onNodeWithText("Phosphor U is locked").assertIsDisplayed()
        screen.onAllNodesWithText("A private chat").assertCountEquals(0)
        assertEquals("Android's own unlock window is asked for at once", 1, asked)
        screen.onNodeWithText("Unlock", substring = true).performClick(); assertEquals(2, asked)
        vm.unlocked(); screen.waitForIdle()
        screen.onNodeWithText("A private chat").assertIsDisplayed()
    }

    // (a text box inside a dialog never settles under Robolectric, with any theme, so the window's contents are shown without the window)
    @Test fun aBackupsPassphraseIsTypedTwiceAndCantBeShort() {
        var one by mutableStateOf(""); var two by mutableStateOf("")
        screen.setContent { PhosphorTheme { org.catetech.phosphor.u.ui.PassFields("about", true, one, two, { one = it }, { two = it }, "Save it without a lock instead") } }
        screen.onNodeWithText("Four or five unrelated words", substring = true).assertIsDisplayed()
        screen.onNodeWithText("Passphrase").performTextInput("short")
        screen.onNodeWithText("At least 8 characters.").assertIsDisplayed()
        screen.onNodeWithText("Passphrase").performTextInput(" but longer")
        screen.onNodeWithText("Again").performTextInput("short")
        screen.onNodeWithText("The two don't match yet.").assertIsDisplayed()
        screen.onNodeWithText("Again").performTextInput(" but longer")
        screen.onNodeWithText("There's no way back in", substring = true).assertIsDisplayed()
        screen.onNodeWithText("Save it without a lock instead").assertIsDisplayed()
        screen.onAllNodesWithText("short but longer").assertCountEquals(0)   // it's dots until you ask to see it
        screen.onNodeWithText("Show it").performClick(); screen.waitForIdle()
        screen.onAllNodesWithText("short but longer").assertCountEquals(2)
        assertTrue(org.catetech.phosphor.u.ui.passOk(one, two, true)); assertTrue(!org.catetech.phosphor.u.ui.passOk("short", "short", true))
        assertTrue(!org.catetech.phosphor.u.ui.passOk("long enough", "long enoug", true)); assertTrue(org.catetech.phosphor.u.ui.passOk("x", "", false))
    }

    @Test fun privacyShowsEveryConnectionAndTheLocks() {
        val vm = UViewModel(app, UState(screen = "privacy", connections = listOf(org.catetech.phosphor.u.data.Connection(1_800_000_000_000L, "huggingface.co", "model.gguf", 3L shl 30, true))))
        screen.setContent { PhosphorTheme { App(vm) } }
        screen.onNodeWithText("App lock").assertIsDisplayed(); screen.onNodeWithText("Offline lock").assertIsDisplayed()
        screen.onNodeWithText("model.gguf").performScrollTo().assertIsDisplayed()
        screen.onNodeWithText("huggingface.co", substring = true).assertIsDisplayed()
        screen.onNodeWithText("Back up").assertExists(); screen.onNodeWithText("Restore").assertExists()
    }

    @Test fun theAssistantWindowAnswersWhatYouType() {
        val vm = ready()
        vm.tools.assistOpen()
        var opened: Assist? = null
        screen.setContent { PhosphorTheme { AssistWindow(vm, {}, { opened = it }, {}, {}) } }
        screen.onNode(hasSetTextAction()).performTextInput("why is the sky blue?")
        screen.onNodeWithContentDescription("Ask").performClick()
        until("answered") { screen.waitForIdle(); vm.tools.state.value.assist?.working == false }
        screen.onNodeWithText("Because of the way air scatters light.").assertIsDisplayed()
        screen.onNodeWithText("Open in a chat").performClick()
        assertEquals("why is the sky blue?", opened!!.asked)
    }
}
