---
name: new-screen
description: Add a new Compose screen to Nown, or a new card or section on an existing screen, following Nown's navigation, design-token, string, preview and test conventions. Use when asked to build a new screen, page, dialog or settings card.
---

# New screen or card

Arguments: what the screen or card is for, and where it belongs.

## 1. Pick the smallest fit

- **Card or section on an existing screen** (Settings, Dashboard, Active
  session): prefer this. No navigation change.
- **New top-level screen**: only when it is a separate place the user navigates
  to. It needs a `NownScreen` entry (step 3).
- **New onboarding step**: not this skill's main path. `OnboardingStep` /
  `sequence()` and `resolveStartSessionDestination` must change together, with
  their tests (CLAUDE.md, code conventions).

Before writing, look at `core/ui` and the existing `feature/` packages for a
component that already does it. A pattern that now appears a second time
becomes a shared component in `core/ui`.

## 2. File and API

- Screens live in `app/src/main/java/com/nown/app/feature/<area>/<Name>Screen.kt`,
  and cards in `<Name>Card.kt` in the same package.
- **Stateless:** data in, callbacks out (`onOpenX: () -> Unit`). No repository,
  `AppContainer` or `Context` lookups inside the composable. `app/NownApp.kt`
  wires data and callbacks from `NownAppController`; add new reads or actions
  there, with a case in `NownAppControllerTest`.
- **Readiness:** take a `ProtectionStatus` (`state.protection` from
  `NownAppController.state` in `NownApp`). Never pass or recombine raw permission
  flags (hard rule 5).
- **Stored data:** add new values to `NownAppState`; they update by themselves
  after every write. Something that changes in the system without a signal needs
  `refreshSystem()` where Nown learns it may have changed.
- **Session changes:** expose a callback. `NownApp` calls the controller, which
  goes through `SessionRuntimeCoordinator` (hard rule 6).
- **Parameter order:** required parameters, then `modifier: Modifier = Modifier`,
  then optional parameters, then a trailing content lambda. Apply `modifier` to
  the root element. Name callbacks in the present tense (`onSelectionChange`).
  Compose Rules in `spotlessCheck` flag a missing modifier, past-tense
  callbacks and callbacks used directly inside effects.

## 3. Navigation (top-level screens only)

1. Add the entry to `enum class NownScreen` in `app/NownUiState.kt`, and an
   `openX()` function next to `openSettings()`.
2. `NownUiState.Saver` stores the screen by name. Check that the new entry
   restores after recreation.
3. In `NownApp`, add a branch like the Settings one:
   `if (uiState.screen == NownScreen.X) { XScreen(...); return }`.
   Expensive loading uses `produceState` + `withContext(Dispatchers.IO)`, only
   while the screen is visible (see the App picker branch).
4. Back already returns to the dashboard for every screen except onboarding.
   Check that this is right for the new screen.
5. Add a case to `app/src/test/.../app/NownUiStateTest.kt`.

## 4. UI rules

- Use the shared components: `NownCard`, `NownBrandHeader`, `NownBackButton`,
  `NownPrimaryButton`, `NownChoiceChip`.
- Use tokens only:
  - colours from `NownPalette` / `NownTheme`, with no hex literals and no
    `Color.White`
  - shapes from `NownShapes` by role
  - spacing from `NownSpacing`
  - do not override the button container colour
- Put every user-facing text in `res/values/strings.xml`, with format arguments
  and no concatenation. Counts use `<plurals>` with `pluralStringResource`.
- State that must survive rotation uses `rememberSaveable`. Store deadlines in
  elapsed realtime, not counters.
- No I/O in composition: package-manager queries, icons and files go through
  `Dispatchers.IO`.

## 5. Previews

Put previews next to the implementation, annotated with
`@NownComponentPreviews` and wrapped in `NownPreviewSurface { … }`. Call the
real composable once per relevant state. For an enum state, use a
`PreviewParameterProvider`, like `SessionWarningPreviewProvider` in
`feature/session/ActiveSessionScreen.kt`.

## 6. Tests

- **Compose UI test:** add
  `app/src/test/java/com/nown/app/feature/<area>/<Name>ScreenTest.kt` (or
  extend the existing screen test). It extends `ComposeUiTest`, builds inputs
  with `protectionStatus(...)` and asserts with `str(R.string.…)` /
  `plural(R.plurals.…, n)`. Cover each user-visible decision and each callback.
- **Decision logic:** anything beyond "show A or B" moves into pure Kotlin with
  a typed result (see `StartSessionFlow`, `OverlayPolicy`) and gets a plain unit
  test. Results carry data, not UI text.
- System dialogs, real permissions, the overlay, NFC and HyperOS stay device
  tests.

## 7. Docs

- Add a concrete device check for the visible behaviour to
  `REGRESSION_TESTS.md`. Use `/device-checklist` to find the section.
- Add a line to `CHANGELOG.md` under Unreleased, and update `README.md` if the
  architecture or navigation changes.

## 8. Verify and report

```sh
./gradlew spotlessApply testDebugUnitTest lintDebug assembleDebug
```

Report the screen's location, the files changed and the results of these
checks. Name anything that could not run.
