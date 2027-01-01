# UI system

Reusable Compose building blocks live in `core/ui`; compositions that belong to
one feature stay in its package. The rules for using them are in
[CLAUDE.md](../CLAUDE.md#ui-conventions).

## Components

| Component | Purpose |
| --- | --- |
| `NownCard` | Shared card surface. Tokens in `NownCardDefaults` (shape, 1 dp border, 18 dp padding); `colors()` / `warningColors()`; text inherits the content color. |
| `NownBrandHeader` | Logo and app name with a leading `navigationIcon` and trailing `actions` slot, like a Material top app bar. |
| `NownBackButton` | Leading back arrow for onboarding and Settings. |
| `NownPrimaryButton` | Large call to action (dashboard, onboarding); grows with large fonts. |
| `NownChoiceChip` | Single-choice chip for the duration presets. |
| `SessionTimeProgressView` | Native ring and time view shared by the session screen (`AndroidView`) and the block overlay. |

Dialogs are Material `AlertDialog`.

## Design tokens

- **Colors:** `NownPalette` / `NownTheme`. The native overlay uses the
  `NownPalette` constants too. Buttons use the theme's primary color. The app
  keeps the same light palette regardless of the system theme, on purpose.
- **Shapes** by role: `NownShapes` (`Accent`, `Badge`, `Control`, `Card`,
  `Field`, `Pill`, `Dot`). Material components keep their theme defaults unless a
  role applies.
- **Spacing:** `NownSpacing`.

## Previews

`@NownComponentPreviews` renders at 360 dp, and at 320 dp with font scale 2.
`NownPreviewSurface` provides theme, background and gutter.
