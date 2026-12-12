# Platform Test Runners, Internal `RoboElectricBootstrapMain`, & `:tests:web-runner`

> **Module Guide**: [**`:tests` (`../README.md`)**](../README.md) | **Related**: [`jest-electric-runner.md`](jest-electric-runner.md) · [`../../docs/testing.md`](../../docs/testing.md) · [`../../docs/backends.md`](../../docs/backends.md)

## Overview
GenericUI's **`:tests`** module wires `JestElectricRunner` across every platform target inside a single consolidated KMP Gradle project (10 Kotlin targets / 10 UI backends), paired with **`:tests:web-runner`** (`SwingWebViewTestRunnerMain`) for isolated JS-IR (`jestElectricRunnerWebJs`) and Kotlin/Wasm (`jestElectricRunnerWebWasmJs`) WebView execution and internal **`RoboElectricBootstrapMain`** for instrumented host Android execution (`jestElectricRunnerAndroid`). Consumer and example apps write suites in `src/commonJestElectricRunner/kotlin` and `src/<target>JestElectricRunner/kotlin` (plus `commonJest` / `<target>Jest` when D4 dual-tree `enableRawJestTasks = true`).

---

## Consolidated `:tests` & `:tests:web-runner` Matrix

| Source Set / Module | Backend Under Test | Target(s) | Execution Mode & Key Verification Classes |
|---------------------|--------------------|-----------|-------------------------------------------|
| `commonMain` / `commonTest` | `:common` | All KMP targets | `JestElectricRunner`, `JestSuiteScope`, `JestTestScope`, `RoboElectricPlatformBridge`, `RoboAppController`, `RoboFragmentController`, and 12 `JestElectric*RenderUtil` headless software snapshot helpers |
| `systemMain` | `:system` | 9 non-web OS targets | Non-web Blink CSS matcher & layout verification (`StyledWidgetVisualController`, `SemanticSurfaceStyleResolver`, `SystemStorageKeyHelper`, style restraints) |
| `desktopMain` / `nativeDesktopMain` | `:desktop` | `mingwX64`, `macosArm64`, `linuxX64`, `linuxArm64` | `DesktopSharedRunnerNativeImpl`, `DesktopBaseNativeImpl` user class isolation, `DesktopContainerLayoutController`, `DesktopStyledWidgetDelegate`, `DesktopButtonNativeImpl`, docking & viewport virtualization |
| `mingwMain` / `mingwX64Test` | `Windows` | `mingwX64` | `WindowsVisualAppRunnerNativeImpl` (`PrintWindow(..., PW_RENDERFULLCONTENT)` real `HWND` surface capture when `-PvisualOnWindows=true`, or headless Win32/`ComCtl32 v6` checks when `-PvisualOnWindows=false`), `WindowsCurCodec`, and `WindowsBackdropBlurTest` |
| `macosMain` / `macosArm64Test` | `MacOS` | `macosArm64`, `macosX64` | `MacosJestElectricRunnerNativeImpl` (retained AppKit `NSWindow`/`NSView` capture via `cacheDisplayInRect:toBitmapImageRep:`, `GENERICUI_MACOS_ACTIVATION_POLICY=accessory` dock isolation, `MacosWindowRootView`, `MacosBootstrapButtonControl`, `AppleStyledSurfaceHelper`, `MacosSurfaceLayerSupport`, `MacosCursorTranslator`) |
| `linuxMain` / `linuxTest` | `Gtk` & `Kde` | `linuxX64`, `linuxArm64` | Co-hosts **`GtkJestElectricRunnerNativeImpl`** (`GtkJestElectricBootstrap`, real GTK4 `GtkWidget*` capture via `GtkWidgetPaintable` + `GskRenderer`) and **`KdeJestElectricRunnerNativeImpl`** (`KdeJestElectricBootstrap`, real KDE `KF6` + `Breeze` alien `QWidget*` capture via `QWidget::render`, optional `QT_QPA_PLATFORM=offscreen`) + shared `LinuxResourceResolverImpl` & `linux/style/` (`LinuxGtkAndKdeRunnerTest`) |
| `jvmMain` / `jvmTest` | `Swing` | `jvm` | [`SwingJestElectricRunnerNativeImpl`](../src/jvmMain/kotlin/com/nexustools/genericui/tests/swing/SwingJestElectricRunnerNativeImpl.kt) (`EventQueue` EDT, `BufferedImage` `printAll`, `SwingHardwareBackdropBlurRenderer`, `JniLibraryLoader`, loads `-Dgenericui.appDescriptorClass`) |
| `mobileMain` | `:mobile` | `android`, `iosArm64`, `iosSimulatorArm64` | `MobileSharedRunnerNativeImpl` adaptive posture, gesture, and mobile chrome verification |
| `androidMain` / `androidHostTest` | `Android` | `android` | Internal [`RoboElectricBootstrapMain`](../src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricBootstrapMain.kt), [`RoboElectricRunner`](../src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricRunner.kt), [`RoboElectricContext`](../src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricContext.kt), [`AndroidJestTestScopeExtensions`](../src/androidMain/kotlin/com/nexustools/genericui/tests/android/AndroidJestTestScopeExtensions.kt), `RoboElectricJestEnvironment` (Robolectric `4.18.1` + Android SDK `37`: `ActivityController`, `Shadow*`, `View.draw -> Bitmap`, `AndroidHardwareBackdropBlurController`, `AndroidResourceResolverImpl`) |
| `iosMain` / `iosTest` | `IOS` & `IPadOS` | `iosArm64`, `iosSimulatorArm64` | Co-hosts `IosJestElectricRunnerNativeImpl` (`BackendTarget.IOS`) and `IpadosJestElectricRunnerNativeImpl` (`BackendTarget.IPadOS` multi-window `UIWindowScene`, `UIMenuSystem`, trackpad/keyboard) (`IosAndIpadosJestElectricRunnerTest`) |
| `webMain` / `jsMain` / `wasmJsMain` | `Web` | `js(IR)`, `wasmJs` | [`WebJestElectricRunnerNativeImpl`](../src/webMain/kotlin/com/nexustools/genericui/tests/web/WebJestElectricRunnerNativeImpl.kt), `WebJestElectricBootstrap`, & `WebTestHostBridge` (`window.genericUiTest` + `window.genericUi.callCommunicationFunction(...)`, `WebDomElement` class isolation, `WebCssStyleTranslator`, `WebBackdropFilterUtil`, `WebStyleSheetManager`, `WebFragmentHistoryBridge`) |
| `:tests:web-runner` | `Web` Host Runner | JVM (`:tests:web-runner`) | [`SwingWebViewTestRunnerMain`](../web-runner/src/main/kotlin/com/nexustools/genericui/tests/webrunner/SwingWebViewTestRunnerMain.kt), `WebTestCliOptions`, `WebTestStaticHttpServer`, `WebTestBridgeProtocol`, `WebTestExecutionSession` (`SwingAlienNjsWebViewImpl` running `test-harness.html?runtime=js\|wasmJs`, verifying `activeRuntime == requestedRuntime` with zero fallback, emitting JUnit XML) |

