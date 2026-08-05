# ThresholdEditText

An `EditText` that waits for the user to stop typing before telling you about it.

```kotlin
implementation("com.mobileanarchy.widgets:threshold-edittext:2.1.1")
```

<p align="center">
  <img src="images/threshold.png" alt="ThresholdEditText logging keystrokes against debounced callbacks" width="300">
</p>

## Quick start

```xml
<com.mobileanarchy.widgets.edittext.ThresholdEditText
    android:id="@+id/search"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:hint="Search…"
    android:inputType="text"
    app:threshold_delay="400" />
```

```kotlin
binding.search.doOnThresholdTextChanged { text ->
    viewModel.search(text.toString())
}
```

Typing "keyboard" fires **one** callback instead of eight.

## API

| Member | Description |
|---|---|
| `threshold` | Milliseconds to wait after the last keystroke. Default `500`. Changeable at any time |
| `fireImmediatelyWhenEmpty` | When true (default), clearing the field fires at once |
| `onThresholdTextChangedListener` | The callback |
| `doOnThresholdTextChanged { }` | Kotlin shorthand for the above |
| `flush()` | Fire now with the current text, cancelling anything pending |
| `cancelPending()` | Drop the pending callback without firing |

`ThresholdEditText` extends `AppCompatEditText`, so everything you already do with an
`EditText` — input types, IME options, `doOnTextChanged`, text watchers — works unchanged.

## Attributes

| Attribute | Format | Default | Description |
|---|---|---|---|
| `threshold_delay` | integer | `500` | Milliseconds to wait after the last keystroke |
| `threshold_fireImmediatelyWhenEmpty` | boolean | `true` | Whether clearing the field fires at once |

## Why fire immediately on empty

When the user clears a search box they expect the unfiltered list back instantly. Waiting out
the threshold to show results the user has already asked to discard feels broken. Set
`fireImmediatelyWhenEmpty = false` if your case differs.

## Pairing with the IME action

Let an explicit search action skip the wait:

```kotlin
binding.search.setOnEditorActionListener { _, actionId, _ ->
    if (actionId == EditorInfo.IME_ACTION_SEARCH) {
        binding.search.flush()   // don't make them wait out the threshold
        true
    } else {
        false
    }
}
```

## Do I still need this?

If your codebase is already coroutine-heavy, a `Flow` with `.debounce()` does the same job
and composes better with the rest of your pipeline. This widget earns its place when:

- you are working in XML-and-Views code without a Flow pipeline to hang it off;
- you want the behaviour declared in the layout next to the field it applies to;
- you are maintaining Java.

It is honest to say this is the smallest widget here, and the one with the closest modern
alternative.

## What was broken in 1.x

- **`app:threshold` did nothing.** The class declared a `<declare-styleable>` and then never
  used it, parsing attributes against the string
  `"http://com.MobileAnarchy.Android.Widgets"` instead of calling `obtainStyledAttributes`.
  Every field silently used the 500ms default.
- **Pending callbacks outlived the view.** The `Runnable` was posted to a `Handler` that was
  never cleared on detach, so a keystroke just before a rotation or a back press could
  deliver into a destroyed Activity. 2.0 cancels on `onDetachedFromWindow`.
- **The callback was misspelled** `onThersholdTextChanged`.
- It extended `EditText` rather than `AppCompatEditText`, so it missed backported theming.
