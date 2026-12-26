@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.tests.windows

import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.windows.GetCurrentThreadId

@JestSuite
val win32StartupUiThreadDeadlockRegressionSuite: JestSuiteNode =
    JestElectricRunner.suite(
        suiteName = "Win32StartupUiThreadDeadlockRegressionTest",
        visualOnWindows = false
    ) {

        it("startsTabbedFragmentWithDispatchersDefaultWithoutDeadlock", timeoutMs = 20_000L) {
            var uiThreadId = 0u

            val rootTab = VStack().apply {
                addChild(Text("Startup Regression Tab"))
            }
            val fragment = TabbedFragment().apply {
                addChild(rootTab)
            }

            val isOnUiFromDefault = withContext(Dispatchers.Default) {
                GenericUiThreading.isOnUiThread()
            }
            expect(isOnUiFromDefault).toBe(false)

            launchApp(visualOnWindows = false) {
                Application(initialContent = fragment, title = "Win32 Startup Deadlock Regression")
            }

            GenericUiThreading.runOnUi {
                uiThreadId = GetCurrentThreadId()
            }
            GenericUiThreading.flushAllQueues()
            expect(uiThreadId != 0u).toBe(true)
        }
    }
