package com.nexustools.genericui.tests.swing

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.StudioDocument
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.RadioGroup
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.lazy.LazyColumn
import com.nexustools.genericui.component.lazy.LazyGrid
import com.nexustools.genericui.component.lazy.LazyRow
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.swing.SwingApplicationImpl
import com.nexustools.genericui.swing.SwingNativeFactory
import com.nexustools.genericui.swing.SwingWindowImpl
import com.nexustools.genericui.test.jestelectric.render.JestElectricContainerChromeRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricDataDisplayRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricInputFieldRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricRenderContext
import com.nexustools.genericui.test.jestelectric.render.JestElectricToggleSelectionRenderUtil
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricComponentSnapshotRenderer
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.RoboComponentTreeFinder
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JSplitPane

object W14SwingAppDescriptor {
    var installerRan: Boolean = false
    var registryRan: Boolean = false

    fun create(): GenericUiAppDescriptor = GenericUiAppDescriptor(
        appId = "com.w14.swing",
        appName = "W14Swing",
        providerInstallers = listOf({ installerRan = true }),
        resourceRegistryInstaller = { registryRan = true }
    )
}

private fun w14NewRenderCtx(
    w: Int = 480,
    h: Int = 360,
    isDark: Boolean = true
): JestElectricRenderContext = JestElectricRenderContext(
    buffer = ImageBuffer(w, h, PixelFormat.RGBA_8888),
    isDark = isDark,
    themeConfig = ThemeConfig(),
    backendTarget = "windows",
    bgWindow = RgbaColor(15, 23, 42),
    bgSurface = RgbaColor(22, 31, 52),
    bgCard = RgbaColor(30, 41, 59),
    bgElevated = RgbaColor(39, 52, 73),
    bgInput = RgbaColor(15, 23, 42),
    bgTitleBar = RgbaColor(20, 20, 24),
    bgMenuBar = RgbaColor(22, 22, 26),
    bgStatusBar = RgbaColor(18, 18, 22),
    borderSubtle = RgbaColor(60, 60, 70),
    borderStrong = RgbaColor(90, 90, 100),
    textPrimary = RgbaColor.WHITE,
    textSecondary = RgbaColor(180, 180, 190),
    textMuted = RgbaColor(120, 130, 145),
    accent = RgbaColor(59, 130, 246),
    renderChild = { childCtx, cx, cy, cw, ch, comp, depth ->
        JestElectricComponentSnapshotRenderer.renderComponent(childCtx, cx, cy, cw, ch, comp, depth)
    }
)

