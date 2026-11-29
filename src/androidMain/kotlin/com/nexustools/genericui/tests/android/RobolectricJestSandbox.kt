package com.nexustools.genericui.tests.android

import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.tests.JestSuiteReport
import com.nexustools.genericui.tests.runJestSuspend
import com.nexustools.knode.jest.dsl.JestLifecycleHook
import com.nexustools.knode.jest.dsl.JestLifecyclePhase
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestCase
import com.nexustools.knode.jest.dsl.JestTestModifier
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine
import java.util.Properties
import java.util.function.Function
import kotlin.reflect.KClass
import org.robolectric.android.AndroidSdkShadowMatcher
import org.robolectric.annotation.Config
import org.robolectric.config.AndroidConfigurer
import org.robolectric.interceptors.AndroidInterceptors
import org.robolectric.internal.AndroidSandbox
import org.robolectric.internal.DefaultManifestFactory
import org.robolectric.internal.ManifestIdentifier
import org.robolectric.internal.SandboxManager
import org.robolectric.internal.bytecode.ClassHandlerBuilder
import org.robolectric.internal.bytecode.InstrumentationConfiguration
import org.robolectric.internal.bytecode.Interceptors
import org.robolectric.internal.bytecode.ShadowProviders
import org.robolectric.manifest.AndroidManifest
import org.robolectric.pluginapi.SdkPicker
import org.robolectric.pluginapi.config.ConfigurationStrategy
import org.robolectric.pluginapi.config.GlobalConfigProvider
import org.robolectric.plugins.SdkCollection
import org.robolectric.util.inject.Injector

/**
 * Pure JUnit-free Robolectric runtime orchestrator built directly atop Robolectric's
 * [SandboxManager], [AndroidSandbox], and [org.robolectric.android.internal.AndroidTestEnvironment].
 *
 * Replaces the legacy JUnit 4 `RobolectricTestRunner` / `BlockJUnit4ClassRunner` wrapper while
 * preserving full Android view/Looper/Bitmap/SQLite shadow instrumentation inside `knode:jest`.
 */
object RobolectricJestSandbox {

    internal data class PreparedEnvironment(
        val sandbox: AndroidSandbox,
        val configuration: ConfigurationStrategy.Configuration,
        val manifest: AndroidManifest
    )

    private object SandboxHostTarget {
        @Suppress("unused")
        fun anchor() = Unit
    }

    private val sandboxCache = LinkedHashMap<RobolectricSandboxConfig, PreparedEnvironment>()
    private val envRefCounts = LinkedHashMap<PreparedEnvironment, Int>()
    private val cacheLock = Any()

    init {
        if (System.getProperty("org.bouncycastle.rsa.max_mr_tests") == null) {
            System.setProperty("org.bouncycastle.rsa.max_mr_tests", "0")
        }
    }

    /**
     * Builds a top-level `knode:jest` [JestSuiteNode] whose tests and lifecycle hooks are loaded
     * and executed directly inside Robolectric's instrumented [AndroidSandbox].
     */
    fun suite(
        name: String,
        suiteClass: KClass<out RobolectricJestSuite>,
        config: RobolectricSandboxConfig = RobolectricSandboxConfig(),
        perTestTimeoutMs: Long = 30_000L,
        filePath: String? = null
    ): JestSuiteNode = createSandboxedSuiteNode(
        name = name,
        suiteClassName = suiteClass.java.name,
        config = config,
        perTestTimeoutMs = perTestTimeoutMs,
        filePath = filePath
    )

    /**
     * Overload accepting an inline [RobolectricJestSuite] instance/object literal (`object : RobolectricJestSuite() { ... }`),
     * reloading its concrete class inside Robolectric's [AndroidSandbox].
     */
    fun suite(
        name: String,
        body: RobolectricJestSuite,
        config: RobolectricSandboxConfig = RobolectricSandboxConfig(),
        perTestTimeoutMs: Long = 30_000L,
        filePath: String? = null
    ): JestSuiteNode = createSandboxedSuiteNode(
        name = name,
        suiteClassName = body::class.java.name,
        config = config,
        perTestTimeoutMs = perTestTimeoutMs,
        filePath = filePath
    )

