package com.nexustools.genericui.tests

import com.nexustools.genericui.tests.android.RoboElectricRunner

internal actual fun createPlatformDefaultJestElectricRunner(): JestElectricRunnerNativeImpl =
    RoboElectricRunner().also { it.ensureBackendInitialized() }
