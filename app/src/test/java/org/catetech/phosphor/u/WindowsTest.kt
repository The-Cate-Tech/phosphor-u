// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.content.Intent
import android.os.Looper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = UApp::class)
class WindowsTest {
    /** The real app and its two windows: one state, so one model in memory. */
    @Test fun bothWindowsShareOneModel() {
        val main = Robolectric.buildActivity(MainActivity::class.java).setup()
        val over = Robolectric.buildActivity(ActionActivity::class.java, Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, "picked")).setup()
        val vm = main.get().theViewModel()
        assertSame(vm, over.get().theViewModel()); assertEquals("picked", vm.tools.state.value.quick!!.text)
        over.get().finish(); over.destroy(); assertNull(vm.tools.state.value.quick)
        assertSame(vm, main.get().theViewModel())
        main.pause().stop().destroy(); shadowOf(Looper.getMainLooper()).idle()
        val again = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotSame(vm, again.get().theViewModel())  // the last window closed: the model was let go
        val empty = Robolectric.buildActivity(ActionActivity::class.java, Intent(Intent.ACTION_PROCESS_TEXT)).create()
        assertTrue(empty.get().isFinishing)
    }

    /** 0.22.0: the assistant window, and the shortcuts on the app's icon. */
    @Test fun theAssistantWindowAndTheIconsShortcutsOpenTheRightThing() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<UApp>()
        val assist = Robolectric.buildActivity(AssistActivity::class.java, Intent(Intent.ACTION_ASSIST)).setup()
        val vm = assist.get().theViewModel()
        assertNotNull(vm.tools.state.value.assist)
        assertFalse("without the microphone's permission it doesn't listen", vm.tools.state.value.assist!!.listening)
        assist.get().finish(); assist.destroy(); assertNull(vm.tools.state.value.assist)
        assertEquals(listOf("new", "talk", "dump", "pixel"), app.getSystemService(android.content.pm.ShortcutManager::class.java).dynamicShortcuts.map { it.id })
        val main = Robolectric.buildActivity(MainActivity::class.java, Intent(app, MainActivity::class.java).setAction(UApp.DUMP)).setup()
        assertSame(vm, main.get().theViewModel()); assertEquals("dump", vm.state.value.screen)
        val talk = Robolectric.buildActivity(MainActivity::class.java, Intent(app, MainActivity::class.java).setAction(UApp.TALK)).setup()
        assertEquals("chat", talk.get().theViewModel().state.value.screen)
    }
}
