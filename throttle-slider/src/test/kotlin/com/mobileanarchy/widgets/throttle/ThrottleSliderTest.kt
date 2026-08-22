package com.mobileanarchy.widgets.throttle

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
 * Range clamping and detent maths — the parts a control loop depends on being exact.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThrottleSliderTest {

    private lateinit var throttle: ThrottleSlider

    @Before
    fun setUp() {
        throttle = ThrottleSlider(ApplicationProvider.getApplicationContext())
        throttle.measure(
            MeasureSpec.makeMeasureSpec(120, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(480, MeasureSpec.EXACTLY),
        )
        throttle.layout(0, 0, 120, 480)
    }

    // =========================================================================
    // Range
    // =========================================================================

    @Test
    fun `a unipolar slider starts at zero and cannot go negative`() {
        assertThat(throttle.value).isEqualTo(0f)

        throttle.value = -0.5f
        assertThat(throttle.value).isEqualTo(0f)
    }

    @Test
    fun `a unipolar slider clamps above one`() {
        throttle.value = 3f
        assertThat(throttle.value).isEqualTo(1f)
    }

    @Test
    fun `a bipolar slider accepts negative values`() {
        throttle.bipolar = true
        throttle.value = -0.75f
        assertThat(throttle.value).isWithin(TOLERANCE).of(-0.75f)
    }

    @Test
    fun `a bipolar slider clamps at minus one`() {
        throttle.bipolar = true
        throttle.value = -4f
        assertThat(throttle.value).isEqualTo(-1f)
    }

    @Test
    fun `switching from bipolar to unipolar lifts a negative value to zero`() {
        throttle.bipolar = true
        throttle.value = -0.5f

        throttle.bipolar = false

        // A unipolar slider has no way to represent reverse, so it must not keep pretending.
        assertThat(throttle.value).isEqualTo(0f)
    }

    // =========================================================================
    // Listener
    // =========================================================================

    @Test
    fun `setting the value notifies the listener`() {
        val values = mutableListOf<Float>()
        throttle.doOnValueChanged { values += it }

        throttle.value = 0.4f

        assertThat(values).containsExactly(0.4f)
    }

    @Test
    fun `setting the same value again does not re-notify`() {
        throttle.value = 0.4f
        var callbacks = 0
        throttle.doOnValueChanged { callbacks++ }

        throttle.value = 0.4f

        assertThat(callbacks).isEqualTo(0)
    }

    @Test
    fun `a programmatic change is reported as not from the user`() {
        var fromUser = true
        throttle.onValueChangedListener =
            ThrottleSlider.OnValueChangedListener { _, user -> fromUser = user }

        throttle.value = 0.5f

        assertThat(fromUser).isFalse()
    }

    // =========================================================================
    // Detents
    // =========================================================================

    @Test
    fun `a continuous unipolar slider has no detents`() {
        assertThat(throttle.detentValues()).isEmpty()
    }

    @Test
    fun `a continuous bipolar slider has a single centre notch`() {
        throttle.bipolar = true
        assertThat(throttle.detentValues()).containsExactly(0f)
    }

    @Test
    fun `detents span the full range inclusive of both ends`() {
        throttle.detentCount = 5
        val detents = throttle.detentValues()

        assertThat(detents).hasSize(5)
        assertThat(detents.first()).isWithin(TOLERANCE).of(0f)
        assertThat(detents.last()).isWithin(TOLERANCE).of(1f)
        assertThat(detents).isInOrder()
    }

    @Test
    fun `bipolar detents span minus one to one`() {
        throttle.bipolar = true
        throttle.detentCount = 3
        val detents = throttle.detentValues()

        assertThat(detents).hasSize(3)
        assertThat(detents[0]).isWithin(TOLERANCE).of(-1f)
        assertThat(detents[1]).isWithin(TOLERANCE).of(0f)
        assertThat(detents[2]).isWithin(TOLERANCE).of(1f)
    }

    @Test
    fun `snapping picks the nearest detent`() {
        throttle.detentCount = 5 // 0, 0.25, 0.5, 0.75, 1
        assertThat(throttle.snapToDetent(0.27f)).isWithin(TOLERANCE).of(0.25f)
        assertThat(throttle.snapToDetent(0.70f)).isWithin(TOLERANCE).of(0.75f)
        // Just past the midpoint between two detents, so it falls to the lower one.
        assertThat(throttle.snapToDetent(0.62f)).isWithin(TOLERANCE).of(0.5f)
        assertThat(throttle.snapToDetent(0.99f)).isWithin(TOLERANCE).of(1f)
    }

    @Test
    fun `a centre notch catches nearby values without quantising the range`() {
        throttle.bipolar = true // Centre notch only, no detentCount.

        // Close to centre: caught.
        assertThat(throttle.snapToDetent(0.02f)).isEqualTo(0f)
        // Far from centre: left exactly where it was.
        assertThat(throttle.snapToDetent(0.6f)).isWithin(TOLERANCE).of(0.6f)
    }

    @Test
    fun `a continuous slider leaves values untouched`() {
        assertThat(throttle.snapToDetent(0.371f)).isWithin(TOLERANCE).of(0.371f)
    }

    @Test
    fun `a negative detent count is treated as none`() {
        throttle.detentCount = -3
        assertThat(throttle.detentCount).isEqualTo(0)
    }

    // =========================================================================
    // Programmatic actuation
    // =========================================================================

    @Test
    fun `actuate moves the handle and notifies the listener by default`() {
        val values = mutableListOf<Float>()
        throttle.doOnValueChanged { values += it }

        throttle.actuate(0.6f)

        assertThat(throttle.value).isWithin(TOLERANCE).of(0.6f)
        assertThat(values).containsExactly(0.6f)
    }

    @Test
    fun `actuate reports fromUser as false, matching a programmatic change`() {
        var fromUser = true
        throttle.onValueChangedListener =
            ThrottleSlider.OnValueChangedListener { _, user -> fromUser = user }

        throttle.actuate(0.5f)

        assertThat(fromUser).isFalse()
    }

    @Test
    fun `actuate snaps to the nearest detent like a touch would`() {
        throttle.detentCount = 5 // 0, 0.25, 0.5, 0.75, 1

        throttle.actuate(0.6f)

        assertThat(throttle.value).isWithin(TOLERANCE).of(0.5f)
    }

    @Test
    fun `actuate can move the handle silently`() {
        var calls = 0
        throttle.doOnValueChanged { calls++ }

        throttle.actuate(0.6f, notifyListener = false)

        assertThat(throttle.value).isWithin(TOLERANCE).of(0.6f)
        assertThat(calls).isEqualTo(0)
    }

    @Test
    fun `release is a no-op without returnToZeroOnRelease, matching a real release`() {
        throttle.actuate(0.6f)

        throttle.release()

        assertThat(throttle.value).isWithin(TOLERANCE).of(0.6f)
    }

    @Test
    fun `release springs back to zero when returnToZeroOnRelease is set`() {
        throttle.returnToZeroOnRelease = true
        throttle.actuate(0.6f)

        throttle.release()

        // The spring animates rather than snapping, so the value has started moving but has
        // not yet reached zero at the instant release() returns.
        assertThat(throttle.value).isGreaterThan(0f)
    }

    @Test
    fun `a silent release with returnToZeroOnRelease jumps straight to zero`() {
        throttle.returnToZeroOnRelease = true
        throttle.actuate(0.6f)
        var calls = 0
        throttle.doOnValueChanged { calls++ }

        throttle.release(notifyListener = false)

        assertThat(throttle.value).isEqualTo(0f)
        assertThat(calls).isEqualTo(0)
    }

    @Test
    fun `actuate is ignored while the slider is being dragged`() {
        throttle.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, 60f, 240f))
        val draggedValue = throttle.value

        throttle.actuate(0f)

        // The drag's value wins; the actuate() call had no effect.
        assertThat(throttle.value).isWithin(TOLERANCE).of(draggedValue)
    }

    @Test
    fun `release is ignored while the slider is being dragged`() {
        throttle.returnToZeroOnRelease = true
        throttle.dispatchTouchEvent(motionEvent(MotionEvent.ACTION_DOWN, 60f, 240f))
        val draggedValue = throttle.value

        throttle.release()

        assertThat(throttle.value).isWithin(TOLERANCE).of(draggedValue)
    }

    private fun motionEvent(action: Int, x: Float, y: Float): MotionEvent =
        MotionEvent.obtain(0L, 0L, action, x, y, 0)

    private companion object {
        const val TOLERANCE = 0.0001f
    }
}
