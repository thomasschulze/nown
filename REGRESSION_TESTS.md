# Nown blocking regression checklist

Run this list before changing `blocking/service`, `blocking/detector`, or `blocking/overlay` behavior.
Use at least one standard Android device/emulator and the Xiaomi/HyperOS demo device with **Battery > No restrictions** and Background autostart enabled.

## Release build

CI also builds the minified release (`nown-release-apk`, R8 + resource shrinking,
debug-signed when no upload keystore is configured). Before a store release, run
the quick smoke test below on that APK as well: R8 problems usually only show at
runtime (Accessibility service start, NFC dispatch, overlay, session end).

## App loading and idle dashboard

- Open "Choose apps": a short spinner may appear on first open, then the list.
  Selection, search and the selected count behave as before. Leave and return
  (e.g. via Home): the list stays visible while it reloads. Go back to the
  dashboard and open "Choose apps" again: the list appears at once, without a
  spinner.
- Uninstall a selected app, return to Nown: it disappears from the selection
  count without a visible delay on resume.
- During a session the countdown still updates every second and an expired
  session ends on its own, also after returning from the background.
- During a session, pull down the notification shade over Nown and compare the
  in-app countdown with the session notification for half a minute: the app is
  never behind; it shows the same second or one less. The notification updates
  on its own one-second timer and may trail by up to a second.
- Changes made outside the UI show while Nown stays open (nothing is refreshed
  by leaving and returning):
  - start a 1-minute session and keep the session screen open until it ends:
    the dashboard appears and SESSIONS goes up by one;
  - in split screen, Nown next to a selected app during a session, open the
    selected app: DISTRACTIONS on Nown's dashboard rises once the session ends;
  - pair a puck in Settings: its ID appears on the Settings card and the
    dashboard without leaving the screen;
  - allow notifications in the last onboarding step: the step shows them as on
    at once.

## Protection status

Readiness now comes from one `ProtectionStatus`. Check that every surface still
agrees after each change below (dashboard status row, Settings cards, start via
button and puck, active-session warning card, session notification):

- Turn NFC off: dashboard puck line shows "NFC disabled", Settings offers the
  NFC action, start routes to the puck step, the session card and notification
  name NFC.
- Revoke Usage Access during a session: card and notification name the
  permission; the dashboard permissions line shows "Action needed".
- HyperOS: open the autostart screen from Settings and return. The confirmation
  is reset everywhere (Settings, the HyperOS onboarding step, start routing, session
  warning, notification) until confirmed again.

## Onboarding steps and start requests

- Fresh install on Xiaomi: onboarding runs Intro → Puck → HyperOS → Presence
  Guard → App activity; Back walks the same steps in reverse and leaves
  onboarding from the intro. App activity finishes onboarding (or leads to the
  optional notifications step). On a non-Xiaomi device the HyperOS step never
  appears.
- Fresh install on Xiaomi, HyperOS step done (Background autostart enabled and
  confirmed), Presence Guard enabled: swipe Nown out of recents and reopen it.
  The Presence Guard step shows Continue, not "Enable app guard". Without
  Background autostart HyperOS stops the service on swipe-away while Android
  still lists it as on; that is why the HyperOS step comes first.
- Setup opened by a start request continues only with steps that are still
  missing: with only the autostart confirmation missing, the HyperOS step ends
  with "Go to Nown" and does not show Presence Guard or App activity again.
- With one prerequisite missing (e.g. Usage Access revoked), tap the puck: Nown
  opens exactly that onboarding step without vibrating. With everything ready,
  the puck vibrates and opens the start confirmation.
- Let a short session expire while Nown is open and while it is in the
  background: it ends on its own and the dashboard returns.

## No backup or device transfer

- If two devices are available: set up the second one from the first with
  Android's "Copy apps & data" (and, on Xiaomi, the system's own migration
  tool). Nown on the new device starts with onboarding, has no paired puck, no
  selected apps and no HyperOS autostart confirmation, and shows no active
  session. Note which migration tool was used: vendor tools may bypass
  Android's extraction rules.

## Package boundaries and session ownership

- Settings and dashboard still show Presence Guard as enabled after it was
  turned on (accessibility check now receives the service component).
