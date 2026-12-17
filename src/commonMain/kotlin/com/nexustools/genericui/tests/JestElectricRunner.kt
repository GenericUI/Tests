package com.nexustools.genericui.tests

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.knode.jest.dsl.JestLifecycleHook
import com.nexustools.knode.jest.dsl.JestLifecyclePhase
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.dsl.JestTestModifier
import com.nexustools.knode.jest.expect.ExpectFactory
import com.nexustools.knode.jest.reporter.JestReporter
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine
import kotlin.coroutines.cancellation.CancellationException

/**
 * **`JestElectricRunner`** — Unified Cross-Platform UI Testing Engine for GenericUI backed by `knode:jest`.
 *
 * Combines **Jest**-style BDD test suites (`describe`, `it`, `test`, `beforeAll`, `afterAll`,
 * `beforeEach`, `afterEach`, `expect(x).toBe(...)`, `.resolves`/`.rejects`, asymmetric matchers,
 * `FakeTimersController`, snapshots, and TeamCity/console reporters) with **Robolectric**-style
 * application/fragment lifecycle controllers (`launchApp`, `launchFragment`, `findById`,
 * `findByText`, `performClick`, `performTypeText`, `clickMenu`).
 *
 * - **Visual Mode on Windows**: When executed on Windows with `visualOnWindows = true`,
 *   `JestElectricRunner` launches the actual Win32 native window on screen via
 *   `Win32NativeWindowHost`, streams live test banners via [JestElectricVisualBannerReporter],
 *   and performs UI interactions visibly against the live application window.
 * - **Multi-Target Apple / Linux Support**: Supports running suites explicitly against
 *   specific [BackendTarget]s (`runSuiteForTarget` / `runSuiteAcrossTargets`), including
 *   both `BackendTarget.IOS` and `BackendTarget.IPadOS` on Apple UIKit and both
 *   `BackendTarget.Gtk` and `BackendTarget.Kde` on Linux.
 * - **Zero-JUnit Multiplatform Execution**: Runs natively on `knode:jest`'s [JestRunnerEngine]
 *   across JVM Swing, Android host Robolectric (`RobolectricJestSandbox`), Windows, macOS,
 *   Linux, iOS/iPadOS, and Web (`JS` / `WasmJS`).
 */
object JestElectricRunner {

    /**
     * Standalone top-level expectation helper bound to the active `knode:jest` [JestTestContext]
     * when called inside a test, or a fallback [ExpectFactory] otherwise.
     */
    fun <T> expect(actual: T): JestExpectation<T> = JestExpectation(actual)

    fun expect(block: () -> Any?): JestExpectation<() -> Any?> = JestExpectation.fromThunk(block)

    fun <T> expectAsync(block: suspend () -> T): JestExpectation<Any?> =
        JestExpectation.suspending(block)

