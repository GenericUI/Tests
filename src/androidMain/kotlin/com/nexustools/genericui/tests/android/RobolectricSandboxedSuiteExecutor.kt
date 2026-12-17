package com.nexustools.genericui.tests.android

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.tests.GenericUiComponentSnapshotSerializer
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestTestScope
import com.nexustools.knode.jest.dsl.JestLifecycleHook
import com.nexustools.knode.jest.dsl.JestLifecyclePhase
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestCase
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.dsl.JestTestModifier
import com.nexustools.knode.jest.mock.JestController
import com.nexustools.knode.jest.runner.JestEnvironment
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine
import com.nexustools.knode.jest.runner.JestTestOutcome
import com.nexustools.knode.jest.runner.JestTestStatus
import java.util.function.Function
import java.util.function.Supplier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.robolectric.internal.AndroidSandbox
import org.robolectric.manifest.AndroidManifest
import org.robolectric.pluginapi.config.ConfigurationStrategy

/**
 * ClassLoader-isolated executor instantiated inside [AndroidSandbox.getRobolectricClassLoader].
 *
 * Uses strictly JDK interfaces ([java.util.function.Function], [java.util.function.Supplier]) and
 * shared `java.*` / `org.robolectric.*` un-acquired types across the Host<->Sandbox boundary so
 * Robolectric instrumentation works cleanly under `knode:jest` with zero JUnit classes loaded.
 */
class RobolectricSandboxedSuiteExecutor : Function<Array<Any?>, Any?> {

    private class PreparedTest(
        val index: Int,
        val ownerNodes: List<JestSuiteNode>,
        val testCase: JestTestCase,
        val beforeEachHooks: List<JestLifecycleHook>,
        val afterEachHooks: List<JestLifecycleHook>,
        val effectiveTimeoutMs: Long
    )

    private var sandbox: AndroidSandbox? = null
    private var configuration: ConfigurationStrategy.Configuration? = null
    private var appManifest: AndroidManifest? = null
    private var suiteName: String = ""
    private var rootNode: JestSuiteNode? = null
    private var runnerImpl: RoboElectricRunner? = null
    private val preparedTests = mutableListOf<PreparedTest>()
    private val invokedBeforeAllNodes = linkedSetOf<JestSuiteNode>()
    private val nodesForAfterAll = mutableListOf<JestSuiteNode>()
    private val jestController = JestController()
    private val serializer = GenericUiComponentSnapshotSerializer()
    private var savedFactory: NativeFactory? = null

    override fun apply(args: Array<Any?>): Any? {
        val action = args[0] as String
        return when (action) {
            ACTION_INIT -> handleInit(args)
            ACTION_RUN_TEST -> handleRunTest(args[1] as Int)
            ACTION_TEARDOWN -> handleTeardown()
            else -> error("Unknown RobolectricSandboxedSuiteExecutor action: $action")
        }
    }

    private fun handleInit(args: Array<Any?>): List<Map<String, Any?>> {
        sandbox = args[1] as AndroidSandbox
        configuration = args[2] as ConfigurationStrategy.Configuration
        appManifest = args[3] as AndroidManifest
        suiteName = args[4] as String
        val providerClassName = args[5] as String
        val timeoutMs = (args[6] as Number).toLong()

        savedFactory = GenericUI.activeFactory
        val androidRunner = RoboElectricRunner()
        JestElectricNativeRegistry.register(androidRunner)
        runnerImpl = androidRunner

        val cls = Class.forName(providerClassName, true, sandbox!!.robolectricClassLoader)
        val ctor = cls.getDeclaredConstructor().apply { isAccessible = true }
        val instance = ctor.newInstance()
        val built: JestSuiteNode = when (instance) {
            is Supplier<*> -> instance.get() as JestSuiteNode
            is JestSuiteNode -> instance
            is Function0<*> -> instance.invoke() as JestSuiteNode
            else -> error(
                "Sandboxed suite provider '$providerClassName' must implement Supplier<JestSuiteNode>, " +
                    "Function0<JestSuiteNode>, or extend JestSuiteNode (got ${instance?.javaClass?.name})."
            )
        }
        if (built.defaultTimeoutMs == null) {
            built.defaultTimeoutMs = timeoutMs
        }
        rootNode = built
        preparedTests.clear()
        invokedBeforeAllNodes.clear()
        nodesForAfterAll.clear()

        flattenTests(
            node = built,
            ownerChain = listOf(built),
            inheritedBeforeEach = emptyList(),
            inheritedAfterEach = emptyList(),
            defaultTimeout = timeoutMs
        )

        return preparedTests.map { prep ->
            mapOf(
                "index" to prep.index,
                "name" to prep.testCase.name,
                "ancestors" to prep.testCase.ancestors,
                "modifier" to prep.testCase.modifier.name,
                "timeoutMs" to prep.effectiveTimeoutMs,
                "concurrent" to prep.testCase.concurrent
            )
        }
    }

