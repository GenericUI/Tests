package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.component.feedback.Banner
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.PasswordField
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.RadioGroup
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.SelectOption
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentContainer
import com.nexustools.genericui.component.layout.ColumnContainer
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.surface.CollapsiblePanel
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.test.jestelectric.render.JestElectricContainerChromeRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricInputFieldRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricRenderContext
import com.nexustools.genericui.test.jestelectric.render.JestElectricToggleSelectionRenderUtil
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

private fun w12ExpectUnsupported(block: () -> Any?) {
    var threw = false
    try {
        block()
    } catch (_: UnsupportedOperationException) {
        threw = true
    }
    expect(threw).toBe(true)
}

private class W12MinimalRunnerNativeImpl : JestElectricRunnerNativeImpl {
    override val backendName: String = "w12-minimal-native"
    override val isVisualWindowActive: Boolean = false
    override fun ensureBackendInitialized() {}
    override fun launchVisualWindowForApp(app: Application, suiteName: String) {}
    override fun updateVisualTestBanner(testName: String, status: String) {}
    override fun pumpUiEvents(durationMs: Long) {}
    override fun closeVisualWindow() {}
    override fun performNativeClick(component: AbstractComponent): Boolean = false
    override fun performNativeHover(component: AbstractComponent): Boolean = false
    override fun performNativeFocus(component: AbstractComponent): Boolean = false
    override fun performNativeTypeText(component: AbstractComponent, text: String): Boolean = false
    override fun performNativeMenuClick(app: Application, menuTitle: String, itemLabel: String): Boolean = false
}

private class W12CustomContainer : AbstractContainer() {
    override fun createNativeImpl(factory: com.nexustools.genericui.core.NativeFactory) =
        factory.createContainer("w12-custom")
}

private class W12Frag : Fragment() {
    override fun onCreate(savedState: com.nexustools.genericui.component.fragment.FragmentBundle?) {
        addChild(Text("W12FragBody"))
    }
}

