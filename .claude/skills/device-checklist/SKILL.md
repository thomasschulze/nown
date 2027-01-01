---
name: device-checklist
description: Work out which Xiaomi/HyperOS device checks a change needs, from the diff and REGRESSION_TESTS.md, and write the "Device test" part of a PR description. Use before opening or updating a pull request, or when asked what to test on the device.
---

# Device checklist for a change

Arguments: optional. Give a PR number, a branch or a commit range. Without
one, compare the current branch with `origin/main`.

## 1. Collect the change

```sh
git fetch origin main
git diff --stat origin/main...HEAD
git diff origin/main...HEAD
```

Read the changed files, not only their names. A one-line change in
`blocking/service` can need more checks than a large change in `feature/`.

## 2. No device test needed?

If only these change, the answer is **"Device test: not needed"**, with the
reason:

- docs (`*.md`)
- `.github/`, `.claude/`, `scripts/`; validate a changed workflow with a run on
  GitHub Actions
- tests only (`app/src/test`, `app/src/androidTest`)
- comments, or lint suppressions with no code change

Say "not needed" only if you checked the diff. Any change to
`app/src/main`, Gradle files or ProGuard rules needs at least one check.

## 3. Map paths to sections

Section names are the headings in `REGRESSION_TESTS.md`. Headings may have
been renamed, so match by content when a name is missing.

| Changed | Sections |
|---|---|
| `blocking/**` (detector, service, overlay, policy) | Blocking, Runtime resilience, **Quick smoke test (all steps)** |
| `blocking/detector/**`, poll or delay constants, `device/DeviceProfile.kt` | as above. Hard rule 1: the PR must name the reproducible bug |
| `OverlayPolicy` or `OverlayPolicyTest` expectations | the **whole checklist** (hard rule 2) |
| `session/**`, `data/SessionRepository.kt`, `domain/model/FocusSession.kt` | Session start, Package boundaries and session ownership, Quick smoke test 1–4 |
| `nfc/**`, `PuckToken`, `PuckTapHandler` | NFC pairing and taps, Puck (and its subsections), Quick smoke test 4 |
| `device/**` (HyperOS, protection reader), `domain/model/ProtectionStatus*` | Protection status, HyperOS mandatory reliability setup, Quick smoke test 5 |
| onboarding (`OnboardingStep`, `feature/onboarding`), `StartSessionFlow` | Onboarding steps and start requests, Session start |
| `app/NownApp.kt`, `app/NownUiState.kt`, `feature/dashboard` | App loading and idle dashboard, Session start |
| `app/MainActivity.kt` (UI visibility broadcast, NFC reader mode) | Blocking, NFC pairing and taps, Puck, App loading and idle dashboard, Quick smoke test |
| `feature/settings` notification or unused-app cards | Notifications (optional), Optional unused-app recommendation |
| `feature/apppicker`, `data/AppRepository.kt` | App loading and idle dashboard; for the protected-app rules also Blocking |
| `feature/session` | UI / accessibility (and Shared cards), Protection status |
| `core/ui`, strings, layouts, icons, any visual change | UI / accessibility (and Shared cards) |
| `AndroidManifest.xml` permissions | Protection status, and the section of the feature that uses the permission |
| `AndroidManifest.xml` service or activity entries | Blocking, Runtime resilience, NFC pairing and taps, Quick smoke test |
| `res/xml/*backup*`, `*extraction*` rules, `allowBackup` | No backup or device transfer |
| `build.gradle.kts`, `gradle/libs.versions.toml`, ProGuard/R8 rules | Release build (test the **minified** `nown-release-apk`), Quick smoke test |
| `app/src/debug` or `app/src/release` (`diagnostics/DeviceDiagnostics`) | Development diagnostics; for `release`, also Release build |

Several rows can apply. For a path in no row, follow its callers to the feature
it serves and take that row. Dependency or AGP updates count as "could affect
everything": run the Quick smoke test on the release APK.

## 4. Read the sections

Open each selected section in `REGRESSION_TESTS.md` and keep only the items
the diff can affect. Copy them in their checklist wording. Do not paraphrase
them into something vaguer.

If the change alters behaviour and no item covers it, add a concrete item to
the matching section of `REGRESSION_TESTS.md` in the same PR. Mark it
as new in the output.

## 5. Output

Write Markdown that can go straight into the PR's Validation section:

```markdown
**Device test (Xiaomi/HyperOS):**
- *<Section>* (why: <changed file or behaviour>)
  - <item>
  - <item> (new in this PR)
- Quick smoke test: steps 1–4 (session start and puck paths touched)

**Not covered on the device:** <e.g. needs two devices, or no Android 13+
device at hand>, and why.
```

Keep it as short as the change allows. Name the checks that cannot be done
with the hardware at hand instead of leaving them out.
