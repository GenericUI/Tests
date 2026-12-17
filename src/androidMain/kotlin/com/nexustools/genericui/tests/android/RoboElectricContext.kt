package com.nexustools.genericui.tests.android

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.app.NotificationManager
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.ConnectivityManager
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.tests.RoboElectricPlatformBridge
import java.time.Duration
import kotlin.math.roundToInt
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowApplication
import org.robolectric.shadows.ShadowConnectivityManager
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowNotificationManager
import org.robolectric.shadows.ShadowPackageManager
import org.robolectric.shadows.ShadowResources
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers

/**
 * Typed Robolectric runtime context exposed to Android tests via [JestTestScope.roboElectric]
 * and [withRoboElectric], and implementing the cross-platform [RoboElectricPlatformBridge].
 */
class RoboElectricContext(
    internal val runner: RoboElectricRunner
) : RoboElectricPlatformBridge {

    val application: Application
        get() = RuntimeEnvironment.getApplication()
            ?: error("Robolectric Application is not initialized. Ensure RoboElectricRunner is running inside AndroidSandbox.")

    val activityController: ActivityController<Activity>
        get() = runner.ensureHostedActivityController()

    val activity: Activity
        get() = activityController.get()

    val rootContainer: FrameLayout
        get() = runner.ensureHostedRootContainer()

    val shadowApplication: ShadowApplication
        get() = Shadows.shadowOf(application)

    val shadowMainLooper: ShadowLooper
        get() = Shadows.shadowOf(Looper.getMainLooper())

    val shadowPackageManager: ShadowPackageManager
        get() = Shadows.shadowOf(application.packageManager)

    val shadowResources: ShadowResources
        get() = Shadows.shadowOf(application.resources)

    val shadowContentResolver: ShadowContentResolver
        get() = Shadows.shadowOf(application.contentResolver)

    val shadowConnectivityManager: ShadowConnectivityManager
        get() = Shadows.shadowOf(
            application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        )

    val shadowNotificationManager: ShadowNotificationManager
        get() = Shadows.shadowOf(
            application.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        )

    fun <A : Activity> buildActivity(cls: Class<A>, intent: Intent? = null): ActivityController<A> =
        if (intent != null) {
            Robolectric.buildActivity(cls, intent)
        } else {
            Robolectric.buildActivity(cls)
        }

    override fun recreateActivity() {
        val controller = activityController
        controller.recreate()
        val recreated = controller.get()
        val newRoot = FrameLayout(recreated)
        val existingWindowView = runner.hostedWindowView
        if (existingWindowView != null) {
            (existingWindowView.parent as? ViewGroup)?.removeView(existingWindowView)
            newRoot.addView(
                existingWindowView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        recreated.setContentView(newRoot)
        runner.hostedRootContainer = newRoot
        runner.layoutHostedRoot()
        idleMainLooper(0L)
    }

    override fun idleMainLooper(durationMs: Long) {
        val looperShadow = shadowMainLooper
        if (durationMs > 0L) {
            looperShadow.idleFor(Duration.ofMillis(durationMs))
        }
        looperShadow.idle()
    }

    fun runPausedLooper(block: () -> Unit) {
        shadowMainLooper.runPaused(Runnable { block() })
    }

    override fun setQualifiers(qualifiers: String) {
        RuntimeEnvironment.setQualifiers(qualifiers)
        syncActivityResourcesFromApplication()
        runner.layoutHostedRoot()
        idleMainLooper(0L)
    }

    override fun setNightMode(dark: Boolean) {
        RuntimeEnvironment.setQualifiers(if (dark) "+night" else "+notnight")
        (application.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.let { uiMode ->
            @Suppress("DEPRECATION")
            uiMode.nightMode = if (dark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
        }
        val mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
        SystemThemeDetector.overrideDetectedTheme = mode
        SystemThemeDetector.fallbackSystemTheme = mode
        runner.resolveActiveApplication()?.setThemeMode(mode)
        SystemThemeDetector.notifySystemThemeChanged(mode)
        syncActivityResourcesFromApplication()
        runner.layoutHostedRoot()
        idleMainLooper(0L)
    }

    override fun setDisplayMetrics(widthDp: Int, heightDp: Int, densityDpi: Int) {
        val wDp = widthDp.coerceAtLeast(1)
        val hDp = heightDp.coerceAtLeast(1)
        val dpi = densityDpi.coerceAtLeast(120)
        val orient = if (wDp > hDp) "land" else "port"
        RuntimeEnvironment.setQualifiers("+w${wDp}dp-h${hDp}dp-$orient-${dpi}dpi")
        val density = dpi / 160f
        runner.viewportWidthPx = (wDp * density).roundToInt().coerceAtLeast(1)
        runner.viewportHeightPx = (hDp * density).roundToInt().coerceAtLeast(1)
        syncActivityResourcesFromApplication()
        runner.layoutHostedRoot()
        idleMainLooper(0L)
    }

    fun getNextStartedActivity(): Intent? = shadowApplication.nextStartedActivity

    fun getNextStartedService(): Intent? = shadowApplication.nextStartedService

    fun getBroadcastIntents(): List<Intent> = shadowApplication.broadcastIntents

    override fun grantPermissions(vararg permissions: String) {
        shadowApplication.grantPermissions(*permissions)
    }

    override fun denyPermissions(vararg permissions: String) {
        shadowApplication.denyPermissions(*permissions)
    }

    fun getShownToasts(): List<Toast> = shadowApplication.shownToasts

    fun getLatestAlertDialog(): AlertDialog? = ShadowAlertDialog.getLatestAlertDialog()

    fun dumpViewHierarchy(): String {
        val root: View = runner.hostedRootContainer
            ?: runner.hostedActivityController?.get()?.window?.decorView
            ?: return ""
        val sb = StringBuilder()
        appendViewTree(root, 0, sb)
        return sb.toString().trimEnd()
    }

    fun renderActivityBitmap(
        widthPx: Int = runner.viewportWidthPx,
        heightPx: Int = runner.viewportHeightPx
    ): Bitmap? {
        val targetW = widthPx.coerceAtLeast(1)
        val targetH = heightPx.coerceAtLeast(1)
        runner.viewportWidthPx = targetW
        runner.viewportHeightPx = targetH
        val targetView: View = runner.hostedRootContainer
            ?: runner.hostedActivityController?.get()?.window?.decorView
            ?: runner.ensureHostedRootContainer()
        val wSpec = View.MeasureSpec.makeMeasureSpec(targetW, View.MeasureSpec.EXACTLY)
        val hSpec = View.MeasureSpec.makeMeasureSpec(targetH, View.MeasureSpec.EXACTLY)
        targetView.measure(wSpec, hSpec)
        targetView.layout(0, 0, targetW, targetH)
        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (targetView.background == null && runner.hostedWindowView?.background == null) {
            val currentApp = runner.resolveActiveApplication()
            val isDark = currentApp?.getResolvedTheme() == ThemeMode.DARK
            val bg = currentApp?.getThemeConfig()?.resolveEffectiveColors(isDark)?.background
                ?: if (isDark) RgbaColor(18, 18, 20) else RgbaColor(248, 249, 250)
            canvas.drawColor(Color.argb(255, bg.r, bg.g, bg.b))
        }
        targetView.draw(canvas)
        return bmp
    }

    override fun getNextStartedActivityAction(): String? = getNextStartedActivity()?.action

    override fun getNextStartedServiceAction(): String? =
        getNextStartedService()?.component?.className ?: getNextStartedService()?.action

    override fun hasLatestAlertDialog(): Boolean = getLatestAlertDialog() != null

    override fun getLatestAlertDialogTitle(): String? {
        val dialog = getLatestAlertDialog() ?: return null
        try {
            val shadowTitle = Shadows.shadowOf(dialog).title?.toString()
            if (!shadowTitle.isNullOrEmpty()) return shadowTitle
        } catch (e: RuntimeException) {
            System.err.println("[RoboElectricContext] Failed reading shadow dialog title: ${e.message}")
        }
        try {
            val titleId = dialog.context.resources.getIdentifier("alertTitle", "id", "android")
            if (titleId != 0) {
                val tv = dialog.findViewById<TextView>(titleId)
                val txt = tv?.text?.toString()
                if (!txt.isNullOrEmpty()) return txt
            }
        } catch (e: RuntimeException) {
            System.err.println("[RoboElectricContext] Failed reading alertTitle view: ${e.message}")
        }
        try {
            val mAlert = ReflectionHelpers.getField<Any?>(dialog, "mAlert")
            val mTitle = mAlert?.let { ReflectionHelpers.getField<CharSequence?>(it, "mTitle") }?.toString()
            if (!mTitle.isNullOrEmpty()) return mTitle
        } catch (e: RuntimeException) {
            System.err.println("[RoboElectricContext] Failed reading mAlert.mTitle reflectively: ${e.message}")
        }
        return null
    }

    override fun clearRecordedState() {
        resetStep("ShadowToast.reset") { ShadowToast.reset() }
        resetStep("ShadowAlertDialog.reset") { ShadowAlertDialog.reset() }
        resetStep("ShadowDialog.reset") { ShadowDialog.reset() }
        resetStep("shadowApplication.clearRecordedIntents") {
            shadowApplication.clearNextStartedActivities()
            shadowApplication.clearStartedServices()
            shadowApplication.clearBroadcastIntents()
        }
    }

    private inline fun resetStep(label: String, action: () -> Unit) {
        try {
            action()
        } catch (e: Exception) {
            System.err.println("[RoboElectricContext] $label failed: ${e::class.simpleName}: ${e.message}")
        }
    }

    override fun getBroadcastActions(): List<String> = getBroadcastIntents().mapNotNull { it.action }

    override fun getShownToastMessages(): List<String> {
        val toasts = getShownToasts()
        if (toasts.isEmpty()) return emptyList()
        val latest = ShadowToast.getLatestToast()
        val latestText = ShadowToast.getTextOfLatestToast()
        return toasts.mapNotNull { toast ->
            extractToastText(toast, if (toast === latest) latestText else null)
        }
    }

    override fun dumpNativeViewTree(): String = dumpViewHierarchy()

    private fun syncActivityResourcesFromApplication() {
        val hostedActivity = runner.hostedActivityController?.get() ?: return
        val appRes = application.resources
        @Suppress("DEPRECATION")
        hostedActivity.resources.updateConfiguration(appRes.configuration, appRes.displayMetrics)
    }

    private fun extractToastText(toast: Toast, latestFallback: String?): String? {
        val viewText = toast.view?.let { findFirstTextViewText(it) }
        if (!viewText.isNullOrEmpty()) return viewText
        val shadowText = try {
            ReflectionHelpers.getField<String?>(Shadows.shadowOf(toast), "text")
        } catch (_: Throwable) {
            null
        }
        if (!shadowText.isNullOrEmpty()) return shadowText
        return latestFallback
    }

    private fun findFirstTextViewText(view: View): String? {
        if (view is TextView) {
            val txt = view.text?.toString()
            if (!txt.isNullOrEmpty()) return txt
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findFirstTextViewText(view.getChildAt(i))
                if (!found.isNullOrEmpty()) return found
            }
        }
        return null
    }

    private fun appendViewTree(view: View, depth: Int, sb: StringBuilder) {
        for (i in 0 until depth) {
            sb.append("  ")
        }
        sb.append(view.javaClass.simpleName.ifEmpty { view.javaClass.name })
        if (view.id != View.NO_ID) {
            val resName = try {
                view.resources.getResourceEntryName(view.id)
            } catch (_: Throwable) {
                view.id.toString()
            }
            sb.append("#").append(resName)
        }
        val visLabel = when (view.visibility) {
            View.VISIBLE -> "VISIBLE"
            View.INVISIBLE -> "INVISIBLE"
            View.GONE -> "GONE"
            else -> view.visibility.toString()
        }
        sb.append(" [").append(visLabel)
        sb.append(" bounds=(").append(view.left).append(',').append(view.top)
            .append(',').append(view.right).append(',').append(view.bottom).append(")]")
        if (view is TextView) {
            val txt = view.text?.toString().orEmpty()
            if (txt.isNotEmpty()) {
                sb.append(" text=\"").append(txt).append('"')
            }
        }
        sb.append('\n')
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                appendViewTree(view.getChildAt(i), depth + 1, sb)
            }
        }
    }
}
