# Nown Android v1.18

Nown is a local-first Android focus app. A timed session pauses selected distracting apps and can be started either from the dashboard or with the paired NFC puck after the same confirmation flow. During an active session, the puck requests an early-end confirmation.

## Reliability baseline

The tested foreground-detection stack is intentionally preserved:

1. `NownAccessibilityService` is the fast path for foreground-window events.
2. `SessionForegroundService` is the active-session process anchor and UsageEvents recovery path.
3. `UsageStatsDetector` and `AccessibilityDetector` remain independent signals.
4. `ShouldBlockApp` applies the active-session/block-list policy.
5. `BlockOverlayController` renders the accessibility overlay.

On Xiaomi / Redmi / POCO / HyperOS, use **Battery > No restrictions** and enable **Background autostart** for Nown.

## App orchestration and validation

- `SessionRuntimeCoordinator` coordinates app-level session lifecycle requests and foreground-service synchronization. `SessionRepository` remains the persisted source of truth.
- `NownUiState` owns screen, dialog and onboarding-entry transitions. Screen and onboarding-entry state are saveable; confirmation dialogs are not restored.
- `StartSessionCoordinator` reads current start prerequisites for dashboard and puck requests. The final Start confirmation revalidates them.
- `PuckTapHandler` maps a typed `PuckTapped` input to invalid, start or end requests. NFC dispatch, duplicate suppression and feedback remain in `NfcUnlockActivity`.
- Debug builds emit local `NownDiagnostics` Logcat entries for detector results, overlay operations, session transitions and the device profile. Release builds use an empty logger. Capture instructions and limitations are in [REGRESSION_TESTS.md](REGRESSION_TESTS.md#development-diagnostics).

GitHub Actions runs unit tests, Android Lint, a debug APK build and release Kotlin compilation on pull requests to `main` and pushes to `main`. Compile, test and lint checks must be green before merging. The Xiaomi/HyperOS smoke tests in [REGRESSION_TESTS.md](REGRESSION_TESTS.md) remain the hardware regression baseline; CI does not replace them.

## v1.18 HyperOS reliability gating

- Xiaomi / Redmi / POCO devices now require both HyperOS reliability requirements before a focus session can start.
- Battery reliability remains system-checked through Android battery-optimization state; onboarding asks the user to set Nown to **No restrictions**.
- Background autostart is opened through a best-effort HyperOS settings route and is stored as an explicit **user confirmation**, because HyperOS exposes no reliable public read API for that setting.
- The HyperOS onboarding step has no skip action. **Go to Nown** remains disabled until both requirements are complete.
- Dashboard, Settings, NFC start routing, active-session warnings and the foreground-service notification all use the same combined HyperOS readiness rule.
- Required setup steps no longer show a generic “Not now” action; only the intro can be skipped, and an active NFC enrollment can be cancelled.

## v1.17.2 code-health pass

This version deliberately improves the code around the stable blocker rather than rewriting its detection timing:

- One `NownScreen` state replaces multiple competing screen booleans.
- One optional `NownDialog` state replaces separate start/end dialog booleans.
- NFC UI requests are delivered as typed `Intent` extras instead of being persisted in SharedPreferences, preventing stale UI commands after process death.
- The final Start confirmation re-validates apps, NFC, Accessibility, Usage Access and HyperOS battery readiness before creating the session.
- HyperOS onboarding step 4 is handled explicitly.
- App icons are loaded only while the app picker is visible; a cheaper package-name query keeps stale/uninstalled selections clean.
- Home launchers and essential/safety apps are enforced as non-blockable at the blocking-policy layer, not only in the picker UI.
- Foreground detection polling remains unchanged; foreground-service notification rendering is throttled to once per second instead of every fast poll.
- Cloud backup is disabled so the local-only privacy wording matches Android backup behavior.
- Dead code and unused resources/imports were removed.
- Pure unit tests cover session-start routing and blocking-policy basics.
- `REGRESSION_TESTS.md` documents the device regression matrix that should be run before touching blocker behavior.

## Optional unused-app recommendation

Settings includes an optional “Keep Nown ready” card. It reads AndroidX
`getUnusedAppRestrictionsStatus` on resume and after returning from Android
settings, and offers a retry if the read fails. Unsupported features are hidden.

This setting helps preserve permissions after long periods of non-use. It is not
an onboarding step or a session-start requirement. Enabled, checking and error
results never prevent button/NFC starts or session ends, and do not mark the
dashboard as unready. All existing NFC, Presence Guard, Usage Access and HyperOS
start requirements remain in place.

Android may show an off, non-editable switch while Nown runs. That appearance is
not treated as a persistent opt-out. The card reports the API result without
inferring an exemption from Accessibility or saving a user confirmation. If the
switch cannot be changed, users can review it later without being trapped in setup.

## Shared UI components

Reusable Compose building blocks live in `core/ui`; feature-specific
compositions stay in their feature package.

- `NownCard` is the shared card surface: 1 dp border, `NownShapes.Card` corners
  and 18 dp content padding, defined in `NownCardDefaults`. All cards use the same
  padding. Colors come from `NownCardDefaults.colors()` or the `warningColors()`
  variant; text inherits the card's content color. Callers control the outer size
  through `modifier`.
- `NownBrandHeader` shows logo and app name. Like a Material top app bar, back
  navigation goes into the leading `navigationIcon` slot and screen actions
  (settings) into the trailing `actions` slot.
- `NownBackButton` is the leading back arrow used by onboarding and Settings.
- `NownPrimaryButton` is the large call to action used by the dashboard and
  onboarding. It grows with large font scales instead of clipping.
- `NownChoiceChip` is the single-choice chip used for the session duration
  presets, with translucent `NownChipContainer` colors.

Design tokens:

- Colors are defined in `NownPalette`/`NownTheme`; components do not hard-code
  hex values. Buttons use the theme's primary color instead of overriding it.
- Corner shapes are defined by role in `NownShapes` (`Accent`, `Badge`,
  `Control`, `Card`, `Field`, `Pill`, `Dot`). Material components keep their
  theme defaults unless one of these roles applies.
- Spacing is defined in `NownSpacing`.

Settings status cards (`SetupStatusCard`) and the Pro card live in
`feature/settings`. The active-session screen is split into a warning card,
an early-stop card and the emergency-exit dialog; which warning is shown is
decided by the pure, unit-tested `sessionWarning()` function.

Previews: `@NownComponentPreviews` renders a component at 360 dp and at 320 dp
with font scale 2. Every shared and feature component has previews next to its
implementation that call the real composable, covering its relevant states
(all session warnings, unused-app states, ready/not-ready HyperOS cards).
`NownPreviewSurface` provides theme, background and gutter.

Confirmations remain Material `AlertDialog` instances. The native Accessibility
overlay has no matching card surface and remains unchanged.

## Shared active-session timer

`SessionTimeProgressView` is now the single ring/time/progress component used in both:

- the Compose active-session screen (via `AndroidView`), and
- the native Accessibility app-lock overlay.

This keeps size, stroke, colors, countdown typography and the `remaining` label visually identical.

The app-lock overlay now follows the same warm-paper Nown design as the dashboard session screen: logo + Nown header, editorial pause headline, muted supporting text, the shared sage progress ring, and the same clay primary button treatment.

## Structure

```text
com.nown.app
├── app/                 # Activity, Application, app UI coordinator state
├── core/
│   ├── ui/              # Theme, spacing, shared Compose components and native/Compose timer
│   └── util/
├── feature/
│   ├── dashboard/
│   ├── session/
│   ├── onboarding/
│   ├── settings/
│   └── apppicker/
├── domain/
│   ├── model/
│   └── usecase/
├── data/
├── blocking/
│   ├── service/
│   ├── detector/
│   └── overlay/
├── device/
└── nfc/
```

## Required setup

- NFC enabled and Nown puck paired
- Presence Guard (Accessibility Service)
- App Activity Access (Usage Access)
- On HyperOS: Background autostart + Battery `No restrictions`

## Build

- namespace / applicationId: `com.nown.app`
- version: **1.18**
- versionCode: **23**
- minSdk: 26
- targetSdk / compileSdk: 37

Use JDK 17 and Android SDK platform `android-37.0` with Build Tools `37.0.0`. CI installs the platform through SDK Manager channel 3 and pins Gradle **9.8.1**, matching `gradle/wrapper/gradle-wrapper.properties`.

With that Gradle version installed, run the same checks locally:

```sh
gradle testDebugUnitTest lintDebug assembleDebug compileReleaseKotlin --stacktrace
```

The repository contains wrapper scripts and properties but does not track `gradle-wrapper.jar`. On first use, the scripts download the official Gradle 9.4.1 wrapper launcher JAR; that launcher then uses the Gradle 9.8.1 distribution configured in the properties. This bootstrap requires network access and curl or wget on Unix, or PowerShell on Windows. On Unix, invoke the script with `sh ./gradlew`; on Windows, use `gradlew.bat`.

Plugin and library versions are maintained in `gradle/libs.versions.toml`. The Kotlin Gradle plugin and Compose compiler plugin share the same version entry.

Android Studio can recreate local SDK configuration. `local.properties`, IDE state, and build outputs are intentionally excluded from version control.
