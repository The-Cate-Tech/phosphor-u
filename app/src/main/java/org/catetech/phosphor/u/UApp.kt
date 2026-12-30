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
    }

    override fun onActivityCreated(a: Activity, b: Bundle?) { windows++; main.removeCallbacks(letGo) }
    override fun onActivityDestroyed(a: Activity) {
        windows--
        // a moment's grace: text after text from another app shouldn't load the model each time
        if (windows == 0 && !a.isChangingConfigurations) main.postDelayed(letGo, if (a is ActionActivity) 120_000 else 0)
    }
    override fun onActivityStarted(a: Activity) {}
    override fun onActivityResumed(a: Activity) {}
    override fun onActivityPaused(a: Activity) {}
    override fun onActivityStopped(a: Activity) {}
    override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
}

fun ComponentActivity.theViewModel(): UViewModel =
    ViewModelProvider(application as UApp, ViewModelProvider.AndroidViewModelFactory.getInstance(application))[UViewModel::class.java]
