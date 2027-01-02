# Changelog

Notable changes per app version. Ongoing work is tracked in pull requests; see
[docs/architecture.md](docs/architecture.md) for the current architecture.

## 1.19 Essential apps and a more reliable setup

Nown pauses distracting apps during a timed session, which you start in the app or
by tapping your phone on a small NFC tag, the puck. In this version setup, puck and
session display are more reliable, and the code behind them was reorganised and
covered with tests.

### New
- Nown asks Android which apps are essential (phone, SMS, settings, clock, camera and maps) instead of comparing English app names. They are recognised in every language and can never be paused, also when you change a default app during a session. An app is no longer protected only because it is called "Clock" or "Messages". No new permission.
- Optional notifications: a last onboarding step asks for the permission, and Settings has a Notifications card (#24).
- Optional "Keep Nown ready" card in Settings: shows whether Android may take permissions away because Nown was not used for a long time (#10).

### Improved
- On Xiaomi, Redmi and POCO phones, setup asks for the battery and autostart settings right after the puck. Without autostart, HyperOS stopped the accessibility service when Nown was swiped away, and setup then asked to enable a service that Android listed as on (#31).
- Setup opened by a session start shows only the steps that are still missing (#31).
- Nown opens without its fixed 0.9-second splash, which also ran after every rotation and when a puck tap started Nown. Android's own starting screen shows the logo instead.
- The session notification appears at once instead of up to 10 seconds after the start (#28).
- Changes made by a running session or by pairing a puck show at once while Nown is open.
- The selected time on the start screen is filled with clay instead of slightly lighter, so it is clear at a glance.
- "Choose apps" shows the list at once when opened again, and marks launchers as always available.

### Fixed
- A puck tap on the block screen brings Nown to the front with the question whether to end the session (#13).
- A puck tap after Nown was closed no longer opens a setup step although everything is ready (#9).
- Leaving Settings while reconnecting a puck cancels the attempt, so the next tap is no longer taken as a new pairing (#8).
- A puck tap during first-run setup no longer opens the app picker or the start confirmation (#29).
- The emergency exit keeps its 60-second countdown when the phone is rotated (#14).
- The countdown in the app no longer trails the session notification by up to a second, and an expired session ends on time.
- A system settings page that is missing or blocked on a phone no longer crashes Nown. Nown's page in Android settings opens instead, or a short message appears.
- The session screen uses the singular for one paused app (#36).
- Dialogs and the borders of the time buttons and of the buttons in Settings and HyperOS setup use Nown's warm colors instead of Material's default lilac.
- Settings no longer advertises "Routines & Schedules – PRO", which never existed.

### Privacy
- Nown's data no longer moves to a new phone with the device-to-device transfer of Android 12 and newer, which the switched-off cloud backup did not cover. On a new phone Nown starts with onboarding, and the puck has to be paired again (#37).
- The build fails if the app or one of its libraries requests internet access (#44).

### Under the hood
- **Architecture:** one place each decides whether Nown is ready (`ProtectionStatus`, #20), what a session may do (`FocusSession`) and when it changes (`SessionRuntimeCoordinator`). The screens observe one app state instead of being refreshed by hand. Packages depend on each other without cycles (#23), and `ProjectRulesTest` keeps it that way.
- **Tests:** unit tests for blocking decisions (#18), session lifecycle and puck pairing, Compose UI tests on the JVM (#25), and an end-to-end test that drives the real block screen on an emulator (#27).
- **Release builds** are minified with R8 (#16).
- **Design system:** shared components and design tokens in `core/ui` (#11). All texts, also durations, come from the string resources.
- **Loading:** app lists and icons load off the main thread (#17), and so does stored data after the first read (#76).

### Project and CI
- Nown is released under the MIT License. The README is a short overview, and the details are in `docs/`.
- GitHub Actions runs formatting, tests, lint and both builds on every pull request, prints the cause of a failure in one block, and comments on changes to the blocking engine's timing.
- Kotlin is formatted with ktlint and Compose Rules (#48, #50). Compiler and lint warnings are errors.
- The build uses Gradle 9.9.1 through the standard wrapper with a pinned checksum (#47, #53), and `scripts/agent-setup.sh` sets up a new machine (#49).
- Coding agents follow the same written rules as people (`CLAUDE.md`), backed by hooks and CI checks.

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
