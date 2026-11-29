package com.nexustools.genericui.tests.android

import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestExpectation
import com.nexustools.genericui.tests.JestSuiteScope
import com.nexustools.genericui.tests.JestTestScope
import com.nexustools.genericui.tests.RoboComponentExpectation
import com.nexustools.genericui.tests.RoboNodeInteraction
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.dsl.JestTestModifier

/**
 * Base class for Android Robolectric test suites executed inside [RobolectricJestSandbox]
 * without any JUnit runner or `@RunWith` annotations.
 *
 * Subclasses (or anonymous `object : RobolectricJestSuite()`) implement [define] using standard
 * Jest DSL calls (`describe`, `it`, `test`, `beforeAll`, `afterAll`, `beforeEach`, `afterEach`).
 * Because [RobolectricJestSandbox] instantiates and invokes the suite inside Robolectric's
 * instrumented [org.robolectric.internal.AndroidSandbox], all `android.*`, `RuntimeEnvironment`,
 * and `Shadows` APIs referenced inside [define] resolve directly against Robolectric shadows.
 */
abstract class RobolectricJestSuite {

    private var activeScope: JestSuiteScope? = null

    protected open val visualOnWindows: Boolean
        get() = false

    protected open val perTestTimeoutMs: Long
        get() = 15_000L

    internal fun buildSuiteNode(
        suiteName: String,
        timeoutMs: Long,
        runnerImpl: JestElectricRunnerNativeImpl
    ): JestSuiteNode {
        val node = JestSuiteNode(
            name = suiteName,
            modifier = JestTestModifier.NORMAL,
            filePath = null,
            parent = null
        )
        val effectiveTimeout = timeoutMs.coerceAtLeast(1L)
        node.defaultTimeoutMs = effectiveTimeout
        val scope = JestSuiteScope(
            suitePath = suiteName,
            runnerImpl = runnerImpl,
            visualOnWindows = visualOnWindows,
            perTestTimeoutMs = effectiveTimeout,
            suiteNode = node
        )
        activeScope = scope
        try {
            define()
        } finally {
            activeScope = null
        }
        return node
    }

    abstract fun define()

    private fun requireScope(): JestSuiteScope =
        activeScope ?: error("RobolectricJestSuite DSL methods must be called inside define().")

    protected fun beforeAll(
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend () -> Unit
    ) {
        requireScope().beforeAll(timeoutMs, block)
    }

    protected fun afterAll(
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend () -> Unit
    ) {
        requireScope().afterAll(timeoutMs, block)
    }

    protected fun beforeEach(
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        requireScope().beforeEach(timeoutMs, block)
    }

    protected fun afterEach(
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        requireScope().afterEach(timeoutMs, block)
    }

    protected fun describe(name: String, block: JestSuiteScope.() -> Unit) {
        requireScope().describe(name, block)
    }

    protected fun fdescribe(name: String, block: JestSuiteScope.() -> Unit) {
        requireScope().fdescribe(name, block)
    }

    protected fun describeOnly(name: String, block: JestSuiteScope.() -> Unit) {
        requireScope().describeOnly(name, block)
    }

    protected fun xdescribe(name: String, block: JestSuiteScope.() -> Unit) {
        requireScope().xdescribe(name, block)
    }

    protected fun describeSkip(name: String, block: JestSuiteScope.() -> Unit) {
        requireScope().describeSkip(name, block)
    }

    protected fun it(
        name: String,
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        requireScope().it(name, timeoutMs, block)
    }

    protected fun test(
        name: String,
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        requireScope().test(name, timeoutMs, block)
    }

    protected fun fit(
        name: String,
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        requireScope().fit(name, timeoutMs, block)
    }

    protected fun itOnly(
        name: String,
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        requireScope().itOnly(name, timeoutMs, block)
    }

    protected fun xit(
        name: String,
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit = {}
    ) {
        requireScope().xit(name, timeoutMs, block)
    }

    protected fun itSkip(
        name: String,
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit = {}
    ) {
        requireScope().itSkip(name, timeoutMs, block)
    }

    protected fun itTodo(name: String) {
        requireScope().itTodo(name)
    }

    protected fun itConcurrent(
        name: String,
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        requireScope().itConcurrent(name, timeoutMs, block)
    }

    protected fun itFailing(
        name: String,
        timeoutMs: Long = perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        requireScope().itFailing(name, timeoutMs, block)
    }

    protected fun <T> expect(actual: T): JestExpectation<T> = JestExpectation(actual)

    protected fun expect(block: () -> Any?): JestExpectation<() -> Any?> =
        JestExpectation.fromThunk(block)

    protected fun <T> expectAsync(block: suspend () -> T): JestExpectation<Any?> =
        JestExpectation.suspending(block)

    protected fun expectComponent(component: AbstractComponent?): RoboComponentExpectation =
        RoboComponentExpectation(component)

    protected fun expectNode(interaction: RoboNodeInteraction): RoboComponentExpectation =
        RoboComponentExpectation(interaction.component)

    protected fun currentTestScope(): JestTestScope =
        JestTestScope.resolveOrCreateScope(
            runnerImpl = JestElectricNativeRegistry.current(),
            visualOnWindows = visualOnWindows
        )

    protected fun closeActiveApp() {
        try {
            Application.current?.dispose()
        } catch (_: Throwable) {
        }
    }
}
