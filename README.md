# Mobile Anarchy Widgets

Open source widgets for Android — originally published on Google Code in 2010, rebuilt for
modern Android in 2026.

> **The original 1.x project is archived at
> [code.google.com/archive/p/mobile-anarchy-widgets](https://code.google.com/archive/p/mobile-anarchy-widgets/)**
> and remains the reference for anything pre-2.0. See
> [migrating from 1.x](docs/migrating-from-1.x.md).

<p align="center">
  <img src="docs/images/cockpit.png" alt="A rover cockpit screen combining a joystick, d-pad, throttle slider, camera tiles and a dock panel" width="320">
</p>

<p align="center"><em>Five widgets, one screen, no framework between them — the
<a href="demo/src/main/kotlin/com/mobileanarchy/widgets/demo/CockpitDemoActivity.kt">cockpit demo</a>.</em></p>

Six widgets, each shipped as its own artifact so you only take what you use:

| Widget | What it gives you | Why it still exists |
|---|---|---|
| [**JoystickView**](docs/joystick.md) | An on-screen joystick, single or twin-stick | Android still has no joystick control |
| [**TilesLayout**](docs/tiles-layout.md) | A tiling layout that animates between presets | Built for video walls and CCTV dashboards |
| [**DpadView**](docs/dpad.md) | A directional pad, 4-way or 8-way | Discrete input the framework never shipped |
| [**ThrottleSlider**](docs/throttle-slider.md) | A bipolar throttle axis with detents | `SeekBar` can't do vertical, bipolar, or spring-return |
| [**DockPanel**](docs/dock-panel.md) | A retractable panel on any of the four edges | `DrawerLayout` is left/right and modal; `BottomSheet` is bottom only |
| [**ThresholdEditText**](docs/threshold-edittext.md) | An EditText that debounces input | Search-as-you-type without the network storm |

All Kotlin, all plain `View`s — usable from Kotlin or Java, in XML or in code. No Compose
requirement, no dependency injection, no opinions about your architecture.

---

## Install

Artifacts are published under `com.mobileanarchy.widgets`. Use the BOM to keep versions
aligned, then depend only on the widgets you want:

```kotlin
dependencies {
    implementation(platform("com.mobileanarchy.widgets:bom:2.1.1"))

    implementation("com.mobileanarchy.widgets:joystick")
    implementation("com.mobileanarchy.widgets:tiles-layout")
    implementation("com.mobileanarchy.widgets:dpad")
    implementation("com.mobileanarchy.widgets:throttle-slider")
    implementation("com.mobileanarchy.widgets:dockpanel")
    implementation("com.mobileanarchy.widgets:threshold-edittext")
}
```

Or pin a single widget directly, without the BOM:

```kotlin
implementation("com.mobileanarchy.widgets:joystick:2.1.1")
```

**Requirements:** minSdk 21, compileSdk 36, Java 17. AndroidX only.

> **Note:** the artifacts are not on Maven Central yet. Until they are, either publish to
> your local Maven repository with `./gradlew publishToMavenLocal`, or consume the modules
> directly with `implementation(project(":joystick"))`.

## The widgets

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/images/joystick.png" alt="JoystickView" width="220"><br><b><a href="docs/joystick.md">JoystickView</a></b><br><sub>Analog, circular or box constraint,<br>cartesian or differential drive</sub></td>
    <td align="center" width="33%"><img src="docs/images/video-wall.png" alt="TilesLayout" width="220"><br><b><a href="docs/tiles-layout.md">TilesLayout</a></b><br><sub>Animated layout presets,<br>tap a tile to maximise</sub></td>
    <td align="center" width="33%"><img src="docs/images/dpad.png" alt="DpadView" width="220"><br><b><a href="docs/dpad.md">DpadView</a></b><br><sub>Discrete 4- or 8-way input,<br>with auto-repeat</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/throttle.png" alt="ThrottleSlider" width="220"><br><b><a href="docs/throttle-slider.md">ThrottleSlider</a></b><br><sub>Bipolar axis, detents,<br>spring return to zero</sub></td>
    <td align="center"><img src="docs/images/dock-panel.png" alt="DockPanel" width="220"><br><b><a href="docs/dock-panel.md">DockPanel</a></b><br><sub>Non-modal panel on any edge,<br>drag the handle to open</sub></td>
    <td align="center"><img src="docs/images/threshold.png" alt="ThresholdEditText" width="220"><br><b><a href="docs/threshold-edittext.md">ThresholdEditText</a></b><br><sub>One callback per pause,<br>not one per keystroke</sub></td>
  </tr>
</table>

## Light and dark, without configuration

Widgets take their default colours from the host theme: the inert parts (a joystick base, a
d-pad body, a slider track) derive a neutral from the theme's text colour, and the moving
parts take `colorPrimary`. Drop one into an app and it looks like it belongs there, in
either mode, before you set a single attribute.

<p align="center">
  <img src="docs/images/joystick.png" alt="JoystickView in a light theme" width="260">
  &nbsp;&nbsp;
  <img src="docs/images/joystick-dark.png" alt="The same screen in a dark theme" width="260">
</p>

Every colour is still overridable — see each widget's attribute table.

## Try it

The `demo` module is a working app with one screen per widget, built on Material 3:

```bash
./gradlew :demo:installDebug
```

Each sample is a **single self-contained Activity** with no shared base class, written to be
read and copied rather than to show off. Two worth starting with:

- [`CockpitDemoActivity`](demo/src/main/kotlin/com/mobileanarchy/widgets/demo/CockpitDemoActivity.kt)
  — five widgets composed into one screen, in about a hundred lines.
- [`VideoWallDemoActivity`](demo/src/main/kotlin/com/mobileanarchy/widgets/demo/VideoWallDemoActivity.kt)
  — sixteen cameras, animated layout presets, tap to maximise, in about seventy.

## Documentation

- [Getting started](docs/getting-started.md) — install, first widget, Java and Compose interop
- [JoystickView](docs/joystick.md) — including twin-stick and differential drive
- [TilesLayout](docs/tiles-layout.md) — presets, video walls, custom arrangements
- [DpadView](docs/dpad.md) — four/eight-way, auto-repeat, hardware controllers
- [ThrottleSlider](docs/throttle-slider.md) — bipolar axes, detents, spring return
- [DockPanel](docs/dock-panel.md) — edges, drag-to-toggle, RTL, styling the handle
- [ThresholdEditText](docs/threshold-edittext.md) — debounced search input
- [Migrating from 1.x](docs/migrating-from-1.x.md) — what changed and why
- [Contributing](CONTRIBUTING.md)

## What happened to the other widgets?

The 1.x release had six modules. Two were retired in 2.0 because the platform genuinely
replaced them — keeping them would have meant shipping code whose own documentation told you
not to use it:

| Retired | Use instead |
|---|---|
| **Drag & Drop** | [`View.startDragAndDrop()`](https://developer.android.com/develop/ui/views/touch-and-input/drag-drop), in the framework since API 24. The 1.x version was a process-wide singleton holding an Activity context — an Activity leak by construction. |
| **SortableListView** | [`ItemTouchHelper`](https://developer.android.com/reference/androidx/recyclerview/widget/ItemTouchHelper) on `RecyclerView`. The 1.x version was AOSP's `TouchInterceptor` copied out of the Music app, and it carried Apache-2.0 code into the project without attribution. |

**TilesLayout** was very nearly retired alongside them — the 1.x source shipped a comment
admitting its animation was broken. It was kept, and rewritten, because animated layout
presets over a live camera grid is still a real problem with no framework answer. See the
[TilesLayout docs](docs/tiles-layout.md#what-was-broken-in-1x) for the full story.

## Project layout

```
core/                 shared internals, pulled in transitively
joystick/             JoystickView, DualJoystickView
dpad/                 DpadView
throttle-slider/      ThrottleSlider
dockpanel/            DockPanel
tiles-layout/         TilesLayout, TilesLayoutPreset
threshold-edittext/   ThresholdEditText
bom/                  version alignment
demo/                 the showcase app
build-logic/          Gradle convention plugins
```

## Building

```bash
./gradlew build                 # everything, including lint and unit tests
./gradlew test                  # unit tests only
./gradlew publishToMavenLocal   # install artifacts locally
```

The build pins itself to a **JDK 23 toolchain** (see `gradle/gradle-daemon-jvm.properties`)
and will download one if you do not have it. This is not fussiness: both Robolectric's
bytecode instrumenter and Dokka's embedded compiler fail outright on a JDK 25 runtime.
Bytecode is still emitted for Java 17, so consumers are unaffected.

## History

This library began in 2010 as
[code.google.com/p/mobile-anarchy-widgets](https://code.google.com/archive/p/mobile-anarchy-widgets/),
filling gaps in an Android framework that didn't yet have `DrawerLayout`, `ConstraintLayout`,
`RecyclerView`, or drag-and-drop. It outlived Google Code, picked up 52 stars and a handful
of community mirrors, and shipped in production apps — including a CCTV dashboard that drove
the design of `TilesLayout`.

Version 2.x is a full Kotlin rewrite. The API is recognisably the same; almost none of the
implementation is.

## Licence

MIT. See [LICENSE](LICENSE).

The 1.x release was BSD licensed; 2.0 onwards is released under MIT by the same copyright
holder.
