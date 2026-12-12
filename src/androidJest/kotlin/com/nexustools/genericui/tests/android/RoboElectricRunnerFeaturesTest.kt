package com.nexustools.genericui.tests.android

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import android.widget.Toast
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.runner.JestRunConfig
import com.nexustools.knode.jest.runner.JestRunnerEngine
import java.util.function.Supplier

internal class RoboElectricRunnerFeaturesProvider : Supplier<JestSuiteNode> {
    override fun get(): JestSuiteNode = JestElectricRunner.suite(
        suiteName = "RoboElectricRunnerFeaturesTest",
        visualOnWindows = false
    ) {
        it("exposes RoboElectricContext shadows, Activity lifecycle, Looper control, and Bitmap capture via withRoboElectric") {
            withRoboElectric {
                expect(application).toBeNotNull()
                expect(shadowApplication).toBeNotNull()
                expect(shadowMainLooper).toBeNotNull()
                expect(shadowPackageManager).toBeNotNull()
                expect(shadowResources).toBeNotNull()
                expect(shadowContentResolver).toBeNotNull()
                expect(shadowConnectivityManager).toBeNotNull()
                expect(shadowNotificationManager).toBeNotNull()

                val customIntent = Intent("com.nexustools.genericui.TEST_ACTIVITY")
                val customCtrl = buildActivity(Activity::class.java, customIntent).setup()
                val customActivity = customCtrl.get()
                customActivity.setContentView(TextView(customActivity).apply { text = "CustomActivityRoot" })
                expect(customActivity.intent.action).toBe("com.nexustools.genericui.TEST_ACTIVITY")
                customCtrl.pause().stop().destroy()

                var pausedRan = false
                runPausedLooper {
                    Handler(Looper.getMainLooper()).post { pausedRan = true }
                    expect(pausedRan).toBe(false)
                }
                idleMainLooper()
                expect(pausedRan).toBe(true)

                val appCtrl = launchApp(visualOnWindows = false) {
                    val frag = object : Fragment() {
                        override fun onCreate(savedState: FragmentBundle?) {
                            addChild(Text("RoboElectricBitmapProbe").apply { id = "probe-label" })
                        }
                    }
                    FragmentApplication(initialFragment = frag, title = "RoboElectric Probe")
                }
                val bmp = renderActivityBitmap(400, 600)
                expect(bmp).toBeNotNull()
                expect(bmp!!.width).toBe(400)
                expect(bmp.height).toBe(600)
                bmp.recycle()

                val hierarchy = dumpViewHierarchy()
                expect(hierarchy.contains("FrameLayout")).toBe(true)
                expect(dumpNativeViewTree()).toBe(hierarchy)

                recreateActivity()
                expect(activity.isDestroyed).toBe(false)
                appCtrl.destroy()
            }
        }

        it("supports qualifiers, nightMode rotation, display metrics, permissions, intents, toasts, and dialogs") {
            withRoboElectric {
                setDisplayMetrics(widthDp = 840, heightDp = 420, densityDpi = 320)
                val cfg = application.resources.configuration
                expect(cfg.screenWidthDp).toBe(840)
                expect(cfg.screenHeightDp).toBe(420)
                expect(cfg.orientation).toBe(Configuration.ORIENTATION_LANDSCAPE)
                expect(application.resources.displayMetrics.densityDpi).toBe(320)

                setNightMode(true)
                expect(application.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)
                    .toBe(Configuration.UI_MODE_NIGHT_YES)
                expect(runner.resolveActiveApplication()?.getResolvedTheme() ?: ThemeMode.DARK).toBe(ThemeMode.DARK)

                setNightMode(false)
                expect(application.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)
                    .toBe(Configuration.UI_MODE_NIGHT_NO)

                setQualifiers("+w412dp-h915dp-port-xhdpi")
                expect(application.resources.configuration.orientation).toBe(Configuration.ORIENTATION_PORTRAIT)

                grantPermissions(Manifest.permission.CAMERA)
                expect(application.checkSelfPermission(Manifest.permission.CAMERA))
                    .toBe(PackageManager.PERMISSION_GRANTED)
                denyPermissions(Manifest.permission.CAMERA)
                expect(application.checkSelfPermission(Manifest.permission.CAMERA))
                    .toBe(PackageManager.PERMISSION_DENIED)

                application.startActivity(
                    Intent("com.nexustools.genericui.NEXT_SCREEN").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                expect(getNextStartedActivity()?.action).toBe("com.nexustools.genericui.NEXT_SCREEN")

                application.startActivity(
                    Intent("com.nexustools.genericui.BRIDGE_SCREEN").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                expect(getNextStartedActivityAction()).toBe("com.nexustools.genericui.BRIDGE_SCREEN")

                application.sendBroadcast(Intent("com.nexustools.genericui.PING"))
                expect(getBroadcastIntents().any { it.action == "com.nexustools.genericui.PING" }).toBe(true)
                expect(getBroadcastActions()).toContain("com.nexustools.genericui.PING")

                Toast.makeText(application, "Hello RoboElectric", Toast.LENGTH_SHORT).show()
                expect(getShownToasts().isNotEmpty()).toBe(true)
                expect(getShownToastMessages()).toContain("Hello RoboElectric")

                val dialog = AlertDialog.Builder(activity)
                    .setTitle("Confirm")
                    .setMessage("Proceed")
                    .show()
                expect(getLatestAlertDialog()).toBe(dialog)
                dialog.dismiss()
            }
        }

        it("executes RoboElectricJestEnvironment lifecycle and verifies JaCoCo/XML doNotAcquire defaults") {
            expect(RobolectricSandboxConfig.DEFAULT_DO_NOT_ACQUIRE_PACKAGES).toContain("org.jacoco")
            expect(RobolectricSandboxConfig.DEFAULT_DO_NOT_ACQUIRE_PACKAGES).toContain("javax.xml")
            expect(RobolectricSandboxConfig.DEFAULT_DO_NOT_ACQUIRE_PACKAGES).toContain("org.w3c")
            expect(RobolectricSandboxConfig.DEFAULT_DO_NOT_ACQUIRE_PACKAGES).toContain("org.xml")

            val env = RoboElectricJestEnvironment()
            val innerSuite = JestElectricRunner.suite("RoboElectricJestEnvInner", visualOnWindows = false) {
                it("cleans state via RoboElectricJestEnvironment") {
                    expect(isAndroidRoboElectric).toBe(true)
                    roboElectricBridge!!.idleMainLooper(8L)
                }
            }
            val engine = JestRunnerEngine(
                config = JestRunConfig(colors = false, verbose = false),
                reporters = emptyList(),
                environments = listOf(env)
            )
            val runReport = kotlinx.coroutines.runBlocking {
                engine.run(listOf(innerSuite))
            }
            expect(runReport.allPassed).toBe(true)
        }
    }
}

@JestSuite
val roboElectricRunnerFeaturesSuite: JestSuiteNode = RobolectricJestSandbox.suite(
    name = "RoboElectricRunnerFeaturesTest",
    providerClass = RoboElectricRunnerFeaturesProvider::class
)
