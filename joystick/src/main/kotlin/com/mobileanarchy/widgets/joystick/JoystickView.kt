package com.mobileanarchy.widgets.joystick

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.content.withStyledAttributes
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.mobileanarchy.widgets.core.dpToPx
import com.mobileanarchy.widgets.core.neutralSurfaceColor
import com.mobileanarchy.widgets.core.themeColor
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * An on-screen joystick.
 *
 * The handle follows the user's finger within a circular or square boundary and, by default,
 * springs back to the centre when released. Movement is reported through [listener] in
 * "user coordinates" scaled by [movementRange], and is also readable at any time from
 * [normalizedX] / [normalizedY] / [angleDegrees] / [distance].
 *
 * Minimal usage:
 * ```
 * joystick.doOnMoved { x, y -> drone.setThrottle(x, y) }
 * ```
 *
 * For a two-stick layout use [DualJoystickView], which routes each finger to the correct stick.
 *
 * The stick can also be driven from code with [actuate] and [release] — useful for demos,
 * tutorials, replaying a recorded input, or testing — without needing a real touch.
 */
public class JoystickView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    /** Receives movement updates from a [JoystickView]. Every method is optional. */
    public interface JoystickListener {
        /**
         * The handle moved. [x] and [y] are in user coordinates: both range from
         * `-movementRange` to `+movementRange`.
         */
        public fun onMoved(x: Int, y: Int) {}

        /** The user lifted their finger. Fires before any recentre animation. */
        public fun onReleased() {}

        /** The handle finished springing back to the centre. Only fires if [autoRecenter] is true. */
        public fun onReturnedToCenter() {}

        /** The user tapped the stick without dragging it. */
        public fun onClicked() {}
    }

    // =========================================================================
    // Painting
    // =========================================================================

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    /** Fill colour of the joystick's base. Ignored when [baseDrawable] is set. */
    public var baseColor: Int = DEFAULT_BASE_COLOR
        set(value) {
            field = value
            basePaint.color = value
            invalidate()
        }

    /** Fill colour of the draggable handle. Ignored when [handleDrawable] is set. */
    public var handleColor: Int = DEFAULT_HANDLE_COLOR
        set(value) {
            field = value
            handlePaint.color = value
            invalidate()
        }

    /** Colour of the ring drawn around the base. Set [borderWidth] to 0 to hide it. */
    public var borderColor: Int = Color.TRANSPARENT
        set(value) {
            field = value
            borderPaint.color = value
            invalidate()
        }

    /** Stroke width of the base's ring, in pixels. */
    public var borderWidth: Float = 0f
        set(value) {
            field = value
            borderPaint.strokeWidth = value
            invalidate()
        }

    /**
     * Optional drawable painted as the base, replacing [baseColor].
     *
     * This is the customisation hook the original 1.x release never got around to adding.
     */
    public var baseDrawable: Drawable? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Optional drawable painted as the handle, replacing [handleColor]. */
    public var handleDrawable: Drawable? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Handle radius as a fraction of the base radius. Clamped to `0.05f..0.9f`. */
    public var handleRadiusRatio: Float = DEFAULT_HANDLE_RADIUS_RATIO
        set(value) {
            field = value.coerceIn(0.05f, 0.9f)
            recomputeGeometry()
            invalidate()
        }

    // =========================================================================
    // Behaviour
    // =========================================================================

    /** Whether the handle is confined to a circle or to a square. */
    public var movementConstraint: MovementConstraint = MovementConstraint.CIRCLE
        set(value) {
            field = value
            constrainHandle()
            invalidate()
        }

    /** How [JoystickListener.onMoved] coordinates are calculated. */
    public var coordinateSystem: CoordinateSystem = CoordinateSystem.CARTESIAN

    /**
     * The magnitude reported at full deflection. With the default of 10, [JoystickListener.onMoved]
     * reports values from -10 to +10 on each axis.
     */
    public var movementRange: Float = DEFAULT_MOVEMENT_RANGE

    /**
     * Minimum handle travel, in pixels, between two [JoystickListener.onMoved] callbacks.
     * Raise it to reduce callback churn on a busy control loop.
     */
    public var moveResolution: Float = DEFAULT_MOVE_RESOLUTION

    /**
     * When true (the default), pushing the stick up reports a **positive** Y, which is what
     * almost every control scheme expects. Set to false for raw screen coordinates, where
     * down is positive.
     */
    public var invertYAxis: Boolean = true

    /** Whether the handle springs back to the centre when released. */
    public var autoRecenter: Boolean = true

    /** Whether to fire a haptic tick when the stick is tapped. */
    public var hapticFeedbackOnClick: Boolean = true

    /** Set to receive movement callbacks. */
    public var listener: JoystickListener? = null

    // =========================================================================
    // Readable state
    // =========================================================================

    /** Handle offset from centre in pixels; the source of truth for everything below. */
    private var offsetX: Float = 0f
    private var offsetY: Float = 0f

    /** Horizontal deflection, `-1f` (left) to `1f` (right). */
    public val normalizedX: Float
        get() = if (maxOffset <= 0f) 0f else (offsetX / maxOffset).coerceIn(-1f, 1f)

    /**
     * Vertical deflection, `-1f` to `1f`. Positive is up when [invertYAxis] is true.
     */
    public val normalizedY: Float
        get() {
            if (maxOffset <= 0f) return 0f
            val raw = (offsetY / maxOffset).coerceIn(-1f, 1f)
            val value = if (invertYAxis) -raw else raw
            // Negating a centred stick produces -0.0f, which prints as "-0.0" and is not
            // `equals` to 0.0f once boxed. Hand back a plain zero instead.
            return if (value == 0f) 0f else value
        }

    /**
     * Direction of the stick in degrees: 0 is right, 90 is up, 180 is left, 270 is down.
     * Meaningless when [distance] is 0.
     */
    public val angleDegrees: Float
        get() {
            val degrees = Math.toDegrees(atan2(-offsetY.toDouble(), offsetX.toDouble())).toFloat()
            return if (degrees < 0f) degrees + 360f else degrees
        }

    /** How far the stick is pushed, `0f` (centred) to `1f` (fully deflected). */
    public val distance: Float
        get() = if (maxOffset <= 0f) 0f else min(1f, hypot(offsetX, offsetY) / maxOffset)

    /**
     * True while a finger is on the stick.
     *
     * Deliberately not named `isPressed`: that belongs to [View] and means something
     * subtly different (it also covers keyboard and accessibility presses).
     */
    public val isEngaged: Boolean
        get() = activePointerId != INVALID_POINTER_ID

    // =========================================================================
    // Geometry
    // =========================================================================

    private var centerX = 0f
    private var centerY = 0f
    private var baseRadius = 0f
    private var handleRadius = 0f

    /** Maximum distance the handle centre may travel from the base centre. */
    private var maxOffset = 0f

    // =========================================================================
    // Touch tracking
    // =========================================================================

    private var activePointerId = INVALID_POINTER_ID
    private var reportedX = 0f
    private var reportedY = 0f
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var hasDragged = false

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val tapTimeout = ViewConfiguration.getTapTimeout().toLong()

    // =========================================================================
    // Recentre springs
    // =========================================================================

    private val springX = SpringAnimation(FloatValueHolder()).configureRecenterSpring { value ->
        offsetX = value
    }
    private val springY = SpringAnimation(FloatValueHolder()).configureRecenterSpring { value ->
        offsetY = value
    }

    /**
     * Set for the duration of a silent [release] so the recentre spring it starts does not
     * fire [JoystickListener] callbacks while it runs.
     */
    private var suppressSpringNotifications = false

    private fun SpringAnimation.configureRecenterSpring(apply: (Float) -> Unit): SpringAnimation {
        spring = SpringForce(0f).apply {
            dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY
            stiffness = SpringForce.STIFFNESS_MEDIUM
        }
        minimumVisibleChange = DynamicAnimation.MIN_VISIBLE_CHANGE_PIXELS
        addUpdateListener { _, value, _ ->
            apply(value)
            if (!suppressSpringNotifications) reportMovement()
            invalidate()
        }
        addEndListener { _, _, _, _ ->
            if (!springX.isRunning && !springY.isRunning) {
                if (suppressSpringNotifications) {
                    // Keep the threshold in reportMovement() honest for whatever happens next.
                    reportedX = offsetX
                    reportedY = offsetY
                } else {
                    listener?.onReturnedToCenter()
                }
                suppressSpringNotifications = false
            }
        }
        return this
    }

    init {
        isFocusable = true
        // Defaults come from the host's theme so an unstyled joystick belongs in the app and
        // follows dark mode. The base is the inert part, so it takes a neutral; the handle is
        // the thing you move and watch, so it takes the app's primary colour.
        baseColor = context.neutralSurfaceColor()
        handleColor = context.themeColor(
            androidx.appcompat.R.attr.colorPrimary,
            DEFAULT_HANDLE_COLOR,
        )

        if (contentDescription == null) {
            contentDescription = context.getString(R.string.maw_joystick_content_description)
        }

        context.withStyledAttributes(attrs, R.styleable.JoystickView, defStyleAttr, 0) {
            baseColor = getColor(R.styleable.JoystickView_joystick_baseColor, baseColor)
            handleColor = getColor(R.styleable.JoystickView_joystick_handleColor, handleColor)
            borderColor =
                getColor(R.styleable.JoystickView_joystick_borderColor, Color.TRANSPARENT)
            borderWidth =
                getDimension(R.styleable.JoystickView_joystick_borderWidth, 0f)
            handleRadiusRatio = getFloat(
                R.styleable.JoystickView_joystick_handleRadiusRatio,
                DEFAULT_HANDLE_RADIUS_RATIO,
            )
            baseDrawable = getDrawable(R.styleable.JoystickView_joystick_baseDrawable)
            handleDrawable = getDrawable(R.styleable.JoystickView_joystick_handleDrawable)

            movementConstraint = MovementConstraint.fromAttr(
                getInt(R.styleable.JoystickView_joystick_movementConstraint, 1),
            )
            coordinateSystem = CoordinateSystem.fromAttr(
                getInt(R.styleable.JoystickView_joystick_coordinateSystem, 0),
            )
            movementRange =
                getFloat(R.styleable.JoystickView_joystick_movementRange, DEFAULT_MOVEMENT_RANGE)
            moveResolution =
                getDimension(R.styleable.JoystickView_joystick_moveResolution, DEFAULT_MOVE_RESOLUTION)
            invertYAxis = getBoolean(R.styleable.JoystickView_joystick_invertYAxis, true)
            autoRecenter = getBoolean(R.styleable.JoystickView_joystick_autoRecenter, true)
            hapticFeedbackOnClick =
                getBoolean(R.styleable.JoystickView_joystick_hapticFeedback, true)
        }
    }

    // =========================================================================
    // Kotlin-friendly listener helpers
    // =========================================================================

    /** Convenience for the common case of only caring about movement. */
    public fun doOnMoved(action: (x: Int, y: Int) -> Unit) {
        listener = object : JoystickListener {
            override fun onMoved(x: Int, y: Int): Unit = action(x, y)
        }
    }

    /** Immediately snaps the handle back to the centre without animating. */
    public fun resetPosition() {
        springX.cancel()
        springY.cancel()
        offsetX = 0f
        offsetY = 0f
        reportMovement()
        invalidate()
    }

    // =========================================================================
    // Programmatic actuation
    // =========================================================================

    /**
     * Moves the handle to ([x], [y]) as though a finger had dragged it there. This is the
     * programmatic counterpart to touch input: driving a demo, replaying a recorded input,
     * seeding an initial position, or exercising a control loop from a test all need to
     * position the stick without a real finger on the glass.
     *
     * [x] and [y] use the same normalized convention as [normalizedX] and [normalizedY] —
     * each runs `-1f` to `1f`, with positive Y meaning up when [invertYAxis] is true (the
     * default) — so a value read from one joystick can be fed straight into another. Values
     * outside that range are clamped, and the result is constrained to [movementConstraint]
     * exactly as a touch position would be.
     *
     * When [notifyListener] is true (the default), [JoystickListener.onMoved] fires with the
     * new position unconditionally: [moveResolution] only throttles callbacks generated by a
     * continuous drag, so it does not apply to a single explicit call here. Pass false to
     * move the handle silently — for example when restoring a previous position rather than
     * reacting to it.
     *
     * **Interaction with real touch, by design:** this call is ignored while [isEngaged] is
     * true, so it can never fight a real finger for the stick. Conversely, if the user
     * touches the stick while it is sitting in a programmatically set position, the touch
     * takes over immediately and drives the handle as normal — a real finger always wins.
     */
    @JvmOverloads
    public fun actuate(x: Float, y: Float, notifyListener: Boolean = true): Unit {
        if (isEngaged || maxOffset <= 0f) return
        springX.cancel()
        springY.cancel()

        val clampedX = x.coerceIn(-1f, 1f)
        val clampedY = y.coerceIn(-1f, 1f)
        val rawY = if (invertYAxis) -clampedY else clampedY
        offsetX = clampedX * maxOffset
        offsetY = rawY * maxOffset
        constrainHandle()
        invalidate()

        if (notifyListener) {
            listener?.let { dispatchMoved(it) }
        } else {
            reportedX = offsetX
            reportedY = offsetY
        }
    }

    /**
     * Ends a programmatic "press", exactly as though a finger had lifted off the stick.
     *
     * When [notifyListener] is true (the default) this fires [JoystickListener.onReleased]
     * and then, if [autoRecenter] is set, springs the handle back to centre exactly as a
     * real release would — including the [JoystickListener.onReturnedToCenter] callback once
     * it settles. When false, the same recentring happens (if [autoRecenter] is set) but
     * silently, with no callbacks at all — useful for returning to a neutral state without
     * that being mistaken for user input.
     *
     * Ignored while [isEngaged] is true: see [actuate] for why real touch always wins.
     */
    @JvmOverloads
    public fun release(notifyListener: Boolean = true): Unit {
        if (isEngaged) return
        if (notifyListener) {
            listener?.onReleased()
        }
        if (autoRecenter) {
            suppressSpringNotifications = !notifyListener
            springX.setStartValue(offsetX).start()
            springY.setStartValue(offsetY).start()
        }
    }

    // =========================================================================
    // Measurement and layout
    // =========================================================================

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // A joystick is always square: take the smaller of the two resolved axes so a
        // wrap_content stick doesn't silently expand to fill its parent (a 1.x bug).
        val desired = dpToPx(DEFAULT_SIZE_DP).roundToInt()
        val width = resolveAxis(widthMeasureSpec, desired)
        val height = resolveAxis(heightMeasureSpec, desired)
        val size = min(width, height)
        setMeasuredDimension(size, size)
    }

    private fun resolveAxis(measureSpec: Int, desired: Int): Int {
        val mode = MeasureSpec.getMode(measureSpec)
        val size = MeasureSpec.getSize(measureSpec)
        return when (mode) {
            MeasureSpec.EXACTLY -> size
            MeasureSpec.AT_MOST -> min(desired, size)
            else -> desired
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        recomputeGeometry()
    }

    private fun recomputeGeometry() {
        val availableWidth = width - paddingLeft - paddingRight
        val availableHeight = height - paddingTop - paddingBottom
        if (availableWidth <= 0 || availableHeight <= 0) return

        centerX = paddingLeft + availableWidth / 2f
        centerY = paddingTop + availableHeight / 2f
        baseRadius = min(availableWidth, availableHeight) / 2f - borderWidth / 2f
        handleRadius = baseRadius * handleRadiusRatio
        // Keep the handle fully inside the base at maximum deflection.
        maxOffset = baseRadius - handleRadius
        constrainHandle()
    }

    // =========================================================================
    // Drawing
    // =========================================================================

    override fun onDraw(canvas: Canvas) {
        val base = baseDrawable
        if (base != null) {
            base.setBounds(
                (centerX - baseRadius).roundToInt(),
                (centerY - baseRadius).roundToInt(),
                (centerX + baseRadius).roundToInt(),
                (centerY + baseRadius).roundToInt(),
            )
            base.draw(canvas)
        } else {
            canvas.drawCircle(centerX, centerY, baseRadius, basePaint)
        }

        if (borderWidth > 0f && borderColor != Color.TRANSPARENT) {
            canvas.drawCircle(centerX, centerY, baseRadius, borderPaint)
        }

        val handleCenterX = centerX + offsetX
        val handleCenterY = centerY + offsetY
        val handle = handleDrawable
        if (handle != null) {
            handle.setBounds(
                (handleCenterX - handleRadius).roundToInt(),
                (handleCenterY - handleRadius).roundToInt(),
                (handleCenterX + handleRadius).roundToInt(),
                (handleCenterY + handleRadius).roundToInt(),
            )
            handle.draw(canvas)
        } else {
            canvas.drawCircle(handleCenterX, handleCenterY, handleRadius, handlePaint)
        }
    }

    // =========================================================================
    // Touch handling
    // =========================================================================

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (activePointerId != INVALID_POINTER_ID) return false

                val index = event.actionIndex
                if (!isInsideBase(event.getX(index), event.getY(index))) return false

                activePointerId = event.getPointerId(index)
                downX = event.getX(index)
                downY = event.getY(index)
                downTime = event.eventTime
                hasDragged = false

                springX.cancel()
                springY.cancel()
                parent?.requestDisallowInterceptTouchEvent(true)
                moveHandleTo(event.getX(index), event.getY(index))
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointerId)
                if (index < 0) return false

                if (!hasDragged &&
                    (abs(event.getX(index) - downX) > touchSlop ||
                        abs(event.getY(index) - downY) > touchSlop)
                ) {
                    hasDragged = true
                }
                moveHandleTo(event.getX(index), event.getY(index))
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) != activePointerId) return false
                val wasTap = !hasDragged && (event.eventTime - downTime) <= tapTimeout
                endGesture()
                if (wasTap) performClick()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                endGesture()
                return true
            }
        }
        return false
    }

    override fun performClick(): Boolean {
        if (hapticFeedbackOnClick) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
        listener?.onClicked()
        return super.performClick()
    }

    private fun isInsideBase(x: Float, y: Float): Boolean =
        hypot(x - centerX, y - centerY) <= baseRadius

    private fun moveHandleTo(x: Float, y: Float) {
        offsetX = x - centerX
        offsetY = y - centerY
        constrainHandle()
        reportMovement()
        invalidate()
    }

    private fun endGesture() {
        activePointerId = INVALID_POINTER_ID
        parent?.requestDisallowInterceptTouchEvent(false)
        listener?.onReleased()

        if (autoRecenter) {
            springX.setStartValue(offsetX).start()
            springY.setStartValue(offsetY).start()
        }
    }

    private fun constrainHandle() {
        if (maxOffset <= 0f) return
        when (movementConstraint) {
            MovementConstraint.CIRCLE -> {
                val radial = hypot(offsetX, offsetY)
                if (radial > maxOffset) {
                    offsetX = offsetX / radial * maxOffset
                    offsetY = offsetY / radial * maxOffset
                }
            }

            MovementConstraint.BOX -> {
                offsetX = offsetX.coerceIn(-maxOffset, maxOffset)
                offsetY = offsetY.coerceIn(-maxOffset, maxOffset)
            }
        }
    }

    private fun reportMovement() {
        val current = listener ?: return

        // Only report once the handle has travelled far enough to matter, with one
        // exception: a return to dead centre is always worth reporting, because
        // "stick released, stop the motors" must never be swallowed by the threshold.
        val movedEnough = abs(offsetX - reportedX) >= moveResolution ||
            abs(offsetY - reportedY) >= moveResolution
        val settledAtCenter = offsetX == 0f && offsetY == 0f
        val alreadyReportedCenter = reportedX == 0f && reportedY == 0f
        if (!movedEnough && !(settledAtCenter && !alreadyReportedCenter)) return
        dispatchMoved(current)
    }

    /** Reports the current handle position to [current], unconditionally. */
    private fun dispatchMoved(current: JoystickListener) {
        reportedX = offsetX
        reportedY = offsetY

        val userX = (normalizedX * movementRange).roundToInt()
        val userY = (normalizedY * movementRange).roundToInt()

        when (coordinateSystem) {
            CoordinateSystem.CARTESIAN -> current.onMoved(userX, userY)

            CoordinateSystem.DIFFERENTIAL -> {
                // Mix the axes into left/right track speeds for a tank-steered vehicle.
                val range = movementRange.roundToInt()
                val left = (userY + userX / 4).coerceIn(-range, range)
                val right = (userY - userX / 4).coerceIn(-range, range)
                current.onMoved(left, right)
            }
        }
    }

    // =========================================================================
    // State preservation
    // =========================================================================

    override fun onSaveInstanceState(): Parcelable {
        // Only worth persisting when the stick holds its position across a rotation.
        return Bundle().apply {
            putParcelable(STATE_SUPER, super.onSaveInstanceState())
            putFloat(STATE_OFFSET_X, offsetX)
            putFloat(STATE_OFFSET_Y, offsetY)
        }
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state is Bundle) {
            offsetX = state.getFloat(STATE_OFFSET_X)
            offsetY = state.getFloat(STATE_OFFSET_Y)
            @Suppress("DEPRECATION")
            super.onRestoreInstanceState(state.getParcelable(STATE_SUPER))
            return
        }
        super.onRestoreInstanceState(state)
    }

    override fun onDetachedFromWindow() {
        springX.cancel()
        springY.cancel()
        super.onDetachedFromWindow()
    }

    /** Whether the handle is confined to a circle or a square. */
    public enum class MovementConstraint {
        /** The handle stays within the circular base. */
        CIRCLE,

        /** The handle stays within the square bounding box of the base. */
        BOX,
        ;

        internal companion object {
            fun fromAttr(value: Int): MovementConstraint = if (value == 0) BOX else CIRCLE
        }
    }

    /** How stick position is translated before reaching [JoystickListener.onMoved]. */
    public enum class CoordinateSystem {
        /** X and Y are reported directly. */
        CARTESIAN,

        /**
         * X and Y are mixed into left-track and right-track speeds, for driving a
         * tank-steered robot from a single stick.
         */
        DIFFERENTIAL,
        ;

        internal companion object {
            fun fromAttr(value: Int): CoordinateSystem = if (value == 1) DIFFERENTIAL else CARTESIAN
        }
    }

    private companion object {
        const val INVALID_POINTER_ID = -1
        const val DEFAULT_SIZE_DP = 200f
        const val DEFAULT_HANDLE_RADIUS_RATIO = 0.25f
        const val DEFAULT_MOVEMENT_RANGE = 10f
        const val DEFAULT_MOVE_RESOLUTION = 1f
        const val DEFAULT_BASE_COLOR = 0xFF9E9E9E.toInt()
        const val DEFAULT_HANDLE_COLOR = 0xFF424242.toInt()

        const val STATE_SUPER = "superState"
        const val STATE_OFFSET_X = "offsetX"
        const val STATE_OFFSET_Y = "offsetY"
    }
}
