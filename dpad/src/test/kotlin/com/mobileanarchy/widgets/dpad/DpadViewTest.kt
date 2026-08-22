package com.mobileanarchy.widgets.dpad

import android.os.Looper
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import java.util.concurrent.TimeUnit
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Direction mapping is the whole contract of this widget, so that is what gets tested:
 * every sector, both modes, and the dead zone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DpadViewTest {

    private lateinit var dpad: DpadView
    private val center = 100f

    @Before
    fun setUp() {
        dpad = DpadView(ApplicationProvider.getApplicationContext())
        val spec = MeasureSpec.makeMeasureSpec(SIZE, MeasureSpec.EXACTLY)
        dpad.measure(spec, spec)
        dpad.layout(0, 0, SIZE, SIZE)
    }

    // =========================================================================
    // Eight-way mapping
    // =========================================================================

    @Test
    fun `eight-way mode maps each cardinal direction`() {
        dpad.mode = DpadView.Mode.EIGHT_WAY

        assertThat(dpad.directionFor(center + OFFSET, center)).isEqualTo(DpadView.Direction.RIGHT)
        assertThat(dpad.directionFor(center - OFFSET, center)).isEqualTo(DpadView.Direction.LEFT)
        // Screen Y grows downwards, so "up" is a smaller coordinate.
        assertThat(dpad.directionFor(center, center - OFFSET)).isEqualTo(DpadView.Direction.UP)
        assertThat(dpad.directionFor(center, center + OFFSET)).isEqualTo(DpadView.Direction.DOWN)
    }

    @Test
    fun `eight-way mode maps each diagonal`() {
        dpad.mode = DpadView.Mode.EIGHT_WAY

        assertThat(dpad.directionFor(center + OFFSET, center - OFFSET))
            .isEqualTo(DpadView.Direction.UP_RIGHT)
        assertThat(dpad.directionFor(center - OFFSET, center - OFFSET))
            .isEqualTo(DpadView.Direction.UP_LEFT)
        assertThat(dpad.directionFor(center + OFFSET, center + OFFSET))
            .isEqualTo(DpadView.Direction.DOWN_RIGHT)
        assertThat(dpad.directionFor(center - OFFSET, center + OFFSET))
            .isEqualTo(DpadView.Direction.DOWN_LEFT)
    }

    // =========================================================================
    // Four-way mapping
    // =========================================================================

    @Test
    fun `four-way mode never reports a diagonal`() {
        dpad.mode = DpadView.Mode.FOUR_WAY

        // Sweep the full circle; every result must be a cardinal direction.
        for (degrees in 0 until 360 step 5) {
            val radians = Math.toRadians(degrees.toDouble())
            val x = center + OFFSET * Math.cos(radians).toFloat()
            val y = center - OFFSET * Math.sin(radians).toFloat()
            assertThat(dpad.directionFor(x, y).isDiagonal).isFalse()
        }
    }

    @Test
    fun `four-way mode snaps a diagonal to a neighbouring cardinal`() {
        dpad.mode = DpadView.Mode.FOUR_WAY
        val result = dpad.directionFor(center + OFFSET, center - OFFSET)
        assertThat(result).isAnyOf(DpadView.Direction.UP, DpadView.Direction.RIGHT)
    }

    // =========================================================================
    // Dead zone
    // =========================================================================

    @Test
    fun `a press at dead centre reports NONE`() {
        assertThat(dpad.directionFor(center, center)).isEqualTo(DpadView.Direction.NONE)
    }

    @Test
    fun `a press just outside the dead zone reports a direction`() {
        dpad.deadZoneRatio = 0.2f
        // Radius is 100, so the dead zone ends at 20px.
        assertThat(dpad.directionFor(center + 15f, center)).isEqualTo(DpadView.Direction.NONE)
        assertThat(dpad.directionFor(center + 25f, center)).isEqualTo(DpadView.Direction.RIGHT)
    }

    @Test
    fun `the dead zone ratio is clamped to a sane range`() {
        dpad.deadZoneRatio = 5f
        assertThat(dpad.deadZoneRatio).isAtMost(0.9f)

        dpad.deadZoneRatio = -1f
        assertThat(dpad.deadZoneRatio).isAtLeast(0f)
    }

    // =========================================================================
    // Direction components
    // =========================================================================

    @Test
    fun `direction components describe the compass point`() {
        assertThat(DpadView.Direction.UP.y).isEqualTo(1)
        assertThat(DpadView.Direction.DOWN.y).isEqualTo(-1)
        assertThat(DpadView.Direction.RIGHT.x).isEqualTo(1)
        assertThat(DpadView.Direction.LEFT.x).isEqualTo(-1)
        assertThat(DpadView.Direction.NONE.x).isEqualTo(0)
        assertThat(DpadView.Direction.NONE.y).isEqualTo(0)
    }

    @Test
    fun `exactly four directions are diagonal`() {
        assertThat(DpadView.Direction.entries.count { it.isDiagonal }).isEqualTo(4)
    }

    // =========================================================================
    // Touch behaviour
    // =========================================================================

    @Test
    fun `pressing and releasing notifies the listener both ways`() {
        val seen = mutableListOf<DpadView.Direction>()
        dpad.doOnDirectionChanged { seen += it }

        dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, center + OFFSET, center))
        dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_UP, center + OFFSET, center))

        assertThat(seen).containsExactly(DpadView.Direction.RIGHT, DpadView.Direction.NONE)
            .inOrder()
    }

    @Test
    fun `sliding between arms without lifting reports the new direction`() {
        val seen = mutableListOf<DpadView.Direction>()
        dpad.doOnDirectionChanged { seen += it }

        dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, center + OFFSET, center))
        dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_MOVE, center, center - OFFSET))

        assertThat(seen).containsExactly(DpadView.Direction.RIGHT, DpadView.Direction.UP).inOrder()
    }

    @Test
    fun `holding one direction does not re-notify without repeat enabled`() {
        var callbacks = 0
        dpad.doOnDirectionChanged { callbacks++ }

        dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, center + OFFSET, center))
        repeat(5) {
            dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_MOVE, center + OFFSET, center))
        }

        assertThat(callbacks).isEqualTo(1)
    }

    // =========================================================================
    // Programmatic actuation
    // =========================================================================

    @Test
    fun `actuate presses a direction and notifies the listener by default`() {
        val seen = mutableListOf<DpadView.Direction>()
        dpad.doOnDirectionChanged { seen += it }

        dpad.actuate(DpadView.Direction.UP)

        assertThat(dpad.direction).isEqualTo(DpadView.Direction.UP)
        assertThat(seen).containsExactly(DpadView.Direction.UP)
    }

    @Test
    fun `actuate can change direction silently`() {
        var calls = 0
        dpad.doOnDirectionChanged { calls++ }

        dpad.actuate(DpadView.Direction.RIGHT, notifyListener = false)

        assertThat(dpad.direction).isEqualTo(DpadView.Direction.RIGHT)
        assertThat(calls).isEqualTo(0)
    }

    @Test
    fun `a silent actuate does not schedule auto-repeat`() {
        dpad.repeatIntervalMs = 50
        dpad.repeatDelayMs = 10
        var calls = 0
        dpad.doOnDirectionChanged { calls++ }

        dpad.actuate(DpadView.Direction.UP, notifyListener = false)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)

        assertThat(calls).isEqualTo(0)
    }

    @Test
    fun `release returns the pad to NONE`() {
        dpad.actuate(DpadView.Direction.LEFT)

        dpad.release()

        assertThat(dpad.direction).isEqualTo(DpadView.Direction.NONE)
    }

    @Test
    fun `actuate is ignored while a real touch is in progress`() {
        dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, center + OFFSET, center))
        dpad.actuate(DpadView.Direction.LEFT)

        // The touch's direction wins; the actuate() call had no effect.
        assertThat(dpad.direction).isEqualTo(DpadView.Direction.RIGHT)
    }

    @Test
    fun `a real touch takes over immediately from a programmatic direction`() {
        dpad.actuate(DpadView.Direction.LEFT)
        assertThat(dpad.direction).isEqualTo(DpadView.Direction.LEFT)

        dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, center + OFFSET, center))

        assertThat(dpad.direction).isEqualTo(DpadView.Direction.RIGHT)
    }

    @Test
    fun `release is ignored while a real touch is in progress`() {
        dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, center + OFFSET, center))

        dpad.release()

        assertThat(dpad.direction).isEqualTo(DpadView.Direction.RIGHT)
    }

    @Test
    fun `a disabled pad ignores touches`() {
        dpad.isEnabled = false
        val handled =
            dpad.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, center + OFFSET, center))

        assertThat(handled).isFalse()
        assertThat(dpad.direction).isEqualTo(DpadView.Direction.NONE)
    }

    private fun motionEvent(action: Int, x: Float, y: Float): MotionEvent =
        MotionEvent.obtain(0L, 0L, action, x, y, 0)

    private companion object {
        const val SIZE = 200
        const val OFFSET = 60f
    }
}
