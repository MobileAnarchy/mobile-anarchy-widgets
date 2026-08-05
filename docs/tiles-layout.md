# TilesLayout

A layout that arranges its children into named presets and animates between them. Built for
video walls: CCTV and NVR dashboards, multi-camera monitoring, streaming multiviews, kiosk
displays.

```kotlin
implementation("com.mobileanarchy.widgets:tiles-layout:2.1.1")
```

<p align="center">
  <img src="images/video-wall.png" alt="TilesLayout showing a 2x2 CCTV camera grid" width="300">
</p>

## Quick start

```xml
<com.mobileanarchy.widgets.tileslayout.TilesLayout
    android:id="@+id/wall"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    app:tiles_preset="grid2x2"
    app:tiles_spacing="6dp" />
```

```kotlin
// Add one child per source, once.
repeat(16) { index ->
    wall.addView(createCameraView(index))
}

wall.setPreset(TilesLayoutPreset.GRID_3X3)  // animates
wall.focusTile(4)                           // camera 5 fills the screen
wall.clearTileFocus()                       // back to the grid
```

## The key idea: add every child once

Children beyond the current preset's tile count are **hidden, not removed**. A sixteen-camera
wall switching to a 2x2 view keeps all sixteen children attached — so a `SurfaceView`,
`PlayerView` or decoder behind each tile keeps running, and switching back is instant with no
reconnect, no black frames, no re-buffering.

This is why `TilesLayout` is a layout rather than an adapter-backed container: recycling is
exactly what you do not want when each child owns a live stream.

## Presets

A preset is a name and a list of `TileRect`s, each expressed as fractions of the layout:

```kotlin
TileRect(x = 0f, y = 0f, width = 0.5f, height = 0.5f)  // top-left quarter
```

Because they are fractions, one preset lays out correctly on a phone, a tablet and a
wall-mounted display.

### Built in

| Preset | Tiles | Shape |
|---|---|---|
| `SINGLE` | 1 | One tile, full bleed |
| `SIDE_BY_SIDE` | 2 | Two columns |
| `GRID_2X2` | 4 | The standard quad view |
| `SPOTLIGHT_1_PLUS_5` | 6 | One large tile plus five thumbnails |
| `GRID_3X3` | 9 | |
| `GRID_4X4` | 16 | |

`TilesLayoutPreset.BUILT_IN` holds all six, ordered from fewest tiles to most —
convenient for a preset picker. `cycleBuiltInPreset()` steps through them.

### Building your own

```kotlin
TilesLayoutPreset.grid(columns = 5, rows = 3)          // 15 equal tiles
TilesLayoutPreset.spotlight(divisions = 4)             // 1 large + 12 thumbnails
TilesLayoutPreset.spotlight(divisions = 4, spotlightSpan = 3)  // 1 very large + 7
```

Or specify the geometry directly, which is how you get asymmetric layouts:

```kotlin
val control = TilesLayoutPreset(
    name = "control room",
    tiles = listOf(
        TileRect(0f,    0f,   0.75f, 1f),      // main feed, three-quarters width
        TileRect(0.75f, 0f,   0.25f, 0.333f),
        TileRect(0.75f, 0.33f, 0.25f, 0.333f),
        TileRect(0.75f, 0.66f, 0.25f, 0.333f),
    ),
)
wall.setPreset(control)
```

Tiles do not have to tile the area perfectly — overlapping or partial layouts are legal, if
occasionally useful.

## Tap to maximise

```kotlin
wall.onTileClickListener = TilesLayout.OnTileClickListener { index, _ ->
    if (wall.focusedTileIndex == index) wall.clearTileFocus() else wall.focusTile(index)
}
```

`focusTile(index)` expands one child to fill the layout and hides the rest; the underlying
preset is remembered, and `clearTileFocus()` returns to it. `focusedTileIndex` is `-1` when
no tile is focused.

## API

| Member | Description |
|---|---|
| `setPreset(preset, animate = animateChanges)` | Apply an arrangement; clears any focus |
| `focusTile(index, animate = …)` | Expand one child to fill the layout |
| `clearTileFocus(animate = …)` | Restore the current preset |
| `cycleBuiltInPreset()` | Step to the next built-in preset |
| `preset` | The arrangement currently applied |
| `focusedTileIndex` | Focused child index, or `-1` |
| `visibleTileCount` | How many children are showing right now |
| `tileSpacing` | Gap between tiles, in pixels |
| `animationDuration` | Transition duration in ms |
| `animateChanges` | Whether changes animate by default |
| `tileBackground` | Background applied to tiles that set none |
| `onTileClickListener` | Tap callback |

## Attributes

| Attribute | Format | Default | Description |
|---|---|---|---|
| `tiles_preset` | enum | `grid2x2` | Starting preset: `single`, `sideBySide`, `grid2x2`, `spotlight`, `grid3x3`, `grid4x4` |
| `tiles_spacing` | dimension | `4dp` | Gap between adjacent tiles |
| `tiles_animationDuration` | integer | `300` | Transition duration in ms |
| `tiles_animateChanges` | boolean | `true` | Whether preset changes animate |
| `tiles_tileBackground` | reference\|color | none | Default tile background |

## State

`TilesLayout` saves and restores the focused tile and, for built-in presets, the current
preset. A **custom** preset cannot be restored automatically — it may be built from data the
view cannot serialise — so re-apply it yourself after a configuration change.

## What was broken in 1.x

The original `TilesLayoutView` shipped with this comment directly above the call that
animated a preset change:

```java
// There is a bug in the animation-set, so we'll not animate
animateChange(positions);
```

The non-animated path underneath it was commented out, and `processChange()` was left as
dead code. Three things were wrong:

1. **Legacy animation API.** `android.view.animation` moves only where a view is *drawn*,
   never where it *is*. Every animation therefore had to be chased by a manual
   `setLayoutParams` in `onAnimationEnd`, followed by a 1ms dummy animation whose own comment
   explained it was there to "get rid of screen flicker". Touch targets stayed at the old
   position throughout.
2. **Double-driven animations.** Each tile's animation was assigned to the tile *and* added
   to a parent `AnimationSet`, so two drivers fought over the same animation.
3. **A private framework drawable** (`android.R.drawable.edit_text`) as the default tile
   background.

2.0 replaces all of it with one `ChangeBounds` transition over the real layout bounds. Tiles
land exactly where they are laid out, hit testing tracks the animation, and there is no
flicker to mask.
