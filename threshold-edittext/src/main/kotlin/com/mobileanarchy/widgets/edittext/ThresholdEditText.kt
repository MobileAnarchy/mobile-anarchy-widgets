package com.mobileanarchy.widgets.edittext

import android.content.Context
import android.text.Editable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.content.withStyledAttributes
import androidx.core.widget.doOnTextChanged

/**
 * An [android.widget.EditText] that waits for the user to stop typing before telling you
 * about it — the debounce every search field needs.
 *
 * ```
 * searchField.doOnThresholdTextChanged { text ->
 *     viewModel.search(text.toString())   // fires 400ms after the last keystroke
 * }
 * ```
 *
 * ### Changes from 1.x
 * - Attributes are read through `obtainStyledAttributes` against a real `declare-styleable`.
 *   1.x declared the styleable but never used it, parsing instead against a hand-written
 *   namespace string, so `app:threshold` silently did nothing.
 * - Pending callbacks are cancelled when the view detaches, so a queued `Runnable` can no
 *   longer fire into a destroyed Activity.
 * - The callback method's name is spelled correctly. See the migration notes for the shim.
 */
public class ThresholdEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.appcompat.R.attr.editTextStyle,
) : AppCompatEditText(context, attrs, defStyleAttr) {

    /** Receives debounced text changes. */
    public fun interface OnThresholdTextChangedListener {
        /** Called [threshold] milliseconds after the user's last keystroke. */
        public fun onThresholdTextChanged(text: Editable?)
    }

    /**
     * How long, in milliseconds, to wait after the last keystroke before firing.
     * Default 500.
     */
    public var threshold: Long = DEFAULT_THRESHOLD_MS

    /**
     * When true (the default), clearing the field fires the callback immediately rather
     * than waiting out the threshold — so a cleared search box resets its results at once.
     */
    public var fireImmediatelyWhenEmpty: Boolean = true

    /** Set to receive debounced text changes. */
    public var onThresholdTextChangedListener: OnThresholdTextChangedListener? = null

    private val invoker = Runnable {
        onThresholdTextChangedListener?.onThresholdTextChanged(text)
    }

    init {
        context.withStyledAttributes(attrs, R.styleable.ThresholdEditText, defStyleAttr, 0) {
            threshold = getInt(
                R.styleable.ThresholdEditText_threshold_delay,
                DEFAULT_THRESHOLD_MS.toInt(),
            ).toLong()
            fireImmediatelyWhenEmpty = getBoolean(
                R.styleable.ThresholdEditText_threshold_fireImmediatelyWhenEmpty,
                true,
            )
        }

        doOnTextChanged { text, _, _, _ ->
            removeCallbacks(invoker)
            if (text.isNullOrEmpty() && fireImmediatelyWhenEmpty) {
                invoker.run()
            } else {
                postDelayed(invoker, threshold)
            }
        }
    }

    /** Kotlin-friendly shorthand for [onThresholdTextChangedListener]. */
    public fun doOnThresholdTextChanged(action: (text: Editable?) -> Unit) {
        onThresholdTextChangedListener = OnThresholdTextChangedListener(action)
    }

    /**
     * Fires the callback now with the current text, cancelling anything pending.
     * Useful when the user taps a "search" IME action instead of waiting.
     */
    public fun flush() {
        removeCallbacks(invoker)
        invoker.run()
    }

    /** Drops any pending callback without firing it. */
    public fun cancelPending() {
        removeCallbacks(invoker)
    }

    override fun onDetachedFromWindow() {
        // Without this, a keystroke immediately before a rotation or a back press
        // delivers its callback into a destroyed host.
        removeCallbacks(invoker)
        super.onDetachedFromWindow()
    }

    private companion object {
        const val DEFAULT_THRESHOLD_MS = 500L
    }
}
