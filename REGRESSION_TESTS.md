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
