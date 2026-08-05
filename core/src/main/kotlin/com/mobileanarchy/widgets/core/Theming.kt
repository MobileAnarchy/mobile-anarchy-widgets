package com.mobileanarchy.widgets.core

import android.content.Context
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt

/**
 * Resolves a colour from the current theme, falling back to [fallback] when the attribute
 * is not defined.
 *
 * Widgets use this so an unstyled instance inherits the host app's colours — and its dark
 * theme — rather than painting itself a hardcoded grey. A theme that does not define the
 * attribute (a bare `android:Theme`, or a Compose-only app hosting a View) still gets a
 * sensible result instead of a crash.
 */
@ColorInt
public fun Context.themeColor(@AttrRes attribute: Int, @ColorInt fallback: Int): Int {
    val typedValue = TypedValue()
    if (!theme.resolveAttribute(attribute, typedValue, true)) return fallback

    return when {
        // Direct colour literal, e.g. <item name="colorAccent">#FF6B35</item>
        typedValue.type >= TypedValue.TYPE_FIRST_COLOR_INT &&
            typedValue.type <= TypedValue.TYPE_LAST_COLOR_INT -> typedValue.data

        // A reference to a colour resource or a selector.
        typedValue.resourceId != 0 -> runCatching {
            androidx.core.content.ContextCompat.getColor(this, typedValue.resourceId)
        }.getOrDefault(fallback)

        else -> fallback
    }
}