- During a session, tap the session notification: Nown opens on the active
  session screen. Tap the puck on a blocked app: Nown opens with the end
  confirmation (both now use the launcher intent).
- Let a session expire with Nown in the background: the session notification
  disappears and blocking stops.
- Pick 45 min, start, end the session, then change the preset on the dashboard:
  the dashboard keeps the selected duration, and starting a session no longer
  rewrites it.
- Note the dashboard's session count and focus total. End one session early
  with the puck after a few minutes, let a second one (1 min) expire, and end a
  third with the emergency exit: each adds one session, and the focus total
  grows by the minutes actually focused (the full minute for the expired one).

## Notifications (optional)

- Fresh install on Android 13+: after the last required step (HyperOS on
  Xiaomi, App activity elsewhere) onboarding shows "Stay informed". "Allow
  notifications" opens the system dialog; allowing and declining both continue
  to the dashboard. "Not now" skips the dialog. Back returns to the previous
  step.
- With notifications allowed, start a session: the "Nown session active"
  notification appears immediately (not seconds later) and shows the time
  left; tapping it opens the session screen. Same for a puck start.
  Turn Presence Guard off during the session: the notification switches to
  "Action needed".
- Start a 90-minute session on the Xiaomi device: the notification reads
  "1:29 h remaining · HyperOS reliability mode" (hours and minutes). Start a
  5-minute one: it counts down as "4:59 remaining · HyperOS reliability mode".
  On a non-Xiaomi device the suffix is "reliability mode".
- Decline notifications: sessions still start and block normally. Settings
  shows Notifications as "Off"; its button opens Android's notification
  settings for Nown, and the card shows "Enabled" after turning them on.
- Being routed into setup by a start attempt (e.g. missing Usage Access) never
  shows the notifications step.

## NFC pairing and taps

- Pair a puck in Settings: it vibrates once, shows "Nown NW-XXXX-XXXX connected
  successfully." and keeping it on the antenna does not start a session.
- An existing pairing from before this change still works without re-pairing
  (install over the previous build when signing allows it).
- Tap to start, keep the puck on the antenna: exactly one action. Tap again
  during the session: end confirmation, no immediate end.
- Tap a foreign NFC tag: "unrecognized puck" toast, no vibration.
- First-run setup, puck already paired: on "Make it reliable" open Android's
  Usage Access screen and tap the puck. Nown returns to the same step; no app
  picker, no start confirmation, no vibration. Same on every later step.
- First-run setup, swipe Nown out of recents, tap the puck: Nown opens at the
  start of setup, exactly like the app icon. Steps already done show Continue.
- Try pairing a write-protected or unsuitable tag if one is at hand: the
  matching error text appears.

## Quick smoke test

Run this after every build that could affect session start, NFC, app blocking, lifecycle, or HyperOS setup:

1. **Cold start:** start a session, go Home, cold-start a selected app. The blocker must appear immediately.
2. **Already-open app:** open a selected app before the session, start the session, then return through Recents. The blocker must appear immediately.
3. **Switching:** alternate selected app -> Home -> selected app and selected app -> Nown -> selected app several times. No flicker, delay, or blocker over Nown.
4. **Puck:** start with the puck, keep it on the antenna, and verify one action only. During the session, tap again and verify end confirmation without an immediate end.
   **Puck on the blocker:** open a selected app so the blocker is shown, then tap the puck. Nown must come to the front with the end confirmation immediately (no blocker over it). Cancel the dialog and press Back or open the app from Recents: the blocker must return. Confirm instead: the session ends and the app is usable.
5. **HyperOS:** with either Battery > No restrictions or Background autostart confirmation missing, start must route to HyperOS setup instead of starting.
6. **Runtime:** remove Nown from Recents during an active session, then open a selected app. Blocking must remain active; reopening Nown restores the active-session screen.
7. **End:** finish the session and verify the blocker disappears, the foreground service stops, and selected apps are immediately usable.

## Automated baseline

CI runs the pure regression tests on every pull request. They currently lock down:

- deterministic start-routing priority and destination/action mappings,
- the blocking-policy invariant that only selected, blockable apps are blocked during an active session,
- live selection reads so stale package selections are not captured by the blocking rule,
- the focus-session rules (duration limits, active window, remaining and
  focused time, restoring a stored session) and the session lifecycle through
  `SessionRuntimeCoordinator`: start, finish, expiry, emergency unlock,
  statistics and the foreground-service anchor,
