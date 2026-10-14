# Nown blocking regression checklist

Run this list before changing `blocking/service`, `blocking/detector`, or `blocking/overlay` behavior.
Use at least one standard Android device/emulator and the Xiaomi/HyperOS demo device with **Battery > No restrictions** and Background autostart enabled.

## Quick smoke test

Run this after every build that could affect session start, NFC, app blocking, lifecycle, or HyperOS setup:

1. **Cold start:** start a session, go Home, cold-start a selected app. The blocker must appear immediately.
2. **Already-open app:** open a selected app before the session, start the session, then return through Recents. The blocker must appear immediately.
3. **Switching:** alternate selected app -> Home -> selected app and selected app -> Nown -> selected app several times. No flicker, delay, or blocker over Nown.
4. **Puck:** start with the puck, keep it on the antenna, and verify one action only. During the session, tap again and verify end confirmation without an immediate end.
5. **HyperOS:** with either Battery > No restrictions or Background autostart confirmation missing, start must route to HyperOS setup instead of starting.
6. **Runtime:** remove Nown from Recents during an active session, then open a selected app. Blocking must remain active; reopening Nown restores the active-session screen.
7. **End:** finish the session and verify the blocker disappears, the foreground service stops, and selected apps are immediately usable.

## Automated baseline

CI runs the pure regression tests on every pull request. They currently lock down:

- deterministic start-routing priority and destination/action mappings,
- the blocking-policy invariant that only selected, blockable apps are blocked during an active session,
- live selection reads so stale package selections are not captured by the blocking rule,
- basic focus-session duration invariants.

The device checklist below remains mandatory for behavior that depends on Android services, OEM process management, Accessibility, Usage Access, NFC hardware, overlays, or HyperOS.

## Session start
- Button with no apps selected opens the app picker.
- Puck with no apps selected opens the same app picker.
- Missing Presence Guard opens its onboarding step from both button and puck.
- Missing App Activity Access opens its onboarding step from both button and puck.
- Xiaomi battery restriction opens HyperOS setup from both button and puck.
- When everything is ready, button and puck show the same start confirmation.
- Changing a prerequisite while the confirmation is visible is revalidated on confirm.

## Blocking
- Start a session, go Home, cold-start every selected app: blocker appears immediately.
- Start a session with a selected app already running: returning from Recents shows blocker immediately.
- Switch selected app -> Home -> selected app repeatedly: no flicker and no delayed miss.
- Switch selected app -> Nown -> selected app repeatedly: no flicker and no delayed miss.
- Open an allowed app during a session: no blocker.
- Home launcher, Phone, Settings and other protected packages never become blocked even if stale preferences contain them.
- Session expiry removes the blocker and restores selected apps.

## Puck
- Hold puck against the antenna: one action only until the tag is removed.
- Puck during active session opens end confirmation and does not end immediately.
- Cancel end confirmation: session remains active.
- Confirm end: blocker disappears and foreground service stops.
- Unknown puck does not start/end anything.

### Cancel reconnect before button start

With a working paired puck and all start prerequisites ready:

1. Open Settings and choose **Connect puck again**, but do not present a puck.
2. Return to the dashboard using the toolbar Back button. Start and confirm a session using the dashboard button.
3. Tap the existing puck: end confirmation must appear; the puck must not be rewritten, and its display ID must remain unchanged.
4. Cancel end confirmation, remove the puck, tap again and confirm end. Blocking and the foreground service must stop.
5. Repeat using Android system Back (including the Back gesture) instead of the toolbar button.
6. Repeat after leaving Settings, backgrounding and resuming Nown before starting the session. Enrollment must not re-arm on resume.
7. Reopen Settings after cancelling reconnect: no waiting-for-puck state remains, and explicitly starting and completing reconnect still works.

Also verify fresh onboarding still requires and completes puck pairing, and that leaving Settings after successful pairing retains the new pairing.

### NFC cold-start prerequisite handoff

- With all prerequisites ready and no active session, remove Nown from Recents, then scan the paired puck. The app must show Start confirmation directly, without a redundant App Guard page showing Enabled/Continue.
- Repeat several cold starts without reconnecting the puck.
- With App Guard genuinely disabled, repeat the cold-start scan. The app must still route to App Guard setup and must not start a session.
- With a session already active, remove Nown from Recents and scan the paired puck. End confirmation must appear; no start/setup flow and no immediate session end.

## Runtime resilience
- Disable Accessibility mid-session: Nown shows recovery warning and does not crash.
- Disable Usage Access mid-session: Nown shows recovery warning and does not crash.
- Disable NFC mid-session: session remains active; recovery warning explains that the puck cannot be used.
- Kill Nown UI while a session runs: blocking remains functional.
- Relaunch Nown during a session: active-session screen restores correctly.
- Reboot/process death with no active session does not replay an old picker/onboarding/confirmation request.

## UI / accessibility
- Test default font size, largest font size, display scaling and landscape.
- App blocker screen scrolls rather than clipping on small screens/large fonts.
- Dashboard active-session ring and app blocker ring render identically.

## HyperOS mandatory reliability setup

