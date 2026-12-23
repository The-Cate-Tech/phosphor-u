// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import org.catetech.phosphor.u.ui.App
import org.catetech.phosphor.u.ui.PhosphorTheme

class MainActivity : ComponentActivity() {
    private val vm: UViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PhosphorTheme { App(vm) } }
        if (savedInstanceState == null) shared(intent)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        shared(intent)
    }

    /** Text from another app's Share: it only ever becomes a draft. */
    private fun shared(i: android.content.Intent?) {
        if (i?.action != android.content.Intent.ACTION_SEND || i.type?.startsWith("text/") != true) return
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
