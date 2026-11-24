# CLAUDE.md

Guidance for Claude Code and other contributors working in this repository.
Read [README.md](README.md) for the architecture and
[REGRESSION_TESTS.md](REGRESSION_TESTS.md) for the device checklist.

## Project in one paragraph

Nown is a local-first Android focus app (Kotlin, Jetpack Compose, Material 3,
no third-party runtime dependencies, no network access). A session pauses
selected apps through an Accessibility service with a native overlay, backed by
a foreground service and UsageStats. An NFC puck starts and ends sessions.
Xiaomi / HyperOS is the primary hardware target.

## Workflow

- Never commit to `main`. Use a feature branch (`feature/…`, `fix/…`, `perf/…`,
  `test/…`, `build/…`, `docs/…`), one topic per branch and pull request.
  For Claude Code, `.claude/settings.json` denies force pushes and pushes to
  `main`. Other agents find these rules through `AGENTS.md`.
- Flow: branch → PR → CI green → review → device test on Xiaomi/HyperOS → merge.
  The repository owner merges after the device test unless they explicitly ask
  otherwise.
- PR descriptions follow `.github/pull_request_template.md`: the sections
  **Problem**, **Changes**, **Validation** (plus **Not included** where useful),
  in English, and its checklist. State exactly what CI checked and what still
  needs a device test.
- Commit messages: imperative English subject (≤ 72 chars), body explains why.
- Claude Code skills in `.claude/skills`: `/new-screen` for new screens and
  cards, `/device-checklist` for the device-test part of a PR description.
  The read-only subagent `blocker-guard` (`.claude/agents`) checks a diff
  against hard rules 1 and 2, including indirect effects on the blocker; run
  it before opening a PR that touches `app/src/main`, Gradle files or ProGuard
  rules. The "Blocker rules" workflow checks the mechanical part of these rules
  on every pushed branch without an LLM; the agent covers indirect effects. The agent's
  verdict is never weaker than the workflow's (`BLOCKER AREA` means at least
  `INDIRECT`): it may raise the requirement, not lower it. Keep skills and
  agents in step with this file when conventions change.
- Do not put model names or IDs, or links to Claude sessions (no
  `Claude-Session:` trailers or `claude.ai/code/session_…` URLs), into commits,
  PRs, code or docs.

## Hard rules

1. **Do not change foreground detection, polling intervals or blocking timings**
   (`blocking/detector`, poll/delay constants in `blocking/service`, device
   reliability profiles) without a reproducible bug. Fixes go around the stable
   blocker, not into its timing.
2. A change to `OverlayPolicyTest` expectations is a **behaviour change** of the
   blocking engine and needs the full device checklist.
3. "Keep Nown ready" (unused-app restrictions) and notifications are optional.
   They must never block onboarding, session start or session end. A
   greyed-out system switch is never treated as a granted exemption.
4. HyperOS autostart has no read API: it is a user confirmation, reset whenever
   the autostart screen is opened from Nown. The HyperOS step comes before
   Presence Guard: without autostart HyperOS stops the accessibility service on
   swipe-away while Android still lists it as on.
5. Readiness rules (permissions, NFC, HyperOS, session warning priority) live
   only in `ProtectionStatus`. Never recombine the raw flags elsewhere; read a
   status through `ProtectionStatusReader` and pass it to screens.
6. Session changes (start, finish, expiry, emergency unlock) go only through
   `SessionRuntimeCoordinator`, never through `SessionRepository` directly.
   The rules behind them (durations, focused time, expiry) live in
   `FocusSession`; the repository only persists.
7. UI requests from NFC travel as typed `Intent` extras, never via
   SharedPreferences. Before first-run setup is complete a puck tap only brings
   Nown to the front (`PuckTapResult.OpenSetup`).
