# Agent instructions

These instructions apply to every coding agent and contributor, regardless of
the tool being used.

Before editing, read:

1. [README.md](README.md) for the current product and architecture.
2. [CLAUDE.md](CLAUDE.md) for the detailed project workflow, hard rules and
   coding conventions. Despite its filename, those project rules apply to all
   contributors.
3. [REGRESSION_TESTS.md](REGRESSION_TESTS.md) for the device checks relevant to
   the area being changed.

## Non-negotiable project rules

- Never commit or push directly to `main`. Use one topic per branch and PR,
  following `.github/pull_request_template.md`.
- Nown is local-first and stays offline. Do not add network access, analytics,
  crash uploads, cloud backup or device-to-device app-data transfer.
- Do not change foreground detection, polling intervals or blocking timings
  without a reproducible bug and the device validation required by
  `CLAUDE.md`.
- Route every session start, finish, expiry and emergency unlock through
  `SessionRuntimeCoordinator`; do not mutate `SessionRepository` directly.
- Keep optional notifications and unused-app recommendations out of readiness
  and session-start/session-end requirements.
- Keep credentials, signing material, tokens, machine-specific paths and
  generated build output out of Git.
- Do not put links to agent sessions (such as `Claude-Session:` trailers or
  `claude.ai/code/session_…` URLs) in commits, code, documentation or PR text.
  Model names and co-author trailers are fine.

## Architecture and implementation

- Keep decisions testable as pure Kotlin where practical; pin existing
  behaviour with characterization tests before refactoring it.
- `AppContainer` is the composition root. Lower packages must not depend on
  `app`; composables receive values and callbacks rather than repositories,
  containers or Android context lookups.
- Preserve the package boundaries and UI conventions documented in
  `CLAUDE.md`. Prefer existing shared components and design tokens.
- Keep user-facing strings in Android string resources.
- For behaviour changes, update `REGRESSION_TESTS.md` and add automated
  coverage at the appropriate layer.

## Development workflow

1. Inspect the current branch, working tree and relevant call paths before
   editing. Preserve unrelated user changes.
2. Create a topic branch; keep the diff focused.
3. Implement the smallest safe change and add or update tests.
4. Run `./gradlew spotlessApply` before committing Kotlin or formatting
   changes.
5. Run `./scripts/agent-check.sh` before pushing. It is the canonical local
   equivalent of the Android CI build and test step.
6. For changes in blocker-sensitive paths, run
   `python3 scripts/check_blocker_rules.py BASE HEAD` and assess indirect
   effects as described in `CLAUDE.md`. The script is mechanical and does not
   replace review of the call path or required Xiaomi/HyperOS device tests.
7. Open a PR with **Problem**, **Changes** and **Validation**. Report exactly
   which checks ran and which did not. Never claim a build, test or device
   check passed unless its result was observed.

## Environment

On Debian/Ubuntu, run `scripts/agent-setup.sh` to install the required JDK
and Android SDK packages. The environment versions are documented and checked
by CI. The full build requires the Android SDK and network access to the
configured Gradle, Maven and Google repositories.

CI runs on GitHub Actions for pull requests against `main` and for pushes to
`main`. A branch without a PR is not tested; open a PR or start the Android
workflows by hand (`gh workflow run android-ci.yml --ref <branch>`).