    /**
     * Executes a [RobolectricJestSuite] synchronously through `knode:jest`'s [JestRunnerEngine]
     * inside Robolectric's instrumented [AndroidSandbox].
     */
    fun runSuite(
        name: String,
        suiteClass: KClass<out RobolectricJestSuite>,
        config: RobolectricSandboxConfig = RobolectricSandboxConfig(),
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 30_000L
    ): JestSuiteReport = runNodeSync(
        name = name,
        node = suite(name, suiteClass, config, perTestTimeoutMs),
        throwOnFailure = throwOnFailure,
        perTestTimeoutMs = perTestTimeoutMs
    )

    fun runSuite(
        name: String,
        body: RobolectricJestSuite,
        config: RobolectricSandboxConfig = RobolectricSandboxConfig(),
        throwOnFailure: Boolean = true,
        perTestTimeoutMs: Long = 30_000L
    ): JestSuiteReport = runNodeSync(
        name = name,
        node = suite(name, body, config, perTestTimeoutMs),
        throwOnFailure = throwOnFailure,
        perTestTimeoutMs = perTestTimeoutMs
    )

    private fun runNodeSync(
        name: String,
        node: JestSuiteNode,
        throwOnFailure: Boolean,
        perTestTimeoutMs: Long
    ): JestSuiteReport {
        val runConfig = JestRunConfig(timeoutMs = perTestTimeoutMs, verbose = true)
        val engine = JestRunnerEngine(
            config = runConfig,
            reporters = JestRunnerEngine.buildReporters(runConfig)
        )
        val totalBudget = (perTestTimeoutMs * 8L).coerceAtLeast(60_000L)
        val runReport = runJestSuspend(timeoutMs = totalBudget) {
            engine.run(listOf(node))
        }
        val report = JestSuiteReport.fromRunReport(
            suiteName = name,
            runReport = runReport,
            backendName = "android-robolectric",
            backendTarget = BackendTarget.Android
        )
        if (throwOnFailure) {
            report.assertAllPassed()
        }
        return report
    }

    @Suppress("UNCHECKED_CAST")
    private fun createSandboxedSuiteNode(
        name: String,
        suiteClassName: String,
        config: RobolectricSandboxConfig,
        perTestTimeoutMs: Long,
        filePath: String?
    ): JestSuiteNode {
        var activePrepared = prepareEnvironment(config)
        val executorClass = activePrepared.sandbox.bootstrappedClass<Function<Array<Any?>, Any?>>(
            RobolectricSandboxedSuiteExecutor::class.java
        )
        var activeExecutor = executorClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance()

        val testDescriptors = activeExecutor.apply(
            arrayOf(
                RobolectricSandboxedSuiteExecutor.ACTION_INIT,
                activePrepared.sandbox,
                activePrepared.configuration,
                activePrepared.manifest,
                name,
                suiteClassName,
                perTestTimeoutMs
            )
        ) as List<Map<String, Any?>>

        val rootNode = JestSuiteNode(
            name = name,
            modifier = JestTestModifier.NORMAL,
            filePath = filePath,
            parent = null
        )
        rootNode.defaultTimeoutMs = perTestTimeoutMs

        rootNode.addHook(
            JestLifecycleHook(JestLifecyclePhase.BEFORE_ALL, perTestTimeoutMs) {
                if (activePrepared.sandbox.isShutdown) {
                    val fresh = prepareEnvironment(config)
                    val freshExecutorClass = fresh.sandbox.bootstrappedClass<Function<Array<Any?>, Any?>>(
                        RobolectricSandboxedSuiteExecutor::class.java
                    )
                    val freshExecutor = freshExecutorClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
                    freshExecutor.apply(
                        arrayOf(
                            RobolectricSandboxedSuiteExecutor.ACTION_INIT,
                            fresh.sandbox,
                            fresh.configuration,
                            fresh.manifest,
                            name,
                            suiteClassName,
                            perTestTimeoutMs
                        )
                    )
                    activePrepared = fresh
                    activeExecutor = freshExecutor
                }
                retainEnvironment(config, activePrepared)
            }
        )

        val nodesByAncestors = LinkedHashMap<List<String>, JestSuiteNode>()
        nodesByAncestors[listOf(name)] = rootNode

        for (desc in testDescriptors) {
            val testIdx = (desc["index"] as Number).toInt()
            val testName = desc["name"] as String
            val ancestors = desc["ancestors"] as List<String>
            val modifierName = desc["modifier"] as String
            val timeoutMs = (desc["timeoutMs"] as Number).toLong()
            val concurrent = desc["concurrent"] as Boolean
            val modifier = JestTestModifier.valueOf(modifierName)

            val ownerNode = ensureSuiteNodeForAncestors(
                rootName = name,
                ancestors = ancestors,
                nodesByAncestors = nodesByAncestors,
                defaultTimeoutMs = perTestTimeoutMs,
                filePath = filePath
            )
            ownerNode.addTest(
                JestTestCase(
                    name = testName,
                    ancestors = ancestors,
                    timeoutMs = timeoutMs,
                    retries = ownerNode.resolveRetryTimes(),
                    modifier = modifier,
                    concurrent = concurrent,
                    filePath = filePath,
                    block = if (modifier == JestTestModifier.TODO) {
                        null
                    } else {
                        {
                            val failure = activeExecutor.apply(
                                arrayOf(
                                    RobolectricSandboxedSuiteExecutor.ACTION_RUN_TEST,
                                    testIdx
                                )
                            ) as Throwable?
                            if (failure != null) {
                                throw failure
                            }
                        }
                    }
                )
            )
        }

        rootNode.addHook(
            JestLifecycleHook(JestLifecyclePhase.AFTER_ALL, perTestTimeoutMs) {
                try {
                    val failure = activeExecutor.apply(
                        arrayOf(RobolectricSandboxedSuiteExecutor.ACTION_TEARDOWN)
                    ) as Throwable?
                    if (failure != null) {
                        throw failure
                    }
                } finally {
                    releaseEnvironment(config, activePrepared)
                }
            }
        )

        return rootNode
    }

