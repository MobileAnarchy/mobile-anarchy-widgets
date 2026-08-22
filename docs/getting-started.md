# Getting started

## Requirements

| | |
|---|---|
| Minimum SDK | 21 (Android 5.0) |
| Compile SDK | 36 |
| Java | 17 |
| Language | Kotlin, fully usable from Java |
| Dependencies | AndroidX only — `core-ktx`, `appcompat`, and one small AndroidX library per widget |

There is no Compose requirement and no Compose dependency. These are plain `View`s, so they
drop into an existing XML layout, and they work inside `AndroidView { }` if your app is
Compose-first.

## Adding the dependency

Use the BOM so every widget stays on the same version:

```kotlin
dependencies {
    implementation(platform("com.mobileanarchy.widgets:bom:2.2.0"))

    implementation("com.mobileanarchy.widgets:joystick")
    implementation("com.mobileanarchy.widgets:tiles-layout")
    implementation("com.mobileanarchy.widgets:dpad")
    implementation("com.mobileanarchy.widgets:throttle-slider")
implementation("com.mobileanarchy.widgets:dpad")
implementation("com.mobileanarchy.widgets:throttle-slider")
    implementation("com.mobileanarchy.widgets:dockpanel")
    implementation("com.mobileanarchy.widgets:threshold-edittext")
}
```

Take only what you need — the artifacts are independent. Each pulls in
`com.mobileanarchy.widgets:core` transitively; you never depend on it directly.

Without the BOM, version each artifact yourself:

```kotlin
implementation("com.mobileanarchy.widgets:joystick:2.2.0")
```

### Before the artifacts are published

Until these land on Maven Central, either install them into your local Maven repository:

```bash
git clone https://github.com/MobileAnarchy/mobile-anarchy-widgets.git
cd mobile-anarchy-widgets
./gradlew publishToMavenLocal
```

…and add `mavenLocal()` to your repositories, or include the modules directly as project
dependencies.

## Your first widget

Every widget is configured the same two ways: attributes in XML, or properties in code.
Anything you can set in one, you can set in the other.

**In XML:**

```xml
<com.mobileanarchy.widgets.joystick.JoystickView
    android:id="@+id/joystick"
    android:layout_width="240dp"
    android:layout_height="240dp"
    app:joystick_handleColor="@color/orange"
    app:joystick_movementRange="100" />
```

Remember the `app` namespace on the root of your layout file:

```xml
xmlns:app="http://schemas.android.com/apk/res-auto"
```

**In code:**

```kotlin
binding.joystick.doOnMoved { x, y ->
    rover.drive(x, y)
}
```

That is the whole integration.

## Using these from Java

Everything is designed to be callable from Java. Kotlin properties become getters and
setters, and `@JvmOverloads` means optional parameters do not force you to pass every
argument:

```java
JoystickView joystick = findViewById(R.id.joystick);
joystick.setMovementRange(100f);
joystick.setListener(new JoystickView.JoystickListener() {
    @Override
    public void onMoved(int x, int y) {
        rover.drive(x, y);
    }
});

TilesLayout wall = findViewById(R.id.wall);
wall.setPreset(TilesLayoutPreset.GRID_2X2);
wall.focusTile(0);
```

`JoystickListener` methods all have defaults, so in Java you may override only the ones you
care about.

## Using these from Compose

Wrap them in `AndroidView`:

```kotlin
AndroidView(
    factory = { context ->
        JoystickView(context).apply {
            doOnMoved { x, y -> onMove(x, y) }
        }
    },
    modifier = Modifier.size(240.dp),
)
```

## Where to go next

- [JoystickView](joystick.md)
- [TilesLayout](tiles-layout.md)
- [DockPanel](dock-panel.md)
- [ThresholdEditText](threshold-edittext.md)
- [Migrating from 1.x](migrating-from-1.x.md)

The [demo app](../demo) has a runnable screen for each of these.
