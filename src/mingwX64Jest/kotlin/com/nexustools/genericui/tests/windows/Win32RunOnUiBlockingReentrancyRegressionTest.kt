@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.tests.windows

import com.nexustools.genericui.component.layout.Box
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.windows.WindowsApplicationNativeImpl
import com.nexustools.genericui.windows.WindowsNativeFactory
import com.nexustools.genericui.windows.WindowsUiThreadDispatcherNativeImpl
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import platform.windows.GetCurrentThreadId
import kotlin.concurrent.AtomicInt

/**
 * Regression tests for Win32 `runOnUiBlocking` re-entrancy self-deadlock prevention,
 * UI thread binding state, and cross-thread synchronous UI marshaling.
 */
@JestSuite
val win32RunOnUiBlockingReentrancyRegressionSuite: JestSuiteNode = jestSuite("Win32RunOnUiBlockingReentrancyRegressionTest") {
    beforeEach {
        val dispatcher = WindowsUiThreadDispatcherNativeImpl()
        GenericUiThreading.customDispatcherOverride = dispatcher
        GenericUI.activeFactory = WindowsNativeFactory()
        WindowsApplicationNativeImpl.interactiveWin32GuiEnabled = true
        WindowsUiThreadDispatcherNativeImpl.attachCurrentThreadAsUiThread()
    }

    afterEach {
        WindowsUiThreadDispatcherNativeImpl.drainPendingUiQueue()
        WindowsApplicationNativeImpl.interactiveWin32GuiEnabled = false
        GenericUI.activeFactory = null
    }

    it("prevents main-thread re-entrant self-deadlock inside runOnLogic and preserves FIFO order") {
        val mainTid = GetCurrentThreadId().toInt()
        val executionLog = mutableListOf<String>()
        var observedUiInsideSync = false
        var observedLogicInsideSync = true
        var observedLogicAfterSync = false
        var nestedPeerTid = 0

        GenericUiThreading.runOnLogic {
            executionLog.add("logic-start")

            GenericUiThreading.runOnUi {
                executionLog.add("queued-ui-1")
            }
            GenericUiThreading.runOnUi {
                executionLog.add("queued-ui-2")
            }

            val syncResult = GenericUiThreading.runOnUiSync {
                executionLog.add("sync-ui")
                observedUiInsideSync = GenericUiThreading.isOnUiThread()
                observedLogicInsideSync = GenericUiThreading.isOnLogicThread()

                val container = Box().apply {
                    id = "reentrant-box"
                }
                val label = Text("Reentrant Child").apply {
                    id = "reentrant-label"
                }
                container.addChild(label)
                container.ensureNativeImpl()
                label.ensureNativeImpl()
                nestedPeerTid = GetCurrentThreadId().toInt()
                "ok"
            }

            observedLogicAfterSync = GenericUiThreading.isOnLogicThread()
            expect(syncResult).toBe("ok")
            executionLog.add("logic-end")
        }

        expect(observedUiInsideSync).toBe(true)
        expect(observedLogicInsideSync).toBe(false)
        expect(observedLogicAfterSync).toBe(true)
        expect(nestedPeerTid).toBe(mainTid)
        expect(executionLog).toEqual(
            listOf("logic-start", "queued-ui-1", "queued-ui-2", "sync-ui", "logic-end")
        )
    }

    it("tracks bound Win32 UI thread id and reports UI identity accurately") {
        val mainTid = GetCurrentThreadId().toInt()
        WindowsUiThreadDispatcherNativeImpl.attachCurrentThreadAsUiThread()
        expect(WindowsUiThreadDispatcherNativeImpl.getRegisteredUiThreadId()).toBe(mainTid)
        expect(GenericUiThreading.isOnUiThread()).toBe(true)
    }

    it("marshals cross-thread runOnUiSync onto the main Win32 UI thread without deadlocking") {
        val mainTid = GetCurrentThreadId().toInt()
        val workerObservedTid = AtomicInt(0)
        val workerDone = AtomicInt(0)

        runBlocking {
            val job = launch(Dispatchers.Default) {
                val tidOnUi = GenericUiThreading.runOnUiSync {
                    GetCurrentThreadId().toInt()
                }
                workerObservedTid.value = tidOnUi
                workerDone.value = 1
            }

            var pumps = 0
            while (workerDone.value == 0 && pumps < 5000) {
                WindowsUiThreadDispatcherNativeImpl.drainPendingUiQueue()
                pumps++
                delay(1L)
            }
            job.join()
        }

        expect(workerDone.value).toBe(1)
        expect(workerObservedTid.value).toBe(mainTid)
    }
}
