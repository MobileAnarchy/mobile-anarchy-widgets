package com.mobileanarchy.widgets.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityDpadBinding
import com.mobileanarchy.widgets.dpad.DpadView

/**
 * The d-pad, with a running press count so auto-repeat is visible.
 *
 * Note the difference from the joystick: this reports *which direction*, not *how far*.
 * Toggle auto-repeat and hold a direction to see the callback fire on a timer, the way a
 * held arrow key does.
 */
class DpadDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDpadBinding
    private var presses = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDpadBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.dpad.doOnDirectionChanged { direction ->
            binding.direction.text = direction.name
            binding.vector.text = getString(R.string.dpad_vector, direction.x, direction.y)

            if (direction != DpadView.Direction.NONE) {
                presses++
                binding.pressCount.text = getString(R.string.dpad_press_count, presses)
            }
        }

        binding.toggleMode.setOnClickListener {
            val eightWay = binding.dpad.mode == DpadView.Mode.EIGHT_WAY
            binding.dpad.mode = if (eightWay) DpadView.Mode.FOUR_WAY else DpadView.Mode.EIGHT_WAY
            binding.toggleMode.setText(
                if (eightWay) R.string.dpad_mode_four else R.string.dpad_mode_eight,
            )
        }

        binding.toggleRepeat.setOnClickListener {
            val enabled = binding.dpad.repeatIntervalMs == 0L
            // Zero disables repeat; any positive interval enables it.
            binding.dpad.repeatIntervalMs = if (enabled) REPEAT_INTERVAL_MS else 0L
            binding.toggleRepeat.setText(
                if (enabled) R.string.dpad_repeat_on else R.string.dpad_repeat_off,
            )
        }
    }

    private companion object {
        const val REPEAT_INTERVAL_MS = 150L
    }
}