---

## Android `RoboElectricBootstrapMain`, `roboElectricBridge`, & `AndroidJestTestScopeExtensions`

`GenericUiJestRunnerConfigurator` configures `jestElectricRunnerAndroid` with `bootstrapMainClass = com.nexustools.genericui.tests.android.RoboElectricBootstrapMain`, `-Dandroid.sdk=37`, `-Dorg.robolectric.packagesToNotAcquire=org.jacoco,javax.xml,org.w3c,org.xml`, and `-Dgenericui.appDescriptorClass=<genPkg>.GeneratedAndroidAppDescriptor`:

1. Internal `RoboElectricBootstrapMain` prepares Robolectric `4.18.1`'s `AndroidSandbox`, registers `RoboElectricJestEnvironment` and descriptor provider/resource installers inside the sandbox classloader, and executes all discovered `@JestSuite` suites without exposing `RoboElectricRunner` or `org.robolectric.*` to tests.
2. In `src/commonJestElectricRunner/kotlin`, tests inspect `isAndroidRoboElectric` and `roboElectricBridge: RoboElectricPlatformBridge?` (`setQualifiers`, `setNightMode`, `setDisplayMetrics`, `grantPermissions`, `denyPermissions`, `getNextStartedActivityAction`, `getBroadcastActions`, `getShownToastMessages`, `dumpNativeViewTree`, `idleMainLooper`).
3. In `src/androidJestElectricRunner/kotlin`, Android-specific tests run alongside shared `commonJestElectricRunner` suites using `AndroidJestTestScopeExtensions` (`androidApplicationContext()`, `androidActivity()`, `androidRootContainer()`, `materializeAndroidView()`, `AndroidJestTestSupport`) and `roboElectricBridge`.

