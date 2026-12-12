# `:tests` & `:tests:web-runner` — Consolidated Multiplatform Testing & `JestElectricRunner`

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs**: [**`docs/testing.md`**](../docs/testing.md) · [**`docs/backends.md`**](../docs/backends.md)

## Overview
The **`:tests`** module ([`build.gradle.kts`](build.gradle.kts)) is a **single consolidated KMP module** covering all 10 Kotlin targets and all 10 UI backends without child backend subprojects, paired with **`:tests:web-runner`** ([`web-runner/build.gradle.kts`](web-runner/build.gradle.kts)) for isolated JVM Swing WebView (`js` and `wasmJs`) test execution.

It hosts **`JestElectricRunner`** powered by **`lib/knode`'s `:jest` (`com.nexustools.knode.jest`) engine with zero JUnit or `kotlin.test` dependencies**—combining **Jest-style BDD syntax** (`@JestSuite`, `JestElectricRunner.suite(...)`, `describe`, `beforeAll`, `afterAll`, `beforeEach`, `afterEach`, `it`, `test`, `expect`, `expectNode`, `fakeTimers`) with **Robolectric-style lifecycle/node controllers** (`RoboAppController`, `RoboFragmentController`, `RoboNodeInteraction`, `RoboComponentExpectation`) and internal Android **`RoboElectricBootstrapMain`** execution (`roboElectricBridge` + `AndroidJestTestScopeExtensions`).

---

## SourceSet & Runner Architecture

| Module / Source Set | Linked Backend Scope | Key Test Runner & Infrastructure |
|---------------------|----------------------|----------------------------------|
| **`commonMain` / `commonTest`** | `:common` | [`JestElectricRunner`](src/commonMain/kotlin/com/nexustools/genericui/tests/JestElectricRunner.kt), `JestSuiteScope`, `JestTestScope`, [`RoboElectricPlatformBridge`](src/commonMain/kotlin/com/nexustools/genericui/tests/RoboElectricPlatformBridge.kt), `JestSuspendRunner`, `RoboAppController`, `RoboFragmentController`, `RoboNodeInteraction`, and 12 `:tests` `commonMain` headless snapshot utilities (`JestElectric*RenderUtil`) |
| **`systemMain`** | `:system` | Blink style/layout verification across all 9 non-web OS targets |
| **`desktopMain` / `nativeDesktopMain`** | `:desktop` | `DesktopSharedRunnerNativeImpl` desktop event loop, retained layout/style sync, & window test harness |
| **`jvmAndAndroidMain`** | `:jvm` | `JestScreenshotHostIo` shared screenshot & host filesystem helpers |
| **`mingwMain` / `mingwX64Test`** | `Windows` | `WindowsVisualAppRunnerNativeImpl` (`visualOnWindows = true` / `-PvisualOnWindows=true` onscreen `HWND` capture via `PrintWindow(..., PW_RENDERFULLCONTENT)` vs. `-PvisualOnWindows=false` headless verification) + `WindowsBackdropBlurTest` |
| **`macosMain` / `macosArm64Test`** | `MacOS` (+ `:apple`) | `MacosJestElectricRunnerNativeImpl` (real AppKit `NSWindow`/`NSView` capture via `cacheDisplayInRect:toBitmapImageRep:` with `NSApplicationActivationPolicyAccessory` dock isolation) |
| **`linuxMain` / `linuxTest`** | `Gtk` & `Kde` | Co-hosts **`GtkJestElectricRunnerNativeImpl`** (`GtkJestElectricBootstrap`, real widget capture via `GtkWidgetPaintable` + `GskRenderer`) and **`KdeJestElectricRunnerNativeImpl`** (`KdeJestElectricBootstrap`, real widget capture via `QWidget::render`) cleanly in [`LinuxGtkAndKdeRunnerTest`](src/linuxTest/kotlin/com/nexustools/genericui/tests/linux/LinuxGtkAndKdeRunnerTest.kt) |
| **`jvmMain` / `jvmTest`** | `Swing` (+ `:jvm`) | [`SwingJestElectricRunnerNativeImpl`](src/jvmMain/kotlin/com/nexustools/genericui/tests/swing/SwingJestElectricRunnerNativeImpl.kt) (pumps AWT/Swing EDT `EventQueue`, captures `BufferedImage` trees, loads `-Dgenericui.appDescriptorClass`) |
| **`mobileMain`** | `:mobile` | `MobileSharedRunnerNativeImpl` |
| **`androidMain` / `androidHostTest`** | `Android` (+ `:jvm`) | Internal [`RoboElectricBootstrapMain`](src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricBootstrapMain.kt), [`RoboElectricRunner`](src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricRunner.kt), [`RoboElectricContext`](src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricContext.kt), [`AndroidJestTestScopeExtensions`](src/androidMain/kotlin/com/nexustools/genericui/tests/android/AndroidJestTestScopeExtensions.kt), and `RoboElectricJestEnvironment` (Robolectric `4.18.1` + Android SDK `37`) |
| **`iosMain` / `iosTest`** | `IOS` & `IPadOS` (+ `:apple`) | Co-hosts both `IosJestElectricRunnerNativeImpl` and `IpadosJestElectricRunnerNativeImpl` (`IosAndIpadosJestElectricRunnerTest`) |
| **`webMain` / `jsMain` / `wasmJsMain`** | `Web` (`:web`) | [`WebJestElectricRunnerNativeImpl`](src/webMain/kotlin/com/nexustools/genericui/tests/web/WebJestElectricRunnerNativeImpl.kt), `WebJestElectricBootstrap`, & `WebTestHostBridge` (`window.genericUiTest` + `window.genericUi.callCommunicationFunction(...)`) |
| **`:tests:web-runner`** | `:tests` + `:desktop` + `:extensions:ui:webview` + `:extensions:ui:alien` | [`SwingWebViewTestRunnerMain`](web-runner/src/main/kotlin/com/nexustools/genericui/tests/webrunner/SwingWebViewTestRunnerMain.kt), `WebTestStaticHttpServer`, `WebTestBridgeProtocol`, `WebTestExecutionSession`, `WebTestCliOptions` (`SwingAlienNjsWebViewImpl` executing separated `test-js/` and `test-wasm/` bundles + JUnit XML emission) |

