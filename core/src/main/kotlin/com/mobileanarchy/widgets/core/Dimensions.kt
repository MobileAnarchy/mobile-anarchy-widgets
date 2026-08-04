package com.mobileanarchy.widgets.core

import android.content.Context
import android.util.TypedValue
import android.view.View

/** Converts a dp value to pixels using this context's current display metrics. */
public fun Context.dpToPx(dp: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)

/** Converts a dp value to whole pixels, rounded to the nearest pixel. */
public fun Context.dpToPxInt(dp: Float): Int = Math.round(dpToPx(dp))

/** Converts a dp value to pixels using this view's context. */
public fun View.dpToPx(dp: Float): Float = context.dpToPx(dp)

/** Converts a dp value to whole pixels using this view's context. */
public fun View.dpToPxInt(dp: Float): Int = context.dpToPxInt(dp)
