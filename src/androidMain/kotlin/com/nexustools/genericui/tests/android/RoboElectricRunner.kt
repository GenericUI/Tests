package com.nexustools.genericui.tests.android

import android.app.Activity
import android.graphics.Bitmap
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.FrameLayout
import com.nexustools.genericui.android.AndroidBaseNativeImpl
import com.nexustools.genericui.android.AndroidFrameClockProvider
import com.nexustools.genericui.android.AndroidNativeFactory
import com.nexustools.genericui.android.AndroidPreferenceStoreImpl
import com.nexustools.genericui.android.AndroidViewHandle
import com.nexustools.genericui.android.AndroidWindowImpl
import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageColorSpace
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.tests.RoboElectricPlatformBridge
import com.nexustools.genericui.tests.mobile.MobileSharedRunnerNativeImpl
import com.nexustools.genericui.threading.GenericUiThreading
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast

/**
 * Canonical Android Robolectric runner implementation of `JestElectricRunnerNativeImpl`,
 * powered by [RobolectricJestSandbox] / [RoboElectricBootstrapMain] to execute tests against
 * real Android `View` hierarchies, attached `Activity`/`Window` roots, `Bitmap`/`Canvas`
 * rasterization, Robolectric shadows, and the main Android `Looper`.
 */
