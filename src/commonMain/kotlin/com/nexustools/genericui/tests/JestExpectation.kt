package com.nexustools.genericui.tests

import com.nexustools.knode.jest.dsl.expect as knodeExpect
import com.nexustools.knode.jest.expect.AsymmetricMatcher
import com.nexustools.knode.jest.expect.ExpectFactory
import com.nexustools.knode.jest.expect.Expectation
import com.nexustools.knode.jest.expect.SuspendExpectation
import com.nexustools.knode.jest.expect.UnsetMatcherValue
import kotlin.reflect.KClass

/**
 * Jest-style fluent expectation (`expect(actual).toBe(...)`, `.not`, `.resolves`, `.rejects`,
 * mocks, snapshots, asymmetric matchers, numeric, string, collection, and exception matchers)
 * delegating directly via composition to `knode:jest`'s [Expectation].
 */
class JestExpectation<T> internal constructor(
    private val inner: Expectation<T>
) {
    constructor(
        actual: T,
        factory: ExpectFactory = resolveActiveFactory()
    ) : this(factory.invoke(actual))

    val actual: T
        get() = inner.actual

    val isNot: Boolean
        get() = inner.isNot

    val not: JestExpectation<T>
        get() = JestExpectation(inner.not)

    val resolves: SuspendExpectation
        get() = inner.resolves

    val rejects: SuspendExpectation
        get() = inner.rejects

    fun unwrap(): Expectation<T> = inner

    fun toBe(expected: Any?) = inner.toBe(expected)

    fun toEqual(expected: Any?) = inner.toEqual(expected)

    fun toStrictEqual(expected: Any?) = inner.toStrictEqual(expected)

    fun toBeNull() = inner.toBeNull()

    fun toBeNotNull() = inner.toBeNotNull()

    fun toBeDefined() = inner.toBeDefined()

    fun toBeUndefined() = inner.toBeUndefined()

    fun toBeTruthy() = inner.toBeTruthy()

    fun toBeFalsy() = inner.toBeFalsy()

    fun toBeNaN() = inner.toBeNaN()

    fun toBeGreaterThan(expected: Number) = inner.toBeGreaterThan(expected)

    fun toBeGreaterThanOrEqual(expected: Number) = inner.toBeGreaterThanOrEqual(expected)

    fun toBeLessThan(expected: Number) = inner.toBeLessThan(expected)

    fun toBeLessThanOrEqual(expected: Number) = inner.toBeLessThanOrEqual(expected)

    fun toBeCloseTo(expected: Number, numDigits: Int = 2) = inner.toBeCloseTo(expected, numDigits)

    fun toMatch(pattern: Regex) = inner.toMatch(pattern)

    fun toMatch(pattern: String) = inner.toMatch(pattern)

    fun toContain(item: Any?) = inner.toContain(item)

    fun toContainEqual(expected: Any?) = inner.toContainEqual(expected)

    fun toHaveLength(expected: Int) = inner.toHaveLength(expected)

    fun toHaveProperty(keyPath: String, expectedValue: Any? = UnsetMatcherValue) =
        inner.toHaveProperty(keyPath, expectedValue)

    fun toHaveProperty(keyPath: List<String>, expectedValue: Any? = UnsetMatcherValue) =
        inner.toHaveProperty(keyPath, expectedValue)

    fun toMatchObject(subset: Map<String, Any?>) = inner.toMatchObject(subset)

    fun toMatchObject(subset: Any) = inner.toMatchObject(subset)

    fun toBeInstanceOf(expectedClass: KClass<*>) = inner.toBeInstanceOf(expectedClass)

    fun toThrow() = inner.toThrow()

    fun toThrow(expectedMessage: String) = inner.toThrow(expectedMessage)

    fun toThrow(expectedPattern: Regex) = inner.toThrow(expectedPattern)

    fun toThrow(expectedClass: KClass<out Throwable>) = inner.toThrow(expectedClass)

    fun toThrow(expectedError: Throwable) = inner.toThrow(expectedError)

    fun toThrow(matcher: AsymmetricMatcher) = inner.toThrow(matcher)

    fun toHaveBeenCalled() = inner.toHaveBeenCalled()

    fun toHaveBeenCalledTimes(expectedCount: Int) = inner.toHaveBeenCalledTimes(expectedCount)

    fun toHaveBeenCalledWith(vararg expectedArgs: Any?) = inner.toHaveBeenCalledWith(*expectedArgs)

    fun toHaveBeenLastCalledWith(vararg expectedArgs: Any?) = inner.toHaveBeenLastCalledWith(*expectedArgs)

    fun toHaveBeenNthCalledWith(nth: Int, vararg expectedArgs: Any?) =
        inner.toHaveBeenNthCalledWith(nth, *expectedArgs)

    fun toHaveReturned() = inner.toHaveReturned()

    fun toHaveReturnedTimes(expectedCount: Int) = inner.toHaveReturnedTimes(expectedCount)

    fun toHaveReturnedWith(expectedValue: Any?) = inner.toHaveReturnedWith(expectedValue)

    fun toHaveLastReturnedWith(expectedValue: Any?) = inner.toHaveLastReturnedWith(expectedValue)

    fun toHaveNthReturnedWith(nth: Int, expectedValue: Any?) = inner.toHaveNthReturnedWith(nth, expectedValue)

    fun toMatchSnapshot(hint: String? = null) = inner.toMatchSnapshot(hint)

    fun toMatchInlineSnapshot(inlineSnapshot: String? = null) = inner.toMatchInlineSnapshot(inlineSnapshot)

    fun toThrowErrorMatchingSnapshot(hint: String? = null) = inner.toThrowErrorMatchingSnapshot(hint)

    fun toThrowErrorMatchingInlineSnapshot(inlineSnapshot: String? = null) =
        inner.toThrowErrorMatchingInlineSnapshot(inlineSnapshot)

    fun toMatchCustom(name: String, vararg expected: Any?) = inner.toMatchCustom(name, *expected)

    companion object {
        internal fun resolveActiveFactory(): ExpectFactory = knodeExpect

        fun fromThunk(
            block: () -> Any?,
            factory: ExpectFactory = resolveActiveFactory()
        ): JestExpectation<() -> Any?> = JestExpectation(factory.invoke(block))

        fun <T> suspending(
            block: suspend () -> T,
            factory: ExpectFactory = resolveActiveFactory()
        ): JestExpectation<Any?> =
            JestExpectation(factory.suspending(block))
    }
}
