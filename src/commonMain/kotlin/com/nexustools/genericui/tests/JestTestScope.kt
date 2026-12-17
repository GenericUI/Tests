package com.nexustools.genericui.tests

import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.PopupMouseCaptureManager
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.knode.jest.dsl.JestTestContext
import com.nexustools.knode.jest.expect.ExpectFactory
import com.nexustools.knode.jest.mock.FakeTimersController
import com.nexustools.knode.jest.mock.JestController
import com.nexustools.knode.runtime.KNodePlatformLock
import kotlin.coroutines.cancellation.CancellationException

/**
 * Receiver scope for individual `test(...)` / `it(...)` blocks (and `beforeEach` / `afterEach`
 * hooks) inside a `JestElectricRunner` suite.
 *
 * Bridges `knode:jest` ([JestTestContext], [JestController], [FakeTimersController], [ExpectFactory])
 * with Robolectric-style GenericUI lifecycle controllers (`launchApp`, `launchFragment`,
 * `pumpMainLooper`, `advanceTimersByTime`) and screenshot helpers.
 */
class JestTestScope(
    internal val runnerImpl: JestElectricRunnerNativeImpl,
    val visualOnWindows: Boolean = true,
    val testContext: JestTestContext? = activeContextOrNull(),
    private val expectFactory: ExpectFactory = testContext?.expect ?: fallbackExpectFactory,
    val jest: JestController = testContext?.jest ?: fallbackJestController
) {
    private val activeAppControllers = mutableListOf<RoboAppController<*>>()
    private val activeFragmentControllers = mutableListOf<RoboFragmentController<*>>()

    val fakeTimers: FakeTimersController
        get() = jest.fakeTimers

    val testName: String
        get() = testContext?.testName ?: ""

    val fullName: String
        get() = testContext?.fullName ?: ""

    val expectMatchers: ExpectFactory
        get() = expectFactory

    /**
     * `true` when executing on the Android `RoboElectricRunner` backend.
     */
    val isAndroidRoboElectric: Boolean
        get() = runnerImpl.backendTarget == BackendTarget.Android && runnerImpl.roboElectricPlatformBridge != null

    /**
     * Cross-platform bridge to Android Robolectric controls when running under `RoboElectricRunner`,
     * or `null` on non-Android backends.
     */
    val roboElectricBridge: RoboElectricPlatformBridge?
        get() = runnerImpl.roboElectricPlatformBridge

    /**
     * Configures the active platform display/viewport dimensions, pixel density, and optional
     * dark/light appearance mode for the current test.
     */
    fun configurePlatformDisplay(
        widthPx: Int,
        heightPx: Int,
        densityDpi: Int = 160,
        darkMode: Boolean? = null
    ) {
        runnerImpl.configureDisplay(widthPx, heightPx, densityDpi, darkMode)
    }

    /**
     * Creates a Jest-style value expectation backed by `knode:jest` (`expect(value).toBe(...)`,
     * `.not`, `.resolves`, `.rejects`, mocks, snapshots, asymmetric matchers).
     */
    fun <T> expect(actual: T): JestExpectation<T> = JestExpectation(actual, expectFactory)

    /**
     * Creates a Jest-style expectation for a throwing thunk (`expect { ... }.toThrow(...)`).
     */
    fun expect(block: () -> Any?): JestExpectation<() -> Any?> =
        JestExpectation.fromThunk(block, expectFactory)

    /**
     * Creates an asynchronous Jest expectation (`expectAsync { ... }.resolves` / `.rejects`).
     */
    fun <T> expectAsync(block: suspend () -> T): JestExpectation<Any?> =
        JestExpectation.suspending(block, expectFactory)

    fun expectAssertions(count: Int) {
        expectFactory.assertions(count)
    }

    fun expectHasAssertions() {
        expectFactory.hasAssertions()
    }

    /**
     * Creates a component expectation (`expectComponent(button).toBeVisible()`).
     */
    fun expectComponent(component: AbstractComponent?): RoboComponentExpectation =
        RoboComponentExpectation(component)

    /**
     * Creates a component expectation from a [RoboNodeInteraction] query result.
     */
    fun expectNode(interaction: RoboNodeInteraction): RoboComponentExpectation =
        RoboComponentExpectation(interaction.component)

    /**
     * Instantiates and launches a GenericUI [Application] (or `FragmentApplication`) via [RoboAppController.setup].
     *
     * On Windows when [visualOnWindows] is `true`, this opens the real Win32 native window
     * on screen so the developer can watch the automated interactions execute live.
     */
    fun <A : Application> launchApp(
        visualOnWindows: Boolean = this.visualOnWindows,
        factory: () -> A
    ): RoboAppController<A> {
        val app = factory()
        val controller = RoboAppController(app, runnerImpl, visualWindow = visualOnWindows)
        controller.setup()
        activeAppControllers.add(controller)
        return controller
    }

    /**
     * Instantiates and drives a standalone [Fragment] to the `RESUMED` state via [RoboFragmentController.setup].
     */
    fun <F : Fragment> launchFragment(factory: () -> F): RoboFragmentController<F> {
        val fragment = factory()
        val controller = RoboFragmentController(fragment, runnerImpl)
        controller.setup()
        activeFragmentControllers.add(controller)
        return controller
    }

    fun useFakeTimers(nowMs: Long? = null) {
        jest.useFakeTimers(nowMs)
    }

    fun useRealTimers() {
        jest.useRealTimers()
    }

    /**
     * Pumps pending UI events and advances transitions by [durationMs].
     */
    fun pumpMainLooper(durationMs: Long = 32L) {
        runnerImpl.pumpUiEvents(durationMs)
    }

    private fun requireDefaultRunner(): DefaultJestElectricRunnerNativeImpl =
        (runnerImpl as? DefaultJestElectricRunnerNativeImpl)
            ?: DefaultJestElectricRunnerNativeImpl()

    fun dispatchPointerDown(
        target: AbstractComponent,
        event: PointerEvent,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = requireDefaultRunner().dispatchComponentPointerDown(target, event, app, viewportW, viewportH)

    fun dispatchPointerMove(
        target: AbstractComponent,
        event: PointerEvent,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = requireDefaultRunner().dispatchComponentPointerMove(target, event, app, viewportW, viewportH)

    fun dispatchPointerUp(
        target: AbstractComponent,
        event: PointerEvent,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = requireDefaultRunner().dispatchComponentPointerUp(target, event, app, viewportW, viewportH)

    fun dispatchBubblingClick(
        target: AbstractComponent,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = requireDefaultRunner().dispatchComponentClick(target, app, viewportW, viewportH)

    fun dispatchDoubleClick(
        target: AbstractComponent,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = requireDefaultRunner().dispatchComponentDoubleClick(target, app, viewportW, viewportH)

    fun dispatchContextMenu(
        target: AbstractComponent,
        event: PointerEvent,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = requireDefaultRunner().dispatchComponentContextMenu(target, event, app, viewportW, viewportH)

    fun dispatchWheel(
        target: AbstractComponent,
        event: WheelEvent,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        viewportW: Int = 1280,
        viewportH: Int = 800
    ): Boolean = requireDefaultRunner().dispatchComponentWheel(target, event, app, viewportW, viewportH)

    fun dispatchKeyDown(target: AbstractComponent, event: KeyEvent): Boolean =
        requireDefaultRunner().dispatchComponentKeyDown(target, event)

    fun dispatchKeyUp(target: AbstractComponent, event: KeyEvent): Boolean =
        requireDefaultRunner().dispatchComponentKeyUp(target, event)

    fun dispatchPointerEnter(target: AbstractComponent, event: PointerEvent = PointerEvent()): Boolean =
        requireDefaultRunner().dispatchComponentPointerEnter(target, event)

    fun dispatchPointerLeave(target: AbstractComponent, event: PointerEvent = PointerEvent()): Boolean =
        requireDefaultRunner().dispatchComponentPointerLeave(target, event)

    fun dispatchFocus(target: AbstractComponent): Boolean =
        runnerImpl.performNativeFocus(target)

    fun dispatchBlur(target: AbstractComponent) {
        requireDefaultRunner().dispatchComponentBlur(target)
    }

    /**
     * Advances `knode:jest` [FakeTimersController] (when enabled), fragment timers
     * (`setTimeout` / `setInterval`), `Animator`, and UI event pumps synchronously by [deltaMs].
     */
    fun advanceTimersByTime(deltaMs: Long) {
        if (jest.fakeTimers.isFakeTimersEnabled) {
            jest.advanceTimersByTime(deltaMs)
        }
        for (fragController in activeFragmentControllers) {
            fragController.fragment.flushTimeouts(deltaMs.toInt())
        }
        runnerImpl.pumpUiEvents(deltaMs)
    }

    /**
     * Asynchronously advances `knode:jest` [FakeTimersController] (draining coroutines/microtasks
     * between timer ticks) alongside fragment timers and GenericUI UI event pumps by [deltaMs].
     */
    suspend fun advanceTimersByTimeAsync(deltaMs: Long) {
        if (jest.fakeTimers.isFakeTimersEnabled) {
            jest.advanceTimersByTimeAsync(deltaMs)
        }
        for (fragController in activeFragmentControllers) {
            fragController.fragment.flushTimeouts(deltaMs.toInt())
        }
        runnerImpl.pumpUiEvents(deltaMs)
    }

    fun runAllTimers() {
        if (jest.fakeTimers.isFakeTimersEnabled) {
            jest.runAllTimers()
        }
        runnerImpl.pumpUiEvents(16L)
    }

    suspend fun runAllTimersAsync() {
        if (jest.fakeTimers.isFakeTimersEnabled) {
            jest.runAllTimersAsync()
        }
        runnerImpl.pumpUiEvents(16L)
    }

    fun runOnlyPendingTimers() {
        if (jest.fakeTimers.isFakeTimersEnabled) {
            jest.runOnlyPendingTimers()
        }
        runnerImpl.pumpUiEvents(16L)
    }

    suspend fun runOnlyPendingTimersAsync() {
        if (jest.fakeTimers.isFakeTimersEnabled) {
            jest.runOnlyPendingTimersAsync()
        }
        runnerImpl.pumpUiEvents(16L)
    }

    fun advanceTimersToNextTimer(steps: Int = 1) {
        if (jest.fakeTimers.isFakeTimersEnabled) {
            jest.advanceTimersToNextTimer(steps)
        }
        runnerImpl.pumpUiEvents(16L)
    }

    suspend fun advanceTimersToNextTimerAsync(steps: Int = 1) {
        if (jest.fakeTimers.isFakeTimersEnabled) {
            jest.advanceTimersToNextTimerAsync(steps)
        }
        runnerImpl.pumpUiEvents(16L)
    }

    /**
     * Captures a rendered screenshot of [app] (or the most recently launched application) into an
     * [com.nexustools.genericui.image.ImageBuffer].
     */
    fun captureScreenshot(
        app: Application? = activeAppControllers.lastOrNull()?.app,
        width: Int = 1280,
        height: Int = 800
    ): com.nexustools.genericui.image.ImageBuffer? =
        runnerImpl.captureScreenshot(app, width, height)

    /**
     * Captures a rendered screenshot of [app] (or the most recently launched application) encoded as PNG bytes.
     */
    fun captureScreenshotPng(
        app: Application? = activeAppControllers.lastOrNull()?.app,
        width: Int = 1280,
        height: Int = 800
    ): ByteArray? =
        runnerImpl.captureScreenshotPng(app, width, height)

    /**
     * Captures a rendered screenshot of [app] (or the most recently launched application) and saves it as a
     * PNG file at [fileNameOrPath] (or `<repoRoot>/examples/screenshots/<fileNameOrPath>`).
     */
    fun takeScreenshotPng(
        fileNameOrPath: String,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        width: Int = 1280,
        height: Int = 800
    ): String? =
        runnerImpl.saveScreenshotPng(fileNameOrPath, app, width, height)

    /**
     * Captures a rendered screenshot of [app] (or the most recently launched application) and saves it as a
     * PNG (when `.png`) or Baseline DCT + Huffman JPEG file at [fileNameOrPath]
     * (or `<repoRoot>/examples/screenshots/<fileNameOrPath>`).
     */
    fun takeScreenshot(
        fileNameOrPath: String,
        app: Application? = activeAppControllers.lastOrNull()?.app,
        quality: Int = 90,
        width: Int = 1280,
        height: Int = 800
    ): String? = if (fileNameOrPath.trim().endsWith(".png", ignoreCase = true)) {
        runnerImpl.saveScreenshotPng(fileNameOrPath, app, width, height)
    } else {
        runnerImpl.saveScreenshotJpeg(fileNameOrPath, app, quality, width, height)
    }

    internal fun adoptControllersFrom(other: JestTestScope) {
        if (other === this) return
        activeFragmentControllers.addAll(other.activeFragmentControllers)
        other.activeFragmentControllers.clear()
        activeAppControllers.addAll(other.activeAppControllers)
        other.activeAppControllers.clear()
    }

    internal fun cleanupTestResources() {
        for (fragController in activeFragmentControllers.asReversed()) {
            try {
                fragController.destroy()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                println("[JestTestScope] fragmentController.destroy failed: ${e::class.simpleName}: ${e.message}")
            }
        }
        activeFragmentControllers.clear()
        for (appController in activeAppControllers.asReversed()) {
            try {
                appController.destroy()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                println("[JestTestScope] appController.destroy failed: ${e::class.simpleName}: ${e.message}")
            }
        }
        activeAppControllers.clear()
        PopupMouseCaptureManager.clear()
        InputFocusManager.reset()
        testContext?.let { removeBoundScope(it) }
    }

    companion object {
        private val fallbackJestController = JestController()
        private val fallbackExpectFactory = ExpectFactory(jestController = fallbackJestController)
        private val scopeLock = KNodePlatformLock()
        private val activeScopesByContext = LinkedHashMap<JestTestContext, JestTestScope>()
        private var currentActiveContext: JestTestContext? = null
        private var pendingHookScope: JestTestScope? = null

        internal fun activeContextOrNull(): JestTestContext? =
            scopeLock.withLock { currentActiveContext }

        internal fun beginContext(
            context: JestTestContext,
            runnerImpl: JestElectricRunnerNativeImpl,
            visualOnWindows: Boolean,
            expectFactoryOverride: ExpectFactory? = null
        ): JestTestScope = scopeLock.withLock {
            currentActiveContext = context
            activeScopesByContext.getOrPut(context) {
                val pending = pendingHookScope
                pendingHookScope = null
                val factory = expectFactoryOverride ?: context.expect
                JestTestScope(
                    runnerImpl = runnerImpl,
                    visualOnWindows = visualOnWindows,
                    testContext = context,
                    expectFactory = factory,
                    jest = context.jest
                ).also { scope ->
                    if (pending != null) {
                        scope.adoptControllersFrom(pending)
                    }
                }
            }
        }

        internal fun resolveOrCreateScope(
            runnerImpl: JestElectricRunnerNativeImpl,
            visualOnWindows: Boolean,
            expectFactoryOverride: ExpectFactory? = null,
            testContext: JestTestContext? = null
        ): JestTestScope = scopeLock.withLock {
            val ctx = testContext ?: currentActiveContext
            if (ctx == null) {
                pendingHookScope ?: JestTestScope(
                    runnerImpl = runnerImpl,
                    visualOnWindows = visualOnWindows,
                    testContext = null,
                    expectFactory = expectFactoryOverride ?: fallbackExpectFactory,
                    jest = fallbackJestController
                ).also { pendingHookScope = it }
            } else {
                currentActiveContext = ctx
                activeScopesByContext.getOrPut(ctx) {
                    val pending = pendingHookScope
                    pendingHookScope = null
                    val factory = expectFactoryOverride ?: ctx.expect
                    JestTestScope(
                        runnerImpl = runnerImpl,
                        visualOnWindows = visualOnWindows,
                        testContext = ctx,
                        expectFactory = factory,
                        jest = ctx.jest
                    ).also { scope ->
                        if (pending != null) {
                            scope.adoptControllersFrom(pending)
                        }
                    }
                }
            }
        }

        internal fun cleanupActiveContextScope(context: JestTestContext? = null) {
            val (removedByCtx, removedPending) = scopeLock.withLock {
                val targetCtx = context ?: currentActiveContext
                val removed = if (targetCtx != null) activeScopesByContext.remove(targetCtx) else null
                if (targetCtx != null && currentActiveContext === targetCtx) {
                    currentActiveContext = null
                }
                val pending = pendingHookScope
                pendingHookScope = null
                removed to pending
            }
            removedByCtx?.cleanupTestResources()
            if (removedPending != null && removedPending !== removedByCtx) {
                removedPending.cleanupTestResources()
            }
        }

        internal fun removeBoundScope(ctx: JestTestContext) {
            scopeLock.withLock {
                activeScopesByContext.remove(ctx)
                if (currentActiveContext === ctx) {
                    currentActiveContext = null
                }
            }
        }
    }
}
