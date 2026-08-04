package com.mobileanarchy.widgets.edittext

import android.app.Activity
import android.os.Looper
import android.widget.FrameLayout
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/**
 * The debounce contract, plus the leak fix: a pending callback must not survive detach.
 *
 * The field is attached to a real Activity rather than constructed loose, because
 * `View.postDelayed` queues rather than posts until a view has a window — so a detached
 * view would never fire and the tests would prove nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThresholdEditTextTest {

    private lateinit var controller: ActivityController<Activity>
    private lateinit var container: FrameLayout
    private lateinit var field: ThresholdEditText
    private val fired = mutableListOf<String>()

    @Before
    fun setUp() {
        controller = Robolectric.buildActivity(Activity::class.java)
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        controller.setup()

        container = FrameLayout(activity)
        activity.setContentView(container)

        field = ThresholdEditText(activity).apply {
            threshold = THRESHOLD_MS
            doOnThresholdTextChanged { fired += it.toString() }
        }
        container.addView(field)
    }

    @After
    fun tearDown() {
        controller.close()
    }

    @Test
    fun `nothing fires before the threshold elapses`() {
        field.setText("cat")
        advanceBy(THRESHOLD_MS - 50)
        assertThat(fired).isEmpty()
    }

    @Test
    fun `the callback fires once the user pauses`() {
        field.setText("cat")
        advanceBy(THRESHOLD_MS)
        assertThat(fired).containsExactly("cat")
    }

    @Test
    fun `rapid typing collapses into a single callback`() {
        // The point of the widget: three keystrokes inside the window, one callback.
        field.setText("c")
        advanceBy(50)
        field.setText("ca")
        advanceBy(50)
        field.setText("cat")
        advanceBy(THRESHOLD_MS)

        assertThat(fired).containsExactly("cat")
    }

    @Test
    fun `clearing the field fires immediately by default`() {
        field.setText("cat")
        advanceBy(THRESHOLD_MS)
        fired.clear()

        field.setText("")

        // No time advanced: an emptied search box should reset results at once.
        assertThat(fired).containsExactly("")
    }

    @Test
    fun `clearing waits out the threshold when the immediate behaviour is off`() {
        field.fireImmediatelyWhenEmpty = false
        field.setText("cat")
        advanceBy(THRESHOLD_MS)
        fired.clear()

        field.setText("")
        assertThat(fired).isEmpty()

        advanceBy(THRESHOLD_MS)
        assertThat(fired).containsExactly("")
    }

    @Test
    fun `flush fires straight away without waiting`() {
        field.setText("cat")
        field.flush()
        assertThat(fired).containsExactly("cat")
    }

    @Test
    fun `cancelPending drops the queued callback`() {
        field.setText("cat")
        field.cancelPending()
        advanceBy(THRESHOLD_MS * 2)
        assertThat(fired).isEmpty()
    }

    @Test
    fun `detaching cancels a pending callback`() {
        // 1.x posted to a Handler and never removed the callback, so a keystroke
        // immediately before the host was destroyed still delivered into it.
        field.setText("cat")
        container.removeView(field) // The real detach path.
        advanceBy(THRESHOLD_MS * 2)

        assertThat(fired).isEmpty()
    }

    private fun advanceBy(millis: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)
    }

    private companion object {
        const val THRESHOLD_MS = 400L
    }
}
