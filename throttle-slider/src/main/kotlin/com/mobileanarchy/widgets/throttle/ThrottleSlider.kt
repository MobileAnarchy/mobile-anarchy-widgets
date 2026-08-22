package com.mobileanarchy.widgets.throttle

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.withStyledAttributes
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.mobileanarchy.widgets.core.dpToPx
import com.mobileanarchy.widgets.core.neutralSurfaceColor
import com.mobileanarchy.widgets.core.themeColor
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A throttle axis: a chunky slider built for a thumb rather than a mouse.
 *
 * Unlike `SeekBar` it can be vertical without a rotation hack, it can be **bipolar** —
 * centred at zero, running from -1 (full reverse) to +1 (full forward) — and it can spring
 * back to centre on release, which is what a motor control wants when the operator lets go.
 *
 * ```
 * throttle.doOnValueChanged { value ->
 *     rover.setSpeed(value)   // -1f..1f
 * }
 * ```
 *
 * Pairs with `JoystickView` for the classic one-stick-one-throttle layout.
 *
 * The slider can also be driven from code with [actuate] and [release] — useful for demos,
 * tutorials, replaying a recorded input, or testing — without needing a real touch.
 */
public class ThrottleSlider @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    /** Which way the axis runs. */
    public enum class Orientation {
        /** Runs bottom to top; the natural shape for a throttle. */
        VERTICAL,

        /** Runs left to right. */
        HORIZONTAL,
        ;

        internal companion object {
            fun fromAttr(value: Int): Orientation = if (value == 1) HORIZONTAL else VERTICAL
        }
    }

    /** Receives value changes. */
    public fun interface OnValueChangedListener {
        /**
         * The throttle moved. [value] runs `0f`..`1f` for a unipolar slider, or
         * `-1f`..`1f` when [bipolar] is set.
         */
        public fun onValueChanged(value: Float, fromUser: Boolean)
    }

    // =========================================================================
    // Configuration
    // =========================================================================

    /** Which way the axis runs. */
    public var orientation: Orientation = Orientation.VERTICAL
        set(value) {
            field = value
            requestLayout()
        }

    /**
     * When true the axis is centred at zero and runs from -1 to 1, for forward/reverse
     * control. When false it runs from 0 to 1.
     */
    public var bipolar: Boolean = false
        set(value) {
            field = value
            this.value = this.value.coerceIn(minimumValue, 1f)
            invalidate()
        }

    /**
     * Number of evenly spaced detents the handle snaps to, or 0 for continuous travel.
     * A bipolar slider always has a detent at centre regardless.
     */
    public var detentCount: Int = 0
        set(field0) {
            field = field0.coerceAtLeast(0)
            invalidate()
        }

    /** Whether the handle springs back to zero when released. */
    public var returnToZeroOnRelease: Boolean = false

    /** Whether crossing a detent fires a haptic tick. */
    public var hapticFeedbackOnDetent: Boolean = true

    /** Colour of the track behind the handle. */
    public var trackColor: Int = 0
        set(value) {
            field = value
            trackPaint.color = value
            invalidate()
        }

    /** Colour of the filled portion of the track. */
    public var fillColor: Int = 0
        set(value) {
            field = value
            fillPaint.color = value
            invalidate()
        }

    /** Colour of the draggable handle. */
    public var handleColor: Int = 0
        set(value) {
            field = value
            handlePaint.color = value
            invalidate()
        }

    /** Set to be notified of value changes. */
    public var onValueChangedListener: OnValueChangedListener? = null

    /**
     * Current position: `0f`..`1f`, or `-1f`..`1f` when [bipolar]. Setting this
     * programmatically notifies the listener with `fromUser = false`.
     */
    public var value: Float
        get() = backingValue
        set(newValue) = setValue(newValue, notifyListener = true)

    /** Backs [value]; kept private so [setValue] can update it without re-entering the setter. */
    private var backingValue: Float = 0f

    /**
     * Shared by the [value] setter and [actuate] so both clamp, dedupe and invalidate the
     * same way; only whether the listener is told differs.
     */
    private fun setValue(newValue: Float, notifyListener: Boolean) {
        val clamped = newValue.coerceIn(minimumValue, 1f)
        if (backingValue == clamped) return
        backingValue = clamped
        invalidate()
        if (notifyListener) onValueChangedListener?.onValueChanged(clamped, isDragging)
    }

    /** Lowest value this slider can take: -1 when [bipolar], 0 otherwise. */
    private val minimumValue: Float get() = if (bipolar) -1f else 0f

    // =========================================================================
    // Internals
    // =========================================================================

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val detentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val trackRect = RectF()
    private val fillRect = RectF()
    private val handleRect = RectF()

    private var trackThickness = 0f
    private var handleLength = 0f
    private var travelLength = 0f

    private var isDragging = false
    private var activePointerId = INVALID_POINTER_ID
    private var lastDetentIndex = Int.MIN_VALUE

    private val returnSpring = SpringAnimation(FloatValueHolder()).apply {
        spring = SpringForce(0f).apply {
            dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
            stiffness = SpringForce.STIFFNESS_LOW
        }
        minimumVisibleChange = DynamicAnimation.MIN_VISIBLE_CHANGE_SCALE
        addUpdateListener { _, springValue, _ -> value = springValue }
    }

    init {
        isFocusable = true
        // Track is inert; fill shows the value; the handle is what you grab. Fill and
        // handle both take the primary colour, with the handle at full strength.
        trackColor = context.neutralSurfaceColor()
        fillColor = context.themeColor(androidx.appcompat.R.attr.colorPrimary, DEFAULT_FILL_COLOR)
        handleColor = context.themeColor(
            androidx.appcompat.R.attr.colorPrimary,
            DEFAULT_HANDLE_COLOR,
        )
        detentPaint.color = trackColor

        if (contentDescription == null) {
            contentDescription = context.getString(R.string.maw_throttle_content_description)
        }

        context.withStyledAttributes(attrs, R.styleable.ThrottleSlider, defStyleAttr, 0) {
            orientation =
                Orientation.fromAttr(getInt(R.styleable.ThrottleSlider_throttle_orientation, 0))
            bipolar = getBoolean(R.styleable.ThrottleSlider_throttle_bipolar, false)
            detentCount = getInt(R.styleable.ThrottleSlider_throttle_detentCount, 0)
            returnToZeroOnRelease =
                getBoolean(R.styleable.ThrottleSlider_throttle_returnToZero, false)
            hapticFeedbackOnDetent =
                getBoolean(R.styleable.ThrottleSlider_throttle_hapticFeedback, true)
            trackColor = getColor(R.styleable.ThrottleSlider_throttle_trackColor, trackColor)
            fillColor = getColor(R.styleable.ThrottleSlider_throttle_fillColor, fillColor)
            handleColor = getColor(R.styleable.ThrottleSlider_throttle_handleColor, handleColor)
            value = getFloat(R.styleable.ThrottleSlider_throttle_value, 0f)
        }
    }

    /** Convenience for the common case of only caring about the value. */
    public fun doOnValueChanged(action: (Float) -> Unit) {
        onValueChangedListener = OnValueChangedListener { value, _ -> action(value) }
    }

    // =========================================================================
    // Programmatic actuation
    // =========================================================================

    /**
     * Moves the handle to [value] as though a finger had dragged it there — the
     * programmatic counterpart to touch input, for demos, tutorials, replaying a recorded
     * input, or driving a control loop from a test without a real finger on the glass.
     *
     * [value] uses the same range as the [value] property: `0f`..`1f`, or `-1f`..`1f` when
     * [bipolar]. It is clamped, then snapped to the nearest detent exactly as a touch would
     * be — this is what distinguishes `actuate()` from assigning [value] directly, which
     * does not snap.
     *
     * When [notifyListener] is true (the default), [OnValueChangedListener.onValueChanged]
     * fires with `fromUser = false`, same as assigning [value] directly. Pass false to move
     * the handle silently — for example when restoring a previous position rather than
     * reacting to it.
     *
     * **Interaction with real touch, by design:** this call is ignored while the slider is
     * being dragged, so it can never fight the user for the handle. Conversely, if the user
     * touches the slider while it is sitting in a programmatically set position, the touch
     * takes over immediately and drives the handle as normal — a real finger always wins.
     */
    @JvmOverloads
    public fun actuate(value: Float, notifyListener: Boolean = true): Unit {
        if (isDragging) return
        returnSpring.cancel()
        setValue(snapToDetent(value.coerceIn(minimumValue, 1f)), notifyListener)
    }

    /**
     * Releases a programmatic hold, exactly as though a finger had lifted off the handle:
     * if [returnToZeroOnRelease] is set the handle springs back to zero, matching a real
     * release; otherwise it is a no-op, because that is what a real release does too — a
     * slider without [returnToZeroOnRelease] simply holds wherever it was left.
     *
     * When [notifyListener] is true (the default) and [returnToZeroOnRelease] is set, the
     * spring-back animation runs and reports every intermediate value exactly like a real
     * release. When false, the handle jumps straight to zero with no animation and no
     * listener call — useful for resetting to a neutral state without that being mistaken
     * for user input.
     *
     * Ignored while the slider is being dragged: see [actuate] for why real touch always
     * wins.
     */
    @JvmOverloads
    public fun release(notifyListener: Boolean = true): Unit {
        if (isDragging || !returnToZeroOnRelease) return
        returnSpring.cancel()
        if (notifyListener) {
            returnSpring.setStartValue(value).animateToFinalPosition(0f)
        } else {
            setValue(0f, notifyListener = false)
        }
    }

    // =========================================================================
    // Measurement
    // =========================================================================

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val thickness = dpToPx(DEFAULT_THICKNESS_DP).roundToInt()
        val length = dpToPx(DEFAULT_LENGTH_DP).roundToInt()

        val desiredWidth = if (orientation == Orientation.VERTICAL) thickness else length
        val desiredHeight = if (orientation == Orientation.VERTICAL) length else thickness

        setMeasuredDimension(
            resolveAxis(widthMeasureSpec, desiredWidth),
            resolveAxis(heightMeasureSpec, desiredHeight),
        )
    }

    private fun resolveAxis(measureSpec: Int, desired: Int): Int {
        val mode = MeasureSpec.getMode(measureSpec)
        val size = MeasureSpec.getSize(measureSpec)
        return when (mode) {
            MeasureSpec.EXACTLY -> size
            MeasureSpec.AT_MOST -> minOf(desired, size)
            else -> desired
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val availableWidth = (w - paddingLeft - paddingRight).toFloat()
        val availableHeight = (h - paddingTop - paddingBottom).toFloat()

        if (orientation == Orientation.VERTICAL) {
            trackThickness = availableWidth * TRACK_THICKNESS_RATIO
            handleLength = availableHeight * HANDLE_LENGTH_RATIO
            travelLength = availableHeight - handleLength
            trackRect.set(
                paddingLeft + (availableWidth - trackThickness) / 2f,
                paddingTop.toFloat(),
                paddingLeft + (availableWidth + trackThickness) / 2f,
                paddingTop + availableHeight,
            )
        } else {
            trackThickness = availableHeight * TRACK_THICKNESS_RATIO
            handleLength = availableWidth * HANDLE_LENGTH_RATIO
            travelLength = availableWidth - handleLength
            trackRect.set(
                paddingLeft.toFloat(),
                paddingTop + (availableHeight - trackThickness) / 2f,
                paddingLeft + availableWidth,
                paddingTop + (availableHeight + trackThickness) / 2f,
            )
        }
    }

    // =========================================================================
    // Drawing
    // =========================================================================

    override fun onDraw(canvas: Canvas) {
        val corner = trackThickness / 2f
        canvas.drawRoundRect(trackRect, corner, corner, trackPaint)

        drawFill(canvas, corner)
        drawDetents(canvas)

        // The handle: a rounded slab, sized for a thumb.
        val handleCorner = handleLength / 4f
        computeHandleRect(handleRect)
        canvas.drawRoundRect(handleRect, handleCorner, handleCorner, handlePaint)
    }

    /** Fills from the zero point to the handle, so a bipolar slider fills either way. */
    private fun drawFill(canvas: Canvas, corner: Float) {
        val zeroCenter = centerForValue(0f)
        val valueCenter = centerForValue(value)

        if (orientation == Orientation.VERTICAL) {
            fillRect.set(
                trackRect.left,
                minOf(zeroCenter, valueCenter),
                trackRect.right,
                maxOf(zeroCenter, valueCenter),
            )
        } else {
            fillRect.set(
                minOf(zeroCenter, valueCenter),
                trackRect.top,
                maxOf(zeroCenter, valueCenter),
                trackRect.bottom,
            )
        }
        canvas.drawRoundRect(fillRect, corner, corner, fillPaint)
    }

    private fun drawDetents(canvas: Canvas) {
        val positions = detentValues()
        if (positions.isEmpty()) return

        positions.forEach { detentValue ->
            val center = centerForValue(detentValue)
            if (orientation == Orientation.VERTICAL) {
                canvas.drawLine(trackRect.left, center, trackRect.right, center, detentPaint)
            } else {
                canvas.drawLine(center, trackRect.top, center, trackRect.bottom, detentPaint)
            }
        }
    }

    private fun computeHandleRect(out: RectF) {
        val center = centerForValue(value)
        if (orientation == Orientation.VERTICAL) {
            out.set(
                paddingLeft.toFloat(),
                center - handleLength / 2f,
                (width - paddingRight).toFloat(),
                center + handleLength / 2f,
            )
        } else {
            out.set(
                center - handleLength / 2f,
                paddingTop.toFloat(),
                center + handleLength / 2f,
                (height - paddingBottom).toFloat(),
            )
        }
    }

    /** Maps a value onto the pixel centre of the handle at that value. */
    private fun centerForValue(target: Float): Float {
        val fraction = (target - minimumValue) / (1f - minimumValue)
        return if (orientation == Orientation.VERTICAL) {
            // Vertical runs bottom to top: a high value is a small screen coordinate.
            paddingTop + handleLength / 2f + (1f - fraction) * travelLength
        } else {
            paddingLeft + handleLength / 2f + fraction * travelLength
        }
    }

    /** Maps a touch coordinate back onto a value. */
    private fun valueForCoordinate(x: Float, y: Float): Float {
        if (travelLength <= 0f) return value
        val fraction = if (orientation == Orientation.VERTICAL) {
            1f - ((y - paddingTop - handleLength / 2f) / travelLength)
        } else {
            (x - paddingLeft - handleLength / 2f) / travelLength
        }
        return (minimumValue + fraction.coerceIn(0f, 1f) * (1f - minimumValue))
            .coerceIn(minimumValue, 1f)
    }

    // =========================================================================
    // Detents
    // =========================================================================

    /** The values the handle snaps to, in ascending order. Empty for continuous travel. */
    internal fun detentValues(): List<Float> {
        if (detentCount <= 0) return if (bipolar) listOf(0f) else emptyList()
        val span = 1f - minimumValue
        return (0 until detentCount).map { index ->
            minimumValue + span * index / (detentCount - 1).coerceAtLeast(1)
        }
    }

    /** Snaps [raw] to the nearest detent, or returns it unchanged when there are none. */
    internal fun snapToDetent(raw: Float): Float {
        val detents = detentValues()
        if (detents.isEmpty()) return raw

        val nearest = detents.minByOrNull { abs(it - raw) } ?: return raw
        // A lone centre detent on a continuous bipolar slider is a soft notch, not a snap:
        // it should catch the handle near zero without quantising the whole range.
        if (detentCount <= 0) {
            return if (abs(nearest - raw) <= CENTRE_NOTCH_TOLERANCE) nearest else raw
        }
        return nearest
    }

    // =========================================================================
    // Touch
    // =========================================================================

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                isDragging = true
                returnSpring.cancel()
                parent?.requestDisallowInterceptTouchEvent(true)
                applyTouch(event.x, event.y)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (event.findPointerIndex(activePointerId) < 0) return false
                applyTouch(event.x, event.y)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                activePointerId = INVALID_POINTER_ID
                lastDetentIndex = Int.MIN_VALUE
                parent?.requestDisallowInterceptTouchEvent(false)
                if (returnToZeroOnRelease) {
                    returnSpring.setStartValue(value).animateToFinalPosition(0f)
                }
                performClick()
                return true
            }
        }
        return false
    }

    override fun performClick(): Boolean = super.performClick()

    private fun applyTouch(x: Float, y: Float) {
        val snapped = snapToDetent(valueForCoordinate(x, y))
        tickIfDetentCrossed(snapped)
        value = snapped
    }

    /** Fires one haptic tick per detent crossed, rather than one per touch event. */
    private fun tickIfDetentCrossed(newValue: Float) {
        if (!hapticFeedbackOnDetent) return
        val detents = detentValues()
        if (detents.isEmpty()) return

        val index = detents.indexOfFirst { abs(it - newValue) < DETENT_EPSILON }
        if (index >= 0 && index != lastDetentIndex) {
            lastDetentIndex = index
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else if (index < 0) {
            lastDetentIndex = Int.MIN_VALUE
        }
    }

    // =========================================================================
    // State
    // =========================================================================

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(STATE_SUPER, super.onSaveInstanceState())
        putFloat(STATE_VALUE, value)
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state is Bundle) {
            value = state.getFloat(STATE_VALUE, 0f)
            @Suppress("DEPRECATION")
            super.onRestoreInstanceState(state.getParcelable(STATE_SUPER))
            return
        }
        super.onRestoreInstanceState(state)
    }

    override fun onDetachedFromWindow() {
        returnSpring.cancel()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val INVALID_POINTER_ID = -1
        const val DEFAULT_THICKNESS_DP = 64f
        const val DEFAULT_LENGTH_DP = 240f
        const val TRACK_THICKNESS_RATIO = 0.35f
        const val HANDLE_LENGTH_RATIO = 0.18f
        const val CENTRE_NOTCH_TOLERANCE = 0.06f
        const val DETENT_EPSILON = 0.001f
        const val DEFAULT_TRACK_COLOR = 0x33000000
        const val DEFAULT_FILL_COLOR = 0xFFFF6B35.toInt()
        const val DEFAULT_HANDLE_COLOR = 0xFF424242.toInt()

        const val STATE_SUPER = "superState"
        const val STATE_VALUE = "value"
    }
}
