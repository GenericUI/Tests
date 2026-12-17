package com.nexustools.genericui.tests

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.runner.JestEnvironment
import com.nexustools.knode.jest.runner.JestTestOutcome
import kotlin.coroutines.cancellation.CancellationException

/**
 * `knode:jest` [JestEnvironment] that manages [JestElectricRunnerNativeImpl], `GenericUI.activeFactory`,
 * snapshot serializers, and per-test [JestTestScope] lifecycle cleanup across a suite execution.
 */
class GenericUiJestEnvironment(
    private val runnerImpl: JestElectricRunnerNativeImpl,
    private val visualOnWindows: Boolean = true,
    private val activateRegistry: Boolean = false,
    private val initialSavedFactory: NativeFactory? = null,
    private val hasInitialSavedFactory: Boolean = false
) : JestEnvironment {

    override val name: String
        get() = "genericui-${runnerImpl.backendName}"

    private var savedFactory: NativeFactory? = null
    private var savedRunner: JestElectricRunnerNativeImpl? = null
    private val snapshotSerializer = GenericUiComponentSnapshotSerializer()

    override suspend fun setupSuite(suite: JestSuiteNode) {
        savedFactory = if (hasInitialSavedFactory) initialSavedFactory else GenericUI.activeFactory
        if (activateRegistry) {
            savedRunner = JestElectricNativeRegistry.current()
            JestElectricNativeRegistry.register(runnerImpl)
        }
        runnerImpl.ensureBackendInitialized()
    }

    override suspend fun teardownSuite(suite: JestSuiteNode) {
        try {
            runnerImpl.closeVisualWindow()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            println("[GenericUiJestEnvironment] closeVisualWindow failed: ${t::class.simpleName}: ${t.message}")
        }
        savedRunner?.let { prev ->
            JestElectricNativeRegistry.register(prev)
        }
        savedRunner = null
        val prevFactory = savedFactory
        if (prevFactory != null) {
            GenericUI.initialize(prevFactory)
        } else {
            GenericUI.activeFactory = null
        }
        savedFactory = null
    }

    override suspend fun setupTest(context: JestTestContext) {
        context.expect.addSnapshotSerializer(snapshotSerializer)
        JestTestScope.beginContext(
            context = context,
            runnerImpl = runnerImpl,
            visualOnWindows = visualOnWindows,
            expectFactoryOverride = context.expect
        )
    }

    override suspend fun teardownTest(context: JestTestContext, outcome: JestTestOutcome?) {
        JestTestScope.cleanupActiveContextScope(context)
        try {
            runnerImpl.resetPerTestState()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            println("[GenericUiJestEnvironment] resetPerTestState failed: ${t::class.simpleName}: ${t.message}")
        }
    }
}
