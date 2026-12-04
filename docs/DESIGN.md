# Kompas — Design Spec (Android, Material 3)

> **Source of truth for all UI.** If this file and `IMPLEMENTATION.md` disagree about anything visual or about copy, this file wins. `IMPLEMENTATION.md` still owns data, privacy, notifications and crypto.
> Derived from the approved Page "Kompas UI mockups" (Grok Bot Page `25e9349d-0ede-4d71-ad2f-ab47c49cf1c7`).
> Product name: **Kompas**. Platform: Android, Jetpack Compose, Material 3. Languages: EN (resource fallback) and PL.
> **Polish strings in §10 are a DRAFT and need a native-speaker review before release.**
> **Implementation status (2026-12-01):** Task 3 landed the §1 tokens. Wallpaper colour is off unless `KompasTheme(dynamicColor = true)`, and the launcher background is `#4C56C3`. Task 8 landed the shell. Task 9 draws glass or solid from one `KompasSurface`; the low-end and mid-range frame times are still unmeasured. Task 10 landed Today (§3.2–§3.6, §6.1). Setup and the tour are still later tasks (IMPLEMENTATION §14: 11–12, 25, 26). String keys are still the v1 set, renamed to §10 as each screen is rebuilt (IMPLEMENTATION §16.2 item 4), except keys added for the rating choice, the shell and Today. See `REVIEW.md` I9.

## 0. Ground rules