- the actions behind the main UI (`NownAppControllerTest`): start confirmation
  with revalidation, end, emergency unlock, expiry, autostart review,
  onboarding completion and selection cleanup, and the observable state:
  every stored change from the UI or a service shows without a refresh, system
  state is reread on `refreshSystem()`, reads run on their own dispatcher and
  not at all while nobody collects (`PreferencesDataSourceTest` counts every
  write path); `NownAppTest` drives the start flow from the dashboard through
  the confirmation to the session screen and checks that a session ended or a
  blocked attempt recorded outside the UI shows at once.
- recognizing the paired puck in an NFC dispatch intent (`NfcRepositoryTest`):
  token record among other records, MIME type in any case, foreign tokens and
  missing pairings rejected.
- opening system settings pages (`SettingsPagesTest`): a missing or blocked page
  falls back to Nown's app details, then to a message.
- the real main screen (`MainActivityTest`): it shows without a wait, the
  starting screen is styled in light and dark mode on Android 11 and 15, and its
  logo does not stay behind the UI.
- the session notification content (`SessionNotificationContentTest`): time
  format below and above one hour, profile, and which warning shows which text.
- the overlay decisions of the blocking engine (`OverlayPolicyTest`): which
  foreground signal blocks, requests leaving or is ignored, how the monitor picks
  its candidate, when an exit is scheduled or cancelled, and which source wins
  when an exit is confirmed. A change to these tests is a behaviour change and
  needs the full device checklist.

Compose UI tests (Robolectric, also in `testDebugUnitTest`) click through the
real screens with fake inputs: onboarding order, Back, skip, required-step
actions, puck-write cancel, the HyperOS gate and the optional notifications step;
session warnings and their actions; dashboard actions, presets and status rows; Settings puck, NFC,
Presence Guard and notifications actions. They do not cover system dialogs, real permissions,
the accessibility overlay, NFC hardware or HyperOS behaviour.

The emulator E2E workflow (`BlockingSmokeTest`) additionally runs the real
blocking engine on API 35: session notification, overlay over a selected app,
"Close", session end and an unblocked app afterwards. It does not cover NFC,
OEM process management or HyperOS.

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
- With the phone set to German, "Choose apps" shows the phone, messages, clock, settings, camera and maps apps as "Always available for your safety", without a checkbox. No app you would want to pause is marked that way (any preinstalled app that handles calls, alarms, the camera or map links is).
- Select another phone or SMS app (one without `dialer` or `telecom` in its package name, as those are always protected), start a session, then make it the default in Android's settings without opening Nown: it opens without the blocker, at the latest after a brief flash on the first try. After opening Nown it is no longer selected.
- Make the previous app the default again and reopen Nown: the other app can be selected again and is then blocked in a session, and the preinstalled phone app stays protected throughout.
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
- Active session with one selected app reads "1 distracting app is taking a pause"; with several apps the plural form.
- After a fresh install (uninstall first: HyperOS caches launcher icons), the Nown logo, not the default Android icon, appears on the home screen, in the app drawer, in Settings → Apps and in Recents.
- Close Nown (swipe it away) and open it from the home screen, once in light and
  once in dark system mode: the logo shows on the light app background, not cut
  off, and the app follows at once, without a second splash. Rotate the phone and
  tap the puck with Nown open: no splash or logo appears in between. On Android 11
  or older the same logo shows, and it never stays visible behind a screen.
- During a session, swipe Nown out of Recents, open a selected app and tap the
  puck on the blocker: Nown comes to the front with the end confirmation, and the
  blocker neither lingers nor flickers over it.

### Shared cards

- In Settings, check the puck, permission, device, notifications and optional
  unused-app cards. No card advertises functions Nown does not have. Borders,
  corners, text wrapping and button positions should match main; settings/retry
  actions must still work.
- Tap every button in Settings that leads to a system page (accessibility, app
  activity, battery, autostart, notifications, unused-app setting, and NFC while
  it is off). Each opens its page, or Nown's page in Android settings where the
  phone has no such page; Nown never closes.
