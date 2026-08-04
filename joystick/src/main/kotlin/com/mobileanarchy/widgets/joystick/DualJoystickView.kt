package com.mobileanarchy.widgets.joystick

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup
import androidx.core.content.withStyledAttributes
import com.mobileanarchy.widgets.core.dpToPxInt
import kotlin.math.min

/**
 * Two [JoystickView]s side by side, the classic twin-stick arrangement: one stick per thumb.
 *
 * Both sticks are driven simultaneously and independently. This works because Android's
 * own pointer splitting hands each finger to whichever child view it landed on — the 1.x
 * release did this by forwarding events from the parent and asking each stick to subtract a
 * manual touch offset, which broke as soon as the layout moved.
 *
 * Access the sticks directly:
 * ```
 * dualJoystick.leftJoystick.doOnMoved { _, throttle -> drone.throttle(throttle) }
 * dualJoystick.rightJoystick.doOnMoved { yaw, pitch -> drone.attitude(yaw, pitch) }
 * ```
 */
public class DualJoystickView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : ViewGroup(context, attrs, defStyleAttr) {

    /** The stick on the leading edge of the layout. */
    public val leftJoystick: JoystickView = JoystickView(context, attrs, defStyleAttr).apply {
        contentDescription = context.getString(R.string.maw_joystick_left_content_description)
    }

    /** The stick on the trailing edge of the layout. */
    public val rightJoystick: JoystickView = JoystickView(context, attrs, defStyleAttr).apply {
        contentDescription = context.getString(R.string.maw_joystick_right_content_description)
    }

    /** Gap between the two sticks, in pixels. */
    public var spacing: Int = context.dpToPxInt(DEFAULT_SPACING_DP)
        set(value) {
            field = value
            requestLayout()
        }

    init {
        addView(leftJoystick)
        addView(rightJoystick)

        // This is what lets both thumbs work at once. It defaults to true, but the whole
        // widget silently degrades to single-stick if an app theme turns it off, so be explicit.
        isMotionEventSplittingEnabled = true

        context.withStyledAttributes(attrs, R.styleable.DualJoystickView, defStyleAttr, 0) {
            spacing = getDimensionPixelSize(
                R.styleable.DualJoystickView_dualJoystick_spacing,
                context.dpToPxInt(DEFAULT_SPACING_DP),
            )
            if (!getBoolean(R.styleable.DualJoystickView_dualJoystick_independentAxes, true)) {
                isMotionEventSplittingEnabled = false
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availableWidth = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val availableHeight = MeasureSpec.getSize(heightMeasureSpec) - paddingTop - paddingBottom

        // Each stick is square and gets half the width, minus its share of the gap.
        val stickSize = min((availableWidth - spacing) / 2, availableHeight).coerceAtLeast(0)
        val stickSpec = MeasureSpec.makeMeasureSpec(stickSize, MeasureSpec.EXACTLY)
        leftJoystick.measure(stickSpec, stickSpec)
        rightJoystick.measure(stickSpec, stickSpec)

        setMeasuredDimension(
            resolveSize(stickSize * 2 + spacing + paddingLeft + paddingRight, widthMeasureSpec),
            resolveSize(stickSize + paddingTop + paddingBottom, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val stickSize = leftJoystick.measuredWidth
        val contentHeight = b - t - paddingTop - paddingBottom
        val top = paddingTop + (contentHeight - stickSize) / 2

        leftJoystick.layout(paddingLeft, top, paddingLeft + stickSize, top + stickSize)

        val rightEdge = r - l - paddingRight
        rightJoystick.layout(rightEdge - stickSize, top, rightEdge, top + stickSize)
    }

    /** Snaps both sticks back to centre without animating. */
    public fun resetPositions() {
        leftJoystick.resetPosition()
        rightJoystick.resetPosition()
    }

    private companion object {
        const val DEFAULT_SPACING_DP = 32f
    }
}
