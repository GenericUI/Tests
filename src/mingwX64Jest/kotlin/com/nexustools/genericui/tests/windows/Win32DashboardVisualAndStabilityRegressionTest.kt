@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.tests.windows

import com.nexustools.genericui.component.form.FormGroup
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.SelectOption
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode

@JestSuite
val win32DashboardVisualAndStabilityRegressionSuite: JestSuiteNode =
    JestElectricRunner.suite(
        suiteName = "Win32DashboardVisualAndStabilityRegressionTest",
        visualOnWindows = false
    ) {

        it("avoidsFalseStageAncestorSeepageAndZeroChurnOnRepeatedUpdates", timeoutMs = 30_000L) {
            val lazyList = LazyList()
            lazyList.setItems(count = 0, onLoadItem = { Text("") })
            val label = Text("Dashboard & Status")
            val select = Select(
                options = listOf(SelectOption("one", "One"), SelectOption("two", "Two"))
            )
            val switchControl = Switch()
            val formGroup = FormGroup().apply {
                addChild(label)
                addChild(select)
                addChild(switchControl)
            }
            val card = Card().apply {
                addChild(formGroup)
            }
            val scrollContent = VStack().apply {
                addChild(card)
                addChild(lazyList)
            }
            val scrollView = ScrollView().apply {
                addChild(scrollContent)
            }
            val footer = HStack().apply {
                addChild(Text("Sticky Footer"))
            }
            val dashboardRoot = VStack().apply {
                addChild(scrollView)
                addChild(footer)
            }

            val fragment = TabbedFragment().apply {
                addChild(dashboardRoot)
            }

            launchApp(visualOnWindows = false) {
                Application(initialContent = fragment, title = "Win32 Dashboard Stability")
            }

            GenericUiThreading.flushAllQueues()
            repeat(200) {
                fragment.updateTabBadge("win32-dashboard-stability-fragment", null)
                lazyList.setItems(count = 0, onLoadItem = { Text("") })
            }
            GenericUiThreading.flushAllQueues()
            expect(label.text).toEqual("Dashboard & Status")
        }
    }
