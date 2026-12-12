# `JestElectricRunner` — Multiplatform UI Testing API Reference

> **Module Guide**: [**`:tests` (`../README.md`)**](../README.md) | **Master Docs**: [**`docs/testing.md`**](../../docs/testing.md) · [`platform-test-runners.md`](platform-test-runners.md)

## Overview
`JestElectricRunner` (`com.nexustools.genericui.tests.JestElectricRunner` inside `:tests` `commonMain`) is GenericUI's multiplatform UI test runner powered by `lib/knode` (`com.nexustools.knode.jest`). It pairs **Robolectric-style** synchronous lifecycle controllers (`RoboAppController`, `RoboFragmentController`) and internal Android **`RoboElectricBootstrapMain`** execution (`Robolectric 4.18.1` + SDK `37`) with **Jest / Testing Library-style** declarative suite DSLs (`@JestSuite`, `JestElectricRunner.suite(...)`, `describe`, `beforeAll`, `afterAll`, `beforeEach`, `afterEach`, `it`, `test`, `expect`, `expectNode`, `fakeTimers`), queries (`findById`, `findByText`), and user interaction simulation (`performClick`, `performHover`, `performFocus`, `performTypeText`, `performSelectValue`, `performSetChecked`).

---

## Core Entry Points (`JestSuiteScope`, `JestTestScope`, & Controllers)

Declare top-level `@JestSuite` properties via `JestElectricRunner.suite("Suite Name", visualOnWindows = false) { ... }` for automatic Gradle discovery across all 10 backends, or run suites programmatically via `JestElectricRunner.runSuite(...)`, `runSuiteForTarget(...)`, and `runSuiteAcrossTargets(...)`.

Inside each `it(...)` / `test(...)` block (`JestTestScope`):

| Helper / Member | Return Type | Behavior |
|-----------------|-------------|----------|
| `launchFragment { Fragment() }` | `RoboFragmentController<F>` | Mounts a `Fragment` into `FragmentTestWindow`, drives `INITIALIZED -> CREATED -> STARTED -> RESUMED` (`create()`, `start()`, `resume()`, `setup()`, `pause()`, `stop()`, `destroy()`, `idleMainLooper(ms)`), and automatically destroys on `afterEach` |
| `launchApp(visualOnWindows = this.visualOnWindows) { App() }` | `RoboAppController<A>` | Boots an `Application` (`create()`, `start()`, `resume()`, `visible()`, `setup()`, `pause()`, `stop()`, `destroy()`, `idleMainLooper(ms)`), supporting `findById`, `findByText`, and `clickMenu` |
| `expect(value)` / `expectNode(interaction)` | `JestExpectation<T>` / `RoboComponentExpectation` | Fluent Jest assertions (`toBe`, `toEqual`, `toBeNull`, `toBeNotNull`, `toBeTruthy`, `toBeFalsy`, `toContain`, `toHaveLength`, `toBeGreaterThan`, `toBeLessThan`, `.not`, `.resolves`, `.rejects`) and node expectations (`toBeVisible`, `toHaveText`, etc.) |
| `configurePlatformDisplay(widthPx, heightPx, densityDpi = 160, darkMode = null)` | `Unit` | Resizes viewport/display metrics and switches light/dark mode across Android (via internal Robolectric context), Desktop/Swing, and Web (`window.genericUiTest`) |
| `captureScreenshot(app, width, height)` / `captureScreenshotPng(...)` / `takeScreenshotPng(...)` | `ImageBuffer?` / `ByteArray?` / `String?` | Captures rendered pixel buffers or PNGs across Swing, native desktop (`PrintWindow`, `cacheDisplayInRect:toBitmapImageRep:`, `GtkWidgetPaintable`, `QWidget::render`), Android (`View.draw -> Bitmap`), and Web (`SwingAlienNjsWebViewImpl`) |
| `fakeTimers` / `useFakeTimers()` / `advanceTimersByTime(deltaMs)` | `FakeTimersController` / `Unit` | Advances `knode:jest` fake timers, fragment `setTimeout`/`setInterval` timers, `Animator`, and UI event pumps deterministically |
| `isAndroidRoboElectric` / `roboElectricBridge` | `Boolean` / `RoboElectricPlatformBridge?` | Cross-platform bridge exposed in `commonJestElectricRunner` (`setQualifiers`, `setNightMode`, `setDisplayMetrics`, `grantPermissions`, `denyPermissions`, `getNextStartedActivityAction`, `getBroadcastActions`, `getShownToastMessages`, `dumpNativeViewTree`, `idleMainLooper`) |
| `androidApplicationContext()` / `androidActivity()` / `androidRootContainer()` / `materializeAndroidView()` *(Android `androidJestElectricRunner`)* | `Context` / `Activity` / `FrameLayout` / `View?` | Typed Android-only helpers in `AndroidJestTestScopeExtensions` (`AndroidJestTestSupport`) backed by internal `RoboElectricBootstrapMain` without importing `org.robolectric.*` or `RoboElectricRunner` |

