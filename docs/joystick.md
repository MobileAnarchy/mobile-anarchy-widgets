# JoystickView

An on-screen joystick. The handle follows the user's finger inside a circular or square
boundary and springs back to centre when released.

```kotlin
implementation("com.mobileanarchy.widgets:joystick:2.1.1")
```

<p align="center">
  <img src="images/joystick.png" alt="JoystickView with a live coordinate readout" width="300">
</p>

## Quick start

```xml
<com.mobileanarchy.widgets.joystick.JoystickView
    android:id="@+id/joystick"
    android:layout_width="240dp"
    android:layout_height="240dp"
    app:joystick_baseColor="@color/slate"
    app:joystick_handleColor="@color/orange"
    app:joystick_movementRange="100" />
```

```kotlin
binding.joystick.doOnMoved { x, y ->
    // x and y run from -100 to 100, matching joystick_movementRange
    rover.drive(x, y)
}
```

## Reading the stick

Movement arrives through the listener, but the stick's state is also readable at any moment
— useful if you drive a render loop rather than react to callbacks:

| Property | Type | Meaning |
|---|---|---|
| `normalizedX` | `Float` | Horizontal deflection, `-1f` (left) to `1f` (right) |
| `normalizedY` | `Float` | Vertical deflection, `-1f` to `1f`. Positive is **up** by default |
| `angleDegrees` | `Float` | Direction: 0 right, 90 up, 180 left, 270 down |
| `distance` | `Float` | How far the stick is pushed, `0f` centred to `1f` fully deflected |
| `isEngaged` | `Boolean` | True while a finger is on the stick |

```kotlin
// Polling style, e.g. from a game loop
val thrust = joystick.distance
val heading = joystick.angleDegrees
```

## The listener

```kotlin
joystick.listener = object : JoystickView.JoystickListener {
    override fun onMoved(x: Int, y: Int) { }
    override fun onReleased() { }          // finger lifted
    override fun onReturnedToCenter() { }  // spring-back finished
    override fun onClicked() { }           // tapped without dragging
}
```

Every method has a default, so override only what you need. For the common case there is a
one-liner:

```kotlin
joystick.doOnMoved { x, y -> … }
```

### `onMoved` values

`x` and `y` are scaled by `movementRange` (default `10f`). Set it to whatever your
consumer wants — `100` for a percentage, `255` for a PWM byte, `1` for a unit vector.

`onReleased` fires immediately on lift; `onReturnedToCenter` fires when the spring-back
animation finishes. If you are stopping motors, use `onReleased` — do not wait for the
animation.

> A return to dead centre is always reported, even when it is smaller than
> `moveResolution`. "Stick released, stop the motors" must never be swallowed by a
> threshold.

## Attributes

| Attribute | Format | Default | Description |
|---|---|---|---|
| `joystick_baseColor` | color | grey | Fill colour of the base |
| `joystick_handleColor` | color | dark grey | Fill colour of the handle |
| `joystick_borderColor` | color | transparent | Ring around the base |
| `joystick_borderWidth` | dimension | `0dp` | Ring thickness; 0 hides it |
| `joystick_baseDrawable` | reference | none | Drawable painted as the base, replacing `baseColor` |
| `joystick_handleDrawable` | reference | none | Drawable painted as the handle, replacing `handleColor` |
| `joystick_handleRadiusRatio` | float | `0.25` | Handle size as a fraction of the base. Clamped to `0.05`–`0.9` |
| `joystick_movementConstraint` | `box` \| `circle` | `circle` | Shape the handle is confined to |
| `joystick_coordinateSystem` | `cartesian` \| `differential` | `cartesian` | How position is translated before `onMoved` |
| `joystick_movementRange` | float | `10` | Value reported at full deflection |
| `joystick_moveResolution` | dimension | `1px` | Minimum travel between two `onMoved` calls |
| `joystick_invertYAxis` | boolean | `true` | `true` reports pushing up as positive Y |
| `joystick_autoRecenter` | boolean | `true` | Whether the handle springs back on release |
| `joystick_hapticFeedback` | boolean | `true` | Haptic tick on tap |

