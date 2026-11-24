# Nown

Nown is a local-first Android focus app. A timed session pauses selected
distracting apps. Sessions start from the dashboard or with the paired NFC puck,
always through the same confirmation flow. During a session, a puck tap opens
the early-end confirmation, even when the block overlay of a paused app is on
screen.

Everything runs on the device. Nown has no network access, no analytics, no
cloud backup and no transfer of its data when moving to a new phone.

- Version **1.18** (versionCode 23), `com.nown.app`
- minSdk 26, targetSdk / compileSdk 37
- Kotlin, Jetpack Compose (Material 3), no third-party runtime dependencies

## Required setup

In onboarding order:

- NFC enabled and a Nown puck paired
- On Xiaomi / Redmi / POCO (HyperOS): Battery **No restrictions** and
  **Background autostart**, before the permissions below (see
  [HyperOS reliability](#hyperos-reliability))
- Presence Guard (Accessibility service)
- App Activity Access (Usage Access)

A puck tap during first-run setup only brings Nown to the front; it never starts
a session or leaves the current step.

Settings also offers the optional "Keep Nown ready" recommendation (see
[Optional unused-app recommendation](#optional-unused-app-recommendation)). It
never blocks onboarding or a session start.

Notifications are optional as well. On Android 13+ first-run onboarding ends
with a "Stay informed" step that asks for the notification permission; allowing
and "Not now" both continue. Without it the session runs normally, but the
session notification (time left, "Action needed" warnings) stays hidden. The
notification is shown immediately at session start
(`FOREGROUND_SERVICE_IMMEDIATE`) instead of after Android 12+'s up-to-10 s
foreground-service deferral.
Settings shows a Notifications card that opens Android's notification settings
for Nown. `ProtectionStatus.notificationsAllowed` reports the state and is
deliberately not part of any readiness rule or session warning.

## Architecture

```text
com.nown.app
├── app/                 # MainActivity, Application, AppContainer (composition root), NownApp, UI state
├── core/
│   ├── ui/              # Theme, tokens, shared Compose components, native/Compose timer view
│   └── util/            # Intent actions, formatters, permission checks
├── feature/             # dashboard, session, onboarding, settings, apppicker
├── domain/              # models and pure use cases
├── data/                # SharedPreferences-backed repositories
├── session/             # SessionRuntimeCoordinator and the SessionServiceController port
├── blocking/
│   ├── service/         # Accessibility service, session foreground service
│   ├── detector/        # Accessibility and UsageStats foreground detection
│   ├── policy/          # OverlayPolicy: pure overlay decision rules
│   └── overlay/         # native block overlay (TYPE_ACCESSIBILITY_OVERLAY)
├── device/              # device profile, HyperOS navigation, unused-app monitor
└── nfc/                 # puck dispatch, tap handling, enrollment guard
```

Dependencies are wired manually in `AppContainer`; there is no DI framework.
`AppContainer` is the composition root and the only place that knows concrete
implementations across packages. Lower packages do not import `app`: `core`
utilities take what they check as parameters (e.g. the accessibility service
component), `ProtectionStatusReader` gets the pairing state as a function
instead of the NFC repository, the session layer talks to the foreground service through the
`SessionServiceController` port, and services and the NFC entry open the main
screen through `mainScreenIntent()`. Android entry points (services, NFC
activity, `MainActivity`) still obtain the container from `NownApplication`;
composables never do: `MainActivity` passes `NownApp` its `NownAppController`.

### Blocking engine

The foreground-detection stack is tested on hardware and intentionally kept
stable:

1. `NownAccessibilityService` is the fast path for foreground-window events and
   coordinates the engine.
2. `SessionForegroundService` anchors the process during a session and recovers
   foreground changes from UsageEvents.
3. `AccessibilityDetector` and `UsageStatsDetector` are independent signals.
4. `ShouldBlockApp` decides whether a package is blocked (active session,
   selected, blockable). Launchers and essential/safety apps are never blockable.
5. `OverlayPolicy` turns signals into typed decisions: block, request leaving,
   schedule/cancel the exit confirmation, keep/hide the overlay. It is pure
   Kotlin and covered by characterization tests.
6. `BlockOverlayController` renders the native overlay.

The service gathers signals, owns all timing (poll intervals, exit confirmation
delay, Home grace period) and executes the decisions.

**Nown in front of the overlay:** the overlay sits above every app, including
Nown. `MainActivity` therefore reports through a package-local broadcast
(`ACTION_NOWN_UI_VISIBILITY`) when its UI fills the screen (resumed, not in
multi-window). While it does, the overlay steps aside, so the end confirmation
opened by a puck tap is visible. In split screen Nown does not claim the screen,
so a blocked app next to it stays blocked.

### App layer

- `FocusSession` (package `domain`) holds the session rules: duration limits,
  when a session is active, remaining and focused time, and how a stored
  session with a missing start is restored. `SessionRepository` only persists
  the one session; `activeSession(now)` returns only a running session;
  `storedSession()` also returns one that expired but is not finished yet and
  is meant only for finishing and cleanup. `SessionRuntimeCoordinator`
  (package `session`) is the single owner of session changes: start, finish,
  expiry and emergency unlock all go through it, from the UI and from both
  services. It writes through the `SessionStore` port (implemented by
  `SessionRepository`), records focus statistics and keeps the foreground
  service in sync through `SessionServiceController`. Starting a session does
  not change the default duration in Settings.
- `NownUiState` owns screen, dialog and onboarding-entry transitions. Screen and
  onboarding entry are saveable; confirmation dialogs are not restored.
  Onboarding steps are the `OnboardingStep` enum; `OnboardingStep.sequence()`
  defines their order in one place. On Xiaomi family devices the HyperOS step
  comes right after the puck, before the permissions it keeps alive; start
  routing checks the requirements in the same order. Setup entered from a
  start request skips steps that are already done (`nextPending`).
- `StartSessionCoordinator` reads the start prerequisites for dashboard and puck
  requests and passes one `ProtectionStatus` to `resolveStartSessionDestination`.
  A recognized puck tap counts as a ready puck for that request
  (`ProtectionStatus.afterPuckTap()`). The final Start confirmation revalidates
  them.
- `PuckTapHandler` maps a typed `PuckTapped` input to invalid, start or end
  requests (`PendingUiAction.START` / `END_CONFIRM`). Before first-run setup
  is complete a tap only brings Nown to the front (`OpenSetup`), so it never
  pulls the user out of the current setup step. The UI re-resolves the
  start destination when it consumes a start request. NFC dispatch, duplicate suppression and feedback stay in
  `NfcUnlockActivity`. UI requests travel as typed `Intent` extras, never through
  SharedPreferences, so stale commands cannot replay after process death.
- NFC: `PuckToken` holds the pure token rules (generate, SHA-256 hash, constant-
  time verification, display ID `NW-XXXX-XXXX`) and is unit-tested.
  `NfcRepository` reads/writes the tag; `PuckPairingRepository` (package
  `data`) stores the pairing, i.e. the token hash and display ID, under the keys
  earlier versions used. Enrollment returns a typed `EnrollResult` that the UI
  turns into text. `PuckEnrollment` holds the pairing decisions (whether reader
  mode listens, one tag per attempt, cancel when NFC is switched off) as a typed
  `EnrollmentStatus`; `MainActivity` only drives the adapter and reader mode,
  and `NownApp` turns the status into text. `NfcTagDispatchGuard.
  suppressUntilRemoved()` is the single place that keeps one physical tap (or a
  long hold) from being handled twice, for both pairing and taps.
- `NownAppController` holds the application actions behind the main UI: every
  read of Nown's state and every change `NownApp` requests (start
  confirmation with revalidation, end, emergency unlock, expiry, autostart
  review, onboarding completion, selection cleanup). Methods return typed
  results such as `StartConfirmation`; navigation stays in `NownUiState`.
  `NownApp` renders, navigates and refreshes on resume through `refresh`. Expensive package-manager work (app list with icons, selection
  cleanup) runs on `Dispatchers.IO`. The one-second ticker runs only while a
  session exists and ticks where the remaining whole seconds change
  (`FocusSession.millisUntilNextSecondAt`).

### HyperOS reliability

Xiaomi / Redmi / POCO devices need both requirements before a session can start.
Without Background autostart, HyperOS stops Nown's accessibility service when
the app is swiped away and does not restart it, while Android keeps showing the
service as on. Onboarding therefore asks for both before Presence Guard:

- Battery optimization is read from Android; onboarding asks for
  **No restrictions**.
- Background autostart has no reliable public read API. Nown opens the HyperOS
  screen on a best-effort route and stores an explicit user confirmation, which
  is reset whenever that screen is opened again.

All readiness rules live in the pure `ProtectionStatus`
(`detectionReady`, `hyperOsReady`, `puckReady`, `permissionsReady`,
`sessionWarning`), read once through `device/ProtectionStatusReader`. Start
routing, dashboard, Settings, onboarding, the active-session warning and the
foreground-service notification all derive their state from it; screens receive
one `ProtectionStatus` instead of individual flags.

### Optional unused-app recommendation

Settings includes an optional "Keep Nown ready" card. It reads AndroidX
`getUnusedAppRestrictionsStatus` on resume and after returning from Android
settings, and offers a retry if the read fails. Unsupported features are hidden.

The setting helps keep permissions after long non-use. It is neither an
onboarding step nor a start requirement. Enabled, checking and error results
never prevent starts or ends and never mark the dashboard as unready.

Android may show an off, non-editable switch while Nown runs. That is not
treated as a persistent opt-out: the card reports the API result without
inferring an exemption or saving a user confirmation.

## UI system

Reusable Compose building blocks live in `core/ui`; feature-specific
compositions stay in their feature package.

| Component | Purpose |
| --- | --- |
| `NownCard` | Shared card surface. Tokens in `NownCardDefaults` (shape, 1 dp border, 18 dp padding); `colors()` / `warningColors()`; text inherits the content color. |
| `NownBrandHeader` | Logo and app name with a leading `navigationIcon` and trailing `actions` slot, like a Material top app bar. |
| `NownBackButton` | Leading back arrow for onboarding and Settings. |
| `NownPrimaryButton` | Large call to action (dashboard, onboarding); grows with large fonts. |
| `NownChoiceChip` | Single-choice chip for the duration presets. |
| `SessionTimeProgressView` | Native ring/time view shared by the session screen (`AndroidView`) and the block overlay. |

Design tokens:

- **Colors** in `NownPalette` / `NownTheme`. Components never hard-code hex
  values; buttons use the theme's primary color. `NownPalette` constants are
  also used by the native overlay.
- **Shapes** by role in `NownShapes` (`Accent`, `Badge`, `Control`, `Card`,
  `Field`, `Pill`, `Dot`). Material components keep their theme defaults unless a
  role applies.
- **Spacing** in `NownSpacing`.

Previews: `@NownComponentPreviews` renders at 360 dp and at 320 dp with font
scale 2; `NownPreviewSurface` provides theme, background and gutter. Every
component has previews next to its implementation that call the real
composable for its relevant states.

Dialogs are Material `AlertDialog`. The app intentionally uses the same light
palette regardless of the system theme.

## Build

On Debian/Ubuntu, `scripts/agent-setup.sh` installs JDK 25 and the SDK packages
below and points the build at the SDK; it is safe to run again. Cloud agent
environments use it as their setup script.

Use Android SDK platform `android-37.0` with Build Tools `37.0.0`. The code
targets Java 17. The Gradle daemon runs on JDK 25
(`gradle/gradle-daemon-jvm.properties`); when no local JDK 25 is found, Gradle
downloads one from `api.foojay.io`. CI starts Gradle with JDK 17 and lets it
provision JDK 25 this way. CI installs the platform through SDK Manager
channel 3. Gradle **9.9.1** comes from the wrapper
(`gradle/wrapper/gradle-wrapper.properties`, pinned with
`distributionSha256Sum`); CI uses the same wrapper and validates its JAR.

Run the same validation task list used by Android CI:

```sh
./scripts/agent-check.sh
```

The script is the canonical local/CI entry point. While iterating, run only the
Gradle task or filtered test relevant to the change; run the full script before
pushing.

Kotlin code and Gradle scripts are formatted with ktlint through Spotless; the
rules live in `.editorconfig`. Other text files (Markdown, XML, YAML, JSON,
Python, properties) are checked for trailing whitespace and a final newline.
`./gradlew spotlessApply` fixes formatting. Kotlin compiler warnings and
Android Lint warnings fail the build.

The wrapper is the standard one generated by Gradle 9.9.1 (`./gradlew` on
Unix, `gradlew.bat` on Windows). On first use it downloads the distribution
from `services.gradle.org`, which redirects to `downloads.gradle.org`, and
checks it against the pinned checksum. To change the Gradle version, run
`./gradlew wrapper --gradle-version <version> --distribution-type bin
--gradle-distribution-sha256-sum <checksum>` with the checksum from
<https://gradle.org/release-checksums/>.

Plugin and library versions live in `gradle/libs.versions.toml`. The Kotlin
Gradle plugin and the Compose compiler plugin share one version entry.

### Release builds

- Release builds are minified with R8 and shrink unused resources
  (`app/proguard-rules.pro`). Source file and line numbers are kept for
  retracing with `mapping.txt`.
- Upload signing is configured through `NOWN_KEYSTORE_FILE`,
  `NOWN_KEYSTORE_PASSWORD`, `NOWN_KEY_ALIAS` and `NOWN_KEY_PASSWORD`. Without
  them the release is signed with the debug key (in CI: the stable test key, see
  below) so it can be installed for device tests; Play rejects such uploads.

### Stable test signing

Without further setup, every CI run creates a new debug key. Android then
refuses to install a test APK over the previous one, so each test needs an
uninstall and loses puck pairing and settings. A stable test key avoids that:
CI signs `nown-debug-apk` and `nown-release-apk` with it whenever these
repository secrets exist in Gitea, where CI runs (repository Settings → Actions
→ Secrets; GitHub secrets are not used):

| Secret | Content |
| --- | --- |
| `NOWN_TEST_KEYSTORE_BASE64` | The keystore file, base64-encoded on one line |
| `NOWN_TEST_KEYSTORE_PASSWORD` | Its store and key password |

Create the keystore once (keytool ships with every JDK, including Android
Studio's bundled one), with the alias `nown-test`:

```sh
keytool -genkeypair -v -keystore nown-test.keystore -alias nown-test \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Nown Test"
base64 -w0 nown-test.keystore    # macOS: base64 -i nown-test.keystore
```

Use the same password for store and key. Keep the keystore outside the
repository. This key is only for test builds; it is not the Play upload key.
After the switch, uninstall the old test build once; from then on, test APKs
install over each other. Without the secrets, CI falls back to the per-run
debug key.

## CI

The workflows in `.github/workflows` run on a self-hosted **Gitea Actions**
runner, not on GitHub Actions. Gitea mirrors the GitHub repository; mirroring
copies branches and commits, not pull requests. Every workflow therefore runs
on `push` (and `workflow_dispatch`), so a pushed PR branch is tested as a
branch. To find the run for a GitHub PR, compare the run's commit with the PR's
head SHA. Results reach the GitHub PR only through the CI bridge, which is
deployment configuration outside this repository (`thomasschulze/ci-tools`); a
PR without checks on GitHub has not necessarily gone untested.

The bridge publishes one commit status per workflow (`Gitea CI /
android-ci.yml`). A failed run gets a comment with the failed step's errors,
the failure digest (below) and the redacted tail of its log: on the open PR
whose head is the failed commit, or, for a run on `main` without a PR, on the
commit itself. From bridge version 1.4 each PR has one comment per workflow,
edited for every new failure and marked as resolved once the workflow passes
again; a commit comment on `main` is resolved by a later green commit. A failed
status's "Details" link opens its comment. The private Gitea address never
appears on GitHub.

Both Android workflows copy `gradle/ci/maven-central-mirror.init.gradle.kts`
into Gradle's `init.d`, so CI resolves Maven Central artifacts from Google's
official mirror first and falls back to Maven Central. The same script sets
`robolectric.dependency.repo.url` for the unit tests: Robolectric downloads the
Android framework JARs (about 200 MB per SDK) itself at test time, outside
Gradle's repositories, and that download was the largest one hitting the limit. The self-hosted runner
shares one IP, feature branches start without a Gradle cache, and Maven Central
answered repeated full downloads with HTTP 429. Local builds are unchanged.
`android-ci.yml` also caches those Robolectric JARs (`~/.m2/repository/org/robolectric`)
under a key made of the Robolectric version and the SDK in
`app/src/test/resources/robolectric.properties`, so they are downloaded once per
version instead of on every run.

`android-ci.yml` runs unit tests, Android Lint, the debug APK, and the minified
release APK and bundle on every push. Artifacts per run (in the Gitea run):

- `nown-debug-apk` (30 days)
- `nown-release-apk`: minified, test-signed (see above), for device smoke tests (30 days)
- `nown-release-mapping`: R8 mapping (90 days)
- `nown-ci-reports`: unit test results and lint reports, only for failed runs
  (14 days)

When Android CI or Android E2E fails, a last step runs
`scripts/ci_failure_digest.py`. It prints the cause (failed tests with
assertion and stack trace, lint issues, Kotlin compiler errors and Gradle's
"What went wrong") between `=== NOWN FAILURE DIGEST BEGIN ===` and
`=== NOWN FAILURE DIGEST END ===`, writes it to the job summary and emits
annotations. Post-job steps fill the end of a job log; the bridge (from version
1.1) shows this block at the top of its PR comment instead of relying on the
log's tail.

A second workflow (`.github/workflows/android-e2e.yml`) runs the instrumented
end-to-end tests on an API 35 emulator (`connectedDebugAndroidTest`) and uploads
`nown-e2e-reports`. It is separate so a slow or flaky emulator never hides the
main results; treat a red E2E run as a finding to investigate. The emulator
needs KVM: the runner passes the host's `/dev/kvm` into the job container, and
the job checks access before it starts the emulator. Runner requirements are in
CLAUDE.md under "CI runner notes".

CI must be green before merging. It does not replace device tests.

The "Blocker rules" workflow (`.github/workflows/blocker-rules.yml`) checks
CLAUDE.md hard rules 1 and 2 mechanically on every push to a branch other than
`main`, against the merge base with `main`:
changed, added, removed or moved timing values (`*_MS` / `*_MILLIS` constants,
`ReliabilityProfile` intervals), numeric literals in the detector and service
code, accessibility config attributes and removed or changed
`OverlayPolicyTest` assertions. Formatting-only changes do not count. It writes
the verdict (`BLOCKER AREA`, `RULE 1`, `RULE 2`) and what the PR must then
contain to the run log and job summary, with a warning annotation when the
blocker is touched, and never fails the build. It no longer comments on the
PR; from bridge version 1.4 the verdict is in the workflow's GitHub status
description (`blocker-rules.yml: success, verdict RULE 1 (run …)`), and the
full report stays in the Gitea run. No code leaves the runner; indirect effects are left to the `blocker-guard`
subagent, which runs the same script first and never rates a change lower than
it, and to the device test. Script: `scripts/check_blocker_rules.py`.

The "Attribution" workflow (`.github/workflows/attribution.yml`) fails a push
whose new commits contain links to Claude sessions (CLAUDE.md workflow rules);
model names and co-author trailers are allowed. On a new branch it checks the commits since the
merge base with `main`. It sees commits only: PR titles and descriptions live on
GitHub, and the Claude Code hook is the only automatic check for them. Nothing
removes a session link the GitHub tool appends to a new PR description, so read
a new PR back and rewrite the body if needed; a footer without a session link
may stay. Branch protection is not
enforced on this private repository, so check it before merging. The check
lives in `scripts/check_attribution.py`, shared with the
Claude Code hook `.claude/hooks/guard_attribution.py`. Run the tests of both
scripts with `python3 -m unittest discover -s scripts -p 'test_*.py'`.

## Testing

- **Emulator E2E** (`app/src/androidTest`, `BlockingSmokeTest`): grants
  Accessibility, Usage Access and notifications via shell, starts a session
  through the coordinator (emulators have no NFC), checks that the session
  notification appears within 5 s (well below Android's 10 s deferral, so it
  also guards the immediate notification), opens a selected app, finds the real
  block overlay, closes it, ends the session and checks the app is usable again.
- **Compose UI tests** (`app/src/test/.../feature`, Robolectric) click through
  onboarding, active session (including the emergency exit dialog's 60-second
  wait), dashboard and Settings with fake
  `ProtectionStatus` inputs. They run on the JVM inside `testDebugUnitTest`, no
  emulator needed. `ComposeUiTest` is the base class.
- **Unit tests** (`app/src/test`) cover pure logic: start routing and its
  priority (`StartSessionFlowTest`), onboarding order and step skipping
  (`OnboardingStepTest`), blocking policy, overlay decisions
  (`OverlayPolicyTest`), protection readiness and session warnings
  (`ProtectionStatusTest`), emergency countdown, puck taps including taps during
  first-run setup (`PuckTapHandlerTest`), puck tokens (`PuckTokenTest`),
  recognizing the paired puck in NFC intents (`NfcRepositoryTest`), UI
  state, session rules (`FocusSessionTest`) and the session lifecycle against
  in-memory ports (`SessionRuntimeCoordinatorTest`) and on real
  SharedPreferences (`SessionLifecycleTest`), session notification content
  (`SessionNotificationContentTest`).
- **Project rules** (`ProjectRulesTest`) read the source tree and fail on
  package-boundary violations (screens in `feature` see only `core` and
  `domain`), Compose types in `domain` or `data`, `PreferenceKeys` or
  `PreferencesDataSource` outside `data` and `AppContainer`, session writes
  (`save`, `clear`) outside `SessionRuntimeCoordinator`, an `INTERNET`
  permission in any manifest and backup or device-transfer rules that do not
  exclude every data domain.
- **Offline build check:** every build verifies the merged manifest of its
  variant, including what libraries add, and fails on `INTERNET`
  (`verifyDebugNoNetworkPermission`, `verifyReleaseNoNetworkPermission`).
- **Device regression:** [REGRESSION_TESTS.md](REGRESSION_TESTS.md) is the
  checklist. The Xiaomi/HyperOS device is the hardware baseline; run the quick
  smoke test before merging anything that touches session start, NFC, blocking,
  lifecycle or HyperOS setup.
- **Diagnostics:** debug builds log detector results, overlay operations and
  session transitions under `NownDiagnostics`; release builds use an empty
  logger. See [REGRESSION_TESTS.md](REGRESSION_TESTS.md#development-diagnostics).

## Contributing

Work goes through feature branch → pull request → CI → review → device test →
merge. Repository conventions for contributors and coding agents are in
[AGENTS.md](AGENTS.md) and [CLAUDE.md](CLAUDE.md); new issues can start from the
templates in `.github/ISSUE_TEMPLATE/` and new pull requests from
[the PR template](.github/pull_request_template.md). Notable app changes per
version are in [CHANGELOG.md](CHANGELOG.md).

Android Studio recreates local SDK configuration. `local.properties`, IDE state
and build outputs are not tracked.
