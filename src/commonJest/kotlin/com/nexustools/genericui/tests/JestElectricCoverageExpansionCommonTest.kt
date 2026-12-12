package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.ButtonGroup
import com.nexustools.genericui.component.action.FloatingActionButton
import com.nexustools.genericui.component.action.IconButton
import com.nexustools.genericui.component.action.SplitDropdownButton
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.feedback.Alert
import com.nexustools.genericui.component.feedback.Banner
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.ColorPicker
import com.nexustools.genericui.component.form.DatePicker
import com.nexustools.genericui.component.form.NumberField
import com.nexustools.genericui.component.form.PasswordField
import com.nexustools.genericui.component.form.SearchField
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.SelectOption
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.form.TimePicker
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.layout.Column
import com.nexustools.genericui.component.layout.ColumnContainer
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.Divider
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.surface.Accordion
import com.nexustools.genericui.component.surface.AccordionItem
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.surface.CollapsiblePanel
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.enums.bootstrap.BootstrapPointerEvents
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.test.jestelectric.render.JestElectricButtonRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricContainerChromeRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricControlTintRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricInputFieldRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricMediaCanvasRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricRenderContext
import com.nexustools.genericui.test.jestelectric.render.JestElectricToggleSelectionRenderUtil
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine
import com.nexustools.knode.jest.runner.JestTestStatus

private fun makeRenderCtx(
    width: Int = 640,
    height: Int = 480,
    isDark: Boolean = true,
    backendTarget: String = "windows"
): Pair<JestElectricRenderContext, MutableList<AbstractComponent>> {
    val buf = ImageBuffer(width, height, PixelFormat.RGBA_8888)
    val children = mutableListOf<AbstractComponent>()
    val ctx = JestElectricRenderContext(
        buffer = buf,
        isDark = isDark,
        themeConfig = ThemeConfig(),
        backendTarget = backendTarget,
        bgWindow = if (isDark) RgbaColor(15, 23, 42) else RgbaColor(241, 245, 249),
        bgSurface = if (isDark) RgbaColor(22, 31, 52) else RgbaColor(248, 250, 252),
        bgCard = if (isDark) RgbaColor(30, 41, 59) else RgbaColor(255, 255, 255),
        bgElevated = if (isDark) RgbaColor(39, 52, 73) else RgbaColor(226, 232, 240),
        bgInput = if (isDark) RgbaColor(15, 23, 42) else RgbaColor(255, 255, 255),
        bgTitleBar = RgbaColor(20, 20, 24),
        bgMenuBar = RgbaColor(22, 22, 26),
        bgStatusBar = RgbaColor(18, 18, 22),
        borderSubtle = RgbaColor(60, 60, 70),
        borderStrong = RgbaColor(90, 90, 100),
        textPrimary = if (isDark) RgbaColor.WHITE else RgbaColor(15, 23, 42),
        textSecondary = RgbaColor(180, 180, 190),
        textMuted = RgbaColor(120, 130, 145),
        accent = RgbaColor(59, 130, 246),
        renderChild = { _, _, _, _, _, comp, _ ->
            children.add(comp)
        }
    )
    return ctx to children
}

private inline fun expectAssertFailure(block: () -> Unit) {
    var failed = false
    try {
        block()
    } catch (_: AssertionError) {
        failed = true
    }
    if (!failed) {
        throw AssertionError("Expected AssertionError to be thrown")
    }
}

private inline fun expectUnsupported(block: () -> Unit) {
    var threw = false
    try {
        block()
    } catch (_: UnsupportedOperationException) {
        threw = true
    }
    if (!threw) {
        throw AssertionError("Expected UnsupportedOperationException")
    }
}