- On Xiaomi/Redmi/POCO, a start request with battery restrictions still enabled routes to onboarding step 4.
- With battery ready but Background autostart not confirmed, both dashboard start and puck start still route to onboarding step 4.
- HyperOS onboarding has no skip action. Continue/Go to Nown stays disabled until battery is ready and Background autostart is confirmed.
- Returning from battery settings refreshes the battery status without auto-advancing.
- Returning from autostart settings does not pretend to verify the OEM setting; the user must explicitly confirm it.
- Once both requirements are complete, dashboard start and puck start reach the same start confirmation dialog.

## Development diagnostics

Debug builds automatically emit local Logcat entries under `NownDiagnostics`.
Release builds use an empty implementation and do not collect or emit these entries.
No diagnostic screen, file export, network upload, or additional detector queries are added.

Capture while running the same Xiaomi/HyperOS smoke test (and on Pixel/Samsung when available):

```sh
adb logcat -v threadtime NownDiagnostics:D '*:S'
```

- `device.profile`: manufacturer, brand, model, reliability profile and Android API.
- `accessibility.event` / `accessibility.window`: existing detector results.
- `usage.foreground`: existing UsageEvents result, including no result.
- `overlay.show` / `overlay.hide`: successful overlay operations; failures have a `_failed` suffix.
- `session.start` / `session.end`: persisted session transitions, including expiry and emergency unlock.
- `unused_app.result`: the raw AndroidX status and its mapped setup state for each
  completed status query. `unused_app.query_failed` reports a failed query. These
  debug-only entries do not inspect the Settings switch or infer readiness from
  Accessibility, an active session, or process importance.

Every entry includes elapsed realtime in milliseconds for ordering. Consecutive equal
package results are suppressed independently per source; this is a transition trace,
not a poll counter. The two UsageStatsDetector instances share the same diagnostic
source, so entries describe observed results, not which service queried them.
No extra Accessibility or UsageStats reads are performed to fill gaps in the trace.

Check that start/end and overlay transitions match the visible behavior, including
expiry, Recents removal and reopening Nown. Missing event lines alone do not prove
a detection failure: a detector may not have been queried on that path.
Compare release behavior with the same smoke test and verify that a fresh release
process emits no `NownDiagnostics` entries. Logcat contains app package names and
device identity; review captured logs before sharing them.

## Unused-app restrictions setup (all supported Android devices)

This is independent of HyperOS autostart and battery settings. Test on Xiaomi/HyperOS
and a standard Android device/emulator. On Android 13+ the setting is normally
“Pause app activity if unused”; Android 11/12 and the Play services backport use
other labels for permission auto-reset / removing permissions and freeing space.

1. Fresh onboarding: with unused-app restrictions enabled, the new final setup step
   explains why the switch must be off and opens the app-specific Android setting.
2. Return without changing it: setup must still require action. No local confirmation
   checkbox can satisfy this requirement.
3. Disable the setting and return: the actual system result becomes ready. Continue
   remains an explicit action; returning from Settings does not auto-advance.
4. Completed setup: turn restrictions back on in Android settings. Dashboard and
   Settings must report action needed. Button and NFC start must route back to the
   unused-app setup step, including after removing Nown from Recents.
5. Turn restrictions back on while Start confirmation is visible. On return, pressing
   Confirm must re-read system status and route to setup without creating a session.
6. While a readiness query is pending, repeated Start taps must not queue sessions.
   Cancelling a confirmation must prevent a late result from starting a session,
   including when a new confirmation is subsequently opened.
7. During an active session, enabling restrictions must show a recovery card and
   notification hint after refresh. The session must continue; NFC end confirmation,
   normal end and emergency unlock must still work without this prerequisite.
8. Unsupported feature: no unusable settings step is required and session start is
   permitted when all other prerequisites are ready. On Android 8–10 with a supported
   verifier/backport, check the backport settings route and asynchronous status return.
9. A failed query shows an explicit retry state and must never be treated as ready.
   Returning from settings or choosing Check again re-runs the system check.
   If queries overlap, a start must use the newest completed check. A late response
   cannot restore an outdated ready state, and a superseded query must not keep a
   start waiting after the latest query has finished (covered by JVM regressions).
10. Repeat the existing full Xiaomi/HyperOS smoke test. Autostart and Battery > No
    restrictions remain separate requirements; this change does not prevent OEM
    SwipeUpClean or repair a disconnected Accessibility service.

### Persistent setting versus a temporarily disabled switch

- With no active session, close Nown, open its Android app settings and explicitly
  turn unused-app restrictions off. On the Xiaomi device this produces
  `AUTO_REVOKE_PERMISSIONS_IF_UNUSED: ignore`; `default` is not an explicit opt-out.
- Reopen Nown: setup must report disabled and permit Continue. Button/NFC start,
  cold start from Recents removal, session end and reopening must preserve readiness.
- After ending a session, close Nown and explicitly turn the setting on again.
  On reopening, button/NFC start must require unused-app setup, even with Presence
  Guard enabled. A running app/session may temporarily grey out or change the switch;
  this must never be used as a persistent exemption or saved confirmation.
- For a failing smoke test, capture `NownDiagnostics` while reopening Nown. With
  the manually disabled setting, `unused_app.result` should map to `DISABLED`;
  with it enabled/default on native Android, it should map to `ENABLED`. Record
  the log alongside the switch state and the read-only AppOp output. A disabled
  or greyed-out Settings control alone does not establish the persistent value.
