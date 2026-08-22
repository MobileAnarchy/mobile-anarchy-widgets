# Changelog

All notable changes to this project are documented here. This project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.2.0] — 2026-08-22

### Added

- **Programmatic actuation for `JoystickView`, `DpadView` and `ThrottleSlider`.** Each
  widget gains an `actuate(...)` and `release(notifyListener: Boolean = true)` pair that
  positions the control exactly as a touch would — using each widget's existing coordinate
  convention (the joystick's normalized `-1f..1f` with its documented Y sign, a
  `DpadView.Direction`, or the slider's `0f..1f` / `-1f..1f` value) — for demos, tutorials,
  replaying a recorded input, or driving a control loop from a test without a real finger on
  the glass.
  - `notifyListener` (default `true`) controls whether the usual listener callbacks fire, so
    a silent call can seed or restore a position without it being mistaken for user input.
  - `release()` honours each widget's existing release behaviour: the joystick springs back
    to centre if `autoRecenter` is set, the slider springs to zero if `returnToZeroOnRelease`
    is set, and the d-pad returns to `Direction.NONE`.
  - **Real touch always wins.** `actuate()` and `release()` are ignored while the widget is
    genuinely being touched, and touching a widget that is sitting in a programmatically set
    position takes over immediately — a deliberate rule so code can never fight the user for
    a control they are actually holding.
  - Fully additive; no existing API changed shape.

## [2.1.1] — 2026-08-05

### Changed

- **Widget default colours now use the right roles.** Inert parts (joystick base, d-pad
  body, throttle track) derive a neutral from the theme's `textColorPrimary` at low alpha,
  and moving parts take `colorPrimary`. 2.1.0 mapped the base to `colorControlNormal` and
  the handle to `colorAccent`, which under a Material 3 theme produced a dark slate base and
  a muddy brown handle. New `Context.neutralSurfaceColor()` helper in `core`.
- **`DpadView` arms are rounded**, and the pressed highlight is clipped to the pad body so
  it matches the shape exactly instead of approximating it.

### Demo app

Rebuilt on Material 3, which is worth calling out because the demo *is* the shop window:

- Material 3 theme with a tonal palette seeded from the brand colour, in light and dark.
- A `MaterialToolbar` with a working back arrow on every screen — previously the only way
  back was the system gesture.
- Card-based launcher with per-widget icons and a collapsing large title.
- Switches and segmented buttons in place of buttons labelled with their own state, an
  outlined text field for the debounce demo, and a Material slider for the delay.
- Consistent reading order on every screen: value, then widget, then options.
- Instrument screens (video wall, cockpit) stay dark in both modes, as NVR software does.
- Proper edge-to-edge insets rather than content sliding under the system bars.

## [2.1.0] — 2026-08-05

### Added

- **`DpadView`** (`com.mobileanarchy.widgets:dpad`) — a directional pad reporting discrete
  4-way or 8-way input, with a centre dead zone, optional auto-repeat while held, sliding
  between arms without lifting, and hardware `KEYCODE_DPAD_*` support so a physical
  controller drives the same listener.
- **`ThrottleSlider`** (`com.mobileanarchy.widgets:throttle-slider`) — a vertical or
  horizontal throttle axis. Unipolar (`0`..`1`) or bipolar (`-1`..`1`) with the fill running
  outward from centre, optional detents with haptic ticks, a soft centre notch on bipolar
  sliders, and optional spring return to zero on release.
- **API documentation.** Dokka is wired up and every published artifact now ships a
  javadoc jar — which Maven Central requires and 2.0.0 was missing.
- **RTL support in `DockPanel`.** `DockPosition.START` and `END` mirror with the layout
  direction; `LEFT` and `RIGHT` remain absolute for the cases that want a fixed edge.
- **Theme-aware defaults.** Widgets resolve their default colours from the host theme
  (`colorAccent`, `colorControlNormal`) instead of painting themselves a fixed grey, so an
  unstyled widget follows the app's palette and dark mode.
- A **cockpit demo** composing five widgets on one screen, plus demos for the two new
  widgets. The `DockPanel` demo is now a filter panel over a live list, which actually
  demonstrates its non-modal behaviour.
- Screenshots throughout the README and per-widget docs.
- 44 more unit tests, including the first coverage for `DockPanel`.

### Fixed

- **`DockPanel.addView()` from code no longer breaks the panel.** Children added
  programmatically became siblings of the handle instead of panel content, so the panel
  retracted around them. Both XML and programmatic children now route to the content area.
- The build pins a **JDK 23 toolchain** for compilation, tests and documentation, so it no
  longer depends on which JDK happens to run the Gradle daemon. Robolectric and Dokka both
  fail outright on a JDK 25 runtime.
- Demo app content no longer draws underneath the system bars on targetSdk 35+.

### Known gaps

- Binary-compatibility validation is not yet enabled. Both
  `binary-compatibility-validator` and Kotlin's own `abiValidation` are currently
  incompatible with AGP 9's built-in Kotlin support; see the TODO in
  `build-logic/src/main/kotlin/mobileanarchy.library.gradle.kts`.

## [2.0.0] — 2026-08-03

The first release in fifteen years. A full Kotlin rewrite of the original Google Code
project, published as separate artifacts per widget.

### Breaking

- **Package renamed** from `com.MobileAnarchy.Android.Widgets.*` to
  `com.mobileanarchy.widgets.*`, matching Java package naming conventions.
- **Split into per-widget artifacts.** There is no longer one library containing
  everything; depend on `joystick`, `tiles-layout`, `dockpanel` and/or
  `threshold-edittext`, optionally via the `bom`.
- **Drag & Drop removed.** Superseded by `View.startDragAndDrop()` (API 24+). The 1.x
  implementation was a process-wide singleton holding an Activity context.
- **SortableListView removed.** Superseded by `ItemTouchHelper`. It was also AOSP code
  redistributed without its Apache-2.0 header; see [LICENSE](LICENSE).
- **Licence changed from BSD to MIT**, by the same copyright holder.
- **XML attributes renamed and namespaced** (`app:joystick_*`, `app:dock_*`, `app:tiles_*`,
  `app:threshold_*`). 1.x attributes never worked reliably — see below.
- `DockPanel` takes its content as **child views** rather than a layout resource id.
- `TilesLayout` presets use **fractions (0f..1f)** rather than 0-100 percentages.
- Minimum SDK is 21.

See [docs/migrating-from-1.x.md](docs/migrating-from-1.x.md) for a side-by-side guide.

### Fixed

- **XML attributes now actually apply.** Every widget declared a `<declare-styleable>` and
  then ignored it, parsing attributes against a hand-written namespace string
  (`"http://com.MobileAnarchy.Android.Widgets"`) instead of calling
  `obtainStyledAttributes`. Configuration set in XML was silently discarded.
- **TilesLayout animates correctly.** 1.x drove transitions with the legacy
  `android.view.animation` API, which moves only where a view is drawn, then chased each
  animation with a manual `setLayoutParams` and a 1ms dummy animation to hide the flicker —
  and added each tile's animation to both the tile and a parent `AnimationSet`, driving it
  twice. The source carried a comment conceding the animation was broken. Now a single
  `ChangeBounds` transition animates real layout bounds.
- **DockPanel opens and closes reliably.** 1.x called `setAnimation()` followed by
  `animation.start()`, which is not how that API works; `startAnimation()` is. The panel now
  animates its measured size, so hit testing and focus track the animation.
- **DockPanel no longer swallows initialisation errors.** A bare `catch (Exception ex) {}`
  around the whole of `Init` hid every setup failure.
- **ThresholdEditText no longer leaks callbacks.** Pending `Runnable`s are cancelled on
  detach; 1.x could deliver a callback into a destroyed Activity.
- **Joystick `wrap_content` measures correctly.** 1.x returned the full available size for
  every non-`UNSPECIFIED` spec, so a `wrap_content` stick silently filled its parent.
- **Joystick clicks work on modern hardware.** 1.x detected clicks from touch *pressure*,
  which most capacitive digitisers report as a constant. Replaced with real tap detection
  based on touch slop and tap timeout.
- **`DualJoystickView` no longer needs manual touch offsets.** It relies on Android's own
  pointer splitting, so both sticks work simultaneously regardless of where the widget sits.
- Removed use of the private `android.R.drawable.edit_text` as TilesLayout's default tile
  background.
- `normalizedY` returns `0f` rather than `-0.0f` when the stick is centred.
- Corrected `setOnJostickMovedListener` and `onThersholdTextChanged` spellings.

### Added

- **TilesLayout presets**: `SINGLE`, `SIDE_BY_SIDE`, `GRID_2X2`, `GRID_3X3`, `GRID_4X4`,
  `SPOTLIGHT_1_PLUS_5`, plus `grid(columns, rows)` and `spotlight()` builders.
- **TilesLayout tap-to-maximise** via `focusTile()` / `clearTileFocus()`, and
  `cycleBuiltInPreset()`.
- TilesLayout keeps off-preset children attached but hidden, so live video feeds survive a
  layout change.
- **Joystick drawable customisation** (`joystick_baseDrawable`, `joystick_handleDrawable`) —
  the customisation interface the 1.x README promised but never shipped.
- Joystick spring-physics recentring, replacing five hand-scheduled `postDelayed` frames.
- Joystick readable state: `normalizedX`, `normalizedY`, `angleDegrees`, `distance`,
  `isEngaged`.
- **DockPanel drag-to-toggle** with velocity-based settling.
- DockPanel auto-orienting chevron handle and correct screen-reader descriptions.
- `onSaveInstanceState` / `onRestoreInstanceState` for every widget.
- `ThresholdEditText.flush()` and `cancelPending()`.
- Kotlin conveniences: `doOnMoved { }`, `doOnThresholdTextChanged { }`.
- Explicit API mode, so the published surface is deliberate rather than inferred.
- Unit tests covering joystick coordinate maths, debounce behaviour, and preset geometry.
- A demo app with one self-contained sample per widget, including a CCTV video wall.

## [1.x] — 2010-2011

Original release on Google Code: ThresholdEditText, DockPanel, JoystickView,
DualJoystickView, Drag & Drop, TilesLayoutView, SortableListView.