    private fun flattenTests(
        node: JestSuiteNode,
        ownerChain: List<JestSuiteNode>,
        inheritedBeforeEach: List<JestLifecycleHook>,
        inheritedAfterEach: List<JestLifecycleHook>,
        defaultTimeout: Long
    ) {
        val nodeBeforeEach = inheritedBeforeEach + node.hooks.filter { it.phase == JestLifecyclePhase.BEFORE_EACH }
        val nodeAfterEach = node.hooks.filter { it.phase == JestLifecyclePhase.AFTER_EACH } + inheritedAfterEach
        val effectiveDefault = node.defaultTimeoutMs ?: defaultTimeout

        if (node !in nodesForAfterAll) {
            nodesForAfterAll.add(node)
        }

        for (test in node.tests) {
            val idx = preparedTests.size
            val effectiveTimeout = if (test.timeoutMs != 5000L) test.timeoutMs else effectiveDefault
            preparedTests.add(
                PreparedTest(
                    index = idx,
                    ownerNodes = ownerChain,
                    testCase = test,
                    beforeEachHooks = nodeBeforeEach,
                    afterEachHooks = nodeAfterEach,
                    effectiveTimeoutMs = effectiveTimeout
                )
            )
        }

        for (child in node.children) {
            flattenTests(
                node = child,
                ownerChain = ownerChain + child,
                inheritedBeforeEach = nodeBeforeEach,
                inheritedAfterEach = nodeAfterEach,
                defaultTimeout = effectiveDefault
            )
        }
    }

