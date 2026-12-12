package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.ToggleButton
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.dock.ToolPalette
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.ComboBox
import com.nexustools.genericui.component.form.PasswordField
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentContainer
import com.nexustools.genericui.component.layout.Column
import com.nexustools.genericui.component.layout.ColumnContainer
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.Divider
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.lazy.LazyGrid
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.lazy.LazyRow
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.MdiWindow
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.SplitPane
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.surface.Accordion
import com.nexustools.genericui.component.surface.AccordionItem
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssGenericFontFamily
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssFontFamily
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.test.jestelectric.render.JestElectricButtonRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricContainerChromeRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricControlTintRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricDataDisplayRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricInputFieldRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricRenderContext
import com.nexustools.genericui.test.jestelectric.render.JestElectricTextRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricToggleSelectionRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricWorkspaceWindowRenderUtil
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine

private class Wave9MinimalRunnerNativeImpl : JestElectricRunnerNativeImpl {
    override val backendName: String = "w9-minimal"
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

private fun w9RenderCtx(
    width: Int = 480,
    height: Int = 360,
    isDark: Boolean = true,
    backendTarget: String = "windows"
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
val wave9TestsModuleCommonSuite: JestSuiteNode = jestSuite("Wave9TestsModuleCommonTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        Application.current?.dispose()
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("covers JestElectricRunnerNativeImpl.DefaultImpls and HeadlessLifecycleMarkerFactory") {
        val minimal = Wave9MinimalRunnerNativeImpl()
        val iface: JestElectricRunnerNativeImpl = minimal
        expect(iface.backendTarget).toBeNull()
        expect(iface.isScreenshotSupported).toBe(true)
        iface.pumpUiEvents()
        expect(iface.captureScreenshot()).toBeNull()
        expect(iface.captureScreenshot(null, 320, 240)).toBeNull()
        expect(iface.captureScreenshotPng()).toBeNull()
        expect(iface.captureScreenshotPng(null, 320, 240)).toBeNull()
        expect(iface.saveScreenshotPng("w9-out")).toBeNull()
        expect(iface.saveScreenshotPng("w9-out", null, 320, 240)).toBeNull()
        expect(iface.saveScreenshotJpeg("w9-out")).toBeNull()
        expect(iface.saveScreenshotJpeg("w9-out", null, 85, 320, 240)).toBeNull()
        iface.dispose()

        expect(HeadlessLifecycleMarkerFactory.backendName).toEqual("headless-marker")
        val netMon = HeadlessLifecycleMarkerFactory.createNetworkMonitor()
        expect(netMon.isOnline()).toBe(true)
        netMon.setOnConnectivityChanged(null)
        netMon.dispose()

        val unsupportedCalls = listOf<() -> Any?>(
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
        for (call in unsupportedCalls) {
            var threw = false
            try {
                call()
            } catch (_: UnsupportedOperationException) {
                threw = true
            }
            expect(threw).toBe(true)
        }
    }

    it("covers JestElectricInputFieldRenderUtil TextArea, empty TextField, ToggleSelection RadioButton/Select/ComboBox, and ControlTint glyphs") {
        val ctx = w9RenderCtx(480, 360)

        // TextArea populated & disabled/placeholder + empty TextField (no placeholder)
        val ta1 = TextArea(value = "Line 1\nLine 2", placeholder = "Hint", rows = 3, label = "Notes")
        val ta2 = TextArea(value = "", placeholder = "Empty notes", rows = 2).apply { isEnabled = false }
        val emptyTf = TextField(value = "", placeholder = "")
        val pwd = PasswordField("pw")
        expect(JestElectricInputFieldRenderUtil.canRender(ta1)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(ctx, 10, 10, 200, 80, ta1)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(ctx, 10, 100, 200, 70, ta2)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(ctx, 10, 180, 160, 28, emptyTf)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(ctx, 10, 220, 160, 28, pwd)).toBe(true)

        // RadioButton, empty Select, empty ComboBox, non-toggle fallback
        val rb1 = RadioButton("r1", "Checked", checked = true)
        val rb2 = RadioButton("r2", "Disabled", checked = false).apply { isEnabled = false }
        val selEmpty = Select()
        val comboEmpty = ComboBox()
        val comboSelectedOnly = ComboBox().apply { selectedValue = "Custom" }
        expect(JestElectricToggleSelectionRenderUtil.render(ctx, 220, 10, 160, 28, rb1)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(ctx, 220, 42, 160, 28, rb2)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(ctx, 220, 74, 160, 28, selEmpty)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(ctx, 220, 106, 160, 28, comboEmpty)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(ctx, 220, 138, 160, 28, comboSelectedOnly)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(ctx, 220, 170, 160, 28, Button("NotToggle"))).toBe(false)

        // ControlTint missing glyph characters (_ | ? $ ; \ ~ `) + default args
        JestElectricControlTintRenderUtil.drawText(ctx.buffer, 10, 260, "_|?$;\\~`", RgbaColor.WHITE)
        JestElectricControlTintRenderUtil.drawTextClipped(ctx.buffer, 10, 275, 40, "_|?$;\\~`", RgbaColor.WHITE)
        JestElectricControlTintRenderUtil.drawWrappedText(ctx.buffer, 10, 290, 50, 40, "_|?$;\\~`", RgbaColor.WHITE)
        JestElectricControlTintRenderUtil.drawRectBorder(ctx.buffer, 5, 5, 20, 20, RgbaColor.RED)
        val sprite = JestElectricControlTintRenderUtil.renderNativeControlSpriteOffscreen(20, 20, isDark = true)
        JestElectricControlTintRenderUtil.blitOffscreenBuffer(ctx.buffer, 200, 260, sprite)
    }

    it("covers JestElectricContainerChromeRenderUtil, ButtonRenderUtil, TextRenderUtil, WorkspaceWindowRenderUtil, DataDisplayRenderUtil, and RenderContext") {
        val ctx = w9RenderCtx(640, 480)

        // AccordionItem, FragmentContainer, FlexBox ROW, Container flex-row, StyledContainer borderWidth, Divider, Card
        val accItem = AccordionItem("i1", "Section 1", expanded = true).apply { addChild(Text("Body")) }
        val fragContainer = FragmentContainer(null, Window()).apply {
            setFragment(Fragment().apply { addChild(Text("FragText")) })
        }
        val flexRow = FlexBox().apply {
            bootstrap.flexDirection = FlexDirection.ROW
            bootstrap.flexWrap = FlexWrap.WRAP
            addChild(TextField())
            addChild(Select())
            addChild(CheckBox("Chk", checked = true))
            addChild(Slider())
            addChild(Button("B1"))
            addChild(Button("B2"))
        }
        val flexCol = FlexBox().apply {
            bootstrap.flexDirection = FlexDirection.COLUMN
            addChild(Text("Col"))
        }
        val rowContainer = Container().apply {
            addClass("flex-row")
            addChild(SplitPane().apply { setPanes(Text("L"), Text("R")) })
            addChild(Label("Lbl"))
            addChild(Text("Abs").apply {
                bootstrap.position = PositionMode.ABSOLUTE
                style.left = CssLength.px(10)
                style.right = CssLength.px(10)
                style.top = CssLength.px(5)
                style.bottom = CssLength.px(5)
            })
        }
        val overflowRow = HStack().apply {
            addChild(Button("LongButtonOne"))
            addChild(Button("LongButtonTwo"))
            addChild(Button("LongButtonThree"))
        }
        val styledCont = StyledContainer().apply {
            style.backgroundColor = RgbaColor(20, 40, 80, 128)
            style.borderColor = RgbaColor.WHITE
            style.borderWidth = CssEdgeLengths.all(CssLength.px(2))
            isFocused = true
        }
        val divPlain = Divider()
        val divPrimary = Divider().apply { bootstrap.borderType = BootstrapType.PRIMARY }
        val cardInfo = Card(title = "Info").apply {
            bootstrap.type = BootstrapType.INFO
            addChild(Text("CardBody"))
        }
        val tallVStack = VStack().apply {
            addChild(TextArea(value = "T1"))
            addChild(TextArea(value = "T2"))
            addChild(TextArea(value = "T3"))
        }

        for (c in listOf(accItem, fragContainer, flexRow, flexCol, rowContainer, overflowRow, styledCont, divPlain, divPrimary, cardInfo, tallVStack)) {
            expect(JestElectricContainerChromeRenderUtil.canRender(c)).toBe(true)
            expect(JestElectricContainerChromeRenderUtil.render(ctx, 10, 10, 180, 140, c, 0)).toBe(true)
        }
        expect(JestElectricContainerChromeRenderUtil.render(ctx, 0, 0, 100, 40, Button("NoChrome"), 0)).toBe(false)
        expect(JestElectricContainerChromeRenderUtil.estimateNaturalHeight(flexRow, 100) > 0).toBe(true)
        expect(JestElectricContainerChromeRenderUtil.estimateNaturalHeight(flexCol, 100) > 0).toBe(true)

        // ButtonRenderUtil: null bootstrap type, StyledContainer button transform, ToggleButton semi-transparent bg
        val plainBtn = Button("Plain").apply { bootstrap.type = null }
        val styledWrap = StyledContainer().apply {
            addChild(
                Button("Lower").apply {
                    bootstrap.textTransform = TextTransform.LOWERCASE
                    style.color = RgbaColor(255, 255, 0, 255)
                }
            )
            addChild(
                ToggleButton("Tog").apply {
                    isSelected = true
                    style.backgroundColor = RgbaColor(100, 150, 200, 128)
                }
            )
        }
        expect(JestElectricButtonRenderUtil.render(ctx, 10, 10, 100, 30, plainBtn, 0)).toBe(true)
        JestElectricComponentSnapshotRenderer.renderComponent(ctx, 10, 50, 200, 120, styledWrap, 0)

        // TextRenderUtil: Badge without bootstrap type, large fontSize >= 22px, bold, monospace, lowercase, none decoration
        val badgePlain = Badge("Neutral")
        val styledTxt = Label("Mixed").apply {
            style.fontSize = CssLength.px(24)
            style.fontFamily = CssFontFamily(genericFamily = CssGenericFontFamily.MONOSPACE)
            style.textDecoration = CssTextDecoration.NONE
            bootstrap.fontWeight = FontWeight.SEMIBOLD
            bootstrap.textTransform = TextTransform.LOWERCASE
        }
        expect(JestElectricTextRenderUtil.render(ctx, 10, 10, 100, 24, badgePlain)).toBe(true)
        expect(JestElectricTextRenderUtil.render(ctx, 10, 40, 150, 30, styledTxt)).toBe(true)

        // WorkspaceWindowRenderUtil: DockPanel, ToolPalette, MdiWindow, carousel tag
        val dp = DockPanel("dp-w9", "DP").apply { addChild(Text("X")) }
        val tp = ToolPalette(columns = 2).apply { addTool(ToolPaletteItem(id = "p1", name = "Pen", iconSvgOrPath = "pen.svg")) }
        val mdiWin = MdiWindow(windowId = "mw-1", title = "Doc", initialBounds = Rect(0, 0, 160, 120))
        val carousel = Container("car").apply { htmlTag = "carousel" }
        for (wc in listOf(dp, tp, mdiWin, carousel)) {
            expect(JestElectricWorkspaceWindowRenderUtil.canRender(wc)).toBe(true)
            expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 10, 10, 180, 120, wc, 0)).toBe(true)
        }

        // DataDisplayRenderUtil: LazyList, LazyRow, LazyGrid with empty children & totalItemCount > 0
        val lList = LazyList().apply { setItems(3, onLoadItem = { idx -> Text("I$idx") }) }
        val lRow = LazyRow().apply { setItems(3, onLoadItem = { idx -> Button("B$idx") }) }
        val lGrid = LazyGrid(columns = 2).apply { setItems(4, onLoadItem = { idx -> Text("C$idx") }) }
        for (dc in listOf(lList, lRow, lGrid)) {
            expect(JestElectricDataDisplayRenderUtil.render(ctx, 10, 10, 200, 120, dc, 0)).toBe(true)
        }

        // RenderContext fromApplication default arg
        val app = Application(initialContent = VStack(), title = "CtxDefault")
        expect(JestElectricRenderContext.fromApplication(app, ImageBuffer(320, 240), renderChild = { _, _, _, _, _, _, _ -> }).buffer.width).toEqual(320)
    }

    it("covers RoboComponentTreeFinder, RoboAppController, RoboFragmentController, RoboComponentExpectation, JestExpectation, GenericUiComponentSnapshotSerializer, and JestSuiteScope") {
        // Serializer self-closing leaf + container with text & children
        val serializer = GenericUiComponentSnapshotSerializer()
        val leaf = Divider().apply { id = "div-1" }
        expect(serializer.print(leaf, { v, _ -> v.toString() }, 0).contains("/>")).toBe(true)
        val branch = Container().apply {
            id = "box-1"
            addChild(Text("Hello"))
        }
        expect(serializer.print(branch, { v, _ -> v.toString() }, 0).contains("</Container>")).toBe(true)

        // TreeFinder: ToolPalette, Fragment MenuBar, DialogWindow, prefix menu match
        val tp = ToolPalette(columns = 2).apply { addTool(ToolPaletteItem(id = "t1", name = "Brush", iconSvgOrPath = "brush.svg")) }
        val frag = Fragment().apply {
            setMenuBar(MenuBar().apply { addChild(Menu("Edit").apply { addChild(MenuItem("Undo")) }) })
            addChild(tp)
        }
        val app = FragmentApplication(initialFragment = frag, title = "W9Tree")
        expect(RoboComponentTreeFinder.findMenuItem(app, "Edit", "Un")).toBeNotNull()
        expect(RoboComponentTreeFinder.findMenuItem(app, "Missing", "Item")).toBeNull()

        val ws = DockWorkspace().apply {
            val dp = DockPanel("d1", "D1").apply { addChild(Text("DPText")) }
            addDockPanel(dp, DockPosition.LEFT)
        }
        expect(RoboComponentTreeFinder.collectAllComponents(ws).any { it is Text && it.text == "DPText" }).toBe(true)

        // RoboAppController & RoboFragmentController
        val appCtrl = RoboAppController(app, Wave9MinimalRunnerNativeImpl())
        appCtrl.start().resume().idleMainLooper()
        expect(appCtrl.captureScreenshot()).toBeNull()
        expect(appCtrl.captureScreenshotPng()).toBeNull()
        expect(appCtrl.takeScreenshotPng("shot.png")).toBeNull()
        expect(appCtrl.takeScreenshot("shot.jpg")).toBeNull()
        appCtrl.stop().destroy()

        val fragCtrl = RoboFragmentController(frag, Wave9MinimalRunnerNativeImpl())
        fragCtrl.resume().pause().idleMainLooper().stop().destroy()

        // JestExpectation extra matchers
        val mapExpect = JestElectricRunner.expect(mapOf("a" to mapOf("b" to 1)))
        mapExpect.toHaveProperty("a.b", 1)
        mapExpect.toHaveProperty(listOf("a", "b"), 1)
        mapExpect.toMatchObject(mapOf("a" to mapOf("b" to 1)) as Any)

        // JestSuiteScope fit / itOnly / fdescribe / describeOnly / itFailing inside an isolated JestRunnerEngine
        val subSuite = JestElectricRunner.suite("W9SubFocusSuite", visualOnWindows = false) {
            itFailing("expected to fail") {
                throw IllegalStateException("expected")
            }
            fdescribe("focused child") {
                itOnly("focused it") {
                    expect(1 + 1).toEqual(2)
                }
            }
        }
        val report = JestRunnerEngine(JestRunConfig(colors = false, verbose = false)).run(listOf(subSuite))
        expect(report.allPassed).toBe(true)
    }
}
