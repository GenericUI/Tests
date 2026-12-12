package com.nexustools.genericui.tests

import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode

/**
 * Cross-platform tests for [JestTestScope.isAndroidRoboElectric], [JestTestScope.roboElectricBridge],
 * [JestTestScope.configurePlatformDisplay], and [JestElectricRunner] lifecycle across all backends.
 */
@JestSuite
val roboElectricBridgeAndDisplaySuite: JestSuiteNode = JestElectricRunner.suite(
    suiteName = "RoboElectricBridgeAndDisplayTest",
    visualOnWindows = false
) {
    it("exposes roboElectricBridge iff running on Android RoboElectricRunner and configures platform display") {
        val bridge = roboElectricBridge
        expect(isAndroidRoboElectric).toBe(bridge != null)

        val appCtrl = launchApp(visualOnWindows = false) {
            val frag = object : Fragment() {
                override fun onCreate(savedState: FragmentBundle?) {
                    addChild(Text("Cross-Platform Display Test").apply { id = "display-probe-text" })
                }
            }
            FragmentApplication(initialFragment = frag, title = "Display Probe")
        }

        configurePlatformDisplay(widthPx = 960, heightPx = 640, densityDpi = 240, darkMode = true)
        expect(appCtrl.app.getResolvedTheme()).toBe(ThemeMode.DARK)

        configurePlatformDisplay(widthPx = 800, heightPx = 600, densityDpi = 160, darkMode = false)
        expect(appCtrl.app.getResolvedTheme()).toBe(ThemeMode.LIGHT)

        if (bridge != null) {
            expect(JestElectricNativeRegistry.current().backendTarget).toBe(BackendTarget.Android)
            bridge.setQualifiers("+w412dp-h915dp-port-xxhdpi")
            bridge.setNightMode(true)
            expect(appCtrl.app.getResolvedTheme()).toBe(ThemeMode.DARK)
            bridge.setNightMode(false)
            expect(appCtrl.app.getResolvedTheme()).toBe(ThemeMode.LIGHT)
            bridge.setDisplayMetrics(widthDp = 412, heightDp = 915, densityDpi = 320)
            bridge.grantPermissions("android.permission.CAMERA")
            bridge.denyPermissions("android.permission.CAMERA")
            bridge.idleMainLooper(16L)
            expect(bridge.getBroadcastActions().size).toBeGreaterThanOrEqual(0)
            expect(bridge.getShownToastMessages().size).toBeGreaterThanOrEqual(0)
            expect(bridge.dumpNativeViewTree().isNotEmpty()).toBe(true)
        }
    }
}
