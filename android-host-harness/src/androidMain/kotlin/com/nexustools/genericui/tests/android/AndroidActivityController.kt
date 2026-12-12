package com.nexustools.genericui.tests.android

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import org.robolectric.android.controller.ActivityController

/**
 * Robolectric-free public wrapper around Robolectric's [ActivityController] for driving
 * Android [Activity] lifecycle transitions in host tests without exposing `org.robolectric.*` types.
 */
class AndroidActivityController<T : Activity> internal constructor(
    private val delegate: ActivityController<T>
) {
    fun get(): T = delegate.get()

    fun create(savedInstanceState: Bundle? = null): AndroidActivityController<T> = apply {
        if (savedInstanceState != null) {
            delegate.create(savedInstanceState)
        } else {
            delegate.create()
        }
    }

    fun start(): AndroidActivityController<T> = apply {
        delegate.start()
    }

    fun resume(): AndroidActivityController<T> = apply {
        delegate.resume()
    }

    fun pause(): AndroidActivityController<T> = apply {
        delegate.pause()
    }

    fun stop(): AndroidActivityController<T> = apply {
        delegate.stop()
    }

    fun destroy(): AndroidActivityController<T> = apply {
        delegate.destroy()
    }

    fun setup(savedInstanceState: Bundle? = null): AndroidActivityController<T> = apply {
        if (savedInstanceState != null) {
            delegate.setup(savedInstanceState)
        } else {
            delegate.setup()
        }
    }

    fun visible(): AndroidActivityController<T> = apply {
        delegate.visible()
    }

    fun newIntent(intent: Intent): AndroidActivityController<T> = apply {
        delegate.newIntent(intent)
    }

    fun configurationChange(newConfiguration: Configuration): AndroidActivityController<T> = apply {
        delegate.configurationChange(newConfiguration)
    }

    fun recreate(): AndroidActivityController<T> = apply {
        delegate.recreate()
    }

    fun saveInstanceState(outState: Bundle): AndroidActivityController<T> = apply {
        delegate.saveInstanceState(outState)
    }
}
