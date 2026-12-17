package com.nexustools.genericui.tests

import com.nexustools.genericui.animation.AnimationSpec
import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl
import com.nexustools.genericui.nativeimpl.system.DefaultAnimationNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.threading.DefaultUiThreadDispatcherNativeImpl
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.abs

private class RegressionVBlankScheduler(
    private val refreshRateHz: Double = 60.0
) : DefaultAnimationNativeImpl() {
    val vblankActiveTransitions = mutableListOf<Boolean>()

    override fun getRefreshRateHz(): Double = refreshRateHz

    override fun onActiveVBlankWorkChanged(hasActiveWork: Boolean) {
        vblankActiveTransitions.add(hasActiveWork)
    }

    fun driveNativeTick(timestampMs: Double): Int =
        onNativeVBlankTick(timestampMs).also { GenericUiThreading.flushAllQueues() }

    fun driveNativeTickWithFallback(timestampMs: Double, fallbackStepMs: Double): Int =
        onNativeVBlankTick(timestampMs, fallbackStepMs).also { GenericUiThreading.flushAllQueues() }

    override fun stepFrame(deltaMs: Double): Int =
        super.stepFrame(deltaMs).also { GenericUiThreading.flushAllQueues() }

    override fun advanceTimeBy(deltaMs: Double): Int =
        super.advanceTimeBy(deltaMs).also { GenericUiThreading.flushAllQueues() }

    fun resetVBlankTimestamp() {
        resetNativeVBlankTimestamp()
    }
}

private class RegressionContainerNativeImpl(
    override val componentClassPrefix: String = "regression-container"
) : ContainerNativeImpl<Any> {
    override val nativeWidget: Any = this
    override var isDisposed: Boolean = false
    val appliedStyles = mutableListOf<ComputedStyle>()
    val appliedOpacities = mutableListOf<Float>()

    override fun dispose() {
        isDisposed = true
    }

    override fun setClass(className: String) {}
    override fun getClass(): String = ""
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) {}
    override fun isVisible(): Boolean = true
    override fun setEnabled(enabled: Boolean) {}
    override fun isEnabled(): Boolean = true
    override fun setTooltipText(tooltip: String?) {}
    override fun getTooltipText(): String? = null
    override fun getBounds(): Rect = Rect(0, 0, 160, 90)

    override fun applyComputedStyle(style: ComputedStyle) {
        appliedStyles.add(style)
        appliedOpacities.add(style.opacity)
    }

    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class RegressionNativeFactory(
    private val containerImpl: ContainerNativeImpl<*>
) : NativeFactory by HeadlessLifecycleMarkerFactory {
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = containerImpl
    override fun createContainer(classPrefix: String, tagName: String): ContainerNativeImpl<*> = containerImpl
}

private class RegressionFadeContainer(
    private val customFactory: NativeFactory
) : Container() {
    override fun resolveActiveFactory(): NativeFactory = customFactory
}

