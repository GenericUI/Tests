package com.nexustools.genericui.tests.android

import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestTestScope

/**
 * Exposes the active [RoboElectricContext] for Android Robolectric tests running on [RoboElectricRunner].
 */
val JestTestScope.roboElectric: RoboElectricContext
    get() {
        val runner = (runnerImpl as? RoboElectricRunner)
            ?: (JestElectricNativeRegistry.current() as? RoboElectricRunner)
            ?: error("JestTestScope.roboElectric is only available when running with RoboElectricRunner.")
        return runner.context
    }

/**
 * Runs [block] with the active [RoboElectricContext] receiver.
 */
fun JestTestScope.withRoboElectric(block: RoboElectricContext.() -> Unit) {
    roboElectric.block()
}
