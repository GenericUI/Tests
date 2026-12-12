package com.nexustools.genericui.tests

/**
 * Cross-platform bridge exposing Android Robolectric environment controls to `commonTest`
 * suites via [JestTestScope.roboElectricBridge] without introducing Android SDK imports
 * into `commonMain` or `commonTest`.
 */
interface RoboElectricPlatformBridge {
    fun setQualifiers(qualifiers: String)
    fun setNightMode(dark: Boolean)
    fun setDisplayMetrics(widthDp: Int, heightDp: Int, densityDpi: Int = 160)
    fun grantPermissions(vararg permissions: String)
    fun denyPermissions(vararg permissions: String)
    fun getNextStartedActivityAction(): String?
    fun getBroadcastActions(): List<String>
    fun getShownToastMessages(): List<String>
    fun dumpNativeViewTree(): String
    fun idleMainLooper(durationMs: Long = 0L)
    fun recreateActivity()
    fun getNextStartedServiceAction(): String?
    fun hasLatestAlertDialog(): Boolean
    fun getLatestAlertDialogTitle(): String?
    fun clearRecordedState()
}
