package com.nexustools.genericui.tests.android

import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.JestTestScope
import com.nexustools.genericui.tests.roboElectricBridgeAndDisplaySuite
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine
import java.util.function.Supplier
import kotlinx.coroutines.runBlocking
import org.robolectric.RuntimeEnvironment

internal class SandboxedExecutorLifecycleProvider : Supplier<JestSuiteNode> {
    override fun get(): JestSuiteNode = JestElectricRunner.suite(
        suiteName = "SandboxedExecutorLifecycle",
        visualOnWindows = false
    ) {
        val log = mutableListOf<String>()

        beforeAll {
            log.add("beforeAll")
        }
        beforeEach {
            log.add("beforeEach")
        }
        afterEach {
            log.add("afterEach")
        }
        afterAll {
            log.add("afterAll")
        }

        it("runsTopLevelSandboxedTestWithHooks") {
            val active = JestElectricNativeRegistry.current() as RoboElectricRunner
            expect(active.usesRobolectricSandbox).toBe(true)
            expect(log.first()).toEqual("beforeAll")
            expect(log.last()).toEqual("beforeEach")
        }

        describe("nestedDescribeBlock") {
            it("inheritsParentHooksAndRunsInsideSandbox") {
                expect(log.contains("beforeAll")).toBe(true)
                expect(log.count { it == "beforeEach" }).toBeGreaterThanOrEqual(2)
            }
        }

        itTodo("pendingSandboxedTodoPlaceholder")
    }
}

internal class SandboxedExecutorFailingProvider : Supplier<JestSuiteNode> {
    override fun get(): JestSuiteNode = JestElectricRunner.suite(
        suiteName = "SandboxedExecutorFailure",
        visualOnWindows = false
    ) {
        it("propagatesAssertionFailureAcrossClassLoaderBoundary") {
            expect("actual").toBe("expected")
        }
    }
}

internal object BootstrapProbeAppDescriptor {
    @Volatile
    var providerInstalled: Boolean = false

    @Volatile
    var resourceInstalled: Boolean = false

    fun create(): GenericUiAppDescriptor = GenericUiAppDescriptor(
        providerInstallers = listOf { providerInstalled = true },
        resourceRegistryInstaller = { resourceInstalled = true }
    )
}

internal object BootstrapProbeGeneratedMain {
    @JvmStatic
    fun main(args: Array<String>) {
        if (!RobolectricJestSandbox.isInsideSandbox()) {
            throw AssertionError("Expected RoboElectricBootstrapMain to run inside AndroidSandbox")
        }
        if (RuntimeEnvironment.getApplication() == null) {
            throw AssertionError("Expected Robolectric Application to be initialized inside sandbox")
        }
        if (JestElectricNativeRegistry.current() !is RoboElectricRunner) {
            throw AssertionError("Expected RoboElectricRunner to be installed inside sandbox")
        }
        if (!BootstrapProbeAppDescriptor.providerInstalled || !BootstrapProbeAppDescriptor.resourceInstalled) {
            throw AssertionError("Expected GenericUiAppDescriptor installers to run inside sandbox")
        }
        val report = runBlocking {
            JestRunnerEngine(
                config = JestRunConfig(colors = false, verbose = false),
                reporters = emptyList(),
                environments = listOf(RoboElectricJestEnvironment())
            ).run(listOf(roboElectricBridgeAndDisplaySuite))
        }
        if (!report.allPassed) {
            val details = report.outcomes.filter { it.failureMessage != null }.joinToString("; ") {
                "${it.fullName}: ${it.failureMessage}"
            }
            throw AssertionError("roboElectricBridgeAndDisplaySuite failed inside bootstrap sandbox: $details")
        }
    }
}

@JestSuite
val robolectricSandboxedSuiteExecutorSuite: JestSuiteNode = jestSuite("RobolectricSandboxedSuiteExecutorTest") {

    it("executesSandboxedSuiteLifecycleNestedDescribeAndTodoViaRobolectricJestSandbox") {
        val report = RobolectricJestSandbox.runSuite(
            name = "SandboxedExecutorLifecycle",
            providerClass = SandboxedExecutorLifecycleProvider::class,
            config = RobolectricSandboxConfig(sdk = 37),
            throwOnFailure = true
        )
        expect(report.allPassed).toBe(true)
        expect(report.passedCount).toEqual(2)
        expect(report.failedCount).toEqual(0)
        expect(report.todoCount).toEqual(1)
    }

    it("propagatesFailuresAndValidatesExecutorGuards") {
        val failReport = RobolectricJestSandbox.runSuite(
            name = "SandboxedExecutorFailure",
            providerClass = SandboxedExecutorFailingProvider::class,
            config = RobolectricSandboxConfig(sdk = 37),
            throwOnFailure = false
        )
        expect(failReport.allPassed).toBe(false)
        expect(failReport.failedCount).toEqual(1)
        val firstFailure = failReport.results.first { !it.passed }
        expect(firstFailure.failureMessage?.isNotEmpty() == true).toBe(true)

        val directExecutor = RobolectricSandboxedSuiteExecutor()
        expect(directExecutor.apply(arrayOf(RobolectricSandboxedSuiteExecutor.ACTION_TEARDOWN))).toBeNull()

        var unknownActionErr: Throwable? = null
        try {
            directExecutor.apply(arrayOf("UNKNOWN_ACTION"))
        } catch (t: Throwable) {
            unknownActionErr = t
        }
        expect(unknownActionErr is IllegalStateException).toBe(true)

        val dummyRunner = RoboElectricRunner()
        val pendingScope = JestTestScope.resolveOrCreateScope(dummyRunner, visualOnWindows = false)
        expect(pendingScope.runnerImpl === dummyRunner).toBe(true)
        JestTestScope.cleanupActiveContextScope()
    }

    it("bootstraps AndroidSandbox, appDescriptor installers, RoboElectricJestEnvironment, and commonTest suites via RoboElectricBootstrapMain", timeoutMs = 30_000L) {
        if (!RobolectricJestSandbox.isInsideSandbox()) {
            val prevDesc = System.getProperty(RoboElectricBootstrapMain.APP_DESCRIPTOR_CLASS_PROPERTY)
            System.setProperty(
                RoboElectricBootstrapMain.APP_DESCRIPTOR_CLASS_PROPERTY,
                BootstrapProbeAppDescriptor::class.java.name
            )
            try {
                val failure = RoboElectricBootstrapMain.runInSandbox(
                    args = arrayOf("--verbose"),
                    generatedMainClassName = BootstrapProbeGeneratedMain::class.java.name
                )
                expect(failure).toBeNull()
            } finally {
                if (prevDesc != null) {
                    System.setProperty(RoboElectricBootstrapMain.APP_DESCRIPTOR_CLASS_PROPERTY, prevDesc)
                } else {
                    System.clearProperty(RoboElectricBootstrapMain.APP_DESCRIPTOR_CLASS_PROPERTY)
                }
            }
        }
    }
}