@JestSuite
val wave14TestsFrameworkCoverageSuite: JestSuiteNode = jestSuite("Wave14TestsFrameworkCoverageTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        Application.current?.dispose()
        Application.current = null
        SwingApplicationImpl.interactiveSwingGuiEnabled = false
        System.clearProperty("genericui.appDescriptorClass")
        DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = null
        DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker = null
        DefaultJestElectricRunnerNativeImpl.hostCreateDirectoriesHook = null
        DefaultJestElectricRunnerNativeImpl.hostWriteBytesHook = null
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("covers TextArea and RadioButton renderers, Lazy refreshLazyViewport, ContainerChrome, SnapshotRenderer dialog & media, and DockWorkspace documents", timeoutMs = 15_000L) {
        val darkCtx = w14NewRenderCtx(480, 360, isDark = true)
        val lightCtx = w14NewRenderCtx(480, 360, isDark = false)

        // 1. TextArea (now dispatched before TextField!) with both value and placeholder + disabled/focused states
        val taVal = TextArea(value = "Line1\nLine2", label = "Notes").apply {
            isHovered = true
            isFocused = true
        }
        val taPlaceholder = TextArea(placeholder = "Enter details").apply {
            isEnabled = false
            isActivePressed = true
        }
        expect(JestElectricInputFieldRenderUtil.render(darkCtx, 10, 10, 220, 90, taVal)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(lightCtx, 10, 110, 220, 90, taPlaceholder)).toBe(true)

        // 2. RadioButton (now dispatched before CheckBox!) checked & unchecked/disabled
        val rbChecked = RadioButton("opt1", "Option One", checked = true)
        val rbUnchecked = RadioButton("opt2", "Option Two", checked = false).apply { isEnabled = false }
        val rg = RadioGroup().apply {
            addChild(rbChecked)
            addChild(rbUnchecked)
        }
        expect(JestElectricToggleSelectionRenderUtil.render(darkCtx, 10, 10, 180, 28, rbChecked)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(lightCtx, 10, 42, 180, 28, rbUnchecked)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(darkCtx, 10, 80, 200, 80, rg, 0)).toBe(true)

        // 3. LazyColumn, LazyRow, LazyGrid with empty children & totalItemCount > 0 -> triggers refreshLazyViewport()
        val lazyCol = LazyColumn().apply {
            setItems(3, onLoadItem = { idx -> Text("Row $idx") })
            clearChildren()
        }
        val lazyRow = LazyRow().apply {
            setItems(3, onLoadItem = { idx -> Text("Col $idx") })
            clearChildren()
        }
        val lazyGrid = LazyGrid(columns = 2).apply {
            setItems(2, onLoadItem = { idx -> Text("Cell $idx") })
            clearChildren()
        }
        expect(JestElectricDataDisplayRenderUtil.render(darkCtx, 0, 0, 260, 120, lazyCol, 0)).toBe(true)
        expect(JestElectricDataDisplayRenderUtil.render(darkCtx, 0, 0, 260, 80, lazyRow, 0)).toBe(true)
        expect(JestElectricDataDisplayRenderUtil.render(darkCtx, 0, 0, 260, 120, lazyGrid, 0)).toBe(true)

        // 4. JestElectricContainerChromeRenderUtil: borderWidth top, alert/badge bootstrap.type tint, nowrap flex row height, canvas media dispatch
        val styledAlert = Container("alert").apply {
            htmlTag = "div"
            bootstrap.type = BootstrapType.INFO
            style.borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.px(2)
            style.flexDirection = FlexDirection.ROW
            style.flexWrap = FlexWrap.NOWRAP
            addChild(Button("A"))
        }
        expect(JestElectricContainerChromeRenderUtil.render(darkCtx, 10, 10, 240, 60, styledAlert, 0)).toBe(true)
        val flexBox = FlexBox().apply {
            flexWrap = FlexWrap.NOWRAP
            addChild(Button("B"))
        }
        expect(JestElectricContainerChromeRenderUtil.estimateNaturalHeight(flexBox, 240)).toEqual(34)

        val canvasNode = Container("canvas").apply {
            htmlTag = "canvas"
        }
        JestElectricComponentSnapshotRenderer.renderComponent(darkCtx, 10, 10, 100, 60, canvasNode)

        // 5. JestElectricComponentSnapshotRenderer with app.getContent() (win content null) & attached visible DialogWindow
        val plainApp = Application(title = "W14 Plain App").apply {
            setContent(VStack().apply { addChild(Text("AppContent")) })
        }
        val dlg = DialogWindow(title = "W14 Modal").apply {
            isVisible = true
            setContent(VStack().apply { addChild(Text("InsideModal")) })
        }
        plainApp.mainWindow.registerAttachedDialogWindow(dlg)
        val appBuf = JestElectricComponentSnapshotRenderer.renderApplication(plainApp, 400, 300)
        expect(appBuf.width).toEqual(400)

        // 6. RoboComponentTreeFinder DockWorkspaceFragment with documents + detachedDocumentWindow
        val wsFrag = DockWorkspaceFragment().apply {
            val docWin = Window(title = "DetachedDoc")
            val doc = StudioDocument(id = "doc-1", title = "Doc 1", content = Text("DocBody")).apply {
                detachedDocumentWindow = docWin
            }
            openDocument(doc)
            dockWorkspace.addDocument(StudioDocument(id = "doc-2", title = "Doc 2", content = Text("WsDocBody")))
        }
        val found = RoboComponentTreeFinder.collectAllComponents(wsFrag)
        expect(found.any { it is Text && it.text == "DocBody" }).toBe(true)
        expect(found.any { it is Text && it.text == "WsDocBody" }).toBe(true)
    }

    it("covers SwingJestElectricRunnerNativeImpl descriptor installation, JScrollPane/JSplitPane recursive layout, fallbackRoot, contentComp attach, and closeVisualWindow", timeoutMs = 20_000L) {
        W14SwingAppDescriptor.installerRan = false
        W14SwingAppDescriptor.registryRan = false
        System.setProperty("genericui.appDescriptorClass", W14SwingAppDescriptor::class.java.name)

        val swingRunner = SwingJestElectricRunnerNativeImpl()
        swingRunner.ensureBackendInitialized()
        expect(W14SwingAppDescriptor.installerRan).toBe(true)
        expect(W14SwingAppDescriptor.registryRan).toBe(true)

        // 1. Real Swing app with JScrollPane & JSplitPane added inside winImpl.nativeWidget + contentComp attach branch
        val content = VStack().apply { addChild(Text("W14 Swing Content")) }
        val app = Application(initialContent = content, title = "W14 Swing App").apply {
            mainWindow.setMenuBar(MenuBar().apply { addChild(Menu("File").apply { addChild(MenuItem("Exit")) }) })
            mainWindow.setOnWindowCloseRequested { false }
        }
        swingRunner.launchVisualWindowForApp(app, "W14SwingSuite")
        val winImpl = app.mainWindow.nativeImpl as SwingWindowImpl
        // Add real JScrollPane (with view) and JSplitPane so layoutComponentTreeRecursively exercises both branches
        winImpl.nativeWidget.add(JScrollPane(JPanel()))
        winImpl.nativeWidget.add(JSplitPane(JSplitPane.HORIZONTAL_SPLIT, JPanel(), JPanel()))
        val shot1 = swingRunner.captureScreenshot(app, 320, 220)
        expect(shot1).toBeNotNull()

        // Remove children from winImpl.nativeWidget and detach contentComp so line 149 (winImpl.nativeWidget.add(contentComp)) runs
        val contentComp = content.nativeImpl?.nativeWidget as? java.awt.Component
        winImpl.nativeWidget.removeAll()
        if (contentComp != null && contentComp.parent == null) {
            val shot2 = swingRunner.captureScreenshot(app, 300, 200)
            expect(shot2).toBeNotNull()
        }

        // closeVisualWindow with setOnWindowCloseRequested { false } keeps mainWindow.nativeImpl as SwingWindowImpl -> hits lines 84-91
        swingRunner.closeVisualWindow()
        app.mainWindow.setOnWindowCloseRequested(null)
        app.mainWindow.close()
        app.dispose()

        // 2. fallbackRoot branch when mainWindow.nativeImpl is not SwingWindowImpl & winImpl == null
        val swingFactory = SwingNativeFactory()
        val nonSwingWinFactory = object : com.nexustools.genericui.core.NativeFactory by swingFactory {
            override fun createWindow(): com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl<*> =
                object : com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl<Any> {
                    override val nativeWidget: Any = "non-swing-win"
                    override val componentClassPrefix: String = "win"
                    override var isDisposed: Boolean = false
                    override val supportsCustomTitleBar: Boolean = false
                    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
                    override val supportsMultiWindow: Boolean = false
                    override val supportsNavbarMenuBar: Boolean = false
                    override val supportsMobileNavbarMenuBar: Boolean = false
                    override fun dispose() { isDisposed = true }
                    override fun setClass(className: String) {}
                    override fun getClass(): String = ""
                    override fun addClass(className: String) {}
                    override fun removeClass(className: String) {}
                    override fun hasClass(className: String): Boolean = false
                    override fun setVisible(visible: Boolean) {}
                    override fun isVisible(): Boolean = true
                    override fun setEnabled(enabled: Boolean) {}
                    override fun isEnabled(): Boolean = true
                    override fun setTooltipText(tooltip: String?) {}
                    override fun getTooltipText(): String? = null
                    override fun getBounds() = com.nexustools.genericui.geometry.Rect.ZERO
                    override fun applyComputedStyle(style: com.nexustools.genericui.style.css.ComputedStyle) {}
                    override fun setOnClick(listener: (() -> Unit)?) {}
                    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
                    override fun setOnContextMenu(listener: ((com.nexustools.genericui.event.PointerEvent) -> Unit)?) {}
                    override fun setOnPointerDown(listener: ((com.nexustools.genericui.event.PointerEvent) -> Unit)?) {}
                    override fun setOnPointerMove(listener: ((com.nexustools.genericui.event.PointerEvent) -> Unit)?) {}
                    override fun setOnPointerUp(listener: ((com.nexustools.genericui.event.PointerEvent) -> Unit)?) {}
                    override fun setOnWheel(listener: ((com.nexustools.genericui.event.WheelEvent) -> Unit)?) {}
                    override fun setOnKeyDown(listener: ((com.nexustools.genericui.event.KeyEvent) -> Unit)?) {}
                    override fun setOnKeyUp(listener: ((com.nexustools.genericui.event.KeyEvent) -> Unit)?) {}
                    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
                    override fun removeChildNative(childImpl: NativeImpl<*>) {}
                    override fun clearChildrenNative() {}
                    override fun setTitle(title: String) {}
                    override fun getTitle(): String = "Fallback"
                    override fun setWindowSize(size: com.nexustools.genericui.geometry.Size) {}
                    override fun getWindowSize() = com.nexustools.genericui.geometry.Size(320, 240)
                    override fun setWindowState(state: com.nexustools.genericui.enums.window.WindowState) {}
                    override fun getWindowState() = com.nexustools.genericui.enums.window.WindowState.NORMAL
                    override fun setFullscreen(fullscreen: Boolean, cutoutMode: com.nexustools.genericui.enums.window.DisplayCutoutMode) {}
                    override fun isFullscreen(): Boolean = false
                    override fun applyTitleBarInstructions(titleBar: com.nexustools.genericui.window.TitleBar?) {}
                    override fun setMenuBarNative(menuBarImpl: com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl<*>?) {}
                    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
                    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
                    override fun showWindow() {}
                    override fun closeWindow() {}
                    override fun setOnWindowResize(listener: ((com.nexustools.genericui.window.WindowConfiguration) -> Unit)?) {}
                    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
                    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
                }
        }
        val swingContent = VStack().apply { addChild(Button("FallbackBtn")) }
        val fallbackApp = Application(initialContent = swingContent, title = "W14 Fallback App")
        fallbackApp.run(nonSwingWinFactory)
        val fallbackShot = swingRunner.captureScreenshot(fallbackApp, 280, 180)
        expect(fallbackShot).toBeNotNull()
        expect(fallbackShot!!.width).toEqual(280)
        swingRunner.closeVisualWindow()
        fallbackApp.mainWindow.close()
        fallbackApp.dispose()
    }

    it("covers DefaultJestElectricRunnerNativeImpl launchVisualWindowForApp with factory, pumpUiEvents(0), and JestElectricRunner default overloads", timeoutMs = 15_000L) {
        GenericUI.initialize(SwingNativeFactory())
        val defaultRunner = DefaultJestElectricRunnerNativeImpl()
        val app = Application(initialContent = VStack().apply { addChild(Text("DefaultRunner")) }, title = "W14 DefaultRunner")
        defaultRunner.launchVisualWindowForApp(app, "W14Default")
        defaultRunner.pumpUiEvents(0L)
        expect(defaultRunner.prepareAppForScreenshot(app) === app).toBe(true)
        defaultRunner.closeVisualWindow()

        // JestElectricRunner default-argument entrypoints with visualOnWindows = false / --headless
        val report = JestElectricRunner.runVisualAppTestMain("W14MainSuite", arrayOf("--headless")) {
            it("passes") {
                expect(1 + 2).toEqual(3)
            }
        }
        expect(report.passedCount).toEqual(1)

        var targetRuns = 0
        val targetReport = JestElectricRunner.runSuiteForTarget("W14TargetSuite", BackendTarget.Swing, visualOnWindows = false) {
            it("target pass") {
                targetRuns += 1
                expect(targetRuns).toEqual(1)
            }
        }
        expect(targetReport.passedCount).toEqual(1)
        expect(targetRuns).toEqual(1)
    }
}
