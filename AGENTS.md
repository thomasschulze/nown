# AGENTS.md

Instructions for coding agents live in [CLAUDE.md](CLAUDE.md). They apply to
every agent and contributor, not only Claude Code: workflow, hard rules, build
and test commands, and code and UI conventions. Read it before making changes.

Short version:

- Never commit to `main`; one topic per branch and pull request, using
  [the PR template](.github/pull_request_template.md).
- Respect the hard rules in CLAUDE.md, in particular: no changes to blocking
  timings without a reproducible bug, session changes only through
  `SessionRuntimeCoordinator`, and Nown stays offline (no `INTERNET`).
- Set up a Debian/Ubuntu machine with `scripts/agent-setup.sh` (JDK 25,
  Android SDK).
- No model names or IDs and no links to agent sessions in commits or PR
  descriptions. The "Attribution" workflow fails a push with such commits; PR
  descriptions are not checked by CI, so check them yourself.
- Format with `./gradlew spotlessApply` before committing.
- CI checks: `./gradlew spotlessCheck testDebugUnitTest lintDebug assembleDebug
  assembleRelease bundleRelease`. Where a check cannot run in your environment,
  say so; never claim a result you did not see.
- Android E2E runs in an isolated Gitea runner job container. On Unraid, KVM
  must be passed from the host as `/dev/kvm` using runner
  `container.options`; keep `privileged: false`. Do not create udev rules
  inside the workflow. See the CI runner notes in [CLAUDE.md](CLAUDE.md).
- Git mirroring transfers commits and branches, not GitHub PR events. Mirrored
  GitHub PR branches are tested by the workflow's `push` trigger; do not assume
  a matching Gitea pull request exists.