private fun w12RenderCtx(
    width: Int = 520,
    height: Int = 360,
    backendTarget: String = "windows",
    isDark: Boolean = true
): JestElectricRenderContext {
    val buf = ImageBuffer(width, height, PixelFormat.RGBA_8888)
    return JestElectricRenderContext(
        buffer = buf,
        isDark = isDark,
        themeConfig = ThemeConfig(),
        backendTarget = backendTarget,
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
}

@JestSuite
val wave12TestsModuleCommonSuite: JestSuiteNode = jestSuite("Wave12TestsModuleCommonTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        Application.current?.dispose()
        Application.current = null
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
        DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = null
        DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker = null
        DefaultJestElectricRunnerNativeImpl.hostCreateDirectoriesHook = null
        DefaultJestElectricRunnerNativeImpl.hostWriteBytesHook = null
    }

    it("covers HeadlessLifecycleMarkerFactory unsupported methods and JestElectricRunnerNativeImpl.DefaultImpls") {
        // HeadlessLifecycleMarkerFactory
        expect(HeadlessLifecycleMarkerFactory.backendName).toEqual("headless-marker")
        val nm = HeadlessLifecycleMarkerFactory.createNetworkMonitor()
        expect(nm.isOnline()).toBe(true)
        nm.dispose()
        expect(nm.isDisposed).toBe(true)

        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createApplication() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createWindow() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createMenuBar() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createMenu() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createMenuItem(checkable = true, radio = false) }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createContextMenu() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createDockWorkspace() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createDockArea() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createDockGroup() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createDockPanel() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createDockWindow() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createToolPalette() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createContainer("c") }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createStyledContainer("sc", "div") }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createStyledComponent("sc", "span") }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createBookContainer() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createScrollView() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createDivider() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createText("p", "txt") }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createMarkdownView() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createImage() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createTable() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createButton("btn") }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createStyledButton("sbtn") }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createDropdown() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createTextInput(multiline = false) }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createStyledTextInput(multiline = true, classPrefix = "sti") }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createSelect() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createCheckbox(switchStyle = false, radioStyle = false) }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createRangeSlider() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createTab(closable = true) }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createTabContainer() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createNavbar() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createBottomNavigationBar() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createProgressBar() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createSpinner() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createPopover() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createDialogWindow() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createFileBrowserDialog() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createStandardDialogs() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createLazyList() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createLazyGrid() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createTreeView() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createPermissionManager() }
        w12ExpectUnsupported { HeadlessLifecycleMarkerFactory.createSystemTray() }

        // JestElectricRunnerNativeImpl.DefaultImpls
        val minNative = W12MinimalRunnerNativeImpl()
        expect(minNative.backendTarget).toBeNull()
        expect(minNative.isScreenshotSupported).toBe(true)
        expect(minNative.captureScreenshot()).toBeNull()
        expect(minNative.captureScreenshotPng()).toBeNull()
        expect(minNative.saveScreenshotPng("out.png")).toBeNull()
        expect(minNative.saveScreenshotJpeg("out.jpg")).toBeNull()
        minNative.pumpUiEvents()
        minNative.dispose()
    }

    it("covers JestElectricInputFieldRenderUtil, JestElectricToggleSelectionRenderUtil, and JestElectricContainerChromeRenderUtil branches") {
        val winDark = w12RenderCtx(520, 360, backendTarget = "windows", isDark = true)
        val winLight = w12RenderCtx(520, 360, backendTarget = "windows", isDark = false)
        val webDark = w12RenderCtx(520, 360, backendTarget = "web", isDark = true)

        // 1. JestElectricInputFieldRenderUtil: TextArea, PasswordField with value, label captions, narrow widths
        val pwd = PasswordField(value = "secret123").apply { label = "Password"; isFocused = true }
        val narrowTf = TextField(value = "x").apply { label = "VeryLongLabelCaption" }
        val areaVal = TextArea(value = "Multi-line content").apply { label = "Notes"; isHovered = true }
        val areaEmpty = TextArea(placeholder = "Enter notes...").apply { isEnabled = false }
        expect(JestElectricInputFieldRenderUtil.render(winDark, 10, 10, 220, 32, pwd)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(winLight, 10, 10, 18, 28, narrowTf)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(winDark, 10, 10, 22, 28, narrowTf)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(winDark, 10, 10, 72, 28, narrowTf)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(winDark, 10, 50, 240, 80, areaVal)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(winLight, 10, 140, 240, 80, areaEmpty)).toBe(true)

        // 2. JestElectricToggleSelectionRenderUtil: RadioButton, empty RadioGroup, Switch checked/unchecked/disabled, Select fallback, DropdownButton
        val rbChecked = RadioButton("Choice A", checked = true).apply { isEnabled = true }
        val rbDisabled = RadioButton("Choice B", checked = false).apply { isEnabled = false }
        val rgEmpty = RadioGroup().apply { addChild(RadioButton("Hidden").apply { isVisible = false }) }
        val swOn = Switch("Dark Mode", checked = true).apply { isEnabled = true }
        val swOff = Switch("Airplane", checked = false).apply { isEnabled = false }
        val selFallback = Select(options = listOf(SelectOption("opt1", "First Option")), selectedValue = null)
        val ddEmpty = DropdownButton(label = "").apply { bootstrap.type = BootstrapType.PRIMARY }

        for (comp in listOf(rbChecked, rbDisabled, rgEmpty, swOn, swOff, selFallback, ddEmpty)) {
            expect(JestElectricToggleSelectionRenderUtil.render(winDark, 10, 10, 180, 28, comp)).toBe(true)
        }

        // 3. JestElectricContainerChromeRenderUtil: custom AbstractContainer, FragmentContainer, FlexBox/HStack wrap & gaps, StyledContainer states, opacity, backdropFilter, Banner, Card, CollapsiblePanel, ColumnContainer
        val customCont = W12CustomContainer()
        expect(JestElectricContainerChromeRenderUtil.canRender(customCont)).toBe(true)
        expect(JestElectricContainerChromeRenderUtil.render(winDark, 0, 0, 0, 10, customCont, 0)).toBe(true)
        expect(JestElectricContainerChromeRenderUtil.render(winDark, 10, 10, 120, 60, customCont, 0)).toBe(true)

        val fragCont = FragmentContainer().apply {
            setFragment(W12Frag())
        }
        expect(JestElectricContainerChromeRenderUtil.render(winDark, 10, 10, 200, 100, fragCont, 0)).toBe(true)

        val flexRowWrap = FlexBox().apply {
            style.gap = CssLength.px(10)
            style.flexDirection = FlexDirection.ROW
            style.paddingLeft = CssLength.px(6)
            style.paddingTop = CssLength.px(4)
            bootstrap.flexWrap = FlexWrap.WRAP
            addChild(Button("One"))
            addChild(Button("Two"))
            addChild(Button("Three"))
        }
        expect(JestElectricContainerChromeRenderUtil.render(winDark, 10, 10, 110, 80, flexRowWrap, 0)).toBe(true)

        val hStackDFlex = HStack().apply {
            addClass("d-flex")
            bootstrap.flexWrap = FlexWrap.WRAP
            bootstrap.paddingStart = SpacingScale.S2
            bootstrap.paddingTop = SpacingScale.S1
            addChild(Button("Alpha"))
            addChild(Button("Beta"))
            addChild(Button("Gamma"))
        }
        expect(JestElectricContainerChromeRenderUtil.render(winDark, 10, 10, 110, 20, hStackDFlex, 0)).toBe(true)

        val transparentStyled = StyledContainer().apply {
            style.opacity = 0f
        }
        expect(JestElectricContainerChromeRenderUtil.render(webDark, 10, 10, 100, 40, transparentStyled, 0)).toBe(true)

        val styledWithStates = StyledContainer().apply {
            isHovered = true
            isActivePressed = true
            isFocused = true
            style.backdropFilter = CssFilter(blur = CssLength.px(4))
            style.borderRadius = CssCornerRadii.px(6)
            style.borderWidth = CssEdgeLengths.px(2)
            bootstrap.backgroundType = BootstrapType.INFO
            bootstrap.borderType = BootstrapType.WARNING
            applyComputedStyle(
                ComputedStyle(
                    hoverStyle = ComputedStyle(backgroundColor = RgbaColor(40, 50, 60), borderColor = RgbaColor(80, 90, 100)),
                    activeStyle = ComputedStyle(backgroundColor = RgbaColor(50, 60, 70), borderColor = RgbaColor(90, 100, 110)),
                    focusStyle = ComputedStyle(borderColor = RgbaColor(100, 120, 200)),
                    disabledStyle = ComputedStyle(backgroundColor = RgbaColor(20, 20, 20), borderColor = RgbaColor(40, 40, 40))
                )
            )
        }
        expect(JestElectricContainerChromeRenderUtil.render(webDark, 10, 10, 140, 50, styledWithStates, 0)).toBe(true)

        val banner = Banner("System alert message").apply { bootstrap.type = BootstrapType.WARNING }
        val cardStyled = Card().apply {
            style.backgroundColor = RgbaColor(30, 40, 55)
            style.borderColor = RgbaColor(90, 110, 140)
            bootstrap.type = BootstrapType.PRIMARY
            bootstrap.borderType = BootstrapType.SECONDARY
            addChild(Text("CardBody"))
        }
        val panelCollapsed = CollapsiblePanel("Collapsed", expanded = false)
        val panelExpanded = CollapsiblePanel("Expanded", expanded = true).apply {
            bodyContainer.addChild(Text("Inner"))
        }
        val colRow = ColumnContainer().apply {
            addColumn(span = null, lg = 4) { addChild(Text("C1")) }
            addColumn(span = null, md = 4) { addChild(Text("C2")) }
            addColumn(span = 4) { addChild(Text("C3")) }
        }
        for (comp in listOf(banner, cardStyled, panelCollapsed, panelExpanded, colRow)) {
            expect(JestElectricContainerChromeRenderUtil.render(webDark, 10, 10, 240, 90, comp, 0)).toBe(true)
        }
        expect(JestElectricContainerChromeRenderUtil.estimateInlineWidth(Heading("Hi", level = 1)) > 0).toBe(true)
        val styledFixed = Container().apply {
            style.width = CssLength.px(150)
            style.height = CssLength.px(44)
        }
        expect(JestElectricContainerChromeRenderUtil.estimateInlineWidth(styledFixed)).toBe(150)
        expect(JestElectricContainerChromeRenderUtil.estimateInlineHeight(styledFixed, 80)).toBe(44)
        expect(JestElectricContainerChromeRenderUtil.estimateNaturalHeight(styledFixed, 200)).toBe(44)
    }

    it("covers DefaultJestElectricRunnerNativeImpl remaining paths, hooks, null app guards, and CheckBox click") {
        val savedFactory = GenericUI.activeFactory
        try {
            GenericUI.activeFactory = null
            val runner = DefaultJestElectricRunnerNativeImpl()
            expect(runner.backendName).toEqual("common-headless")
            expect(runner.backendTarget).toBeNull()
            expect(runner.isVisualWindowActive).toBe(false)

            // Null app guards
            Application.current = null
            expect(runner.performNativeClickAt(null, 10, 10)).toBeNull()
            expect(runner.captureScreenshot(null, 100, 100)).toBeNull()
            expect(runner.captureScreenshotPng(null, 100, 100)).toBeNull()
            expect(runner.saveScreenshotPng("a.png", null, 100, 100)).toBeNull()
            expect(runner.saveScreenshotJpeg("a.jpg", null, 100, 100)).toBeNull()

            // CheckBox click, pointer-events attributes, MenuItem click, FragmentApplication pump
            var cbClicks = 0
            val cb = CheckBox("Agree", checked = false).apply { onClick = { cbClicks++ } }
            val attrPass = Button("AttrPass").apply { setAttribute("pointer-events", "none") }
            val layerPass = Button("LayerPass").apply { setAttribute("layerPassThrough", "true") }
            val compStylePass = Button("CompPass").apply {
                applyComputedStyle(ComputedStyle(pointerEvents = CssPointerEvents.NONE))
            }
            var plainClicks = 0
            var menuClicks = 0
            val labelClickable = Text("Tap").apply { onClick = { plainClicks++ } }
            val app = FragmentApplication(initialFragment = W12Frag(), title = "W12DefApp").apply {
                mainWindow.setMenuBar(MenuBar().apply {
                    addChild(Menu("App").apply {
                        addChild(MenuItem("Ping") { menuClicks++ })
                    })
                })
            }
            runner.launchVisualWindowForApp(app, "W12Suite")
            val activeFrag = app.rootFragmentContainer.currentFragment
            expect(activeFrag).toBeNotNull()
            activeFrag?.addChild(
                VStack().apply {
                    addChild(cb)
                    addChild(attrPass)
                    addChild(layerPass)
                    addChild(compStylePass)
                    addChild(labelClickable)
                }
            )
            expect(runner.prepareAppForScreenshot(app, 16L)).toBe(app)
            expect(runner.performNativeClick(cb)).toBe(true)
            expect(cb.isChecked).toBe(true)
            expect(cbClicks).toBe(1)
            expect(runner.performNativeClick(labelClickable)).toBe(true)
            expect(plainClicks).toBe(1)
            expect(runner.performNativeHover(attrPass)).toBe(false)
            expect(runner.performNativeHover(layerPass)).toBe(false)
            expect(runner.performNativeHover(compStylePass)).toBe(false)
            expect(runner.performNativeMenuClick(app, "App", "Ping")).toBe(true)
            expect(menuClicks).toBe(1)

            // Screenshot output path & write hooks
            DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = { null }
            val resolvedNoRepo = DefaultJestElectricRunnerNativeImpl.resolveScreenshotOutputPath("shot", "png")
            expect(resolvedNoRepo.endsWith("shot.png")).toBe(true)

            val createdDirs = mutableListOf<String>()
            val writtenFiles = mutableListOf<String>()
            DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = { "D:/MockRepo" }
            DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker = { it == "./examples" || it == "./common" || it == "D:/MockRepo/examples" || it == "D:/MockRepo/common" }
            DefaultJestElectricRunnerNativeImpl.hostCreateDirectoriesHook = { dir -> createdDirs.add(dir); true }
            DefaultJestElectricRunnerNativeImpl.hostWriteBytesHook = { path, bytes -> writtenFiles.add("$path:${bytes.size}"); true }

            val pngSaved = runner.saveScreenshotPng("w12shot", app, 120, 80)
            val jpgSaved = runner.saveScreenshotJpeg("w12shot.jpg", app, 120, 80)
            expect(pngSaved).toBeNotNull()
            expect(jpgSaved).toBeNotNull()
        } finally {
            GenericUI.activeFactory = savedFactory
        }
    }
}