open class RoboElectricRunner(
    val config: RobolectricSandboxConfig = RobolectricSandboxConfig()
) : MobileSharedRunnerNativeImpl(
    factoryProvider = { AndroidNativeFactory() },
    expectedTarget = BackendTarget.Android
) {
    val usesRobolectricSandbox: Boolean = true
    val usesRoboElectricRunner: Boolean = true

    var viewportWidthPx: Int = 1080
    var viewportHeightPx: Int = 2400

    val context: RoboElectricContext by lazy { RoboElectricContext(this) }

    override val roboElectricPlatformBridge: RoboElectricPlatformBridge?
        get() = if (isRobolectricRuntimeActive()) context else null

    internal fun isRobolectricRuntimeActive(): Boolean = try {
        RobolectricJestSandbox.isInsideSandbox() && RuntimeEnvironment.getApplication() != null
    } catch (_: Throwable) {
        false
    }

    internal var hostedActivityController: ActivityController<Activity>? = null
    internal var hostedRootContainer: FrameLayout? = null
    internal var hostedWindowView: View? = null

    override val backendTarget: BackendTarget
        get() = BackendTarget.Android

    override val backendName: String
        get() = "android-robolectric"

    private fun invokeOptionalProvider(className: String, methodName: String) {
        try {
            val cls = Class.forName(className)
            val instance = cls.getField("INSTANCE").get(null)
            val method = cls.getMethod(methodName)
            method.invoke(instance)
        } catch (_: ClassNotFoundException) {
            return
        } catch (e: ReflectiveOperationException) {
            System.err.println("[RoboElectricRunner] Optional provider $className.$methodName failed: ${e.message}")
        }
    }

    override fun ensureBackendInitialized() {
        val appCtx = try {
            RuntimeEnvironment.getApplication()
        } catch (_: Throwable) {
            null
        }
        if (appCtx != null) {
            if (AndroidViewHandle.activeContext == null) {
                AndroidViewHandle.activeContext = appCtx
            }
            if (AndroidPreferenceStoreImpl.applicationContext == null) {
                AndroidPreferenceStoreImpl.applicationContext = appCtx
            }
        }
        if (GenericUI.activeFactory?.backendTarget != BackendTarget.Android) {
            GenericUI.initialize(AndroidNativeFactory())
        }
        if (isRobolectricRuntimeActive()) {
            AndroidFrameClockProvider.installHostEnvironmentDefaultClock(RobolectricPacedAndroidFrameClock())
        }
        invokeOptionalProvider("com.nexustools.genericui.ext.gpu.mobile.MobileGpuProvider", "install")
        invokeOptionalProvider("com.nexustools.genericui.ext.imageprocessing.context2d.SystemGpuImageBuffer", "installFactory")
        invokeOptionalProvider("com.nexustools.genericui.ext.canvas2d.mobile.MobileCanvas2DProvider", "install")
        invokeOptionalProvider("com.nexustools.genericui.ext.canvas3d.mobile.MobileCanvas3DProvider", "install")
        invokeOptionalProvider("com.nexustools.genericui.android.AndroidMediaProvider", "install")
        invokeOptionalProvider("com.nexustools.genericui.ext.mediacontrols.android.AndroidMediaControlsProvider", "register")
        ensureAppDescriptorProvidersInstalled(System.getProperty("genericui.appDescriptorClass")?.trim())
    }

    override fun launchVisualWindowForApp(app: Application, suiteName: String) {
        super.launchVisualWindowForApp(app, suiteName)
        materializeAndroidViewHierarchy(app)
        pumpUiEvents(32L)
    }

    internal fun resolveActiveApplication(): Application? = activeApp ?: Application.current

    internal fun ensureHostedActivityController(): ActivityController<Activity> {
        hostedActivityController?.let { return it }
        val ctrl = Robolectric.buildActivity(Activity::class.java).setup()
        hostedActivityController = ctrl
        if (hostedRootContainer == null) {
            val container = FrameLayout(ctrl.get())
            ctrl.get().setContentView(container)
            hostedRootContainer = container
        }
        return ctrl
    }

    internal fun ensureHostedRootContainer(): FrameLayout {
        hostedRootContainer?.let { return it }
        val ctrl = ensureHostedActivityController()
        return hostedRootContainer ?: FrameLayout(ctrl.get()).also { container ->
            hostedRootContainer = container
            ctrl.get().setContentView(container)
        }
    }

    /**
     * Ensures the root Android [View] hierarchy is materialized, attached to a Robolectric
     * [Activity] window when possible, and measured/laid out at `[widthPx] x [heightPx]`.
     */
    fun materializeAndroidViewHierarchy(
        app: Application? = activeApp,
        widthPx: Int = viewportWidthPx,
        heightPx: Int = viewportHeightPx
    ): View? {
        viewportWidthPx = widthPx.coerceAtLeast(1)
        viewportHeightPx = heightPx.coerceAtLeast(1)
        val ctx = AndroidViewHandle.activeContext
            ?: try {
                RuntimeEnvironment.getApplication()?.also {
                    AndroidViewHandle.activeContext = it
                }
            } catch (_: Throwable) {
                null
            }
            ?: return null
        val targetApp = app ?: activeApp ?: return null
        if (targetApp.appNativeImpl == null || targetApp.mainWindow.nativeImpl == null) {
            targetApp.run(GenericUI.requireFactory())
        }
        targetApp.mainWindow.fragmentContainer?.ensureActiveFragmentStartedAndResumed()
        (targetApp as? FragmentApplication)?.rootFragmentContainer?.ensureActiveFragmentStartedAndResumed()
        val windowImpl = targetApp.mainWindow.ensureNativeImpl() as? AndroidWindowImpl ?: return null
        val view = windowImpl.ensureAndroidView(ctx) ?: return null

        val root = hostedRootContainer ?: run {
            val activityCtrl = hostedActivityController ?: try {
                Robolectric.buildActivity(Activity::class.java).setup()
            } catch (_: Throwable) {
                null
            }?.also { hostedActivityController = it }
            val hostCtx = activityCtrl?.get() ?: ctx
            FrameLayout(hostCtx).also { container ->
                hostedRootContainer = container
                activityCtrl?.get()?.setContentView(container)
            }
        }

        if (view.parent !== root) {
            (view.parent as? ViewGroup)?.removeView(view)
            root.removeAllViews()
            root.addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        hostedWindowView = view
        idleAndroidMainLooper(0L)
        layoutHostedRoot()
        idleAndroidMainLooper(16L)
        layoutHostedRoot()
        return view
    }

    /**
     * Captures the real Android View tree rasterization via [View.draw] into a [Bitmap] when running
     * inside [RobolectricJestSandbox].
     */
    fun renderHostedAndroidBitmap(
        widthPx: Int = viewportWidthPx,
        heightPx: Int = viewportHeightPx
    ): Bitmap? {
        if (hostedRootContainer == null) {
            materializeAndroidViewHierarchy(activeApp, widthPx, heightPx) ?: return null
        }
        return context.renderActivityBitmap(widthPx, heightPx)
    }

    override fun captureScreenshot(
        app: Application?,
        width: Int,
        height: Int
    ): ImageBuffer? {
        val bmp = captureAppBitmap(app, width, height) ?: return null
        return try {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val rgba = ByteArray(w * h * 4)
            for (i in pixels.indices) {
                val argb = pixels[i]
                val off = i * 4
                rgba[off] = ((argb ushr 16) and 0xFF).toByte()
                rgba[off + 1] = ((argb ushr 8) and 0xFF).toByte()
                rgba[off + 2] = (argb and 0xFF).toByte()
                rgba[off + 3] = ((argb ushr 24) and 0xFF).toByte()
            }
            ImageBuffer(
                width = w,
                height = h,
                pixelFormat = PixelFormat.RGBA_8888,
                colorSpace = ImageColorSpace.SRGB,
                bytes = rgba
            )
        } finally {
            bmp.recycle()
        }
    }

    override fun captureScreenshotPng(
        app: Application?,
        width: Int,
        height: Int
    ): ByteArray? {
        val bmp = captureAppBitmap(app, width, height) ?: return null
        return try {
            val baos = ByteArrayOutputStream()
            if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)) return null
            baos.toByteArray()
        } finally {
            bmp.recycle()
        }
    }

    private fun captureAppBitmap(
        app: Application?,
        width: Int,
        height: Int
    ): Bitmap? {
        val targetApp = prepareAppForScreenshot(app, pumpMs = 0L) ?: return null
        val targetW = if (width > 0) width else viewportWidthPx
        val targetH = if (height > 0) height else viewportHeightPx
        materializeAndroidViewHierarchy(targetApp, targetW, targetH) ?: return null
        pumpUiEvents(16L)
        return renderHostedAndroidBitmap(targetW, targetH)
    }

    internal fun layoutHostedRoot() {
        val root = hostedRootContainer ?: return
        val wSpec = View.MeasureSpec.makeMeasureSpec(viewportWidthPx, View.MeasureSpec.EXACTLY)
        val hSpec = View.MeasureSpec.makeMeasureSpec(viewportHeightPx, View.MeasureSpec.EXACTLY)
        root.measure(wSpec, hSpec)
        root.layout(0, 0, viewportWidthPx, viewportHeightPx)
    }

    internal fun idleAndroidMainLooper(durationMs: Long) {
        val looper = Looper.getMainLooper() ?: return
        try {
            val shadow = Shadows.shadowOf(looper)
            if (durationMs > 0L) {
                shadow.idleFor(Duration.ofMillis(durationMs))
            }
            shadow.idle()
        } catch (e: RuntimeException) {
            System.err.println("[RoboElectricRunner] idleAndroidMainLooper failed: ${e.message}")
        }
    }

    override fun pumpUiEvents(durationMs: Long) {
        idleAndroidMainLooper(durationMs)
        super.pumpUiEvents(durationMs)
        idleAndroidMainLooper(0L)
        layoutHostedRoot()
    }

    override fun configureDisplay(
        widthPx: Int,
        heightPx: Int,
        densityDpi: Int,
        darkMode: Boolean?
    ) {
        val targetW = widthPx.coerceAtLeast(1)
        val targetH = heightPx.coerceAtLeast(1)
        val dpi = densityDpi.coerceAtLeast(120)
        if (isRobolectricRuntimeActive()) {
            val density = dpi / 160f
            val widthDp = (targetW / density).roundToInt().coerceAtLeast(1)
            val heightDp = (targetH / density).roundToInt().coerceAtLeast(1)
            context.setDisplayMetrics(widthDp, heightDp, dpi)
            viewportWidthPx = targetW
            viewportHeightPx = targetH
            if (darkMode != null) {
                context.setNightMode(darkMode)
            }
            super.configureDisplay(targetW, targetH, dpi, darkMode)
            layoutHostedRoot()
            idleAndroidMainLooper(0L)
        } else {
            viewportWidthPx = targetW
            viewportHeightPx = targetH
            super.configureDisplay(targetW, targetH, dpi, darkMode)
        }
    }

    override fun performNativeClick(component: AbstractComponent): Boolean {
        if (!component.isEnabled || !component.isVisible) return false
        val baseImpl = component.ensureNativeImpl() as? AndroidBaseNativeImpl
        val view = baseImpl?.nativeWidget?.androidView
        if (baseImpl != null && view != null) {
            AndroidViewHandle.runOnMainThread {
                if (component is CheckBox && view !is CompoundButton) {
                    component.isChecked = !component.isChecked
                }
                if (!view.performClick()) {
                    baseImpl.dispatchClick()
                }
            }
            pumpUiEvents(16L)
            return true
        }
        return super.performNativeClick(component)
    }

    override fun closeVisualWindow() {
        hostedRootContainer?.removeAllViews()
        hostedRootContainer = null
        hostedWindowView = null
        try {
            hostedActivityController?.pause()?.stop()?.destroy()
        } catch (e: RuntimeException) {
            System.err.println("[RoboElectricRunner] Failed destroying hosted activity controller: ${e.message}")
        }
        hostedActivityController = null
        super.closeVisualWindow()
    }

    override fun resetPerTestState() {
        resetPerTestAndroidState()
    }

    internal fun resetPerTestAndroidState() {
        closeVisualWindow()
        Animator.cancelAllAnimations()
        AndroidFrameClockProvider.reset()
        UiTimerScheduler.clearAllTimers()
        GenericUiThreading.flushAllQueues()
        resetShadowStep("ShadowToast.reset") { ShadowToast.reset() }
        resetShadowStep("ShadowAlertDialog.reset") { ShadowAlertDialog.reset() }
        resetShadowStep("ShadowDialog.reset") { ShadowDialog.reset() }
        resetShadowStep("ShadowChoreographer.reset") { ShadowChoreographer.reset() }
        resetShadowStep("Application shadow cleanup") {
            RuntimeEnvironment.getApplication()?.let { app ->
                val appShadow = Shadows.shadowOf(app)
                appShadow.clearNextStartedActivities()
                appShadow.clearStartedServices()
                appShadow.clearBroadcastIntents()
            }
        }
        idleAndroidMainLooper(0L)
    }

    private inline fun resetShadowStep(label: String, action: () -> Unit) {
        try {
            action()
        } catch (e: Exception) {
            System.err.println("[RoboElectricRunner] $label failed: ${e::class.simpleName}: ${e.message}")
        }
    }

    companion object {
        private val installedAppDescriptors = ConcurrentHashMap.newKeySet<String>()

        internal fun ensureAppDescriptorProvidersInstalled(descriptorClassName: String?) {
            val normalized = descriptorClassName?.trim().orEmpty()
            if (normalized.isEmpty() || !installedAppDescriptors.add(normalized)) return
            try {
                val cls = Class.forName(normalized)
                val instance = cls.getField("INSTANCE").get(null)
                val descriptor = cls.getMethod("create").invoke(instance)
                    as? GenericUiAppDescriptor
                    ?: return
                descriptor.providerInstallers.forEach { installer -> installer() }
                descriptor.resourceRegistryInstaller?.invoke()
            } catch (_: ClassNotFoundException) {
                return
            } catch (e: ReflectiveOperationException) {
                System.err.println("[RoboElectricRunner] AppDescriptor $normalized installation failed: ${e::class.simpleName}: ${e.message}")
            }
        }
    }
}
