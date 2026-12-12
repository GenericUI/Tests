package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.component.action.SplitDropdownButton
import com.nexustools.genericui.component.action.Toolbar
import com.nexustools.genericui.component.content.Avatar
import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.component.content.Table
import com.nexustools.genericui.component.content.TableCell
import com.nexustools.genericui.component.content.TableColumn
import com.nexustools.genericui.component.content.TableRow
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.ColorSwatchBox
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.dock.ToolPalette
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.feedback.ProgressBar
import com.nexustools.genericui.component.feedback.Spinner
import com.nexustools.genericui.component.feedback.Toast
import com.nexustools.genericui.component.feedback.ToastContainer
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.ComboBox
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.RadioGroup
import com.nexustools.genericui.component.form.RangeSlider
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.SelectOption
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.lazy.LazyColumn
import com.nexustools.genericui.component.lazy.LazyGrid
import com.nexustools.genericui.component.lazy.LazyGridTree
import com.nexustools.genericui.component.lazy.LazyGridTreeCell
import com.nexustools.genericui.component.lazy.LazyGridTreeColumn
import com.nexustools.genericui.component.lazy.LazyGridTreeNode
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.lazy.LazyRow
import com.nexustools.genericui.component.lazy.TreeNode
import com.nexustools.genericui.component.lazy.TreeView
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Breadcrumb
import com.nexustools.genericui.component.navigation.BreadcrumbItem
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.navigation.Pagination
import com.nexustools.genericui.component.navigation.SideNav
import com.nexustools.genericui.component.navigation.Stepper
import com.nexustools.genericui.component.overlay.Drawer
import com.nexustools.genericui.component.overlay.Popover
import com.nexustools.genericui.component.overlay.Tooltip
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.MdiContainer
import com.nexustools.genericui.component.shell.MdiWindow
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.SplitPane
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.system.StatusBar
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Blockquote
import com.nexustools.genericui.component.typography.CodeBlock
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.component.typography.MarkdownView
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.BootstrapFontSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.bootstrap.TextOverflow
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssGenericFontFamily
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.css.CssWhiteSpace
import com.nexustools.genericui.enums.css.CssWordBreak
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.Placement
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssFontFamily
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.test.jestelectric.render.JestElectricDataDisplayRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricNavigationRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricRenderContext
import com.nexustools.genericui.test.jestelectric.render.JestElectricSliderProgressRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricTextRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricToggleSelectionRenderUtil
import com.nexustools.genericui.test.jestelectric.render.JestElectricWorkspaceWindowRenderUtil
import com.nexustools.genericui.window.TitleBar
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun createTestRenderContext(
    width: Int = 640,
    height: Int = 480,
    isDark: Boolean = true,
    backendTarget: String = "windows"
): Pair<JestElectricRenderContext, MutableList<AbstractComponent>> {
    val buffer = ImageBuffer(width, height, PixelFormat.RGBA_8888)
    val drawnChildren = mutableListOf<AbstractComponent>()
    val ctx = JestElectricRenderContext(
        buffer = buffer,
        isDark = isDark,
        themeConfig = ThemeConfig(),
        backendTarget = backendTarget,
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
        accent = RgbaColor(59, 130, 246),
        renderChild = { _, _, _, _, _, child, _ ->
            drawnChildren.add(child)
        }
    )
    return ctx to drawnChildren
}

