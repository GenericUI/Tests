package com.nexustools.genericui.tests.android

import java.lang.reflect.InvocationTargetException
import java.util.Properties
import java.util.function.Function
import org.robolectric.android.AndroidSdkShadowMatcher
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.annotation.ResourcesMode
import org.robolectric.annotation.SQLiteMode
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
import org.robolectric.pluginapi.MethodHandleDecorator
import org.robolectric.pluginapi.SdkPicker
import org.robolectric.pluginapi.config.ConfigurationStrategy
import org.robolectric.pluginapi.config.GlobalConfigProvider
import org.robolectric.plugins.SdkCollection
import org.robolectric.util.inject.Injector

/**
 * Process-level JVM entrypoint (`bootstrapMainClass`) for Robolectric-backed Android host tests.
 *
 * Prepares Robolectric's [AndroidSandbox] (excluding `org.jacoco`, `javax.xml`, `org.w3c`, and
 * `org.xml` from sandbox acquisition), sets up the Android test environment, optionally installs
 * `com.nexustools.genericui.tests.android.RoboElectricJestEnvironment` reflectively when `:tests`
 * is present on the classpath, invokes `-Dkjest.generatedMainClass`, and tears down cleanly.
 */
object AndroidHostSandboxBootstrapMain {

    const val GENERATED_MAIN_CLASS_PROPERTY: String = "kjest.generatedMainClass"
    const val APP_DESCRIPTOR_CLASS_PROPERTY: String = "genericui.appDescriptorClass"
    const val ROBOLECTRIC_SDK_PROPERTY: String = "genericui.robolectric.sdk"
    const val DEFAULT_GENERATED_MAIN_CLASS: String =
        "com.nexustools.knode.jest.generated.GeneratedKJestMainKt"

    val DEFAULT_DO_NOT_ACQUIRE_PACKAGES: Set<String> = setOf(
        "org.jacoco",
        "javax.xml",
        "org.w3c",
        "org.xml"
    )

    private object SandboxHostTarget {
        @Suppress("unused")
        fun anchor() = Unit
    }

