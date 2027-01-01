# Architecture

Kotlin, Jetpack Compose with Material 3, one `app` module, no third-party
runtime dependencies.

```text
com.nown.app
├── app/                 # MainActivity, Application, AppContainer (composition root), NownApp, UI state
├── core/
│   ├── ui/              # Theme, tokens, shared Compose components, native/Compose timer view
│   └── util/            # Intent actions, formatters, permission checks
├── feature/             # dashboard, session, onboarding, settings, apppicker
├── domain/              # models and pure use cases
├── data/                # SharedPreferences-backed repositories
├── session/             # SessionRuntimeCoordinator, its ports, notification content
├── blocking/
│   ├── service/         # Accessibility service, session foreground service
│   ├── detector/        # Accessibility and UsageStats foreground detection
│   ├── policy/          # OverlayPolicy: pure overlay decision rules
│   └── overlay/         # native block overlay (TYPE_ACCESSIBILITY_OVERLAY)
├── device/              # device profile, system settings pages, protection reader, unused-app monitor
├── diagnostics/         # DeviceDiagnostics: logs in src/debug, empty in src/release
└── nfc/                 # puck dispatch, tap handling, enrollment guard
```

## Dependencies between packages

Dependencies are wired by hand in `AppContainer`; there is no DI framework. It is
the composition root and the only place that knows concrete implementations
across packages. Lower packages do not import `app`:

- `core` utilities take what they check as parameters, e.g. the accessibility
  service component.
- `ProtectionStatusReader` gets the pairing state as a function instead of the
  NFC repository.
- The session layer talks to the foreground service through the
  `SessionServiceController` port.
- Services and the NFC entry open the main screen through `mainScreenIntent()`.

