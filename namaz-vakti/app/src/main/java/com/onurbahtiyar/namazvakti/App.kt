package com.onurbahtiyar.namazvakti

import android.app.Activity
import android.app.Application
import android.os.Bundle

class App : Application(), Application.ActivityLifecycleCallbacks {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityStarted(a: Activity) {
        started++
    }

    override fun onActivityStopped(a: Activity) {
        started--
    }

    override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
    override fun onActivityResumed(a: Activity) = Unit
    override fun onActivityPaused(a: Activity) = Unit
    override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
    override fun onActivityDestroyed(a: Activity) = Unit

    companion object {
        @Volatile
        private var started = 0

        /** Uygulamanın bir ekranı şu an görünüyor mu? */
        val onScreen: Boolean get() = started > 0
    }
}