8. Nown stays offline and on the device: no `INTERNET` permission, analytics,
   crash upload, cloud backup or device-to-device transfer of app data
   (`android:allowBackup="false"`, plus `res/xml/data_extraction_rules.xml`
   for Android 12+ and `res/xml/backup_rules.xml` for older versions, both
   excluding every data domain).

Some of these rules are checked mechanically. `ProjectRulesTest` fails CI on
package-boundary violations, direct `SessionRepository` mutations (rule 6), an
`INTERNET` permission in a source manifest and backup or transfer rules that let
data out (rule 8). The build itself fails when a variant's merged manifest, with
everything libraries contribute, contains `INTERNET`
(`verify<Variant>NoNetworkPermission` in `app/build.gradle.kts`). For Claude
Code, `.claude/settings.json`
runs `.claude/hooks/guard_edits.py` (needs `python3`) before every edit: it
denies adding `INTERNET` and asks before edits to the code covered by rules 1
and 2. `.claude/hooks/guard_attribution.py` denies commits and PR texts with
model names or IDs or links to Claude sessions, and reminds the agent to remove
the footer the GitHub tool appends after creating a PR. The "Attribution"
workflow checks the commits of every push (`scripts/check_attribution.py`, tests
in `scripts/test_attribution.py`). It runs on Gitea and cannot see PR titles or
descriptions, so nothing removes that footer automatically: remove it yourself. Branch protection is not enforced on this
private repository, so a red check is a finding for the owner, not a block.
The "Blocker rules" workflow (`scripts/check_blocker_rules.py`, tests in
`scripts/test_blocker_rules.py`) reports in its run log and job summary when a
pushed branch changes timing values
(`*_MS` / `*_MILLIS` constants, `ReliabilityProfile` intervals, also when moved),
numeric literals in rule 1 files, accessibility config attributes or
`OverlayPolicyTest` expectations; formatting-only changes do not count. When the
rule 1 or 2 paths change, update it together with `guard_edits.py`.
Extend both when a new rule can be checked mechanically.

## Build and test

- Android SDK `android-37.0`, Build Tools `37.0.0`, Gradle 9.9.1 (`./gradlew`).
  Code targets Java 17; the Gradle daemon runs on JDK 25
  (`gradle/gradle-daemon-jvm.properties`) and Gradle downloads it from
  `api.foojay.io` when no local JDK 25 is found.
- The canonical local and CI validation command is
  `./scripts/agent-check.sh`. It runs the same full Gradle task list as CI.
- While iterating, run only the tests a change touches; a filtered run takes
  seconds. Run `./scripts/agent-check.sh` before pushing.

  ```sh
  ./gradlew testDebugUnitTest --tests "com.nown.app.nfc.PuckTokenTest"    # one class
  ./gradlew testDebugUnitTest --tests "*OverlayPolicyTest*foreground*"    # matching test names
  ```

- Instrumented E2E tests live in `app/src/androidTest` and run in the separate
  "Android E2E" workflow on an emulator (`./gradlew connectedDebugAndroidTest`,
  see "CI runner notes" for KVM).
  Keep them few and robust: grant permissions via shell, start sessions through
  the coordinator, assert on Nown's own overlay window.
- `scripts/agent-setup.sh` installs JDK 25 and the SDK packages above on
  Debian/Ubuntu (idempotent); cloud agent environments run it as their setup
  script. When `compileSdk`, the SDK packages in the workflows or the daemon
  JDK change, update its versions too: CI runs `scripts/agent-setup.sh --check`
  before the build. `scripts/agent-check.sh` is the shared local/CI entry point
  for the complete Gradle validation task list.
- Cloud/agent environments need JDK 25 and the Android SDK installed locally
  (the foojay download is often blocked), access to `downloads.gradle.org` for
  the wrapper's Gradle distribution, and access to Maven Central including
  `gcp.mirrors.maven.org`, where it redirects Robolectric. Without that host
  `assemble*` still works, but `testDebugUnitTest` and `lintDebug` fail to
  resolve dependencies. Where a check cannot run, rely on CI and say so
  explicitly. Never claim a build or test passed that you did not see pass.