---

## Single-`commonJestElectricRunner` UI Testing with `JestElectricRunner` (`@JestSuite`)

Write consumer and example `@JestSuite` tests in `src/commonJestElectricRunner/kotlin` (and optional Android-only suites in `src/androidJestElectricRunner/kotlin`):

```kotlin
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode

@JestSuite
val counterFragmentSuite: JestSuiteNode = JestElectricRunner.suite(
    suiteName = "CounterFragment Suite",
    visualOnWindows = false
) {
    describe("Counter Interactions & Platform Checks") {
        it("increments counter on button click") {
            val controller = launchFragment { CounterFragment() }

            controller.findById("counter-label").assertTextEquals("Count: 0")
            controller.findById("increment-btn").performClick()
            controller.findById("counter-label").assertTextEquals("Count: 1")
            controller.destroy()
        }

        it("verifies BootstrapType.NONE default & user CSS class isolation") {
            val controller = launchFragment { CounterFragment() }
            val button = controller.findById("increment-btn").component!!

            button.addClass("custom-action")
            expect(button.hasClass("custom-action")).toBe(true)
            expect(button.getClasses()).toEqual(setOf("custom-action"))

            if (isAndroidRoboElectric) {
                expect(roboElectricBridge!!.dumpNativeViewTree().isNotBlank()).toBe(true)
            }
            controller.destroy()
        }
    }
}
```

For Android-only Robolectric tests in `src/androidJestElectricRunner/kotlin`, use `AndroidJestTestScopeExtensions` (`androidApplicationContext()`, `androidActivity()`, `androidRootContainer()`, `materializeAndroidView()`, `AndroidJestTestSupport`) alongside `roboElectricBridge` without importing `org.robolectric.*` or `RoboElectricRunner` directly.

---

## Headless Snapshots, Real OS Widget Surface Capture, Thread Dispatching, & Web Runner