@JestSuite
val animationVBlankAndCssFadeTransitionRegressionSuite: JestSuiteNode =
    jestSuite("AnimationVBlankAndCssFadeTransitionRegressionTest") {

        var savedScheduler: com.nexustools.genericui.nativeimpl.system.AnimationNativeImpl? = null
        var savedFactory: NativeFactory? = null

        beforeEach {
            savedScheduler = Animator.customScheduler
            savedFactory = GenericUI.activeFactory
        }

        afterEach {
            Animator.cancelAllAnimations()
            Animator.customScheduler = savedScheduler
            GenericUI.activeFactory = savedFactory
            GenericUiThreading.customDispatcherOverride = null
            UiTimerScheduler.clearAllTimers()
            GenericUiThreading.flushAllQueues()
        }

        it("clamps first native VBlank tick after idle gap over 5000ms for watchVBlank and 200ms CSS fade-in") {
            val report = JestElectricRunner.runSuiteAsync("VBlankIdleGapFadeIn", visualOnWindows = false) {
                it("delivers <= 16.67ms on Frame 1 after >5000ms idle gap and smoothly completes 200ms fade-in") {
                    val scheduler = RegressionVBlankScheduler(refreshRateHz = 60.0)
                    Animator.customScheduler = scheduler
                    try {
                        // Warm up the scheduler with an earlier animation that completes and goes idle.
                        val warmupHandle = Animator.animateFloat(
                            from = 0f,
                            to = 1f,
                            durationMs = 16,
                            timingFunction = CssTimingFunction.LINEAR,
                            onUpdate = {}
                        )
                        scheduler.driveNativeTick(1000.0)
                        scheduler.driveNativeTick(1016.667)
                        expect(warmupHandle.isRunning).toBe(false)
                        expect(scheduler.vblankActiveTransitions.last()).toBe(false)

                        // Simulate >5000ms idle gap before triggering a new 200ms CSS fade-in + watchVBlank + TimedEntry.
                        val timedValues = mutableListOf<Float>()
                        val timedHandle = scheduler.startAnimation(
                            AnimationSpec(durationMs = 200, delayMs = 0, timingFunction = CssTimingFunction.LINEAR),
                            target = null,
                            onUpdate = { timedValues.add(it) }
                        )
                        val containerImpl = RegressionContainerNativeImpl()
                        val factory = RegressionNativeFactory(containerImpl)
                        val comp = RegressionFadeContainer(factory)
                        comp.ensureNativeImpl()
                        comp.transitionController.updateTransitionCss("opacity 200ms linear")
                        comp.applyComputedStyle(ComputedStyle(opacity = 0f))
                        comp.applyComputedStyle(ComputedStyle(opacity = 1f))
                        expect(comp.transitionController.hasActiveSoftwareTransition("opacity")).toBe(true)

                        val watcherDeltas = mutableListOf<Double>()
                        val watcherId = Animator.watchVBlank { deltaMs, _, _ ->
                            watcherDeltas.add(deltaMs)
                        }

                        // Frame 1 arrives at t = 6500ms (> 5000ms after t = 1016.667ms).
                        scheduler.driveNativeTick(6500.0)
                        expect(watcherDeltas.size).toBe(1)
                        expect(watcherDeltas.first() <= 16.67).toBe(true)
                        expect(timedValues.isNotEmpty()).toBe(true)
                        expect(timedValues.first() < 0.2f).toBe(true)

                        val frame1Alpha = comp.animatedOpacity
                        expect(frame1Alpha > 0f && frame1Alpha < 1f).toBe(true)
                        expect(frame1Alpha < 0.2f).toBe(true)
                        expect(containerImpl.appliedOpacities.last()).toEqual(frame1Alpha)

                        // Subsequent ticks advance smoothly to 1.0f.
                        var ts = 6500.0
                        val sampledAlphas = mutableListOf(frame1Alpha)
                        for (i in 1..15) {
                            ts += 16.667
                            scheduler.driveNativeTick(ts)
                            sampledAlphas.add(comp.animatedOpacity)
                        }
                        expect(sampledAlphas.any { it > 0.25f && it < 0.85f }).toBe(true)
                        expect(comp.animatedOpacity).toEqual(1f)
                        expect(containerImpl.appliedOpacities.last()).toEqual(1f)
                        expect(comp.transitionController.hasActiveSoftwareTransition("opacity")).toBe(false)
                        expect(timedHandle.isRunning).toBe(false)
                        expect(timedValues.last()).toEqual(1f)

                        Animator.unwatchVBlank(watcherId)
                        expect(scheduler.vblankActiveTransitions.last()).toBe(false)
                    } finally {
                        Animator.cancelAllAnimations()
                        Animator.customScheduler = null
                        scheduler.dispose()
                    }
                }
            }
            expect(report.allPassed).toBe(true)
        }

        it("clamps first native VBlank tick for 280ms CSS fade-out after idle gap and under concurrent display-link ticks") {
            val report = JestElectricRunner.runSuiteAsync("VBlankIdleGapFadeOut", visualOnWindows = false) {
                it("never snaps immediately to 0.03f on Frame 1 of 280ms fade-out and clamps new watchers even when another tick is active") {
                    val scheduler = RegressionVBlankScheduler(refreshRateHz = 60.0)
                    Animator.customScheduler = scheduler
                    try {
                        val containerImpl = RegressionContainerNativeImpl()
                        val factory = RegressionNativeFactory(containerImpl)
                        val comp = RegressionFadeContainer(factory)
                        comp.ensureNativeImpl()

                        // Establish prior native timestamp at t = 500ms, then go idle > 5000ms.
                        val wPrior = Animator.watchVBlank { _, _, _ -> }
                        scheduler.driveNativeTick(500.0)
                        Animator.unwatchVBlank(wPrior)
                        scheduler.resetVBlankTimestamp()

                        // Trigger 280ms ease fade-out at t = 6200ms.
                        comp.transitionController.updateTransitionCss("opacity 280ms ease")
                        comp.applyComputedStyle(ComputedStyle(opacity = 1f))
                        comp.applyComputedStyle(ComputedStyle(opacity = 0f))
                        expect(comp.transitionController.hasActiveSoftwareTransition("opacity")).toBe(true)

                        scheduler.driveNativeTick(6200.0)
                        val fadeOutFrame1 = comp.animatedOpacity
                        expect(fadeOutFrame1 > 0.5f && fadeOutFrame1 < 1f).toBe(true)
                        expect(abs(fadeOutFrame1 - 0.03f) > 0.4f).toBe(true)
                        expect(containerImpl.appliedOpacities.last()).toEqual(fadeOutFrame1)

                        // Complete fade-out smoothly.
                        var ts = 6200.0
                        for (i in 1..20) {
                            ts += 16.667
                            scheduler.driveNativeTick(ts)
                        }
                        expect(comp.animatedOpacity).toEqual(0f)
                        expect(containerImpl.appliedOpacities.last()).toEqual(0f)
                        expect(comp.transitionController.hasActiveSoftwareTransition("opacity")).toBe(false)

                        // Now keep a background animation active on the display link, then register a brand-new
                        // watcher + TimedEntry + 280ms fade-out right before a 250ms native frame stall.
                        val bgValues = mutableListOf<Float>()
                        val bgHandle = Animator.animateFloat(
                            from = 0f,
                            to = 100f,
                            durationMs = 1000,
                            timingFunction = CssTimingFunction.LINEAR,
                            onUpdate = { bgValues.add(it) }
                        )
                        scheduler.driveNativeTick(7000.0)
                        scheduler.driveNativeTick(7016.667)

                        val newWatcherDeltas = mutableListOf<Double>()
                        val newWatcherId = Animator.watchVBlank { deltaMs, _, _ ->
                            newWatcherDeltas.add(deltaMs)
                        }
                        val newTimedProgress = mutableListOf<Float>()
                        val newTimedHandle = scheduler.startAnimation(
                            AnimationSpec(durationMs = 200, delayMs = 0, timingFunction = CssTimingFunction.LINEAR),
                            target = null,
                            onUpdate = { newTimedProgress.add(it) }
                        )
                        val concurrentComp = RegressionFadeContainer(factory)
                        concurrentComp.ensureNativeImpl()
                        concurrentComp.transitionController.updateTransitionCss("opacity 280ms linear")
                        concurrentComp.applyComputedStyle(ComputedStyle(opacity = 1f))
                        concurrentComp.applyComputedStyle(ComputedStyle(opacity = 0f))

                        // 250ms stall on the display link: Frame 1 of the new watcher/entry/fade-out must clamp to <= 16.67ms,
                        // while the already-running background animation advances by 250ms.
                        scheduler.driveNativeTickWithFallback(7266.667, 16.667)
                        expect(newWatcherDeltas.size).toBe(1)
                        expect(newWatcherDeltas.first() <= 16.67).toBe(true)
                        expect(newTimedProgress.first() < 0.2f).toBe(true)
                        val concurrentFrame1Alpha = concurrentComp.animatedOpacity
                        expect(concurrentFrame1Alpha > 0.85f && concurrentFrame1Alpha < 1f).toBe(true)
                        expect(bgValues.last() > 25f).toBe(true)

                        // Frame 2 receives normal delta; finish transition smoothly to 0.0f.
                        scheduler.driveNativeTick(7283.334)
                        expect(newWatcherDeltas[1] <= 16.67).toBe(true)
                        var ts2 = 7283.334
                        for (i in 1..20) {
                            ts2 += 16.667
                            scheduler.driveNativeTick(ts2)
                        }
                        expect(concurrentComp.animatedOpacity).toEqual(0f)

                        Animator.unwatchVBlank(newWatcherId)
                        newTimedHandle.cancel()
                        bgHandle.cancel()
                    } finally {
                        Animator.cancelAllAnimations()
                        Animator.customScheduler = null
                        scheduler.dispose()
                    }
                }
            }
            expect(report.allPassed).toBe(true)
        }

        it("keeps computedStyleFrameSeq consistent so queued style reconciliation does not overwrite mid-transition opacity") {
            GenericUiThreading.customDispatcherOverride = DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true)
            val scheduler = RegressionVBlankScheduler(refreshRateHz = 60.0)
            Animator.customScheduler = scheduler
            try {
                val containerImpl = RegressionContainerNativeImpl()
                val factory = RegressionNativeFactory(containerImpl)
                val comp = RegressionFadeContainer(factory)
                comp.ensureNativeImpl()

                val specs = listOf(
                    CssTransitionSpec.parseList("opacity 200ms linear").first()
                )
                val startStyle = ComputedStyle(
                    opacity = 0f,
                    backgroundColor = RgbaColor(10, 20, 30, 255),
                    transitions = specs
                )
                val targetStyle = ComputedStyle(
                    opacity = 1f,
                    backgroundColor = RgbaColor(10, 20, 30, 255),
                    transitions = specs
                )
                val reconciledStyle = ComputedStyle(
                    opacity = 1f,
                    backgroundColor = RgbaColor(40, 50, 60, 255),
                    width = CssLength.px(180f),
                    transitions = specs
                )

                comp.applyComputedStyle(startStyle)
                comp.applyComputedStyle(targetStyle)
                containerImpl.appliedOpacities.clear()

                // Run both a queued style apply and a transition step on the logic thread before UI flush.
                GenericUiThreading.runOnLogic {
                    comp.applyComputedStyle(reconciledStyle)
                    comp.transitionController.step(50f)
                }

                // After UI queue drains, the stale reconciliation frame must NOT overwrite 0.25f with 1.0f.
                expect(containerImpl.appliedOpacities.isNotEmpty()).toBe(true)
                expect(abs(containerImpl.appliedOpacities.last() - 0.25f) < 0.01f).toBe(true)

                // A subsequent style reconciliation while the software opacity transition is active
                // also preserves the current animated opacity instead of snapping to target 1.0f.
                GenericUiThreading.runOnLogic {
                    comp.applyComputedStyle(
                        reconciledStyle.copy(backgroundColor = RgbaColor(70, 80, 90, 255))
                    )
                }
                expect(abs(containerImpl.appliedOpacities.last() - 0.25f) < 0.01f).toBe(true)
            } finally {
                Animator.cancelAllAnimations()
                scheduler.dispose()
                GenericUiThreading.customDispatcherOverride = null
            }
        }

        it("preserves 100% deterministic stepFrame and advanceTimeBy virtual-clock behavior") {
            val scheduler = RegressionVBlankScheduler(refreshRateHz = 60.0)
            Animator.customScheduler = scheduler
            try {
                val watcherDeltas = mutableListOf<Double>()
                val watcherTimestamps = mutableListOf<Double>()
                val watcherId = Animator.watchVBlank { deltaMs, tsMs, _ ->
                    watcherDeltas.add(deltaMs)
                    watcherTimestamps.add(tsMs)
                }

                val values = mutableListOf<Float>()
                var completed = false
                val handle = Animator.animateFloat(
                    from = 0f,
                    to = 200f,
                    durationMs = 200,
                    timingFunction = CssTimingFunction.LINEAR,
                    onUpdate = { values.add(it) },
                    onComplete = { cancelled -> completed = !cancelled }
                )

                // Virtual-clock stepFrame must deliver exact 50.0ms without clamping to 16.67ms.
                scheduler.stepFrame(50.0)
                expect(watcherDeltas).toEqual(listOf(50.0))
                expect(watcherTimestamps).toEqual(listOf(50.0))
                expect(abs(values.last() - 50f) < 0.01f).toBe(true)
                expect(completed).toBe(false)

                // advanceTimeBy(100.0) steps deterministic slices (16.0ms slices -> 6*16 + 4 = 100ms).
                scheduler.advanceTimeBy(100.0)
                expect(abs(values.last() - 150f) < 0.01f).toBe(true)
                expect(completed).toBe(false)

                // Remaining 50.0ms completes the 200ms animation cleanly.
                scheduler.stepFrame(50.0)
                expect(values.last()).toEqual(200f)
                expect(completed).toBe(true)
                expect(handle.isRunning).toBe(false)

                Animator.unwatchVBlank(watcherId)
            } finally {
                Animator.cancelAllAnimations()
                scheduler.dispose()
            }
        }
    }
