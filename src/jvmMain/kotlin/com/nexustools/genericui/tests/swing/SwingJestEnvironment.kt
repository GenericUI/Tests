package com.nexustools.genericui.tests.swing

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunnerNativeImpl
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.runner.JestEnvironment
import com.nexustools.knode.jest.runner.JestTestOutcome
import kotlin.coroutines.cancellation.CancellationException

/**
 * `knode:jest` [JestEnvironment] that sets up and tears down the Java Swing
 * [SwingJestElectricRunnerNativeImpl] backend, EDT state, and `GenericUI` active factory
 * without any JUnit runner or `@Before`/`@After` annotations.
 */
class SwingJestEnvironment(
    val headless: Boolean = true,
    private val activateRegistry: Boolean = true
) : JestEnvironment {

    override val name: String
        get() = if (headless) "swing-headless" else "swing-visual"

    var runnerImpl: SwingJestElectricRunnerNativeImpl? = null
        private set

    private var previousFactory: NativeFactory? = null
    private var previousRunner: JestElectricRunnerNativeImpl? = null
    private var previousInteractiveSetting: Boolean = true

    override suspend fun setupSuite(suite: JestSuiteNode) {
        previousFactory = GenericUI.activeFactory
        previousRunner = JestElectricNativeRegistry.current()
        previousInteractiveSetting = SwingApplicationImpl.interactiveSwingGuiEnabled
        val impl = if (activateRegistry) {
            SwingJestElectricBootstrap.install(headless = headless)
        } else {
            SwingJestElectricRunnerNativeImpl(headless = headless).also { it.ensureBackendInitialized() }
        }
        runnerImpl = impl
    }

    override suspend fun teardownSuite(suite: JestSuiteNode) {
        try {
            runnerImpl?.closeVisualWindow()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            System.err.println("[SwingJestEnvironment] closeVisualWindow failed: ${t::class.simpleName}: ${t.message}")
        }
        GenericUiThreading.flushAllQueues()
        SwingApplicationImpl.interactiveSwingGuiEnabled = previousInteractiveSetting
        previousRunner?.let { prev ->
            if (activateRegistry) {
                JestElectricNativeRegistry.register(prev)
            }
        }
        val prevFactory = previousFactory
        if (prevFactory != null) {
            GenericUI.initialize(prevFactory)
        } else {
            GenericUI.activeFactory = null
        }
        runnerImpl = null
        previousRunner = null
        previousFactory = null
    }

    override suspend fun setupTest(context: JestTestContext) {
        runnerImpl?.ensureBackendInitialized()
    }

    override suspend fun teardownTest(context: JestTestContext, outcome: JestTestOutcome?) {
        GenericUiThreading.flushAllQueues()
    }
}