Every attribute has a matching Kotlin property.

## Constraint modes

`circle` keeps the handle inside the round base, so a full diagonal push gives about
`0.707` on each axis — the two axes share one budget, like a real gimbal.

`box` lets each axis reach `1f` independently, so a corner push is full deflection on both.
Choose `box` for anything that treats the axes as separate controls.

## Differential drive

`coordinateSystem="differential"` mixes the two axes into left-track and right-track speeds
for a tank-steered vehicle, so a single stick drives both motors:

```kotlin
joystick.coordinateSystem = JoystickView.CoordinateSystem.DIFFERENTIAL
joystick.doOnMoved { left, right ->
    robot.setMotors(left, right)   // note: not x and y
}
```

Push forward and both tracks run forward; push sideways and they counter-rotate.

## Driving it from code

`actuate()` moves the handle the same way a touch would, and `release()` ends the "press" —
useful for demos, tutorials, replaying a recorded input, or exercising a control loop from a
test, all without a real finger on the glass:

```kotlin
joystick.actuate(1f, 0f)   // full right, same convention as normalizedX/normalizedY
joystick.release()         // as if the finger lifted — springs back if autoRecenter is set
```

`actuate(x, y, notifyListener = true)` takes the same normalized values you would read back
from `normalizedX` / `normalizedY` (including the `invertYAxis` sign convention), clamps
them, and applies `movementConstraint` exactly as a touch position would. `notifyListener`
defaults to `true`, firing `onMoved` with the new position; pass `false` to move the handle
without notifying anyone, e.g. to seed a starting position.

`release(notifyListener = true)` mirrors what happens when a finger lifts: it fires
`onReleased`, then springs back to centre if `autoRecenter` is set, calling
`onReturnedToCenter` once it settles. Pass `false` to do the same recentring silently.

**Real touch always wins.** Both calls are ignored while a real finger is on the stick
(`isEngaged`), so code can never fight the user for it. The reverse also holds: touching the
stick while it sits in a programmatically set position takes over immediately, exactly as if
the touch had started from there.

## Custom artwork

Colours cover most cases, but you can supply drawables instead:

```xml
app:joystick_baseDrawable="@drawable/stick_base"
app:joystick_handleDrawable="@drawable/stick_knob"
```

Both are drawn centred and scaled to the base and handle radii. *(The 1.x README said the
joystick "does not expose a customization interface yet". This is it.)*

## Twin sticks

`DualJoystickView` places two joysticks side by side and lets both work at once:

```xml
<com.mobileanarchy.widgets.joystick.DualJoystickView
    android:id="@+id/sticks"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    app:dualJoystick_spacing="48dp"
    app:joystick_handleColor="@color/orange" />
```

```kotlin
binding.sticks.leftJoystick.doOnMoved  { _, throttle -> drone.throttle(throttle) }
binding.sticks.rightJoystick.doOnMoved { yaw, pitch  -> drone.attitude(yaw, pitch) }
```

Any `joystick_*` attribute set on the `DualJoystickView` tag applies to **both** sticks, so
one declaration styles the pair. `leftJoystick` and `rightJoystick` are ordinary
`JoystickView`s — everything above applies to each.

| Attribute | Format | Default | Description |
|---|---|---|---|
| `dualJoystick_spacing` | dimension | `32dp` | Gap between the sticks |
| `dualJoystick_independentAxes` | boolean | `true` | Whether both sticks may be driven simultaneously |

Simultaneous control works through Android's own pointer splitting, so the sticks behave
correctly wherever the widget sits in your layout. 1.x forwarded events from the parent and
asked each stick to subtract a manually configured touch offset, which broke as soon as the
layout moved.

## Sizing

The joystick is always square: it takes the smaller of its two resolved dimensions. With
`wrap_content` it measures 200dp.

## Notes

- Touches outside the circular base are **not** consumed, so they fall through to whatever
  is behind the stick.
- Handle position survives configuration changes when `autoRecenter` is off.
- Taps are detected with touch slop and tap timeout. 1.x used touch *pressure*, which most
  capacitive screens report as a constant — the click callback effectively never fired.