- In CI, Gradle asks Google's Maven Central mirror before Maven Central
  (`gradle/ci/maven-central-mirror.init.gradle.kts`, copied into `init.d` by
  the Android workflows): Maven Central rate-limits the runner's IP with HTTP
  429. The same script points Robolectric's own download of the Android
  framework JARs (`robolectric.dependency.repo.url`) to the mirror. Local
  builds and `settings.gradle.kts` do not use it; agents hitting 429 can pass
  the same file with `./gradlew -I <file>`.
- CI runs on Gitea Actions on every push (see "CI runner notes"). Artifacts of
  a run: `nown-debug-apk`, `nown-release-apk` (minified, debug-signed)
  and `nown-release-mapping`; on failure also `nown-ci-reports`.
- Results reach GitHub only through a bridge outside this repository
  (`thomasschulze/ci-tools`): one commit status per workflow
  (`Gitea CI / android-ci.yml`) and, for failed runs, a comment with an
  excerpt of the job log. The comment goes to the open PR whose head is the
  failed commit; a failed run on `main` (no PR) gets it as a comment on the
  commit itself. From bridge 1.4 there is one comment per PR and workflow,
  edited for each new failure and marked as resolved ("Gitea CI passed") once
  the workflow passes again; a failed status's "Details" link opens it. Read
  them with `gh api repos/thomasschulze/nown/commits/<sha>/status`,
  `…/issues/<pr>/comments` and `…/commits/<sha>/comments`.
  A failed Android CI or E2E run prints a failure digest between
  `=== NOWN FAILURE DIGEST BEGIN ===` and `=== NOWN FAILURE DIGEST END ===`
  (`scripts/ci_failure_digest.py`, tests in
  `scripts/test_ci_failure_digest.py`); read that block first. Advisory
  "Blocker rules" findings never fail a run and get no comment; from bridge
  1.4 the verdict is in that workflow's status description
  (`blocker-rules.yml: success, verdict RULE 1 (run …)`), the full report only
  in the Gitea run.
- Release signing uses `NOWN_KEYSTORE_FILE`, `NOWN_KEYSTORE_PASSWORD`,
  `NOWN_KEY_ALIAS` and `NOWN_KEY_PASSWORD`. Never commit keystores or
  passwords.

## CI runner notes

- The Android E2E workflow (`.github/workflows/android-e2e.yml`) runs inside an
  isolated job container on the Gitea runner, not on the Unraid host. Treat
  `/dev/kvm` as a host device passed into that job. Never create or reload host
  udev rules, or run `udevadm`, from inside a job container.
- On Unraid, the host must expose the character device `/dev/kvm`; the runner
  must pass it to job containers through its configuration:
  `container.options: "--device=/dev/kvm:/dev/kvm:rwm"`. Keep
  `privileged: false` and append the device option to any existing
  `container.options` rather than replacing existing options. The workflow
  checks that `/dev/kvm` exists and is readable/writable inside the job before
  starting the emulator. If that check fails, fix host/runner device access;
  do not add udev setup to the workflow.
- Runner configuration is deployment configuration, not repository content.
  Mount it read-only into the runner container and set `CONFIG_FILE` to its
  in-container path. Preserve the existing Docker socket and runner data /
  registration mounts. Never commit runner configuration, registration
  tokens, API tokens, secrets or machine-specific Unraid paths.
- GitHub-to-Gitea git mirroring copies branches and commits, not pull-request
  records or PR events. A GitHub PR may therefore be absent from Gitea. For a
  mirrored GitHub PR branch, use the Gitea workflow's `push` trigger (or
  `workflow_dispatch`) and compare the run's `head_sha` with the GitHub PR
  head SHA. Do not rely on a Gitea `pull_request` event unless a corresponding
  PR actually exists in Gitea.

