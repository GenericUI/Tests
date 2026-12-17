package com.nexustools.genericui.tests.android

import java.lang.reflect.InvocationTargetException
import java.util.function.Function
import org.robolectric.internal.AndroidSandbox
import org.robolectric.manifest.AndroidManifest
import org.robolectric.pluginapi.config.ConfigurationStrategy

/**
 * Process-level JVM entrypoint (`bootstrapMainClass`) for Android host test execution.
 *
 * Prepares Robolectric's [AndroidSandbox] (with `org.jacoco` and CLI/XML/DOM transport packages
 * excluded from sandbox acquisition), initializes [org.robolectric.android.internal.AndroidTestEnvironment],
 * installs [RoboElectricJestEnvironment] and any `-Dgenericui.appDescriptorClass` providers/resources
 * inside the sandbox, and delegates execution to KJest's generated main (`-Dkjest.generatedMainClass`
 * or [DEFAULT_GENERATED_MAIN_CLASS]) so all unified `commonTest` and `androidHostTest` `@JestSuite`s
 * run inside the instrumented Robolectric sandbox.
 */
object RoboElectricBootstrapMain {

    const val GENERATED_MAIN_CLASS_PROPERTY: String = "kjest.generatedMainClass"
    const val APP_DESCRIPTOR_CLASS_PROPERTY: String = "genericui.appDescriptorClass"
    const val ROBOLECTRIC_SDK_PROPERTY: String = "genericui.robolectric.sdk"
    const val DEFAULT_GENERATED_MAIN_CLASS: String =
        "com.nexustools.knode.jest.generated.GeneratedKJestMainKt"

    private class SandboxMainInvoker : Function<Array<Any?>, Throwable?> {
        override fun apply(args: Array<Any?>): Throwable? {
            val sandbox = args[0] as AndroidSandbox
            val cfg = args[1] as ConfigurationStrategy.Configuration
            val manifest = args[2] as AndroidManifest
            val generatedMainClassName = args[3] as String
            val descriptorClassName = args[4] as String?
            val cliArgs = args[5] as Array<String>
            val sandboxConfig = RobolectricSandboxConfig(sdk = (args[6] as Number).toInt())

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
                                System.err.println("[RoboElectricBootstrap] Shutdown tearDownApplication failed: ${e.message}")
                            }
                            try {
                                env.resetState()
                            } catch (e: Exception) {
                                System.err.println("[RoboElectricBootstrap] Shutdown resetState failed: ${e.message}")
                            }
                        } finally {
                            Thread.currentThread().contextClassLoader = hookPrevCl
                        }
                    }
                }
                try {
                    env.setUpApplicationState("roboelectric_bootstrap", cfg, manifest)
                    setUpOk = true
                    try {
                        Runtime.getRuntime().addShutdownHook(shutdownHook)
                    } catch (e: IllegalStateException) {
                        System.err.println("[RoboElectricBootstrap] Unable to register shutdown hook: ${e.message}")
                    }

                    RoboElectricJestEnvironment.installInCurrentSandbox(
                        descriptorClassName = descriptorClassName,
                        config = sandboxConfig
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
                            "toString" -> "RoboElectricPerTestEnvironment"
                            "getName" -> "roboelectric-per-test"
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
                                        env.setUpApplicationState("roboelectric_test_$testResetCount", cfg, manifest)
                                        setUpOk = true
                                        RoboElectricJestEnvironment.installInCurrentSandbox(
                                            descriptorClassName = descriptorClassName,
                                            config = sandboxConfig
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
                            System.err.println("[RoboElectricBootstrap] Failed to unregister isolation env: ${e.message}")
                        }
                    }
                } catch (t: Throwable) {
                    failure = t
                } finally {
                    try {
                        Runtime.getRuntime().removeShutdownHook(shutdownHook)
                    } catch (e: IllegalStateException) {
                        System.err.println("[RoboElectricBootstrap] Shutdown hook already in progress: ${e.message}")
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
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val failure = runInSandbox(args)
        if (failure != null) {
            throw failure
        }
    }

    @JvmStatic
    fun defaultSandboxConfig(): RobolectricSandboxConfig {
        val sdkProp = System.getProperty(ROBOLECTRIC_SDK_PROPERTY)?.trim()?.toIntOrNull()
            ?: System.getProperty("android.sdk")?.trim()?.toIntOrNull()
            ?: System.getProperty("robolectric.sdk")?.trim()?.toIntOrNull()
            ?: 37
        return RobolectricSandboxConfig(
            sdk = sdkProp,
            doNotAcquirePackages = RobolectricSandboxConfig.DEFAULT_DO_NOT_ACQUIRE_PACKAGES
        )
    }

    /**
     * Prepares [AndroidSandbox] using [config], installs [RoboElectricJestEnvironment] and
     * `-Dgenericui.appDescriptorClass`, and invokes [generatedMainClassName] inside the sandbox.
     */
    @Suppress("UNCHECKED_CAST")
    @JvmStatic
    fun runInSandbox(
        args: Array<String> = emptyArray(),
        generatedMainClassName: String? = null,
        config: RobolectricSandboxConfig = defaultSandboxConfig()
    ): Throwable? {
        val resolvedMainClass = generatedMainClassName?.trim()?.takeIf { it.isNotEmpty() }
            ?: System.getProperty(GENERATED_MAIN_CLASS_PROPERTY)?.trim()?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_GENERATED_MAIN_CLASS
        val descriptorClass = System.getProperty(APP_DESCRIPTOR_CLASS_PROPERTY)?.trim()?.takeIf { it.isNotEmpty() }

        val prepared = RobolectricJestSandbox.prepareEnvironment(config)
        RobolectricJestSandbox.retainEnvironment(config, prepared)
        return try {
            val invokerCls = prepared.sandbox.bootstrappedClass<Function<Array<Any?>, Throwable?>>(
                SandboxMainInvoker::class.java
            )
            val invoker = invokerCls.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
            invoker.apply(
                arrayOf(
                    prepared.sandbox,
                    prepared.configuration,
                    prepared.manifest,
                    resolvedMainClass,
                    descriptorClass,
                    args,
                    config.sdk
                )
            )
        } finally {
            RobolectricJestSandbox.releaseEnvironment(config, prepared)
        }
    }
}
