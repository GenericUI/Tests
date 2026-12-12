package com.nexustools.genericui.tests

import com.nexustools.genericui.tests.swing.SwingJestElectricRunnerNativeImpl

internal actual fun createPlatformDefaultJestElectricRunner(): JestElectricRunnerNativeImpl =
    SwingJestElectricRunnerNativeImpl(headless = true).also { it.ensureBackendInitialized() }
