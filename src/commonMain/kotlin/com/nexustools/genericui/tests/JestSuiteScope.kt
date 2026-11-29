package com.nexustools.genericui.tests

import com.nexustools.knode.jest.dsl.JestLifecycleHook
import com.nexustools.knode.jest.dsl.JestLifecyclePhase
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.JestTestCase
import com.nexustools.knode.jest.dsl.JestTestModifier

/**
 * Receiver scope for `describe(...)` suites executed by [JestElectricRunner], directly building
 * a `knode:jest` [JestSuiteNode] hierarchy with full support for `suspend` tests/hooks, `.only`,
 * `.skip`, `.todo`, `.failing`, `.concurrent`, and nested `describe` blocks.
 */
class JestSuiteScope(
    val suitePath: String,
    internal val runnerImpl: JestElectricRunnerNativeImpl,
    val visualOnWindows: Boolean = true,
    val perTestTimeoutMs: Long = 15_000L,
    internal val suiteNode: JestSuiteNode = JestSuiteNode(
        name = suitePath,
        modifier = JestTestModifier.NORMAL,
        filePath = null,
        parent = null
    )
) {
    init {
        if (suiteNode.defaultTimeoutMs == null) {
            suiteNode.defaultTimeoutMs = perTestTimeoutMs
        }
    }

    fun toKNodeSuite(): JestSuiteNode = suiteNode

    fun beforeAll(
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend () -> Unit
    ) {
        suiteNode.addHook(JestLifecycleHook(JestLifecyclePhase.BEFORE_ALL, timeoutMs, block))
    }

    fun afterAll(
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend () -> Unit
    ) {
        suiteNode.addHook(JestLifecycleHook(JestLifecyclePhase.AFTER_ALL, timeoutMs, block))
    }

    fun beforeEach(
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        suiteNode.addHook(
            JestLifecycleHook(JestLifecyclePhase.BEFORE_EACH, timeoutMs) {
                currentScope().block()
            }
        )
    }

    fun afterEach(
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        suiteNode.addHook(
            JestLifecycleHook(JestLifecyclePhase.AFTER_EACH, timeoutMs) {
                currentScope().block()
            }
        )
    }

    fun test(
        name: String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        registerTest(name, timeoutMs, JestTestModifier.NORMAL, concurrent = false, block = block)
    }

    fun it(
        name: String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        test(name, timeoutMs, block)
    }

    fun fit(
        name: String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        registerTest(name, timeoutMs, JestTestModifier.ONLY, concurrent = false, block = block)
    }

    fun itOnly(
        name: String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        fit(name, timeoutMs, block)
    }

    fun xit(
        name: String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit = {}
    ) {
        registerTest(name, timeoutMs, JestTestModifier.SKIP, concurrent = false, block = block)
    }

    fun itSkip(
        name: String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit = {}
    ) {
        xit(name, timeoutMs, block)
    }

    fun itTodo(name: String) {
        suiteNode.addTest(
            JestTestCase(
                name = name,
                ancestors = suiteNode.ancestors(),
                timeoutMs = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
                retries = suiteNode.resolveRetryTimes(),
                modifier = JestTestModifier.TODO,
                concurrent = false,
                filePath = suiteNode.resolveFilePath(),
                block = null
            )
        )
    }

    fun itConcurrent(
        name: String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        registerTest(name, timeoutMs, JestTestModifier.NORMAL, concurrent = true, block = block)
    }

    fun itFailing(
        name: String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.() -> Unit
    ) {
        registerTest(name, timeoutMs, JestTestModifier.NORMAL, concurrent = false) {
            var failed = false
            try {
                block()
            } catch (_: Throwable) {
                failed = true
            }
            if (!failed) {
                throw AssertionError("Expected failing test \"$name\" to fail, but it passed.")
            }
        }
    }

    fun <T> itEach(
        cases: List<T>,
        nameProvider: (T) -> String,
        timeoutMs: Long = suiteNode.defaultTimeoutMs ?: perTestTimeoutMs,
        block: suspend JestTestScope.(T) -> Unit
    ) {
        for (item in cases) {
            it(nameProvider(item), timeoutMs) {
                block(item)
            }
        }
    }

    fun describe(name: String, block: JestSuiteScope.() -> Unit) {
        addChildSuite(name, JestTestModifier.NORMAL, block)
    }

    fun fdescribe(name: String, block: JestSuiteScope.() -> Unit) {
        addChildSuite(name, JestTestModifier.ONLY, block)
    }

    fun describeOnly(name: String, block: JestSuiteScope.() -> Unit) {
        fdescribe(name, block)
    }

    fun xdescribe(name: String, block: JestSuiteScope.() -> Unit) {
        addChildSuite(name, JestTestModifier.SKIP, block)
    }

    fun describeSkip(name: String, block: JestSuiteScope.() -> Unit) {
        xdescribe(name, block)
    }

    private fun addChildSuite(
        name: String,
        modifier: JestTestModifier,
        block: JestSuiteScope.() -> Unit
    ) {
        val childNode = JestSuiteNode(
            name = name,
            modifier = modifier,
            filePath = suiteNode.resolveFilePath(),
            parent = suiteNode
        )
        suiteNode.addChild(childNode)
        val nestedPath = if (suitePath.isBlank()) name else "$suitePath > $name"
        val childScope = JestSuiteScope(
            suitePath = nestedPath,
            runnerImpl = runnerImpl,
            visualOnWindows = visualOnWindows,
            perTestTimeoutMs = perTestTimeoutMs,
            suiteNode = childNode
        )
        childScope.block()
    }

    private fun registerTest(
        name: String,
        timeoutMs: Long,
        modifier: JestTestModifier,
        concurrent: Boolean,
        block: suspend JestTestScope.() -> Unit
    ) {
        suiteNode.addTest(
            JestTestCase(
                name = name,
                ancestors = suiteNode.ancestors(),
                timeoutMs = timeoutMs,
                retries = suiteNode.resolveRetryTimes(),
                modifier = modifier,
                concurrent = concurrent,
                filePath = suiteNode.resolveFilePath(),
                block = {
                    val scope = JestTestScope.resolveOrCreateScope(
                        runnerImpl = runnerImpl,
                        visualOnWindows = visualOnWindows,
                        expectFactoryOverride = this.expect,
                        testContext = this
                    )
                    scope.expectMatchers.addSnapshotSerializer(GenericUiComponentSnapshotSerializer())
                    scope.block()
                }
            )
        )
    }

    private fun currentScope(): JestTestScope =
        JestTestScope.resolveOrCreateScope(
            runnerImpl = runnerImpl,
            visualOnWindows = visualOnWindows
        )
}
