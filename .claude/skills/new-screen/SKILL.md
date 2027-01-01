---
name: new-screen
description: Add a new Compose screen to Nown, or a new card or section on an existing screen, following Nown's navigation, design-token, string, preview and test conventions. Use when asked to build a new screen, page, dialog or settings card.
---

# New screen or card

Arguments: what the screen or card is for, and where it belongs.

The code and UI conventions in `CLAUDE.md` apply throughout; this skill only adds
the steps and the places.

## 1. Pick the smallest fit

- **Card or section on an existing screen** (Settings, Dashboard, Active
  session): prefer this. No navigation change.
- **New top-level screen**: only when it is a separate place the user navigates
  to. It needs a `NownScreen` entry (step 3).
- **New onboarding step**: not this skill's main path. `OnboardingStep` /
  `sequence()` and `resolveStartSessionDestination` must change together, with
  their tests.

Before writing, look at the components in `docs/ui.md` and the existing
`feature/` packages for one that already does it.

## 2. File and API

- Screens live in `app/src/main/java/com/nown/app/feature/<area>/<Name>Screen.kt`,
  and cards in `<Name>Card.kt` in the same package.
- **Stateless:** data in, callbacks out (`onOpenX: () -> Unit`). No repository,
  `AppContainer` or `Context` lookups inside the composable. `app/NownApp.kt`
  wires data and callbacks from `NownAppController`; add new reads or actions
  there, with a case in `NownAppControllerTest`.
- **Readiness:** take a `ProtectionStatus` (`state.protection` from
  `NownAppController.state` in `NownApp`), never raw permission flags (hard
  rule 5).
- **Stored data:** add new values to `NownAppState`; they update by themselves
  after every write. Something that changes in the system without a signal needs
  `refreshSystem()` where Nown learns it may have changed.
- **Session changes:** expose a callback. `NownApp` calls the controller, which
  goes through `SessionRuntimeCoordinator` (hard rule 6).

## 3. Navigation (top-level screens only)

1. Add the entry to `enum class NownScreen` in `app/NownUiState.kt`, and an
   `openX()` function next to `openSettings()`.
2. `NownUiState.Saver` stores the screen by name. Check that the new entry
   restores after recreation.
3. In `NownApp`, add a branch like the Settings one:
   `if (uiState.screen == NownScreen.X) { XScreen(...); return }`.
   Load expensive data only while the screen is visible (see the App picker
   branch).
4. Back already returns to the dashboard for every screen except onboarding.
   Check that this is right for the new screen.
5. Add a case to `app/src/test/java/com/nown/app/app/NownUiStateTest.kt`.

## 4. Previews

One `@NownComponentPreviews` preview per relevant state. For an enum state, use a
`PreviewParameterProvider`, like `SessionWarningPreviewProvider` in
`feature/session/ActiveSessionScreen.kt`.

## 5. Tests

- **Compose UI test:** add
  `app/src/test/java/com/nown/app/feature/<area>/<Name>ScreenTest.kt` (or
  extend the existing screen test). Assert with `str(R.string.…)` /
  `plural(R.plurals.…, n)`. Cover each user-visible decision and each callback.
- **Decision logic:** anything beyond "show A or B" moves into pure Kotlin with
  a typed result and gets a plain unit test.

## 6. Docs

- Add a concrete device check for the visible behaviour to
  `REGRESSION_TESTS.md`. Use `/device-checklist` to find the section.
- Add a line to `CHANGELOG.md` under Unreleased. Update `docs/architecture.md` if
  the architecture or navigation changes, `docs/ui.md` for a new shared
  component, and `docs/setup.md` for a new setting or requirement.

## 7. Verify and report

```sh
./gradlew spotlessApply testDebugUnitTest lintDebug assembleDebug
```

Report the screen's location, the files changed and the results of these
checks. Name anything that could not run.
