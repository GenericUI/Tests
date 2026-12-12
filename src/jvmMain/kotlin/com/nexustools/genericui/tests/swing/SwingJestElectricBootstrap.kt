package com.nexustools.genericui.tests.swing

import com.nexustools.genericui.tests.JestElectricNativeRegistry

/**
 * Bootstrapper that installs [SwingJestElectricRunnerNativeImpl] into [JestElectricNativeRegistry]
 * for Java Swing test runs.
 */
object SwingJestElectricBootstrap {

    /**
     * Installs and returns a fresh [SwingJestElectricRunnerNativeImpl].
     */
    fun install(headless: Boolean = true): SwingJestElectricRunnerNativeImpl {
        val impl = SwingJestElectricRunnerNativeImpl(headless = headless)
        impl.ensureBackendInitialized()
        JestElectricNativeRegistry.register(impl)
        return impl
    }

    /**
     * Installs [SwingJestElectricRunnerNativeImpl] into [JestElectricNativeRegistry] if not already active.
     */
    fun installIfEnabled(): SwingJestElectricRunnerNativeImpl {
        val current = JestElectricNativeRegistry.current()
        if (current is SwingJestElectricRunnerNativeImpl) {
            current.ensureBackendInitialized()
            return current
        }
        return install()
    }
}