- **Headless `:common` Snapshots & Real Retained OS Surface Capture**: In `:tests` `commonMain`, [`JestElectricComponentSnapshotRenderer`](src/commonMain/kotlin/com/nexustools/genericui/test/jestelectric/render/JestElectricComponentSnapshotRenderer.kt) and the 12 headless `JestElectric*RenderUtil` helpers evaluate all 10 `CssFilter` / `backdrop-filter` ops (`CssFilter.backdropBlurOrFilter(styledSpec.backdropBlurPx, styledSpec.backdropFilter)` via `FastBackdropBlurKernel` & `CssFilterColorMatrix`) across `StyledComponent`, `StyledButton`, `StyledContainer`, and `Composite` components (`StyledSlider`, `SeekBar`, `ExpandingVolumeSlider` — keeping transparent `fillBg = null` when no explicit background/tint is set), alongside `ThemeStyleSheetRegistry` runtime theme updates, `SystemCssAnimationController` (`Animator`) `@keyframes`, and proximal `position: relative` containing-block layout. Separately, the desktop visual/platform runners (`MacosJestElectricRunnerNativeImpl`, `WindowsVisualAppRunnerNativeImpl`, `GtkJestElectricRunnerNativeImpl`, `KdeJestElectricRunnerNativeImpl`) capture **real mounted native OS widget hierarchies** via `cacheDisplayInRect:toBitmapImageRep:`, `PrintWindow(..., PW_RENDERFULLCONTENT)`, `GtkWidgetPaintable` + `GskRenderer`, and `QWidget::render`.
- **UI vs. Logic Dispatcher (`DefaultUiThreadDispatcherNativeImpl` / `JvmUiThreadDispatcherBase`)**: Handles `dispatchToUi`, `dispatchToLogic`, `runOnUiBlocking`, and headless inline execution automatically in tests (`JestSuspendRunner`).
- **Selective Web Runtime Execution (`:tests:web-runner`)**: `SwingWebViewTestRunnerMain` serves `test-harness.html` over an embedded HTTP server (`127.0.0.1:0` with COOP/COEP headers) into `SwingAlienNjsWebViewImpl`, pins `--runtime=js` vs. `--runtime=wasmJs` strictly (`activeRuntime == requestedRuntime`, genuine WasmGC + EH + `wasm:js-string` execution in `lib/NJS` with zero JS fallback), supports `captureScreenshot()`, and emits JUnit XML to `build/test-results/<taskName>/TEST-*.xml`.

---

## Configuration & Verification Commands

```kotlin
genericui {
    testing {
        enabled = true
        visualOnWindows = true     // Override via -PvisualOnWindows=false
        visualWebTests = false     // Override via -PvisualWebTests=true
        enableRawJestTasks = false // Set true for D4 dual-tree (raw jest* + commonJest)
    }
}
```

```bash
# Run :tests directly via KNode Jest tasks:
./gradlew :tests:jestJvm :tests:jestAndroid :tests:jestWindowsX64
./gradlew :tests:jestWebJs :tests:jestWebWasmJs :tests:jestWeb
./gradlew :tests:verifyKNodeJestOnlyTests

# Run consumer apps / examples via GenericUI JestElectricRunner tasks:
./gradlew jestElectricRunner
./gradlew jestElectricRunnerSwing jestElectricRunnerAndroid jestElectricRunnerWindowsX64 -PvisualOnWindows=false
./gradlew jestElectricRunnerMacos jestElectricRunnerLinux jestElectricRunnerCurses
./gradlew jestElectricRunnerWebJs jestElectricRunnerWebWasmJs jestElectricRunnerWeb
./gradlew verifyGenericUiJestOnlyTests
./gradlew jestElectricRunnerCoverageReport jestElectricRunnerCoverageReportMerged -PkjestCoverage=true
```

---

## Detailed Documentation
- [`JestElectricRunner` API Reference (`docs/jest-electric-runner.md`)](docs/jest-electric-runner.md)
- [Platform Test Runners (`docs/platform-test-runners.md`)](docs/platform-test-runners.md)
