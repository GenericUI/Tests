package com.nexustools.genericui.tests.android

import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import com.nexustools.genericui.android.AndroidFrameClock
import com.nexustools.genericui.core.Disposable
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Host-environment [AndroidFrameClock] for Robolectric suites that paces Choreographer VSync frames
 * across virtual looper time so self-rescheduling VBlank render loops settle on `idle()` and advance
 * deterministically under `idleFor(...)`.
 */
internal class RobolectricPacedAndroidFrameClock(
    private val frameIntervalMs: Long = DEFAULT_FRAME_INTERVAL_MS
) : AndroidFrameClock {

    override fun scheduleFrame(onFrame: (timestampMs: Double) -> Unit): Disposable {
        val mainLooper = Looper.getMainLooper()
            ?: error("RobolectricPacedAndroidFrameClock requires an initialized main Looper.")
        val handler = Handler(mainLooper)
        val cancelled = AtomicBoolean(false)
        val disposedFlag = AtomicBoolean(false)
        val postedChoreographerCallback = AtomicReference<Choreographer.FrameCallback?>(null)

        val frameCallback = Choreographer.FrameCallback { frameTimeNanos ->
            postedChoreographerCallback.set(null)
            if (!cancelled.get()) {
                onFrame(frameTimeNanos / 1_000_000.0)
            }
        }

        val triggerFrame = Runnable {
            if (!cancelled.get()) {
                postedChoreographerCallback.set(frameCallback)
                Choreographer.getInstance().postFrameCallback(frameCallback)
            }
        }

        val scheduleDelayed: () -> Unit = {
            if (!cancelled.get()) {
                handler.postDelayed(triggerFrame, frameIntervalMs.coerceAtLeast(1L))
            }
        }
        if (Thread.currentThread() === mainLooper.thread) {
            scheduleDelayed()
        } else {
            handler.post(scheduleDelayed)
        }

        return object : Disposable {
            override var isDisposed: Boolean = false

            override fun dispose() {
                if (!disposedFlag.compareAndSet(false, true)) return
                isDisposed = true
                cancelled.set(true)
                val cleanupAction = Runnable {
                    handler.removeCallbacks(triggerFrame)
                    postedChoreographerCallback.getAndSet(null)?.let { cb ->
                        Choreographer.getInstance().removeFrameCallback(cb)
                    }
                }
                if (Thread.currentThread() === mainLooper.thread) {
                    cleanupAction.run()
                } else {
                    handler.post(cleanupAction)
                }
            }
        }
    }

    companion object {
        const val DEFAULT_FRAME_INTERVAL_MS: Long = 16L
    }
}
