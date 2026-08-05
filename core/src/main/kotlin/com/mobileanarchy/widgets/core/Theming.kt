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
/**
 * A neutral surface colour derived from the theme's primary text colour, at low alpha.
 *
 * This is what widgets use for their inert parts — a joystick base, a d-pad body, a slider
 * track. Deriving it from the text colour rather than naming a specific role means it
 * adapts to light and dark automatically and always contrasts with whatever it sits on,
 * without the widget having to depend on Material or guess at a colour role the host app
 * may not define.
 */
@ColorInt
public fun Context.neutralSurfaceColor(alpha: Int = DEFAULT_NEUTRAL_ALPHA): Int {
    val textColor = themeColor(android.R.attr.textColorPrimary, DEFAULT_NEUTRAL_FALLBACK)
    return androidx.core.graphics.ColorUtils.setAlphaComponent(textColor, alpha)
}

private const val DEFAULT_NEUTRAL_ALPHA = 38
private const val DEFAULT_NEUTRAL_FALLBACK = 0xFF000000.toInt()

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
