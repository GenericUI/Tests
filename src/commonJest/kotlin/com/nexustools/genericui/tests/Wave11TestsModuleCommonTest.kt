package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.Toolbar
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.feedback.Alert
import com.nexustools.genericui.component.feedback.Banner
import com.nexustools.genericui.component.feedback.ProgressBar
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.SelectOption
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.Divider
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.surface.CollapsiblePanel
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.bootstrap.BootstrapPointerEvents
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.test.jestelectric.render.JestElectricButtonRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricContainerChromeRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricRenderContext
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.window.TitleBar
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine

private class W11TargetRunner(
    override val backendTarget: BackendTarget = BackendTarget.Gtk
) : DefaultJestElectricRunnerNativeImpl() {
    override val backendName: String = "w11-target-runner"
}

private fun w11AssertFails(block: () -> Unit): Boolean {
    return try {
        block()
        false
    } catch (_: AssertionError) {
        true
    }
}

private fun w11RenderCtx(width: Int = 520, height: Int = 360): JestElectricRenderContext {
    val buf = ImageBuffer(width, height, PixelFormat.RGBA_8888)
    return JestElectricRenderContext(
        buffer = buf,
        isDark = true,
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
}

@JestSuite
val wave11TestsModuleCommonSuite: JestSuiteNode = jestSuite("Wave11TestsModuleCommonTest") {

    afterEach {
        Animator.cancelAllAnimations()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        Application.current?.dispose()
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
        DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = null
        DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker = null
        DefaultJestElectricRunnerNativeImpl.hostCreateDirectoriesHook = null
        DefaultJestElectricRunnerNativeImpl.hostWriteBytesHook = null
    }

    it("covers JestExpectation mock/numeric/matcher delegations and RoboComponentExpectation positive & negated failures") {
        val suiteReport = JestElectricRunner.runSuiteAsync("W11Expectations", visualOnWindows = false) {
            it("exercises JestExpectation delegations") {
                val mockFn = jest.fn1<String, Int> { it.length }
                expect(mockFn("abc")).toBe(3)
                expect(mockFn("hello")).toBe(5)

                val expFn = expect(mockFn)
                expect(expFn.actual === mockFn).toBe(true)
                expect(expFn.isNot).toBe(false)
                expect(expFn.not.isNot).toBe(true)
                expFn.unwrap().toHaveBeenCalled()
                expFn.toHaveBeenCalled()
                expFn.toHaveBeenCalledTimes(2)
                expFn.toHaveBeenCalledWith("abc")
                expFn.toHaveBeenLastCalledWith("hello")
                expFn.toHaveBeenNthCalledWith(1, "abc")
                expFn.toHaveReturned()
                expFn.toHaveReturnedTimes(2)
                expFn.toHaveReturnedWith(3)
                expFn.toHaveLastReturnedWith(5)
                expFn.toHaveNthReturnedWith(1, 3)

                expect(3.14159).toBeCloseTo(3.14, 2)
                expect { throw IllegalArgumentException("w11-boom") }.toThrow(expectMatchers.any(IllegalArgumentException::class))
            }
        }
        expect(suiteReport.allPassed).toBe(true)

        // RoboComponentExpectation positive & .not branches (including failure paths)
        val nullExp = RoboComponentExpectation(null)
        nullExp.toBeHidden()
        nullExp.not.toExist()
        nullExp.not.toBeVisible()
        expect(w11AssertFails { nullExp.toExist() }).toBe(true)
        expect(w11AssertFails { nullExp.toBeVisible() }).toBe(true)
        expect(w11AssertFails { nullExp.toBeEnabled() }).toBe(true)

        val btn = Button("Save").apply {
            id = "w11-btn"
            addClass("btn-primary")
            tooltipText = "Save Document"
        }
        val btnExp = RoboComponentExpectation(btn)
        btnExp.toExist()
        btnExp.toBeVisible()
        btnExp.toBeEnabled()
        btnExp.toHaveText("Save")
        btnExp.toContainText("av")
        btnExp.toHaveClass("btn-primary")
        btnExp.toHaveTooltip("Save Document", substring = false)
        btnExp.toHaveTooltip("Doc", substring = true)

        expect(w11AssertFails { btnExp.not.toExist() }).toBe(true)
        expect(w11AssertFails { btnExp.not.toBeVisible() }).toBe(true)
        expect(w11AssertFails { btnExp.toBeHidden() }).toBe(true)
        expect(w11AssertFails { btnExp.not.toBeEnabled() }).toBe(true)
        expect(w11AssertFails { btnExp.toBeDisabled() }).toBe(true)
        expect(w11AssertFails { btnExp.toHaveText("Other") }).toBe(true)
        expect(w11AssertFails { btnExp.not.toHaveText("Save") }).toBe(true)
        expect(w11AssertFails { btnExp.toContainText("xyz") }).toBe(true)
        expect(w11AssertFails { btnExp.not.toContainText("av") }).toBe(true)
        expect(w11AssertFails { btnExp.toHaveClass("missing") }).toBe(true)
        expect(w11AssertFails { btnExp.not.toHaveClass("btn-primary") }).toBe(true)
        expect(w11AssertFails { btnExp.toHaveTooltip("Nope", substring = false) }).toBe(true)
        expect(w11AssertFails { btnExp.not.toHaveTooltip("Doc", substring = true) }).toBe(true)

        val cb = CheckBox("Agree", checked = true).apply { isEnabled = false; isVisible = false }
        val cbExp = RoboComponentExpectation(cb)
        cbExp.toBeDisabled()
        cbExp.toBeHidden()
        cbExp.toBeChecked()
        expect(w11AssertFails { cbExp.not.toBeDisabled() }).toBe(true)
        expect(w11AssertFails { cbExp.not.toBeHidden() }).toBe(true)
        expect(w11AssertFails { cbExp.not.toBeChecked() }).toBe(true)
        cb.isChecked = false
        expect(w11AssertFails { cbExp.toBeChecked() }).toBe(true)
    }

    it("covers JestSuiteScope modifiers/hooks and JestElectricRunner target & visual main helpers", timeoutMs = 15_000L) {
        val log = mutableListOf<String>()
        val scope = JestSuiteScope("W11Scope", DefaultJestElectricRunnerNativeImpl(), visualOnWindows = false).apply {
            beforeAll { log.add("ba") }
            afterAll { log.add("aa") }
            beforeEach { log.add("be") }
            afterEach { log.add("ae") }
            it("normal") { log.add("t1") }
            xit("skipped-xit") { log.add("skip") }
            itSkip("skipped-itSkip") { log.add("skip2") }
            itTodo("todo-item")
            itConcurrent("concurrent-item") { log.add("conc") }
            itEach(listOf(10, 20), { "case-$it" }) { v -> log.add("each-$v") }
            xdescribe("xdesc") { it("never") {} }
            describeSkip("descSkip") { it("never2") {} }
        }
        val engineReport = JestRunnerEngine(JestRunConfig(colors = false, verbose = false)).run(listOf(scope.toKNodeSuite()))
        expect(engineReport.allPassed).toBe(true)
        expect(log).toContain("ba")
        expect(log).toContain("aa")
        expect(log).toContain("each-10")

        val isWebTarget = JestElectricNativeRegistry.current().backendTarget == BackendTarget.Web

        // Missing target throws IllegalStateException
        val missingTarget = if (JestElectricNativeRegistry.forTarget(BackendTarget.IOS) == null) {
            BackendTarget.IOS
        } else {
            BackendTarget.Windows
        }
        var missingTargetErr = false
        try {
            if (isWebTarget) {
                JestElectricRunner.runSuiteForTargetAsync("Missing", missingTarget, visualOnWindows = false) {
                    it("noop") {}
                }
            } else {
                JestElectricRunner.runSuiteForTarget("Missing", missingTarget, visualOnWindows = false) {
                    it("noop") {}
                }
            }
        } catch (_: IllegalStateException) {
            missingTargetErr = true
        }
        expect(missingTargetErr).toBe(true)

        // Registered target + describe + runSuiteAcrossTargets + runSuiteAcrossTargetsAsync + runVisualAppTestMain
        var innerRuns = 0
        val targetRunner = W11TargetRunner(BackendTarget.Gtk)
        JestElectricNativeRegistry.registerTarget(BackendTarget.Gtk, targetRunner)
        val descReport = if (isWebTarget) {
            JestElectricRunner.runSuiteAsync("W11Describe", visualOnWindows = false) {
                it("ok") {
                    innerRuns += 1
                    expect(innerRuns > 0).toBe(true)
                }
            }
        } else {
            JestElectricRunner.describe("W11Describe", visualOnWindows = false) {
                it("ok") {
                    innerRuns += 1
                    expect(innerRuns > 0).toBe(true)
                }
            }
        }
        expect(descReport.allPassed).toBe(true)
        val syncMap = if (isWebTarget) {
            JestElectricRunner.runSuiteAcrossTargetsAsync("W11Across", listOf(BackendTarget.Gtk), visualOnWindows = false) {
                it("ok") {
                    innerRuns += 1
                    expect(innerRuns > 0).toBe(true)
                }
            }
        } else {
            JestElectricRunner.runSuiteAcrossTargets("W11Across", listOf(BackendTarget.Gtk), visualOnWindows = false) {
                it("ok") {
                    innerRuns += 1
                    expect(innerRuns > 0).toBe(true)
                }
            }
        }
        expect(syncMap.containsKey(BackendTarget.Gtk)).toBe(true)
        val asyncMap = JestElectricRunner.runSuiteAcrossTargetsAsync("W11AcrossAsync", listOf(BackendTarget.Gtk), visualOnWindows = false) {
            it("ok") {
                innerRuns += 1
                expect(innerRuns > 0).toBe(true)
            }
        }
        expect(asyncMap.containsKey(BackendTarget.Gtk)).toBe(true)
        val mainReport = if (isWebTarget) {
            JestElectricRunner.runSuiteAsync("W11VisualMain", visualOnWindows = false) {
                it("ok") {
                    innerRuns += 1
                    expect(innerRuns > 0).toBe(true)
                }
            }
        } else {
            JestElectricRunner.runVisualAppTestMain("W11VisualMain", arrayOf("--headless")) {
                it("ok") {
                    innerRuns += 1
                    expect(innerRuns > 0).toBe(true)
                }
            }
        }
        expect(mainReport.allPassed).toBe(true)
        expect(innerRuns).toEqual(4)
    }

    it("covers RoboComponentTreeFinder TitleBar, Dialog/PanelWindow, DockWorkspaceFragment, Tab.customComponent, extractText, and nested Menu") {
        expect(RoboComponentTreeFinder.collectAllComponents(null).isEmpty()).toBe(true)

        val dlg = DialogWindow(title = "Dlg").apply {
            setContent(Container().apply { addChild(Text("DlgBody")) })
            setTitleBar(TitleBar().apply { addLeading(Button("DlgLead")) })
        }
        val pwPanel = DockPanel("pw-p", "PWTitle").apply { addChild(Text("PWChild")) }
        // Give pwPanel an existing parent so PanelWindow keeps it out of a parent/panel resolveActiveFactory cycle while unshown
        Container().apply { addChild(pwPanel) }
        val pw = PanelWindow(
            title = "PW",
            panel = pwPanel
        )
        val tabCustom = Tab(tabId = "custom-tab", title = "CustomTab").apply { customComponent = Badge("4") }
        val tabs = TabContainer().apply { addTab(tabCustom, Text("TabBody")) }

        val wsFrag = DockWorkspaceFragment().apply {
            dockWorkspace.setBackgroundComponent(Text("BgNode"))
            dockWorkspace.addDockPanel(
                DockPanel("dp1", "DockOne").apply {
                    setTitleBar(TitleBar().apply {
                        addLeading(Button("L"))
                        addCenter(Label("C"))
                        addTrailing(Button("T"))
                    })
                },
                DockPosition.LEFT
            )
            addChild(tabs)
        }
        val hiddenParent = Container().apply {
            isVisible = false
            addChild(Button("HiddenChild"))
        }
        wsFrag.addChild(hiddenParent)

        val nestedSubMenu = Menu("Export").apply { addChild(MenuItem("PDF")) }
        val fileMenu = Menu("File").apply { addChild(nestedSubMenu) }
        val app = FragmentApplication(initialFragment = wsFrag, title = "W11App").apply {
            mainWindow.setMenuBar(MenuBar().apply { addChild(fileMenu) })
            mainWindow.setTitleBar(TitleBar().apply {
                addLeading(Button("WinLead"))
                addCenter(Label("WinCenter"))
                addTrailing(Button("WinTrail"))
            })
            pw.attachToMainWindow(mainWindow)
        }
        expect(pw.isVisible).toBe(true)

        val collected = RoboComponentTreeFinder.collectFromApplication(app)
        val dlgCollected = RoboComponentTreeFinder.collectAllComponents(dlg)
        expect(dlgCollected.any { it is Text && it.text == "DlgBody" }).toBe(true)
        expect(dlgCollected.any { it is Button && it.text == "DlgLead" }).toBe(true)
        expect(collected.any { it is Text && it.text == "PWChild" }).toBe(true)
        expect(collected.any { it is Badge && it.text == "4" }).toBe(true)
        expect(collected.any { it is Button && it.text == "WinLead" }).toBe(true)
        expect(RoboComponentTreeFinder.isEffectivelyVisible(hiddenParent.children[0])).toBe(false)

        expect(RoboComponentTreeFinder.extractText(Select(selectedValue = "optA"))).toEqual("optA")
        expect(RoboComponentTreeFinder.extractText(Select())).toEqual("")
        expect(RoboComponentTreeFinder.extractText(DockPanel("id", "PanelLbl"))).toEqual("PanelLbl")
        expect(RoboComponentTreeFinder.extractText(tabCustom)).toEqual("CustomTab")
        expect(RoboComponentTreeFinder.extractText(fileMenu)).toEqual("File")
        expect(RoboComponentTreeFinder.extractText(MenuItem("Save"))).toEqual("Save")
        expect(RoboComponentTreeFinder.extractText(app.mainWindow)).toEqual("W11App")
        expect(RoboComponentTreeFinder.extractText(Divider())).toEqual("")

        expect(RoboComponentTreeFinder.findMenuItem(app, "File", "PDF")).toBeNotNull()
        expect(RoboComponentTreeFinder.findMenuItem(app, "File", "Nope")).toBeNull()
    }

    it("covers DefaultJestElectricRunnerNativeImpl interactions, output paths, ButtonRenderUtil states, Chrome estimates, and SnapshotRenderer hitTestAt") {
        val runner = DefaultJestElectricRunnerNativeImpl()
        var clicked = 0
        val okBtn = Button("ClickMe").apply { setOnClick { clicked++ } }
        val disabledBtn = Button("Disabled").apply {
            setOnClick { clicked += 10 }
            isEnabled = false
        }
        val passThroughBtn = Button("Pass").apply {
            setOnClick { clicked += 100 }
            addClass("gui-layer-pass-through")
        }
        val cssNoneBtn = Button("CssNone").apply { style.pointerEvents = CssPointerEvents.NONE }
        val bsNoneBtn = Button("BsNone").apply { bootstrap.pointerEvents = BootstrapPointerEvents.NONE }
        val roField = TextField(value = "fixed").apply { isReadOnly = true }

        val app = Application(
            initialContent = VStack().apply {
                addChild(okBtn)
                addChild(disabledBtn)
                addChild(passThroughBtn)
                addChild(cssNoneBtn)
                addChild(bsNoneBtn)
                addChild(roField)
            },
            title = "W11App"
        ).apply {
            mainWindow.setMenuBar(MenuBar().apply {
                addChild(Menu("Tools").apply {
                    addChild(MenuItem("Run") { clicked += 1000 })
                    addChild(MenuItem("Off").apply { isEnabled = false })
                })
            })
            mainWindow.setNavBar(Navbar(brandTitle = "W11"))
            mainWindow.setBottomNavigationBar(BottomNavigationBar())
        }

        val scene = JestElectricComponentSnapshotRenderer.renderApplicationScene(app, 640, 480)
        expect(scene.buffer.width).toBe(640)
        val okNode = scene.nodes.firstOrNull { it.component === okBtn }
        expect(okNode).toBeNotNull()
        expect(runner.performNativeClickAt(app, okNode!!.x + 2, okNode.y + 2, 640, 480)).toBe(okBtn)
        expect(clicked).toBe(1)
        expect(runner.performNativeClickAt(app, 639, 479, 640, 480)).toBeNull()

        expect(runner.performNativeClick(disabledBtn)).toBe(false)
        expect(runner.performNativeHover(okBtn)).toBe(true)
        expect(runner.performNativeHover(passThroughBtn)).toBe(false)
        expect(runner.performNativeHover(cssNoneBtn)).toBe(false)
        expect(runner.performNativeHover(bsNoneBtn)).toBe(false)
        expect(runner.performNativeTypeText(roField, "abc")).toBe(false)
        expect(runner.performNativeTypeText(okBtn, "abc")).toBe(false)
        expect(runner.performNativeMenuClick(app, "Tools", "Off")).toBe(false)
        expect(runner.performNativeMenuClick(app, "Tools", "Run")).toBe(true)
        expect(clicked).toBe(1001)

        // Screenshot output path & hooks
        DefaultJestElectricRunnerNativeImpl.hostWorkingDirectoryProvider = { "D:/Repo" }
        DefaultJestElectricRunnerNativeImpl.hostFileOrDirExistsChecker = { it == "D:/Repo/examples" || it == "D:/Repo/common" }
        expect(DefaultJestElectricRunnerNativeImpl.resolveScreenshotOutputPath("shot")).toEqual("D:/Repo/examples/screenshots/shot.jpg")
        expect(DefaultJestElectricRunnerNativeImpl.resolveScreenshotOutputPath("D:/abs/img.png")).toEqual("D:/abs/img.png")
        expect(DefaultJestElectricRunnerNativeImpl.resolveScreenshotOutputPath("examples/screenshots/s.webp")).toEqual("D:/Repo/examples/screenshots/s.webp")

        // StyledButton states & backdropFilter in ButtonRenderUtil
        val ctx = w11RenderCtx(480, 320)
        for (stBtn in listOf(
            StyledButton("Dis").apply { isEnabled = false },
            StyledButton("Prs").apply { isActivePressed = true },
            StyledButton("Hov").apply { isHovered = true },
            StyledButton("Foc").apply {
                isFocused = true
                style.backdropFilter = CssFilter(blur = CssLength.px(3))
                style.borderRadius = com.nexustools.genericui.style.css.CssCornerRadii.px(6)
                style.borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.px(2)
            }
        )) {
            expect(JestElectricButtonRenderUtil.render(ctx, 10, 10, 120, 36, stBtn, 0)).toBe(true)
        }

        // ContainerChromeRenderUtil inline/natural size estimators
        val comps = listOf(
            Button("B"),
            Badge("Tag"),
            Heading("H", level = 2),
            Label("L"),
            TextField(),
            Select(options = listOf(SelectOption("1", "One"))),
            CheckBox("C"),
            Slider(),
            ProgressBar(),
            Divider(),
            Alert("Warn"),
            Banner("Note"),
            Toolbar(),
            CollapsiblePanel("Col", expanded = false),
            CollapsiblePanel("Exp", expanded = true),
            Card(title = "Card").apply { addChild(Text("In")) },
            HStack().apply { bootstrap.flexWrap = FlexWrap.WRAP; addChild(Button("A")); addChild(Button("B")) },
            FlexBox().apply { bootstrap.flexDirection = FlexDirection.ROW; bootstrap.flexWrap = FlexWrap.WRAP; addChild(Button("F")) },
            FlexBox().apply { bootstrap.flexDirection = FlexDirection.COLUMN }
        )
        for (c in comps) {
            expect(JestElectricContainerChromeRenderUtil.estimateInlineWidth(c) > 0).toBe(true)
            expect(JestElectricContainerChromeRenderUtil.estimateInlineHeight(c, 100) > 0).toBe(true)
            expect(JestElectricContainerChromeRenderUtil.estimateNaturalHeight(c, 200) > 0).toBe(true)
        }
    }
}
