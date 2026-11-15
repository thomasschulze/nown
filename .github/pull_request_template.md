## Problem

<!-- What is wrong or missing, and why it matters. Link the issue or describe
     the reproducible bug (required for changes to detection, polling or
     blocking timings, CLAUDE.md hard rule 1). -->

## Changes

<!-- What this PR changes, grouped by topic. One topic per PR. -->

## Validation

<!-- State exactly what ran and what did not. Never claim a check that you did
     not see pass. -->

**CI:** <!-- testDebugUnitTest, lintDebug, assembleDebug, assembleRelease,
bundleRelease, Android E2E: green on the current head? New or changed tests? -->

**Locally:** <!-- what you ran yourself, or "nothing" -->

**Device test (Xiaomi/HyperOS):** <!-- the REGRESSION_TESTS.md checks this
change needs, or "not needed" with the reason (e.g. no app or APK change) -->

## Not included

<!-- Optional: related work deliberately left out, and why. Delete if empty. -->

---

- [ ] `REGRESSION_TESTS.md` has a concrete device check for any behaviour change
- [ ] `CHANGELOG.md` (Unreleased) and `README.md` reflect the change where relevant
- [ ] Hard rules checked: no timing change without a reproducible bug (1);
      `OverlayPolicyTest` expectations unchanged, or the full device checklist
      is planned (2); session changes only via `SessionRuntimeCoordinator` (6);
      still offline and on the device (8)
- [ ] No keystores, passwords, model names or Claude session links in code, commits or this description
