package com.nexustools.genericui.tests.android

import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.annotation.ResourcesMode
import org.robolectric.annotation.SQLiteMode

/**
 * Immutable configuration for a JUnit-free [RobolectricJestSandbox] / [RoboElectricRunner]
 * execution environment.
 */
data class RobolectricSandboxConfig(
    val sdk: Int = 37,
    val doNotAcquireClasses: Set<String> = emptySet(),
    val doNotAcquirePackages: Set<String> = DEFAULT_DO_NOT_ACQUIRE_PACKAGES,
    val instrumentedPackages: Set<String> = emptySet(),
    val resourcesMode: ResourcesMode.Mode = ResourcesMode.Mode.BINARY,
    val looperMode: LooperMode.Mode = LooperMode.Mode.PAUSED,
    val sqliteMode: SQLiteMode.Mode = SQLiteMode.Mode.NATIVE,
    val graphicsMode: GraphicsMode.Mode = GraphicsMode.Mode.NATIVE,
    val manifestPath: String? = null,
    val qualifiers: String? = null
) {
    companion object {
        val DEFAULT_DO_NOT_ACQUIRE_PACKAGES: Set<String> = setOf(
            "org.jacoco",
            "javax.xml",
            "org.w3c",
            "org.xml"
        )
    }
}