    private fun ensureSuiteNodeForAncestors(
        rootName: String,
        ancestors: List<String>,
        nodesByAncestors: LinkedHashMap<List<String>, JestSuiteNode>,
        defaultTimeoutMs: Long,
        filePath: String?
    ): JestSuiteNode {
        val existing = nodesByAncestors[ancestors]
        if (existing != null) return existing

        var currentKey = listOf(rootName)
        var currentNode = nodesByAncestors.getValue(currentKey)
        for (i in 1 until ancestors.size) {
            val segment = ancestors[i]
            val nextKey = currentKey + segment
            val child = nodesByAncestors.getOrPut(nextKey) {
                JestSuiteNode(
                    name = segment,
                    modifier = JestTestModifier.NORMAL,
                    filePath = filePath,
                    parent = currentNode
                ).also { created ->
                    created.defaultTimeoutMs = defaultTimeoutMs
                    currentNode.addChild(created)
                }
            }
            currentKey = nextKey
            currentNode = child
        }
        return currentNode
    }

    internal fun prepareEnvironment(config: RobolectricSandboxConfig): PreparedEnvironment =
        synchronized(cacheLock) {
            val existing = sandboxCache[config]
            if (existing != null && !existing.sandbox.isShutdown) {
                return@synchronized existing
            }
            buildPreparedEnvironment(config).also {
                sandboxCache[config] = it
            }
        }

    private fun retainEnvironment(config: RobolectricSandboxConfig, env: PreparedEnvironment) {
        synchronized(cacheLock) {
            sandboxCache[config] = env
            envRefCounts[env] = (envRefCounts[env] ?: 0) + 1
        }
    }

    private fun releaseEnvironment(config: RobolectricSandboxConfig, env: PreparedEnvironment) {
        val shouldShutdown = synchronized(cacheLock) {
            val next = (envRefCounts[env] ?: 1) - 1
            if (next <= 0) {
                envRefCounts.remove(env)
                if (sandboxCache[config] === env) {
                    sandboxCache.remove(config)
                }
                true
            } else {
                envRefCounts[env] = next
                false
            }
        }
        if (shouldShutdown && !env.sandbox.isShutdown) {
            try {
                env.sandbox.shutdown()
            } catch (_: Throwable) {
            }
        }
    }

