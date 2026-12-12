package com.nexustools.genericui.tests

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.DockArea
import com.nexustools.genericui.component.dock.DockGroup
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W5MinimalRunnerNativeImpl : JestElectricRunnerNativeImpl {
    override val backendName: String = "w5-minimal"
    override val isVisualWindowActive: Boolean = false
    override fun ensureBackendInitialized() {}
    override fun launchVisualWindowForApp(app: Application, suiteName: String) {}
    override fun updateVisualTestBanner(testName: String, status: String) {}
    override fun pumpUiEvents(durationMs: Long) {}
    override fun performNativeClick(component: AbstractComponent): Boolean = false
    override fun performNativeHover(component: AbstractComponent): Boolean = false
    override fun performNativeFocus(component: AbstractComponent): Boolean = false
    override fun performNativeTypeText(component: AbstractComponent, text: String): Boolean = false
    override fun performNativeMenuClick(app: Application, menuTitle: String, itemLabel: String): Boolean = false
    override fun closeVisualWindow() {}
}

@JestSuite
val wave5TestsModuleCoverageSuite: JestSuiteNode = jestSuite("Wave5TestsModuleCoverageTest") {

    it("covers TextArea, RadioButton, custom-styled Button, Card, and HStack scene rendering + hitTestAt", timeoutMs = 10_000L) {
        val card = Card(title = "Wave5 Card").apply {
            addChild(TextArea(value = "Line 1\nLine 2\nLine 3", placeholder = "Hint", rows = 3))
            addChild(TextArea(value = "", placeholder = "Empty notes", rows = 2).apply { isEnabled = false })
            addChild(RadioButton("r1", "Checked Radio", checked = true).apply { isFocused = true })
            addChild(RadioButton("r2", "Disabled Radio", checked = false).apply { isEnabled = false; isHovered = true })
            addChild(
                HStack().apply {
                    addChild(
                        Button("Custom").apply {
                            style.backgroundColor = RgbaColor(30, 90, 180, 255)
                            style.color = RgbaColor.WHITE
                            style.setBorder(CssLength.px(2), CssBorderStyle.SOLID, RgbaColor.BLACK)
                            style.borderRadius = CssCornerRadii.px(6)
                        }
                    )
                    addChild(
                        Button("Outline").apply {
                            bootstrap.type = BootstrapType.WARNING
                            bootstrap.outline = true
                        }
                    )
                }
            )
        }
        val app = Application(initialContent = VStack().apply { addChild(card) }, title = "Wave5 Render")
        val scene = JestElectricComponentSnapshotRenderer.renderApplicationScene(app, width = 480, height = 360)
        expect(scene.buffer.width).toEqual(480)
        expect(scene.nodes.isNotEmpty()).toBe(true)
        JestElectricComponentSnapshotRenderer.hitTestAt(scene.nodes, -10, -10)
    }

    it("covers JestElectricRunnerNativeImpl defaults, HeadlessLifecycleMarkerFactory, DefaultRunner Companion, RoboComponentTreeFinder, and JestExpectation", timeoutMs = 10_000L) {
        // 1. JestElectricRunnerNativeImpl default methods
        val minimal = W5MinimalRunnerNativeImpl()
        expect(minimal.backendTarget).toBeNull()
        expect(minimal.isScreenshotSupported).toBe(true)
        expect(minimal.captureScreenshot()).toBeNull()
        expect(minimal.captureScreenshotPng()).toBeNull()
        expect(minimal.saveScreenshotPng("out")).toBeNull()
        expect(minimal.saveScreenshotJpeg("out")).toBeNull()
        minimal.dispose()

        // 2. DefaultJestElectricRunnerNativeImpl Companion path resolution hooks
        val prevCwdProv = DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider
        val prevExists = DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker
        try {
            expect(DefaultJestElectricRunnerNativeImpl.resolveScreenshotOutputPath("D:\\tmp\\a")).toEqual("D:/tmp/a.jpg")
            expect(DefaultJestElectricRunnerNativeImpl.resolveScreenshotOutputPath("/tmp/b.png")).toEqual("/tmp/b.png")

            DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = { "D:/repo/examples/demo" }
            expect(DefaultJestElectricRunnerNativeImpl.resolveScreenshotOutputPath("shot")).toEqual("D:/repo/examples/screenshots/shot.jpg")

            DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = { "D:/repo/sub/deep" }
            DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker = { path ->
                path == "D:/repo/examples" || path == "D:/repo/common"
            }
            expect(DefaultJestElectricRunnerNativeImpl.resolveScreenshotOutputPath("examples/screenshots/x.png"))
                .toEqual("D:/repo/examples/screenshots/x.png")
        } finally {
            DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = prevCwdProv
            DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker = prevExists
        }

        // 3. HeadlessLifecycleMarkerFactory unsupported calls
        expect(HeadlessLifecycleMarkerFactory.backendName).toEqual("headless-marker")
        val calls = listOf<() -> Any?>(
            { HeadlessLifecycleMarkerFactory.createApplication() },
            { HeadlessLifecycleMarkerFactory.createWindow() },
            { HeadlessLifecycleMarkerFactory.createMenuBar() },
            { HeadlessLifecycleMarkerFactory.createMenu() },
            { HeadlessLifecycleMarkerFactory.createMenuItem(false, false) },
            { HeadlessLifecycleMarkerFactory.createContextMenu() },
            { HeadlessLifecycleMarkerFactory.createDockWorkspace() },
            { HeadlessLifecycleMarkerFactory.createDockArea() },
            { HeadlessLifecycleMarkerFactory.createDockGroup() },
            { HeadlessLifecycleMarkerFactory.createDockPanel() },
            { HeadlessLifecycleMarkerFactory.createDockWindow() },
            { HeadlessLifecycleMarkerFactory.createToolPalette() },
            { HeadlessLifecycleMarkerFactory.createContainer("") },
            { HeadlessLifecycleMarkerFactory.createStyledContainer("", "div") },
            { HeadlessLifecycleMarkerFactory.createStyledComponent("", "span") },
            { HeadlessLifecycleMarkerFactory.createBookContainer() },
            { HeadlessLifecycleMarkerFactory.createScrollView() },
            { HeadlessLifecycleMarkerFactory.createDivider() },
            { HeadlessLifecycleMarkerFactory.createText("p", "") },
            { HeadlessLifecycleMarkerFactory.createMarkdownView() },
            { HeadlessLifecycleMarkerFactory.createImage() },
            { HeadlessLifecycleMarkerFactory.createTable() },
            { HeadlessLifecycleMarkerFactory.createButton("btn") },
            { HeadlessLifecycleMarkerFactory.createStyledButton("btn") },
            { HeadlessLifecycleMarkerFactory.createDropdown() },
            { HeadlessLifecycleMarkerFactory.createTextInput(false) },
            { HeadlessLifecycleMarkerFactory.createStyledTextInput(false, "") },
            { HeadlessLifecycleMarkerFactory.createSelect() },
            { HeadlessLifecycleMarkerFactory.createCheckbox(false, false) },
            { HeadlessLifecycleMarkerFactory.createRangeSlider() },
            { HeadlessLifecycleMarkerFactory.createTab(false) },
            { HeadlessLifecycleMarkerFactory.createTabContainer() },
            { HeadlessLifecycleMarkerFactory.createNavbar() },
            { HeadlessLifecycleMarkerFactory.createBottomNavigationBar() },
            { HeadlessLifecycleMarkerFactory.createProgressBar() },
            { HeadlessLifecycleMarkerFactory.createSpinner() },
            { HeadlessLifecycleMarkerFactory.createPopover() },
            { HeadlessLifecycleMarkerFactory.createDialogWindow() },
            { HeadlessLifecycleMarkerFactory.createFileBrowserDialog() },
            { HeadlessLifecycleMarkerFactory.createStandardDialogs() },
            { HeadlessLifecycleMarkerFactory.createLazyList() },
            { HeadlessLifecycleMarkerFactory.createLazyGrid() },
            { HeadlessLifecycleMarkerFactory.createTreeView() },
            { HeadlessLifecycleMarkerFactory.createPermissionManager() },
            { HeadlessLifecycleMarkerFactory.createSystemTray() }
        )
        for (c in calls) {
            expect(runCatching { c() }.isFailure).toBe(true)
        }

        // 4. RoboComponentTreeFinder menus, dock workspace, tab container, and dialog window
        val subItem = MenuItem("Export")
        val subMenu = Menu("More").apply { addChild(subItem) }
        val fileMenu = Menu("File").apply { addChild(subMenu) }
        val mb = MenuBar().apply { addChild(fileMenu) }
        val dockPanel = DockPanel(panelId = "dp1", title = "Inspector").apply { addChild(Text("InsidePanel")) }
        val ws = DockWorkspace().apply { addDockPanel(dockPanel, DockPosition.LEFT) }
        val tabs = TabContainer().apply { addTab(Tab("T1"), Text("TabBody")) }
        val treeApp = Application(
            initialContent = VStack().apply {
                addChild(ws)
                addChild(tabs)
            },
            title = "Tree App"
        )
        treeApp.mainWindow.setMenuBar(mb)
        val dlg = DialogWindow(title = "Dlg").apply { setContent(Container().apply { addChild(Text("DlgBody")) }) }
        val collected = RoboComponentTreeFinder.collectFromApplication(treeApp) +
            RoboComponentTreeFinder.collectAllComponents(dlg)
        expect(collected.any { it is Text && it.text == "InsidePanel" }).toBe(true)
        expect(collected.any { it is Text && it.text == "DlgBody" }).toBe(true)
        expect(RoboComponentTreeFinder.findMenuItem(treeApp, "File", "Export")).toBe(subItem)
        expect(RoboComponentTreeFinder.collectAllComponents(null)).toEqual(emptyList<AbstractComponent>())

        // 5. JestExpectation wrapper matchers
        val e1 = JestElectricRunner.expect(listOf(1, 2, 3))
        expect(e1.unwrap()).toBeNotNull()
        expect(e1.isNot).toBe(false)
        e1.toContain(2)
        e1.toContainEqual(3)
        e1.toHaveLength(3)
        e1.not.toContain(99)
        JestElectricRunner.expect(Double.NaN).toBeNaN()
        JestElectricRunner.expect(3.1415).toBeCloseTo(3.14, 2)
        JestElectricRunner.expect("hello").toBeDefined()
        JestElectricRunner.expect(null as String?).toBeNull()
        JestElectricRunner.expect(null as String?).toBeUndefined()
        JestElectricRunner.expect(Unit).not.toBeUndefined()
        JestElectricRunner.expect(true).toBeTruthy()
        JestElectricRunner.expect(false).toBeFalsy()
        JestElectricRunner.expect("abc").toBeInstanceOf(String::class)
        JestElectricRunner.expect(mapOf("a" to mapOf("b" to 7))).toHaveProperty("a.b", 7)
        JestElectricRunner.expect(mapOf("a" to 1, "b" to 2)).toMatchObject(mapOf("a" to 1))
        JestElectricRunner.expect { throw IllegalArgumentException("bad arg") }.toThrow(IllegalArgumentException::class)
        JestElectricRunner.expect { throw IllegalArgumentException("bad arg") }.toThrow(Regex("bad.*"))
        JestElectricRunner.expect { throw IllegalArgumentException("bad arg") }.toThrow(IllegalArgumentException("bad arg"))
        JestElectricRunner.expect { throw IllegalArgumentException("bad arg") }.toThrow()
    }
}