    private fun handleRunTest(testIndex: Int): Throwable? {
        val prep = preparedTests[testIndex]
        val activeSandbox = sandbox ?: error("Robolectric sandbox not initialized")
        val cfg = configuration ?: error("Robolectric configuration not initialized")
        val manifest = appManifest ?: error("Robolectric manifest not initialized")

        var capturedFailure: Throwable? = null
        activeSandbox.runOnMainThread {
            val prevCl = Thread.currentThread().contextClassLoader
            Thread.currentThread().contextClassLoader = activeSandbox.robolectricClassLoader
            val env = activeSandbox.testEnvironment
            val tempDirName = sanitizeTempDir("${suiteName}_${prep.testCase.name}")
            var setUpOk = false
            try {
                env.setUpApplicationState(tempDirName, cfg, manifest)
                setUpOk = true
                val activeRunner = runnerImpl ?: RoboElectricRunner().also {
                    JestElectricNativeRegistry.register(it)
                    runnerImpl = it
                }
                activeRunner.ensureBackendInitialized()

                for (owner in prep.ownerNodes) {
                    if (invokedBeforeAllNodes.add(owner)) {
                        for (hook in owner.hooks) {
                            if (hook.phase == JestLifecyclePhase.BEFORE_ALL) {
                                runBlocking {
                                    withTimeout(hook.timeoutMs.coerceAtLeast(1L)) {
                                        hook.block()
                                    }
                                }
                            }
                        }
                    }
                }

                val singleSuite = JestSuiteNode(
                    name = prep.testCase.ancestors.firstOrNull() ?: suiteName,
                    modifier = JestTestModifier.NORMAL,
                    filePath = prep.testCase.filePath,
                    parent = null
                )
                singleSuite.defaultTimeoutMs = prep.effectiveTimeoutMs
                for (hook in prep.beforeEachHooks) {
                    singleSuite.addHook(hook)
                }
                singleSuite.addTest(
                    JestTestCase(
                        name = prep.testCase.name,
                        ancestors = prep.testCase.ancestors,
                        timeoutMs = prep.effectiveTimeoutMs,
                        retries = prep.testCase.retries,
                        modifier = prep.testCase.modifier,
                        concurrent = false,
                        filePath = prep.testCase.filePath,
                        block = prep.testCase.block
                    )
                )
                for (hook in prep.afterEachHooks) {
                    singleSuite.addHook(hook)
                }

                val perTestEnv = object : JestEnvironment {
                    override val name: String = "android-robolectric-sandbox"

                    override suspend fun setupTest(context: JestTestContext) {
                        context.expect.addSnapshotSerializer(serializer)
                        JestTestScope.beginContext(
                            context = context,
                            runnerImpl = activeRunner,
                            visualOnWindows = false,
                            expectFactoryOverride = context.expect
                        )
                    }

                    override suspend fun teardownTest(context: JestTestContext, outcome: JestTestOutcome?) {
                        JestTestScope.cleanupActiveContextScope(context)
                        try {
                            activeRunner.resetPerTestAndroidState()
                        } catch (t: Throwable) {
                            if (t is CancellationException) throw t
                            System.err.println("[RobolectricSandboxedSuiteExecutor] teardownTest reset failed: ${t::class.simpleName}: ${t.message}")
                        }
                    }
                }

                val engine = JestRunnerEngine(
                    config = JestRunConfig(timeoutMs = prep.effectiveTimeoutMs),
                    reporters = emptyList(),
                    environments = listOf(perTestEnv),
                    jestController = jestController
                )
                engine.expectFactory.addSnapshotSerializer(serializer)

                val report = runBlocking {
                    engine.run(listOf(singleSuite))
                }
                val failedOutcome = report.outcomes.firstOrNull { it.status == JestTestStatus.FAILED }
                if (failedOutcome != null) {
                    capturedFailure = failedOutcome.error
                        ?: AssertionError(failedOutcome.failureMessage ?: "Test failed")
                }
            } catch (t: Throwable) {
                capturedFailure = t
            } finally {
                if (setUpOk) {
                    try {
                        env.tearDownApplication()
                    } catch (tearErr: Throwable) {
                        if (capturedFailure == null) {
                            capturedFailure = tearErr
                        } else {
                            capturedFailure!!.addSuppressed(tearErr)
                        }
                    }
                }
                try {
                    env.resetState()
                } catch (resetErr: Throwable) {
                    if (capturedFailure == null) {
                        capturedFailure = resetErr
                    } else {
                        capturedFailure!!.addSuppressed(resetErr)
                    }
                }
                Thread.currentThread().contextClassLoader = prevCl
            }
        }
        return capturedFailure
    }

    private fun handleTeardown(): Throwable? {
        val activeSandbox = sandbox ?: return null
        var capturedFailure: Throwable? = null
        activeSandbox.runOnMainThread {
            val prevCl = Thread.currentThread().contextClassLoader
            Thread.currentThread().contextClassLoader = activeSandbox.robolectricClassLoader
            try {
                for (node in nodesForAfterAll.asReversed()) {
                    if (node in invokedBeforeAllNodes) {
                        for (hook in node.hooks) {
                            if (hook.phase == JestLifecyclePhase.AFTER_ALL) {
                                try {
                                    runBlocking {
                                        withTimeout(hook.timeoutMs.coerceAtLeast(1L)) {
                                            hook.block()
                                        }
                                    }
                                } catch (t: Throwable) {
                                    if (capturedFailure == null) {
                                        capturedFailure = t
                                    } else {
                                        capturedFailure!!.addSuppressed(t)
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                try {
                    runnerImpl?.resetPerTestAndroidState()
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    System.err.println("[RobolectricSandboxedSuiteExecutor] finally reset failed: ${t::class.simpleName}: ${t.message}")
                }
                val prev = savedFactory
                if (prev != null) {
                    GenericUI.initialize(prev)
                } else {
                    GenericUI.activeFactory = null
                }
                JestElectricNativeRegistry.resetToDefault()
                Thread.currentThread().contextClassLoader = prevCl
            }
        }
        return capturedFailure
    }

    private fun sanitizeTempDir(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9.-]"), "_")
        return if (cleaned.length > 120) cleaned.substring(0, 120) else cleaned
    }

    companion object {
        const val ACTION_INIT = "INIT"
        const val ACTION_RUN_TEST = "RUN_TEST"
        const val ACTION_TEARDOWN = "TEARDOWN"
    }
}