@JestSuite
val jestElectricRenderUtilsAndScopeSuite: JestSuiteNode = jestSuite("JestElectricRenderUtilsAndScopeTest") {

    it("rendersAllWorkspaceWindowComponentsAndModalOverlay") {
        val (ctx, drawn) = createTestRenderContext(800, 600, isDark = true)
        val nonTarget = Button("Skip")
        expect(JestElectricWorkspaceWindowRenderUtil.canRender(nonTarget)).toBe(false)
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 100, 40, nonTarget, 0)).toBe(false)
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 0, 40, ScrollView(), 0)).toBe(true)

        // DockWorkspaceFragment & DockWorkspace with all areas + toolPalette + centralDocumentTabs
        val wsFrag = DockWorkspaceFragment().apply {
            dockWorkspace.setToolPalette(
                ToolPalette(columns = 2).apply {
                    addTool(ToolPaletteItem(id = "brush", name = "Brush", iconSvgOrPath = "brush.svg"))
                    addTool(ToolPaletteItem(id = "pen", name = "Pen", iconSvgOrPath = "pen.svg"))
                    activeToolId = "brush"
                }
            )
            dockWorkspace.addDockPanel(DockPanel(panelId = "top-p", title = "Top").apply { addChild(Text("T")) }, DockPosition.TOP)
            dockWorkspace.addDockPanel(DockPanel(panelId = "left-p", title = "Layers").apply { isCollapsed = true }, DockPosition.LEFT)
            dockWorkspace.addDockPanel(DockPanel(panelId = "right-p", title = "Props").apply { addChild(Text("P")) }, DockPosition.RIGHT)
            dockWorkspace.addDockPanel(DockPanel(panelId = "bot-p", title = "Console").apply { addChild(Text("C")) }, DockPosition.BOTTOM)
            dockWorkspace.centralDocumentTabs.addTab(Tab("Doc 1"), Text("Body"))
        }
        expect(JestElectricWorkspaceWindowRenderUtil.canRender(wsFrag)).toBe(true)
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 780, 560, wsFrag, 0)).toBe(true)

        // DockWorkspace with backgroundComponent fallback & centerArea fallback
        val bgWorkspace = DockWorkspace().apply {
            setBackgroundComponent(Text("3D Viewport"))
        }
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 400, 300, bgWorkspace, 0)).toBe(true)
        val centerPanelWs = DockWorkspace().apply {
            addDockPanel(DockPanel(panelId = "center-p", title = "Center"), DockPosition.CENTER)
        }
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 400, 300, centerPanelWs, 0)).toBe(true)

        // ColorSwatchBox
        val swatchBox = ColorSwatchBox(RgbaColor.RED, RgbaColor.BLUE).apply {
            setPaletteSwatches(listOf(RgbaColor.GREEN))
        }
        expect(JestElectricWorkspaceWindowRenderUtil.canRender(swatchBox)).toBe(true)
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 10, 10, 200, 40, swatchBox, 0)).toBe(true)

        // MdiContainer & MdiWindow (dark & light)
        val mdi = MdiContainer(showWindowToolbar = true, showTaskbar = true).apply {
            val w1 = MdiWindow(windowId = "w1", title = "Doc A", initialBounds = Rect(10, 10, 220, 140)).apply {
                bodyContainer.addChild(Text("A"))
            }
            val w2 = MdiWindow(windowId = "w2", title = "Doc B", initialBounds = Rect(50, 40, 220, 140))
            addWindow(w1)
            addWindow(w2)
        }
        expect(JestElectricWorkspaceWindowRenderUtil.canRender(mdi)).toBe(true)
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 600, 400, mdi, 0)).toBe(true)
        val (lightCtx, _) = createTestRenderContext(600, 400, isDark = false)
        expect(JestElectricWorkspaceWindowRenderUtil.render(lightCtx, 0, 0, 600, 400, mdi, 0)).toBe(true)

        // SplitPane horizontal & vertical
        val hSplit = SplitPane(orientation = Orientation.HORIZONTAL).apply {
            setPanes(Text("Left"), Text("Right"))
        }
        val vSplit = SplitPane(orientation = Orientation.VERTICAL).apply {
            setPanes(Text("Top"), Text("Bottom"))
        }
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 400, 200, hSplit, 0)).toBe(true)
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 400, 200, vSplit, 0)).toBe(true)

        // ScrollView, DialogWindow + modal overlay, Toast, ToastContainer, bookcontainer fallback
        val scroll = ScrollView().apply { addChild(Text("Row 1")) }
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 240, 160, scroll, 0)).toBe(true)

        val dlg = DialogWindow(title = "Preferences").apply {
            setContent(Container().apply { addChild(Text("Options")) })
        }
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 20, 20, 320, 200, dlg, 0)).toBe(true)
        JestElectricWorkspaceWindowRenderUtil.renderModalDialogOverlay(ctx, 800, 600, 36, dlg)

        val toastBox = ToastContainer().apply {
            showToast(Toast(title = "Saved", message = "Project OK", type = BootstrapType.SUCCESS))
            showToast(Toast(title = "", message = "Notice only", type = BootstrapType.INFO))
        }
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 10, 10, 260, 80, toastBox, 0)).toBe(true)
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 10, 10, 260, 36, Toast(title = "TitleOnly", message = ""), 0)).toBe(true)

        val book = Container("book").apply {
            htmlTag = "genericui:bookcontainer"
            addChild(Text("Page 1"))
        }
        expect(JestElectricWorkspaceWindowRenderUtil.canRender(book)).toBe(true)
        expect(JestElectricWorkspaceWindowRenderUtil.render(ctx, 0, 0, 300, 200, book, 0)).toBe(true)
        expect(drawn.isNotEmpty()).toBe(true)
    }

    it("rendersAllNavigationChromeAndTitleBarComponents") {
        val (ctx, drawn) = createTestRenderContext(800, 500)
        expect(JestElectricNavigationRenderUtil.canRender(Button("No"))).toBe(false)
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 100, 40, Button("No"), 0)).toBe(false)
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 0, 40, StatusBar(), 0)).toBe(true)

        val tabbedFrag = TabbedFragment().apply { addChild(Text("TabBody")) }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 300, 200, tabbedFrag, 0)).toBe(true)

        val tabContainer = TabContainer().apply {
            addTab(Tab("First"), Text("Content 1"))
            addTab(Tab("Second"), Text("Content 2"))
            selectedIndex = 1
        }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 400, 200, tabContainer, 0)).toBe(true)
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 100, 28, Tab("Single").apply { isSelected = true }, 0)).toBe(true)
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 100, 28, Tab("Inactive").apply { isSelected = false }, 0)).toBe(true)

        val menuBar = MenuBar().apply {
            addChild(Menu("&File").apply { addChild(MenuItem("New")) })
            addChild(Menu("&Edit"))
        }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 500, 32, menuBar, 0)).toBe(true)

        val navBar = Navbar(brandTitle = "GenericUI").apply {
            addChild(Button("Home"))
        }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 500, 44, navBar, 0)).toBe(true)
        navBar.showBrand = false
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 500, 44, navBar, 0)).toBe(true)

        val toolbar = Toolbar().apply {
            bootstrap.flexWrap = FlexWrap.WRAP
            addChild(Button("Run"))
        }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 400, 40, toolbar, 0)).toBe(true)

        val breadcrumb = Breadcrumb().setItems(
            listOf(
                BreadcrumbItem("root", "Root"),
                BreadcrumbItem("sub", "Sub"),
                BreadcrumbItem("leaf", "Leaf", isActive = true)
            )
        )
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 300, 28, breadcrumb, 0)).toBe(true)

        val pagination = Pagination(currentPage = 2, totalPages = 4)
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 300, 32, pagination, 0)).toBe(true)

        val stepper = Stepper(steps = listOf("Setup", "Build", "Verify"), activeStepIndex = 1)
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 360, 40, stepper, 0)).toBe(true)

        val bottomNav = BottomNavigationBar().apply {
            addItem("home", "Home")
            addItem("search", "Search")
            selectedItemId = "home"
        }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 360, 48, bottomNav, 0)).toBe(true)
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 360, 48, BottomNavigationBar(), 0)).toBe(true)

        val sideNav = SideNav().apply { addChild(Button("Dashboard")) }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 200, 300, sideNav, 0)).toBe(true)

        val closedDrawer = Drawer(placement = Placement.START, isOpen = false).apply { isVisible = false }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 400, 300, closedDrawer, 0)).toBe(true)
        val endDrawer = Drawer(placement = Placement.END, isOpen = true).apply { addChild(Text("Drawer")) }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 400, 300, endDrawer, 0)).toBe(true)

        val statusBar = StatusBar().apply { addChild(Text("Ready")) }
        expect(JestElectricNavigationRenderUtil.render(ctx, 0, 0, 600, 24, statusBar, 0)).toBe(true)

        // renderWindowTitleBar with embedded MenuBar and leading/center/trailing components
        val win = Window(title = "Studio").apply { setMenuBar(menuBar) }
        val frag = Fragment().apply { setMenuBar(menuBar) }
        val tb = TitleBar(showWindowTitle = true, embedMenuBar = true).apply {
            addLeading(Button("Back"))
            addCenter(Text("CenterTitle"))
            addTrailing(Button("Settings"))
        }
        JestElectricNavigationRenderUtil.renderWindowTitleBar(ctx, 0, 0, 800, 36, win, frag, tb)
        expect(drawn.isNotEmpty()).toBe(true)
    }

    it("rendersAllTypographyVariantsMarkdownAndTextResolutionHelpers") {
        val (ctx, _) = createTestRenderContext(500, 400, backendTarget = "web")
        expect(JestElectricTextRenderUtil.canRender(Button("No"))).toBe(false)
        expect(JestElectricTextRenderUtil.render(ctx, 0, 0, 100, 30, Button("No"))).toBe(false)
        expect(JestElectricTextRenderUtil.render(ctx, 0, 0, 0, 30, Text("Zero"))).toBe(true)

        val badge = Badge("New", type = BootstrapType.SUCCESS).apply {
            style.backgroundColor = RgbaColor(16, 185, 129)
            style.textDecoration = CssTextDecoration.UNDERLINE
        }
        expect(JestElectricTextRenderUtil.render(ctx, 10, 10, 120, 26, badge)).toBe(true)

        val heading = Heading("title words", level = 1).apply {
            bootstrap.fontSize = BootstrapFontSize.FS_1
            style.textTransform = TextTransform.CAPITALIZE
            style.textAlign = TextAlignment.CENTER
            style.textDecoration = CssTextDecoration.OVERLINE
        }
        expect(JestElectricTextRenderUtil.render(ctx, 10, 40, 280, 36, heading)).toBe(true)

        val blockquote = Blockquote("Quoted text across lines", footerCitation = "Author").apply {
            bootstrap.textColorType = BootstrapType.INFO
        }
        expect(JestElectricTextRenderUtil.render(ctx, 10, 80, 260, 48, blockquote)).toBe(true)

        val codeBlock = CodeBlock("val x = 1\nval y = 2")
        expect(JestElectricTextRenderUtil.render(ctx, 10, 130, 260, 50, codeBlock)).toBe(true)

        val md = MarkdownView(
            """
            # Heading 1
            ## Heading 2
            > Quote line
            - Bullet item
            * Star item

            ```
            fun demo() = 42
            ```
            Plain **bold** `code` paragraph
            """.trimIndent()
        )
        expect(JestElectricTextRenderUtil.render(ctx, 10, 190, 460, 180, md)).toBe(true)

        val wrappedText = Text("A very long wrapped label that exceeds narrow width").apply {
            style.fontFamily = CssFontFamily(genericFamily = CssGenericFontFamily.MONOSPACE)
            style.fontWeight = FontWeight.BOLD
            style.fontStyle = CssFontStyle.ITALIC
            style.lineHeight = CssLength.px(18f)
            style.letterSpacing = CssLength.px(1f)
            style.textOverflow = TextOverflow.WRAP
        }
        expect(JestElectricTextRenderUtil.render(ctx, 10, 10, 90, 60, wrappedText)).toBe(true)

        val singleLineEllipsis = Label("EndAligned").apply {
            style.textAlign = TextAlignment.END
            style.textDecoration = CssTextDecoration.LINE_THROUGH
            style.whiteSpace = CssWhiteSpace.NOWRAP
            style.wordBreak = CssWordBreak.KEEP_ALL
            isEnabled = false
        }
        expect(JestElectricTextRenderUtil.render(ctx, 10, 10, 140, 24, singleLineEllipsis)).toBe(true)

        // Direct helper assertions
        expect(JestElectricTextRenderUtil.resolveTextColor(ctx, singleLineEllipsis, RgbaColor.WHITE)).toEqual(ctx.textMuted)
        expect(JestElectricTextRenderUtil.resolveScale(heading, 1)).toEqual(2)
        expect(JestElectricTextRenderUtil.resolveBold(wrappedText, false)).toBe(true)
        expect(JestElectricTextRenderUtil.resolveItalic(wrappedText)).toBe(true)
        expect(JestElectricTextRenderUtil.resolveLetterSpacingPx(wrappedText)).toEqual(2)
        expect(JestElectricTextRenderUtil.applyTextTransform("hello world", heading)).toEqual("Hello World")
        expect(JestElectricTextRenderUtil.isNoWrap(singleLineEllipsis)).toBe(true)
        expect(JestElectricTextRenderUtil.shouldEllipsize(wrappedText)).toBe(false)
        expect(JestElectricTextRenderUtil.shouldEllipsize(singleLineEllipsis)).toBe(true)
    }

    it("rendersDataDisplayToggleSelectionAndSliderProgressControls") {
        val (ctx, drawn) = createTestRenderContext(600, 450, backendTarget = "web")

        // 1. DataDisplayRenderUtil
        expect(JestElectricDataDisplayRenderUtil.canRender(Button("No"))).toBe(false)
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 100, 40, Button("No"), 0)).toBe(false)
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 0, 40, Table(), 0)).toBe(true)

        val table = Table().apply {
            isStriped = true
            setColumns(listOf(TableColumn("a", "Col A", widthPx = 120), TableColumn("b", "Col B", widthPx = 180)))
            setRows(
                listOf(
                    TableRow("r1", listOf(TableCell("1"), TableCell("2"))),
                    TableRow("r2", listOf(TableCell("3"), TableCell("4")))
                )
            )
        }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 320, 120, table, 0)).toBe(true)

        val gridTree = LazyGridTree<String>(
            treeColumns = listOf(
                LazyGridTreeColumn("key", "Key", widthWeight = 1f, isTreeColumn = true),
                LazyGridTreeColumn("val", "Value", widthWeight = 1f, isTreeColumn = false)
            )
        ).apply {
            val rootNode = LazyGridTreeNode<String>(
                id = "root",
                keyText = "Root",
                isBranch = true,
                isExpanded = true,
                cells = mutableListOf(
                    LazyGridTreeCell.ofText("Root"),
                    LazyGridTreeCell.ofComponent(Button("Edit"))
                )
            )
            rootNode.children.add(
                LazyGridTreeNode(
                    id = "child",
                    keyText = "Child",
                    isExpanded = false,
                    cells = mutableListOf(LazyGridTreeCell.ofText("Child"), LazyGridTreeCell.ofText("42"))
                )
            )
            setRootNodes(listOf(rootNode))
        }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 400, 160, gridTree, 0)).toBe(true)

        val lazyList = LazyColumn().apply {
            setItems(3, onLoadItem = { idx -> Text("Item $idx") })
        }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 260, 120, lazyList, 0)).toBe(true)
        val lazyRow = LazyRow().apply {
            setItems(2, onLoadItem = { idx -> Button("Btn $idx") })
        }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 300, 60, lazyRow, 0)).toBe(true)
        val lazyGrid = LazyGrid(columns = 2).apply {
            setAttribute("data-min-column-width-px", "100")
            setItems(4, onLoadItem = { idx -> Text("Cell $idx") })
        }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 300, 160, lazyGrid, 0)).toBe(true)

        val treeView = TreeView<String>().apply {
            val branch = TreeNode<String>(
                id = "b1",
                label = "Folder",
                isExpanded = true,
                children = mutableListOf(TreeNode("leaf1", "File.kt"))
            )
            setRootNodes(listOf(branch, TreeNode("b2", "Closed")))
            selectedNodeId = "b1"
        }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 240, 120, treeView, 0)).toBe(true)

        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 40, 40, Avatar(initialsFallback = "JS"), 0)).toBe(true)
        val imgWithBuf = ImageView().apply { setImageBuffer(ImageBuffer(4, 4, PixelFormat.RGBA_8888)) }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 40, 40, imgWithBuf, 0)).toBe(true)
        val imgFallback = ImageView(sourceUrl = "missing.png").apply { fallbackText = "NoImg" }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 80, 40, imgFallback, 0)).toBe(true)
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 120, 28, Tooltip("Tip"), 0)).toBe(true)
        val popover = Popover(title = "Info").apply { addChild(Text("Details")) }
        expect(JestElectricDataDisplayRenderUtil.render(ctx, 0, 0, 200, 100, popover, 0)).toBe(true)

        // 2. ToggleSelectionRenderUtil
        expect(JestElectricToggleSelectionRenderUtil.canRender(SplitDropdownButton("Split"))).toBe(false)
        expect(JestElectricToggleSelectionRenderUtil.render(ctx, 0, 0, 100, 30, SplitDropdownButton("Split"))).toBe(false)
        expect(JestElectricToggleSelectionRenderUtil.render(ctx, 0, 0, 0, 30, CheckBox("C"))).toBe(true)

        val cb = CheckBox("Agree", checked = true)
        val sw = Switch("Dark", checked = true)
        val rg = RadioGroup().apply {
            addChild(RadioButton("opt1", "One", checked = true))
            addChild(RadioButton("opt2", "Two", checked = false))
        }
        val sel = Select(options = listOf(SelectOption("a", "Alpha")), selectedValue = "a")
        val combo = ComboBox(options = listOf(SelectOption("b", "Beta")), selectedValue = "b")
        val dd = DropdownButton("Menu").apply { bootstrap.type = BootstrapType.PRIMARY }
        for (c in listOf(cb, sw, rg, sel, combo, dd)) {
            expect(JestElectricToggleSelectionRenderUtil.canRender(c)).toBe(true)
            expect(JestElectricToggleSelectionRenderUtil.render(ctx, 10, 10, 160, 32, c)).toBe(true)
        }

        // 3. SliderProgressRenderUtil
        expect(JestElectricSliderProgressRenderUtil.canRender(Button("No"))).toBe(false)
        expect(JestElectricSliderProgressRenderUtil.render(ctx, 0, 0, 100, 30, Button("No"))).toBe(false)
        expect(JestElectricSliderProgressRenderUtil.render(ctx, 0, 0, 0, 30, Slider())).toBe(true)

        val styledSlider = StyledSlider(0.0, 100.0, 50.0).apply { bootstrap.type = BootstrapType.SUCCESS }
        val slider = Slider(value = 30.0, min = 0.0, max = 100.0)
        val rangeSlider = RangeSlider(minValue = 20.0, maxValue = 75.0, min = 0.0, max = 100.0)
        val progress = ProgressBar(progress = 80f) // > 1f normalization branch
        val indeterminateProgress = ProgressBar(progress = 0.2f).apply { isIndeterminate = true }
        val spinner = Spinner(label = "Working...")
        for (c in listOf(styledSlider, slider, rangeSlider, progress, indeterminateProgress, spinner)) {
            expect(JestElectricSliderProgressRenderUtil.canRender(c)).toBe(true)
            expect(JestElectricSliderProgressRenderUtil.render(ctx, 10, 10, 200, 28, c)).toBe(true)
        }
        expect(drawn.isNotEmpty()).toBe(true)
    }

    it("exercisesJestTestScopeTimersLaunchersExpectationsAndCleanup", timeoutMs = 30_000L) {
        Animator.cancelAllAnimations()
        val prevFactory = GenericUI.activeFactory
        GenericUI.activeFactory = null
        try {
            val report = JestElectricRunner.runSuiteAsync(
                suiteName = "JestTestScope Full Surface",
                visualOnWindows = false,
                perTestTimeoutMs = 15_000L,
                runnerImpl = DefaultJestElectricRunnerNativeImpl()
            ) {
                it("drives fake timers, async timer helpers, assertions, components, and screenshots") {
                    expectAssertions(8)
                    expectHasAssertions()
                    expect(testName.isNotEmpty()).toBe(true)
                    expect(fullName.contains("JestTestScope Full Surface")).toBe(true)
                    expect { throw IllegalStateException("thunk") }.toThrow("thunk")

                    var timeoutTicks = 0
                    var intervalTicks = 0
                    useFakeTimers(nowMs = 5_000L)
                    try {
                        fakeTimers.setTimeout(50L) { timeoutTicks++ }
                        fakeTimers.setTimeout(150L) { timeoutTicks++ }
                        val intervalHandle = fakeTimers.setInterval(40L) { intervalTicks++ }

                        advanceTimersToNextTimerAsync(1)
                        expect(timeoutTicks + intervalTicks).toBeGreaterThanOrEqual(1)

                        runOnlyPendingTimersAsync()
                        expect(timeoutTicks).toEqual(2)
                        intervalHandle.cancel()

                        fakeTimers.setTimeout(25L) { timeoutTicks++ }
                        advanceTimersByTimeAsync(30L)
                        expect(timeoutTicks).toEqual(3)

                        fakeTimers.setTimeout(10L) { timeoutTicks++ }
                        runAllTimersAsync()
                        expect(timeoutTicks).toEqual(4)
                    } finally {
                        useRealTimers()
                    }

                    val fragCtrl = launchFragment {
                        object : Fragment() {
                            override fun onCreate(savedState: FragmentBundle?) {
                                addChild(Text("FragText").apply { id = "scope-frag-text" })
                            }
                        }
                    }
                    expectComponent(fragCtrl.findById("scope-frag-text").component).toBeVisible()
                    pumpMainLooper(16L)

                    val appCtrl = launchApp(visualOnWindows = false) {
                        Application(
                            initialContent = VStack().apply {
                                addChild(Button("Ok").apply { id = "scope-ok-btn" })
                            },
                            title = "Scope App"
                        )
                    }
                    expectNode(appCtrl.findById("scope-ok-btn")).toBeEnabled()
                    val png = captureScreenshotPng(width = 160, height = 120)
                    if (png != null) {
                        expect(png.size).toBeGreaterThan(8)
                    } else {
                        expect(captureScreenshot(width = 160, height = 120)).toBeNull()
                    }
                }
            }
            expect(report.allPassed).toBe(true)
        } finally {
            Animator.cancelAllAnimations()
            GenericUI.activeFactory = prevFactory
        }
    }
}
