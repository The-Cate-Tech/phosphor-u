// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import org.catetech.phosphor.u.ui.AssistWindow
import org.catetech.phosphor.u.ui.PhosphorTheme

/** Phosphor U as the phone's assistant: Android opens this when you call the assistant (hold
 *  the power or home button, or swipe from a corner) once you've picked Phosphor U under
 *  Settings, Apps, Default apps, Digital assistant app. A small window over whatever you were
 *  doing: it listens, or you type, and the phone itself answers. It's given nothing from the
 *  screen behind it. */
class AssistActivity : ComponentActivity() {
    private val vm by lazy { theViewModel() }
    private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.tools.assistHear() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null || vm.tools.state.value.assist == null) {
            vm.tools.assistOpen()
            if (hasMic()) vm.tools.assistHear()  // called by a gesture, so it listens at once, as an assistant does
        }
        setContent { PhosphorTheme { AssistWindow(vm, onMic = { if (hasMic()) vm.tools.assistHear() else mic.launch(Manifest.permission.RECORD_AUDIO) },
            onChat = { a ->
                vm.adopt(a.asked, a.answer, a.byApp)
                startActivity(android.content.Intent(this, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                finish()
            }, onOpen = {
                startActivity(android.content.Intent(this, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                finish()
            }, onClose = ::finish) } }
    }

    /** Called again while the window is still there: it listens again, as it did the first time. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (vm.tools.state.value.assist == null) vm.tools.assistOpen()
        if (hasMic()) vm.tools.assistHear()
    }

    private fun hasMic() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.tools.assistStopHearing()  // the microphone is never left open behind your back
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) vm.tools.assistClose()
    }
}