    /**
     * Builds a standalone `knode:jest` [JestSuiteNode] configured with GenericUI runner lifecycle,
     * snapshot serialization, and automatic controller cleanup — ready for top-level `@JestSuite`
     * discovery via `com.nexustools.knode.jest`.
     */
    fun suite(
        suiteName: String,
        visualOnWindows: Boolean = true,
        perTestTimeoutMs: Long = 15_000L,
        runnerImpl: JestElectricRunnerNativeImpl? = null,
        filePath: String? = null,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteNode {
        val suiteNode = JestSuiteNode(
            name = suiteName,
            modifier = JestTestModifier.NORMAL,
            filePath = filePath,
            parent = null
        )
        suiteNode.defaultTimeoutMs = perTestTimeoutMs
        var savedFactory: NativeFactory? = null
        var activeRunner: JestElectricRunnerNativeImpl? = null
        val serializer = GenericUiComponentSnapshotSerializer()

        val resolveRunner: () -> JestElectricRunnerNativeImpl = {
            activeRunner ?: (runnerImpl ?: JestElectricNativeRegistry.current()).also {
                activeRunner = it
            }
        }

        suiteNode.addHook(
            JestLifecycleHook(JestLifecyclePhase.BEFORE_ALL, perTestTimeoutMs) {
                savedFactory = GenericUI.activeFactory
                resolveRunner().ensureBackendInitialized()
            }
        )
        suiteNode.addHook(
            JestLifecycleHook(JestLifecyclePhase.BEFORE_EACH, perTestTimeoutMs) {
                val effective = resolveRunner()
                val scope = JestTestScope.resolveOrCreateScope(
                    runnerImpl = effective,
                    visualOnWindows = visualOnWindows
                )
                scope.expectMatchers.addSnapshotSerializer(serializer)
            }
        )

        val scope = JestSuiteScope(
            suitePath = suiteName,
            runnerImpl = runnerImpl ?: LazyDelegatingRunnerNativeImpl(resolveRunner),
            visualOnWindows = visualOnWindows,
            perTestTimeoutMs = perTestTimeoutMs,
            suiteNode = suiteNode
        )
        scope.block()

        suiteNode.addHook(
            JestLifecycleHook(JestLifecyclePhase.AFTER_EACH, perTestTimeoutMs) {
                JestTestScope.cleanupActiveContextScope()
                try {
                    activeRunner?.resetPerTestState()
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    println("[JestElectricRunner] resetPerTestState failed: ${t::class.simpleName}: ${t.message}")
                }
            }
        )
        suiteNode.addHook(
            JestLifecycleHook(JestLifecyclePhase.AFTER_ALL, perTestTimeoutMs) {
                try {
                    activeRunner?.closeVisualWindow()
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    println("[JestElectricRunner] closeVisualWindow failed: ${t::class.simpleName}: ${t.message}")
                }
                val prev = savedFactory
                if (prev != null) {
                    GenericUI.initialize(prev)
                } else {
                    GenericUI.activeFactory = null
                }
                savedFactory = null
                activeRunner = null
            }
        )
        return suiteNode
    }

    /**
     * Runs a top-level test suite synchronously via `knode:jest`'s [JestRunnerEngine] and
     * returns a [JestSuiteReport].
     */
    fun runSuite(
        suiteName: String,
        visualOnWindows: Boolean = true,
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 15_000L,
        runnerImpl: JestElectricRunnerNativeImpl? = null,
        config: JestRunConfig = defaultConfig(perTestTimeoutMs),
        additionalReporters: List<JestReporter> = emptyList(),
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport {
        val totalBudgetMs = (perTestTimeoutMs * 8L).coerceAtLeast(30_000L)
        return runJestSuspend(timeoutMs = totalBudgetMs) {
            runSuiteAsync(
                suiteName = suiteName,
                visualOnWindows = visualOnWindows,
                throwOnFailure = throwOnFailure,
                perTestTimeoutMs = perTestTimeoutMs,
                runnerImpl = runnerImpl,
                config = config,
                additionalReporters = additionalReporters,
                block = block
            )
        }
    }

    /**
     * Suspends while executing a top-level test suite through `knode:jest`'s [JestRunnerEngine]
     * (supporting asynchronous JS/Wasm and coroutine tests without blocking).
     */
    suspend fun runSuiteAsync(
        suiteName: String,
        visualOnWindows: Boolean = true,
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 15_000L,
        runnerImpl: JestElectricRunnerNativeImpl? = null,
        config: JestRunConfig = defaultConfig(perTestTimeoutMs),
        additionalReporters: List<JestReporter> = emptyList(),
        activateRegistry: Boolean = false,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport {
        val preRunnerFactory = GenericUI.activeFactory
        val effectiveRunner = runnerImpl ?: JestElectricNativeRegistry.current()
        val rootScope = JestSuiteScope(
            suitePath = suiteName,
            runnerImpl = effectiveRunner,
            visualOnWindows = visualOnWindows,
            perTestTimeoutMs = perTestTimeoutMs
        )
        rootScope.block()

        val reporters = buildList {
            addAll(JestRunnerEngine.buildReporters(config))
            add(JestElectricVisualBannerReporter(effectiveRunner))
            addAll(additionalReporters)
        }
        val env = GenericUiJestEnvironment(
            runnerImpl = effectiveRunner,
            visualOnWindows = visualOnWindows,
            activateRegistry = activateRegistry,
            initialSavedFactory = preRunnerFactory,
            hasInitialSavedFactory = true
        )
        val engine = JestRunnerEngine(
            config = config,
            reporters = reporters,
            environments = listOf(env)
        )
        engine.expectFactory.addSnapshotSerializer(GenericUiComponentSnapshotSerializer())

        val runReport = engine.run(listOf(rootScope.suiteNode))
        val report = JestSuiteReport.fromRunReport(
            suiteName = suiteName,
            runReport = runReport,
            backendName = effectiveRunner.backendName,
            backendTarget = effectiveRunner.backendTarget
        )
        if (throwOnFailure) {
            report.assertAllPassed()
        }
        return report
    }

    /**
     * Runs a top-level test suite against the registered runner for [target] (for example,
     * [BackendTarget.IOS] or [BackendTarget.IPadOS]), temporarily activating that target's
     * runner and `NativeFactory` and restoring the previous state when finished.
     */
    fun runSuiteForTarget(
        suiteName: String,
        target: BackendTarget,
        visualOnWindows: Boolean = true,
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 15_000L,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport {
        val targetRunner = JestElectricNativeRegistry.forTarget(target)
            ?: throw IllegalStateException(
                "No JestElectricRunnerNativeImpl registered for BackendTarget.${target.name} (${target.id})."
            )
        val previousRunner = JestElectricNativeRegistry.current()
        val previousFactory = GenericUI.activeFactory
        JestElectricNativeRegistry.register(targetRunner)
        targetRunner.ensureBackendInitialized()
        return try {
            runSuite(
                suiteName = "$suiteName [${target.displayName}]",
                visualOnWindows = visualOnWindows,
                throwOnFailure = throwOnFailure,
                perTestTimeoutMs = perTestTimeoutMs,
                runnerImpl = targetRunner,
                block = block
            )
        } finally {
            JestElectricNativeRegistry.register(previousRunner)
            if (previousFactory != null) {
                GenericUI.initialize(previousFactory)
            } else {
                GenericUI.activeFactory = null
            }
        }
    }

    /**
     * Suspending variant of [runSuiteForTarget] safe for JS/Wasm and coroutine tests.
     */
    suspend fun runSuiteForTargetAsync(
        suiteName: String,
        target: BackendTarget,
        visualOnWindows: Boolean = true,
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 15_000L,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport {
        val targetRunner = JestElectricNativeRegistry.forTarget(target)
            ?: throw IllegalStateException(
                "No JestElectricRunnerNativeImpl registered for BackendTarget.${target.name} (${target.id})."
            )
        return runSuiteAsync(
            suiteName = "$suiteName [${target.displayName}]",
            visualOnWindows = visualOnWindows,
            throwOnFailure = throwOnFailure,
            perTestTimeoutMs = perTestTimeoutMs,
            runnerImpl = targetRunner,
            activateRegistry = true,
            block = block
        )
    }

    suspend fun runSuiteAcrossTargetsAsync(
        suiteName: String,
        targets: Iterable<BackendTarget>,
        visualOnWindows: Boolean = true,
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 15_000L,
        block: JestSuiteScope.() -> Unit
    ): Map<BackendTarget, JestSuiteReport> {
        val targetList = targets.toList()
        require(targetList.isNotEmpty()) { "Expected at least one BackendTarget to run suite '$suiteName'." }
        val reports = LinkedHashMap<BackendTarget, JestSuiteReport>(targetList.size)
        for (target in targetList) {
            reports[target] = runSuiteForTargetAsync(
                suiteName = suiteName,
                target = target,
                visualOnWindows = visualOnWindows,
                throwOnFailure = throwOnFailure,
                perTestTimeoutMs = perTestTimeoutMs,
                block = block
            )
        }
        return reports
    }

    /**
     * Executes the same suite sequentially across each target in [targets] (for example,
     * `listOf(BackendTarget.IOS, BackendTarget.IPadOS)` or `listOf(BackendTarget.Gtk, BackendTarget.Kde)`)
     * and returns the per-target [JestSuiteReport] map.
     */
    fun runSuiteAcrossTargets(
        suiteName: String,
        targets: Iterable<BackendTarget>,
        visualOnWindows: Boolean = true,
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 15_000L,
        block: JestSuiteScope.() -> Unit
    ): Map<BackendTarget, JestSuiteReport> {
        val targetList = targets.toList()
        require(targetList.isNotEmpty()) { "Expected at least one BackendTarget to run suite '$suiteName'." }
        val reports = LinkedHashMap<BackendTarget, JestSuiteReport>(targetList.size)
        for (target in targetList) {
            reports[target] = runSuiteForTarget(
                suiteName = suiteName,
                target = target,
                visualOnWindows = visualOnWindows,
                throwOnFailure = throwOnFailure,
                perTestTimeoutMs = perTestTimeoutMs,
                block = block
            )
        }
        return reports
    }

    /**
     * Top-level convenience entry point matching Jest's `describe(suiteName) { ... }`.
     */
    fun describe(
        suiteName: String,
        visualOnWindows: Boolean = true,
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 15_000L,
        runnerImpl: JestElectricRunnerNativeImpl? = null,
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport = runSuite(
        suiteName = suiteName,
        visualOnWindows = visualOnWindows,
        throwOnFailure = throwOnFailure,
        perTestTimeoutMs = perTestTimeoutMs,
        runnerImpl = runnerImpl,
        block = block
    )

    /**
     * Entry-point helper for standalone visual test executables (such as `windowsVisualTest` on Windows).
     *
     * Supports `--headless` or `--no-visual` CLI flags to override [visualOnWindows] when needed.
     */
    fun runVisualAppTestMain(
        suiteName: String,
        args: Array<String> = emptyArray(),
        block: JestSuiteScope.() -> Unit
    ): JestSuiteReport {
        val visual = args.none { it == "--headless" || it == "--no-visual" }
        return runSuite(
            suiteName = suiteName,
            visualOnWindows = visual,
            throwOnFailure = true,
            block = block
        )
    }

    private fun defaultConfig(perTestTimeoutMs: Long): JestRunConfig = JestRunConfig(
        timeoutMs = perTestTimeoutMs,
        colors = false,
        verbose = true
    )

    private class LazyDelegatingRunnerNativeImpl(
        private val delegateProvider: () -> JestElectricRunnerNativeImpl
    ) : JestElectricRunnerNativeImpl by delegateProvider()
}
