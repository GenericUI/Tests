package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.component.action.SplitDropdownButton
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.content.Table
import com.nexustools.genericui.component.content.TableCell
import com.nexustools.genericui.component.content.TableColumn
import com.nexustools.genericui.component.content.TableRow
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.feedback.Alert
import com.nexustools.genericui.component.feedback.Banner
import com.nexustools.genericui.component.feedback.ProgressBar
import com.nexustools.genericui.component.feedback.Spinner
import com.nexustools.genericui.component.feedback.Toast
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.RangeSlider
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.SelectOption
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.navigation.Breadcrumb
import com.nexustools.genericui.component.navigation.BreadcrumbItem
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Blockquote
import com.nexustools.genericui.component.typography.CodeBlock
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.BootstrapPointerEvents
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.test.jestelectric.render.JestElectricButtonRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricContainerChromeRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricControlTintRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricRenderContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlinx.coroutines.delay

/**
 * Self-tests for `JestElectricRunner` (`:tests`), verifying Jest BDD matchers,
 * `knode:jest` suspend hooks/tests, asymmetric matchers, `.resolves`/`.rejects`, fake timers,
 * component tree snapshots, Robolectric-style `Application` and `Fragment` lifecycle controllers,
 * scene-graph queries, menu bar invocations, dock workspace traversal, and multi-target dispatch.
 */