Android entry points (services, NFC activity, `MainActivity`) obtain the container
from `NownApplication`. Composables never do: `MainActivity` passes `NownApp` its
`NownAppController`. `ProjectRulesTest` enforces these boundaries, see
[Tests](development.md#tests).

## Blocking engine

The foreground-detection stack is tested on hardware and kept stable on purpose:

1. `NownAccessibilityService` is the fast path for foreground-window events and
   coordinates the engine.
2. `SessionForegroundService` anchors the process during a session and recovers
   foreground changes from UsageEvents.
3. `AccessibilityDetector` and `UsageStatsDetector` are independent signals.
4. `ShouldBlockApp` decides whether a package is blocked: active session,
   selected, blockable. `AppRepository` never lets launchers, Nown itself and
   essential apps be blockable. It asks Android for the default phone and SMS apps and
   for the default and preinstalled apps that handle calls, settings, alarms, the
   camera and maps; a fixed list of package names, and `dialer` or `telecom` in the
   name, are the fallback.
   `ProtectedPackages` keeps the last answer and renews it in the background, so the
   blocker notices a changed default without waiting for it.
5. `OverlayPolicy` turns signals into typed decisions: block, request leaving,
   schedule or cancel the exit confirmation, keep or hide the overlay. It is pure
   Kotlin and covered by characterization tests.
6. `BlockOverlayController` renders the native overlay.

`NownAccessibilityService` gathers the signals, owns the timing of the overlay
(poll intervals, exit confirmation delay, Home grace period) and executes the
decisions.

**Nown in front of the overlay:** the overlay sits above every app, including
Nown. `MainActivity` therefore reports through a package-local broadcast
(`ACTION_NOWN_UI_VISIBILITY`) when its UI fills the screen (resumed, not in
multi-window). While it does, the overlay steps aside, so the end confirmation
opened by a puck tap is visible. In split screen Nown does not claim the screen,
so a blocked app next to it stays blocked.

**Session notification:** shown immediately at session start
(`FOREGROUND_SERVICE_IMMEDIATE`) instead of after Android 12's deferral of up to
10 seconds.

## Readiness

All readiness rules live in the pure `ProtectionStatus` (`detectionReady`,
`hyperOsReady`, `puckReady`, `permissionsReady`, `sessionWarning`), read once
through `device/ProtectionStatusReader`. Start routing, dashboard, Settings,
onboarding, the active-session warning and the foreground-service notification
derive their state from it; screens receive one `ProtectionStatus` instead of
single flags. `notificationsAllowed` is reported there too, but is deliberately
part of no readiness rule or session warning.

"Keep Nown ready" is separate: `UnusedAppRestrictionsMonitor` reads AndroidX
`getUnusedAppRestrictionsStatus` for the Settings card only. What the user sees of
all this is in [setup.md](setup.md).

## Sessions

- `FocusSession` (`domain`) holds the rules: duration limits, when a session is
  active, remaining and focused time, and how a stored session with a missing
  start is restored.
- `SessionRuntimeCoordinator` (`session`) is the single owner of session changes:
  start, finish, expiry and emergency unlock all go through it, from the UI and
  from both services. It writes through the `SessionStore` port, records focus
  statistics and keeps the foreground service in sync through
  `SessionServiceController`. Starting a session does not change the default
  duration.
- `SessionRepository` (`data`) implements `SessionStore` and only persists the one
  session. `activeSession(now)` returns only a running session.
  `storedSession()` also returns one that expired but is not finished yet, and is
  meant for finishing and cleanup.

## Starting a session

- `StartSessionCoordinator` reads the prerequisites for dashboard and puck
  requests and passes one `ProtectionStatus` to
  `resolveStartSessionDestination`. A recognized puck tap counts as a ready puck
  for that request (`ProtectionStatus.afterPuckTap()`). Confirming the start
  dialog checks the prerequisites again.
- Onboarding steps are the `OnboardingStep` enum, and
  `OnboardingStep.sequence()` is the one place for their order. Start routing
  checks the requirements in the same order. Setup entered from a start request
  skips steps that are already done (`nextPending`).

## Main UI

- `NownAppController` holds the actions behind the main UI: every read of Nown's
  state and every change `NownApp` requests (start confirmation, end, emergency
  unlock, expiry, autostart review, onboarding completion, selection cleanup).
  Methods return typed results such as `StartConfirmation`.
- `NownUiState` owns screen, dialog and onboarding-entry transitions. Screen and
  onboarding entry are saveable; confirmation dialogs are not restored on
  purpose.
- What the screens show comes from one observable `NownAppState`
  (`NownAppController.state`). It is read again after every committed write
  (`PreferencesDataSource.revision`, raised by the UI, both services and pairing
  alike) and after every `refreshSystem()`. `MainActivity` calls that on resume,
  on new intents, on NFC adapter changes and after system screens return, because
  permissions, NFC, battery settings and installed apps change without telling
  Nown.
- Reads run on `Dispatchers.Default` and only while the UI is started
  (`collectAsStateWithLifecycle`), so the blocker's writes in the background cost
  no reads. `NownApp` renders and navigates and never triggers a refresh after its
  own changes. Only the first value is read synchronously, so no screen starts
  empty.
- Expensive package-manager work (app list with icons, selection cleanup) runs on
  `Dispatchers.IO`.
- The one-second ticker runs only while a session exists and ticks where the
  remaining whole seconds change (`FocusSession.millisUntilNextSecondAt`).

## NFC and the puck

- `PuckTapHandler` maps a tap to a typed result: an invalid puck, a start or end
  request (`PendingUiAction.START` / `END_CONFIRM`), or `OpenSetup` before
  first-run setup is complete, which only brings Nown to the front. The UI
  resolves the start destination again when it consumes a start request.
- `NfcUnlockActivity` keeps NFC dispatch, duplicate suppression and feedback. UI
  requests travel as typed `Intent` extras, never through SharedPreferences, so
  stale commands cannot replay after process death.
- `PuckToken` holds the pure token rules: generate, SHA-256 hash, constant-time
  verification, display ID `NW-XXXX-XXXX`.
- `NfcRepository` reads and writes the tag. `PuckPairingRepository` (`data`) stores
  the pairing, i.e. token hash and display ID, under the keys earlier versions
  used. Enrollment returns a typed `EnrollResult` that the UI turns into text.
- `PuckEnrollment` holds the pairing decisions (whether reader mode listens, one
  tag per attempt, cancel when NFC is switched off) as a typed
  `EnrollmentStatus`. `MainActivity` only drives the adapter and reader mode, and
  `NownApp` turns the status into text.
- `NfcTagDispatchGuard.suppressUntilRemoved()` is the single place that keeps one
  physical tap, or a long hold, from being handled twice, for pairing and taps.
