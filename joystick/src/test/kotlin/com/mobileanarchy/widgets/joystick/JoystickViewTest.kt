package com.mobileanarchy.widgets.joystick

import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Covers the coordinate maths and the touch contract — the parts a consumer's control
 * loop actually depends on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JoystickViewTest {

    private lateinit var joystick: JoystickView

    /** With a 200px view: base radius 100, handle radius 25, so the handle travels 75px. */
    private val center = 100f
    private val maxOffset = 75f

    @Before
    fun setUp() {
        joystick = JoystickView(ApplicationProvider.getApplicationContext())
        joystick.autoRecenter = false // Keep the handle still so assertions are stable.
        val spec = MeasureSpec.makeMeasureSpec(SIZE, MeasureSpec.EXACTLY)
        joystick.measure(spec, spec)
        joystick.layout(0, 0, SIZE, SIZE)
    }

    @Test
    fun `starts centred`() {
        assertThat(joystick.normalizedX).isEqualTo(0f)
        assertThat(joystick.normalizedY).isEqualTo(0f)
        assertThat(joystick.distance).isEqualTo(0f)
    }

    @Test
    fun `pushing fully right reports maximum positive X`() {
        touchAt(center + maxOffset, center)
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(1f)
        assertThat(joystick.normalizedY).isWithin(TOLERANCE).of(0f)
    }

    @Test
    fun `pushing up reports positive Y by default`() {
        // Screen coordinates run downwards, so "up" is a smaller Y. invertYAxis (on by
        // default) is what turns that into the positive value a control scheme expects.
        touchAt(center, center - maxOffset)
        assertThat(joystick.normalizedY).isWithin(TOLERANCE).of(1f)
    }

    @Test
    fun `disabling invertYAxis reports raw screen direction`() {
        joystick.invertYAxis = false
        touchAt(center, center - maxOffset)
        assertThat(joystick.normalizedY).isWithin(TOLERANCE).of(-1f)
    }

    @Test
    fun `circle constraint clamps diagonal travel to the base radius`() {
        joystick.movementConstraint = JoystickView.MovementConstraint.CIRCLE
        touchAt(center + SIZE, center + SIZE) // Way outside the view.
        assertThat(joystick.distance).isWithin(TOLERANCE).of(1f)
        // On a circle both axes share the budget, so neither can reach full deflection.
        assertThat(joystick.normalizedX).isLessThan(1f)
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(HALF_ROOT_TWO)
    }

    @Test
    fun `box constraint allows both axes to reach full deflection at once`() {
        joystick.movementConstraint = JoystickView.MovementConstraint.BOX
        touchAt(center + SIZE, center + SIZE)
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(1f)
        assertThat(joystick.normalizedY).isWithin(TOLERANCE).of(-1f)
    }

    @Test
    fun `angle is reported anticlockwise from the right`() {
        touchAt(center + maxOffset, center)
        assertThat(joystick.angleDegrees).isWithin(ANGLE_TOLERANCE).of(0f)

        touchAt(center, center - maxOffset)
        assertThat(joystick.angleDegrees).isWithin(ANGLE_TOLERANCE).of(90f)

        touchAt(center - maxOffset, center)
        assertThat(joystick.angleDegrees).isWithin(ANGLE_TOLERANCE).of(180f)
    }

    @Test
    fun `movement is reported in user coordinates scaled by movementRange`() {
        joystick.movementRange = 100f
        var reportedX = 0
        var reportedY = 0
        joystick.doOnMoved { x, y ->
            reportedX = x
            reportedY = y
        }

        touchAt(center + maxOffset, center)

        assertThat(reportedX).isEqualTo(100)
        assertThat(reportedY).isEqualTo(0)
    }

    @Test
    fun `a touch outside the base is ignored so it can fall through to the view behind`() {
        val handled = joystick.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, 5f, 5f))
        assertThat(handled).isFalse()
        assertThat(joystick.distance).isEqualTo(0f)
    }

    @Test
    fun `release notifies the listener`() {
        var released = false
        joystick.listener = object : JoystickView.JoystickListener {
            override fun onReleased() {
                released = true
            }
        }

        touchAt(center + maxOffset, center)
        joystick.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_UP, center + maxOffset, center))

        assertThat(released).isTrue()
    }

    @Test
    fun `resetPosition returns the handle to the centre`() {
        touchAt(center + maxOffset, center)
        assertThat(joystick.distance).isGreaterThan(0f)

        joystick.resetPosition()

        assertThat(joystick.distance).isEqualTo(0f)
    }

    // =========================================================================
    // Programmatic actuation
    // =========================================================================

    @Test
    fun `actuate moves the handle using the normalized convention`() {
        joystick.actuate(1f, 0f)
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(1f)
        assertThat(joystick.normalizedY).isWithin(TOLERANCE).of(0f)
    }

    @Test
    fun `actuate positions the handle using the same physical direction as a touch`() {
        // "Up" is a smaller screen Y, so a real touch there and actuate(0, 1) — normalized
        // "up" per invertYAxis's default — must land on the same physical spot.
        touchAt(center, center - maxOffset)
        val fromTouch = joystick.normalizedY

        joystick.actuate(0f, 1f)

        assertThat(joystick.normalizedY).isWithin(TOLERANCE).of(fromTouch)
    }

    @Test
    fun `actuate clamps out-of-range values`() {
        joystick.movementConstraint = JoystickView.MovementConstraint.BOX
        joystick.actuate(5f, -5f)
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(1f)
        assertThat(joystick.normalizedY).isWithin(TOLERANCE).of(-1f)
    }

    @Test
    fun `actuate respects the circle constraint like a touch would`() {
        joystick.movementConstraint = JoystickView.MovementConstraint.CIRCLE
        joystick.actuate(1f, 1f)
        assertThat(joystick.distance).isWithin(TOLERANCE).of(1f)
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(HALF_ROOT_TWO)
    }

    @Test
    fun `actuate notifies the listener by default`() {
        var reportedX = 0
        joystick.doOnMoved { x, _ -> reportedX = x }
        joystick.movementRange = 100f

        joystick.actuate(1f, 0f)

        assertThat(reportedX).isEqualTo(100)
    }

    @Test
    fun `actuate can move the handle silently`() {
        var calls = 0
        joystick.doOnMoved { _, _ -> calls++ }

        joystick.actuate(1f, 0f, notifyListener = false)

        assertThat(calls).isEqualTo(0)
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(1f)
    }

    @Test
    fun `actuate is ignored while a real touch is in progress`() {
        touchAt(center + maxOffset, center)
        joystick.actuate(-1f, 0f)

        // The touch position wins; the actuate() call had no effect.
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(1f)
    }

    @Test
    fun `a real touch takes over immediately from a programmatic position`() {
        joystick.actuate(-1f, 0f)
        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(-1f)

        touchAt(center + maxOffset, center)

        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(1f)
    }

    @Test
    fun `release fires onReleased and starts a spring back to centre when autoRecenter is set`() {
        joystick.autoRecenter = true
        var released = false
        joystick.listener = object : JoystickView.JoystickListener {
            override fun onReleased() {
                released = true
            }
        }
        joystick.actuate(1f, 0f)

        joystick.release()

        assertThat(released).isTrue()
        // Unlike resetPosition(), release() animates back rather than snapping instantly,
        // so immediately after the call the handle has not yet reached centre.
        assertThat(joystick.distance).isGreaterThan(0f)
    }

    @Test
    fun `release honours autoRecenter false by leaving the handle in place`() {
        joystick.autoRecenter = false
        joystick.actuate(1f, 0f)

        joystick.release()

        assertThat(joystick.normalizedX).isWithin(TOLERANCE).of(1f)
    }

    @Test
    fun `a silent release fires no callbacks`() {
        joystick.autoRecenter = false
        var released = false
        var moved = false
        joystick.listener = object : JoystickView.JoystickListener {
            override fun onReleased() {
                released = true
            }

            override fun onMoved(x: Int, y: Int) {
                moved = true
            }
        }
        joystick.actuate(1f, 0f, notifyListener = false)

        joystick.release(notifyListener = false)

        assertThat(released).isFalse()
        assertThat(moved).isFalse()
    }

    @Test
    fun `release is ignored while a real touch is in progress`() {
        touchAt(center + maxOffset, center)
        var released = false
        joystick.listener = object : JoystickView.JoystickListener {
            override fun onReleased() {
                released = true
            }
        }

        joystick.release()

        assertThat(released).isFalse()
    }

    @Test
    fun `a disabled joystick ignores touches`() {
        joystick.isEnabled = false
        val handled = joystick.dispatchTouchEvent(
            motionEvent(MotionEvent.ACTION_DOWN, center + maxOffset, center),
        )
        assertThat(handled).isFalse()
        assertThat(joystick.distance).isEqualTo(0f)
    }

    private fun touchAt(x: Float, y: Float) {
        joystick.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, center, center))
        joystick.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_MOVE, x, y))
    }

    private fun motionEvent(action: Int, x: Float, y: Float): MotionEvent =
        MotionEvent.obtain(0L, 0L, action, x, y, 0)

    private companion object {
        const val SIZE = 200
        const val TOLERANCE = 0.001f
        const val ANGLE_TOLERANCE = 0.1f
        const val HALF_ROOT_TWO = 0.7071f
    }
}
