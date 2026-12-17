package com.nexustools.genericui.tests.android

import com.nexustools.genericui.android.AndroidPreferenceStoreImpl
import com.nexustools.genericui.android.AndroidViewHandle
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.tests.GenericUiComponentSnapshotSerializer
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestTestScope
import com.nexustools.knode.jest.dsl.JestLifecycleHook
import com.nexustools.knode.jest.dsl.JestLifecyclePhase
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.runner.JestEnvironment
import com.nexustools.knode.jest.runner.JestTestOutcome
import kotlin.coroutines.cancellation.CancellationException
import org.robolectric.RuntimeEnvironment
import org.robolectric.internal.AndroidSandbox
import org.robolectric.manifest.AndroidManifest
import org.robolectric.pluginapi.config.ConfigurationStrategy

/**
 * `knode:jest` [JestEnvironment] managing per-suite and per-test Android state,
 * `Looper` idling, Robolectric shadow cleanup, and [RoboElectricRunner] lifecycle
 * both inside a warm [AndroidSandbox] and from host-launched Robolectric suites.
 */
class RoboElectricJestEnvironment(
    val config: RobolectricSandboxConfig = RobolectricSandboxConfig()
) : JestEnvironment {

    override val name: String
        get() = "robolectric-sdk${config.sdk}"

    private var sandbox: AndroidSandbox? = null
    private var configuration: ConfigurationStrategy.Configuration? = null
    private var manifest: AndroidManifest? = null
    private var previousContextClassLoader: ClassLoader? = null
    private var runner: RoboElectricRunner? = null
    private val snapshotSerializer = GenericUiComponentSnapshotSerializer()

    override suspend fun setupSuite(suite: JestSuiteNode) {
        if (RobolectricJestSandbox.isInsideSandbox()) {
            runner = installInCurrentSandbox(
                descriptorClassName = System.getProperty("genericui.appDescriptorClass"),
                config = config
            )
            return
        }
        val prepared = RobolectricJestSandbox.prepareEnvironment(config)
        sandbox = prepared.sandbox
        configuration = prepared.configuration
        manifest = prepared.manifest
    }

    override suspend fun teardownSuite(suite: JestSuiteNode) {
        if (RobolectricJestSandbox.isInsideSandbox()) {
            resetRunnerStateSafely(runner)
            runner = null
            return
        }
        sandbox = null
        configuration = null
        manifest = null
        runner = null
    }

    override suspend fun setupTest(context: JestTestContext) {
        if (RobolectricJestSandbox.isInsideSandbox()) {
            val activeRunner = runner ?: installInCurrentSandbox(
                descriptorClassName = System.getProperty("genericui.appDescriptorClass"),
                config = config
            ).also { runner = it }
            activeRunner.ensureBackendInitialized()
            activeRunner.idleAndroidMainLooper(0L)
            context.expect.addSnapshotSerializer(snapshotSerializer)
            JestTestScope.beginContext(
                context = context,
                runnerImpl = activeRunner,
                visualOnWindows = false,
                expectFactoryOverride = context.expect
            )
            return
        }

        val activeSandbox = sandbox ?: return
        val cfg = configuration ?: return
        val appManifest = manifest ?: return
        previousContextClassLoader = Thread.currentThread().contextClassLoader
        Thread.currentThread().contextClassLoader = activeSandbox.robolectricClassLoader
        val tempDirName = context.fullName.replace(Regex("[^a-zA-Z0-9.-]"), "_").take(120)
        activeSandbox.runOnMainThread {
            val prevCl = Thread.currentThread().contextClassLoader
            Thread.currentThread().contextClassLoader = activeSandbox.robolectricClassLoader
            try {
                activeSandbox.testEnvironment.setUpApplicationState(tempDirName, cfg, appManifest)
            } finally {
                Thread.currentThread().contextClassLoader = prevCl
            }
        }
    }

    override suspend fun teardownTest(context: JestTestContext, outcome: JestTestOutcome?) {
        if (RobolectricJestSandbox.isInsideSandbox()) {
            JestTestScope.cleanupActiveContextScope(context)
            resetRunnerStateSafely(runner ?: (JestElectricNativeRegistry.current() as? RoboElectricRunner))
            return
        }

        val activeSandbox = sandbox
        if (activeSandbox != null) {
            activeSandbox.runOnMainThread {
                val prevCl = Thread.currentThread().contextClassLoader
                Thread.currentThread().contextClassLoader = activeSandbox.robolectricClassLoader
                try {
                    try {
                        activeSandbox.testEnvironment.tearDownApplication()
                    } finally {
                        activeSandbox.testEnvironment.resetState()
                    }
                } finally {
                    Thread.currentThread().contextClassLoader = prevCl
                }
            }
        }
        Thread.currentThread().contextClassLoader = previousContextClassLoader
        previousContextClassLoader = null
    }

    companion object {
        /**
         * Installs [RoboElectricRunner], binds Android `Application` context references,
         * and invokes any configured `-Dgenericui.appDescriptorClass` provider/resource
         * installers inside the currently active [AndroidSandbox].
         */
        fun installInCurrentSandbox(
            descriptorClassName: String? = System.getProperty("genericui.appDescriptorClass"),
            config: RobolectricSandboxConfig = RobolectricSandboxConfig()
        ): RoboElectricRunner {
            val appCtx = try {
                RuntimeEnvironment.getApplication()
            } catch (_: Throwable) {
                null
            }
            if (appCtx != null) {
                AndroidViewHandle.activeContext = appCtx
                AndroidPreferenceStoreImpl.applicationContext = appCtx
                try {
                    val cm = appCtx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                    val activeNet = cm?.activeNetwork
                    if (cm != null && activeNet != null) {
                        val shadowCm = org.robolectric.Shadows.shadowOf(cm)
                        val caps = cm.getNetworkCapabilities(activeNet)
                            ?: org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
                        val shadowCaps = org.robolectric.Shadows.shadowOf(caps)
                        shadowCaps.addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        shadowCaps.addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                        shadowCm.setNetworkCapabilities(activeNet, caps)
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    System.err.println("[RoboElectricJestEnvironment] Failed to configure network capabilities: ${e.message}")
                }
            }
            val current = JestElectricNativeRegistry.current()
            val activeRunner = if (current is RoboElectricRunner) {
                current
            } else {
                RoboElectricRunner(config).also { JestElectricNativeRegistry.register(it) }
            }
            activeRunner.ensureBackendInitialized()
            RoboElectricRunner.ensureAppDescriptorProvidersInstalled(descriptorClassName)
            return activeRunner
        }

        /**
         * Attaches warm-sandbox lifecycle hooks (`beforeAll` / `beforeEach` / `afterEach` / `afterAll`)
         * onto [suiteNode] when running directly inside an already-booted [AndroidSandbox].
         */
        internal fun attachWarmSandboxHooks(
            suiteNode: JestSuiteNode,
            perTestTimeoutMs: Long = 30_000L,
            config: RobolectricSandboxConfig = RobolectricSandboxConfig()
        ) {
            val serializer = GenericUiComponentSnapshotSerializer()
            var activeRunner: RoboElectricRunner? = null
            suiteNode.addHook(
                JestLifecycleHook(JestLifecyclePhase.BEFORE_ALL, perTestTimeoutMs) {
                    activeRunner = installInCurrentSandbox(
                        descriptorClassName = System.getProperty("genericui.appDescriptorClass"),
                        config = config
                    )
                }
            )
            suiteNode.addHook(
                JestLifecycleHook(JestLifecyclePhase.BEFORE_EACH, perTestTimeoutMs) {
                    val runner = activeRunner ?: installInCurrentSandbox(config = config).also {
                        activeRunner = it
                    }
                    runner.ensureBackendInitialized()
                    runner.idleAndroidMainLooper(0L)
                    val scope = JestTestScope.resolveOrCreateScope(
                        runnerImpl = runner,
                        visualOnWindows = false
                    )
                    scope.expectMatchers.addSnapshotSerializer(serializer)
                }
            )
            suiteNode.addHook(
                JestLifecycleHook(JestLifecyclePhase.AFTER_EACH, perTestTimeoutMs) {
                    JestTestScope.cleanupActiveContextScope()
                    resetRunnerStateSafely(activeRunner)
                }
            )
            suiteNode.addHook(
                JestLifecycleHook(JestLifecyclePhase.AFTER_ALL, perTestTimeoutMs) {
                    resetRunnerStateSafely(activeRunner)
                    GenericUI.activeFactory = null
                    activeRunner = null
                }
            )
        }

        private fun resetRunnerStateSafely(target: RoboElectricRunner?) {
            if (target == null) return
            try {
                target.resetPerTestAndroidState()
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                System.err.println("[RoboElectricJestEnvironment] resetPerTestAndroidState failed: ${t::class.simpleName}: ${t.message}")
            }
        }
    }
}
