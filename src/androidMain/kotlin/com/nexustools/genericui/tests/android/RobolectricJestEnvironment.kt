package com.nexustools.genericui.tests.android

import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.runner.JestEnvironment
import com.nexustools.knode.jest.runner.JestTestOutcome
import org.robolectric.internal.AndroidSandbox
import org.robolectric.manifest.AndroidManifest
import org.robolectric.pluginapi.config.ConfigurationStrategy

/**
 * `knode:jest` [JestEnvironment] that sets up and resets a Robolectric [AndroidSandbox]
 * per suite/test directly via [RobolectricJestSandbox] with zero JUnit dependencies.
 */
class RobolectricJestEnvironment(
    val config: RobolectricSandboxConfig = RobolectricSandboxConfig()
) : JestEnvironment {

    override val name: String
        get() = "robolectric-sdk${config.sdk}"

    private var sandbox: AndroidSandbox? = null
    private var configuration: ConfigurationStrategy.Configuration? = null
    private var manifest: AndroidManifest? = null
    private var previousContextClassLoader: ClassLoader? = null

    override suspend fun setupSuite(suite: JestSuiteNode) {
        val prepared = RobolectricJestSandbox.prepareEnvironment(config)
        sandbox = prepared.sandbox
        configuration = prepared.configuration
        manifest = prepared.manifest
    }

    override suspend fun teardownSuite(suite: JestSuiteNode) {
        sandbox = null
        configuration = null
        manifest = null
    }

    override suspend fun setupTest(context: JestTestContext) {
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
}
