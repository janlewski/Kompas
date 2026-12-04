# Spike: glass and solid materials

Checked against the Android API reference on 2026-12-01 (compileSdk 37, targetSdk 36). No third-party blur library is used.

## What is public

| Need | API | Since | What it does |
|---|---|---|---|
| Increased contrast | `UiModeManager.getContrast()` | 34 | Float in [-1, 1]. `0` is the default. Above `0` is increased contrast. `addContrastChangeListener` reports changes. |
| Increased contrast before 34 | none found | — | Treat contrast as off. |
| Battery saver | `PowerManager.isPowerSaveMode()` | 21 | `ACTION_POWER_SAVE_MODE_CHANGED` when it changes. |
| Low-RAM device | `ActivityManager.isLowRamDevice()` | 19 | Solid default. A later Look control may still choose glass. |
| Cross-window blur | `WindowManager.isCrossWindowBlurEnabled()` | 31 | False when the GPU cannot blur, while battery saver is on, or when the user turns on Reduce blur effects. `addCrossWindowBlurEnabledListener` reports changes. |
| Reduce blur effects | no `Settings` key in the public reference | — | The accessibility toggle disables cross-window blur. `isCrossWindowBlurEnabled()` is the signal apps can read. |
| In-window backdrop blur | `GraphicsLayer.record` + `BlurEffect` | 31 (render effect) | Blurs pixels recorded in the same window. `Modifier.blur()` blurs a composable's own pixels, so it is only used for the ambient wash. |
| Sheet window blur | `Window.setBackgroundBlurRadius` | 31 | Blurs behind a translucent floating window, and only while `isCrossWindowBlurEnabled()` is true. Radius `0` clears it. |

`getContrast() > 0`, power save, and cross-window blur being off all force the solid look, including when glass was chosen. Below API 31 the look is solid. On a low-RAM device, or if a future frame-time check fails, the automatic choice is solid and an explicit glass choice still wins, unless one of the forced-solid conditions above is on.

## How Kompas draws it

Bars record the page with `rememberGraphicsLayer()` and, in glass, draw that layer clipped to the bar with a 20 dp `BlurEffect`, then `glassFill` (62%) and a 1 dp `glassRim`. The top bar's rim is its bottom edge. The bottom bar's rim is its top edge. The page padding matches the measured bar heights in both materials, so the chrome stays put when the material changes.

The overflow menu is a popup window, so it does not sample the page layer. It uses `glassFill` and a full rim. A sheet asks its dialog window for `setBackgroundBlurRadius` (20 dp in pixels) when cross-window blur is enabled, and otherwise keeps the same translucent fill.

The bottom nav stays a full-width bar in both materials. The glass inset pill in DESIGN §1.6 would change the bar's bounds, which fights the rule that switching materials does not move the layout. The pill can be a drawing change later only if the labels stay in the same place.

## Frame timing

Not measured. The exit criterion is a Macrobenchmark `FrameTimingMetric` of Today scrolling in glass against solid, on a low-end phone and a mid-range phone. This session had an API 35 emulator and did not record those two devices, so no number is invented here. Until that run exists, `frameTimingAllowsGlass` stays true and only `isLowRamDevice()` selects the solid default for a device class.

## Ambient wash edges

The decorative circles previously showed rectangular edges because their blur was clipped to each circle's bounds. The ambient wash uses unbounded blur so the fade extends beyond those bounds. The API 35 emulator was visually checked in Settings and Look; this observation is not a frame-time measurement.
