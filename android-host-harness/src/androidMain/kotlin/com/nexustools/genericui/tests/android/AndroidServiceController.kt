package com.nexustools.genericui.tests.android

import android.app.Service
import org.robolectric.android.controller.ServiceController

/**
 * Robolectric-free public wrapper around Robolectric's [ServiceController] for driving
 * Android [Service] lifecycle transitions in host tests without exposing `org.robolectric.*` types.
 */
class AndroidServiceController<T : Service> internal constructor(
    private val delegate: ServiceController<T>
) {
    fun get(): T = delegate.get()

    fun create(): AndroidServiceController<T> = apply {
        delegate.create()
    }

    fun startCommand(flags: Int = 0, startId: Int = 1): AndroidServiceController<T> = apply {
        delegate.startCommand(flags, startId)
    }

    fun bind(): AndroidServiceController<T> = apply {
        delegate.bind()
    }

    fun unbind(): AndroidServiceController<T> = apply {
        delegate.unbind()
    }

    fun destroy(): AndroidServiceController<T> = apply {
        delegate.destroy()
    }
}
