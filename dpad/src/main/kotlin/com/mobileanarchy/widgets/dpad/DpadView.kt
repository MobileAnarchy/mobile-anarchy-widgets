package com.mobileanarchy.widgets.dpad

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.withStyledAttributes
import androidx.core.graphics.withClip
import com.mobileanarchy.widgets.core.dpToPx
import com.mobileanarchy.widgets.core.neutralSurfaceColor
import com.mobileanarchy.widgets.core.themeColor
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * An on-screen directional pad: discrete input, unlike [com.mobileanarchy.widgets.joystick.JoystickView]'s
 * analog output.
 *
 * Emulator front-ends, retro-style games and step-wise robot control all want "the user is
 * pressing up-left", not "the stick is 0.7 deflected at 135 degrees". This reports the
 * former, with optional key repeat while a direction is held.
 *
 * ```
 * dpad.doOnDirectionChanged { direction ->
 *     player.move(direction)   // Direction.NONE when released
 * }
 * ```
 *
 * The pad can also be driven from code with [actuate] and [release] — useful for demos,
 * tutorials, replaying a recorded input, or testing — without needing a real touch.
 */
public class DpadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    /** The eight compass directions, plus [NONE] for "nothing pressed". */
    public enum class Direction(
        /** Horizontal component: -1 left, 0 none, 1 right. */
        public val x: Int,
        /** Vertical component: -1 down, 0 none, 1 up. */
        public val y: Int,
    ) {
        NONE(0, 0),
        UP(0, 1),
        UP_RIGHT(1, 1),
        RIGHT(1, 0),
        DOWN_RIGHT(1, -1),
        DOWN(0, -1),
        DOWN_LEFT(-1, -1),
        LEFT(-1, 0),
        UP_LEFT(-1, 1),
        ;

        /** True for the four diagonals. */
        public val isDiagonal: Boolean get() = x != 0 && y != 0
    }

    /** How many distinct directions the pad reports. */
    public enum class Mode {
        /** Only up, down, left and right. Diagonals snap to the nearest of the four. */
        FOUR_WAY,

        /** All eight compass directions. */
        EIGHT_WAY,
        ;

        internal companion object {
            fun fromAttr(value: Int): Mode = if (value == 0) FOUR_WAY else EIGHT_WAY
        }
    }

    /** Receives direction changes. */
    public fun interface OnDirectionChangedListener {
        /** Called when the pressed direction changes, including to [Direction.NONE]. */
        public fun onDirectionChanged(direction: Direction)
    }

    // =========================================================================
    // Configuration
    // =========================================================================

    /** Whether the pad reports four or eight directions. */
    public var mode: Mode = Mode.EIGHT_WAY

    /** Colour of the pad body. */
    public var padColor: Int = 0
        set(value) {
            field = value
            padPaint.color = value
            invalidate()
        }

    /** Colour of the currently pressed arm. */
    public var pressedColor: Int = 0
        set(value) {
            field = value
            pressedPaint.color = value
            invalidate()
        }

    /** Whether pressing a direction fires a haptic tick. */
    public var hapticFeedbackOnPress: Boolean = true

    /**
     * When greater than zero, the listener is re-notified every this many milliseconds
     * while a direction is held — the auto-repeat a held arrow key gives you.
     */
    public var repeatIntervalMs: Long = 0L

    /** Delay before the first repeat fires. Ignored when [repeatIntervalMs] is zero. */
    public var repeatDelayMs: Long = DEFAULT_REPEAT_DELAY_MS

    /**
     * Fraction of the pad's radius treated as a dead zone at the centre. A press inside it
     * reports [Direction.NONE], which stops a thumb resting dead centre from picking an
     * arbitrary direction.
     */
    public var deadZoneRatio: Float = DEFAULT_DEAD_ZONE_RATIO
        set(value) {
            field = value.coerceIn(0f, 0.9f)
        }

    /** Set to be notified of direction changes. */
    public var onDirectionChangedListener: OnDirectionChangedListener? = null

    /** The direction currently held, or [Direction.NONE]. */
    public var direction: Direction = Direction.NONE
        private set

    // =========================================================================
    // Internals
    // =========================================================================

    private val padPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private var centerX = 0f
    private var centerY = 0f
    private var radius = 0f
    private var armWidth = 0f

    private val padPath = Path()
    private val armRect = RectF()
    private var activePointerId = INVALID_POINTER_ID

    private val repeatRunnable = object : Runnable {
        override fun run() {
            if (direction == Direction.NONE) return
            onDirectionChangedListener?.onDirectionChanged(direction)
            if (repeatIntervalMs > 0) postDelayed(this, repeatIntervalMs)
        }
    }

    init {
        isFocusable = true
        // The body is inert, so it takes a neutral; the held arm is the feedback, so it
        // takes the app's primary colour.
        padColor = context.neutralSurfaceColor()
        pressedColor = context.themeColor(
            androidx.appcompat.R.attr.colorPrimary,
            DEFAULT_PRESSED_COLOR,
        )

        if (contentDescription == null) {
            contentDescription = context.getString(R.string.maw_dpad_content_description)
        }

        context.withStyledAttributes(attrs, R.styleable.DpadView, defStyleAttr, 0) {
            mode = Mode.fromAttr(getInt(R.styleable.DpadView_dpad_mode, 1))
            padColor = getColor(R.styleable.DpadView_dpad_padColor, padColor)
            pressedColor = getColor(R.styleable.DpadView_dpad_pressedColor, pressedColor)
            hapticFeedbackOnPress = getBoolean(R.styleable.DpadView_dpad_hapticFeedback, true)
            repeatIntervalMs =
                getInt(R.styleable.DpadView_dpad_repeatInterval, 0).toLong()
            repeatDelayMs = getInt(
                R.styleable.DpadView_dpad_repeatDelay,
                DEFAULT_REPEAT_DELAY_MS.toInt(),
            ).toLong()
            deadZoneRatio =
                getFloat(R.styleable.DpadView_dpad_deadZoneRatio, DEFAULT_DEAD_ZONE_RATIO)
        }
    }

    /** Convenience for the common case of only caring about the direction. */
    public fun doOnDirectionChanged(action: (Direction) -> Unit) {
        onDirectionChangedListener = OnDirectionChangedListener(action)
    }

    // =========================================================================
    // Programmatic actuation
    // =========================================================================

    /**
     * Presses [direction] as though a finger had landed on that arm. This is the
     * programmatic counterpart to touch input: driving a demo, replaying a recorded input,
     * or exercising a control loop from a test all need to press the pad without a real
     * finger on the glass.
     *
     * When [notifyListener] is true (the default), this behaves exactly like a real press:
     * [onDirectionChangedListener] fires, a haptic tick plays (if [hapticFeedbackOnPress] is
     * set), and auto-repeat starts (if [repeatIntervalMs] is set). Pass false to change the
     * pressed direction silently — for example when restoring a previous state rather than
     * reacting to it; no listener call, haptic or repeat follows.
     *
     * **Interaction with real touch, by design:** this call is ignored while a real finger
     * is on the pad, so it can never fight the user for it. Conversely, if the user touches
     * the pad while it is sitting in a programmatically pressed direction, the touch takes
     * over immediately and drives the pad as normal — a real finger always wins.
     */
    @JvmOverloads
    public fun actuate(direction: Direction, notifyListener: Boolean = true): Unit {
        if (activePointerId != INVALID_POINTER_ID) return
        updateDirection(direction, notifyListener)
    }

    /**
     * Releases a programmatic press, exactly as though a finger had lifted off the pad.
     * Equivalent to `actuate(Direction.NONE, notifyListener)`.
     *
     * Ignored while a real touch is in progress: see [actuate] for why real touch always
     * wins.
     */
    @JvmOverloads
    public fun release(notifyListener: Boolean = true): Unit = actuate(Direction.NONE, notifyListener)

    // =========================================================================
    // Measurement
    // =========================================================================

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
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
        val availableWidth = w - paddingLeft - paddingRight
        val availableHeight = h - paddingTop - paddingBottom
        centerX = paddingLeft + availableWidth / 2f
        centerY = paddingTop + availableHeight / 2f
        radius = min(availableWidth, availableHeight) / 2f
        armWidth = radius * ARM_WIDTH_RATIO
        rebuildPadPath()
    }

    /**
     * Builds the plus-shaped body once per size change rather than once per frame.
     *
     * The two arms are rounded rectangles, so the four outer tips are soft while the inner
     * corners stay square where the arms meet — which is what a physical d-pad looks like.
     */
    private fun rebuildPadPath() {
        padPath.reset()
        val half = armWidth / 2f
        val corner = armWidth * ARM_CORNER_RATIO
        padPath.addRoundRect(
            centerX - radius, centerY - half, centerX + radius, centerY + half,
            corner, corner, Path.Direction.CW,
        )
        padPath.addRoundRect(
            centerX - half, centerY - radius, centerX + half, centerY + radius,
            corner, corner, Path.Direction.CW,
        )
    }

    // =========================================================================
    // Drawing
    // =========================================================================

    override fun onDraw(canvas: Canvas) {
        canvas.drawPath(padPath, padPaint)

        val current = direction
        if (current == Direction.NONE) return

        // Clip to the pad so the highlight picks up the body's rounded tips exactly,
        // rather than trying to match them with a second set of rounded rectangles.
        canvas.withClip(padPath) {
            if (current.x != 0) drawHorizontalArm(this, current.x)
            if (current.y != 0) drawVerticalArm(this, current.y)
        }
    }

    private fun drawHorizontalArm(canvas: Canvas, x: Int) {
        val half = armWidth / 2f
        armRect.set(
            if (x > 0) centerX else centerX - radius,
            centerY - half,
            if (x > 0) centerX + radius else centerX,
            centerY + half,
        )
        canvas.drawRect(armRect, pressedPaint)
    }

    private fun drawVerticalArm(canvas: Canvas, y: Int) {
        val half = armWidth / 2f
        // Positive y means up, which is a smaller screen coordinate.
        armRect.set(
            centerX - half,
            if (y > 0) centerY - radius else centerY,
            centerX + half,
            if (y > 0) centerY else centerY + radius,
        )
        canvas.drawRect(armRect, pressedPaint)
    }

    // =========================================================================
    // Touch
    // =========================================================================

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (activePointerId != INVALID_POINTER_ID) return false
                val index = event.actionIndex
                if (!isInsidePad(event.getX(index), event.getY(index))) return false

                activePointerId = event.getPointerId(index)
                parent?.requestDisallowInterceptTouchEvent(true)
                updateDirection(directionFor(event.getX(index), event.getY(index)))
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointerId)
                if (index < 0) return false
                // Sliding between arms without lifting is expected on a d-pad.
                updateDirection(directionFor(event.getX(index), event.getY(index)))
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) != activePointerId) return false
                releaseTouch()
                // Lifting off an arm is a completed press, so route it through
                // performClick() for accessibility services.
                performClick()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                releaseTouch()
                return true
            }
        }
        return false
    }

    /**
     * The pad's meaningful output is [onDirectionChangedListener]; this exists so the
     * accessibility contract for a view that consumes touch events is satisfied explicitly.
     */
    override fun performClick(): Boolean = super.performClick()

    /** Ends a real touch. Named apart from the public [release] to avoid a JVM signature clash. */
    private fun releaseTouch() {
        activePointerId = INVALID_POINTER_ID
        parent?.requestDisallowInterceptTouchEvent(false)
        updateDirection(Direction.NONE)
    }

    private fun isInsidePad(x: Float, y: Float): Boolean =
        hypot(x - centerX, y - centerY) <= radius

    /** Maps a touch point to a direction, honouring [mode] and [deadZoneRatio]. */
    internal fun directionFor(x: Float, y: Float): Direction {
        val dx = x - centerX
        // Flip so positive y means up, matching Direction's convention.
        val dy = -(y - centerY)

        if (radius <= 0f) return Direction.NONE
        if (hypot(dx, dy) < radius * deadZoneRatio) return Direction.NONE

        val degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        val normalized = if (degrees < 0) degrees + 360.0 else degrees

        return when (mode) {
            // Four 90-degree quadrants centred on each axis.
            Mode.FOUR_WAY -> when (((normalized + 45.0) / 90.0).toInt() % 4) {
                0 -> Direction.RIGHT
                1 -> Direction.UP
                2 -> Direction.LEFT
                else -> Direction.DOWN
            }

            // Eight 45-degree sectors centred on each compass point.
            Mode.EIGHT_WAY -> when (((normalized + 22.5) / 45.0).toInt() % 8) {
                0 -> Direction.RIGHT
                1 -> Direction.UP_RIGHT
                2 -> Direction.UP
                3 -> Direction.UP_LEFT
                4 -> Direction.LEFT
                5 -> Direction.DOWN_LEFT
                6 -> Direction.DOWN
                else -> Direction.DOWN_RIGHT
            }
        }
    }

    private fun updateDirection(next: Direction, notifyListener: Boolean = true) {
        if (next == direction) return
        direction = next
        invalidate()

        removeCallbacks(repeatRunnable)
        if (!notifyListener) return
        onDirectionChangedListener?.onDirectionChanged(next)

        if (next == Direction.NONE) return

        if (hapticFeedbackOnPress) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
        if (repeatIntervalMs > 0) {
            postDelayed(repeatRunnable, repeatDelayMs)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(repeatRunnable)
        super.onDetachedFromWindow()
    }

    // =========================================================================
    // Keyboard and game controller support
    // =========================================================================

    /**
     * Mirrors a hardware d-pad or arrow keys onto the on-screen one, so a physical
     * controller and the touch pad drive the same listener.
     */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        val pressed = directionForKey(keyCode) ?: return super.onKeyDown(keyCode, event)
        updateDirection(pressed)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (directionForKey(keyCode) == null) return super.onKeyUp(keyCode, event)
        updateDirection(Direction.NONE)
        return true
    }

    private fun directionForKey(keyCode: Int): Direction? = when (keyCode) {
        android.view.KeyEvent.KEYCODE_DPAD_UP -> Direction.UP
        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> Direction.DOWN
        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> Direction.LEFT
        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> Direction.RIGHT
        android.view.KeyEvent.KEYCODE_DPAD_UP_LEFT -> Direction.UP_LEFT
        android.view.KeyEvent.KEYCODE_DPAD_UP_RIGHT -> Direction.UP_RIGHT
        android.view.KeyEvent.KEYCODE_DPAD_DOWN_LEFT -> Direction.DOWN_LEFT
        android.view.KeyEvent.KEYCODE_DPAD_DOWN_RIGHT -> Direction.DOWN_RIGHT
        else -> null
    }

    private companion object {
        const val INVALID_POINTER_ID = -1
        const val DEFAULT_SIZE_DP = 160f
        const val ARM_WIDTH_RATIO = 0.62f
        const val ARM_CORNER_RATIO = 0.22f
        const val DEFAULT_DEAD_ZONE_RATIO = 0.18f
        const val DEFAULT_REPEAT_DELAY_MS = 400L
        const val DEFAULT_PAD_COLOR = 0xFF616161.toInt()
        const val DEFAULT_PRESSED_COLOR = 0xFFFF6B35.toInt()
    }
}
