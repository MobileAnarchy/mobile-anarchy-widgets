# DockPanel

A non-modal panel that docks to any one of the four screen edges and retracts behind a
handle.

```kotlin
implementation("com.mobileanarchy.widgets:dockpanel:2.2.0")
```

<p align="center">
  <img src="images/dock-panel.png" alt="DockPanel retracted to the trailing edge over a live list" width="300">
</p>

## Why not DrawerLayout or BottomSheet?

| | Edges | Modal? |
|---|---|---|
| `DrawerLayout` | left, right | Yes — dims and blocks the content behind it |
| `BottomSheetBehavior` | bottom | Usually |
| **`DockPanel`** | all four | **No** — content behind stays fully interactive |

Reach for `DockPanel` when the panel is a persistent tool palette, filter strip, camera
control or inspector that sits *alongside* your content rather than on top of it. Reach for
`DrawerLayout` when you want app-level navigation.

## Quick start

Put your content directly inside the tag:

```xml
<com.mobileanarchy.widgets.dockpanel.DockPanel
    android:id="@+id/panel"
    android:layout_width="wrap_content"
    android:layout_height="match_parent"
    app:dock_position="start"
    app:dock_open="true">

    <LinearLayout
        android:layout_width="240dp"
        android:layout_height="match_parent"
        android:orientation="vertical">

        <!-- your panel content -->

    </LinearLayout>

</com.mobileanarchy.widgets.dockpanel.DockPanel>
```

The handle is created for you and placed on the inner edge, so it stays on screen when the
content retracts.

```kotlin
panel.open()
panel.close()
panel.toggle()

panel.onStateChangeListener = object : DockPanel.OnStateChangeListener {
    override fun onStateChanged(panel: DockPanel, open: Boolean) { }
}
```

All three accept an `animate` argument: `panel.close(animate = false)`.

## Placing the panel

`dock_position` tells the panel which way to slide and where to put its handle. It does
**not** position the panel in its parent — that is ordinary layout work:

```xml
<FrameLayout …>

    <!-- your screen content -->

    <com.mobileanarchy.widgets.dockpanel.DockPanel
        android:layout_width="wrap_content"
        android:layout_height="match_parent"
        android:layout_gravity="start"
        app:dock_position="start">
        …
    </com.mobileanarchy.widgets.dockpanel.DockPanel>

</FrameLayout>
```

For a left or right panel use `layout_width="wrap_content"` and
`layout_height="match_parent"`; for top or bottom, the reverse.
`DockPanelDemoActivity` shows this being changed at runtime.

## Right-to-left layouts

`start` and `end` mirror with the layout direction: in an Arabic or Hebrew locale a `start`
panel docks on the right, and its handle chevron points the correct way. Prefer them.

`left` and `right` are absolute and never mirror. They exist for the cases where the edge is
tied to something physical rather than to reading order — a control panel that matches a
hardware layout, say.

```kotlin
panel.position = DockPanel.DockPosition.START  // mirrors
panel.position = DockPanel.DockPosition.LEFT   // always the left edge
```

Note that `dock_position` tells the panel which way to retract; you still position the panel
in its parent yourself, and `Gravity.START`/`END` mirror to match.

## Drag to toggle

Dragging the handle moves the panel with your finger and settles on release, using velocity
so a flick beats where the finger stopped. Set `dock_swipeToToggle="false"` for tap-only.

Only drags that begin **on the handle** move the panel — drags starting in the content
belong to the content, so lists and sliders inside the panel still work.

## Attributes

| Attribute | Format | Default | Description |
|---|---|---|---|
| `dock_position` | `start` \| `top` \| `end` \| `bottom` \| `left` \| `right` | `start` | Edge the panel docks to |
| `dock_open` | boolean | `true` | Whether it starts open |
| `dock_animationDuration` | integer | `300` | Open/close duration in ms |
| `dock_swipeToToggle` | boolean | `true` | Whether dragging the handle toggles the panel |
| `dock_handleSize` | dimension | `40dp` | Width and height of the square handle |
| `dock_handleDrawable` | reference | chevron | Icon on the handle |
| `dock_handleBackground` | color | transparent | Colour behind the handle icon |

## The handle

The default handle is a chevron that rotates to point the way the panel will move, so it
always reads correctly on all four edges in both states. Its content description updates
between "Expand panel" and "Collapse panel" for screen readers.

The handle is exposed as an `ImageButton`, so you can style it directly:

```kotlin
panel.handle.setImageResource(R.drawable.ic_tune)
panel.handle.setBackgroundResource(R.drawable.handle_pill)
```

Supplying your own `dock_handleDrawable` disables nothing — it is still rotated per edge. If
you want a fixed orientation, set `panel.handle.rotation` after each state change.

## State

Open/closed state is saved and restored across configuration changes.

## What was broken in 1.x

- **Open and close were unreliable.** The panel called `setAnimation()` and then
  `animation.start()`. That is not how the API works — `setAnimation` stores an animation for
  the view to run on its next draw, while `start()` merely sets a flag. `startAnimation()` is
  the method that actually runs one.
- **Animation moved only pixels.** Like `TilesLayout`, the panel used the legacy animation
  API, so during and after the transition the panel's real bounds were unchanged: touch
  targets stayed where the panel used to be.
- **All initialisation errors were swallowed.** `Init` was wrapped in
  `catch (Exception ex) {}` with an empty body, so any setup failure produced a silently
  broken panel.
- **XML attributes did nothing.** Attributes were read against a hand-written namespace
  string rather than through `obtainStyledAttributes`.
- **Content was a layout id**, passed as `app:contentLayoutId`, rather than child views.
- `FILL_PARENT`, used throughout, has been deprecated since API 8.

2.0 animates the content's measured size, so layout, focus and hit testing stay correct at
every frame.
