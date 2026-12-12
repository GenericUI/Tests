@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.tests.linux

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.gtk.GtkNativeFactory
import com.nexustools.genericui.kde.KdeNativeFactory
import com.nexustools.genericui.tests.DefaultJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.JestElectricNativeRegistry
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.genericui.tests.ScreenshotVerificationHelper
import com.nexustools.genericui.tests.createPlatformDefaultJestElectricRunner
import com.nexustools.genericui.tests.gtk.GtkJestElectricBootstrap
import com.nexustools.genericui.tests.gtk.GtkJestElectricRunnerNativeImpl
import com.nexustools.genericui.tests.kde.KdeJestElectricBootstrap
import com.nexustools.genericui.tests.kde.KdeJestElectricRunnerNativeImpl
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlinx.cinterop.toKString
import platform.posix.getenv
import platform.posix.remove

/**
 * Self-tests verifying both GTK4 and KDE Plasma test runners coexisting cleanly in `linuxMain`.
 */
@JestSuite
val linuxGtkAndKdeRunnerSuite: JestSuiteNode = jestSuite("LinuxGtkAndKdeRunnerTest") {
    afterEach {
        JestElectricNativeRegistry.resetToDefault()
        GenericUI.activeFactory = null
    }

    it("switches cleanly between GTK4 and KDE runners without class collision") {
        val gtkRunner = GtkJestElectricBootstrap.install()
        expect(gtkRunner.backendTarget).toBe(BackendTarget.Gtk)
        expect(gtkRunner.backendName).toBe("linux-gtk4")
        expect(GenericUI.activeFactory is GtkNativeFactory).toBe(true)
        expect(GtkJestElectricBootstrap.installIfEnabled() === gtkRunner).toBe(true)

        val kdeRunner = KdeJestElectricBootstrap.install()
        expect(kdeRunner.backendTarget).toBe(BackendTarget.Kde)
        expect(kdeRunner.backendName).toBe("linux-kde")
        expect(GenericUI.activeFactory is KdeNativeFactory).toBe(true)
        expect(KdeJestElectricBootstrap.installIfEnabled() === kdeRunner).toBe(true)
        expect(JestElectricNativeRegistry.forTarget(BackendTarget.Gtk) is GtkJestElectricRunnerNativeImpl).toBe(true)
        expect(JestElectricNativeRegistry.forTarget(BackendTarget.Kde) is KdeJestElectricRunnerNativeImpl).toBe(true)

        val reports = JestElectricRunner.runSuiteAcrossTargets(
            suiteName = "Linux GTK4 + KDE Verification",
            targets = listOf(BackendTarget.Gtk, BackendTarget.Kde),
            visualOnWindows = false,
            perTestTimeoutMs = 15_000L
        ) {
            it("initializes matching Linux NativeFactory and updates component state") {
                val activeTarget = GenericUI.requireFactory().backendTarget
                val appCtrl = launchApp(visualOnWindows = false) {
                    val frag = object : Fragment() {
                        override fun onCreate(savedState: FragmentBundle?) {
                            val label = Text("Init").apply { id = "linux-label" }
                            val btn = Button("Ping").apply {
                                id = "linux-btn"
                                onClick = { label.text = "Pong:${activeTarget.id}" }
                            }
                            addChild(label)
                            addChild(btn)
                        }
                    }
                    FragmentApplication(initialFragment = frag, title = "Linux Test")
                }

                appCtrl.findById("linux-btn").performClick()
                appCtrl.findById("linux-label").assertTextEquals("Pong:${activeTarget.id}")
            }

            it("captures genuine native offscreen PNG screenshots on both GTK4 and KDE") {
                val activeTarget = GenericUI.requireFactory().backendTarget
                val appCtrl = launchApp(visualOnWindows = false) {
                    ScreenshotVerificationHelper.buildStyledSampleFragmentApp("Linux ${activeTarget.id} PNG")
                }
                val buffer = appCtrl.captureScreenshot(width = 480, height = 320)
                val pngBytes = appCtrl.captureScreenshotPng(width = 480, height = 320)
                ScreenshotVerificationHelper.assertValidNativePngScreenshot(
                    buffer = buffer,
                    pngBytes = pngBytes,
                    expectedW = 480,
                    expectedH = 320,
                    contextLabel = "Linux-${activeTarget.id}"
                )

                val tmpDir = getenv("TMPDIR")?.toKString()?.trimEnd('/')?.ifBlank { null } ?: "/tmp"
                val outPath = "$tmpDir/genericui_linux_${activeTarget.id}_shot.png"
                try {
                    val saved = appCtrl.takeScreenshotPng(outPath, width = 480, height = 320)
                    expect(saved).toBe(outPath)
                } finally {
                    remove(outPath)
                }
            }
        }

        expect(reports.size).toBe(2)
        expect(reports.getValue(BackendTarget.Gtk).allPassed).toBe(true)
        expect(reports.getValue(BackendTarget.Kde).allPassed).toBe(true)
    }

    it("platform default runner selects GtkJestElectricRunnerNativeImpl") {
        JestElectricNativeRegistry.resetToDefault()
        val defaultRunner = createPlatformDefaultJestElectricRunner()
        expect(defaultRunner::class).not.toBe(DefaultJestElectricRunnerNativeImpl::class)
        expect(defaultRunner is GtkJestElectricRunnerNativeImpl).toBe(true)
        expect(JestElectricNativeRegistry.current() is GtkJestElectricRunnerNativeImpl).toBe(true)
        expect(defaultRunner.backendTarget).toBe(BackendTarget.Gtk)
        expect(GenericUI.activeFactory is GtkNativeFactory).toBe(true)
    }
}
