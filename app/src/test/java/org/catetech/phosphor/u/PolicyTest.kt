// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.catetech.phosphor.u.ui.App
import org.catetech.phosphor.u.ui.Block
import org.catetech.phosphor.u.ui.POLICY_ASSET
import org.catetech.phosphor.u.ui.PhosphorTheme
import org.catetech.phosphor.u.ui.PolicyText
import org.catetech.phosphor.u.ui.blocks
import org.catetech.phosphor.u.ui.unwrapped
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The privacy policy inside the app: Google Play asks for it there as well as on the
 *  listing, and it has to be the published one and say what Play's User Data policy lists. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp")
class PolicyTest {
    private val screen = createAndroidComposeRule<ComponentActivity>()
    private val known = object : ExternalResource() {
        override fun before() { shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name)) }
    }
    @get:Rule val chain: RuleChain = RuleChain.outerRule(known).around(screen)
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private fun policy() = app.assets.open(POLICY_ASSET).bufferedReader().use { it.readText() }

    @Test fun thePolicyInTheAppIsThePublishedOne() {
        // the tests run in app/, so the repository's own copy is one folder up
        assertEquals(java.io.File("../PRIVACY.md").readText(), policy())
    }

    @Test fun itSaysWhatGooglePlayAsksOfAPrivacyPolicy() {
        val p = policy()
        assertTrue("called a privacy policy in its title", p.lineSequence().first().let { it.startsWith("# ") && it.contains("Privacy Policy") })
        for (must in listOf("Phosphor U Play Edition", "Dennis Godowsky",           // the app and who makes it
                            "## What is collected", "## What the app can reach on your phone, and why",
                            "## What leaves the phone, and only when you send it",  // what is shared, and with whom
                            "## How your information is kept safe",                  // secure handling
                            "## How long it is kept, and how to delete it",          // retention and deletion
                            "## Contact"))                                           // a way to ask
            assertTrue("the policy has: $must", p.contains(must))
        assertTrue("says which version it is for", Regex("""version \d+\.\d+\.\d+ and later""").containsMatchIn(p))
    }

    @Test fun itIsWrittenInWhatTheAppCanDraw() {
        val p = policy()
        assertFalse("no tables", p.lineSequence().any { it.trimStart().startsWith("|") })
        assertFalse("no link syntax: addresses are written out", p.contains("]("))
        assertFalse("no HTML", Regex("""<[a-zA-Z/]""").containsMatchIn(p))
        val parts = blocks(unwrapped(p))
        assertTrue("the title first", (parts.first() as Block.Words).let { it.heading && it.text.text == "Phosphor U: Privacy Policy" })
        assertTrue("each paragraph is one line once unwrapped", parts.all { it is Block.Words && !it.text.text.contains('\n') })
        assertTrue("a policy of some length", parts.size > 30)
    }

    @Test fun aFileWrappedAtTheMarginBecomesOneLineToAParagraph() {
        val md = "# Title\nfirst line\nof a paragraph\n\n- an item that\n  goes on\n- another\nlazy line\n\n1. one\n2. two\n\n```\nkept\n as it is\n```\nafter"
        assertEquals("# Title\nfirst line of a paragraph\n\n- an item that goes on\n- another lazy line\n\n1. one\n2. two\n\n```\nkept\n as it is\n```\nafter", unwrapped(md))
        assertEquals("one\n\ntwo", unwrapped("one\r\n\r\ntwo"))
    }

    @Test fun theScreenShowsThePolicyAndTheWayToTheWebPage() {
        var opened = 0
        screen.setContent { PhosphorTheme { PolicyText(policy()) { opened++ } } }
        screen.onNodeWithText("Phosphor U: Privacy Policy").assertIsDisplayed()
        screen.onNodeWithText("How long it is kept, and how to delete it").performScrollTo().assertIsDisplayed()
        screen.onNodeWithText(Edition.PRIVACY_URL, substring = true).performScrollTo().assertIsDisplayed()
        screen.onNodeWithText("Open it in your browser").performScrollTo().performClick()
        assertEquals(1, opened)
    }

    @Test fun settingsAndPrivacyBothLeadToIt() {
        val vm = UViewModel(app, UState(screen = "privacy"))
        screen.setContent { PhosphorTheme { App(vm) } }
        screen.onNodeWithText("Read the privacy policy").assertIsDisplayed()
        vm.go("settings"); screen.waitForIdle()
        screen.onNodeWithText("Privacy policy").performScrollTo().assertIsDisplayed()
    }
}