---

## Querying & Interaction (`RoboNodeInteraction` & `RoboComponentExpectation`)

| Query / Action / Assertion | Behavior |
|----------------------------|----------|
| `findById(id: String)` / `findByText(text, substring = false, ignoreCase = true)` | Returns a `RoboNodeInteraction` over the active fragment/app tree |
| `performClick()` / `performHover()` / `performFocus()` | Dispatches click, hover, or focus events via `JestElectricRunnerNativeImpl` |
| `performTypeText(text: String)` / `performSelectValue(value)` / `performSetChecked(checked)` | Mutates input fields, selects, checkboxes, and switches through native interaction hooks |
| `assertExists()` / `assertDoesNotExist()` / `assertIsVisible()` / `assertIsHidden()` / `assertIsEnabled()` / `assertIsDisabled()` | Asserts widget existence, layout visibility, and enabled state |
| `assertTextEquals(expected)` / `assertTextContains(substring)` / `assertHasClass(cssClass)` / `assertHasTooltip(expected)` | Asserts displayed text, strict user CSS class isolation, and tooltips |

---

## Headless `:tests` Snapshots vs. Real OS Widget Surface Capture

1. **`:tests` `commonMain` Headless `backdropFilter` Snapshots**:
   - The 12 `JestElectric*RenderUtil` software snapshot utilities (`com.nexustools.genericui.test.jestelectric.render`) run strictly in `:tests` (`commonMain`) without opening native OS windows:
     - [`JestElectricButtonRenderUtil`](../src/commonMain/kotlin/com/nexustools/genericui/test/jestelectric/render/JestElectricButtonRenderUtil.kt) (`Button`, `StyledButton`, `IconButton`, `ToggleButton`, `SplitDropdownButton`, `FloatingActionButton`, `ButtonGroup`) and [`JestElectricContainerChromeRenderUtil`](../src/commonMain/kotlin/com/nexustools/genericui/test/jestelectric/render/JestElectricContainerChromeRenderUtil.kt) (`StyledComponent`, `StyledContainer`, `Card`, `Container`, etc.) evaluate all 10 `CssFilter` ops via `CssFilter.backdropBlurOrFilter(styledSpec.backdropBlurPx, styledSpec.backdropFilter)` onto the `RGBA_8888` headless snapshot buffer.
     - When `effBackdropFilter != null` and no custom/tinted background is configured on `StyledButton`, `fillBg` remains `null` so backdrop blur stays visible instead of filling opaque `ctx.bgElevated`.
2. **Real OS Retained-Widget Visual Surface Capture & WebView Capture**:
   - Desktop visual runners capture **real mounted native OS widget hierarchies** directly (`MacosJestElectricRunnerNativeImpl`: `cacheDisplayInRect:toBitmapImageRep:`; `WindowsVisualAppRunnerNativeImpl`: `PrintWindow(..., PW_RENDERFULLCONTENT)`; `GtkJestElectricRunnerNativeImpl`: `GtkWidgetPaintable` + `GskRenderer`; `KdeJestElectricRunnerNativeImpl`: `QWidget::render`), Swing uses `SwingJestElectricRunnerNativeImpl` (`BufferedImage` `printAll`), Android uses internal `RoboElectricBootstrapMain` (`View.draw -> Bitmap`), and Web uses `:tests:web-runner`'s `SwingAlienNjsWebViewImpl` (`window.genericUiTest.captureScreenshot()`).
