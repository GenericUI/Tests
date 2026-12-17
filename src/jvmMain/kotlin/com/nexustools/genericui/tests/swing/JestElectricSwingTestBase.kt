package com.nexustools.genericui.tests.swing

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.JestSuiteReport
import com.nexustools.genericui.tests.JestSuiteScope
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestLifecycleHook
import com.nexustools.knode.jest.dsl.JestLifecyclePhase
import com.nexustools.knode.jest.dsl.JestSuiteNode

/**
 * Base class / helper for Java Swing suites running on `knode:jest` via [JestElectricRunner]
 * and [SwingJestEnvironment] (zero JUnit dependencies).
 */
abstract class JestElectricSwingTestBase(
    private val headless: Boolean = true
) {
    protected lateinit var swingRunnerImpl: SwingJestElectricRunnerNativeImpl

    fun setupSwingRunner() {
        swingRunnerImpl = SwingJestElectricBootstrap.install(headless = headless)
    }

    fun tearDownSwingRunner() {
        if (::swingRunnerImpl.isInitialized) {
            try {
                swingRunnerImpl.closeVisualWindow()
            } catch (e: Exception) {
                System.err.println("[JestElectricSwingTestBase] closeVisualWindow failed: ${e.message}")
            }
        }
        GenericUiThreading.flushAllQueues()
        SwingApplicationImpl.interactiveSwingGuiEnabled = true
        GenericUI.activeFactory = null
        JestElectricNativeRegistry.resetToDefault()
    }

    protected fun swingSuite(
        suiteName: String,
        visualOnWindows: Boolean = !headless,
        perTestTimeoutMs: Long = 15_000L,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteNode {
        val impl = SwingJestElectricBootstrap.install(headless = headless)
        swingRunnerImpl = impl
        val node = JestElectricRunner.suite(
            suiteName = suiteName,
            visualOnWindows = visualOnWindows,
            perTestTimeoutMs = perTestTimeoutMs,
            runnerImpl = impl,
            block = block
        )
        node.addHook(
            JestLifecycleHook(JestLifecyclePhase.BEFORE_ALL, perTestTimeoutMs) {
                setupSwingRunner()
            }
        )
        node.addHook(
            JestLifecycleHook(JestLifecyclePhase.AFTER_ALL, perTestTimeoutMs) {
                tearDownSwingRunner()
            }
        )
        return node
    }

    protected fun describeSwingSuite(
        suiteName: String,
        visualOnWindows: Boolean = !headless,
        throwOnFailure: Boolean = true,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport {
        setupSwingRunner()
        return try {
            JestElectricRunner.runSuite(
                suiteName = suiteName,
                visualOnWindows = visualOnWindows,
                throwOnFailure = throwOnFailure,
                runnerImpl = swingRunnerImpl,
                block = block
            )
        } finally {
            tearDownSwingRunner()
        }
    }
}
