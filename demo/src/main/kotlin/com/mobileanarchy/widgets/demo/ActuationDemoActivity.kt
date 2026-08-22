package com.mobileanarchy.widgets.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityActuationBinding
import com.mobileanarchy.widgets.joystick.JoystickView

/**
 * Drives a [JoystickView] entirely from code: the two sliders below the stick stand in for
 * whatever would call [JoystickView.actuate] in a real app — a tutorial that walks the user
 * through a gesture, a replayed recording, an accessibility switch, or a test driving a
 * control loop without a real finger on the glass.
 *
 * [com.mobileanarchy.widgets.dpad.DpadView] and
 * [com.mobileanarchy.widgets.throttle.ThrottleSlider] have the same `actuate()` / `release()`
 * pair, using their own existing coordinate conventions (a [DpadView.Direction] and a
 * `0f..1f` / `-1f..1f` value respectively) — this screen only shows one to keep the demo
 * focused.
 */
class ActuationDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityActuationBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityActuationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.appBar.toolbar.setTitle(R.string.demo_actuate)
        binding.appBar.toolbar.setNavigationOnClickListener { finish() }
        binding.scroller.padForBottomSystemBars()

        // This is the whole integration for driving the joystick from a listener callback
        // (onMoved still fires from actuate() the same as it would from a touch), plus the
        // recentring callbacks, which only differ in that they can now also be triggered by
        // release() instead of a lifted finger.
        binding.joystick.listener = object : JoystickView.JoystickListener {
            override fun onMoved(x: Int, y: Int) {
                binding.lastEvent.text = getString(R.string.actuate_event_moved, x, y)
            }

            override fun onReleased() {
                binding.lastEvent.text = getString(R.string.actuate_event_released)
            }

            override fun onReturnedToCenter() {
                binding.lastEvent.text = getString(R.string.actuate_event_returned)
            }
        }

        binding.xSlider.addOnChangeListener { _, _, _ -> actuateFromSliders() }
        binding.ySlider.addOnChangeListener { _, _, _ -> actuateFromSliders() }

        binding.silentSwitch.setOnCheckedChangeListener { button, silent ->
            button.setText(
                if (silent) R.string.actuate_silent_on else R.string.actuate_silent_off,
            )
            // Re-apply the current slider position so the switch's effect is visible right
            // away rather than only on the next drag.
            actuateFromSliders()
        }

        binding.releaseButton.setOnClickListener {
            binding.joystick.release(notifyListener = !binding.silentSwitch.isChecked)
        }
    }

    /** Reads both sliders and drives the stick to that position, exactly as a touch would. */
    private fun actuateFromSliders() {
        val x = binding.xSlider.value
        val y = binding.ySlider.value
        val notify = !binding.silentSwitch.isChecked

        binding.joystick.actuate(x, y, notifyListener = notify)
        binding.readout.text = getString(
            R.string.joystick_readout,
            (x * 100).toInt(),
            (y * 100).toInt(),
        )
        if (!notify) {
            binding.lastEvent.text = getString(R.string.actuate_event_silent)
        }
    }
}
