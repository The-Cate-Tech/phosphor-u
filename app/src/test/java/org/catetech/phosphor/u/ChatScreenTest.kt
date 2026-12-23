// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.content.ComponentName
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.ui.ChatScreen
import org.catetech.phosphor.u.ui.PhosphorTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The chat screen itself, touched and scrolled, on a computer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h800dp")
class ChatScreenTest {
    private val rule = createAndroidComposeRule<ComponentActivity>()
    private val known = object : ExternalResource() {  // the test's own empty activity
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }
    @get:Rule val chain: RuleChain = RuleChain.outerRule(known).around(rule)

    private val line = "words and more words "
    private val base = UState(screen = "chat", loaded = ModelFile("m", "m", "", "gguf", 1),
        chat = Chat("c", "Long", messages = (1..10).flatMap { listOf(Msg("user", "Q$it"), Msg("assistant", "A$it " + line.repeat(40))) }))
    private val s = mutableStateOf(base)

    private fun show() {
        val vm = UViewModel(ApplicationProvider.getApplicationContext(), base)
        rule.setContent { PhosphorTheme { ChatScreen(vm, s.value) } }
        rule.waitForIdle()
    }
    private fun live(n: Int) {
        s.value = base.copy(live = Live("c", answer = "Start. " + (1..n).joinToString("\n\n") { "part $it" }))
        rule.waitForIdle()
    }
    private fun list() = rule.onNode(hasScrollToIndexAction())

    @Test fun itOpensAtTheEnd() {
        show()
        rule.onNodeWithText("Try again").assertIsDisplayed()
        rule.onAllNodesWithText("Q1").assertCountIs(0)
    }

    @Test fun itFollowsTheAnswerAndLetsYouLookAway() {
        show()
        live(5); live(60)
        rule.onNodeWithText("part 60").assertIsDisplayed()
        repeat(3) { list().performTouchInput { swipeDown() } }
        rule.waitForIdle()
        live(61); live(80)  // it goes on being written: you stay where you were
        assertEquals(true, runCatching { rule.onNodeWithText("part 80").assertIsDisplayed() }.isFailure)
        repeat(12) { list().performTouchInput { swipeUp() } }
        rule.waitForIdle()
        live(81); live(95)  // back at the end: it follows again
        rule.onNodeWithText("part 95").assertIsDisplayed()
    }

    @Test fun whatYouTypeIsKept() {
        show()
        rule.onNodeWithText("Message").performTextInput("half a thought")
        s.value = base.copy(chat = Chat("other", "Other")); rule.waitForIdle()
        rule.onAllNodesWithText("half a thought").assertCountIs(0)
        s.value = base; rule.waitForIdle()
        rule.onNodeWithText("half a thought").assertIsDisplayed()
        rule.onNodeWithContentDescription("Send").assertIsDisplayed()
    }

    @Test fun theMenuOpens() {
        show()
        rule.onNodeWithContentDescription("More for Long").performClick()
        rule.onNodeWithText("Save as a file (.md)").assertIsDisplayed()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountIs(n: Int) =
        assertEquals(n, fetchSemanticsNodes().size)
}
