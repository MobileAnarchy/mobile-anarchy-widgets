# ThrottleSlider

A throttle axis: a chunky slider built for a thumb rather than a mouse pointer.

```kotlin
implementation("com.mobileanarchy.widgets:throttle-slider:2.1.1")
```

<p align="center">
  <img src="images/throttle.png" alt="ThrottleSlider in bipolar mode with a live value readout" width="300">
</p>

## Why not SeekBar?

`SeekBar` is a fine settings control and a poor throttle. Three differences matter:

| | `SeekBar` | `ThrottleSlider` |
|---|---|---|
| Vertical | Only via a rotation hack | Native |
| Bipolar (−1…1) | No — fills from the left edge | Yes, fills outward from centre |
| Return to zero on release | No | Optional, spring-driven |

The last one is the important one. When an operator lifts their thumb off a motor control,
the safe behaviour is "stop", not "hold whatever value you happened to be at".

## Quick start

```xml
<com.mobileanarchy.widgets.throttle.ThrottleSlider
    android:id="@+id/throttle"
    android:layout_width="80dp"
    android:layout_height="240dp"
    app:throttle_bipolar="true"
    app:throttle_returnToZero="true" />
```

```kotlin
binding.throttle.doOnValueChanged { value ->
    rover.setSpeed(value)   // -1f (full reverse) .. 1f (full forward)
}
```

## Unipolar and bipolar

Unipolar (the default) runs `0f`..`1f` and fills from the bottom — a plain throttle, a
volume level, a brightness control.

Bipolar runs `-1f`..`1f`, sits at zero in the middle, and fills **outward from the centre**
in whichever direction the handle moves. That makes forward and reverse visually distinct at
a glance, which matters when you are looking at the rover rather than the screen.

Switching a bipolar slider back to unipolar lifts a negative value to zero rather than
leaving it in a state the widget can no longer represent.

## Detents

`detentCount` places that many evenly spaced positions across the range and snaps the handle
to them, with a haptic tick as each is crossed:

```kotlin
throttle.detentCount = 5   // 0, 0.25, 0.5, 0.75, 1
```

A **bipolar** slider always has a soft notch at centre even with `detentCount = 0`. That is
deliberately different from a full detent: it catches the handle near zero so the operator
can find neutral without looking, but leaves the rest of the range continuous.

## Return to zero

```xml
app:throttle_returnToZero="true"
```

The handle springs back to zero on release, using the same physics-based animation as the
joystick's recentring. Pair it with `bipolar` for a dead-man's-switch style control.

## Orientation

`throttle_orientation` is `vertical` (default) or `horizontal`. Vertical runs bottom to top,
so a higher value is higher on screen.

## API

| Member | Description |
|---|---|
| `value` | Current position. Setting it notifies with `fromUser = false` |
| `bipolar` | `-1`..`1` when true, `0`..`1` when false |
| `detentCount` | Evenly spaced snap positions; 0 for continuous |
| `returnToZeroOnRelease` | Whether the handle springs back |
| `orientation` | `VERTICAL` or `HORIZONTAL` |
| `doOnValueChanged { }` | Kotlin shorthand for the listener |

The full listener distinguishes user input from programmatic changes, which matters when you
write the value back from telemetry and do not want a feedback loop:

```kotlin
throttle.onValueChangedListener =
    ThrottleSlider.OnValueChangedListener { value, fromUser ->
        if (fromUser) rover.setSpeed(value)
    }
```

## Attributes

| Attribute | Format | Default | Description |
|---|---|---|---|
| `throttle_orientation` | `vertical` \| `horizontal` | `vertical` | Which way the axis runs |
| `throttle_bipolar` | boolean | `false` | `-1`..`1` instead of `0`..`1` |
| `throttle_detentCount` | integer | `0` | Snap positions; 0 for continuous |
| `throttle_returnToZero` | boolean | `false` | Spring back to zero on release |
| `throttle_hapticFeedback` | boolean | `true` | Tick when a detent is crossed |
| `throttle_value` | float | `0` | Starting value |
| `throttle_trackColor` | color | theme `colorControlHighlight` | Track behind the handle |
| `throttle_fillColor` | color | theme `colorAccent` | Filled portion of the track |
| `throttle_handleColor` | color | theme `colorControlNormal` | The draggable handle |

## Pairing with a joystick

The classic RC transmitter layout is one stick for direction and one throttle for speed. The
[cockpit demo](../demo/src/main/kotlin/com/mobileanarchy/widgets/demo/CockpitDemoActivity.kt)
builds exactly that:

```kotlin
steering.doOnMoved { x, _ -> rover.steer(x) }
throttle.doOnValueChanged { rover.setSpeed(it) }
```
