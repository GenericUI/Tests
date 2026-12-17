package com.nexustools.genericui.tests.android

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.app.Dialog
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.ContentProvider
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Choreographer
import java.time.Duration
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowViewRootImpl

/**
 * Robolectric-free public host test kit exposing Android Robolectric environment, controller,
 * looper, shadow, and system-service primitives without leaking `org.robolectric.*` types in any
 * public signature.
 */
object AndroidHostTestKit {

    fun application(): Application = RuntimeEnvironment.getApplication()

    fun setQualifiers(qualifiers: String) {
        RuntimeEnvironment.setQualifiers(qualifiers)
    }

    fun dispatchWindowResized(activity: Activity) {
        val viewRoot = activity.window?.decorView?.parent ?: return
        Shadow.extract<ShadowViewRootImpl>(viewRoot).callDispatchResized()
    }

    fun <T : Activity> buildActivity(
        cls: Class<T>,
        intent: Intent? = null
    ): AndroidActivityController<T> = AndroidActivityController(
        if (intent != null) Robolectric.buildActivity(cls, intent) else Robolectric.buildActivity(cls)
    )

    fun <T : Service> buildService(
        cls: Class<T>,
        intent: Intent? = null
    ): AndroidServiceController<T> = AndroidServiceController(
        if (intent != null) Robolectric.buildService(cls, intent) else Robolectric.buildService(cls)
    )

    fun idleMainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    fun idleLooper(looper: Looper) {
        Shadows.shadowOf(looper).idle()
    }

    fun idleLooperFor(looper: Looper, durationMs: Long) {
        Shadows.shadowOf(looper).idleFor(Duration.ofMillis(durationMs))
    }

    fun pauseMainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).pause()
    }

    fun pauseLooper(looper: Looper) {
        Shadows.shadowOf(looper).pause()
    }

    fun setChoreographerPaused(paused: Boolean) {
        ShadowChoreographer.setPaused(paused)
        if (paused && Build.VERSION.SDK_INT >= 37) {
            primePausedChoreographerLastFrameTime()
        }
    }

    private fun primePausedChoreographerLastFrameTime() {
        try {
            if (Looper.myLooper() == null) return
            val choreographer = Choreographer.getInstance()
            val nowNanos = SystemClock.uptimeMillis() * 1_000_000L
            val field = Choreographer::class.java.getDeclaredField("mLastFrameTimeNanos")
            field.isAccessible = true
            if (field.getLong(choreographer) < nowNanos) {
                field.setLong(choreographer, nowNanos)
            }
        } catch (e: ReflectiveOperationException) {
            System.err.println("[AndroidHostTestKit] Unable to prime Choreographer frame time: ${e.message}")
        } catch (e: SecurityException) {
            System.err.println("[AndroidHostTestKit] Unable to prime Choreographer frame time: ${e.message}")
        }
    }

    fun resetChoreographer() {
        ShadowChoreographer.reset()
    }

    fun nextStartedActivity(app: Application = application()): Intent? =
        Shadows.shadowOf(app).nextStartedActivity

    fun peekNextStartedActivity(app: Application = application()): Intent? =
        Shadows.shadowOf(app).peekNextStartedActivity()

    fun nextStartedService(app: Application = application()): Intent? =
        Shadows.shadowOf(app).nextStartedService

    fun clearStartedServices(app: Application = application()) {
        Shadows.shadowOf(app).clearStartedServices()
    }

    fun grantPermissions(app: Application = application(), vararg permissions: String) {
        Shadows.shadowOf(app).grantPermissions(*permissions)
    }

    fun denyPermissions(app: Application = application(), vararg permissions: String) {
        Shadows.shadowOf(app).denyPermissions(*permissions)
    }

    fun setSystemFeature(pm: PackageManager, feature: String, supported: Boolean) {
        Shadows.shadowOf(pm).setSystemFeature(feature, supported)
    }

    fun getMutablePackageInfo(pm: PackageManager, packageName: String): PackageInfo =
        Shadows.shadowOf(pm).getInternalMutablePackageInfo(packageName)

    fun addOrUpdateActivity(pm: PackageManager, activityInfo: ActivityInfo) {
        Shadows.shadowOf(pm).addOrUpdateActivity(activityInfo)
    }

    fun addIntentFilterForActivity(
        pm: PackageManager,
        componentName: ComponentName,
        filter: IntentFilter
    ) {
        Shadows.shadowOf(pm).addIntentFilterForActivity(componentName, filter)
    }

    fun isServiceStoppedBySelf(service: Service): Boolean =
        Shadows.shadowOf(service).isStoppedBySelf

    fun lastForegroundNotification(service: Service): Notification? =
        Shadows.shadowOf(service).lastForegroundNotification

    fun lastForegroundNotificationId(service: Service): Int =
        Shadows.shadowOf(service).lastForegroundNotificationId

    fun setServiceThrowInStartForeground(service: Service, throwable: Throwable?) {
        val ex = when (throwable) {
            null -> null
            is Exception -> throwable
            else -> RuntimeException(throwable)
        }
        Shadows.shadowOf(service).setThrowInStartForeground(ex)
    }

    fun allNotifications(nm: NotificationManager): List<Notification> =
        Shadows.shadowOf(nm).allNotifications

    fun getNotification(nm: NotificationManager, id: Int): Notification? =
        Shadows.shadowOf(nm).getNotification(id)

    fun cancelAllNotifications(nm: NotificationManager) {
        nm.cancelAll()
    }

    fun savedIntent(pi: PendingIntent): Intent? =
        Shadows.shadowOf(pi).savedIntent

    fun isBroadcastPendingIntent(pi: PendingIntent): Boolean =
        Shadows.shadowOf(pi).isBroadcast

    fun latestDialog(): Dialog? =
        ShadowDialog.getLatestDialog()

    fun isDialogCancelable(dialog: Dialog): Boolean =
        Shadows.shadowOf(dialog).isCancelable

    fun isDialogCancelableOnTouchOutside(dialog: Dialog): Boolean =
        Shadows.shadowOf(dialog).isCancelableOnTouchOutside

    fun registerContentProvider(authority: String, provider: ContentProvider) {
        ShadowContentResolver.registerProviderInternal(authority, provider)
    }

    fun createNetworkCapabilities(
        transports: IntArray = intArrayOf(),
        capabilities: IntArray = intArrayOf(),
        removedCapabilities: IntArray = intArrayOf()
    ): NetworkCapabilities {
        val nc = ShadowNetworkCapabilities.newInstance()
        val shadow = Shadows.shadowOf(nc)
        for (t in transports) {
            shadow.addTransportType(t)
        }
        for (c in capabilities) {
            shadow.addCapability(c)
        }
        for (rc in removedCapabilities) {
            shadow.removeCapability(rc)
        }
        return nc
    }

    fun setNetworkCapabilities(
        cm: ConnectivityManager,
        network: Network?,
        capabilities: NetworkCapabilities?
    ) {
        Shadows.shadowOf(cm).setNetworkCapabilities(network, capabilities)
    }

    fun setRunningAppProcesses(
        am: ActivityManager,
        processes: List<ActivityManager.RunningAppProcessInfo>
    ) {
        Shadows.shadowOf(am).setProcesses(processes)
    }

    fun setIgnoringBatteryOptimizations(
        pm: PowerManager,
        packageName: String,
        ignoring: Boolean
    ) {
        Shadows.shadowOf(pm).setIgnoringBatteryOptimizations(packageName, ignoring)
    }
}