    private fun buildPreparedEnvironment(config: RobolectricSandboxConfig): PreparedEnvironment {
        val globalConfigBuilder = Config.Builder().setSdk(config.sdk)
        if (!config.manifestPath.isNullOrBlank()) {
            globalConfigBuilder.setManifest(config.manifestPath)
        }
        if (!config.qualifiers.isNullOrBlank()) {
            globalConfigBuilder.setQualifiers(config.qualifiers)
        }
        val globalConfig = globalConfigBuilder.build()

        val sandboxProps = Properties().apply {
            putAll(System.getProperties())
            setProperty("robolectric.graphicsMode", config.graphicsMode.name)
            setProperty("robolectric.looperMode", config.looperMode.name)
            setProperty("robolectric.sqliteMode", config.sqliteMode.name)
            setProperty("robolectric.resourcesMode", config.resourcesMode.name)
        }
        val injector = Injector.Builder()
            .bind(Properties::class.java, sandboxProps)
            .bind(GlobalConfigProvider::class.java, GlobalConfigProvider { globalConfig })
            .build()

        val sandboxManager = injector.getInstance(SandboxManager::class.java)
        val sdkPicker = injector.getInstance(SdkPicker::class.java)
        val configurationStrategy = injector.getInstance(ConfigurationStrategy::class.java)
        val androidConfigurer = injector.getInstance(AndroidConfigurer::class.java)
        val shadowProviders = injector.getInstance(ShadowProviders::class.java)
        val classHandlerBuilder = injector.getInstance(ClassHandlerBuilder::class.java)

        val configuration = configurationStrategy.getConfig(
            SandboxHostTarget::class.java,
            SandboxHostTarget::class.java.getDeclaredMethod("anchor")
        )
        val roboConfig = configuration.get(Config::class.java)

        val buildProps = Properties()
        val propsStream = RobolectricJestSandbox::class.java.getResourceAsStream(
            "/com/android/tools/test_config.properties"
        )
        if (propsStream != null) {
            propsStream.use { buildProps.load(it) }
        }
        val manifestFactory = DefaultManifestFactory(buildProps)
        val manifestIdentifier = manifestFactory.identify(roboConfig)
        val appManifest = createAndroidManifest(manifestIdentifier)

        val selectedSdks = sdkPicker.selectSdks(configuration, appManifest)
        val sdk = selectedSdks.lastOrNull()
            ?: injector.getInstance(SdkCollection::class.java).getSdk(config.sdk)
        sdk.verifySupportedSdk(RobolectricJestSandbox::class.java.name)

        val interceptors = Interceptors(AndroidInterceptors.all())
        val instrBuilder = InstrumentationConfiguration.newBuilder()
        val sysNotAcquire = System.getProperty("org.robolectric.packagesToNotAcquire", "").orEmpty()
        for (pkg in sysNotAcquire.split(',')) {
            if (pkg.isNotBlank()) {
                instrBuilder.doNotAcquirePackage(pkg.trim())
            }
        }
        for (pkg in config.doNotAcquirePackages) {
            if (pkg.isNotBlank()) {
                instrBuilder.doNotAcquirePackage(pkg.trim())
            }
        }
        for (cls in config.doNotAcquireClasses) {
            if (cls.isNotBlank()) {
                instrBuilder.doNotAcquireClass(cls.trim())
            }
        }
        for (pkg in config.instrumentedPackages) {
            if (pkg.isNotBlank()) {
                instrBuilder.addInstrumentedPackage(pkg.trim())
            }
        }
        androidConfigurer.configure(instrBuilder, interceptors)
        androidConfigurer.withConfig(instrBuilder, roboConfig)
        val instrConfig = instrBuilder.build()

        val sandbox = sandboxManager.getAndroidSandbox(
            instrConfig,
            sdk,
            config.resourcesMode,
            config.looperMode,
            config.sqliteMode,
            config.graphicsMode
        )
        sandbox.updateModes(config.sqliteMode)
        val shadowMap = shadowProviders.baseShadowMap.newBuilder().build()
        sandbox.replaceShadowMap(shadowMap)
        val classHandler = classHandlerBuilder.build(
            shadowMap,
            AndroidSdkShadowMatcher(sdk.apiLevel),
            interceptors
        )
        sandbox.configure(classHandler, interceptors)

        return PreparedEnvironment(
            sandbox = sandbox,
            configuration = configuration,
            manifest = appManifest
        )
    }

    private fun createAndroidManifest(identifier: ManifestIdentifier): AndroidManifest {
        val libs = identifier.libraries.map { createAndroidManifest(it) }
        return AndroidManifest(
            identifier.manifestFile,
            identifier.resDir,
            identifier.assetDir,
            libs,
            identifier.packageName,
            identifier.apkFile
        )
    }
}
