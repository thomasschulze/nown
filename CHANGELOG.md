# Changelog

Notable changes per app version. Ongoing work is tracked in pull requests; see
the README for the current architecture.

## Unreleased

Changes merged since 1.18; the version number has not been raised yet.

### Behaviour
- Stored changes made outside Nown's screens (by the session services or puck pairing) show while Nown stays open; the screens no longer depend on a refresh after each action.
- Reopening "Choose apps" shows the app list at once instead of a spinner; it reloads in the background.
- The in-app session countdown changes exactly when a second has passed instead of on its own one-second phase, so it no longer trails the session notification by up to a second; an expired session also ends on time.
- Nown's data no longer moves to a new phone on Android 12+ device-to-device transfer. `allowBackup="false"` only blocked cloud backup there; it would also have copied the per-device HyperOS autostart confirmation and a running session. After a migration Nown starts with onboarding and the puck has to be paired again (#37).
- The active session screen uses the singular for one paused app ("1 distracting app is taking a pause") (#36).
- Xiaomi / HyperOS onboarding asks for Battery "No restrictions" and Background autostart right after the puck, before Presence Guard and App activity. Without autostart HyperOS stopped the accessibility service when Nown was swiped away, so setup showed "Enable app guard" for a service Android listed as on. Start routing uses the same order (#31).
- Setup opened by a start request continues only with steps that are still missing (#31).
- A puck tap during first-run setup only brings Nown to the front; it no longer opens the app picker or the start confirmation (#29).
- The session notification appears immediately at session start instead of after Android's up-to-10 s deferral (#28).
- Onboarding asks for the notification permission in an optional last step; Settings has a Notifications card (#24).
- A puck tap on the block overlay brings Nown to the front with the end confirmation (#13).
- The emergency exit dialog keeps its countdown across rotation (#14).
- Duration chips use the theme colors (#15).
- Optional "Keep Nown ready" recommendation for unused-app restrictions in Settings (#10).

### Architecture and quality
- CI resolves Maven Central artifacts from Google's official mirror first (`gradle/ci/maven-central-mirror.init.gradle.kts`, CI only), with Maven Central as the fallback. Maven Central rate-limited the self-hosted runner's IP (HTTP 429), so Android CI failed while downloading the Robolectric runtime. The script also points Robolectric's own download of the Android framework JARs to the mirror (`robolectric.dependency.repo.url`); that download bypasses Gradle and made 11 Robolectric test classes fail on `main`.
- Android CI caches Robolectric's Android framework JARs (about 200 MB, `~/.m2/repository/org/robolectric`), keyed by the Robolectric version and the test SDK. Robolectric downloads them outside Gradle, so the Gradle cache never held them and every run downloaded them again.
- `ProtectionStatus` is the single source of readiness rules (#20); typed onboarding steps and UI actions (#21); package boundaries without cycles (#23); NFC pairing consolidated around `PuckToken` and `EnrollResult` (#26).
- Shared UI components and design tokens in `core/ui` (#11); app loading off the main thread (#17).
- Release builds are minified with R8 (#16).
- The build fails if a variant's merged manifest, including library manifests, requests `INTERNET` (#44).
- Tests: `OverlayPolicy` characterization tests (#18), Robolectric Compose UI tests (#25), and an emulator end-to-end smoke test in its own workflow (#27).
- `ProjectRulesTest` guards package boundaries, session changes through `SessionRuntimeCoordinator` and the offline manifest. Claude Code settings add an edit hook for hard rules 1, 2 and 8. `gradlew` is executable (#35).
- The "Attribution" workflow and a Claude Code hook reject Claude session links in commits and PR texts; agent tools add them by default. Model names and co-author trailers are allowed. The workflow removes the session footer from PR descriptions by itself.
- The "Blocker rules" workflow comments on pull requests that change timing values, poll intervals, the accessibility config or `OverlayPolicyTest` expectations (hard rules 1 and 2), without an LLM and without sending code out of GitHub Actions. The `blocker-guard` subagent runs the same check first and treats its verdict as the minimum, so the two never disagree downward.
- Compose UI tests use the v2 test rule (`StandardTestDispatcher`); the remaining Kotlin and Robolectric warnings in the test build are fixed (#43).
- Puck pairing decisions moved out of `MainActivity` into `PuckEnrollment` with a typed `EnrollmentStatus`, covered by unit tests (including one write per attempt when NFC reports a tag several times) and a Compose test for every pairing text.
- Settings gets the device name instead of the whole `DeviceProfile`; screens in `feature` now depend only on `core` and `domain`, which `ProjectRulesTest` checks. `DeviceProfileTest` covers the name shown in Settings.
- Durations on the start dialog, the dashboard's focus total and the session timer take their wording and unit symbols from `strings.xml` (`core/ui/DurationText.kt`) instead of hard-coded "min", "h", "m" and "d"; the shown text is unchanged and covered by `DurationTextTest`.
- `domain` and `data` no longer depend on Compose: `LaunchableApp` carries no icon, `AppRepository` returns the icon as an Android `Bitmap` (`InstalledApp`), and the picker draws its own `AppPickerItem`. `ProjectRulesTest` keeps Compose out of both packages.
- The puck pairing is stored by `PuckPairingRepository` in `data`; `NfcRepository` only reads and writes the tag. Existing pairings keep working (same keys, pinned by a test), and `ProjectRulesTest` keeps `PreferenceKeys` and `PreferencesDataSource` inside `data`.
- The main UI observes one `NownAppState` from `NownAppController` instead of a refresh counter that `MainActivity` and about eight UI actions had to raise by hand. Stored data is reread after every committed write (`PreferencesDataSource.revision`), system state after `refreshSystem()`; reads run off the main thread and pause in the background (`lifecycle-runtime-compose`, already a transitive dependency). `kotlinx-coroutines-test` is added for the controller's flow tests.
- CI moved from GitHub Actions to a self-hosted Gitea Actions runner that mirrors the repository. Mirroring carries branches and commits but no pull requests, so all workflows run on `push`. "Blocker rules" reports in the run log and job summary instead of a PR comment; "Attribution" checks commits only, so PR descriptions (including the session footer the GitHub tool appends) are no longer checked or cleaned by CI. Android E2E checks that the runner passes `/dev/kvm` into the job instead of writing host udev rules, and installs the emulator's `libx11-xcb1` dependency.
- A failed Android CI or Android E2E run prints a failure digest between `=== NOWN FAILURE DIGEST BEGIN/END ===` markers (`scripts/ci_failure_digest.py`): failed tests with assertion and stack trace, lint issues, Kotlin compiler errors and Gradle's "What went wrong". It also goes to the job summary and as annotations. The GitHub bridge forwarded only the tail of the job log, which post-job steps filled, so a failed test never showed its name or message on the PR. Unit tests now log failures in full, and Android CI uploads `nown-ci-reports` on failure. When Android E2E's KVM check fails it prints the job's user, capabilities, uid map, the device's permissions and the error from opening it, which tells a device-cgroup denial (`/dev/kvm` mounted instead of passed with `--device`) from a permission or user-namespace problem.
- Spotless no longer walks `build/` while checking text files. It walked all build output before filtering it out, so a resource-merge task deleting a directory there could fail `spotlessCheck` with "Could not read path". `.gitignore` and `.gitattributes`, which Gradle's default excludes had always hidden from it, are now checked too.
- Session rules (duration limits, focused time, expiry, restoring a stored session) live in `FocusSession`; `SessionRuntimeCoordinator` owns the lifecycle and writes through a `SessionStore` port, so `SessionRepository` only persists. New unit and Robolectric tests pin the session lifecycle.
- `NownAppController` holds the actions behind the main UI (start confirmation, end, expiry, autostart review, onboarding, selection cleanup); `NownApp` only renders and navigates and no longer looks up the container. `ProjectRulesTest` keeps composables away from the container.
- `device` no longer depends on `nfc`: `ProtectionStatusReader` gets the pairing state as a function; `ProjectRulesTest` keeps `device` free of feature, NFC, blocking and session code.
- Start routing takes a `ProtectionStatus` instead of single flags; the rule that a recognized puck tap proves the puck lives in `ProtectionStatus.afterPuckTap()` (hard rule 5). The routing order is unchanged.
- NFC: reading the token straight from a tag always closes the tag connection, also when the read fails; tag and token-record parsing live in one place (`NfcIntents.kt`) and recognizing the paired puck is unit-tested.
- The session notification's content (remaining time, profile, which warning to show) is decided in `SessionNotificationContent` and unit-tested; the foreground service only turns it into text.
- Compose UI test for the emergency exit dialog: the 60-second lock, Cancel, confirm, and the wait across rotation (#45).
- Lint cleanup: obsolete SDK check and `-v26` resource folder removed, KTX `toUri()`, `mutableIntStateOf`; `commit()` for preferences is kept on purpose and documented (#36).
- Agent readiness: configuration cache, build cache and parallel builds on; keystores and `keystore.properties` ignored by git; `AGENTS.md` points other coding agents to `CLAUDE.md`; Claude Code settings deny force pushes and pushes to `main`; README build notes match the JDK 25 daemon and the tracked wrapper JAR (#46).
- Standard Gradle 9.8.1 wrapper with a pinned distribution checksum replaces the hand-written `gradlew`; CI runs `./gradlew` and validates the wrapper JAR instead of installing Gradle separately (#47).
- Gradle 9.9.1 (wrapper JAR and distribution checksum updated).
- Kotlin and Gradle scripts are formatted with ktlint through Spotless (`.editorconfig`); CI runs `spotlessCheck`. The one-time reformat leaves the compiled code unchanged apart from line numbers and Compose source positions. Other text files are checked for trailing whitespace and a final newline. Kotlin compiler warnings and Android Lint warnings are errors (#48).
- `scripts/agent-setup.sh` sets up JDK 25 and the Android SDK packages on Debian/Ubuntu for agents and new machines; CI checks that its versions match `compileSdk`, the workflows and the daemon JDK (#49).
- ktlint runs Compose Rules: public composables take a `modifier`, callbacks are named in the present tense (`onDurationChange`, `onSelectionChange`, `onPendingUiActionConsume`), and effects call callback parameters through `rememberUpdatedState` (#50).
- Puck display IDs are formatted with `Locale.ROOT`, independent of the device language (unchanged output, now covered by a test); puck pairing catches `Exception` instead of `Throwable`, so JVM errors are no longer swallowed.
- Claude Code subagent `blocker-guard` reviews a diff against hard rules 1 and 2, including indirect effects on the blocker that the path-based edit hook misses (#62).

## 1.18 HyperOS reliability gating

- Xiaomi / Redmi / POCO devices now require both HyperOS reliability requirements before a focus session can start.
- Battery reliability remains system-checked through Android battery-optimization state; onboarding asks the user to set Nown to **No restrictions**.
- Background autostart is opened through a best-effort HyperOS settings route and is stored as an explicit **user confirmation**, because HyperOS exposes no reliable public read API for that setting.
- The HyperOS onboarding step has no skip action. **Go to Nown** remains disabled until both requirements are complete.
- Dashboard, Settings, NFC start routing, active-session warnings and the foreground-service notification all use the same combined HyperOS readiness rule.
- Required setup steps no longer show a generic “Not now” action; only the intro can be skipped, and an active NFC enrollment can be cancelled.

## 1.17.2 code-health pass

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