@JestSuite
val jestElectricRunnerCoreSuite: JestSuiteNode = jestSuite("JestElectricRunnerTest") {

    it("evaluates JestExpectation matchers and nested lifecycle hooks via knode:jest") {
        val lifecycleOrder = mutableListOf<String>()

        val report = JestElectricRunner.runSuiteAsync("JestExpectation & Hooks Suite", visualOnWindows = false) {
            beforeAll {
                lifecycleOrder.add("beforeAll")
            }
            afterAll {
                lifecycleOrder.add("afterAll")
            }
            beforeEach {
                lifecycleOrder.add("beforeEach")
            }
            afterEach {
                lifecycleOrder.add("afterEach")
            }

            it("validates scalar, collection, inverted, asymmetric, and suspend matchers") {
                lifecycleOrder.add("test1")
                expect(2 + 2).toBe(4)
                expect("genericui").not.toBe("other")
                expect("JestElectricRunner").toContain("Electric")
                expect(listOf("a", "b", "c")).toHaveLength(3)
                expect(listOf("a", "b", "c")).toContain("b")
                expect(10).toBeGreaterThan(5)
                expect(3).toBeLessThan(8)
                expect(null).toBeNull()
                expect("non-null").toBeNotNull()
                expect(true).toBeTruthy()
                expect(false).toBeFalsy()
                expect(mapOf("runner" to "knode:jest", "count" to 42))
                    .toEqual(mapOf("runner" to expectMatchers.stringContaining("jest"), "count" to expectMatchers.any(Int::class)))
                expectAsync {
                    delay(1L)
                    "resolved-ok"
                }.resolves.toBe("resolved-ok")
                expectAsync {
                    throw IllegalArgumentException("boom")
                }.rejects.toThrow("boom")
            }

            describe("nested suite") {
                test("inherits outer beforeEach and afterEach") {
                    lifecycleOrder.add("test2")
                    expect(lifecycleOrder).toContain("beforeAll")
                }
            }
        }

        expect(report.allPassed).toBe(true)
        expect(report.totalCount).toBe(2)
        expect(report.passedCount).toBe(2)
        expect(report.failedCount).toBe(0)
        expect(lifecycleOrder).toContain("beforeAll")
        expect(lifecycleOrder).toContain("afterAll")
    }

    it("drives RoboAppController UI interactions and MenuBar triggers") {
        var clickCount = 0
        var lastTypedText = ""
        var menuSaved = false

        val report = JestElectricRunner.runSuiteAsync("RoboAppController UI Suite", visualOnWindows = false) {
            it("mounts Application, queries components, dispatches clicks/typing, and triggers MenuBar items") {
                val appController = launchApp(visualOnWindows = false) {
                    val root = Container("app-root")
                    val statusText = Text("Ready").apply {
                        id = "status-label"
                        addClass("status-badge")
                    }
                    val inputField = TextField(value = "", placeholder = "Enter project name").apply {
                        id = "project-input"
                        onValueChanged = { updated ->
                            lastTypedText = updated
                            statusText.text = "Project: $updated"
                        }
                    }
                    val actionBtn = Button("Build Project").apply {
                        id = "build-btn"
                        tooltipText = "Compile and package project"
                        onClick = {
                            clickCount++
                            statusText.text = "Built #$clickCount"
                        }
                    }
                    val toggleBox = CheckBox(label = "Enable Vulkan", checked = false).apply {
                        id = "vulkan-check"
                    }
                    val backendSelect = Select(
                        options = listOf(
                            SelectOption("win32", "Windows Win32"),
                            SelectOption("swing", "Java Swing")
                        ),
                        selectedValue = "win32"
                    ).apply {
                        id = "backend-select"
                    }
                    val zoomSlider = Slider(value = 100.0, min = 50.0, max = 200.0, step = 10.0).apply {
                        id = "zoom-slider"
                    }

                    root.addChild(statusText)
                    root.addChild(inputField)
                    root.addChild(actionBtn)
                    root.addChild(toggleBox)
                    root.addChild(backendSelect)
                    root.addChild(zoomSlider)

                    Application(initialContent = root, title = "Studio Test App").apply {
                        val fileMenu = Menu("&File").apply {
                            addChild(
                                MenuItem("&Save Project").apply {
                                    onClick = { menuSaved = true }
                                }
                            )
                        }
                        val bar = MenuBar().apply { addChild(fileMenu) }
                        mainWindow.setMenuBar(bar)
                    }
                }

                appController.findById("status-label")
                    .assertExists()
                    .assertIsVisible()
                    .assertTextEquals("Ready")
                    .assertHasClass("status-badge")

                appController.findByTooltip("Compile and package")
                    .assertExists()
                    .performHover()
                    .performClick()

                expect(clickCount).toBe(1)
                appController.findById("status-label").assertTextEquals("Built #1")

                appController.findById("project-input")
                    .performFocus()
                    .performTypeText("VectorStudio")

                expect(lastTypedText).toBe("VectorStudio")
                appController.findById("status-label").assertTextEquals("Project: VectorStudio")

                val checkNode = appController.findById("vulkan-check").performClick()
                expectNode(checkNode).toBeChecked()

                appController.findById("backend-select").performSelectValue("swing")
                appController.findById("backend-select").assertTextEquals("swing")

                appController.findById("zoom-slider").performSetSliderValue(150.0)
                val sliderComp = appController.findById("zoom-slider").component as Slider
                expect(sliderComp.value).toBe(150.0)

                appController.clickMenu("File", "Save Project")
                expect(menuSaved).toBe(true)

                expect(appController.findById("status-label")).toMatchInlineSnapshot(
                    "<Text id=\"status-label\" class=\"status-badge\">Project: VectorStudio</Text>"
                )
            }
        }

        expect(report.allPassed).toBe(true)
    }

    it("drives RoboFragmentController lifecycle and DockWorkspace traversal") {
        val events = mutableListOf<String>()

        val report = JestElectricRunner.runSuiteAsync("Fragment Lifecycle & DockWorkspace Suite", visualOnWindows = false) {
            it("drives Fragment through CREATED -> RESUMED -> STOPPED -> DESTROYED and inspects DockWorkspace") {
                val controller = launchFragment {
                    object : Fragment() {
                        override fun onCreate(savedState: FragmentBundle?) {
                            events.add("onCreate")
                            val workspace = DockWorkspace().apply {
                                id = "studio-dock"
                            }
                            val layersPanel = DockPanel(panelId = "layers-panel", title = "Layers").apply {
                                id = "layers-dock-panel"
                                addChild(
                                    Button("Add Layer").apply {
                                        id = "add-layer-btn"
                                    }
                                )
                            }
                            workspace.addDockPanel(layersPanel, DockPosition.RIGHT)
                            addChild(workspace)
                        }

                        override fun onStart() {
                            events.add("onStart")
                        }

                        override fun onResume() {
                            events.add("onResume")
                        }

                        override fun onPause() {
                            events.add("onPause")
                        }

                        override fun onStop() {
                            events.add("onStop")
                        }

                        override fun onDestroy() {
                            events.add("onDestroy")
                        }
                    }
                }

                expect(controller.fragment.state).toBe(FragmentState.RESUMED)
                expect(events).toContain("onCreate")
                expect(events).toContain("onStart")
                expect(events).toContain("onResume")

                controller.findById("layers-dock-panel")
                    .assertExists()
                    .assertTextEquals("Layers")

                controller.findByText("Add Layer")
                    .assertExists()
                    .performClick()

                controller.stop()
                expect(controller.fragment.state).toBe(FragmentState.STOPPED)
                expect(events).toContain("onPause")
                expect(events).toContain("onStop")

                controller.destroy()
                expect(controller.fragment.state).toBe(FragmentState.DESTROYED)
                expect(events).toContain("onDestroy")
            }

            it("mounts FragmentApplication and transitions initial Fragment to RESUMED") {
                val appCtrl = launchApp(visualOnWindows = false) {
                    val frag = object : Fragment() {
                        override fun onCreate(savedState: FragmentBundle?) {
                            addChild(
                                Text("FragmentApp Ready").apply {
                                    id = "frag-app-title"
                                }
                            )
                        }
                    }
                    FragmentApplication(initialFragment = frag, title = "FragmentApp Test")
                }

                expect(appCtrl.app.currentFragment?.state).toBe(FragmentState.RESUMED)
                appCtrl.findById("frag-app-title").assertTextEquals("FragmentApp Ready")
            }
        }

        expect(report.allPassed).toBe(true)
    }

    it("renders snapshot modular utilities and FlexWrap layout") {
        val untinted = JestElectricControlTintRenderUtil.renderNativeControlSpriteOffscreen(
            w = 80,
            h = 28,
            isDark = true,
            isSunken = false
        )
        val tinted = JestElectricControlTintRenderUtil.renderNativeControlSpriteOffscreen(
            w = 80,
            h = 28,
            isDark = true,
            isSunken = false
        )
        JestElectricControlTintRenderUtil.tintOffscreenControlBuffer(
            offscreen = tinted,
            tintColor = RgbaColor(220, 53, 69),
            isDark = true,
            outline = false
        )
        val untintedMid = untinted.getPixel(40, 14)
        val tintedMid = tinted.getPixel(40, 14)
        expect(tintedMid.r).not.toBe(untintedMid.r)
        val tintedTopBevel = tinted.getPixel(40, 1)
        val tintedBottomBevel = tinted.getPixel(40, 26)
        expect(tintedTopBevel.r).toBeGreaterThanOrEqual(tintedBottomBevel.r)

        val wrappedRow = HStack(gapPx = 8).apply {
            bootstrap.flexWrap = FlexWrap.WRAP
            for (i in 1..6) {
                addChild(Button("Action Button $i", type = BootstrapType.PRIMARY))
            }
        }
        val unwrappedRow = HStack(gapPx = 8).apply {
            bootstrap.flexWrap = FlexWrap.NOWRAP
            for (i in 1..6) {
                addChild(Button("Action Button $i", type = BootstrapType.PRIMARY))
            }
        }
        val wrappedEstH = JestElectricContainerChromeRenderUtil.estimateNaturalHeight(wrappedRow, availW = 280)
        val unwrappedEstH = JestElectricContainerChromeRenderUtil.estimateNaturalHeight(unwrappedRow, availW = 280)
        expect(wrappedEstH).toBeGreaterThan(unwrappedEstH)

        val root = VStack(gapPx = 8).apply {
            addChild(Heading("RenderUtil Suite", level = 2).apply {
                style.textTransform = TextTransform.UPPERCASE
            })
            addChild(Breadcrumb().setItems(listOf(BreadcrumbItem("home", "Home"), BreadcrumbItem("tests", "Tests", isActive = true))))
            addChild(wrappedRow)
            addChild(StyledContainer().apply {
                style.backgroundColor = RgbaColor(30, 58, 138)
                addChild(StyledButton("Custom Styled Button").apply {
                    style.backgroundColor = RgbaColor(16, 185, 129)
                })
            })
            addChild(Blockquote("Modular rendering architecture", footerCitation = "GenericUI"))
            addChild(CodeBlock("fun render() = true"))
            addChild(ProgressBar(progress = 0.75f).apply { label = "75%" })
            addChild(Table().apply {
                setAttribute("data-column-weights", "2.0,1.0")
                setColumns(listOf(TableColumn("name", "Component"), TableColumn("status", "Status")))
                setRows(listOf(TableRow("row-1", listOf(TableCell("Table"), TableCell("OK")))))
            })
        }
        val app = Application(initialContent = root, title = "Modular Snapshot Test")
        val snapshot = JestElectricComponentSnapshotRenderer.renderApplication(app, width = 640, height = 480)
        expect(snapshot.width).toBe(640)
        expect(snapshot.height).toBe(480)
    }

    it("applies snapshot backdrop blur to StyledContainer and StyledButton") {
        val w = 120
        val h = 80
        fun createSplitSeamBuffer(): ImageBuffer =
            ImageBuffer(
                width = w,
                height = h,
                pixelFormat = PixelFormat.RGBA_8888
            ).also { imageBuffer ->
                for (py in 0 until h) {
                    for (px in 0 until w) {
                        imageBuffer.setPixel(
                            px,
                            py,
                            if (px < w / 2) RgbaColor(240, 10, 10, 255) else RgbaColor(10, 10, 240, 255)
                        )
                    }
                }
            }

        fun createBackdropTestContext(imageBuffer: ImageBuffer): JestElectricRenderContext =
            JestElectricRenderContext(
                buffer = imageBuffer,
                isDark = true,
                themeConfig = ThemeConfig(),
                backendTarget = "windows",
                bgWindow = RgbaColor(18, 18, 22),
                bgSurface = RgbaColor(24, 24, 30),
                bgCard = RgbaColor(32, 32, 38),
                bgElevated = RgbaColor(40, 40, 48),
                bgInput = RgbaColor(28, 28, 34),
                bgTitleBar = RgbaColor(20, 20, 24),
                bgMenuBar = RgbaColor(22, 22, 26),
                bgStatusBar = RgbaColor(18, 18, 22),
                borderSubtle = RgbaColor(60, 60, 70),
                borderStrong = RgbaColor(90, 90, 100),
                textPrimary = RgbaColor.WHITE,
                textSecondary = RgbaColor(200, 200, 200),
                textMuted = RgbaColor(150, 150, 150),
                accent = RgbaColor(255, 126, 150),
                renderChild = { _, _, _, _, _, _, _ -> }
            )

        val buf = createSplitSeamBuffer()
        val glass = StyledContainer().apply {
            style.backgroundColor = RgbaColor(0, 0, 0, 0)
            style.backdropFilter = CssFilter.blur(CssLength.px(6))
        }
        val ctx = createBackdropTestContext(buf)
        JestElectricContainerChromeRenderUtil.renderContainerChromeBackgroundAndBorder(
            ctx = ctx,
            x = 10,
            y = 10,
            w = 100,
            h = 60,
            comp = glass
        )
        val seamPixel = buf.getPixel(59, 40)
        expect(seamPixel.b).toBeGreaterThan(25)
        expect(seamPixel.r).toBeLessThan(225)

        val btnBuf = createSplitSeamBuffer()
        val glassBtn = StyledButton("").apply {
            style.backgroundColor = RgbaColor(0, 0, 0, 0)
            style.borderWidth = CssEdgeLengths.ZERO
            style.backdropFilter = CssFilter.blur(CssLength.px(6))
        }
        val btnCtx = createBackdropTestContext(btnBuf)
        expect(
            JestElectricButtonRenderUtil.render(
                ctx = btnCtx,
                x = 10,
                y = 24,
                w = 100,
                h = 32,
                comp = glassBtn
            )
        ).toBe(true)
        val btnSeamPixel = btnBuf.getPixel(59, 28)
        expect(btnSeamPixel.b).toBeGreaterThan(25)
        expect(btnSeamPixel.r).toBeLessThan(225)

        val customGlassBuf = createSplitSeamBuffer()
        val customGlass = StyledContainer(classPrefix = "hud-pill").apply {
            style.backgroundColor = RgbaColor(0, 0, 0, 0)
            style.backdropFilter = CssFilter.blur(CssLength.px(6))
        }
        expect(customGlass.resolveVisualSpec().backdropBlurPx).toBe(6f)
        JestElectricContainerChromeRenderUtil.renderContainerChromeBackgroundAndBorder(
            ctx = createBackdropTestContext(customGlassBuf),
            x = 10,
            y = 10,
            w = 100,
            h = 60,
            comp = customGlass
        )
        val customSeamPixel = customGlassBuf.getPixel(59, 40)
        expect(customSeamPixel.b).toBeGreaterThan(25)
        expect(customSeamPixel.r).toBeLessThan(225)
    }

    it("dispatches to registered BackendTargets and fails fast when unregistered") {
        val prevRunner = JestElectricNativeRegistry.current()
        val prevFactory = GenericUI.activeFactory
        try {
            JestElectricNativeRegistry.resetToDefault()
            var missingTargetThrew = false
            var neverRanExecuted = false
            try {
                JestElectricRunner.runSuiteForTargetAsync(
                    suiteName = "Missing Target Suite",
                    target = BackendTarget.IPadOS,
                    visualOnWindows = false
                ) {
                    it("never runs") {
                        neverRanExecuted = true
                        expect(neverRanExecuted).toBe(true)
                    }
                }
            } catch (_: IllegalStateException) {
                missingTargetThrew = true
            }
            expect(missingTargetThrew).toBe(true)
            expect(neverRanExecuted).toBe(false)

            val ipadosStubRunner = object : DefaultJestElectricRunnerNativeImpl() {
                override val backendName: String = "test-ipados-target"
                override val backendTarget: BackendTarget = BackendTarget.IPadOS
            }
            JestElectricNativeRegistry.registerTarget(BackendTarget.IPadOS, ipadosStubRunner)
            expect(JestElectricNativeRegistry.forTarget(BackendTarget.IPadOS)).toBe(ipadosStubRunner)
            expect(JestElectricNativeRegistry.registeredTargets().contains(BackendTarget.IPadOS)).toBe(true)

            val reports = JestElectricRunner.runSuiteAcrossTargetsAsync(
                suiteName = "Target Dispatch Verification",
                targets = listOf(BackendTarget.IPadOS),
                visualOnWindows = false
            ) {
                it("dispatches using target-specific runner") {
                    expect(JestElectricNativeRegistry.current().backendTarget).toBe(BackendTarget.IPadOS)
                    expect(JestElectricNativeRegistry.current().backendName).toBe("test-ipados-target")
                }
            }
            expect(reports.size).toBe(1)
            expect(reports.getValue(BackendTarget.IPadOS).allPassed).toBe(true)
        } finally {
            JestElectricNativeRegistry.resetToDefault()
            JestElectricNativeRegistry.register(prevRunner)
            GenericUI.activeFactory = prevFactory
        }
    }

    it("enforces Button-only BootstrapType tinting and neutral non-Button controls") {
        fun renderComponentBytes(comp: AbstractComponent): ByteArray {
            val app = Application(
                initialContent = VStack().apply { addChild(comp) },
                title = "Control Tint Verify"
            )
            return JestElectricComponentSnapshotRenderer.renderApplication(app, width = 200, height = 80).bytes
        }

        expect(renderComponentBytes(Button("Save", type = BootstrapType.NONE)))
            .not.toEqual(renderComponentBytes(Button("Save", type = BootstrapType.DANGER)))
        expect(renderComponentBytes(Alert("Heads up", type = BootstrapType.INFO)))
            .not.toEqual(renderComponentBytes(Alert("Heads up", type = BootstrapType.DANGER)))
        expect(renderComponentBytes(Badge("OK", type = BootstrapType.SUCCESS)))
            .not.toEqual(renderComponentBytes(Badge("OK", type = BootstrapType.DANGER)))
        expect(renderComponentBytes(Banner("Notice", type = BootstrapType.INFO)))
            .not.toEqual(renderComponentBytes(Banner("Notice", type = BootstrapType.DANGER)))
        expect(renderComponentBytes(Toast(title = "Saved", message = "Done", type = BootstrapType.INFO)))
            .not.toEqual(renderComponentBytes(Toast(title = "Saved", message = "Done", type = BootstrapType.DANGER)))
        expect(renderComponentBytes(Card(type = BootstrapType.INFO)))
            .not.toEqual(renderComponentBytes(Card(type = BootstrapType.DANGER)))

        expect(renderComponentBytes(DropdownButton("Menu").apply { bootstrap.type = BootstrapType.NONE }))
            .toEqual(renderComponentBytes(DropdownButton("Menu").apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(SplitDropdownButton("Split").apply { bootstrap.type = BootstrapType.NONE }))
            .toEqual(renderComponentBytes(SplitDropdownButton("Split").apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(ProgressBar(progress = 0.6f).apply { bootstrap.type = BootstrapType.PRIMARY }))
            .toEqual(renderComponentBytes(ProgressBar(progress = 0.6f).apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(Spinner(label = "Loading").apply { bootstrap.type = BootstrapType.PRIMARY }))
            .toEqual(renderComponentBytes(Spinner(label = "Loading").apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(CheckBox("Accept", checked = true).apply { bootstrap.type = BootstrapType.PRIMARY }))
            .toEqual(renderComponentBytes(CheckBox("Accept", checked = true).apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(Switch("Dark Mode", checked = true).apply { bootstrap.type = BootstrapType.PRIMARY }))
            .toEqual(renderComponentBytes(Switch("Dark Mode", checked = true).apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(RangeSlider(20.0, 80.0).apply { bootstrap.type = BootstrapType.PRIMARY }))
            .toEqual(renderComponentBytes(RangeSlider(20.0, 80.0).apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(StyledSlider(0.0, 100.0, 45.0).apply { bootstrap.type = BootstrapType.PRIMARY }))
            .toEqual(renderComponentBytes(StyledSlider(0.0, 100.0, 45.0).apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(object : Composite() {}.apply { bootstrap.type = BootstrapType.NONE }))
            .toEqual(renderComponentBytes(object : Composite() {}.apply { bootstrap.type = BootstrapType.DANGER }))
        expect(renderComponentBytes(StyledComponent().apply { bootstrap.type = BootstrapType.NONE; bootstrap.backgroundType = BootstrapType.NONE }))
            .toEqual(renderComponentBytes(StyledComponent().apply { bootstrap.type = BootstrapType.DANGER; bootstrap.backgroundType = BootstrapType.DANGER }))
        expect(renderComponentBytes(StyledContainer().apply { bootstrap.backgroundType = BootstrapType.NONE; bootstrap.borderType = BootstrapType.NONE }))
            .toEqual(renderComponentBytes(StyledContainer().apply { bootstrap.backgroundType = BootstrapType.DANGER; bootstrap.borderType = BootstrapType.DANGER }))
        expect(renderComponentBytes(TextField().apply { value = "Hello"; bootstrap.type = BootstrapType.NONE }))
            .toEqual(renderComponentBytes(TextField().apply { value = "Hello"; bootstrap.type = BootstrapType.DANGER; bootstrap.borderType = BootstrapType.DANGER }))
        expect(renderComponentBytes(Container().apply { bootstrap.backgroundType = BootstrapType.NONE; bootstrap.borderType = BootstrapType.NONE }))
            .toEqual(renderComponentBytes(Container().apply { bootstrap.backgroundType = BootstrapType.DANGER; bootstrap.borderType = BootstrapType.DANGER }))

        val tcPrimary = TabContainer().apply {
            addTab(Tab(title = "First").apply { bootstrap.type = BootstrapType.PRIMARY }, Text("Tab 1"))
            addTab(Tab(title = "Second").apply { bootstrap.type = BootstrapType.SUCCESS }, Text("Tab 2"))
        }
        val tcDanger = TabContainer().apply {
            bootstrap.type = BootstrapType.DANGER
            addTab(Tab(title = "First").apply { bootstrap.type = BootstrapType.DANGER }, Text("Tab 1"))
            addTab(Tab(title = "Second").apply { bootstrap.type = BootstrapType.WARNING }, Text("Tab 2"))
        }
        expect(renderComponentBytes(tcPrimary)).toEqual(renderComponentBytes(tcDanger))
    }

    it("platform default runner selects native backend and captures PNG screenshots") {
        val prevRunner = JestElectricNativeRegistry.current()
        val prevFactory = GenericUI.activeFactory
        try {
            JestElectricNativeRegistry.resetToDefault()
            val defaultRunner = JestElectricNativeRegistry.current()
            val platformRunner = createPlatformDefaultJestElectricRunner()

            expect(defaultRunner::class).not.toBe(DefaultJestElectricRunnerNativeImpl::class)
            expect(platformRunner::class).not.toBe(DefaultJestElectricRunnerNativeImpl::class)
            val target = defaultRunner.backendTarget
            expect(target).toBeNotNull(); if (target == null) throw AssertionError("Expected target to be non-null")
            expect(platformRunner.backendTarget).toBe(target)
            expect(GenericUI.activeFactory?.backendTarget).toBe(target)

            val report = JestElectricRunner.runSuiteAsync(
                suiteName = "Platform Default Native Screenshot Verification",
                visualOnWindows = false,
                runnerImpl = defaultRunner
            ) {
                it("captures screenshot and valid PNG when native rendering context is active") {
                    val appCtrl = launchApp(visualOnWindows = false) {
                        ScreenshotVerificationHelper.buildStyledSampleFragmentApp("Common Native Screenshot")
                    }
                    val buffer = appCtrl.captureScreenshot(width = 320, height = 200)
                    val png = appCtrl.captureScreenshotPng(width = 320, height = 200)
                    if (buffer != null || png != null) {
                        ScreenshotVerificationHelper.assertValidNativePngScreenshot(
                            buffer = buffer,
                            pngBytes = png,
                            expectedW = 320,
                            expectedH = 200,
                            contextLabel = defaultRunner.backendName
                        )
                    }
                }
            }
            expect(report.allPassed).toBe(true)
        } finally {
            JestElectricNativeRegistry.resetToDefault()
            JestElectricNativeRegistry.register(prevRunner)
            GenericUI.activeFactory = prevFactory
        }
    }

    it("syncs FakeTimersController, pumpUiEvents, Animator, and timers deterministically") {
        Animator.cancelAllAnimations()
        val prevFactory = GenericUI.activeFactory
        try {
            val report = JestElectricRunner.runSuiteAsync(
                suiteName = "Animator Virtual Clock Sync",
                visualOnWindows = false,
                runnerImpl = DefaultJestElectricRunnerNativeImpl()
            ) {
                it("advances FakeTimersController, Animator.animateFloat, and AbstractComponent.animate via advanceTimersByTime") {
                    var animatedComponentValue = 0f
                    var completed = false
                    var floatValue = 0f
                    var timerFired = false

                    useFakeTimers(nowMs = 1_000L)
                    fakeTimers.setTimeout(150L) {
                        timerFired = true
                    }

                    val box = Container("anim-box")
                    val appCtrl = launchApp(visualOnWindows = false) {
                        Application(title = "Anim Test").apply {
                            mainWindow.setContent(box)
                        }
                    }

                    val animHandle = Animator.animateFloat(
                        from = 0f,
                        to = 100f,
                        durationMs = 200,
                        timingFunction = CssTimingFunction.LINEAR,
                        onUpdate = { floatValue = it }
                    )
                    val compHandle = box.animate(
                        durationMs = 200,
                        timingFunction = CssTimingFunction.LINEAR,
                        onUpdate = { animatedComponentValue = it },
                        onComplete = { cancelled -> if (!cancelled) completed = true }
                    )

                    expect(animHandle.isRunning).toBe(true)
                    expect(compHandle.isRunning).toBe(true)

                    advanceTimersByTime(96L)
                    expect(floatValue in 40f..60f).toBe(true)
                    expect(animatedComponentValue in 0.40f..0.60f).toBe(true)
                    expect(completed).toBe(false)
                    expect(timerFired).toBe(false)

                    advanceTimersByTime(120L)
                    expect(floatValue).toBeCloseTo(100f, 3)
                    expect(animatedComponentValue).toBeCloseTo(1.0f, 3)
                    expect(completed).toBe(true)
                    expect(timerFired).toBe(true)
                    expect(animHandle.isRunning).toBe(false)
                    expect(compHandle.isRunning).toBe(false)
                    useRealTimers()
                    appCtrl.destroy()
                }
            }
            expect(report.allPassed).toBe(true)
        } finally {
            Animator.cancelAllAnimations()
            GenericUI.activeFactory = prevFactory
        }
    }

    it("handles StyledComponent interactive states, proximal relative/absolute transform, z-index, and pointer-events pass-through") {
        val interactiveComputedStyle = ComputedStyle(
            hoverStyle = ComputedStyle(backgroundColor = RgbaColor(40, 120, 200, 255)),
            activeStyle = ComputedStyle(backgroundColor = RgbaColor(200, 30, 50, 255)),
            disabledStyle = ComputedStyle(
                backgroundColor = RgbaColor(100, 100, 100, 255),
                opacity = 0.4f
            )
        )
        val sc = StyledComponent().apply {
            style.width = CssLength.px(100)
            style.height = CssLength.px(40)
            style.backgroundColor = RgbaColor(20, 40, 60, 255)
            style.focusRingColor = RgbaColor(250, 204, 21, 255)
            style.focusRingWidth = CssLength.px(2f)
            applyComputedStyle(interactiveComputedStyle)
        }
        fun renderSingle(node: StyledComponent): ByteArray {
            val app = Application(initialContent = VStack().apply { addChild(node) }, title = "SC States")
            node.applyComputedStyle(interactiveComputedStyle)
            return JestElectricComponentSnapshotRenderer.renderApplication(app, width = 320, height = 240).bytes
        }

        val baseBytes = renderSingle(sc)
        sc.isHovered = true
        val hoverBytes = renderSingle(sc)
        expect(baseBytes).not.toEqual(hoverBytes)

        sc.isActivePressed = true
        val activeBytes = renderSingle(sc)
        expect(hoverBytes).not.toEqual(activeBytes)

        sc.isActivePressed = false
        sc.isHovered = false
        sc.isFocused = true
        val focusBytes = renderSingle(sc)
        expect(baseBytes).not.toEqual(focusBytes)

        sc.isFocused = false
        sc.isEnabled = false
        val disabledBytes = renderSingle(sc)
        expect(baseBytes).not.toEqual(disabledBytes)

        var bottomClicked = 0
        var overlayClicked = 0
        val underlyingBtn = StyledButton("Under").apply {
            style.position = CssPosition.ABSOLUTE
            style.top = CssLength.px(20f)
            style.left = CssLength.px(30f)
            style.width = CssLength.px(120f)
            style.height = CssLength.px(40f)
            style.zIndex = 5
            style.backgroundColor = RgbaColor(10, 140, 70, 255)
            onClick = { bottomClicked++ }
        }
        val passThroughOverlay = StyledComponent().apply {
            style.position = CssPosition.ABSOLUTE
            style.top = CssLength.px(20f)
            style.left = CssLength.px(30f)
            style.width = CssLength.px(120f)
            style.height = CssLength.px(40f)
            style.zIndex = 25
            bootstrap.pointerEvents = BootstrapPointerEvents.NONE
            style.backgroundColor = RgbaColor(220, 50, 50, 180)
            onClick = { overlayClicked++ }
        }
        val shiftedBadge = StyledComponent().apply {
            style.position = CssPosition.ABSOLUTE
            style.top = CssLength.px(40f)
            style.left = CssLength.percent(50f)
            style.width = CssLength.px(100f)
            style.height = CssLength.px(30f)
            style.zIndex = 30
            style.transform = CssTransform(
                listOf(
                    CssTransformOp.Translate(
                        x = CssLength.percent(-50f),
                        y = CssLength.px(-10f)
                    )
                )
            )
            style.backgroundColor = RgbaColor(50, 90, 220, 255)
        }
        val staticMid = Container().apply {
            addChild(passThroughOverlay)
            addChild(underlyingBtn)
            addChild(shiftedBadge)
        }
        val relAncestor = StyledContainer().apply {
            style.position = CssPosition.RELATIVE
            style.width = CssLength.px(300)
            style.height = CssLength.px(200)
            addChild(staticMid)
        }
        val sceneApp = Application(initialContent = VStack().apply { addChild(relAncestor) }, title = "Layout Scene")
        val scene = JestElectricComponentSnapshotRenderer.renderApplicationScene(sceneApp, width = 500, height = 400)

        val relNode = scene.nodes.first { it.component === relAncestor }
        val badgeNode = scene.nodes.first { it.component === shiftedBadge }
        val underNode = scene.nodes.first { it.component === underlyingBtn }
        val overlayNode = scene.nodes.first { it.component === passThroughOverlay }

        expect(badgeNode.x).toBe(relNode.x + 100)
        expect(badgeNode.y).toBe(relNode.y + 30)
        expect(underNode.x).toBe(relNode.x + 30)
        expect(underNode.y).toBe(relNode.y + 20)
        expect(overlayNode.paintOrder).toBeGreaterThan(underNode.paintOrder)

        val runner = DefaultJestElectricRunnerNativeImpl()
        expect(runner.performNativeClick(passThroughOverlay)).toBe(false)
        expect(overlayClicked).toBe(0)

        val hit = runner.performNativeClickAt(sceneApp, underNode.x + 20, underNode.y + 15, width = 500, height = 400)
        expect(hit).toBe(underlyingBtn)
        expect(bottomClicked).toBe(1)
        expect(overlayClicked).toBe(0)

        val winAbs = StyledComponent().apply {
            style.position = CssPosition.ABSOLUTE
            style.top = CssLength.px(12f)
            style.left = CssLength.percent(50f)
            style.width = CssLength.px(80f)
            style.height = CssLength.px(24f)
            style.transform = CssTransform.translate(CssLength.percent(-50f))
            style.backgroundColor = RgbaColor(200, 150, 20, 255)
        }
        val winApp = Application(initialContent = Container().apply { addChild(winAbs) }, title = "Window Absolute")
        val winScene = JestElectricComponentSnapshotRenderer.renderApplicationScene(winApp, width = 400, height = 300)
        val winNode = winScene.nodes.first { it.component === winAbs }
        expect(winNode.x).toBe(160)
    }
}
