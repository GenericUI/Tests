package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.bootstrap.BootstrapPointerEvents
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.PopupMouseCaptureManager
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.codec.LibJpegCodec
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.KNode
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.model.KNodeFsMkdirOptions
import com.nexustools.knode.runtime.KNodeProcess
import kotlin.coroutines.cancellation.CancellationException

/**
 * Cross-platform default implementation of [JestElectricRunnerNativeImpl].
 *
 * Drives component interactions, CSS transitions, and `Fragment` / `Application` lifecycles
 * in-memory and delegates to `GenericUI.activeFactory` when a platform backend is initialized.
 */
open class DefaultJestElectricRunnerNativeImpl : JestElectricRunnerNativeImpl {

    companion object {
        var hostWorkingDirectoryProvider: (() -> String?)? = null
        var hostFileOrDirExistsChecker: ((String) -> Boolean)? = null
        var hostCreateDirectoriesHook: ((String) -> Boolean)? = null
        var hostWriteBytesHook: ((String, ByteArray) -> Boolean)? = null

        private fun checkPathExists(path: String): Boolean {
            if (JestScreenshotHostIo.pathExists(path)) return true
            hostFileOrDirExistsChecker?.invoke(path)?.let { if (it) return true }
            return try {
                KNode.fs.existsSync(path)
            } catch (_: Throwable) {
                false
            }
        }

        private fun resolveCurrentWorkingDirectory(): String {
            hostWorkingDirectoryProvider?.invoke()?.takeIf { it.isNotBlank() }?.let { return it }
            val hostCwd = JestScreenshotHostIo.currentWorkingDirectory()
            if (hostCwd.isNotBlank() && hostCwd != ".") {
                return hostCwd
            }
            val knodeCwd = try {
                KNodeProcess.cwd()
            } catch (_: Throwable) {
                null
            }
            if (!knodeCwd.isNullOrBlank() && knodeCwd != ".") {
                return knodeCwd
            }
            return "."
        }

        fun resolveScreenshotOutputPath(
            outputPath: String,
            defaultExtension: String = ".jpg"
        ): String {
            val trimmed = outputPath.trim().replace('\\', '/')
            val lower = trimmed.lowercase()
            val hasKnownExt = lower.endsWith(".jpg") ||
                lower.endsWith(".jpeg") ||
                lower.endsWith(".png") ||
                lower.endsWith(".webp") ||
                lower.endsWith(".bmp")
            val normalizedExt = if (defaultExtension.startsWith(".")) defaultExtension else ".$defaultExtension"
            val fileNameWithExt = if (hasKnownExt) trimmed else "$trimmed$normalizedExt"

            // Absolute path on Windows (e.g. D:/...) or POSIX (/...)
            if ((fileNameWithExt.length >= 3 && fileNameWithExt[1] == ':' && fileNameWithExt[2] == '/') ||
                fileNameWithExt.startsWith("/")
            ) {
                return fileNameWithExt
            }

            val cwd = resolveCurrentWorkingDirectory().replace('\\', '/').trimEnd('/')
            val repoRoot = findRepositoryRoot(cwd)
            val cleanRel = fileNameWithExt.removePrefix("./")
            return if (cleanRel.startsWith("examples/screenshots/")) {
                if (repoRoot != null) "$repoRoot/$cleanRel" else cleanRel
            } else {
                val baseName = cleanRel.substringAfterLast('/')
                if (repoRoot != null) {
                    "$repoRoot/examples/screenshots/$baseName"
                } else {
                    "examples/screenshots/$baseName"
                }
            }
        }

        private fun findRepositoryRoot(startDir: String): String? {
            if (startDir.isNotBlank() && startDir != ".") {
                val examplesIdx = startDir.indexOf("/examples/")
                if (examplesIdx > 0) {
                    return startDir.substring(0, examplesIdx)
                }
                var cur = startDir
                for (depth in 0..8) {
                    if (checkPathExists("$cur/examples") && checkPathExists("$cur/common")) {
                        return cur
                    }
                    val slash = cur.lastIndexOf('/')
                    if (slash <= 0) break
                    cur = cur.substring(0, slash)
                }
            }
            val relPrefixes = listOf(".", "..", "../..", "../../..", "../../../..", "../../../../..")
            for (prefix in relPrefixes) {
                if (checkPathExists("$prefix/examples") && checkPathExists("$prefix/common")) {
                    return prefix
                }
            }
            return if (startDir.isNotBlank() && startDir != ".") startDir else null
        }
    }

