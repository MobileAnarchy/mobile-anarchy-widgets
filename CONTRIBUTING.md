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

## Releasing

Releases are driven by the version number, not by tags. To publish:

1. Bump `VERSION_NAME` in the root `gradle.properties`.
2. Add a `## [x.y.z]` section to `CHANGELOG.md` — it becomes the GitHub release notes.
3. Open a PR, get it green, merge to `main`.

The `Release` workflow then checks whether that version is already on Maven Central. If it
is, the run is a no-op; if it isn't, it builds, runs lint and the tests, publishes every
artifact, tags `vx.y.z`, and cuts a GitHub release.

**Maven Central releases are immutable.** A published version can never be replaced or
withdrawn, which is why the workflow refuses to republish and why it runs the full build
before uploading anything. Sanity-check locally first:

```bash
./gradlew publishToMavenLocal
```

That produces unsigned artifacts in `~/.m2` — signing is skipped when no key is configured,
so this works for anyone, not just the release owner.

### Release credentials

Four repository secrets drive the workflow. They are configured once and rarely touched:

| Secret | Where it comes from |
|---|---|
| `MAVEN_CENTRAL_USERNAME` | Central Portal → Generate User Token |
| `MAVEN_CENTRAL_PASSWORD` | the other half of that token |
| `GPG_SIGNING_KEY` | `gpg --export-secret-keys --armor <KEY_ID>` |
| `GPG_PASSPHRASE` | the passphrase for that key |

The `maven-central` environment can require a manual approval before any publish step runs.

## Scope

The bar for a new widget is that the framework does not already do it well. Two 1.x modules
were retired in 2.0 precisely because AndroidX caught up with them — the same test applies to
anything new.
