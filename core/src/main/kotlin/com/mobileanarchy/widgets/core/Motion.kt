package com.mobileanarchy.widgets.core

import android.view.animation.Interpolator
import android.view.animation.PathInterpolator

/**
 * Motion defaults shared by the widgets that animate, so a DockPanel sliding open
 * and a TilesLayout changing preset feel like they belong to the same app.
 *
 * The curves match the Material 3 "standard" easing set.
 */
public object Motion {

    /** Default duration, in milliseconds, for a panel or tile transition. */
    public const val DEFAULT_DURATION_MS: Long = 300L

    /** For elements entering the screen: decelerates into place. */
    public val EMPHASIZED_DECELERATE: Interpolator = PathInterpolator(0.05f, 0.7f, 0.1f, 1f)

    /** For elements leaving the screen: accelerates away. */
    public val EMPHASIZED_ACCELERATE: Interpolator = PathInterpolator(0.3f, 0f, 0.8f, 0.15f)

    /** For elements moving within the screen, such as a tile changing size. */
    public val STANDARD: Interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
}