    protected var activeApp: Application? = null
    protected var currentBannerText: String = ""

    internal fun prepareAppForScreenshot(
        app: Application?,
        pumpMs: Long = 16L
    ): Application? {
        ensureBackendInitialized()
        val targetApp = app ?: activeApp ?: Application.current ?: return null
        val factory = GenericUI.activeFactory
        if (factory != null && (targetApp.appNativeImpl == null || targetApp.mainWindow.nativeImpl == null)) {
            targetApp.run(factory)
        }
        targetApp.mainWindow.fragmentContainer?.ensureActiveFragmentStartedAndResumed()
        (targetApp as? FragmentApplication)?.rootFragmentContainer?.ensureActiveFragmentStartedAndResumed()
        GenericUiThreading.flushAllQueues()
        if (pumpMs > 0L) {
            pumpUiEvents(pumpMs)
        }
        return targetApp
    }

    override val backendName: String
        get() = GenericUI.activeFactory?.backendName ?: "common-headless"

    override val backendTarget: BackendTarget?
        get() = GenericUI.activeFactory?.backendTarget

    override val isVisualWindowActive: Boolean
        get() = activeApp?.mainWindow?.isWindowShown == true

    override fun ensureBackendInitialized() {
        // Default headless runner operates with whatever NativeFactory is registered (or pure Kotlin model).
    }

    override fun launchVisualWindowForApp(app: Application, suiteName: String) {
        ensureBackendInitialized()
        activeApp = app
        val factory = GenericUI.activeFactory
        if (factory != null) {
            app.run(factory)
        } else if (app is FragmentApplication) {
            app.rootFragmentContainer.ensureActiveFragmentStartedAndResumed()
        }
        pumpUiEvents(16L)
    }

    override fun updateVisualTestBanner(testName: String, status: String) {
        currentBannerText = "[$status] $testName"
    }

    override fun pumpUiEvents(durationMs: Long) {
        GenericUiThreading.flushAllQueues()
        val advanceMs = durationMs.coerceAtLeast(0L)
        if (advanceMs > 0L) {
            UiTimerScheduler.advanceTimeBy(advanceMs.toInt())
        }
        val animatorTicks = if (advanceMs > 0L) {
            Animator.advanceTimeBy(advanceMs.toDouble())
        } else {
            0
        }
        if (animatorTicks == 0) {
            val delta = durationMs.coerceAtLeast(1L).toFloat()
            activeApp?.mainWindow?.stepTransitions(delta)
        }
        if (activeApp is FragmentApplication) {
            (activeApp as? FragmentApplication)?.currentFragment?.flushTimeouts(durationMs.toInt())
        }
        GenericUiThreading.flushAllQueues()
    }

    protected fun isPointerEventsNoneForComponent(component: AbstractComponent): Boolean =
        component.style.pointerEvents == CssPointerEvents.NONE ||
            component.computedStyle?.pointerEventsEnabled == false ||
            component.bootstrap.pointerEvents == BootstrapPointerEvents.NONE ||
            component.getAttribute("pointer-events")?.equals("none", ignoreCase = true) == true ||
            component.getAttribute("layerPassThrough")?.equals("true", ignoreCase = true) == true ||
            component.hasClass("gui-layer-pass-through")

    override fun performNativeClick(component: AbstractComponent): Boolean {
        if (!component.isEnabled || !component.isVisible || isPointerEventsNoneForComponent(component)) return false
        when (component) {
            is CheckBox -> {
                component.isChecked = !component.isChecked
                component.onClick?.invoke()
            }
            is Button -> {
                component.onClick?.invoke()
            }
            else -> {
                component.onClick?.invoke()
            }
        }
        pumpUiEvents(16L)
        return true
    }

