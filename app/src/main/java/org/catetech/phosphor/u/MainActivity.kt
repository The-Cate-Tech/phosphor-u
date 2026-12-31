// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.catetech.phosphor.u.ui.App
import org.catetech.phosphor.u.ui.PhosphorTheme

class MainActivity : ComponentActivity() {
    private val vm by lazy { theViewModel() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PhosphorTheme { App(vm, unlock = ::unlock) } }
        if (savedInstanceState == null) shared(intent)
        // with the lock on, the app's picture is kept out of the recent-apps list and out of screenshots
        lifecycleScope.launch {
            vm.state.map { it.settings.lock }.distinctUntilChanged().collect { on ->
                if (on) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    /** Asks for your fingerprint, face or the phone's own PIN, pattern or password: Android's
     *  own window, so Phosphor U never sees any of them. */
    private fun unlock() {
        if (asking) return
        asking = true
        val prompt = android.hardware.biometrics.BiometricPrompt.Builder(this).setTitle("Unlock Phosphor U")
            .setSubtitle("Your chats stay on this phone")
            .setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                      android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL).build()
        val cancel = android.os.CancellationSignal().also { pending = it }
        prompt.authenticate(cancel, mainExecutor, object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) { asking = false; vm.unlocked() }
            override fun onAuthenticationError(code: Int, msg: CharSequence?) {
                asking = false
                // no screen lock on the phone any more: there's nothing to ask for
                if (code == android.hardware.biometrics.BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL) vm.lockImpossible()
            }
        })
    }
    private var asking = false
    private var pending: android.os.CancellationSignal? = null

    override fun onDestroy() {
        super.onDestroy()
        pending?.cancel()  // a prompt left up by a window that's gone (the phone was turned) would answer to nobody
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        shared(intent)
    }

    /** Text from another app's Share only ever becomes a draft; a file, one to ask about. */
    private fun shared(i: android.content.Intent?) {
        when (i?.action) {  // the app icon's shortcuts (UApp.kt)
            UApp.NEW -> { vm.newChat("assistant"); return }
            UApp.TALK -> { vm.talkNow(); return }
            UApp.DUMP -> { vm.go("dump"); return }
            UApp.PIXEL -> { vm.go("pixel"); return }
        }
        if (i?.action != android.content.Intent.ACTION_SEND) return
        val file = androidx.core.content.IntentCompat.getParcelableExtra(i, android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)
        if (file != null) {
            // only a file another app hands over: never a path of this app's own
            if (file.scheme == "content" && file.authority != "$packageName.files") vm.receiveFile(file)
            return
        }
        i.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT)?.let { vm.receive(it.toString()) }
    }

    override fun onStart() {
        super.onStart()
        vm.foregrounded()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.backgrounded()
    }
}
