# Privacy

Everything runs on the device.

- **No network:** Nown has no `INTERNET` permission, no analytics and no crash
  upload. The build fails if a library brings the permission in.
- **No backup or transfer:** Android's cloud backup and device-to-device transfer
  are switched off for all of Nown's data. On a new phone Nown starts with
  onboarding, and the puck has to be paired again. A phone maker's own migration
  tool may ignore these rules.

## What it reads

- **Accessibility and Usage Access:** the package name of the app in front, and
  nothing else. Accessibility could read window content; Nown does not read
  screen text or input.
- **Installed apps:** names and icons, for the app picker, and which apps Android
  uses for calls, SMS, settings, clock, camera, maps and the home screen, so that
  these are never paused.
- **NFC:** the puck. Pairing writes a random 32-byte token to it.

## What it stores

In the app's private storage: the selected apps, the default duration, the current
session, whether onboarding is done, the HyperOS autostart confirmation, and the
totals for sessions, focus time and blocked attempts. Of the puck it keeps only
the SHA-256 hash of the token and the display ID derived from it.

Debug builds also write app package names and device details to the local log,
see [Development diagnostics](../REGRESSION_TESTS.md#development-diagnostics).
Release builds do not.