    private class SandboxMainInvoker : Function<Array<Any?>, Throwable?> {
        override fun apply(args: Array<Any?>): Throwable? {
            val sandbox = args[0] as AndroidSandbox
            val cfg = args[1] as ConfigurationStrategy.Configuration
            val manifest = args[2] as AndroidManifest
            val generatedMainClassName = args[3] as String
            val descriptorClassName = args[4] as String?
            val cliArgs = args[5] as Array<String>
            val sdk = (args[6] as Number).toInt()

            var failure: Throwable? = null
            sandbox.runOnMainThread {
                val prevCl = Thread.currentThread().contextClassLoader
                Thread.currentThread().contextClassLoader = sandbox.robolectricClassLoader
                val env = sandbox.testEnvironment
                var setUpOk = false
                val shutdownHook = Thread {
                    if (setUpOk) {
                        val hookPrevCl = Thread.currentThread().contextClassLoader
                        Thread.currentThread().contextClassLoader = sandbox.robolectricClassLoader
                        try {
                            try {
                                env.tearDownApplication()
                            } catch (e: Exception) {
                                System.err.println("[AndroidHostSandboxBootstrap] Shutdown tearDownApplication failed: ${e.message}")
                            }
                            try {
                                env.resetState()
                            } catch (e: Exception) {
                                System.err.println("[AndroidHostSandboxBootstrap] Shutdown resetState failed: ${e.message}")
                            }
                        } finally {
                            Thread.currentThread().contextClassLoader = hookPrevCl
                        }
                    }
                }
                try {
                    env.setUpApplicationState("android_host_sandbox_bootstrap", cfg, manifest)
                    setUpOk = true
                    try {
                        Runtime.getRuntime().addShutdownHook(shutdownHook)
                    } catch (e: IllegalStateException) {
                        System.err.println("[AndroidHostSandboxBootstrap] Unable to register shutdown hook: ${e.message}")
                    }

                    installRoboElectricJestEnvironmentIfPresent(
                        classLoader = sandbox.robolectricClassLoader,
                        descriptorClassName = descriptorClassName,
                        sdk = sdk
                    )

                    val jestEnvRegistryCls = Class.forName(
                        "com.nexustools.knode.jest.runner.JestEnvironmentRegistry",
                        true,
                        sandbox.robolectricClassLoader
                    )
                    val jestEnvIfaceCls = Class.forName(
                        "com.nexustools.knode.jest.runner.JestEnvironment",
                        true,
                        sandbox.robolectricClassLoader
                    )
                    val jestRegistryInstance = jestEnvRegistryCls.getField("INSTANCE").get(null)
                    val registerMethod = jestEnvRegistryCls.getMethod("register", jestEnvIfaceCls)
                    val unregisterMethod = jestEnvRegistryCls.getMethod("unregister", jestEnvIfaceCls)
                    var activeTestDepth = 0
                    var testResetCount = 0
                    val perTestIsolationEnv = java.lang.reflect.Proxy.newProxyInstance(
                        sandbox.robolectricClassLoader,
                        arrayOf(jestEnvIfaceCls)
                    ) { proxy, method, proxyArgs ->
                        when (method.name) {
                            "equals" -> proxy === proxyArgs?.getOrNull(0)
                            "hashCode" -> System.identityHashCode(proxy)
                            "toString" -> "AndroidHostRobolectricPerTestEnvironment"
                            "getName" -> "android-host-robolectric-per-test"
                            "setupTest" -> {
                                activeTestDepth += 1
                                Unit
                            }
                            "teardownTest" -> {
                                activeTestDepth = (activeTestDepth - 1).coerceAtLeast(0)
                                if (activeTestDepth == 0) {
                                    testResetCount += 1
                                    try {
                                        if (setUpOk) {
                                            setUpOk = false
                                            env.tearDownApplication()
                                        }
                                    } finally {
                                        env.resetState()
                                        env.setUpApplicationState("android_host_test_$testResetCount", cfg, manifest)
                                        setUpOk = true
                                        installRoboElectricJestEnvironmentIfPresent(
                                            classLoader = sandbox.robolectricClassLoader,
                                            descriptorClassName = descriptorClassName,
                                            sdk = sdk
                                        )
                                    }
                                }
                                Unit
                            }
                            else -> if (method.returnType == Boolean::class.javaPrimitiveType) false else Unit
                        }
                    }
                    registerMethod.invoke(jestRegistryInstance, perTestIsolationEnv)

                    val generatedCls = Class.forName(
                        generatedMainClassName,
                        true,
                        sandbox.robolectricClassLoader
                    )
                    val mainMethod = generatedCls.getMethod("main", Array<String>::class.java)
                    try {
                        mainMethod.invoke(null, cliArgs)
                    } catch (ite: InvocationTargetException) {
                        failure = ite.targetException ?: ite
                    } finally {
                        try {
                            unregisterMethod.invoke(jestRegistryInstance, perTestIsolationEnv)
                        } catch (e: Exception) {
                            System.err.println("[AndroidHostSandboxBootstrap] Failed to unregister isolation env: ${e.message}")
                        }
                    }
                } catch (t: Throwable) {
                    failure = t
                } finally {
                    try {
                        Runtime.getRuntime().removeShutdownHook(shutdownHook)
                    } catch (e: IllegalStateException) {
                        System.err.println("[AndroidHostSandboxBootstrap] Shutdown hook already in progress: ${e.message}")
                    }
                    if (setUpOk) {
                        try {
                            env.tearDownApplication()
                        } catch (tearErr: Throwable) {
                            if (failure == null) {
                                failure = tearErr
                            } else {
                                failure!!.addSuppressed(tearErr)
                            }
                        }
                    }
                    try {
                        env.resetState()
                    } catch (resetErr: Throwable) {
                        if (failure == null) {
                            failure = resetErr
                        } else {
                            failure!!.addSuppressed(resetErr)
                        }
                    }
                    Thread.currentThread().contextClassLoader = prevCl
                }
            }
            return failure
        }

        private fun installRoboElectricJestEnvironmentIfPresent(
            classLoader: ClassLoader,
            descriptorClassName: String?,
            sdk: Int
        ) {
            val envCls = try {
                Class.forName(
                    "com.nexustools.genericui.tests.android.RoboElectricJestEnvironment",
                    true,
                    classLoader
                )
            } catch (_: ClassNotFoundException) {
                return
            }
            val cfgCls = Class.forName(
                "com.nexustools.genericui.tests.android.RobolectricSandboxConfig",
                true,
                classLoader
            )
            val sandboxCfg = try {
                val bootstrapCls = Class.forName(
                    "com.nexustools.genericui.tests.android.RoboElectricBootstrapMain",
                    true,
                    classLoader
                )
                bootstrapCls.getMethod("defaultSandboxConfig").invoke(null)
            } catch (_: Throwable) {
                try {
                    cfgCls.constructors.firstOrNull { it.parameterCount == 0 }
                        ?.apply { isAccessible = true }
                        ?.newInstance()
                        ?: cfgCls.declaredConstructors.firstOrNull {
                            it.parameterCount == 1 && it.parameterTypes[0] == Int::class.javaPrimitiveType
                        }?.apply { isAccessible = true }?.newInstance(sdk)
                } catch (_: Throwable) {
                    null
                }
            } ?: return

            val companion = envCls.getField("Companion").get(null)
            val installMethod = companion.javaClass.getMethod(
                "installInCurrentSandbox",
                String::class.java,
                cfgCls
            )
            installMethod.invoke(companion, descriptorClassName, sandboxCfg)
        }
    }

