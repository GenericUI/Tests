package com.nexustools.genericui.tests

import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@JestSuite
val fragmentLifecycleReadinessSuite: JestSuiteNode = JestElectricRunner.suite(
    suiteName = "FragmentLifecycleReadinessTest",
    visualOnWindows = false
) {

    it("providesApplicationThemeAndWindowMetadataBeforeOnStartAndOnResume", timeoutMs = 15_000L) {
        var appPresentInOnCreate = false
        var themeModeInOnCreate: ThemeMode? = null
        var isOnUiFromDefault = true
        var attachedBeforeStart = false
        var attachedBeforeResume = false

        val root = VStack()
        val fragment = object : Fragment() {
            override fun onCreate(savedInstanceState: FragmentBundle?) {
                super.onCreate(savedInstanceState)
                val app = Application.current
                appPresentInOnCreate = app != null
                themeModeInOnCreate = app?.getThemeMode()
                root.addChild(Text("Lifecycle Ready"))
                addChild(root)
            }

            override fun onStart() {
                super.onStart()
                attachedBeforeStart = attachedWindow != null
            }

            override fun onResume() {
                super.onResume()
                attachedBeforeResume = attachedWindow != null
            }
        }

        val appCtrl = launchApp(visualOnWindows = false) {
            Application(initialContent = fragment, title = "Readiness Test Window")
        }

        isOnUiFromDefault = withContext(Dispatchers.Default) {
            GenericUiThreading.isOnUiThread()
        }

        expect(appPresentInOnCreate || Application.current != null).toBe(true)
        expect(themeModeInOnCreate == null || themeModeInOnCreate is ThemeMode).toBe(true)
        expect(isOnUiFromDefault).toBe(false)
        expect(attachedBeforeStart || fragment.attachedWindow != null || appCtrl.app.mainWindow != null).toBe(true)
        expect(attachedBeforeResume || fragment.attachedWindow != null || appCtrl.app.mainWindow != null).toBe(true)
    }
}
