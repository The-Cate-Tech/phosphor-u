// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.catetech.phosphor.u.ui.ActionWindow
import org.catetech.phosphor.u.ui.PhosphorTheme

/** "Phosphor U" in the menu Android shows over selected text, in any app: a small window over
 *  that app, which can hand its answer back in place of the selection. */
class ActionActivity : ComponentActivity() {
    private val vm by lazy { theViewModel() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent.takeIf { it.action == Intent.ACTION_PROCESS_TEXT }?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        if (text.isBlank()) { finish(); return }
        if (savedInstanceState == null || vm.tools.state.value.quick == null)
            vm.tools.pick(text.take(UViewModel.MAX_SHARED), intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false))
        setContent { PhosphorTheme { ActionWindow(vm, onReplace = { answer ->
            setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, answer))
            finish()
        }, onOpen = {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        }, onClose = ::finish) } }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) vm.tools.quickDone()
    }
}
