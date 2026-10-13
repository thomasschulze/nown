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
│   ├── ui/              # Theme, spacing, shared native/Compose timer view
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

The project contains Gradle wrapper scripts and properties; Android Studio can recreate local SDK configuration. `local.properties`, IDE state and build outputs are intentionally not part of the packaged source.
