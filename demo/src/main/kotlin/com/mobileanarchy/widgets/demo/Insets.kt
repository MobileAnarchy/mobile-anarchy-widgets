package com.mobileanarchy.widgets.demo

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * Adds the navigation bar (and keyboard, when shown) as bottom padding, on top of whatever
 * padding the view already has.
 *
 * Since targetSdk 35 apps always draw edge to edge, so insetting content is the app's job.
 * The widgets themselves stay deliberately inset-agnostic — a `JoystickView` should not have
 * an opinion about where your navigation bar is.
 */
fun View.padForBottomSystemBars() {
    val initialBottomPadding = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, windowInsets ->
        val insets = windowInsets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime(),
        )
        view.updatePadding(bottom = initialBottomPadding + insets.bottom)
        windowInsets
    }
}
