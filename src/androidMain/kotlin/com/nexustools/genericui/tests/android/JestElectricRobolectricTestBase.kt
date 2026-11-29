package com.nexustools.genericui.tests.android

import com.nexustools.genericui.android.AndroidPreferenceStoreImpl
import com.nexustools.genericui.android.AndroidViewHandle
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.JestSuiteReport
import com.nexustools.genericui.tests.JestSuiteScope

/**
 * Base class for Android Robolectric suites executed via [RobolectricJestSandbox] and
 * [JestElectricRunner] without any JUnit runner dependencies.
 */
abstract class JestElectricRobolectricTestBase(
    val sandboxConfig: RobolectricSandboxConfig = RobolectricSandboxConfig()
) : RobolectricJestSuite() {

    protected lateinit var androidRunnerImpl: AndroidRobolectricRunnerNativeImpl

    protected open fun beforeEachRobolectricTest() {
        closeActiveApp()
        androidRunnerImpl = AndroidJestElectricBootstrap.install()
    }

    protected open fun afterEachRobolectricTest() {
        if (::androidRunnerImpl.isInitialized) {
            try {
                androidRunnerImpl.closeVisualWindow()
            } catch (_: Throwable) {
            }
        }
        closeActiveApp()
        GenericUI.activeFactory = null
        AndroidViewHandle.activeContext = null
        AndroidPreferenceStoreImpl.applicationContext = null
        JestElectricNativeRegistry.resetToDefault()
    }

    override fun define() {
        beforeEach {
            beforeEachRobolectricTest()
        }
        afterEach {
            afterEachRobolectricTest()
        }
        defineRobolectricSuite()
    }

    protected open fun defineRobolectricSuite() {
    }

    protected fun describeAndroidSuite(
        suiteName: String,
        throwOnFailure: Boolean = true,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport = describeRobolectricSuite(suiteName, throwOnFailure, block)

    protected fun describeRobolectricSuite(
        suiteName: String,
        throwOnFailure: Boolean = true,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport {
        val impl = if (::androidRunnerImpl.isInitialized) {
            androidRunnerImpl
        } else {
            AndroidJestElectricBootstrap.install().also { androidRunnerImpl = it }
        }
        return JestElectricRunner.runSuite(
            suiteName = suiteName,
            visualOnWindows = false,
            throwOnFailure = throwOnFailure,
            runnerImpl = impl,
            block = block
        )
    }
}
