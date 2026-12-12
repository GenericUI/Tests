package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.RadioGroup
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.SelectOption
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.lazy.LazyColumn
import com.nexustools.genericui.component.lazy.LazyGrid
import com.nexustools.genericui.component.lazy.LazyRow
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.bootstrap.BootstrapFontSize
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.css.CssGenericFontFamily
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssFontFamily
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.test.jestelectric.render.JestElectricButtonRenderUtil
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

private fun w13AssertUnsupported(block: () -> Any?) {
    var threw = false
    try {
        block()
    } catch (_: UnsupportedOperationException) {
        threw = true
    }
    if (!threw) throw AssertionError("Expected UnsupportedOperationException")
}

private fun w13AssertAssertionError(block: () -> Unit) {
    var threw = false
    try {
        block()
    } catch (_: AssertionError) {
        threw = true
    }
    if (!threw) throw AssertionError("Expected AssertionError")
}

private fun w13NewCtx(
    w: Int = 480,
    h: Int = 360,
    backendTarget: String = "windows",
    isDark: Boolean = true
): JestElectricRenderContext {
    val buf = ImageBuffer(w, h, PixelFormat.RGBA_8888)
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
val wave13TestsCoverageSuite: JestSuiteNode = jestSuite("Wave13TestsCoverageTest") {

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

    it("covers HeadlessLifecycleMarkerFactory every create* method and JestElectricInputField/ToggleSelection/ControlTint/Text/DataDisplay renderers") {
        expect(HeadlessLifecycleMarkerFactory.backendName).toEqual("headless-marker")
        val nm = HeadlessLifecycleMarkerFactory.createNetworkMonitor()
        nm.setOnConnectivityChanged {}
        expect(nm.isOnline()).toBe(true)
        nm.dispose()
        expect(nm.isDisposed).toBe(true)

        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createApplication() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createWindow() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createMenuBar() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createMenu() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createMenuItem(checkable = false, radio = true) }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createContextMenu() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createDockWorkspace() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createDockArea() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createDockGroup() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createDockPanel() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createDockWindow() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createToolPalette() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createContainer("c") }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createStyledContainer("sc", "div") }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createStyledComponent("sc", "span") }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createBookContainer() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createScrollView() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createDivider() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createText("span", "txt") }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createMarkdownView() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createImage() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createTable() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createButton("btn") }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createStyledButton("sbtn") }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createDropdown() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createTextInput(multiline = true) }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createStyledTextInput(multiline = false, classPrefix = "sti") }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createSelect() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createCheckbox(switchStyle = true, radioStyle = false) }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createRangeSlider() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createTab(closable = false) }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createTabContainer() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createNavbar() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createBottomNavigationBar() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createProgressBar() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createSpinner() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createPopover() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createDialogWindow() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createFileBrowserDialog() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createStandardDialogs() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createLazyList() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createLazyGrid() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createTreeView() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createPermissionManager() }
        w13AssertUnsupported { HeadlessLifecycleMarkerFactory.createSystemTray() }

        val darkCtx = w13NewCtx(480, 360, isDark = true)
        val lightCtx = w13NewCtx(480, 360, isDark = false)

        // TextArea + RadioButton + RadioGroup
        val ta1 = TextArea(value = "Hello\nWorld").apply { label = "Bio"; isHovered = true; isFocused = true }
        val ta2 = TextArea(placeholder = "Empty...").apply { isEnabled = false; isActivePressed = true }
        expect(JestElectricInputFieldRenderUtil.render(darkCtx, 10, 10, 200, 80, ta1)).toBe(true)
        expect(JestElectricInputFieldRenderUtil.render(lightCtx, 10, 100, 200, 80, ta2)).toBe(true)

        val rb1 = RadioButton("Option 1", checked = true)
        val rb2 = RadioButton("Option 2", checked = false).apply { isEnabled = false }
        val rg = RadioGroup().apply {
            addChild(rb1)
            addChild(rb2)
        }
        expect(JestElectricToggleSelectionRenderUtil.render(darkCtx, 10, 10, 180, 28, rb1)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(lightCtx, 10, 40, 180, 28, rb2)).toBe(true)
        expect(JestElectricToggleSelectionRenderUtil.render(darkCtx, 10, 80, 200, 80, rg, 0)).toBe(true)

        // LazyColumn, LazyRow, LazyGrid with setItems
        val lazyList = LazyColumn().apply {
            setItems(3, onLoadItem = { idx -> Text("Row $idx") })
        }
        val lazyRow = LazyRow().apply {
            setItems(3, onLoadItem = { idx -> Text("Col $idx") })
        }
        val lazyGrid = LazyGrid(columns = 2).apply {
            setAttribute("data-min-column-width-px", "80")
            setItems(2, onLoadItem = { idx -> Text("Cell $idx") })
        }
        expect(JestElectricDataDisplayRenderUtil.render(darkCtx, 0, 0, 300, 150, lazyList, 0)).toBe(true)
        expect(JestElectricDataDisplayRenderUtil.render(darkCtx, 0, 0, 300, 80, lazyRow, 0)).toBe(true)
        expect(JestElectricDataDisplayRenderUtil.render(darkCtx, 0, 0, 300, 150, lazyGrid, 0)).toBe(true)

        // JestElectricTextRenderUtil helpers & JestElectricControlTintRenderUtil drawWrappedText/drawGlyph
        val styledTxt = Text("Sample Wrapped Word").apply {
            bootstrap.fontSize = BootstrapFontSize.FS_5
            style.fontWeight = FontWeight.NORMAL
            style.fontFamily = CssFontFamily(genericFamily = CssGenericFontFamily.MONOSPACE)
            style.textAlign = TextAlignment.END
            style.textDecoration = CssTextDecoration.NONE
        }
        expect(JestElectricTextRenderUtil.resolveScale(styledTxt, 1)).toEqual(1)
        expect(JestElectricTextRenderUtil.resolveBold(styledTxt, false)).toBe(false)
        expect(JestElectricTextRenderUtil.resolveLetterSpacingPx(styledTxt) >= 1).toBe(true)
        expect(JestElectricTextRenderUtil.resolveAlignedX(10, 200, 40, styledTxt) > 10).toBe(true)
        JestElectricTextRenderUtil.render(darkCtx, 10, 10, 200, 30, styledTxt)

        JestElectricControlTintRenderUtil.drawWrappedText(
            buf = darkCtx.buffer,
            x = 10,
            y = 10,
            maxW = 48,
            maxH = 80,
            text = "alpha beta gamma delta",
            color = RgbaColor.WHITE,
            scale = 1,
            bold = false,
            italic = false
        )
        JestElectricControlTintRenderUtil.drawGlyph(darkCtx.buffer, 10, 10, 'A', RgbaColor.WHITE, 1)

        // JestElectricRenderContext absolute positioning & custom style engine check
        val alienRoot = Container("alien-root").apply {
            htmlTag = "alien:box"
            addChild(Button("AbsChild").apply {
                style.position = CssPosition.ABSOLUTE
                style.right = CssLength.px(10)
                style.bottom = CssLength.px(10)
            })
        }
        val unalien = Container("unalien-box").apply {
            htmlTag = "unalien:box"
            addChild(Button("NativeChild"))
        }
        expect(darkCtx.isHostedInCustomStyleEngine(alienRoot.children.first())).toBe(true)
        expect(darkCtx.isHostedInCustomStyleEngine(unalien.children.first())).toBe(false)
        JestElectricComponentSnapshotRenderer.renderComponent(darkCtx, 0, 0, 320, 200, alienRoot, 0)
        // depth > 28 early return
        JestElectricComponentSnapshotRenderer.renderComponent(darkCtx, 0, 0, 320, 200, alienRoot, 29)
        // JestElectricButtonRenderUtil default args
        expect(JestElectricButtonRenderUtil.render(darkCtx, 10, 10, 120, 32, Button("W13Btn"))).toBe(true)
    }

    it("covers JestElectricComponentSnapshotRenderer full chrome, RoboComponentTreeFinder DockWorkspace, and RoboNodeInteraction error paths", timeoutMs = 15_000L) {
        val runner = DefaultJestElectricRunnerNativeImpl()
        val dlg = DialogWindow(title = "W13 Dialog").apply {
            isVisible = true
            setContent(VStack().apply { addChild(Button("DlgOk").apply { id = "dlg-ok" }) })
        }
        val app = FragmentApplication(
            initialFragment = object : Fragment() {
                override fun onCreate(savedState: FragmentBundle?) {
                    setMenuBar(MenuBar().apply { addChild(Menu("File").apply { addChild(MenuItem("Save")) }) })
                    setNavBar(Navbar(brandTitle = "W13Nav"))
                    setBottomNavigationBar(BottomNavigationBar().apply { addItem("home", "Home") })
                    addChild(
                        VStack().apply {
                            addChild(TextField(value = "hi").apply { id = "tf-1" })
                            addChild(Select(options = listOf(SelectOption("a", "A")), selectedValue = "a").apply { id = "sel-1" })
                            addChild(Switch("Sw", checked = false).apply { id = "sw-1" })
                            addChild(Slider(value = 0.5).apply { id = "sl-1" })
                            addChild(Button("DisabledBtn").apply { id = "dis-btn"; isEnabled = false })
                            addChild(Button("HiddenBtn").apply { id = "hid-btn"; isVisible = false })
                        }
                    )
                }
            },
            title = "W13 Full Chrome"
        )
        runner.launchVisualWindowForApp(app, "W13FullSuite")

        val rendered = JestElectricComponentSnapshotRenderer.renderApplication(app, 480, 360)
        expect(rendered.width).toEqual(480)

        // Render DialogWindow modal overlay directly
        JestElectricWorkspaceWindowRenderUtil.renderModalDialogOverlay(w13NewCtx(480, 360), 480, 360, 36, dlg)

        // App without FragmentApplication (app.getContent())
        val plainApp = Application(initialContent = VStack().apply { addChild(Text("PlainContent")) }, title = "Plain")
        val plainBuf = JestElectricComponentSnapshotRenderer.renderApplication(plainApp, 320, 240)
        expect(plainBuf.width).toEqual(320)

        // RoboComponentTreeFinder on DockWorkspaceFragment & DialogWindow
        val wsFrag = DockWorkspaceFragment().apply {
            dockWorkspace.addDockPanel(com.nexustools.genericui.component.dock.DockPanel("p1", "P1").apply {
                addChild(Text("PanelText"))
            }, DockPosition.LEFT)
        }
        val wsComponents = RoboComponentTreeFinder.collectAllComponents(wsFrag)
        expect(wsComponents.any { it is Text && it.text == "PanelText" }).toBe(true)
        expect(RoboComponentTreeFinder.collectAllComponents(dlg).any { it.id == "dlg-ok" }).toBe(true)

        // RoboFragmentController + RoboNodeInteraction error branches
        val activeFrag = app.rootFragmentContainer.currentFragment!!
        val fragCtrl = RoboFragmentController(activeFrag, runner)
        expect(fragCtrl.findById("tf-1").component).toBeNotNull()

        w13AssertAssertionError { fragCtrl.findById("hid-btn").performHover() }
        w13AssertAssertionError { fragCtrl.findById("dis-btn").performFocus() }
        w13AssertAssertionError { fragCtrl.findById("dis-btn").performTypeText("abc") }
        w13AssertAssertionError { fragCtrl.findById("tf-1").performSelectValue("a") }
        w13AssertAssertionError { fragCtrl.findById("sel-1").apply { (component as Select).isEnabled = false }.performSelectValue("a") }
        w13AssertAssertionError { fragCtrl.findById("tf-1").performSetChecked(true) }
        w13AssertAssertionError { fragCtrl.findById("sw-1").apply { (component as Switch).isEnabled = false }.performSetChecked(true) }
        w13AssertAssertionError { fragCtrl.findById("tf-1").performSetSliderValue(0.2) }
        w13AssertAssertionError { fragCtrl.findById("sl-1").apply { (component as Slider).isEnabled = false }.performSetSliderValue(0.2) }
    }

    it("covers JestElectricRunner.suite DSL helpers, JestSuiteScope modifiers, and JestExpectation matchers", timeoutMs = 15_000L) {
        val report = JestElectricRunner.runSuiteAsync("W13InnerRunnerSuite", visualOnWindows = false) {
            it("normal case") {
                expect(1 + 1).toEqual(2)
                expect { error("boom") }.toThrow("boom")
                JestElectricRunner.expectAsync { "async-ok" }.resolves.toEqual("async-ok")
            }
            itEach(listOf(10, 20), { v -> "each-$v" }) { v ->
                expect(v > 0).toBe(true)
            }
            itFailing("expected failure") {
                expect(1).toEqual(2)
            }
            itConcurrent("concurrent case") {
                expect("ok").toEqual("ok")
            }
            itSkip("skipped case") {}
            xit("xskipped case") {}
            itTodo("todo case")
            describe("nested") {
                it("nested pass") {
                    expect(listOf(1, 2, 3)).toHaveLength(3)
                }
            }
            xdescribe("skipped group") {
                it("ignored") {}
            }
            describeSkip("skipped group 2") {
                it("ignored 2") {}
            }
        }
        expect(report.passedCount >= 4).toBe(true)
        expect(report.failedCount).toEqual(0)
        expect(report.skippedCount >= 2).toBe(true)
        expect(report.todoCount >= 1).toBe(true)

        // Direct JestExpectation helper coverage
        val m = mapOf("user" to mapOf("name" to "Ada"))
        JestElectricRunner.expect(m).toHaveProperty("user.name", "Ada")
        JestElectricRunner.expect(m).toHaveProperty(listOf("user", "name"), "Ada")
    }
}
