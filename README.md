# Nown

*Own your now.* Nown is an Android app that helps you stay off your phone for a
while. You pick the apps that distract you and start a timed session, from the
app or by tapping your phone on a small NFC tag, the puck. Until the time is up,
Nown pauses those apps.

## How it works

1. **Choose** the distracting apps and a duration.
2. **Start** from the dashboard, or tap the puck and confirm.
3. **Focus.** Opening a paused app shows a block screen with the time left
   instead of the app.
4. **End early** by tapping the puck again and confirming. If the puck is lost,
   there is an emergency exit, which makes you wait 60 seconds first.

Nown recognises common phone, messaging, maps, clock, camera and settings apps and
never pauses them.

## Under the hood

- **Kotlin and Jetpack Compose** with Material 3, and no third-party runtime
  dependencies.
- **Reliable blocking:** an Accessibility service and Android's usage statistics
  watch independently which app is in front, and a foreground service keeps the
  session alive. Xiaomi's HyperOS stops background apps, so there Nown insists on
  two system settings before a session can start.
- **Testable decisions:** what to block, when to show the block screen and what a
  puck tap means are plain Kotlin with unit tests. UI tests run on the JVM, and an
  end-to-end test drives the real block screen on an emulator.
- **Rules that check themselves:** CI fails if the app asks for internet access or
  if code crosses a package boundary.

[Architecture](docs/architecture.md) shows how the parts fit together.

## Privacy

Nown works entirely on the phone: no internet permission, no analytics, no cloud
backup. It sees which app is in front, never what you read or type.
[What it reads and stores](docs/privacy.md)

## Try it

You need a phone with Android 8.0 or newer and NFC, and a writable NFC tag as your
puck.

From version 1.19 on, each [release](https://github.com/thomasschulze/nown/releases)
comes with a signed APK. To build Nown yourself, connect a phone and run
`./gradlew installDebug`; this needs the Android SDK. Android does not install one
over the other, so uninstall Nown before you switch, which deletes its pairing and settings.
[Build, test and release](docs/development.md) lists the versions the build needs.

On first start Nown guides you through pairing the puck and the permissions it
needs. [Setup](docs/setup.md) explains each step, and what Xiaomi, Redmi and POCO
phones need in addition.

## Documentation

| Page | What it covers |
| --- | --- |
| [Setup](docs/setup.md) | Puck, permissions, HyperOS, optional settings |
| [Privacy](docs/privacy.md) | What Nown reads, stores and never does |
| [Architecture](docs/architecture.md) | Packages, blocking engine, app layer |
| [UI system](docs/ui.md) | Shared components, design tokens, previews |
| [Development](docs/development.md) | Build, tests, release builds |
| [CI](docs/ci.md) | Workflows, artifacts, automatic rule checks |
| [Device checks](REGRESSION_TESTS.md) | What to test on a real phone |
| [Changelog](CHANGELOG.md) | Notable changes per version |

Changes go through feature branch → pull request → CI → review → device test →
merge. [CLAUDE.md](CLAUDE.md) holds the project's rules, for people and coding
agents alike; issues start from the templates in `.github/ISSUE_TEMPLATE/`.

Released under the [MIT License](LICENSE), except for a few
[third-party files](THIRD_PARTY_NOTICES.md).
