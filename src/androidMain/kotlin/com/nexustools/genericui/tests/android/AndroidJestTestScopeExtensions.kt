package com.nexustools.genericui.tests.android

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestTestScope

/**
 * Helper object exposing Android Robolectric context and view materialization utilities
 * backed by [RoboElectricRunner] without requiring tests to import `org.robolectric.*`
 * or [RoboElectricRunner] directly.
 */
object AndroidJestTestSupport {

    internal fun resolveRunner(scope: JestTestScope? = null): RoboElectricRunner =
        (scope?.runnerImpl as? RoboElectricRunner)
            ?: (JestElectricNativeRegistry.current() as? RoboElectricRunner)
            ?: error("AndroidJestTestSupport requires an active RoboElectricRunner.")

    fun androidApplicationContext(scope: JestTestScope? = null): Context =
        resolveRunner(scope).context.application

    fun androidActivity(scope: JestTestScope? = null): Activity =
        resolveRunner(scope).context.activity

    fun androidRootContainer(scope: JestTestScope? = null): FrameLayout =
        resolveRunner(scope).context.rootContainer

    fun materializeAndroidView(
        app: Application? = null,
        widthPx: Int? = null,
        heightPx: Int? = null,
        scope: JestTestScope? = null
    ): View? {
        val runner = resolveRunner(scope)
        return runner.materializeAndroidViewHierarchy(
            app = app ?: runner.resolveActiveApplication(),
            widthPx = widthPx ?: runner.viewportWidthPx,
            heightPx = heightPx ?: runner.viewportHeightPx
        )
    }
}

/**
 * Returns the active Robolectric Android [Context] for this test scope.
 */
fun JestTestScope.androidApplicationContext(): Context =
    AndroidJestTestSupport.androidApplicationContext(this)

/**
 * Returns the hosted Robolectric [Activity] for this test scope.
 */
fun JestTestScope.androidActivity(): Activity =
    AndroidJestTestSupport.androidActivity(this)

/**
 * Returns the hosted Android root [FrameLayout] container for this test scope.
 */
fun JestTestScope.androidRootContainer(): FrameLayout =
    AndroidJestTestSupport.androidRootContainer(this)

/**
 * Materializes and attaches the Android [View] hierarchy for [app] (or the active application)
 * at the given pixel dimensions.
 */
fun JestTestScope.materializeAndroidView(
    app: Application? = null,
    widthPx: Int? = null,
    heightPx: Int? = null
): View? = AndroidJestTestSupport.materializeAndroidView(
    app = app,
    widthPx = widthPx,
    heightPx = heightPx,
    scope = this
)
