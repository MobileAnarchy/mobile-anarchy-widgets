# DpadView

An on-screen directional pad. Discrete input, where
[`JoystickView`](joystick.md) is analog.

```kotlin
implementation("com.mobileanarchy.widgets:dpad:2.1.1")
```

<p align="center">
  <img src="images/dpad.png" alt="DpadView showing an eight-way pad with a live direction readout" width="300">
</p>

## Joystick or d-pad?

| | Reports | Use when |
|---|---|---|
| `JoystickView` | *How far*, in any direction | Proportional control: speed, steering angle, camera pan |
| **`DpadView`** | *Which direction*, from 4 or 8 | Discrete control: menu navigation, tile-based movement, step commands |

A d-pad is not a joystick with fewer values — a thumb resting on an arm should hold that
direction steadily, which is why this widget snaps to sectors and has a dead zone at the
centre rather than reporting a magnitude.

## Quick start

```xml
<com.mobileanarchy.widgets.dpad.DpadView
    android:id="@+id/dpad"
    android:layout_width="200dp"
    android:layout_height="200dp"
    app:dpad_mode="eightWay"
    app:dpad_pressedColor="@color/orange" />
```

```kotlin
binding.dpad.doOnDirectionChanged { direction ->
    when (direction) {
        DpadView.Direction.UP -> player.moveUp()
        DpadView.Direction.NONE -> player.stop()
        else -> player.move(direction.x, direction.y)
    }
}
```

`Direction.NONE` is delivered on release, so a movement loop can start and stop from the
same callback.

## Directions

Each direction carries its own vector, which is usually easier to consume than a `when`:

```kotlin
binding.dpad.doOnDirectionChanged { direction ->
    velocity.x = direction.x * SPEED   // -1, 0 or 1
    velocity.y = direction.y * SPEED   // 1 is up
}
```

| Member | Meaning |
|---|---|
| `Direction.x` | `-1` left, `0` none, `1` right |
| `Direction.y` | `-1` down, `0` none, `1` **up** |
| `Direction.isDiagonal` | True for the four diagonals |

Note that `y` is positive **up**, matching `JoystickView.normalizedY` rather than screen
coordinates. Directions read the way a player thinks, not the way a canvas is addressed.

## Four-way and eight-way

`FOUR_WAY` divides the pad into four 90° quadrants; a diagonal press snaps to whichever
cardinal is nearer, and `isDiagonal` is never true. `EIGHT_WAY` (the default) uses eight 45°
sectors.

Use `FOUR_WAY` when diagonals would be ambiguous or invalid — grid movement, menu
navigation, a pan-tilt head with independent axes.

## Auto-repeat

By default the listener fires once per direction change. Set `dpad_repeatInterval` to get
the auto-repeat behaviour of a held arrow key:

```xml
app:dpad_repeatDelay="400"
app:dpad_repeatInterval="120"
```

The first repeat lands after `repeatDelay`, then every `repeatInterval` until release.
Repeats stop automatically when the view detaches, so they cannot fire into a dead screen.

## Sliding between arms

Dragging from one arm to another without lifting reports the new direction — the behaviour
a physical d-pad has, and what players expect when they roll a thumb around the pad. No
extra configuration.

## Dead zone

`dpad_deadZoneRatio` (default `0.18`) is the fraction of the radius at the centre that
reports `NONE`. It stops a thumb resting dead centre from picking an arbitrary direction as
it wobbles. Set it to `0` for a pad that always commits to something.

## Driving it from code

`actuate()` presses a direction the same way a touch would, and `release()` lets go —
useful for demos, tutorials, replaying a recorded input, or exercising a control loop from a
test, all without a real finger on the glass:

```kotlin
dpad.actuate(DpadView.Direction.UP)   // presses UP, exactly like a real touch
dpad.release()                        // back to Direction.NONE
```

`actuate(direction, notifyListener = true)` behaves exactly like a real press when
`notifyListener` is `true` (the default): `onDirectionChangedListener` fires, a haptic tick
plays if `hapticFeedback` is set, and auto-repeat starts if `repeatInterval` is set. Pass
`false` to change the pressed direction silently — no listener call, haptic, or repeat.
`release(notifyListener)` is shorthand for `actuate(Direction.NONE, notifyListener)`.

**Real touch always wins.** Both calls are ignored while a real finger is on the pad, so
code can never fight the user for it. The reverse also holds: touching the pad while it sits
in a programmatically pressed direction takes over immediately, exactly as any other touch
would.

Unlike a real press, a programmatically pressed direction does not need to survive a
configuration change any more than a real press would — Android drops the touch on rotation
too, so `direction` resets to `NONE` either way.

## Hardware controllers

`DpadView` also handles `KEYCODE_DPAD_*`, so a physical gamepad or arrow keys drive the same
listener as the on-screen pad. Give the view focus and it works with no extra code — useful
when the same app runs on a phone and on Android TV.

## Attributes

| Attribute | Format | Default | Description |
|---|---|---|---|
| `dpad_mode` | `fourWay` \| `eightWay` | `eightWay` | How many directions are reported |
| `dpad_padColor` | color | theme `colorControlNormal` | Colour of the pad body |
| `dpad_pressedColor` | color | theme `colorAccent` | Colour of the held arm |
| `dpad_hapticFeedback` | boolean | `true` | Haptic tick on press |
| `dpad_repeatInterval` | integer | `0` | Milliseconds between repeats; 0 disables |
| `dpad_repeatDelay` | integer | `400` | Milliseconds before the first repeat |
| `dpad_deadZoneRatio` | float | `0.18` | Centre dead zone, as a fraction of the radius |

Every attribute has a matching Kotlin property.

## Sizing

The pad is always square: it takes the smaller of its two resolved dimensions. With
`wrap_content` it measures 160dp.