3. **Thread & Coroutine Dispatching (`DefaultUiThreadDispatcherNativeImpl` & `JvmUiThreadDispatcherBase`)**:
   - `DefaultUiThreadDispatcherNativeImpl` separates UI and Logic execution queues when `isSplitThreadingEnabled = true` (`dispatchToUi`, `dispatchToLogic`, `runOnUiBlocking`).
   - `JvmUiThreadDispatcherBase` backs Swing and Android using `Executors.newSingleThreadExecutor()` + `CountDownLatch` `runOnUiBlocking` synchronization while degrading cleanly to inline synchronous execution during headless unit/Robolectric tests where no AWT `EventQueue` or Android Main `Looper` is pumping.
4. **Typography vs. Style Restraints & Class Isolation**:
   - Verify `BootstrapType.NONE` native defaults vs. custom desktop Bootstrap button widgets (`BootstrapType != NONE || outline`), semantic Bootstrap surfaces (`SemanticSurfaceStyleResolver`), user-only `customClasses` / `userClassList` isolation, `ThemeMode.AUTO` / `ThemeConfig`, and single-placement `TitleBar` (`mountedInTitleBar == true`).

---

## 12 `:tests` `commonMain` Headless Snapshot Utilities (`com.nexustools.genericui.test.jestelectric.render`)

| Class | Responsibility |
|-------|----------------|
| `JestElectricRenderContext` | Software snapshot `RGBA_8888` canvas state, viewport clip stack, `ThemeConfig` / `ThemeMode` resolution, and tree walk (for `:tests` headless assertions only; native desktop backends mount real OS child widgets) |
| `JestElectricControlTintRenderUtil` | Software snapshot pixel primitives (`fillRect`, `fillRectAlpha`, rounded rects) and headless `BootstrapType` button snapshot tinting |
| `JestElectricButtonRenderUtil` | `Button`, `StyledButton` (with `backdropFilter` + transparent glass default), `IconButton`, `ToggleButton`, `SplitDropdownButton`, `FloatingActionButton`, `ButtonGroup` |
| `JestElectricContainerChromeRenderUtil` | `Container`, `VStack`/`HStack`/`FlexBox`/`Grid`, `StyledContainer` (with `backdropFilter`), `Card`, `Accordion`, `Divider` |
| `JestElectricTextRenderUtil` | `Label`, `Text`, `Heading`, `Badge`, `Blockquote`, `CodeBlock`, `MarkdownView` typography & color rendering |
| `JestElectricInputFieldRenderUtil` | `TextInput`, `TextField`, `TextArea`, `SearchBox`, `NumberField`, `PasswordField` |
| `JestElectricToggleSelectionRenderUtil` | `CheckBox`, `RadioButton`, `Switch`, `Select`, `DropdownButton` |
| `JestElectricSliderProgressRenderUtil` | `RangeSlider`, `ProgressBar`, `Spinner`, `ExpandingVolumeSlider` |
| `JestElectricNavigationRenderUtil` | `TitleBar`, `MenuBar`, `TabContainer`, `Tab`, `Navbar`, `Drawer`, `BottomNavigationBar`, `Breadcrumb` |
| `JestElectricDataDisplayRenderUtil` | `Table`, `DataGrid`, `TreeView`, `LazyList`, `LazyGrid`, `Calendar`, `Timeline` |
| `JestElectricWorkspaceWindowRenderUtil` | `SplitPane`, `ScrollView`, `DockWorkspace`, `MdiContainer`, `DialogHost`, `ToastHost`, stage HUD overlays |
| `JestElectricMediaCanvasRenderUtil` | `Canvas2D`, `Canvas3D`, `VideoPlayer`, `AudioPlayer`, `WebView`, `ImageView` |
