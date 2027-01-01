# Setup

Nown asks for everything on first start, one step at a time. A session starts
only once the required steps are done and at least one app is selected; a start
with something missing leads straight to the missing step or the app picker.

## Required steps

In onboarding order:

1. **Puck:** NFC is on and a Nown puck is paired.
2. **HyperOS**, only on Xiaomi, Redmi and POCO: Battery **No restrictions** and
   **Background autostart**, see [HyperOS](#hyperos).
3. **Presence Guard** (Accessibility service): notices when a paused app opens
   and shows the block screen.
4. **App Activity Access** (Usage Access): a second, independent way to notice
   it.

During first-run setup a puck tap only brings Nown to the front. It never starts
a session or leaves the current step.

If Nown was installed from an APK file, Android 13 and newer may refuse to turn on
Presence Guard, and newer versions also App Activity Access, and call it a
restricted setting. After that refusal, open Nown's app info in Android's
settings, choose "Allow restricted settings" in the menu at the top right, and try
again. In some countries Google Play Protect blocks the installation itself,
because Nown uses an Accessibility service.

Nown opens the matching page in Android's settings for a step. If the phone does
not have that page or blocks it, Nown's own page in Android settings opens
instead, or a message asks you to look for the setting yourself.

## HyperOS

Xiaomi, Redmi and POCO phones need both settings before a session can start.
Without Background autostart, HyperOS stops Nown's accessibility service when the
app is swiped away and does not restart it, while Android keeps showing the
service as on. That is why this step comes before Presence Guard.

- **Battery:** Nown reads Android's battery-optimization state and asks for
  **No restrictions**.
- **Background autostart:** HyperOS has no reliable public way to read it. Nown
  opens the HyperOS screen as well as it can and stores your confirmation. The
  confirmation is reset whenever that screen is opened from Nown again.

## Optional settings

Neither of these ever blocks onboarding, a session start or a session end.

### Notifications

On Android 13 and newer, first-run onboarding ends with a "Stay informed" step
if notifications are not allowed yet. Allowing and "Not now" both continue.
Without notifications sessions run normally, but the session notification with
the time left and its "Action needed" warnings stays hidden. The Notifications
card in Settings opens Android's notification settings for Nown.

### Keep Nown ready

Android can take permissions away from apps that are not used for a long time.
The "Keep Nown ready" card in Settings shows whether that applies to Nown and
opens the Android setting. It checks again on resume and after returning from
Android's settings, offers a retry if the check fails, and is hidden where the
phone does not support the feature. No result marks the dashboard as not ready.

Android may show the switch as off and not editable while Nown runs. Nown does
not take that as a lasting exemption: the card shows what Android's API reports
and stores no confirmation.