@JestSuite
val jestElectricCoverageExpansionCommonSuite: JestSuiteNode = jestSuite("JestElectricCoverageExpansionCommonTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = null
        DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker = null
        DefaultJestElectricRunnerNativeImpl.hostCreateDirectoriesHook = null
        DefaultJestElectricRunnerNativeImpl.hostWriteBytesHook = null
        Application.current?.dispose()
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("covers JestElectricMediaCanvasRenderUtil across all extension surface types and child-container webviews") {
        val (darkCtx, darkDrawn) = makeRenderCtx(360, 260, isDark = true)
        val (lightCtx, _) = makeRenderCtx(360, 260, isDark = false)

        val nonCanvas = Button("NotCanvas")
        expect(JestElectricMediaCanvasRenderUtil.canRender(nonCanvas)).toBe(false)
        expect(JestElectricMediaCanvasRenderUtil.render(darkCtx, 0, 0, 100, 80, nonCanvas, 0)).toBe(false)
        val zeroCanvas = Container("canvas-zero").apply { id = "canvas-zero" }
        expect(JestElectricMediaCanvasRenderUtil.render(darkCtx, 0, 0, 0, 80, zeroCanvas, 0)).toBe(true)

        // Composite WebView container with child components
        val webViewWithChildren = Container("webview-box").apply {
            addChild(Text("Loaded DOM"))
        }
        expect(JestElectricMediaCanvasRenderUtil.render(darkCtx, 0, 0, 200, 100, webViewWithChildren, 0)).toBe(true)
        expect(darkDrawn.size).toEqual(1)

        // Exercise each specialized surface branch
        val variants = listOf(
            Container("codeeditor-box").apply { id = "code-editor-1" },
            Container("canvas-hist").apply { id = "histogram-view" },
            Container("canvas-filter").apply { id = "filter-preview" },
            Container("audio-player").apply { htmlTag = "genericui:audio"; id = "spectrum-visualizer" },
            Container("canvas-phys").apply { id = "physics-arena" },
            Container("video-player").apply { htmlTag = "genericui:video"; id = "video-1" },
            Container("webview-empty"),
            Container("canvas-generic").apply { id = "canvas-main" }
        )
        for (v in variants) {
            expect(JestElectricMediaCanvasRenderUtil.canRender(v)).toBe(true)
            expect(JestElectricMediaCanvasRenderUtil.render(darkCtx, 10, 10, 240, 160, v, 0)).toBe(true)
        }
        expect(JestElectricMediaCanvasRenderUtil.render(lightCtx, 10, 10, 240, 160, variants.last(), 0)).toBe(true)
    }

    it("covers JestElectricInputFieldRenderUtil, JestElectricButtonRenderUtil, JestElectricControlTintRenderUtil, and JestElectricToggleSelectionRenderUtil") {
        val (darkCtx, darkDrawn) = makeRenderCtx(480, 320, isDark = true)
        val (lightCtx, _) = makeRenderCtx(480, 320, isDark = false)

        // Input fields (dark + light, focused + disabled + labeled)
        val nonField = Button("No")
        expect(JestElectricInputFieldRenderUtil.canRender(nonField)).toBe(false)
        expect(JestElectricInputFieldRenderUtil.render(darkCtx, 0, 0, 100, 30, nonField)).toBe(false)
        expect(JestElectricInputFieldRenderUtil.render(darkCtx, 0, 0, 0, 30, TextField())).toBe(true)

        val fields = listOf(
            ColorPicker(RgbaColor(220, 40, 80)),
            DatePicker("2026-12-05"),
            TimePicker("14:30"),
            NumberField(42.0, label = "Count"),
            SearchField("query", placeholder = "Search...", label = "Find"),
            PasswordField("secret123", label = "Password"),
            TextField(value = "", placeholder = "Enter name", label = "Name").apply { isEnabled = false },
            TextField(value = "Focused", label = "VeryLongCaptionThatShouldBeClipped").apply { isFocused = true },
            TextArea(value = "", placeholder = "Multi-line notes", label = "Notes"),
            TextArea(value = "Populated text area content", label = "Body")
        )
        for (f in fields) {
            expect(JestElectricInputFieldRenderUtil.canRender(f)).toBe(true)
            expect(JestElectricInputFieldRenderUtil.render(darkCtx, 10, 10, 200, 36, f)).toBe(true)
            expect(JestElectricInputFieldRenderUtil.render(lightCtx, 10, 10, 200, 36, f)).toBe(true)
        }

        // ControlTint sprites & tintOffscreenControlBuffer across all states in dark + light
        for (dark in listOf(true, false)) {
            val disabledSprite = JestElectricControlTintRenderUtil.renderNativeControlSpriteOffscreen(40, 24, isDark = dark, isEnabled = false)
            val sunkenFocused = JestElectricControlTintRenderUtil.renderNativeControlSpriteOffscreen(40, 24, isDark = dark, isSunken = true, isFocused = true)
            val pressedSprite = JestElectricControlTintRenderUtil.renderNativeControlSpriteOffscreen(40, 24, isDark = dark, isPressed = true)
            val hoveredSprite = JestElectricControlTintRenderUtil.renderNativeControlSpriteOffscreen(40, 24, isDark = dark, isHovered = true)
            val defaultFocused = JestElectricControlTintRenderUtil.renderNativeControlSpriteOffscreen(40, 24, isDark = dark, isFocused = true)

            JestElectricControlTintRenderUtil.tintOffscreenControlBuffer(disabledSprite, RgbaColor(59, 130, 246), dark, isEnabled = false)
            JestElectricControlTintRenderUtil.tintOffscreenControlBuffer(sunkenFocused, RgbaColor(59, 130, 246), dark, outline = true)
            JestElectricControlTintRenderUtil.tintOffscreenControlBuffer(pressedSprite, RgbaColor(59, 130, 246), dark, isPressed = true)
            JestElectricControlTintRenderUtil.tintOffscreenControlBuffer(hoveredSprite, RgbaColor(59, 130, 246), dark, isHovered = true)
            JestElectricControlTintRenderUtil.tintOffscreenControlBuffer(defaultFocused, RgbaColor(59, 130, 246), dark, outline = true)
        }
        // Exercise wrapped text + glyph alphabet/symbols
        JestElectricControlTintRenderUtil.drawWrappedText(
            buf = darkCtx.buffer,
            x = 10,
            y = 10,
            maxW = 90,
            maxH = 120,
            text = "ABCDEFGHIJKLMNOPQRSTUVWXYZ 0123456789 :.,-+*/()[]{}<>%#@!=_|!?;\\~^`",
            color = RgbaColor.WHITE,
            scale = 2,
            bold = true,
            italic = true
        )

        // ButtonRenderUtil: FAB, SplitDropdownButton, ButtonGroup (H & V), IconButton, StyledButton with backdropFilter & borderWidth
        expect(JestElectricButtonRenderUtil.canRender(Text("No"))).toBe(false)
        expect(JestElectricButtonRenderUtil.render(darkCtx, 0, 0, 100, 30, Text("No"), 0)).toBe(false)
        expect(JestElectricButtonRenderUtil.render(darkCtx, 0, 0, 0, 30, Button("Z"), 0)).toBe(true)

        val fab = FloatingActionButton(icon = "plus.png", type = BootstrapType.SUCCESS)
        val split = SplitDropdownButton("Run").apply { bootstrap.type = BootstrapType.PRIMARY }
        val iconBtnNoText = IconButton(icon = "icons/save.png")
        val plainIconBtn = Button("", icon = "icons/open.png")
        val styledBtnBlur = StyledButton("Glass").apply {
            style.backdropFilter = CssFilter.blur(CssLength.px(4))
            style.borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.all(CssLength.px(2))
            style.borderColor = RgbaColor(100, 180, 255)
        }
        val groupH = ButtonGroup(Orientation.HORIZONTAL).apply {
            addChild(Button("A"))
            addChild(Button("B"))
        }
        val groupV = ButtonGroup(Orientation.VERTICAL).apply {
            addChild(Button("1"))
            addChild(Button("2"))
        }
        for (b in listOf(fab, split, iconBtnNoText, plainIconBtn, styledBtnBlur, groupH, groupV)) {
            expect(JestElectricButtonRenderUtil.canRender(b)).toBe(true)
            expect(JestElectricButtonRenderUtil.render(darkCtx, 10, 10, 160, 60, b, 0)).toBe(true)
        }
        expect(darkDrawn.isNotEmpty()).toBe(true)

        // ToggleSelection disabled / zero / secondary branches
        val disCheck = CheckBox("Disabled", checked = true).apply { isEnabled = false }
        expect(JestElectricToggleSelectionRenderUtil.render(lightCtx, 10, 10, 120, 28, disCheck)).toBe(true)
        val emptySelect = Select(options = listOf(SelectOption("k", "Val")), selectedValue = null)
        expect(JestElectricToggleSelectionRenderUtil.render(lightCtx, 10, 10, 120, 28, emptySelect)).toBe(true)
    }

    it("covers JestElectricContainerChromeRenderUtil and JestElectricRenderContext light theme + positioning + hitTest") {
        val lightApp = Application(
            initialContent = VStack().apply {
                addChild(Text("Light").apply { id = "light-txt" })
            },
            title = "Light App"
        ).apply {
            setThemeMode(ThemeMode.LIGHT)
            setThemeColor("#2563eb")
        }
        try {
            val lightRendered = JestElectricComponentSnapshotRenderer.renderApplicationScene(lightApp, 480, 320, backendTargetOverride = "web")
            expect(lightRendered.buffer.width).toEqual(480)
        } finally {
            lightApp.dispose()
        }

        val (ctx, drawn) = makeRenderCtx(480, 360, isDark = false, backendTarget = "web")
        val clipped = ctx.withClip(10, 10, 200, 200)
        expect(clipped.clipW).toEqual(200)
        expect(ctx.isWebTarget).toBe(true)

        // Positioning & hit-testing
        val absComp = StyledContainer().apply {
            style.position = CssPosition.ABSOLUTE
            style.right = CssLength.px(12)
            style.bottom = CssLength.px(16)
            style.width = CssLength.px(100)
            style.height = CssLength.px(40)
            style.transform = CssTransform.scale(1.1f, 0.9f)
        }
        val absBox = ctx.resolvePositionedBox(absComp, 0, 0, 50, 20)
        expect(absBox.w).toEqual(100)
        val tfBox = ctx.applyTransformToBox(absComp, absBox)
        expect(tfBox.w).toBeGreaterThan(100)
        ctx.recordRenderedNode(absComp, tfBox)
        expect(ctx.hitTestAt(tfBox.x + 5, tfBox.y + 5)).toBe(absComp)
        expect(ctx.hitTestAt(-10, -10)).toBeNull()

        val relComp = StyledContainer().apply {
            bootstrap.position = PositionMode.RELATIVE
            style.right = CssLength.px(4)
            style.bottom = CssLength.px(6)
        }
        val relBox = ctx.resolvePositionedBox(relComp, 20, 30, 80, 40)
        expect(relBox.x).toEqual(16)
        expect(relBox.y).toEqual(24)

        val fixedComp = StyledContainer().apply { bootstrap.position = PositionMode.FIXED }
        expect(ctx.resolveEffectiveCssPosition(fixedComp)).toEqual(CssPosition.FIXED)
        val stickyComp = StyledContainer().apply { bootstrap.position = PositionMode.STICKY }
        expect(ctx.resolveEffectiveCssPosition(stickyComp)).toEqual(CssPosition.STICKY)

        // Container variants
        val card = Card().apply {
            bootstrap.backgroundType = BootstrapType.INFO
            bootstrap.borderType = BootstrapType.PRIMARY
            addChild(Text("Inside Card"))
        }
        val acc = Accordion().apply {
            addItem(AccordionItem("i1", "Section 1", expanded = true).apply { addChild(Text("Open body")) })
            addItem(AccordionItem("i2", "Section 2", expanded = false))
        }
        val coll = CollapsiblePanel("Details", expanded = true).apply { addChild(Text("Body")) }
        val colRowWithCols = ColumnContainer().apply {
            addChild(Column(span = 4).apply { addChild(Text("Col A")) })
            addChild(Column(span = 8).apply { addChild(Text("Col B")) })
        }
        val colRowEmpty = ColumnContainer().apply { addChild(Button("Fallback")) }
        val flexCol = FlexBox().apply {
            style.flexDirection = FlexDirection.COLUMN
            addChild(Text("Flex1"))
            addChild(Text("Flex2"))
        }
        val flexRow = FlexBox().apply {
            style.flexDirection = FlexDirection.ROW
            addChild(Button("R1"))
            addChild(Button("R2"))
        }
        val hstack = HStack().apply { addChild(Button("H1")) }
        val vstack = VStack().apply { addChild(Button("V1")) }
        val banner = Banner("Heads up!").apply { addChild(Button("Dismiss")) }
        val alert = Alert("Saved successfully", type = BootstrapType.SUCCESS)
        val divider = Divider().apply { bootstrap.borderType = BootstrapType.SECONDARY }
        val focusedStyled = StyledContainer().apply {
            isFocused = true
            style.opacity = 0.8f
            style.borderColor = RgbaColor(80, 120, 200)
            style.borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.all(CssLength.px(2))
            style.focusRingColor = RgbaColor(59, 130, 246)
            style.focusRingWidth = CssLength.px(2)
        }
        for (c in listOf(card, acc, coll, colRowWithCols, colRowEmpty, flexCol, flexRow, hstack, vstack, banner, alert, divider, focusedStyled)) {
            expect(JestElectricContainerChromeRenderUtil.render(ctx, 10, 10, 320, 120, c, 0)).toBe(true)
        }
        expect(drawn.isNotEmpty()).toBe(true)
    }

    it("covers RoboComponentExpectation, RoboNodeInteraction, RoboAppController, RoboFragmentController, RoboComponentTreeFinder, SnapshotSerializer, and HeadlessLifecycleMarkerFactory") {
        // HeadlessLifecycleMarkerFactory
        expect(HeadlessLifecycleMarkerFactory.backendName).toEqual("headless-marker")
        expect(HeadlessLifecycleMarkerFactory.backendTarget).toEqual(BackendTarget.Windows)
        val nm = HeadlessLifecycleMarkerFactory.createNetworkMonitor()
        expect(nm.isOnline()).toBe(true)
        nm.setOnConnectivityChanged(null)
        nm.dispose()
        expect(nm.isDisposed).toBe(true)
        expectUnsupported { HeadlessLifecycleMarkerFactory.createApplication() }
        expectUnsupported { HeadlessLifecycleMarkerFactory.createWindow() }
        expectUnsupported { HeadlessLifecycleMarkerFactory.createButton("btn") }
        expectUnsupported { HeadlessLifecycleMarkerFactory.createContainer("div") }
        expectUnsupported { HeadlessLifecycleMarkerFactory.createText("p", "txt") }

        // RoboComponentExpectation positive & negative assertions
        val check = CheckBox("Accept", checked = true).apply {
            id = "chk"
            addClass("agree-cls")
            tooltipText = "Check to accept"
        }
        val exp = RoboComponentExpectation(check)
        exp.toExist()
        exp.toBeVisible()
        exp.toBeEnabled()
        exp.toHaveText("Accept")
        exp.toContainText("Acc")
        exp.toHaveClass("agree-cls")
        exp.toHaveTooltip("accept")
        exp.toHaveTooltip("Check to accept", substring = false)
        exp.toBeChecked()
        expectAssertFailure { exp.toBeHidden() }
        expectAssertFailure { exp.toBeDisabled() }
        expectAssertFailure { exp.not.toExist() }
        expectAssertFailure { exp.not.toBeVisible() }
        expectAssertFailure { exp.not.toBeEnabled() }
        expectAssertFailure { exp.not.toHaveText("Accept") }
        expectAssertFailure { exp.not.toContainText("Acc") }
        expectAssertFailure { exp.not.toHaveClass("agree-cls") }
        expectAssertFailure { exp.not.toHaveTooltip("accept") }
        expectAssertFailure { exp.not.toBeChecked() }

        val hiddenDis = CheckBox("Hidden").apply { isVisible = false; isEnabled = false }
        RoboComponentExpectation(hiddenDis).toBeHidden()
        RoboComponentExpectation(hiddenDis).toBeDisabled()
        RoboComponentExpectation(null).not.toExist()
        expectAssertFailure { RoboComponentExpectation(null).toExist() }
        expectAssertFailure { RoboComponentExpectation(null).toBeEnabled() }

        // RoboNodeInteraction & RoboAppController
        GenericUI.activeFactory = null
        val runner = DefaultJestElectricRunnerNativeImpl()
        val sel = Select(options = listOf(SelectOption("a", "A"), SelectOption("b", "B")), selectedValue = "a").apply { id = "sel" }
        val slider = Slider(value = 10.0, min = 0.0, max = 100.0).apply { id = "sld" }
        val tf = TextField("Hi").apply { id = "tf"; tooltipText = "Enter text"; addClass("tf-cls") }
        val disBtn = Button("Dead").apply { id = "dead"; isEnabled = false }
        val app = Application(
            initialContent = VStack().apply {
                addChild(check)
                addChild(sel)
                addChild(slider)
                addChild(tf)
                addChild(disBtn)
            },
            title = "Ctrl App"
        ).apply {
            mainWindow.setMenuBar(
                MenuBar().apply {
                    addChild(Menu("File").apply { addChild(MenuItem("Quit")) })
                }
            )
        }
        val appCtrl = RoboAppController(app, runner, visualWindow = false)
            .create().resume().visible().idleMainLooper(16L).pause().stop()
        try {
            expect(appCtrl.findAllButtons().size).toEqual(1)
            appCtrl.findById("missing").assertDoesNotExist().assertIsHidden()
            expectAssertFailure { appCtrl.findById("tf").assertDoesNotExist() }
            appCtrl.findByClass("tf-cls").assertExists().assertTextEquals("Hi").assertTextContains("H").assertHasTooltip("Enter")
            appCtrl.findByTooltip("Enter").assertIsEnabled().performHover().performFocus()
            appCtrl.findByText("Hi").assertIsVisible()
            appCtrl.findByText("Dead").assertIsDisabled()
            expectAssertFailure { appCtrl.findById("dead").performClick() }
            expectAssertFailure { appCtrl.findById("dead").performFocus() }
            expectAssertFailure { appCtrl.findById("dead").performTypeText("x") }
            appCtrl.findById("sel").performSelectValue("b")
            expect(sel.selectedValue).toEqual("b")
            appCtrl.findById("chk").performSetChecked(false)
            expect(check.isChecked).toBe(false)
            appCtrl.findById("sld").performSetSliderValue(55.0)
            expect(slider.value).toEqual(55.0)
            expectAssertFailure { appCtrl.clickMenu("Missing", "Item") }
            expect(appCtrl.captureScreenshot(320, 240)).toBeNotNull()
            expect(appCtrl.captureScreenshotPng(320, 240)).toBeNotNull()

            // Snapshot serializer
            val serializer = GenericUiComponentSnapshotSerializer()
            expect(serializer.test(tf)).toBe(true)
            expect(serializer.test(appCtrl.findById("tf"))).toBe(true)
            expect(serializer.print(null, { v, _ -> v.toString() }, 0)).toEqual("null")
            val serialized = serializer.print(appCtrl.findById("dead"), { v, _ -> v.toString() }, 0)
            expect(serialized.contains("enabled=\"false\"")).toBe(true)
            val hiddenSerialized = serializer.print(hiddenDis, { v, _ -> v.toString() }, 0)
            expect(hiddenSerialized.contains("visible=\"false\"")).toBe(true)
        } finally {
            appCtrl.destroy()
        }

        // RoboFragmentController + RoboComponentTreeFinder
        val frag = object : Fragment() {
            override fun onCreate(savedState: FragmentBundle?) {
                setMenuBar(MenuBar().apply { addChild(Menu("Edit").apply { addChild(MenuItem("Copy")) }) })
                setNavBar(Navbar(brandTitle = "Nav"))
                setBottomNavigationBar(BottomNavigationBar())
                addChild(Label("FragLbl").apply { id = "flbl"; tooltipText = "FragTip"; addClass("fcls") })
                addChild(Button("FragBtn").apply { id = "fbtn" })
                addChild(TabContainer().apply { addTab(Tab("T1"), Text("TabBody")) })
            }
        }
        val fragCtrl = RoboFragmentController(frag, runner).start().pause().resume().idleMainLooper(16L)
        try {
            expect(frag.state).toEqual(FragmentState.RESUMED)
            fragCtrl.findById("flbl").assertExists()
            fragCtrl.findByText("Frag", substring = true).assertExists()
            fragCtrl.findByClass("fcls").assertExists()
            fragCtrl.findByTooltip("FragTip").assertExists()
            expect(fragCtrl.findAllButtons().size).toEqual(1)
        } finally {
            fragCtrl.stop()
            fragCtrl.destroy()
        }
    }

    it("covers JestElectricRunner.suite, JestSuiteScope modifiers, JestExpectation matchers, and JestSuiteReport formatting", timeoutMs = 20_000L) {
        val builtSuite = JestElectricRunner.suite(
            "BuiltSuite",
            visualOnWindows = false,
            runnerImpl = DefaultJestElectricRunnerNativeImpl()
        ) {
            it("runs inside suite()") {
                expect(1 + 1).toBe(2)
            }
        }
        val engine = JestRunnerEngine(config = JestRunConfig(colors = false, verbose = false))
        val builtReport = engine.run(listOf(builtSuite))
        expect(builtReport.allPassed).toBe(true)

        // JestExpectation matchers
        val expNum = JestElectricRunner.expect(42)
        expect(expNum.actual).toEqual(42)
        expect(expNum.isNot).toBe(false)
        expNum.toStrictEqual(42)
        expNum.toBeDefined()
        expNum.toBeGreaterThanOrEqual(42)
        expNum.toBeLessThanOrEqual(42)
        JestElectricRunner.expect(3.14159).toBeCloseTo(3.14, 2)
        JestElectricRunner.expect(Double.NaN).toBeNaN()
        JestElectricRunner.expect("abc-123").toMatch(Regex("abc-\\d+"))
        JestElectricRunner.expect("abc-123").toMatch("123")
        JestElectricRunner.expect(listOf(mapOf("a" to 1))).toContainEqual(mapOf("a" to 1))
        JestElectricRunner.expect(mapOf("a" to mapOf("b" to 7))).toHaveProperty("a.b", 7)
        JestElectricRunner.expect(mapOf("a" to mapOf("b" to 7))).toHaveProperty(listOf("a", "b"), 7)
        JestElectricRunner.expect(mapOf("a" to 1, "b" to 2)).toMatchObject(mapOf("a" to 1))
        JestElectricRunner.expect("hello").toBeInstanceOf(String::class)
        JestElectricRunner.expect { throw IllegalArgumentException("bad arg") }.toThrow(IllegalArgumentException::class)
        JestElectricRunner.expect { throw IllegalArgumentException("bad arg") }.toThrow(Regex("bad.*"))

        // Async JestSuiteScope modifiers + target runners
        var concurrentRuns = 0
        JestElectricNativeRegistry.registerTarget(BackendTarget.Windows, DefaultJestElectricRunnerNativeImpl())
        val mapReports = JestElectricRunner.runSuiteAcrossTargetsAsync(
            suiteName = "Scope Modifiers",
            targets = listOf(BackendTarget.Windows),
            visualOnWindows = false
        ) {
            xit("skipped xit") {}
            itSkip("skipped itSkip") {}
            itTodo("todo item")
            itConcurrent("concurrent item") {
                concurrentRuns += 1
                expect(concurrentRuns).toEqual(1)
            }
            itFailing("expected failure") { throw IllegalStateException("expected") }
            itEach(listOf(1, 2), { n -> "case-$n" }) { n ->
                expect(n > 0).toBe(true)
            }
            describe("nested") {
                it("inner") { expect(3).toBe(3) }
            }
            xdescribe("skipped describe") {
                it("ignored") {}
            }
            describeSkip("skipped describeSkip") {
                it("ignored 2") {}
            }
        }
        val winReport = mapReports[BackendTarget.Windows]!!
        expect(winReport.allPassed).toBe(true)
        expect(winReport.formatSummary().contains("PASS")).toBe(true)
        expect(winReport.formatSummary().contains("SKIP")).toBe(true)
        expect(winReport.formatSummary().contains("TODO")).toBe(true)

        // Failing report summary & assertAllPassed
        val failedReport = JestSuiteReport(
            suiteName = "FailingSample",
            results = listOf(
                JestTestResult(
                    suitePath = "FailingSample",
                    testName = "bad",
                    passed = false,
                    durationMs = 1L,
                    failureMessage = "boom",
                    status = JestTestStatus.FAILED
                )
            )
        )
        expect(failedReport.formatSummary().contains("FAIL")).toBe(true)
        expectAssertFailure { failedReport.assertAllPassed() }
    }
}