    fun performNativeClickAt(
        app: Application? = null,
        x: Int,
        y: Int,
        width: Int = 1280,
        height: Int = 800
    ): AbstractComponent? {
        val targetApp = app ?: activeApp ?: Application.current ?: return null
        val scene = JestElectricComponentSnapshotRenderer.renderApplicationScene(targetApp, width, height)
        val hit = JestElectricComponentSnapshotRenderer.hitTestAt(scene.nodes, x, y) ?: return null
        if (!hit.isEnabled || !hit.isVisible) return null
        performNativeClick(hit)
        return hit
    }

    private data class ComponentBubbleTarget(
        val component: AbstractComponent,
        val dx: Float,
        val dy: Float
    )

    private fun snapshotComponentBubbleTargets(
        target: AbstractComponent,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): List<ComponentBubbleTarget> {
        val chain = ArrayList<AbstractComponent>(4)
        var cur: AbstractComponent? = target
        while (cur != null) {
            if (cur is Window && target !is Window) break
            chain.add(cur)
            if (cur is Window) break
            cur = cur.parent
        }
        val renderedByComp = if (app != null) {
            val scene = JestElectricComponentSnapshotRenderer.renderApplicationScene(app, viewportW, viewportH)
            scene.nodes.associateBy { it.component }
        } else {
            emptyMap()
        }
        val targetLayout = renderedByComp[target]
        val targets = ArrayList<ComponentBubbleTarget>(chain.size)
        var cumX = 0f
        var cumY = 0f
        for (i in 0 until chain.size) {
            val comp = chain[i]
            val nodeLayout = renderedByComp[comp]
            val dx: Float
            val dy: Float
            if (i == 0) {
                dx = 0f
                dy = 0f
            } else if (targetLayout != null && nodeLayout != null) {
                dx = (targetLayout.x - nodeLayout.x).toFloat()
                dy = (targetLayout.y - nodeLayout.y).toFloat()
            } else {
                dx = cumX
                dy = cumY
            }
            targets.add(ComponentBubbleTarget(comp, dx, dy))
            val b = comp.getBounds()
            cumX += b.x.toFloat()
            cumY += b.y.toFloat()
        }
        return targets
    }

    private inline fun runBubblingOnLogic(crossinline block: () -> Unit) {
        if (GenericUiThreading.isOnLogicThread()) {
            block()
        } else {
            GenericUiThreading.runOnLogic { block() }
            pumpUiEvents(0L)
        }
    }

    private inline fun <E> bubbleLocalCoordinateComponentEvent(
        target: AbstractComponent,
        event: E,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800,
        crossinline isStopped: (E) -> Boolean,
        crossinline markStopped: (E) -> Unit,
        crossinline translate: (E, Float, Float) -> E,
        crossinline invoke: (AbstractComponent, E) -> Unit
    ): Boolean {
        if (isStopped(event)) return true
        if (!target.isEnabled || !target.isVisible || isPointerEventsNoneForComponent(target)) {
            return isStopped(event)
        }
        val nodes = snapshotComponentBubbleTargets(target, app, viewportW, viewportH)
        runBubblingOnLogic {
            for (i in 0 until nodes.size) {
                val node = nodes[i]
                val comp = node.component
                if (!comp.isEnabled || !comp.isVisible || isPointerEventsNoneForComponent(comp)) {
                    continue
                }
                val localEvent = if (i == 0 || (node.dx == 0f && node.dy == 0f)) {
                    event
                } else {
                    translate(event, node.dx, node.dy)
                }
                invoke(comp, localEvent)
                if (isStopped(localEvent) || isStopped(event)) {
                    markStopped(event)
                    break
                }
            }
        }
        pumpUiEvents(0L)
        return isStopped(event)
    }