## Code conventions

- **Testable logic is pure Kotlin.** Extract decisions from Android classes into
  small functions or classes with typed results (see `OverlayPolicy`,
  `ProtectionStatus`, `PuckTapHandler`, `PuckToken`, `StartSessionFlow`) and
  unit-test them. Results carry data, not UI text; screens map them to strings.
  Before refactoring untested behaviour, pin it with characterization tests.
- **Screens get Compose UI tests.** Extend `ComposeUiTest` (Robolectric, runs in
  `testDebugUnitTest`), build inputs with `protectionStatus()` and assert by
  string resource. Cover the user-visible decisions a change touches; system
  dialogs, real permissions, overlay, NFC and HyperOS stay device tests.
- **No main-thread I/O in composition.** Package-manager queries, icon loading
  and other expensive work run on `Dispatchers.IO` (`produceState`,
  `LaunchedEffect` + `withContext`).
- Dependencies are wired manually in `AppContainer`; keep it that way unless a
  change is agreed. `AppContainer` is the composition root: lower packages
  (`core`, `data`, `domain`, `session`, `device`, `blocking`, `nfc`) must not
  import `app`, and `core` must not import feature or blocking code. Pass
  concrete details in as parameters or ports instead. The one exception:
  Android entry points (services, `NfcUnlockActivity`, `MainActivity`) read the
  container from `NownApplication`. Composables never do: `NownApp` gets
  `NownAppController`, which holds the actions behind the main UI, and screens
  get plain values and callbacks.
- Onboarding order (`OnboardingStep` / `sequence()`) and start routing
  (`resolveStartSessionDestination`) list the requirements in the same order.
  Change both together, with their tests.
- Comments explain *why* (OEM quirks, ordering, timing), not what.
- Formatting is ktlint through Spotless, configured in `.editorconfig`
  (Android Studio style, 120 columns, trailing commas). Run
  `./gradlew spotlessApply` before committing; CI fails on `spotlessCheck`.
  Spotless also keeps Markdown, XML, YAML, JSON, Python and properties files
  free of trailing whitespace and ending in a newline. Kotlin compiler
  warnings and Android Lint warnings are errors.

## UI conventions

- Use the shared components in `core/ui` (`NownCard`, `NownBrandHeader`,
  `NownBackButton`, `NownPrimaryButton`, `NownChoiceChip`) instead of
  re-creating them. Extract a new shared component when a pattern appears in a
  second place.
- **Tokens only:** colors from `NownPalette`/`NownTheme` (no hex literals or
  `Color.White` in feature code), shapes from `NownShapes` by role, spacing from
  `NownSpacing`. Do not override the button container color; the theme's primary
  is Nown orange.
- Composable API order: required parameters, `modifier: Modifier = Modifier`,
  optional parameters, trailing content lambda. Callers control outer size via
  `modifier`. Every public composable that emits UI takes a `modifier` and
  applies it to its root. Callbacks are named in the present tense
  (`onDurationChange`, not `onDurationChanged`). Effects call callback
  parameters through `rememberUpdatedState`. ktlint enforces these with
  Compose Rules (`spotlessCheck`).
- Every component gets previews next to its implementation with
  `@NownComponentPreviews` and `NownPreviewSurface`, calling the real composable
  for its relevant states (use `PreviewParameterProvider` for enums).
- State that must survive rotation uses `rememberSaveable`. Store deadlines
  (elapsed realtime), not counters.
- User-facing text lives in `res/values/strings.xml`; use format arguments
  instead of string concatenation.
- The block overlay (`BlockOverlayController`) is native Views. Keep it visually
  aligned with the Compose design through `NownPalette` and
  `SessionTimeProgressView`.

## Documentation

- Update `REGRESSION_TESTS.md` with a concrete device check whenever behaviour
  changes.
- Keep `README.md` describing the current architecture. Record notable changes
  per app version in `CHANGELOG.md`.
