package com.nexustools.genericui.tests

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.enums.bootstrap.BootstrapPointerEvents
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.PopupMouseCaptureManager
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode

/**
 * Cross-platform `JestElectricRunner` suite consolidating shared component-level DOM-style
 * event bubbling (`pointerdown`, `pointermove`, `pointerup`, `click`, `dblclick`, `contextmenu`,
 * `wheel`, `keydown`, `keyup`), coordinate localization, `stopPropagation()`, non-bubbling
 * hover/focus lifecycle events, and `PopupMouseCaptureManager` single-interception across all backends.
 */
@JestSuite
val eventBubblingCrossPlatformSuite: JestSuiteNode = JestElectricRunner.suite(
    suiteName = "EventBubblingCrossPlatformTest",
    visualOnWindows = false
) {
    it("bubblesAllNineEventsFromButtonToRootAndLocalizesCoordinates") {
        val child = Button("Action").apply {
            id = "bubble-child-btn"
            style.width = CssLength.px(120)
            style.height = CssLength.px(40)
        }
        val parent = Container().apply {
            id = "bubble-parent-container"
            style.width = CssLength.px(300)
            style.height = CssLength.px(200)
            style.padding = CssEdgeLengths.all(CssLength.px(16))
            style.margin = CssEdgeLengths.all(CssLength.px(10))
            addChild(child)
        }
        val root = Container().apply {
            id = "bubble-root-container"
            style.width = CssLength.px(480)
            style.height = CssLength.px(320)
            style.padding = CssEdgeLengths.all(CssLength.px(24))
            addChild(parent)
        }

        val appCtrl = launchApp(visualOnWindows = false) {
            Application(initialContent = root, title = "Event Bubbling CrossPlatform")
        }

        val scene = JestElectricComponentSnapshotRenderer.renderApplicationScene(appCtrl.app, width = 480, height = 320)
        val rootLayout = scene.nodes.first { it.component === root }
        val parentLayout = scene.nodes.first { it.component === parent }
        val childLayout = scene.nodes.first { it.component === child }

        val dxChildToParent = (childLayout.x - parentLayout.x).toFloat()
        val dyChildToParent = (childLayout.y - parentLayout.y).toFloat()
        val dxParentToRoot = (parentLayout.x - rootLayout.x).toFloat()
        val dyParentToRoot = (parentLayout.y - rootLayout.y).toFloat()
        expect(dxChildToParent > 0f && dyChildToParent > 0f).toBe(true)
        expect(dxParentToRoot > 0f && dyParentToRoot > 0f).toBe(true)

        val downLog = mutableListOf<Triple<String, Float, Float>>()
        val downScreen = mutableListOf<Pair<Float, Float>>()
        val moveLog = mutableListOf<Triple<String, Float, Float>>()
        val upLog = mutableListOf<Triple<String, Float, Float>>()
        val clickLog = mutableListOf<String>()
        val dblClickLog = mutableListOf<String>()
        val ctxLog = mutableListOf<Triple<String, Float, Float>>()
        val ctxScreen = mutableListOf<Pair<Float, Float>>()
        val wheelLog = mutableListOf<Triple<String, Float, Float>>()
        val keyDownLog = mutableListOf<String>()
        val keyUpLog = mutableListOf<String>()

        fun wire(name: String, comp: AbstractComponent) {
            comp.onPointerDown = { ev ->
                downLog.add(Triple(name, ev.x, ev.y))
                downScreen.add(ev.screenX to ev.screenY)
            }
            comp.onPointerMove = { ev -> moveLog.add(Triple(name, ev.x, ev.y)) }
            comp.onPointerUp = { ev -> upLog.add(Triple(name, ev.x, ev.y)) }
            comp.onClick = { clickLog.add(name) }
            comp.onDoubleClick = { dblClickLog.add(name) }
            comp.onContextMenu = { ev ->
                ctxLog.add(Triple(name, ev.x, ev.y))
                ctxScreen.add(ev.screenX to ev.screenY)
            }
            comp.onWheel = { ev -> wheelLog.add(Triple(name, ev.x, ev.y)) }
            comp.onKeyDown = { keyDownLog.add(name) }
            comp.onKeyUp = { keyUpLog.add(name) }
        }

        wire("child", child)
        wire("parent", parent)
        wire("root", root)

        val expectedXChild = 10f
        val expectedYChild = 8f
        val expectedXParent = expectedXChild + dxChildToParent
        val expectedYParent = expectedYChild + dyChildToParent
        val expectedXRoot = expectedXParent + dxParentToRoot
        val expectedYRoot = expectedYParent + dyParentToRoot

        val downEv = PointerEvent(x = expectedXChild, y = expectedYChild, screenX = 512f, screenY = 384f, button = 0)
        expect(dispatchPointerDown(child, downEv, appCtrl.app, viewportW = 480, viewportH = 320)).toBe(false)
        expect(downLog).toEqual(
            listOf(
                Triple("child", expectedXChild, expectedYChild),
                Triple("parent", expectedXParent, expectedYParent),
                Triple("root", expectedXRoot, expectedYRoot)
            )
        )
        expect(downScreen).toEqual(listOf(512f to 384f, 512f to 384f, 512f to 384f))

        val moveEv = PointerEvent(x = expectedXChild + 2f, y = expectedYChild + 3f, screenX = 514f, screenY = 387f)
        expect(dispatchPointerMove(child, moveEv, appCtrl.app, viewportW = 480, viewportH = 320)).toBe(false)
        expect(moveLog).toEqual(
            listOf(
                Triple("child", expectedXChild + 2f, expectedYChild + 3f),
                Triple("parent", expectedXParent + 2f, expectedYParent + 3f),
                Triple("root", expectedXRoot + 2f, expectedYRoot + 3f)
            )
        )

        val upEv = PointerEvent(x = expectedXChild + 1f, y = expectedYChild + 1f, screenX = 513f, screenY = 385f)
        expect(dispatchPointerUp(child, upEv, appCtrl.app, viewportW = 480, viewportH = 320)).toBe(false)
        expect(upLog).toEqual(
            listOf(
                Triple("child", expectedXChild + 1f, expectedYChild + 1f),
                Triple("parent", expectedXParent + 1f, expectedYParent + 1f),
                Triple("root", expectedXRoot + 1f, expectedYRoot + 1f)
            )
        )

        expect(dispatchBubblingClick(child, appCtrl.app, viewportW = 480, viewportH = 320)).toBe(true)
        expect(clickLog).toEqual(listOf("child", "parent", "root"))

        expect(dispatchDoubleClick(child, appCtrl.app, viewportW = 480, viewportH = 320)).toBe(true)
        expect(dblClickLog).toEqual(listOf("child", "parent", "root"))

        val ctxEv = PointerEvent(x = expectedXChild, y = expectedYChild, screenX = 600f, screenY = 420f, button = 2)
        expect(dispatchContextMenu(child, ctxEv, appCtrl.app, viewportW = 480, viewportH = 320)).toBe(false)
        expect(ctxLog).toEqual(
            listOf(
                Triple("child", expectedXChild, expectedYChild),
                Triple("parent", expectedXParent, expectedYParent),
                Triple("root", expectedXRoot, expectedYRoot)
            )
        )
        expect(ctxScreen).toEqual(listOf(600f to 420f, 600f to 420f, 600f to 420f))

        val wheelEv = WheelEvent(x = expectedXChild, y = expectedYChild, deltaX = 0f, deltaY = -24f)
        expect(dispatchWheel(child, wheelEv, appCtrl.app, viewportW = 480, viewportH = 320)).toBe(false)
        expect(wheelLog).toEqual(
            listOf(
                Triple("child", expectedXChild, expectedYChild),
                Triple("parent", expectedXParent, expectedYParent),
                Triple("root", expectedXRoot, expectedYRoot)
            )
        )

        expect(dispatchKeyDown(child, KeyEvent(key = "a", code = "KeyA", keyCode = 65))).toBe(false)
        expect(keyDownLog).toEqual(listOf("child", "parent", "root"))

        expect(dispatchKeyUp(child, KeyEvent(key = "a", code = "KeyA", keyCode = 65))).toBe(false)
        expect(keyUpLog).toEqual(listOf("child", "parent", "root"))

        // Pass-through parent (pointer-events: none) skips pointer/click/wheel on parent while continuing to root.
        parent.bootstrap.pointerEvents = BootstrapPointerEvents.NONE
        clickLog.clear()
        wheelLog.clear()
        expect(dispatchBubblingClick(child, appCtrl.app, viewportW = 480, viewportH = 320)).toBe(true)
        expect(dispatchWheel(child, WheelEvent(x = 1f, y = 2f, deltaX = 0f, deltaY = -8f), appCtrl.app, 480, 320)).toBe(false)
        expect(clickLog).toEqual(listOf("child", "root"))
        expect(wheelLog.map { it.first }).toEqual(listOf("child", "root"))
    }

    it("stopPropagationHaltsAncestorDispatchAndSetsStoppedFlagAcrossEventTypes") {
        val child = Button("Stop Target").apply {
            style.width = CssLength.px(100)
            style.height = CssLength.px(36)
        }
        val parent = Container().apply {
            style.width = CssLength.px(240)
            style.height = CssLength.px(140)
            addChild(child)
        }
        val root = Container().apply {
            style.width = CssLength.px(360)
            style.height = CssLength.px(240)
            addChild(parent)
        }
        val appCtrl = launchApp(visualOnWindows = false) {
            Application(initialContent = root, title = "StopPropagation Test")
        }

        val log = mutableListOf<String>()
        child.onPointerDown = { log.add("child:down") }
        parent.onPointerDown = { ev -> log.add("parent:down"); ev.stopPropagation() }
        root.onPointerDown = { log.add("root:down") }

        child.onPointerMove = { log.add("child:move") }
        parent.onPointerMove = { ev -> log.add("parent:move"); ev.stopPropagation() }
        root.onPointerMove = { log.add("root:move") }

        child.onPointerUp = { log.add("child:up") }
        parent.onPointerUp = { ev -> log.add("parent:up"); ev.stopPropagation() }
        root.onPointerUp = { log.add("root:up") }

        child.onContextMenu = { log.add("child:ctx") }
        parent.onContextMenu = { ev -> log.add("parent:ctx"); ev.stopPropagation() }
        root.onContextMenu = { log.add("root:ctx") }

        child.onWheel = { log.add("child:wheel") }
        parent.onWheel = { ev -> log.add("parent:wheel"); ev.stopPropagation() }
        root.onWheel = { log.add("root:wheel") }

        child.onKeyDown = { ev -> log.add("child:keydown"); ev.stopPropagation() }
        parent.onKeyDown = { log.add("parent:keydown") }
        root.onKeyDown = { log.add("root:keydown") }

        child.onKeyUp = { log.add("child:keyup") }
        parent.onKeyUp = { ev -> log.add("parent:keyup"); ev.stopPropagation() }
        root.onKeyUp = { log.add("root:keyup") }

        val downEv = PointerEvent(x = 4f, y = 4f)
        expect(dispatchPointerDown(child, downEv, appCtrl.app, 360, 240)).toBe(true)
        expect(downEv.isPropagationStopped).toBe(true)

        val moveEv = PointerEvent(x = 5f, y = 5f)
        expect(dispatchPointerMove(child, moveEv, appCtrl.app, 360, 240)).toBe(true)
        expect(moveEv.isPropagationStopped).toBe(true)

        val upEv = PointerEvent(x = 6f, y = 6f)
        expect(dispatchPointerUp(child, upEv, appCtrl.app, 360, 240)).toBe(true)
        expect(upEv.isPropagationStopped).toBe(true)

        val ctxEv = PointerEvent(x = 7f, y = 7f, button = 2)
        expect(dispatchContextMenu(child, ctxEv, appCtrl.app, 360, 240)).toBe(true)
        expect(ctxEv.isPropagationStopped).toBe(true)

        val wheelEv = WheelEvent(x = 3f, y = 3f, deltaX = 0f, deltaY = -12f)
        expect(dispatchWheel(child, wheelEv, appCtrl.app, 360, 240)).toBe(true)
        expect(wheelEv.isPropagationStopped).toBe(true)

        val keyDownEv = KeyEvent(key = "Enter", code = "Enter", keyCode = 13)
        expect(dispatchKeyDown(child, keyDownEv)).toBe(true)
        expect(keyDownEv.isPropagationStopped).toBe(true)

        val keyUpEv = KeyEvent(key = "Enter", code = "Enter", keyCode = 13)
        expect(dispatchKeyUp(child, keyUpEv)).toBe(true)
        expect(keyUpEv.isPropagationStopped).toBe(true)

        expect(log).toEqual(
            listOf(
                "child:down", "parent:down",
                "child:move", "parent:move",
                "child:up", "parent:up",
                "child:ctx", "parent:ctx",
                "child:wheel", "parent:wheel",
                "child:keydown",
                "child:keyup", "parent:keyup"
            )
        )

        // Pre-stopped event dispatches zero listeners.
        log.clear()
        val preStopped = PointerEvent(x = 1f, y = 1f).apply { stopPropagation() }
        expect(dispatchPointerDown(child, preStopped, appCtrl.app, 360, 240)).toBe(true)
        expect(log.isEmpty()).toBe(true)
    }

    it("keepsNonBubblingHoverEnterLeaveAndFocusBlurEventsTargetOnly") {
        val child = StyledButton("Hover Focus Target").apply {
            isFocusable = true
            style.width = CssLength.px(120)
            style.height = CssLength.px(36)
        }
        val parent = StyledContainer().apply {
            isFocusable = true
            style.width = CssLength.px(240)
            style.height = CssLength.px(140)
            addChild(child)
        }
        val root = StyledContainer().apply {
            isFocusable = true
            style.width = CssLength.px(360)
            style.height = CssLength.px(240)
            addChild(parent)
        }
        launchApp(visualOnWindows = false) {
            Application(initialContent = root, title = "Non-Bubbling Events")
        }

        val enterLog = mutableListOf<String>()
        val leaveLog = mutableListOf<String>()
        child.onPointerEnter = { enterLog.add("child") }
        parent.onPointerEnter = { enterLog.add("parent") }
        root.onPointerEnter = { enterLog.add("root") }

        child.onPointerLeave = { leaveLog.add("child") }
        parent.onPointerLeave = { leaveLog.add("parent") }
        root.onPointerLeave = { leaveLog.add("root") }

        expect(dispatchPointerEnter(child, PointerEvent(x = 5f, y = 5f))).toBe(true)
        expect(enterLog).toEqual(listOf("child"))
        expect(child.isHovered).toBe(true)
        expect(parent.isHovered).toBe(false)
        expect(root.isHovered).toBe(false)

        expect(dispatchPointerLeave(child, PointerEvent(x = 5f, y = 5f))).toBe(true)
        expect(leaveLog).toEqual(listOf("child"))
        expect(child.isHovered).toBe(false)
        expect(parent.isHovered).toBe(false)
        expect(root.isHovered).toBe(false)

        expect(dispatchFocus(child)).toBe(true)
        expect(child.isFocused).toBe(true)
        expect(InputFocusManager.focusedComponent).toBe(child)
        expect(parent.isFocused).toBe(false)
        expect(root.isFocused).toBe(false)

        dispatchBlur(child)
        expect(child.isFocused).toBe(false)
        expect(parent.isFocused).toBe(false)
        expect(root.isFocused).toBe(false)
    }

    it("popupMouseCaptureManagerInterceptsOutsideClickOnceAndPassesInsideOrPostDismissClicks") {
        val child = Button("Outside Button").apply {
            style.width = CssLength.px(120)
            style.height = CssLength.px(36)
        }
        val parent = Container().apply {
            style.width = CssLength.px(240)
            style.height = CssLength.px(140)
            addChild(child)
        }
        val popupInside = Button("Popup Item").apply {
            style.width = CssLength.px(90)
            style.height = CssLength.px(30)
        }
        val popup = Container().apply {
            style.width = CssLength.px(120)
            style.height = CssLength.px(60)
            addChild(popupInside)
        }
        val root = Container().apply {
            style.width = CssLength.px(360)
            style.height = CssLength.px(240)
            addChild(parent)
            addChild(popup)
        }
        val appCtrl = launchApp(visualOnWindows = false) {
            Application(initialContent = root, title = "Popup Capture Test")
        }

        val log = mutableListOf<String>()
        child.onPointerDown = { log.add("child:down") }
        child.onPointerUp = { log.add("child:up") }
        child.onClick = { log.add("child:click") }
        parent.onClick = { log.add("parent:click") }
        root.onClick = { log.add("root:click") }

        var popupClicks = 0
        popupInside.onClick = { popupClicks++ }

        var dismissCount = 0
        val regId = PopupMouseCaptureManager.registerPopup(popup) { dismissCount++ }
        try {
            expect(PopupMouseCaptureManager.hasActivePopup).toBe(true)

            // Inside popup click does NOT dismiss the popup and still fires popupInside.
            dispatchPointerDown(popupInside, PointerEvent(x = 5f, y = 5f), appCtrl.app, 360, 240)
            dispatchPointerUp(popupInside, PointerEvent(x = 5f, y = 5f), appCtrl.app, 360, 240)
            dispatchBubblingClick(popupInside, appCtrl.app, 360, 240)
            expect(dismissCount).toBe(0)
            expect(popupClicks).toBe(1)

            // Outside click on child dismisses popup once and swallows down/up/click for child + ancestors.
            log.clear()
            dispatchPointerDown(child, PointerEvent(x = 4f, y = 4f), appCtrl.app, 360, 240)
            expect(dismissCount).toBe(1)
            expect(PopupMouseCaptureManager.hasActivePopup).toBe(false)
            dispatchPointerUp(child, PointerEvent(x = 4f, y = 4f), appCtrl.app, 360, 240)
            dispatchBubblingClick(child, appCtrl.app, 360, 240)
            expect(log.isEmpty()).toBe(true)

            // Subsequent outside click after dismissal bubbles normally child -> parent -> root.
            dispatchPointerDown(child, PointerEvent(x = 4f, y = 4f), appCtrl.app, 360, 240)
            dispatchPointerUp(child, PointerEvent(x = 4f, y = 4f), appCtrl.app, 360, 240)
            dispatchBubblingClick(child, appCtrl.app, 360, 240)
            expect(log).toEqual(listOf("child:down", "child:up", "child:click", "parent:click", "root:click"))
        } finally {
            PopupMouseCaptureManager.unregisterById(regId)
        }
    }
}
