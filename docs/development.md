# Build, test and release

## What the build needs

| Tool | Version |
| --- | --- |
| Android SDK platform | `android-37.0` (compileSdk and targetSdk 37, minSdk 26) |
| Build Tools | `37.0.0` |
| JDK for the Gradle daemon | 25 (`gradle/gradle-daemon-jvm.properties`); the code targets Java 17 |
| Gradle | 9.9.1, from the wrapper |

On Debian/Ubuntu, `scripts/agent-setup.sh` installs JDK 25 and the SDK packages
and points the build at the SDK. It needs root or `sudo` and is safe to run
again. Elsewhere, Gradle downloads JDK 25 from `api.foojay.io` if it finds none.
`android-37.0` comes from SDK Manager channel 3.

When `compileSdk`, the SDK packages in the workflows or the daemon JDK change,
update the versions in `scripts/agent-setup.sh` too: CI runs it with `--check`
before the build.

Plugin and library versions live in `gradle/libs.versions.toml`. The Kotlin Gradle
plugin and the Compose compiler plugin share one version entry. `local.properties`,
IDE state and build outputs are not tracked; Android Studio recreates them.

### Cloud and agent environments

Use `scripts/agent-setup.sh` as the setup script. JDK 25 and the SDK have to be
installed locally, as the foojay download is often blocked. The script needs
access to `dl.google.com` and the distribution's apt mirror, the build to

- `downloads.gradle.org` for the wrapper's Gradle distribution,
- Google Maven,
- Maven Central including `gcp.mirrors.maven.org`, where it redirects Robolectric.
  Without that host `assemble*` still works, but `testDebugUnitTest` and
  `lintDebug` fail to resolve dependencies.

If Maven Central answers with HTTP 429, use the mirror that CI uses:
`./gradlew -I gradle/ci/maven-central-mirror.init.gradle.kts <task>`.

## Build and check

```sh
./gradlew assembleDebug        # the debug APK
./gradlew spotlessApply        # fix formatting
./scripts/agent-check.sh       # everything Android CI runs in Gradle; before pushing
```

While iterating, run only the tests a change touches:

```sh
./gradlew testDebugUnitTest --tests "com.nown.app.nfc.PuckTokenTest"    # one class
./gradlew testDebugUnitTest --tests "*OverlayPolicyTest*foreground*"    # matching test names
python3 -m unittest discover -s scripts -p 'test_*.py'                  # the Python scripts
```

Kotlin code and Gradle scripts are formatted with ktlint through Spotless; the
rules live in `.editorconfig`. Other text files (Markdown, XML, YAML, JSON,
Python, properties) are checked for trailing whitespace and a final newline.
Kotlin compiler warnings and Android Lint warnings fail the build.

## Tests

- **Unit tests** (`app/src/test`) cover the pure logic, each in the package of the
  class it tests. What they pin down is listed under
  [Automated baseline](../REGRESSION_TESTS.md#automated-baseline); besides that,
  they cover onboarding order and step skipping, readiness and session warnings
  (`ProtectionStatusTest`), the emergency countdown, puck taps and tokens, and UI
  state. `SessionRuntimeCoordinatorTest` runs the session lifecycle against
  in-memory ports, `SessionLifecycleTest` on real SharedPreferences.
- **Compose UI tests** (`app/src/test/.../feature`, Robolectric) click through
  onboarding, active session including the emergency exit's 60-second wait,
  dashboard and Settings with fake `ProtectionStatus` inputs. They run on the JVM
  inside `testDebugUnitTest`. `ComposeUiTest` is the base class.
  `MainActivityTest` (in `app/`) starts the real activity with the real container.
- **Project rules** (`ProjectRulesTest`) read the source tree and fail on
  - package-boundary violations: lower packages using `app`, `core` using feature
    or blocking code, `device` using feature, NFC, blocking or session code,
    screens in `feature` using anything but `core` and `domain`, composables using
    the container,
  - Compose types in `domain` or `data`,
  - `PreferenceKeys` or `PreferencesDataSource` outside `data` and `AppContainer`,
  - activities started with a plain `startActivity` instead of `openSettingsPage`,
    which handles missing and blocked settings pages,
  - session writes (`save`, `clear`) outside `SessionRuntimeCoordinator`,
  - an `INTERNET` permission in any source manifest, and backup or device-transfer
    rules that do not exclude every data domain.
- **Offline build check:** every build verifies the merged manifest of its variant,
  including what libraries add, and fails on `INTERNET`
  (`verifyDebugNoNetworkPermission`, `verifyReleaseNoNetworkPermission`).
- **Emulator E2E** (`app/src/androidTest`, `BlockingSmokeTest`,
  `./gradlew connectedDebugAndroidTest`) grants Accessibility, Usage Access and
  notifications via shell and starts a session through the coordinator, as
  emulators have no NFC. It checks that the session notification appears within
  5 s, well below Android's 10 s deferral, opens a selected app, finds the real
  block overlay, closes it, ends the session and checks that the app is usable
  again.
- **Device checks:** [REGRESSION_TESTS.md](../REGRESSION_TESTS.md) is the
  checklist, with a Xiaomi/HyperOS phone as the hardware baseline. Run its quick
  smoke test before merging anything that touches session start, NFC, blocking,
  lifecycle or HyperOS setup.
- **Diagnostics:** debug builds log detector results, overlay operations and
  session transitions under `NownDiagnostics`, see
  [Development diagnostics](../REGRESSION_TESTS.md#development-diagnostics).

## Release builds

- Release builds are minified with R8 and shrink unused resources
  (`app/proguard-rules.pro`). Source file and line numbers are kept for retracing
  with `mapping.txt`.
- Release signing reads `NOWN_KEYSTORE_FILE`, `NOWN_KEYSTORE_PASSWORD`,
  `NOWN_KEY_ALIAS` and `NOWN_KEY_PASSWORD`. Without them the release is signed with
  the debug key, so it can be installed for device tests. Play rejects such
  uploads, GitHub does not.
- The version is `versionName` and `versionCode` in `app/build.gradle.kts`.

A release goes in this order:

1. In a pull request, raise both version values and turn the changelog's
   "Unreleased" section into the new version. The next change starts a new
   "Unreleased" section above it.
2. Run the quick smoke test on the minified APK, see
   [Release build](../REGRESSION_TESTS.md#release-build), then merge.
3. Build `assembleRelease` from the merged `main` with the four signing variables
   set, and check the signature with `apksigner verify --print-certs`: it must not
   name `CN=Android Debug`. Install this APK once; a debug-signed Nown has to be
   uninstalled first, which deletes its pairing and settings.
4. Create the GitHub release with the tag `v<versionName>` on that commit and
   attach the APK. Keep `mapping.txt` of that build for retracing.

Every APK for download has to be signed with the same key: Android installs an
update only over an app with the same signature. Keep a backup of the keystore
outside the repository. If it is lost, everyone has to uninstall Nown to get the
next version.

## Update Gradle

The wrapper is the standard one (`./gradlew`, on Windows `gradlew.bat`). It
downloads the distribution from `services.gradle.org`, which redirects to
`downloads.gradle.org`, and checks it against `distributionSha256Sum` in
`gradle/wrapper/gradle-wrapper.properties`. To change the version, take the
checksum from <https://gradle.org/release-checksums/>:

```sh
./gradlew wrapper --gradle-version <version> --distribution-type bin \
  --gradle-distribution-sha256-sum <checksum>
```
