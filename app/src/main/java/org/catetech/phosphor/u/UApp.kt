// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/** One app, one model in memory. The chat window and the small window over other apps
 *  (ActionActivity) are separate to Android, and each would load a model of its own; so the
 *  state belongs to the app instead, and goes when the last window has been closed a while. */
class UApp : Application(), ViewModelStoreOwner, Application.ActivityLifecycleCallbacks {
    override val viewModelStore = ViewModelStore()
    private var windows = 0
    private val main = Handler(Looper.getMainLooper())
    private val letGo = Runnable { if (windows == 0) viewModelStore.clear() }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        registerActivityLifecycleCallbacks(this)
        shortcuts()
    }

    /** Hold the app's icon: straight to a new chat, Talk, a brain dump or Pixel. */
    private fun shortcuts() = runCatching {
        fun one(id: String, label: String, action: String) = android.content.pm.ShortcutInfo.Builder(this, id).setShortLabel(label)
            .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(android.content.Intent(this, MainActivity::class.java).setAction(action)).build()
        getSystemService(android.content.pm.ShortcutManager::class.java)?.dynamicShortcuts =
            listOf(one("new", "New chat", NEW), one("talk", "Talk", TALK), one("dump", "Brain dump", DUMP), one("pixel", "Pixel", PIXEL))
    }

    companion object {
        const val NEW = "org.catetech.phosphor.u.NEW_CHAT"; const val TALK = "org.catetech.phosphor.u.TALK"
        const val DUMP = "org.catetech.phosphor.u.BRAIN_DUMP"; const val PIXEL = "org.catetech.phosphor.u.PIXEL"
    }

    override fun onActivityCreated(a: Activity, b: Bundle?) { windows++; main.removeCallbacks(letGo) }
    override fun onActivityDestroyed(a: Activity) {
        windows--
        // a moment's grace: text after text from another app shouldn't load the model each time
        if (windows == 0 && !a.isChangingConfigurations) main.postDelayed(letGo, if (a is ActionActivity || a is AssistActivity) 120_000 else 0)
    }
    override fun onActivityStarted(a: Activity) {}
    override fun onActivityResumed(a: Activity) {}
    override fun onActivityPaused(a: Activity) {}
    override fun onActivityStopped(a: Activity) {}
    override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
}

fun ComponentActivity.theViewModel(): UViewModel =
    ViewModelProvider(application as UApp, ViewModelProvider.AndroidViewModelFactory.getInstance(application))[UViewModel::class.java]
