package com.nexustools.genericui.tests.android

import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.annotation.ResourcesMode
import org.robolectric.annotation.SQLiteMode

/**
 * Immutable configuration for a JUnit-free [RobolectricJestSandbox] execution environment.
 */
data class RobolectricSandboxConfig(
    val sdk: Int = 35,
    val doNotAcquireClasses: Set<String> = emptySet(),
    val doNotAcquirePackages: Set<String> = emptySet(),
    val instrumentedPackages: Set<String> = emptySet(),
    val resourcesMode: ResourcesMode.Mode = ResourcesMode.Mode.BINARY,
    val looperMode: LooperMode.Mode = LooperMode.Mode.PAUSED,
    val sqliteMode: SQLiteMode.Mode = SQLiteMode.Mode.NATIVE,
    val graphicsMode: GraphicsMode.Mode = GraphicsMode.Mode.NATIVE,
    val manifestPath: String? = null,
    val qualifiers: String? = null
)