1. **Pattern only, no code from InterTune.** InterTune (https://github.com/ItzSkyeYT/InterTune) inspired the short setup and the glass/solid idea. Its code is **GPL-3.0**. Do **not** copy, port or paraphrase any of its source, resources or assets into Kompas.
2. **No third-party glass/blur library in the MVP**, for example AndroidLiquidGlass or any "haze"/"glassmorphism" library. Glass uses platform APIs only (API 31+). Task 9 is a SPIKE that proves this, and the fallback is the solid look.
3. **Controls are always solid.** Rating choices, chips, Yes / Not now, Save, Taken / Skip and switches are never translucent or blurred, in either material.
4. **No red/green health scale.** Every selected choice uses the same accent. Colour never encodes good or bad. There are no faces, emojis, scores or streaks anywhere.
5. **Every visible string is a resource in EN and PL** (§10). No hardcoded text.
6. **Every touch target is ≥ 48 × 48 dp.**

---

## 1. Design tokens

### 1.1 Colour (Kompas Indigo)

Generate the full Material 3 scheme from seed **`#4C56C3`** (Material Theme Builder, "Tonal Spot" or "Content"), then **override** these roles with the exact values below. The mockups were drawn with these values. Task 3 used Tonal Spot, material-color-utilities 0.4.0, spec year 2021, contrast level 0. `surfaceTint` follows the overridden primary.

| Role (M3) | Token name in code | Light | Dark | Used for |
|---|---|---|---|---|
| primary | `primary` | `#4C56C3` | `#BCC2FF` | selected choice fill, Save, progress line, forward button, text buttons, chart line |
| onPrimary | `onPrimary` | `#FFFFFF` | `#1B2394` | text and icons on primary |
| primaryContainer | `primaryContainer` | `#E0E0FF` | `#343DAB` | welcome wash, tonal buttons, "copied" banner, nav indicator, status chips |
| onPrimaryContainer | `onPrimaryContainer` | `#0A0F6B` | `#E0E0FF` | text on primaryContainer, compass ring |
| inversePrimary | `inversePrimary` | `#BCC2FF` | `#4C56C3` | Undo action in the snackbar, tour cutout ring |
| surface | `surface` | `#FBF8FF` | `#131318` | screen background |
| surfaceContainerLow | `surfaceContainerLow` | `#F4F2FC` | `#1B1B21` | cards (Sleep, ratings, Notes, lists) |
| surfaceContainer | `surfaceContainer` | `#EEECF7` | `#1F1F25` | solid bars (top bar, bottom nav, setup nav row), answer rows, solid menu |
| surfaceContainerHighest | `surfaceContainerHighest` | `#E4E2EE` | `#2E2D34` | **unselected** choice and chip fill, disabled Save fill, switch track off |
| onSurface | `onSurface` | `#1B1B21` | `#E4E1E9` | primary text |
| onSurfaceVariant | `onSurfaceVariant` | `#46464F` | `#C7C5D0` | secondary text, hints, captions, inactive nav |
| outline | `outline` | `#777680` | `#918F9A` | text field border, switch thumb off, disabled Save label, outlined button |
| outlineVariant | `outlineVariant` | `#C7C5D0` | `#46464F` | dividers, progress track |
| inverseSurface | `inverseSurface` | `#303036` | `#E4E1E9` | snackbar |
| inverseOnSurface | `inverseOnSurface` | `#F2EFF7` | `#303036` | snackbar text |
| scrim | `scrim` | `#0C0C18` at 64% | `#000000` at 72% | tour dim, sheet scrim (sheets use 30%) |
| error | `error` | M3 default (`#BA1A1A`) | M3 default (`#FFB4AB`) | **field validation only**; never in ratings, charts or history |

Kompas-specific tokens (not M3 roles), held in a `KompasColors` CompositionLocal:

| Token | Light | Dark | Notes |
|---|---|---|---|
| `glassFill` | `#FAF7FF` at 62% | `#1E1E26` at 62% | bar and sheet fill in glass. **Opacity floor 60%.** |
| `glassRim` | `#FFFFFF` at 85% | `#FFFFFF` at 16% | 1 dp rim on frosted surfaces |
| `ambientA` | `#4C56C3` at 30% | `#828CFF` at 30% | glass-only background wash, circle 280 dp, blur 46 dp, top-end |
| `ambientB` | `#6096E6` at 26% | `#5082DC` at 24% | glass-only background wash, circle 300 dp, blur 50 dp, bottom-start |

The ambient wash is decoration. It carries no information and is not drawn in solid. Without it, the frost has nothing to show.

**High contrast.** When the system high-contrast setting is on (§2.4), map `onSurfaceVariant → onSurface` and `outlineVariant → outline`, and force solid. Task 3 exposes the mapping as `KompasTheme(highContrast = true)`. Reading the system setting is Task 9.

**Contrast check.** White on `#4C56C3` is 6.13:1. Task 3 measured these pairs with WCAG relative luminance; each is ≥ 4.5:1 in both themes: `onPrimary`/`primary`, `onPrimaryContainer`/`primaryContainer`, `onSurface` on `surface`, `surfaceContainerLow`, `surfaceContainer` and `surfaceContainerHighest`, `onSurfaceVariant` on those same four surfaces, `inverseOnSurface`/`inverseSurface`, `inversePrimary`/`inverseSurface` (Undo), `primary` used as text on `surface`, `surfaceContainer` and `surfaceContainerLow`, `error`/`surface`, and `onError`/`error`.

`outline` on `surface` is 4.26:1 in light and 5.82:1 in dark. That passes 3:1 for the text-field border. The disabled Save label uses `outline` and is inactive text, so the 4.5:1 rule does not apply to it. `outlineVariant` on `surface` is 1.62:1 in light and 1.98:1 in dark. It is the divider and the progress track. The progress information is the `primary` fill, which is ≥ 4.5:1 on `surface`. Selected `primary` against unselected `surfaceContainerHighest` is 4.79:1 in light and 7.98:1 in dark. UI components and focus rings still need ≥ 3:1.

**Wallpaper colours (dynamic colour).** Off by default. When on (API 31+), use `dynamicLightColorScheme` / `dynamicDarkColorScheme` for all roles **except** that a selected choice must still be clearly distinct from an unselected one. If the dynamic primary falls in a red (hue 345°–15°) or green (hue 90°–150°) range, show a one-line note under the switch: "Your wallpaper gives a red or green accent. Kompas never uses colour to judge how you feel." Do not block it.

### 1.2 Typography

Use the system font (Roboto on most devices). Do not bundle or download a font in the MVP. All sizes are in `sp` and scale with the system font size.

| Use | M3 role | Size / line | Weight |
|---|---|---|---|
| Kompas wordmark on Welcome | `headlineLarge` | 32 / 40 | 500 |
| Setup page title | `headlineSmall` | 24 / 32 | 400 |
| Top bar title, sheet title, question card | `titleLarge` | 22 / 28 | 400 |
| Card titles ("Sleep amount", "How do you feel?"), row labels | `titleSmall` | 14 / 20 | 500 (semi-bold 600 allowed) |
| Welcome body, tour text | `bodyLarge` | 16 / 24 | 400 |
| Body, list rows, privacy lines | `bodyMedium` | 14 / 20 | 400 |
| Hints, captions, top bar date, chart labels | `bodySmall` | 12 / 16 | 400 |
| Buttons, chips | `labelLarge` | 14 / 20 | 500 |
| Rating choice words, nav labels, header echo | `labelMedium` | 12 / 16 | 500 (selected 700) |
| Step counter "2 of 5" | `labelSmall` | 11 / 16 | 600, letter-spacing 0.3 |

### 1.3 Spacing

The grid is 4 dp.

| Token | dp | Use |
|---|---|---|
| `space1` | 4 | icon–text gap, tight wraps |
| `space2` | 8 | chip gap, between related rows |
| `space3` | 12 | between cards, card padding (compact) |
| `space4` | 16 | screen side padding, card padding |
| `space5` | 20 | setup page side padding, question card padding |
| `space6` | 24 | section gaps |

The gap between choices inside a rating row is 6 dp.

### 1.4 Shapes (corner radii)

| Token | dp | Use |
|---|---|---|
| `extraSmall` | 4 | snackbar (M3) |
| `small` | 8 | — |
| `medium` | 12 | text field |
| `large` | 16 | rating choice, banner, answer row |
| `extraLarge` | 24 | cards, question card, tour tooltip |
| `sheet` | 28 | sheet top corners (solid), the whole sheet (glass), welcome wash |
| `full` | 50% | chips, buttons, Save, nav indicator, glass nav pill, setup nav pill |

### 1.5 Elevation and rim
- **Solid:** use M3 tonal elevation only, through surface container colours. No drop shadows on bars. Sheets and menus use `surfaceContainerLow` plus a 1 dp `outlineVariant` border.
- **Glass:** no shadows. Every frosted surface has a 1 dp `glassRim` stroke on its edge: the bottom edge for the top bar, all edges for pills and sheets.

### 1.6 Sizes

| Element | Size |
|---|---|
| Minimum touch target | 48 × 48 dp |
| Rating choice | min height 48 dp, equal widths (`weight(1f)`) |
| Chip | min height 48 dp, min width 48 dp, padding 14 dp horizontal |
| Save button | height 56 dp, 16 dp from the sides, 12 dp above the nav |
| Top bar | 64 dp + status-bar inset |
| Bottom nav, solid | 80 dp + navigation-bar inset, full width |
| Bottom nav, glass | 64 dp pill, inset 12 dp from sides and bottom (+ nav-bar inset) |
| Nav indicator | 56 × 32 dp pill (mockup 54 × 28) |
| Setup nav row, solid | 88 dp, full width |
| Setup nav row, glass | 76 dp pill, inset 12 dp |
| Setup back button | 48 dp circle |
| Setup forward button | 56 dp filled circle |
| Switch | M3 `Switch` (52 × 32 dp) |

---

## 2. Materials: glass and solid

The two looks are **one layout drawn in two materials**. Switching materials never moves anything.

### 2.1 What is frosted in glass

| Component | Glass | Solid |
|---|---|---|
| Top bar | frosted strip, full width, content scrolls underneath, 1 dp rim at bottom | opaque `surfaceContainer`, content stops below it |
| Bottom nav | frosted **inset pill** (§1.6), content visible underneath | opaque edge bar, full width |
| Setup nav row | frosted inset pill | opaque edge bar |
| Menu (top-bar overflow) | frosted card, 1 dp rim | opaque `surfaceContainer` card, 1 dp `outlineVariant` |
| Sheets (tour offer, time picker, confirm) | frosted, floating 12 dp from the edges, all corners 28 dp | opaque `surfaceContainerLow`, edge-attached, top corners 28 dp |
| Area behind Save | nothing: Save floats over content | an opaque `surface` strip (76 dp) above the nav, 1 dp `outlineVariant` top border, so the page stops |
| Ambient wash | drawn | not drawn |

### 2.2 Always solid, in both looks
Rating choices, sleep chips, "Same as yesterday", Yes / Not now, time chips, Save, Taken / Skip / Log a dose, switches, the snackbar, the tour tooltip, the text field and every card. A choice has to read at a glance, at high contrast and at 200% font, and blur is the wrong material for that.

### 2.3 Frost recipe
- Fill: `glassFill` (≥ 60% opacity). Blur radius 20 dp over the content behind. Saturation boost ×1.6 is optional; drop it if it costs frames.
- Rim: 1 dp `glassRim`.
- Text on frost uses `onSurface` / `onSurfaceVariant`. Never put body copy on frost: frosted surfaces hold only titles, icons, labels and controls.

### 2.4 Defaults and fallbacks

| Condition | Material drawn |
|---|---|
| API ≥ 31 and the user hasn't changed it | **Glass** (default on) |
| API < 31 | **Solid**. The Look switch is disabled and explains why. |
| System increased contrast. `UiModeManager.getContrast() > 0` on API 34+ (`0` is the default, the range is [-1, 1]). Below API 34 there is no public signal, so treat it as off. | **Solid**, even if glass is on. The Look row says so. The same condition maps `onSurfaceVariant` to `onSurface` and `outlineVariant` to `outline`. |
| Low-end device (`ActivityManager.isLowRamDevice()`), or the Task 9 spike's frame-time check fails | **Solid** default. The user may still turn glass on, unless a forced-solid row above applies. |
| Battery saver on (`PowerManager.isPowerSaveMode`) | **Solid** while it is on. Re-evaluate on `ACTION_POWER_SAVE_MODE_CHANGED`. |
| Reduce blur. There is no public `Settings` key. The platform signal is `WindowManager.isCrossWindowBlurEnabled()` (API 31+), which is false when Reduce blur effects is on, the GPU cannot blur, or the system disables blur. | **Solid** while it is false. |

> Confirmed from the Android API reference in the Task 9 spike (`docs/spikes/glass.md`). Do not add another contrast or blur API without checking that page.

### 2.5 Implementation notes (verified in the Task 9 SPIKE)
- `Modifier.blur()` blurs the composable's **own** content. It is **not** a backdrop blur. Kompas uses it only for the ambient wash.
- Bars record the page with `rememberGraphicsLayer()` and `GraphicsLayer.record`. In glass, the bar draws that layer shifted into the bar's bounds with `renderEffect = BlurEffect(20.dp, 20.dp, TileMode.Clamp)`, then `glassFill` and a 1 dp `glassRim` (bottom edge of the top bar, top edge of the bottom bar).
- The overflow menu is its own popup window, so it cannot sample that layer. Glass menus use `glassFill` and a full rim.
- Sheets use `Window.setBackgroundBlurRadius` (20 dp in pixels) when `WindowManager.isCrossWindowBlurEnabled` is true, with the same `glassFill` on top. Otherwise the radius is 0 and the fill stays.
- `KompasSurface(kind = Bar | Pill | Sheet | Menu)` reads `LocalKompasMaterial`. No screen draws frost by hand. The bottom nav keeps the solid bar's bounds in glass so the labels do not move. The inset pill in §1.6 is not drawn yet for that reason.
- Frame timing of Today scrolling, glass against solid, is still unmeasured on a low-end phone and a mid-range phone. See `docs/spikes/glass.md`. Until those numbers exist, a low-RAM device is the only device-class reason for a solid default.

### 2.6 Settings → Look
| Row | Control | Default | Notes |
|---|---|---|---|
| Liquid glass | Switch | On (API 31+), Off and disabled below | Description: "Frosted bars and sheets. Buttons and choices stay solid." Status line: device note or "Off: high contrast is on" |
| High contrast | Read-only status (follows the system) | System | Description: "When on, Kompas always draws the solid look." Link: open system accessibility settings. (In the mockup this was a toggle for preview purposes only.) |
| Theme | 3 choices: System / Light / Dark | System | |
| Wallpaper colours | Switch (API 31+) | **Off** | "Off: Kompas indigo everywhere." |
| Language | 3 choices: System / Polski / English | System | `AppCompatDelegate.setApplicationLocales` |
| Help → Replay the tour | Row | — | Starts the tour on Today |

---

## 3. Components

### 3.1 Setup nav row
- Layout: `[Back 48dp] [progress area, weight 1] [Forward 56dp]`, with 10 dp gaps. It never moves between pages.
- **Back:** always present. On page 1 it is disabled (38% alpha, no ripple, TalkBack "Back, unavailable"). Back never exits setup. The system back gesture on page 1 does nothing. On pages 2–3 it goes to the previous page.
- **Progress line:** 4 dp tall, `outlineVariant` track with `primary` fill. Fill is 0% on page 1, 50% on page 2, 100% on page 3. Animate the width over 300 ms; snap when reduced motion is on.
- **Caption (page 1 only):** above the line, `labelMedium`, `onSurfaceVariant`, centred: `setup_next_means`.
- **Forward:** a filled `primary` circle with `onPrimary` icon: an arrow on pages 1–2, a **tick** on page 3.
- **600 ms guard:** for 600 ms after a page appears, Forward ignores taps and is drawn at **50% alpha**, then fades to 100% over 150 ms. TalkBack still announces it, and activating it during the guard does nothing, with no error.
- Material: frosted pill (glass) or edge bar (solid), per §2.1.

### 3.2 Rating row (Stress, Physical feeling, Mental feeling)
- **Header:** the label (`titleSmall`) at the start. The **echo** at the end (`labelMedium`, `primary`, weight 600) shows the selected word, e.g. "Low", or "–" when empty in `onSurfaceVariant`. TalkBack reads the row as "Stress, Low".
- **Choices:** five equal-width buttons, gap 6 dp, min height 48 dp, `large` (16 dp) corners. Labels may wrap to two lines (`labelMedium`, 12 sp, centred, 2 lines max). At 200% font the row switches to **two lines of chips** (wrap) instead of truncating.
- **States:** unselected is `surfaceContainerHighest` with `onSurface`. Selected is `primary` with `onPrimary`, weight 700. **The same colours for every value and every row.**
- **Tap-to-clear:** tapping the selected choice clears the row (value `null`).
- Words: Stress `rating_stress_1..5` = None, Low, Moderate, High, Very high. Physical and mental `rating_feel_1..5` = Very poor, Poor, OK, Good, Very good.
- Semantics: `Modifier.selectableGroup()` on the row. Each choice uses `Modifier.selectable(selected, role = Role.RadioButton)` with contentDescription "<word>, <n> of 5". The "of 5" is for orientation only and is never shown.
- Haptic: a light tick on select and on clear (§7).

### 3.3 Sleep card
- Title `sleep_title` with the trailing hint `sleep_last_night`.
- Chips: `6 h`, `7 h`, `8 h`, `9 h`, `Other` (wrap row, gap 6 dp). Selecting one selects it; tapping the selected chip clears it. "Other" opens a sheet with an hours and minutes picker (0–23 h, 0–45 min in 15-minute steps).
- **Same as yesterday:** a full-width tonal button (`primaryContainer`) with a "repeat" icon, labelled `sleep_same_as_yesterday` with yesterday's value. It is shown only when yesterday has a value.
  - When tapped, it becomes a full-width **selected** (`primary`) button with a check icon: `sleep_reused` ("7 h 30 min, from yesterday"). Tapping again clears it. It is stored as `REUSED_CONFIRMED`.
  - A chip is never pre-filled.
- Visibility: while today's sleep is empty, until 14:00 local time. After a value is saved, the card collapses to a one-line summary row ("Sleep · 7 h 30 min · Edit"). After 14:00 with no value, it collapses to a "+ Add sleep" row.

### 3.4 Ratings card and "Same as last time"
- Card header: `today_how_do_you_feel` (`titleSmall`) plus a trailing **text button** `today_same_as_last`. The button is shown only when the setting is on and a check-in exists in the last 7 days.
- Tapping it fills the three ratings from the last check-in and shows a **banner** inside the card under the header: `primaryContainer` fill, `onPrimaryContainer` text, `large` corners, 10/12 dp padding, text `today_copied_banner` (with the time placeholder).
- The banner stays until Save, or until every rating is cleared. Values the user does not touch are stored with provenance `REUSED`. TalkBack announces the banner as a polite live region.

### 3.5 Notes expander
- Collapsed: one 60 dp row with the title `notes_title`, the hint `notes_hint` and a chevron. Tapping anywhere on the row toggles it. TalkBack reads "Notes, collapsed/expanded".
- Expanded content, in order:
  1. Multi-line text field (3–6 lines visible, scrolls with the cursor, `medium` corners, `outline` border), placeholder `notes_placeholder`. Character counter appears from 1800/2000.
  2. `notes_pain` label with the selected value, then a discrete slider from 0 to 10 (9 intermediate steps). Pain is unset until interaction; a Clear pain action removes it. Repeated slider values stay selected. Scale ends below: `notes_pain_ends`.
  3. `notes_symptoms` label, then multi-select tag chips plus `notes_add_tag`.
- Animate the expand with `animateContentSize` over 200 ms, then scroll the expanded Notes card into view without opening the keyboard. Snap when reduced motion is on.

### 3.6 Save and the Undo snackbar
- Save is a full-width filled button, 56 dp, pill-shaped, positioned per §1.6. It **never moves** and is not part of the scroll content.
- Save has matching 12 dp padding above and below the button in both looks.
- When the keyboard opens, the form viewport resizes and the focused note is brought into view. Save remains above the keyboard with at least 12 dp of spacing.
- **Disabled** until at least one value exists (any sleep, rating, note text, pain or tag). Disabled look: `surfaceContainerHighest` fill with an `outline` label. Semantics: disabled, with the hint `save_disabled_hint` ("Pick something first").
- On tap: save, clear the form, collapse Notes, and update "Last check-in" to "just now".
- Then show a **snackbar** for 5 s, 12 dp above Save: `inverseSurface`, `extraSmall` corners, text `saved_snackbar`, and the action `action_undo` in `inversePrimary`. Undo deletes the just-saved row and restores the form exactly. Use `SnackbarDuration` with a custom 5 s timeout, and keep it on screen while TalkBack focus is inside it.

### 3.7 Bottom nav
- Four destinations, **labels always visible**: Today, History, Trends, Meds (`nav_today`, `nav_history`, `nav_trends`, `nav_meds`). Icons are outlined: calendar, list, trend line, pill.
- Active: an indicator pill in `primaryContainer` with the icon in `onPrimaryContainer`, and the label in `onSurface` at weight 700. Inactive: `onSurfaceVariant`.
- Material: glass pill or solid edge bar (§2.1). Implement with M3 `NavigationBar`/`NavigationBarItem(alwaysShowLabel = true)` inside `KompasSurface`.

### 3.8 Top bar and menu
- Today shows the title `nav_today` (`titleLarge`), then two lines of `bodySmall` `onSurfaceVariant`: the localized date and the last check-in line (`today_last_checkin_*`).
- Trailing: a 48 dp overflow button (`menu_open`) that opens the **menu**: Reminders, Notification status, Backup, Settings, Help and tour (`menu_*`).
  - The menu is 236 dp wide, has `extraLarge` corners and is anchored at top-end. It is frosted in glass and opaque in solid.
  - Each item is 48 dp tall. "Help and tour" starts the tour.
- Sub-screens (Settings, Look, Reminders…) show a back arrow and a title. They have no bottom nav.

### 3.9 Sheets
- Modal bottom sheet with a drag handle (32 × 4 dp, `outline`), padding 14/20/18 dp, title `titleLarge`, body `bodyMedium` `onSurfaceVariant`.
- Actions stack vertically: a full-width filled primary button, then a text button.
- Scrim at 30%. Materials as in §2.1.

### 3.10 Answer row (Setup page 3)
- A full-width `surfaceContainer` button, min 60 dp, `large` corners.
- First line: "Reminder · 09:00" or "No reminder" (`titleSmall`).
- Second line: `setup_tap_to_change` in `primary` `labelMedium`, with a trailing check icon.
- Tapping it re-opens the question.

### 3.11 Snackbars, chips, buttons
- Filled button: `primary` / `onPrimary`, 48 dp min, pill. Tonal: `primaryContainer` / `onPrimaryContainer`. Text: `primary` label, 48 dp min height. Outlined: 1 dp `outline`.
- Status chip (e.g. "Taken 08:12"): `primaryContainer` with a check icon. Neutral chip (e.g. "No record"): `surfaceContainerHighest`. Never red or green.

---

## 4. Setup (3 pages)

General rules:
- Shown on first launch. There is no top bar and no bottom nav.
- Content scrolls; the nav row (§3.1) stays put. Pages slide 300 ms horizontally (fade + 28 dp translate, emphasized-decelerate easing). With reduced motion, they cross-fade instantly.
- Leaving the app mid-setup resumes on the same page. Setup is "done" only after the tick.

### 4.1 Page 1: Welcome
Top to bottom, side padding 20 dp:
1. **Wash:** 160 dp tall, `primaryContainer`, `sheet` corners. A centred compass mark, 84 dp (ring `onPrimaryContainer` 3 dp, north needle `primary`, south needle outlined).
2. `app_name` "Kompas", `headlineLarge`, centred, 16 dp above.
3. `welcome_body`, `bodyLarge`, `onSurfaceVariant`, centred.
4. Three lines, 12 dp apart. Each has a 32 dp `surfaceContainer` circle with an 18 dp `primary` icon (lock, info, bolt) and `bodyMedium` text: `welcome_line_private`, `welcome_line_no_diagnosis`, `welcome_line_fast`.
5. If Wording = Under 13: a `primaryContainer` banner with `welcome_guardian`.
6. A divider (`outlineVariant`), then `welcome_emergency` (`bodyMedium`, `onSurfaceVariant`). PL text names 112; EN says "local emergency number".
7. A text-button row: `welcome_help_numbers` (opens the static Help numbers screen: 112, and 999 for medical emergencies) and `welcome_wording` showing the current value ("Wording: General"). Wording expands an inline pair of chips: `wording_general` (default) / `wording_under13`.
- The nav row caption is `setup_next_means`. Pressing Forward **is** the acknowledgement required by IMPLEMENTATION §5.1.
- States: default; wording open; under 13 selected.

### 4.2 Page 2: What today includes
- `setup_tiles_title` (`headlineSmall`), then `setup_tiles_body` (`bodyMedium`, `onSurfaceVariant`).
- One card with five rows, each 60 dp, divided by `outlineVariant`: Sleep amount, Stress, Physical feeling, Mental feeling, Notes. Each row has a trailing M3 `Switch`, **all on**. The whole row is the toggle (`Modifier.toggleable(role = Role.Switch)`).
- Forward works with zero taps. All off is allowed, but then Today shows only Notes plus a hint, and the tiles can be changed in Settings.
- States: any combination of on and off.

### 4.3 Page 3: One question
- `setup_reminder_title` (`headlineSmall`).

| State | What's shown | Forward (tick) result |
|---|---|---|
| **Unanswered** (initial) | Question card (`surfaceContainerLow`, `extraLarge`, 20 dp padding) with `setup_reminder_question` (`titleLarge`), `setup_reminder_sub` (`bodyMedium` `onSurfaceVariant`), then `[Yes]` filled + `[Not now]` tonal | Done, **no reminder stored** |
| **Choosing time** (after Yes) | The card shows `setup_reminder_when`, then chips `09:00` `14:00` `20:00` `Custom` (Custom opens the M3 time picker in a sheet) | Done, no reminder stored |
| **Time chosen** | An answer row "Reminder · 09:00 / Tap to change", a rationale card (bell icon + `setup_notif_rationale`), and the battery line (info icon + `setup_battery_note`, `bodySmall` `onSurfaceVariant`) | Done. **Then** request `POST_NOTIFICATIONS` (API 33+) and save the reminder. If the permission is denied, the reminder is saved but marked as blocked, and Today shows a one-time snackbar `notif_denied_snackbar` with the action "Status". |
| **Not now** | An answer row "No reminder / Tap to change" and `setup_reminder_later` (`bodyMedium` `onSurfaceVariant`) | Done, no reminder, no permission dialog |

- Tapping an answer row returns to Unanswered (for Not now) or Choosing time (for a time).
- The system permission dialog never appears before the rationale sentence is on screen.

### 4.4 After the tick
Navigate to Today, clearing setup from the back stack. Show the **tour offer sheet** once (§5.1).

---

## 5. Spotlight tour

### 5.1 Offer and entry points
- **Offer:** once, the first time Today opens after setup. A sheet with `tour_offer_title`, `tour_offer_body`, `[Show me around]` filled (`tour_show_me`) and `[Not now]` text (`tour_not_now`).
  - Either answer sets `tourOffered = true` in DataStore, which holds no health data. The offer never appears again.
- **Replay:** from the Today menu → "Help and tour", and from Settings → Help → "Replay the tour". Both open Today, if needed, and start at step 1.

### 5.2 Steps: top to bottom over the real Today screen
| # | Target (`TourTarget`) | Tooltip string |
|---|---|---|
| 1 | Sleep card | `tour_step_sleep` |
| 2 | Ratings card (all three rows) | `tour_step_ratings` |
| 3 | Notes row (collapsed) | `tour_step_notes` |
| 4 | Save button | `tour_step_save` |
| 5 | Bottom nav | `tour_step_nav` |

If a target is hidden because its tile is off, skip that step silently and renumber, so it shows "1 of 4".

### 5.3 Overlay
- **Scrim:** `scrim` over the whole screen, including the bars, with a **cutout**. The cutout is a rounded rect equal to the target bounds plus 6 dp padding, 24 dp corners, with a 2 dp `inversePrimary` ring.
- **Tooltip card:** `surface`, `extraLarge` corners, 1 dp `outlineVariant`, 16 dp side margins.
  - Placement: below the cutout if the target's centre is in the top half of the screen, otherwise above, clamped on screen.
  - Contents:
    1. `tour_step_counter` ("2 of 5", `labelSmall` `onSurfaceVariant`)
    2. step text (`bodyLarge`)
    3. a row: `[Skip tour]` text at start, then a spacer, `[Back]` text (from step 2), and `[Next]` filled. `[Done]` replaces Next on the last step.
- **Input:** taps outside the tooltip are swallowed: the dimmed screen is not interactive during the tour. System back = Skip tour.
- **Scrolling:** before showing a step, bring the target into view: `BringIntoViewRequester` on each target, with a 104 dp top and 160 dp bottom margin. Then remeasure.
- **Motion:** the cutout and tooltip animate between steps over 280 ms (emphasized easing). **With reduced motion: no animation.** Cutout and tooltip jump to the new position, and scrolling is instant.

### 5.4 Implementation hint (Compose)
- Each target registers its bounds: `Modifier.onGloballyPositioned { tourRegistry[TourTarget.Sleep] = it.boundsInRoot() }`. Re-register on scroll, layout or material change. The bottom nav position differs between glass and solid.
- Draw the overlay as a full-screen `Box` above the `Scaffold`. A `Canvas` with `graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }` draws the scrim rect, then the cutout `drawRoundRect(..., blendMode = BlendMode.Clear)`, then the ring.
- Accessibility:
  - While the tour is open, apply `Modifier.clearAndSetSemantics {}` to the underlying content.
  - The tooltip gets `paneTitle` = `tour_pane_title` and takes focus on each step.
  - Its text includes the counter and the step, e.g. "Step 2 of 5. Tap how you feel. Tap again to clear."
  - Each step also gives the target's name, e.g. "Highlighted: Save button", via `tour_target_*`.
- Tour state lives in a small `TourController`, a state holder with a `step: Int?`. Nothing about the tour is stored except `tourOffered`.

---

## 6. Screens

### 6.1 Today
- **Scaffold**, top to bottom:
  - top bar (§3.8)
  - a scroll column with 16 dp side padding (14 dp in the mockup; use 16) and 12 dp between cards, holding:
    1. Sleep card (§3.3)
    2. Ratings card (§3.4) with three rating rows (§3.2)
    3. Notes (§3.5)
  - Save (§3.6) pinned above the bottom nav (§3.7)
- Scroll padding: the top bar height + 12 dp at the top. The bottom padding is Save + nav + 24 dp, so the last content can scroll fully above Save.
- **Glass:** content scrolls under the frosted top bar and nav pill; the ambient wash sits behind.
- **Solid:** content stops at the bars, and the opaque strip behind Save is present.
- **States:**

  | State | Behaviour |
  |---|---|
  | Empty | Save disabled; "No check-ins yet" if there is no history |
  | Partially filled | Save enabled |
  | Copied | Banner shown |
  | Saved | Snackbar, then Undo or timeout |
  | Notes open | Notes expanded |
  | Menu open | Overflow menu shown |
  | Tour offer | Offer sheet (§5.1) |
  | Tour active | Overlay (§5.3) |
  | Error saving | Snackbar `error_save_failed` + `action_retry` |
  | DB unavailable | Full-screen key-loss screen (IMPLEMENTATION §4.4) |

- Tiles turned off in settings are not rendered. When the stress, physical and mental tiles are all off, the ratings card is not rendered.
- **Speed:** opening the app, tapping 3 ratings and Save takes ≤ 4 taps with no keyboard.

### 6.2 History
- Top bar: `nav_history`. Bottom nav active: History.
- **Filter chips:** All / Check-ins / Sleep / Medication (`filter_*`). Single select; All is the default.
- **Day groups:** each starts with a header (`labelLarge` weight 700, `onSurfaceVariant`): "Today", "Yesterday", or a localized date. Under it is one card (`surfaceContainerLow`, `extraLarge`) of rows separated by `outlineVariant`.
- Each row has a time column (40 dp, `bodySmall` `onSurfaceVariant`) and content:
  - **Check-in:** tags "Stress · Low", "Physical · Good", "Mental · OK" in `surfaceContainerHighest`, 12 dp corners, `labelMedium`. Symptom tags use the same style. The note snippet is `bodyMedium`, max 2 lines.
  - **Sleep:** "Sleep · 7 h 30 min".
  - **Dose:** the medication name (`bodyMedium`), then a status chip. "Taken 08:12" uses `primaryContainer`. "Skipped" and "Don't remember" are neutral. **"No record" is neutral.** Never write "Missed".
- Tapping a check-in or sleep row opens the Today form directly in edit mode. A secondary Delete entry action at the bottom of the form opens a confirmation sheet with a permanent-deletion explanation.
- Tapping a dose opens a contextual sheet with the medication name, date, time and current status. Taken, Skipped and Don't remember are full-width single-select rows with a visible selected state; Save applies a change, and Taken opens a time picker. A recorded outcome has a separate Delete record action and confirmation. Deleting it removes its recorded outcome chain while keeping snoozes and the scheduled occurrence; an unrecorded scheduled occurrence has no delete action. The confirmation explains that the scheduled dose will remain with no record.
- History action and confirmation sheets use the opaque sheet surface in both materials so entry details remain readable when window blur is ineffective.
- Empty state: `history_empty`.

### 6.3 Trends
- Top bar: `nav_trends`. Bottom nav active: Trends.
- **Period chips:** 14 days / 28 days / 12 weeks (`trends_period_*`).
- **Card per enabled tile** (the mockup shows Physical feeling):
  - title, then a coverage line (`trends_coverage`, plural-aware)
  - a chart, 300 × 150 dp at 1×:
    - A scale legend above the chart names the top, middle and bottom values (e.g. Very good / OK / Very poor); hairline gridlines use `outlineVariant`. This keeps labels readable at 200% font.
    - The **usual range band** (P25–P75 of the last 28 days) is filled with `primary` at 14%.
    - The daily values are `primary` dots (r 3.6 dp). They are joined by a 2 dp line **only between consecutive observed days**. A missing day is a small `outline` dot below the axis, never interpolated.
    - X labels show only the first and last date. A dashed line shows the rolling 14-day median when available; the legend explains dots, lines and gaps. Sleep uses a zero-based duration scale with a minimum 12-hour upper bound.
  - a caption: `trends_usual_band` (with the words for P25 and P75)
- **Weekly card:** title `trends_week_title`. Rows are label → phrase, following IMPLEMENTATION §8.2 (`trends_similar`, `trends_higher_stress`, `trends_better`, `trends_worse`, `trends_lower_stress`, `trends_sleep_more`/`less`). The footer is `trends_based_on`. The comparison needs ≥ 4 days with entries in each week; otherwise show `trends_not_enough_compare`.
- **Possible pattern card:** one per enabled rating when sleep is enabled, with a result shown only when the §8.3 gates pass. Title `trends_pattern_title`, sentence from a template (e.g. `trends_pattern_sleep_physical_higher`), and coverage `trends_pattern_basis`. When the gates fail, show the progress text `trends_pattern_gate` ("Possible patterns appear after 30 nights over 6 weeks. You have 12.").
- **Footer:** `trends_not_advice`.
- Accessibility: each chart has a contentDescription summary plus a "Show as table" text button that expands a table.

### 6.4 Medications ("Meds")
- Top bar: `nav_meds`. Bottom nav active: Meds.
- **Section `meds_today`:** a card of today's occurrences. Each row shows the name (`titleSmall` weight 600), "1 tablet · 20:00" (`bodySmall`), and then:
  - **Pending:** `[Taken]` filled, `[Skip]` tonal, and an overflow with "Don't remember" and "Taken at another time…".
  - **Resolved:** a status chip with `[Undo]` text (within the session) or `[Correct]`.
- **Section `meds_as_needed`:** each row has `[Log a dose]` tonal.
- `[+ Add medication]` is an outlined button **in the content**. There is no FAB, because it would collide with the glass nav.
- **Footer:** `meds_disclaimer`.
- Add/Edit follows IMPLEMENTATION §5.5 with the components above.
- Empty state: `meds_empty` + `[Add medication]`.

### 6.5 Settings and Settings → Look
- Settings uses rows at least 64 dp tall, each with a title and value line: Look, Language, Today tiles, Same as last time, Sleep presets, Reminders, Notification status, Backup, Help, About, Delete all data. Reached from the Today menu.
- **Look** follows §2.6:
  - Group 1 has Liquid glass and High contrast status.
  - Then the **Theme** chips and the **Wallpaper colours** switch.
  - Then the **Language** chips.
  - Then **Help → Replay the tour**.
- Changing the material, theme or language redraws immediately, and the layout does not move.
- The Settings list also contains the quick-rate dimension picker. Sleep presets are edited as one to four distinct minute values (0–1440); valid edits apply immediately. Wallpaper colours show the red/green explanation regardless of the current accent.

---

## 7. Motion and haptics
| Event | Motion | Reduced motion | Haptic |
|---|---|---|---|
| Setup page change | 300 ms slide + fade (emphasized decelerate) | instant cross-fade | light tick on nav buttons |
| Progress line | 300 ms width | snap | — |
| Forward guard | 150 ms fade 50%→100% at 600 ms | snap to 100% at 600 ms | — |
| Rating select/clear | instant colour change (≤ 120 ms) | instant | `HapticFeedbackConstants.CLOCK_TICK` |
| Notes expand | 200 ms `animateContentSize` | snap | — |
| Save | snackbar slides in (M3 default) | fade only | `CONFIRM` (API 30+), else `CONTEXT_CLICK` |
| Tour step | 280 ms cutout + tooltip move | jump | — |
| Sheet | M3 default | fade only | — |

- **Reduced motion** = `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` ("Remove animations"). Read it once per resume into `LocalReducedMotion`.
- Haptics use `View.performHapticFeedback`. The system haptics setting is respected automatically. There are no custom vibration patterns.

## 8. Accessibility
- **Targets** are ≥ 48 dp everywhere, including text buttons. Test this with the Accessibility Scanner.
- **TalkBack labels** (all from resources):
  - Rating choice: "<word>, <n> of 5" (`a11y_rating_choice`), plus the row's echo.
  - Sleep chip: "7 hours" (`a11y_sleep_hours`, plural).
  - The "Same as yesterday" state is announced as "selected".
  - Save, disabled: "Save, unavailable. Pick something first."
  - Setup Forward during the guard has no special label.
  - Nav items use their labels.
  - The menu button is "More options" (`menu_open`).
  - Tour: §5.4.
- **Live regions:** the snackbar, the "copied" banner and saving errors are polite.
- **200% font:** nothing clips.
  - Rating rows wrap to two lines.
  - The top bar subtitle wraps.
  - Save stays 56 dp but its label may scale.
  - The bottom nav keeps its labels; allow 2 lines, then increase the bar height.
  - Setup scrolls above the fixed nav row.
- **Contrast:** text ≥ 4.5:1, and UI components and focus indicators ≥ 3:1, in both themes. Frost never carries body text. High contrast forces solid (§2.4).
- **Colour is never the only signal:** selected states also carry weight 700 and are announced as "selected".
- **Keyboard and switch access:** focus order follows the visual order, focus is visible, and Enter activates.

## 9. Do / don't (quick reference)
- Do keep Save and the nav in fixed positions. Don't hide Save while scrolling.
- Do use the same accent for every selection. Don't tint by value.
- Do say "No record". Don't say "Missed".
- Do keep setup at 3 pages. Don't add settings to setup.
- Do frost only the bars, the menu and sheets. Don't frost controls or cards.

---
## 10. String table (EN / PL)

Rules:
- Keys are stable. Once released, never rename a key; add a new key instead.
- EN goes in `values/strings.xml` and PL in `values-pl/strings.xml`.
- Use positional placeholders (`%1$s`, `%1$d`). Rows marked **plural** are `<plurals>` with Polish forms one/few/many/other; their PL column shows those forms in that order.
- `app_name`, `lang_pl` and `lang_en` are `translatable="false"`.
- **PL is a DRAFT.** It must be reviewed by a native speaker (Task 28) before release.
- Avoid gendered Polish verb forms; rephrase neutrally.

### 10.1 App, actions, navigation
| Key | EN | PL (draft) |
|---|---|---|
| `app_name` | Kompas | Kompas |
| `action_next` | Next | Dalej |
| `action_back` | Back | Wstecz |
| `action_done` | Done | Gotowe |
| `action_yes` | Yes | Tak |
| `action_not_now` | Not now | Nie teraz |
| `action_undo` | Undo | Cofnij |
| `action_retry` | Try again | Spróbuj ponownie |
| `action_status` | Status | Stan |
| `action_save` | Save | Zapisz |
| `action_edit` | Edit | Edytuj |
| `nav_today` | Today | Dziś |
| `nav_history` | History | Historia |
| `nav_trends` | Trends | Trendy |
| `nav_meds` | Meds | Leki |
| `menu_open` | More options | Więcej opcji |
| `menu_reminders` | Reminders | Przypomnienia |
| `menu_status` | Notification status | Stan powiadomień |
| `menu_backup` | Backup | Kopia zapasowa |
| `menu_settings` | Settings | Ustawienia |
| `menu_help_tour` | Help and tour | Pomoc i przewodnik |

### 10.2 Setup
| Key | EN | PL (draft) |
|---|---|---|
| `welcome_body` | A private place to note how you feel, in a few seconds. | Prywatne miejsce, żeby zapisać, jak się czujesz. Kilka sekund. |
| `welcome_line_private` | It stays on this phone. No internet, no account, no analytics. | Zostaje w tym telefonie. Bez internetu, bez konta i bez analityki. |
| `welcome_line_no_diagnosis` | It records what you enter. It does not diagnose or give dosing advice. | Zapisuje to, co wpiszesz. Nie diagnozuje i nie doradza dawek. |
| `welcome_line_fast` | A check-in is a few taps. Notes are optional. | Wpis to kilka stuknięć. Notatki są opcjonalne. |
| `welcome_guardian` | Use Kompas together with a parent or guardian. | Korzystaj z Kompasu razem z rodzicem lub opiekunem. |
| `welcome_emergency` | In an emergency, call your local emergency number. | W nagłym wypadku dzwoń pod 112. |
| `welcome_help_numbers` | Help numbers | Numery pomocy |
| `welcome_wording` | Wording: %1$s | Słowa: %1$s |
| `wording_general` | General | Ogólne |
| `wording_under13` | Under 13 | Poniżej 13 lat |
| `setup_next_means` | Next means: I understand | Dalej znaczy: rozumiem |
| `setup_tiles_title` | What should today include? | Co ma być w dzisiejszym wpisie? |
| `setup_tiles_body` | All of these are on. Turn one off if you don't want it. | Wszystko jest włączone. Wyłącz to, czego nie chcesz. |
| `tile_sleep` | Sleep amount | Ilość snu |
| `tile_stress` | Stress | Stres |
| `tile_physical` | Physical feeling | Samopoczucie fizyczne |
| `tile_mental` | Mental feeling | Samopoczucie psychiczne |
| `tile_notes` | Notes | Notatki |
| `setup_reminder_title` | A reminder | Przypomnienie |
| `setup_reminder_question` | Add a check-in reminder? | Dodać przypomnienie o wpisie? |
| `setup_reminder_sub` | One a day is usually enough. You can add more later. | Zwykle wystarcza jedno dziennie. Więcej dodasz później. |
| `setup_reminder_when` | When? | O której? |
| `time_custom` | Custom | Inna |
| `setup_answer_reminder` | Reminder · %1$s | Przypomnienie · %1$s |
| `setup_answer_none` | No reminder | Bez przypomnienia |
| `setup_tap_to_change` | Tap to change | Stuknij, aby zmienić |
| `setup_notif_rationale` | Next, Android asks to allow notifications. Kompas only uses them for the reminders you set. | Za chwilę Android zapyta o zgodę na powiadomienia. Kompas używa ich tylko do Twoich przypomnień. |
| `setup_battery_note` | Android may delay reminders, and force-stopping the app cancels them until you open it again. | Android może opóźniać przypomnienia, a wymuszone zatrzymanie aplikacji anuluje je do jej ponownego otwarcia. |
| `setup_reminder_later` | You can add reminders later from the menu on Today. | Przypomnienia dodasz później z menu na ekranie Dziś. |
| `notif_denied_snackbar` | Reminders won't appear. You can change this in Status. | Przypomnienia się nie pojawią. Możesz to zmienić w Stanie. |
| `help_numbers_title` | Help numbers | Numery pomocy |
| `help_112` | 112: emergency number (EU) | 112: numer alarmowy |
| `help_999` | 999: medical emergency (Poland) | 999: pogotowie ratunkowe |

### 10.3 Today
| Key | EN | PL (draft) |
|---|---|---|
| `today_last_checkin` | Last check-in: %1$s | Ostatni wpis: %1$s |
| `today_last_checkin_now` | Last check-in: just now | Ostatni wpis: przed chwilą |
| `today_last_checkin_none` | No check-ins yet | Brak wpisów |
| `sleep_title` | Sleep amount | Ilość snu |
| `sleep_last_night` | Last night | Ostatnia noc |
| `sleep_hours_chip` | %1$d h | %1$d godz. |
| `sleep_duration_hm` | %1$d h %2$d min | %1$d godz. %2$d min |
| `sleep_other` | Other | Inne |
| `sleep_same_as_yesterday` | Same as yesterday: %1$s | Jak wczoraj: %1$s |
| `sleep_reused` | %1$s, from yesterday | %1$s, z wczoraj |
| `sleep_add` | + Add sleep | + Dodaj sen |
| `sleep_summary` | Sleep · %1$s | Sen · %1$s |
| `today_how_do_you_feel` | How do you feel? | Jak się czujesz? |
| `today_same_as_last` | Same as last time | Jak ostatnio |
| `today_copied_banner` | Copied from %1$s. Change anything that's different. | Skopiowano z %1$s. Zmień to, co jest inaczej. |
| `label_stress` | Stress | Stres |
| `label_physical` | Physical feeling | Samopoczucie fizyczne |
| `label_mental` | Mental feeling | Samopoczucie psychiczne |
| `rating_stress_1` | None | Brak |
| `rating_stress_2` | Low | Mały |
| `rating_stress_3` | Moderate | Średni |
| `rating_stress_4` | High | Duży |
| `rating_stress_5` | Very high | Bardzo duży |
| `rating_feel_1` | Very poor | Bardzo źle |
| `rating_feel_2` | Poor | Źle |
| `rating_feel_3` | OK | Tak sobie |
| `rating_feel_4` | Good | Dobrze |
| `rating_feel_5` | Very good | Bardzo dobrze |
| `notes_title` | Notes | Notatki |
| `notes_hint` | Optional: text, pain, symptoms | Opcjonalnie: tekst, ból, objawy |
| `notes_placeholder` | Anything else? | Coś jeszcze? |
| `notes_pain` | Pain 0–10 | Ból 0–10 |
| `notes_pain_value` | Pain: %1$d/10 | Ból: %1$d/10 |
| `notes_clear_pain` | Clear pain | Wyczyść ból |
| `notes_pain_unset` | Not recorded | Nie zapisano |
| `notes_pain_ends` | 0 = no pain, 10 = worst imaginable | 0 = brak bólu, 10 = najgorszy możliwy |
| `notes_symptoms` | Symptoms | Objawy |
| `notes_add_tag` | + Add | + Dodaj |
| `tag_headache` | Headache | Ból głowy |
| `tag_fever` | Fever | Gorączka |
| `tag_cough` | Cough | Kaszel |
| `tag_sore_throat` | Sore throat | Ból gardła |
| `tag_nausea` | Nausea | Nudności |
| `tag_stomach_ache` | Stomach ache | Ból brzucha |
| `tag_tiredness` | Tiredness | Zmęczenie |
| `tag_runny_nose` | Runny nose | Katar |
| `save_disabled_hint` | Pick something first | Najpierw coś wybierz |
| `saved_snackbar` | Check-in saved | Wpis zapisany |
| `error_save_failed` | Couldn't save. Your entry is still here. | Nie udało się zapisać. Wpis nadal tu jest. |

### 10.4 Tour
| Key | EN | PL (draft) |
|---|---|---|
| `tour_offer_title` | Want a 20-second tour? | Krótki przewodnik (20 s)? |
| `tour_offer_body` | It points at the parts of Today you will use. You can stop at any step. | Pokaże najważniejsze miejsca ekranu Dziś. Możesz przerwać w każdej chwili. |
| `tour_show_me` | Show me around | Pokaż mi |
| `tour_not_now` | Not now | Nie teraz |
| `tour_skip` | Skip tour | Pomiń |
| `tour_step_counter` | %1$d of %2$d | %1$d z %2$d |
| `tour_pane_title` | Tour | Przewodnik |
| `tour_step_sleep` | Pick last night's sleep, or reuse yesterday's with one tap. | Wybierz długość snu albo jednym stuknięciem użyj wczorajszej. |
| `tour_step_ratings` | Tap how you feel. Tap again to clear. | Stuknij, jak się czujesz. Stuknij ponownie, aby wyczyścić. |
| `tour_step_notes` | Notes are optional. Open them for text, pain 0–10 or symptoms. | Notatki są opcjonalne. Otwórz je, by dodać tekst, ból 0–10 lub objawy. |
| `tour_step_save` | Save stays here. It turns on once you pick something. | Zapisz jest zawsze tutaj. Włącza się, gdy coś wybierzesz. |
| `tour_step_nav` | History, Trends and Meds live down here. Replay this tour from the menu. | Historia, Trendy i Leki są tutaj na dole. Przewodnik powtórzysz z menu. |
| `tour_target_sleep` | Highlighted: sleep | Wyróżnione: sen |
| `tour_target_ratings` | Highlighted: ratings | Wyróżnione: oceny |
| `tour_target_notes` | Highlighted: notes | Wyróżnione: notatki |
| `tour_target_save` | Highlighted: Save button | Wyróżnione: przycisk Zapisz |
| `tour_target_nav` | Highlighted: bottom navigation | Wyróżnione: dolna nawigacja |

### 10.5 History
| Key | EN | PL (draft) |
|---|---|---|
| `filter_all` | All | Wszystko |
| `filter_checkins` | Check-ins | Wpisy |
| `filter_sleep` | Sleep | Sen |
| `filter_medication` | Medication | Leki |
| `history_today` | Today | Dziś |
| `history_yesterday` | Yesterday | Wczoraj |
| `history_tag` | %1$s · %2$s | %1$s · %2$s |
| `history_short_physical` | Physical | Fizycznie |
| `history_short_mental` | Mental | Psychicznie |
| `history_taken_at` | Taken %1$s | Wzięte %1$s |
| `outcome_skipped` | Skipped | Pominięte |
| `outcome_unknown` | Don't remember | Nie pamiętam |
| `outcome_none` | No record | Brak wpisu |
| `history_empty` | Nothing yet. Your entries will appear here. | Na razie nic. Tu pojawią się Twoje wpisy. |
| `history_delete_entry` | Delete entry | Usuń wpis |
| `history_delete_record` | Delete record | Usuń zapis |
| `history_delete_checkin_title` | Delete this check-in? | Usunąć ten wpis? |
| `history_delete_sleep_title` | Delete this sleep record? | Usunąć ten zapis snu? |
| `history_delete_dose_title` | Delete this dose record? | Usunąć ten zapis dawki? |
| `history_delete_permanent` | This can't be undone. | Tego nie da się cofnąć. |
| `history_delete_scheduled` | The scheduled dose will remain with no record. This can't be undone. | Zaplanowana dawka pozostanie bez wpisu. Tego nie da się cofnąć. |
| `history_dose_datetime` | %1$s · %2$s | %1$s · %2$s |
| `history_current_status` | Current status: %1$s | Obecny status: %1$s |
| `history_choose_status` | Choose a status | Wybierz status |
| `history_time_taken` | Time taken | Godzina przyjęcia |

### 10.6 Trends
| Key | EN | PL (draft) |
|---|---|---|
| `trends_period_14d` | 14 days | 14 dni |
| `trends_period_28d` | 28 days | 28 dni |
| `trends_period_12w` | 12 weeks | 12 tyg. |
| `trends_coverage` (**plural** on total) | Entries on %1$d of %2$d days | Wpisy w %1$d z %2$d dnia / dni / dni / dnia |
| `trends_usual_band` | Shaded band: your usual range over the last 28 days, %1$s to %2$s. | Pasek: Twój zwykły zakres z 28 dni, od %1$s do %2$s. |
| `trends_usual_need` (**plural**) | Need 7 days with entries to show your usual range (you have %1$d). | Potrzeba 7 dni z wpisami, by pokazać zwykły zakres (masz %1$d). |
| `trends_week_title` | This week vs last week | Ten tydzień a poprzedni |
| `trends_similar` | similar to last week | podobnie jak tydzień temu |
| `trends_better` | better than last week | lepiej niż tydzień temu |
| `trends_worse` | lower than last week | niżej niż tydzień temu |
| `trends_higher_stress` | higher than last week | wyżej niż tydzień temu |
| `trends_lower_stress` | lower than last week | niżej niż tydzień temu |
| `trends_sleep_more` | about %1$s more per night | ok. %1$s więcej na noc |
| `trends_sleep_less` | about %1$s less per night | ok. %1$s mniej na noc |
| `trends_based_on` | Based on %1$d and %2$d days with entries. | Na podstawie %1$d i %2$d dni z wpisami. |
| `trends_not_enough_compare` | Not enough entries to compare (need 4 days in each week). | Za mało wpisów do porównania (potrzeba 4 dni w każdym tygodniu). |
| `trends_pattern_title` | Possible pattern | Możliwy wzorzec |
| `trends_pattern_sleep_physical_higher` | After nights of %1$s or more, you often rated physical feeling higher the next day. | Po nocach %1$s lub dłuższych Twoje oceny samopoczucia fizycznego były często wyższe. |
| `trends_pattern_basis` | In your entries so far: %1$d nights over %2$d weeks. | W Twoich wpisach: %1$d nocy w ciągu %2$d tygodni. |
| `trends_pattern_gate` | Possible patterns appear after 30 nights over 6 weeks. You have %1$d. | Możliwe wzorce pojawią się po 30 nocach w ciągu 6 tygodni. Masz %1$d. |
| `trends_not_advice` | This is not medical advice. If you are worried about your health, talk to a doctor. | To nie jest porada medyczna. Jeśli martwisz się o zdrowie, porozmawiaj z lekarzem. |
| `trends_show_table` | Show as table | Pokaż jako tabelę |

Note: `trends_worse` says "lower", not "worse", on purpose. That keeps the wording descriptive, which IMPLEMENTATION §8.4 requires. The phrasing-guard test checks it.

### 10.7 Medications
| Key | EN | PL (draft) |
|---|---|---|
| `meds_today` | Today's doses | Dzisiejsze dawki |
| `meds_as_needed` | As needed | W razie potrzeby |
| `action_taken` | Taken | Wzięte |
| `action_skip` | Skip | Pomiń |
| `action_log_dose` | Log a dose | Zapisz dawkę |
| `action_add_medication` | Add medication | Dodaj lek |
| `action_correct` | Correct | Popraw |
| `meds_taken_other_time` | Taken at another time… | Wzięte o innej porze… |
| `meds_disclaimer` | Kompas reminds you about what you entered. It does not check doses or interactions. | Kompas przypomina o tym, co wpiszesz. Nie sprawdza dawek ani interakcji. |
| `meds_empty` | No medications yet. | Brak leków. |

### 10.8 Settings and Look
| Key | EN | PL (draft) |
|---|---|---|
| `settings_title` | Settings | Ustawienia |
| `look_title` | Look | Wygląd |
| `look_glass` | Liquid glass | Płynne szkło |
| `look_glass_desc` | Frosted bars and sheets. Buttons and choices stay solid. | Matowe paski i arkusze. Przyciski i wybory zostają pełne. |
| `look_glass_device_on` | This phone can blur (Android 12+), so glass starts on. | Ten telefon obsługuje rozmycie (Android 12+), więc szkło jest domyślnie włączone. |
| `look_glass_unsupported` | This phone draws the solid look (needs Android 12 or newer). | Ten telefon rysuje pełny wygląd (wymaga Androida 12 lub nowszego). |
| `look_glass_forced_solid` | Off while high contrast or battery saver is on. | Wyłączone, gdy włączony jest wysoki kontrast lub oszczędzanie baterii. |
| `look_hc` | High contrast (system) | Wysoki kontrast (systemowy) |
| `look_hc_desc` | When on, Kompas always draws the solid look. | Gdy włączony, Kompas zawsze rysuje pełne tło. |
| `look_theme` | Theme | Motyw |
| `theme_system` | System | Systemowy |
| `theme_light` | Light | Jasny |
| `theme_dark` | Dark | Ciemny |
| `look_dynamic` | Wallpaper colours | Kolory z tapety |
| `look_dynamic_desc` | When off, Kompas uses indigo everywhere. | Gdy wyłączone, wszędzie używane jest indygo Kompasu. |
| `look_dynamic_redgreen_note` | Your wallpaper gives a red or green accent. Kompas never uses colour to judge how you feel. | Tapeta daje czerwony lub zielony akcent. Kompas nigdy nie ocenia samopoczucia kolorem. |
| `look_language` | Language | Język |
| `lang_system` | System | Systemowy |
| `lang_pl` | Polski | Polski |
| `lang_en` | English | English |
| `look_help` | Help | Pomoc |
| `look_replay_tour` | Replay the tour | Powtórz przewodnik |

### 10.9 Accessibility-only strings
| Key | EN | PL (draft) |
|---|---|---|
| `a11y_rating_choice` | %1$s, %2$d of 5 | %1$s, %2$d z 5 |
| `a11y_sleep_hours` (**plural**) | %1$d hours | %1$d godzina / godziny / godzin / godziny |
| `a11y_save_disabled` | Save, unavailable. Pick something first. | Zapisz, niedostępne. Najpierw coś wybierz. |
| `a11y_selected` | selected | wybrane |
| `a11y_notes_collapsed` | Notes, collapsed | Notatki, zwinięte |
| `a11y_notes_expanded` | Notes, expanded | Notatki, rozwinięte |
| `a11y_chart_summary` | %1$s chart: %2$s | Wykres %1$s: %2$s |
| `a11y_tour_step` | Step %1$d of %2$d. %3$s | Krok %1$d z %2$d. %3$s |

Strings for screens not mocked (Status, Backup, About) follow IMPLEMENTATION §5.6–§5.9. Add them with the same key prefixes (`reminders_`, `status_`, `backup_`, `about_`) when those tasks are built.

---

## 11. Traceability to the mockups
| Mockup frame | Sections |
|---|---|
| Setup: 3 pages, then the tour offer | §3.1, §3.10, §4, §5.1 |
| Spotlight tour, 5 steps | §5 |
| Today | §3.2–§3.9, §6.1 |
| History / Trends / Meds | §6.2–§6.4 |
| Settings → Look, Menu sheet | §2.6, §3.8, §6.5 |

### Reminders interaction (Task 22)

Reminders use solid content cards, with time, selected days, optional label, a labelled enable switch, and contextual Edit and Delete actions. Add and Edit open a scrollable form; deletion asks for confirmation. Quiet hours have a separate scrollable editor for days, start and end, check-in behavior and medication sound behavior. Days identify when a window starts, including overnight windows. The quiet-hours card summarizes the active window and both delivery behaviors. Medication privacy and snooze settings and test notifications have clearly labelled expandable sections; the test section shows notification or channel blocking, the permission rationale, and an action per existing channel. Important appears once its channel exists. Forms wrap at large font sizes and work with both shell materials.

### Notification status interaction (Task 23)

Status uses scrollable solid content cards in both shell materials. Settings and channels are grouped in compact, fully tappable rows with their state, destination hint, and a chevron. When notification permission is denied on Android 13+, the row shows the rationale before a tap launches the system permission dialog directly; a denial offers Android settings. The DND row explains why Kompas is absent from Android’s access list and points to the Important medication channel when available, while retaining a link to the access list. Other settings open their named Android destinations. Existing channels show importance; the Important channel also shows its DND bypass state and explains its priority-mode limit. Battery optimisation opens the system list without requesting an exemption. Delivery shows the last fired reminder, any delay over ten minutes, and up to three upcoming registrations with their delivery modes. Status refreshes on return to the foreground.