---

## `:tests:web-runner` (`SwingWebViewTestRunnerMain`) & `window.genericUiTest`

1. **Separated Bundles (`GenericUiWebDistributionTask`)**:
   - JS-IR test distribution (`packageGenericUiWebJsTestDistribution` -> `distributions/web/test-js`) and WasmJS test distribution (`packageGenericUiWebWasmJsTestDistribution` -> `distributions/web/test-wasm`) keep JS and Wasm artifacts isolated so neither overwrites the other.
2. **Embedded HTTP + Swing Alien+NJS WebView (`WebTestExecutionSession`)**:
   - `WebTestStaticHttpServer` binds `127.0.0.1:0` with proper MIME types (`application/wasm`, `application/javascript`, `text/javascript`, `text/html`, `text/css`, `image/svg+xml`, `font/woff2`) and `Cross-Origin-Opener-Policy` / `Cross-Origin-Embedder-Policy` headers.
   - `SwingAlienNjsWebViewImpl` runs headless via `*Smart` IPC by default (or inside a live `JFrame` when `--visual` / `-PvisualWebTests=true` / `-PvisualOnWindows=true` is passed).
   - For `jestElectricRunnerWebWasmJs`, `lib/NJS` executes genuine WasmGC + Exception Handling + `wasm:js-string` builtins; `WebTestBridgeProtocol` fails the run if `activeRuntime != requestedRuntime`, uncaught JS/Wasm errors occur, or 0 tests execute.
3. **`window.genericUiTest` & JUnit XML Output**:
   - Preload script injects `window.genericUiTest` (`selectRuntime`, `getRequestedRuntime`, `setActiveRuntime`, `getActiveRuntime`, `listSuites`, `runSuites`, `reportRunStart`, `reportSuiteStart`, `reportTestStart`, `reportTestResult`, `reportSuiteFinish`, `reportRunComplete`, `captureScreenshot`, `captureScreenshotPng`, `dispatchPointer`, `dispatchWheel`, `dispatchKey`, `resizeViewport`, `setColorScheme`, `getDomMetrics`), backed by `window.genericUi.callCommunicationFunction("genericui.test.*", ...)`.
   - `JestJUnitXmlReporter` writes `TEST-results.xml` and per-suite `TEST-*.xml` files into `build/test-results/jestElectricRunnerWeb{Js,WasmJs}/`.

---

## Running Platform Test Suites

```bash
# Consumer apps & examples (GenericUI plugin):
./gradlew jestElectricRunner
./gradlew jestElectricRunnerSwing jestElectricRunnerAndroid jestElectricRunnerWindowsX64 -PvisualOnWindows=false
./gradlew jestElectricRunnerMacosArm64 jestElectricRunnerLinux jestElectricRunnerCurses
./gradlew jestElectricRunnerWebJs jestElectricRunnerWebWasmJs jestElectricRunnerWeb
./gradlew verifyGenericUiJestOnlyTests jestElectricRunnerCoverageReport jestElectricRunnerCoverageReportMerged -PkjestCoverage=true

# Core library modules (KNode Jest plugin, e.g. :tests, :jvm, :apple, :extensions:*):
./gradlew :tests:jestJvm :tests:jestAndroid :tests:jestWindowsX64 :tests:jestWeb
./gradlew :tests:jestLinuxX64 :tests:jestMacosArm64 :tests:jestIosSimulatorArm64
./gradlew :extensions:system:serviceworker:jestJvm :extensions:system:serviceworker:jestAndroid
```
