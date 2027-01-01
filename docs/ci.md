# CI

The workflows in `.github/workflows` run on GitHub Actions for pull requests
against `main`. The two Android workflows also run on pushes to `main` and can be
started by hand (`gh workflow run android-ci.yml --ref <branch>`). A branch
without a pull request is not tested otherwise.

CI should be green before merging, and it does not replace device tests. GitHub
does not enforce it, as `main` has no branch protection: the owner decides about a
red check.

## Read a result

`gh pr checks <pr>` lists the checks, `gh run view <run> --log-failed` shows the
log. When Android CI or Android E2E fails, look first for the block between
`=== NOWN FAILURE DIGEST BEGIN ===` and `=== NOWN FAILURE DIGEST END ===`:
failed tests with assertion and stack trace, lint issues, Kotlin compiler errors
and Gradle's "What went wrong". It is also in the job summary and the annotations.
`scripts/ci_failure_digest.py` writes it, because post-job steps fill the end of a
job log.

## Android CI

`android-ci.yml` runs `scripts/agent-check.sh`: formatting, unit tests, Android
Lint, the debug APK, and the minified release APK and bundle. Artifacts per run:

| Artifact | Content | Kept |
| --- | --- | --- |
| `nown-debug-apk` | debug APK | 30 days |
| `nown-release-apk` | minified, debug-signed APK for device smoke tests | 30 days |
| `nown-release-mapping` | R8 mapping | 90 days |
| `nown-ci-reports` | unit test results and lint reports, only for failed runs | 14 days |

CI starts Gradle with JDK 17 and lets Gradle provision JDK 25 for the daemon. It
uses the repository's wrapper and validates its JAR.

## Android E2E

`android-e2e.yml` runs the instrumented tests on an API 35 emulator
(`connectedDebugAndroidTest`) and uploads `nown-e2e-reports` (14 days). It is
separate so that a slow or flaky emulator never hides the main results; treat a
red run as a finding to investigate. The emulator needs KVM: the job opens
`/dev/kvm` to the runner user with a udev rule and checks access before it starts
the emulator.

## Maven Central mirror and cache

Maven Central rate-limits downloads per IP (HTTP 429), and CI runners share their
IPs with other jobs. Both Android workflows therefore copy
`gradle/ci/maven-central-mirror.init.gradle.kts` into Gradle's `init.d`: Google's
official mirror is asked first, Maven Central is the fallback. The script also
sets `robolectric.dependency.repo.url`, because Robolectric downloads the Android
framework JARs (about 200 MB per SDK) itself at test time, outside Gradle's
repositories. Local builds and `settings.gradle.kts` do not use it.

`android-ci.yml` caches those JARs (`~/.m2/repository/org/robolectric`) under a key
made of the Robolectric version and a hash of
`app/src/test/resources/robolectric.properties`, which names every SDK the tests
use, so they are downloaded once per version.

## Blocker rules

`blocker-rules.yml` checks hard rules 1 and 2 of
[CLAUDE.md](../CLAUDE.md#hard-rules) mechanically against the merge base with
`main` (`scripts/check_blocker_rules.py`). It uses no LLM, and no code leaves
GitHub Actions. It reports

- timing values that are changed, added, removed or moved (`*_MS` / `*_MILLIS`
  constants, `ReliabilityProfile` intervals),
- changed numeric literals in the files of rule 1,
- changed accessibility config attributes,
- removed or changed `OverlayPolicyTest` assertions.

Formatting-only changes do not count. The verdict (`NOT AFFECTED`,
`BLOCKER AREA`, `RULE 1`, `RULE 2`) and what the pull request must then contain go
to the job summary and, if the blocker is touched, to one comment that later
pushes update, with a warning annotation. Pull requests from forks get no
comment. A finding never fails the run.

Indirect effects are left to the `blocker-guard` subagent, which runs the same
script first and never rates a change lower, and to the device test.

## Attribution

`attribution.yml` checks the title, description and commits of every pull request
for links to Claude sessions and fails on a finding
(`scripts/check_attribution.py`). Model names and co-author trailers are allowed.
The GitHub tool may append a footer with a session link to a new description; the
workflow removes it by itself, except on pull requests from forks.