    fun dispatchComponentPointerDown(
        target: AbstractComponent,
        event: PointerEvent,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean {
        if (!target.isEnabled || !target.isVisible || isPointerEventsNoneForComponent(target)) {
            return event.isPropagationStopped
        }
        if (PopupMouseCaptureManager.interceptPointerDown(event.x, event.y, target)) {
            return event.isPropagationStopped
        }
        return bubbleLocalCoordinateComponentEvent(
            target = target,
            event = event,
            app = app,
            viewportW = viewportW,
            viewportH = viewportH,
            isStopped = { it.isPropagationStopped },
            markStopped = { it.stopPropagation() },
            translate = { ev, dx, dy -> ev.copy(x = ev.x + dx, y = ev.y + dy) },
            invoke = { comp, localEv -> comp.onPointerDown?.invoke(localEv) }
        )
    }

    fun dispatchComponentPointerMove(
        target: AbstractComponent,
        event: PointerEvent,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = bubbleLocalCoordinateComponentEvent(
        target = target,
        event = event,
        app = app,
        viewportW = viewportW,
        viewportH = viewportH,
        isStopped = { it.isPropagationStopped },
        markStopped = { it.stopPropagation() },
        translate = { ev, dx, dy -> ev.copy(x = ev.x + dx, y = ev.y + dy) },
        invoke = { comp, localEv -> comp.onPointerMove?.invoke(localEv) }
    )

    fun dispatchComponentPointerUp(
        target: AbstractComponent,
        event: PointerEvent,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean {
        if (!target.isEnabled || !target.isVisible || isPointerEventsNoneForComponent(target)) {
            return event.isPropagationStopped
        }
        if (PopupMouseCaptureManager.interceptPointerUp(event.x, event.y, target)) {
            return event.isPropagationStopped
        }
        return bubbleLocalCoordinateComponentEvent(
            target = target,
            event = event,
            app = app,
            viewportW = viewportW,
            viewportH = viewportH,
            isStopped = { it.isPropagationStopped },
            markStopped = { it.stopPropagation() },
            translate = { ev, dx, dy -> ev.copy(x = ev.x + dx, y = ev.y + dy) },
            invoke = { comp, localEv -> comp.onPointerUp?.invoke(localEv) }
        )
    }

    fun dispatchComponentClick(
        target: AbstractComponent,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean {
        if (!target.isEnabled || !target.isVisible || isPointerEventsNoneForComponent(target)) return false
        if (PopupMouseCaptureManager.interceptClick(target = target)) return false
        val nodes = snapshotComponentBubbleTargets(target, app, viewportW, viewportH)
        runBubblingOnLogic {
            for (i in 0 until nodes.size) {
                val comp = nodes[i].component
                if (!comp.isEnabled || !comp.isVisible || isPointerEventsNoneForComponent(comp)) {
                    continue
                }
                if (i == 0 && comp is CheckBox) {
                    comp.isChecked = !comp.isChecked
                }
                comp.onClick?.invoke()
            }
        }
        pumpUiEvents(0L)
        return true
    }

    fun dispatchComponentDoubleClick(
        target: AbstractComponent,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean {
        if (!target.isEnabled || !target.isVisible || isPointerEventsNoneForComponent(target)) return false
        val nodes = snapshotComponentBubbleTargets(target, app, viewportW, viewportH)
        runBubblingOnLogic {
            for (node in nodes) {
                val comp = node.component
                if (!comp.isEnabled || !comp.isVisible || isPointerEventsNoneForComponent(comp)) {
                    continue
                }
                comp.onDoubleClick?.invoke()
            }
        }
        pumpUiEvents(0L)
        return true
    }

    fun dispatchComponentContextMenu(
        target: AbstractComponent,
        event: PointerEvent,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = bubbleLocalCoordinateComponentEvent(
        target = target,
        event = event,
        app = app,
        viewportW = viewportW,
        viewportH = viewportH,
        isStopped = { it.isPropagationStopped },
        markStopped = { it.stopPropagation() },
        translate = { ev, dx, dy -> ev.copy(x = ev.x + dx, y = ev.y + dy) },
        invoke = { comp, localEv -> comp.dispatchContextMenu(localEv) }
    )

    fun dispatchComponentWheel(
        target: AbstractComponent,
        event: WheelEvent,
        app: Application? = activeApp ?: Application.current,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = bubbleLocalCoordinateComponentEvent(
        target = target,
        event = event,
        app = app,
        viewportW = viewportW,
        viewportH = viewportH,
        isStopped = { it.isPropagationStopped },
        markStopped = { it.stopPropagation() },
        translate = { ev, dx, dy -> ev.copy(x = ev.x + dx, y = ev.y + dy) },
        invoke = { comp, localEv -> comp.onWheel?.invoke(localEv) }
    )

    fun dispatchComponentKeyDown(target: AbstractComponent, event: KeyEvent): Boolean {
        if (event.isPropagationStopped) return true
        if (!target.isEnabled || !target.isVisible) return event.isPropagationStopped
        val nodes = snapshotComponentBubbleTargets(target, app = null)
        runBubblingOnLogic {
            for (i in 0 until nodes.size) {
                val comp = nodes[i].component
                if (!comp.isEnabled || !comp.isVisible) continue
                if (i == 0 && comp !is AbstractContainer) {
                    comp.triggerKeyDown(event)
                } else if (!InputFocusManager.shouldIgnoreShortcutKeyEvent(event, comp)) {
                    comp.onKeyDown?.invoke(event)
                }
                if (event.isPropagationStopped) break
            }
        }
        pumpUiEvents(0L)
        return event.isPropagationStopped
    }

    fun dispatchComponentKeyUp(target: AbstractComponent, event: KeyEvent): Boolean {
        if (event.isPropagationStopped) return true
        if (!target.isEnabled || !target.isVisible) return event.isPropagationStopped
        val nodes = snapshotComponentBubbleTargets(target, app = null)
        runBubblingOnLogic {
            for (i in 0 until nodes.size) {
                val comp = nodes[i].component
                if (!comp.isEnabled || !comp.isVisible) continue
                if (i == 0 && comp !is AbstractContainer) {
                    comp.triggerKeyUp(event)
                } else if (!InputFocusManager.shouldIgnoreShortcutKeyEvent(event, comp)) {
                    comp.onKeyUp?.invoke(event)
                }
                if (event.isPropagationStopped) break
            }
        }
        pumpUiEvents(0L)
        return event.isPropagationStopped
    }

    fun dispatchComponentPointerEnter(target: AbstractComponent, event: PointerEvent = PointerEvent()): Boolean {
        if (!target.isEnabled || !target.isVisible || isPointerEventsNoneForComponent(target)) return false
        target.dispatchPointerEnter(event)
        pumpUiEvents(0L)
        return true
    }

    fun dispatchComponentPointerLeave(target: AbstractComponent, event: PointerEvent = PointerEvent()): Boolean {
        target.dispatchPointerLeave(event)
        pumpUiEvents(0L)
        return true
    }

    fun dispatchComponentBlur(target: AbstractComponent) {
        target.isFocused = false
        pumpUiEvents(0L)
    }

    override fun performNativeHover(component: AbstractComponent): Boolean {
        if (!component.isVisible || isPointerEventsNoneForComponent(component)) return false
        component.isHovered = true
        pumpUiEvents(16L)
        return true
    }

    override fun performNativeFocus(component: AbstractComponent): Boolean {
        if (!component.isEnabled || !component.isVisible) return false
        component.isFocused = true
        pumpUiEvents(16L)
        return true
    }

    override fun performNativeTypeText(component: AbstractComponent, text: String): Boolean {
        if (!component.isEnabled || !component.isVisible) return false
        if (component is TextField) {
            if (component.isReadOnly) return false
            component.isFocused = true
            component.value = text
            component.onValueChanged?.invoke(text)
            pumpUiEvents(16L)
            return true
        }
        if (component is com.nexustools.genericui.component.form.ComboBox && component.allowCustomInput) {
            component.isFocused = true
            component.selectedValue = text
            component.onSelectionChanged?.invoke(text)
            pumpUiEvents(16L)
            return true
        }
        return false
    }

    override fun performNativeMenuClick(app: Application, menuTitle: String, itemLabel: String): Boolean {
        val item = RoboComponentTreeFinder.findMenuItem(app, menuTitle, itemLabel) ?: return false
        if (!item.isEnabled) return false
        item.onClick?.invoke()
        pumpUiEvents(16L)
        return true
    }

    override fun closeVisualWindow() {
        activeApp?.mainWindow?.close()
        activeApp = null
    }

    override fun configureDisplay(
        widthPx: Int,
        heightPx: Int,
        densityDpi: Int,
        darkMode: Boolean?
    ) {
        val targetW = widthPx.coerceAtLeast(1)
        val targetH = heightPx.coerceAtLeast(1)
        val targetApp = activeApp ?: Application.current
        targetApp?.mainWindow?.setWindowSize(Size(targetW, targetH))
        if (darkMode != null) {
            val mode = if (darkMode) ThemeMode.DARK else ThemeMode.LIGHT
            SystemThemeDetector.overrideDetectedTheme = mode
            SystemThemeDetector.fallbackSystemTheme = mode
            targetApp?.setThemeMode(mode)
            SystemThemeDetector.notifySystemThemeChanged(mode)
        }
        pumpUiEvents(0L)
    }

    override fun captureScreenshot(
        app: Application?,
        width: Int,
        height: Int
    ): ImageBuffer? {
        val targetApp = app ?: activeApp ?: Application.current ?: return null
        pumpUiEvents(16L)
        return JestElectricComponentSnapshotRenderer.renderApplication(targetApp, width, height)
    }

    override fun captureScreenshotPng(
        app: Application?,
        width: Int,
        height: Int
    ): ByteArray? {
        val buffer = captureScreenshot(app, width, height) ?: return null
        return LibPngCodec.encode(buffer)
    }

    override fun saveScreenshotPng(
        outputPath: String,
        app: Application?,
        width: Int,
        height: Int
    ): String? {
        val pngBytes = captureScreenshotPng(app, width, height) ?: return null
        return writeScreenshotBytes(outputPath, pngBytes, ".png")
    }

    override fun saveScreenshotJpeg(
        outputPath: String,
        app: Application?,
        quality: Int,
        width: Int,
        height: Int
    ): String? {
        val buffer = captureScreenshot(app, width, height) ?: return null
        val jpegBytes = LibJpegCodec.encode(buffer, quality)
        return writeScreenshotBytes(outputPath, jpegBytes, ".jpg")
    }

    protected fun writeScreenshotBytes(
        outputPath: String,
        bytes: ByteArray,
        defaultExtension: String
    ): String? {
        if (bytes.isEmpty()) return null
        val resolvedPath = resolveScreenshotOutputPath(outputPath, defaultExtension)
        val parentDir = resolvedPath.substringBeforeLast('/', "")
        if (parentDir.isNotEmpty()) {
            val mkdirHook = hostCreateDirectoriesHook
            if (mkdirHook != null) {
                mkdirHook(parentDir)
            } else {
                JestScreenshotHostIo.mkdirs(parentDir)
                try {
                    KNode.fs.mkdirSync(parentDir, KNodeFsMkdirOptions(recursive = true))
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    println("[JestElectricRunner] mkdirSync failed for '$parentDir': ${e::class.simpleName}: ${e.message}")
                }
            }
        }
        val writeHook = hostWriteBytesHook
        if (writeHook != null) {
            return if (writeHook(resolvedPath, bytes)) resolvedPath else null
        }
        val wroteViaHostIo = JestScreenshotHostIo.writeBytes(resolvedPath, bytes)
        val wroteViaKNode = if (!wroteViaHostIo) {
            try {
                KNode.fs.writeFileSync(resolvedPath, KNodeBuffer.from(bytes))
                true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                println("[JestElectricRunner] writeFileSync failed for '$resolvedPath': ${e::class.simpleName}: ${e.message}")
                false
            }
        } else {
            true
        }
        return if (wroteViaHostIo || wroteViaKNode) resolvedPath else null
    }
}