- In HyperOS setup, check both requirement cards, including the autostart
  confirmation button. Required setup must still gate Continue as before.
- During a session, check the early-stop card and the Emergency exit dialog.
  Cancel the dialog and verify the session remains active.
- Open the Emergency exit dialog, wait a few seconds and rotate the phone. The
  dialog must stay open and the countdown continue from where it was, not
  restart at 60. Cancel and reopen: the countdown starts again at 60.
- Turn NFC off during a session to show the warning card. Its orange border,
  warning text and NFC settings action must remain intact. Restore NFC afterwards.
- On a Xiaomi device without NFC hardware (or with battery restriction active and
  NFC unavailable), the session warning must name the HyperOS battery setting,
  never "NFC off" with an NFC button.
- Dashboard "Start focus" and the onboarding primary button keep their size and
  color; with large fonts their labels wrap instead of being clipped.
- No lilac anywhere: the start, end and Emergency exit dialogs are cream like the
  cards, also behind the locked "End Session" button. The borders of the time
  buttons and of the outlined buttons in Settings and HyperOS setup are beige.
- Time buttons: the selected one is filled with clay and has a white label, and
  TalkBack announces it as selected. Type a custom time that has no button, such
  as 50: none is filled. Type 45: "45 min" is filled. Scroll the row to "8 hours"
  and select it, also with the largest font: label and fill stay whole.
- All cards share 18 dp inner padding (HyperOS setup cards were 16 dp, the
  early-stop card 20 dp). Content must still fit without awkward wrapping.
- Onboarding: the back arrow sits at the leading edge before the logo, as in
  Settings. It appears from the puck step on and works like system back,
  including cancelling an active puck write.
- Early-stop card: with a paired puck the text reads "Tap your paired Nown puck
  (ID) and confirm…"; without an ID the parentheses are absent.
- Repeat with large fonts, display scaling and landscape: card content should
  remain readable and actions reachable by scrolling.
- Run the existing Xiaomi/HyperOS quick smoke test before merging.

## HyperOS mandatory reliability setup

- On Xiaomi/Redmi/POCO, a start request with battery restrictions still enabled routes to the HyperOS onboarding step, also when Presence Guard or App activity is missing too.
- With battery ready but Background autostart not confirmed, both dashboard start and puck start still route to the HyperOS onboarding step.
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
- `unused_app.result`: raw AndroidX status and its mapped recommendation state.
  `unused_app.query_failed` reports a failed query. These debug-only entries do
  not inspect the Settings switch or infer an exemption from an active service.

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

## Optional unused-app recommendation

This recommendation is confined to Settings. It must never become an onboarding
or start prerequisite, including on Xiaomi/HyperOS with a greyed-out Android switch.

1. Fresh onboarding must finish after the existing required steps, without a
   “Keep Nown ready” page. Repeat with the Android setting enabled, disabled,
   unavailable and while the switch is off/greyed out.
2. Upgrading a prior PR #10 build while stuck on its old final step must return to
   the normal onboarding steps and allow completion once those requirements are met.
3. With all required permissions ready, button and paired-puck starts must reach
   confirmation regardless of the unused-app result. Repeat after Recents removal.
   A checking/error result must not delay or prevent starting.
4. Missing Presence Guard, Usage Access, NFC/pairing or required HyperOS setup must
   still route to its existing setup step. The optional card must not bypass these.
5. In Settings, read the card status, open Android settings and return. The status
   must refresh; errors offer retry, unsupported devices hide the card. Do not infer
   a permanent opt-out from a disabled switch. If Android prevents editing it,
   leave the setting as-is and confirm Nown remains usable.
6. Explicitly turn restrictions off while Nown is closed if the device permits it,
   then reopen Settings. Compare the displayed result with the debug API result.
   If they disagree with Android’s UI, record the discrepancy; do not mark it ready.
7. Start/end sessions and use the puck during a session. No unused-app warning
   replaces the active-session UI/notification or interrupts blocking. Repeat the
   Xiaomi/HyperOS quick smoke test.

Automated tests cover status mapping, refresh/error handling, and suppression of
outdated/duplicate responses. The existing start-flow and NFC tests continue to
validate the unchanged mandatory prerequisites.
