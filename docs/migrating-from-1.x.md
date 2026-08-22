# Migrating from 1.x

The original library is archived at
[code.google.com/archive/p/mobile-anarchy-widgets](https://code.google.com/archive/p/mobile-anarchy-widgets/).
That page, and the community mirrors on GitHub, remain the reference for 1.x — nothing here
is deleted, and 1.x keeps working exactly as well (or as badly) as it always has.

2.0 is a rewrite, so this is a port rather than a version bump. It is not a large one: most
widgets are a package rename, an attribute rename, and one API change.

## Dependencies

**Before** — one library containing everything, usually vendored as source or a JAR:

```
com.MobileAnarchy.Android.Widgets.*
```

**After** — one artifact per widget:

```kotlin
implementation(platform("com.mobileanarchy.widgets:bom:2.2.0"))
implementation("com.mobileanarchy.widgets:joystick")
implementation("com.mobileanarchy.widgets:tiles-layout")
implementation("com.mobileanarchy.widgets:dpad")
implementation("com.mobileanarchy.widgets:throttle-slider")
implementation("com.mobileanarchy.widgets:dockpanel")
implementation("com.mobileanarchy.widgets:threshold-edittext")
```

## Package names

| 1.x | 2.0 |
|---|---|
| `com.MobileAnarchy.Android.Widgets.Joystick` | `com.mobileanarchy.widgets.joystick` |
| `com.MobileAnarchy.Android.Widgets.DockPanel` | `com.mobileanarchy.widgets.dockpanel` |
| `com.MobileAnarchy.Android.Widgets.TilesLayout` | `com.mobileanarchy.widgets.tileslayout` |
| `com.MobileAnarchy.Android.Widgets.ThresholdEditText` | `com.mobileanarchy.widgets.edittext` |

A find-and-replace of `com.MobileAnarchy.Android.Widgets` → `com.mobileanarchy.widgets`,
followed by fixing the four leaf segments, covers your imports and your layout XML.

## XML attributes

**All attribute names changed**, and — this is the important part — **1.x attributes never
worked**. Each widget declared a `<declare-styleable>` and then ignored it, reading
attributes against a hand-written namespace string instead. If your 1.x layouts set these,
they were being silently discarded and the widget was running on defaults.

So: your XML looked configured, but wasn't. Expect 2.0 to *change behaviour* the first time
you run it, because your settings now actually apply.

| 1.x | 2.0 |
|---|---|
| `threshold` | `threshold_delay` |
| `disableThresholdOnEmptyInput` | `threshold_fireImmediatelyWhenEmpty` |
| `dockPosition` | `dock_position` |
| `isOpen` | `dock_open` |
| `animationDuration` | `dock_animationDuration` |
| `contentLayoutId` | *(removed — use child views)* |
| `handleButtonDrawableResourceId` | `dock_handleDrawable` |

Also remove the old custom namespace declaration:

```xml
<!-- delete this -->
xmlns:widgets="http://com.MobileAnarchy.Android.Widgets"

<!-- use the standard one -->
xmlns:app="http://schemas.android.com/apk/res-auto"
```

## JoystickView

```diff
- joystick.setOnJostickMovedListener(new JoystickMovedListener() {
-     public void OnMoved(int pan, int tilt) { … }
-     public void OnReleased() { … }
-     public void OnReturnedToCenter() { … }
- });
+ joystick.listener = object : JoystickView.JoystickListener {
+     override fun onMoved(x: Int, y: Int) { … }
+     override fun onReleased() { … }
+     override fun onReturnedToCenter() { … }
+ }
```

- The typo in `setOnJostickMovedListener` is fixed, and the two listener interfaces are
  merged into one with default methods — override only what you need.
- Int constants became enums: `JoystickView.CONSTRAIN_CIRCLE` →
  `JoystickView.MovementConstraint.CIRCLE`; `COORDINATE_DIFFERENTIAL` →
  `CoordinateSystem.DIFFERENTIAL`.
- `setYAxisInverted` → `invertYAxis`; `setAutoReturnToCenter` → `autoRecenter`.
- **`JoystickClickedListener` is gone.** It was driven by touch *pressure*, which modern
  capacitive screens report as a constant, so it effectively never fired. Real tap detection
  now arrives through `JoystickListener.onClicked()`.
- `setTouchOffset()` is gone — `DualJoystickView` no longer needs it.
- New: `normalizedX`, `normalizedY`, `angleDegrees`, `distance`.

## DockPanel

The content is now child views rather than a layout id:

```diff
- <com.MobileAnarchy.Android.Widgets.DockPanel.DockPanel
-     widgets:contentLayoutId="@layout/my_panel"
-     widgets:dockPosition="left" />
+ <com.mobileanarchy.widgets.dockpanel.DockPanel
+     app:dock_position="left">
+
+     <include layout="@layout/my_panel" />
+
+ </com.mobileanarchy.widgets.dockpanel.DockPanel>
```

`getIsRunning()` is gone; use `onStateChangeListener` to learn when a transition finishes.

## TilesLayout

Tile geometry moved from 0-100 percentages to 0f-1f fractions:

```diff
- new TilePosition(0, 0, 50, 50)
+ TileRect(0f, 0f, 0.5f, 0.5f)
```

Most 1.x presets can be dropped entirely in favour of the built-ins:

```kotlin
TilesLayoutPreset.GRID_2X2
TilesLayoutPreset.grid(columns = 3, rows = 3)
TilesLayoutPreset.SPOTLIGHT_1_PLUS_5
```

`addContent(view)` is now plain `addView(view)`. Children beyond the preset's tile count are
hidden rather than dropped, so add every source once and let the preset decide what shows.

And the animation works — see
[what was broken in 1.x](tiles-layout.md#what-was-broken-in-1x).

## ThresholdEditText

```diff
- field.setOnThresholdTextChanged(new ThresholdTextChanged() {
-     public void onThersholdTextChanged(Editable text) { … }
- });
+ field.doOnThresholdTextChanged { text -> … }
```

`setThreshold(int)` → the `threshold` property (a `Long`).

## Widgets that are gone

### Drag & Drop

Replaced by the framework's own drag-and-drop, available since API 24:

```kotlin
view.setOnLongClickListener {
    it.startDragAndDrop(ClipData.newPlainText("", ""), View.DragShadowBuilder(it), null, 0)
    true
}

target.setOnDragListener { v, event ->
    when (event.action) {
        DragEvent.ACTION_DROP -> { /* handle */ true }
        else -> true
    }
}
```

This handles cross-window drags, drag shadows and permissions, none of which the 1.x version
did. The 1.x implementation was also a process-wide singleton holding a `DragSurface` and
therefore an Activity context — an Activity leak by construction.

For reordering lists, use `ItemTouchHelper` instead of either.

### SortableListView

Replaced by `ItemTouchHelper` on `RecyclerView`:

```kotlin
ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(UP or DOWN, 0) {
    override fun onMove(rv: RecyclerView, vh: ViewHolder, target: ViewHolder): Boolean {
        adapter.moveItem(vh.bindingAdapterPosition, target.bindingAdapterPosition)
        return true
    }
    override fun onSwiped(vh: ViewHolder, direction: Int) = Unit
}).attachToRecyclerView(recyclerView)
```

The 1.x `TouchInterceptor` was AOSP Music-app code redistributed without its Apache-2.0
header. See [LICENSE](../LICENSE).

## Licence

1.x was BSD. 2.0 is MIT, released by the same copyright holder. Both are permissive; MIT
drops BSD's no-endorsement clause. Update any attribution notices you ship.

## If you would rather not migrate

That is a legitimate choice. 1.x is unchanged and still on the
[Google Code archive](https://code.google.com/archive/p/mobile-anarchy-widgets/). The bugs
described throughout these docs are the same bugs it has always had, so if your app works
today it will keep working. Port when you want the fixes.
