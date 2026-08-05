# Contributing

Contributions are welcome — bug reports, fixes, docs, and new widgets.

## Building

```bash
git clone https://github.com/MobileAnarchy/mobile-anarchy-widgets.git
cd mobile-anarchy-widgets
./gradlew build
```

The build pins itself to **JDK 23** via `gradle/gradle-daemon-jvm.properties`, and the
Foojay toolchain resolver will download one if you do not have it — so in practice this
should just work.

The pin is not arbitrary. Two tools in the build fail outright on a JDK 25 runtime:
Robolectric's ASM instrumenter (`Unsupported class file major version 69`) and Dokka's
embedded Kotlin compiler (`IllegalArgumentException: 25.0.2`). Bytecode is still emitted for
Java 17, so consumers are unaffected by any of this.

Run the demo app:

```bash
./gradlew :demo:installDebug
```

## Standards

The library modules build with **Kotlin explicit API mode (strict)**. Every public
declaration needs an explicit visibility modifier and an explicit return type. This is
deliberate: it makes the published API surface something you choose rather than something
the compiler infers.

Lint runs with `warningsAsErrors = true` for library modules.

- Public API needs KDoc. Say what it does and, where it is not obvious, why.
- New behaviour needs a test. Geometry and coordinate maths are plain JUnit; anything
  touching a `View` uses Robolectric.
- Widgets should save and restore their own state.
- Widgets should be usable from Java: `@JvmOverloads` on constructors, listener interfaces
  rather than Kotlin-only function types on the primary API.
- Default colours should come from theme attributes via `Context.themeColor()`, not from
  hardcoded hex, so an unstyled widget follows the host app and its dark theme.
- A `ViewGroup` that owns internal children must override `addView` to route external
  children where they belong. Getting this wrong is invisible in XML and breaks the moment
  someone adds a child from code.
- Prefer property animation and `androidx.transition` over `android.view.animation`. The
  legacy API animates where a view is drawn, not where it is — most of the bugs fixed in 2.0
  trace back to it.

## Adding a widget

1. Create a module, apply `id("mobileanarchy.library")`, and add it to `settings.gradle.kts`.
2. Add a `gradle.properties` with `POM_ARTIFACT_ID`, `POM_NAME`, `POM_DESCRIPTION`.
3. Add a constraint to `bom/build.gradle.kts`.
4. Prefix XML attributes with your widget's name (`app:mywidget_*`) so they cannot collide
   with attributes in a consuming app.
5. Add a page under `docs/` and a sample Activity in `demo/`.

Demo samples are reference code: one self-contained Activity, no shared base class, comments
explaining the integration rather than the Android basics.

## Before opening a pull request

```bash
./gradlew build
```

That runs lint and the full test suite.

## Scope

The bar for a new widget is that the framework does not already do it well. Two 1.x modules
were retired in 2.0 precisely because AndroidX caught up with them — the same test applies to
anything new.
