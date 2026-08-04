# Mobile Anarchy Widgets

Open source widgets for Android — originally published on Google Code in 2010, rebuilt for
modern Android in 2026.

> **The original 1.x project is archived at
> [code.google.com/archive/p/mobile-anarchy-widgets](https://code.google.com/archive/p/mobile-anarchy-widgets/)**
> and remains the reference for anything pre-2.0. See
> [migrating from 1.x](docs/migrating-from-1.x.md).

Four widgets, each shipped as its own artifact so you only take what you use:

| Widget | What it gives you | Why it still exists |
|---|---|---|
| [**JoystickView**](docs/joystick.md) | An on-screen joystick, single or twin-stick | Android still has no joystick control |
| [**TilesLayout**](docs/tiles-layout.md) | A tiling layout that animates between presets | Built for video walls and CCTV dashboards |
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
    implementation(platform("com.mobileanarchy.widgets:bom:2.0.0"))

    implementation("com.mobileanarchy.widgets:joystick")
    implementation("com.mobileanarchy.widgets:tiles-layout")
    implementation("com.mobileanarchy.widgets:dockpanel")
    implementation("com.mobileanarchy.widgets:threshold-edittext")
}
```

Or pin a single widget directly, without the BOM:

```kotlin
implementation("com.mobileanarchy.widgets:joystick:2.0.0")
```

**Requirements:** minSdk 21, compileSdk 36, Java 17. AndroidX only.

> **Note:** the artifacts are not on Maven Central yet. Until they are, either publish to
> your local Maven repository with `./gradlew publishToMavenLocal`, or consume the modules
> directly with `implementation(project(":joystick"))`.

## Try it

The `demo` module is a working app with one screen per widget:

```bash
./gradlew :demo:installDebug
```

Each sample is a **single self-contained Activity** with no shared base class, written to be
read and copied rather than to show off. Start with
[`VideoWallDemoActivity`](demo/src/main/kotlin/com/mobileanarchy/widgets/demo/VideoWallDemoActivity.kt)
— sixteen cameras, animated layout presets, tap to maximise, in about seventy lines.

## Documentation

- [Getting started](docs/getting-started.md) — install, first widget, Java interop
- [JoystickView](docs/joystick.md) — including twin-stick and differential drive
- [TilesLayout](docs/tiles-layout.md) — presets, video walls, custom arrangements
- [DockPanel](docs/dock-panel.md) — edges, drag-to-toggle, styling the handle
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

Unit tests run on JDK 23 rather than the build JDK — Robolectric's bytecode instrumenter
cannot read JDK 25 class files. This is configured in `build-logic` and needs nothing
from you.

## History

This library began in 2010 as
[code.google.com/p/mobile-anarchy-widgets](https://code.google.com/archive/p/mobile-anarchy-widgets/),
filling gaps in an Android framework that didn't yet have `DrawerLayout`, `ConstraintLayout`,
`RecyclerView`, or drag-and-drop. It outlived Google Code, picked up 52 stars and a handful
of community mirrors, and shipped in production apps — including a CCTV dashboard that drove
the design of `TilesLayout`.

Version 2.0 is a full Kotlin rewrite. The API is recognisably the same; almost none of the
implementation is.

## Licence

MIT. See [LICENSE](LICENSE).

The 1.x release was BSD licensed; 2.0 is released under MIT by the same copyright holder.
