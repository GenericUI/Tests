package com.nexustools.genericui.tests.android

import com.nexustools.genericui.android.AndroidPreferenceStoreImpl
import com.nexustools.genericui.android.AndroidViewHandle
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import org.robolectric.RuntimeEnvironment

/**
 * Bootstrapper that installs [RoboElectricRunner] into [JestElectricNativeRegistry]
 * for Android test runs powered by [RobolectricJestSandbox] / [RoboElectricBootstrapMain].
 */
object AndroidJestElectricBootstrap {

    /**
     * Installs and returns a fresh [RoboElectricRunner].
     */
    fun install(config: RobolectricSandboxConfig = RobolectricSandboxConfig()): RoboElectricRunner {
        val appCtx = try {
            RuntimeEnvironment.getApplication()
        } catch (_: Throwable) {
            null
        }
        if (appCtx != null) {
            AndroidViewHandle.activeContext = appCtx
            AndroidPreferenceStoreImpl.applicationContext = appCtx
        }
        val impl = RoboElectricRunner(config)
        impl.ensureBackendInitialized()
        JestElectricNativeRegistry.register(impl)
        return impl
    }

    /**
     * Installs [RoboElectricRunner] into [JestElectricNativeRegistry] if not already active.
     */
    fun installIfEnabled(): RoboElectricRunner {
        val current = JestElectricNativeRegistry.current()
        if (current is RoboElectricRunner) {
            current.ensureBackendInitialized()
            return current
        }
        return install()
    }
}