    init {
        if (System.getProperty("org.bouncycastle.rsa.max_mr_tests") == null) {
            System.setProperty("org.bouncycastle.rsa.max_mr_tests", "0")
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val failure = runInSandbox(args)
        if (failure != null) {
            throw failure
        }
    }

    @JvmStatic
    fun defaultSdk(): Int =
        System.getProperty(ROBOLECTRIC_SDK_PROPERTY)?.trim()?.toIntOrNull()
            ?: System.getProperty("android.sdk")?.trim()?.toIntOrNull()
            ?: System.getProperty("robolectric.sdk")?.trim()?.toIntOrNull()
            ?: 37

    @Suppress("UNCHECKED_CAST")
    @JvmStatic
    fun runInSandbox(
        args: Array<String> = emptyArray(),
        generatedMainClassName: String? = null,
        sdk: Int = defaultSdk()
    ): Throwable? {
        val resolvedMainClass = generatedMainClassName?.trim()?.takeIf { it.isNotEmpty() }
            ?: System.getProperty(GENERATED_MAIN_CLASS_PROPERTY)?.trim()?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_GENERATED_MAIN_CLASS
        val descriptorClass = System.getProperty(APP_DESCRIPTOR_CLASS_PROPERTY)?.trim()?.takeIf { it.isNotEmpty() }

        val globalConfig = Config.Builder().setSdk(sdk).build()
        val sandboxProps = Properties().apply {
            putAll(System.getProperties())
            setProperty("robolectric.graphicsMode", GraphicsMode.Mode.NATIVE.name)
            setProperty("robolectric.looperMode", LooperMode.Mode.PAUSED.name)
            setProperty("robolectric.sqliteMode", SQLiteMode.Mode.NATIVE.name)
            setProperty("robolectric.resourcesMode", ResourcesMode.Mode.BINARY.name)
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
        val methodHandleDecorators = injector.getInstance(Array<MethodHandleDecorator>::class.java).toList()

        val configuration = configurationStrategy.getConfig(
            SandboxHostTarget::class.java,
            SandboxHostTarget::class.java.getDeclaredMethod("anchor")
        )
        val roboConfig = configuration.get(Config::class.java)

        val buildProps = Properties()
        val propsStream = AndroidHostSandboxBootstrapMain::class.java.getResourceAsStream(
            "/com/android/tools/test_config.properties"
        )
        if (propsStream != null) {
            propsStream.use { buildProps.load(it) }
        }
        val manifestFactory = DefaultManifestFactory(buildProps)
        val manifestIdentifier = manifestFactory.identify(roboConfig)
        val appManifest = try {
            createAndroidManifest(manifestIdentifier)
        } catch (_: Throwable) {
            AndroidManifest(null, null, null)
        }

        val selectedSdks = sdkPicker.selectSdks(configuration, appManifest)
        val selectedSdk = selectedSdks.lastOrNull()
            ?: injector.getInstance(SdkCollection::class.java).getSdk(sdk)
        selectedSdk.verifySupportedSdk(AndroidHostSandboxBootstrapMain::class.java.name)

        val interceptors = Interceptors(AndroidInterceptors.all())
        val instrBuilder = InstrumentationConfiguration.newBuilder()
        instrBuilder.doNotAcquirePackage("org.jacoco")
        instrBuilder.doNotInstrumentPackage("org.jacoco")
        for (pkg in DEFAULT_DO_NOT_ACQUIRE_PACKAGES) {
            if (pkg.isNotBlank()) {
                instrBuilder.doNotAcquirePackage(pkg.trim())
            }
        }
        val sysNotAcquire = System.getProperty("org.robolectric.packagesToNotAcquire", "").orEmpty()
        for (pkg in sysNotAcquire.split(',')) {
            if (pkg.isNotBlank()) {
                instrBuilder.doNotAcquirePackage(pkg.trim())
            }
        }
        androidConfigurer.configure(instrBuilder, interceptors)
        androidConfigurer.withConfig(instrBuilder, roboConfig)
        val instrConfig = instrBuilder.build()

        val sandbox = sandboxManager.getAndroidSandbox(
            instrConfig,
            selectedSdk,
            ResourcesMode.Mode.BINARY,
            LooperMode.Mode.PAUSED,
            SQLiteMode.Mode.NATIVE,
            GraphicsMode.Mode.NATIVE
        )
        sandbox.updateModes(SQLiteMode.Mode.NATIVE)
        val shadowMap = shadowProviders.baseShadowMap.newBuilder().build()
        sandbox.replaceShadowMap(shadowMap)
        val classHandler = classHandlerBuilder.build(
            shadowMap,
            AndroidSdkShadowMatcher(selectedSdk.apiLevel),
            interceptors,
            methodHandleDecorators
        )
        sandbox.configure(classHandler, interceptors)

        return try {
            val invokerCls = sandbox.bootstrappedClass<Function<Array<Any?>, Throwable?>>(
                SandboxMainInvoker::class.java
            )
            val invoker = invokerCls.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
            invoker.apply(
                arrayOf(
                    sandbox,
                    configuration,
                    appManifest,
                    resolvedMainClass,
                    descriptorClass,
                    args,
                    sdk
                )
            )
        } finally {
            if (!sandbox.isShutdown) {
                try {
                    sandbox.shutdown()
                } catch (e: Exception) {
                    System.err.println("[AndroidHostSandboxBootstrap] Sandbox shutdown failed: ${e::class.simpleName}: ${e.message}")
                }
            }
        }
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
