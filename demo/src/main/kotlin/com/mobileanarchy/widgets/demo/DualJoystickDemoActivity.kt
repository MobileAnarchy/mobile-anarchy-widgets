package com.mobileanarchy.widgets.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityDualJoystickBinding

/**
 * Twin sticks. Put a thumb on each and drive them at the same time — the two readouts
 * update independently, which is the whole point of the widget.
 */
class DualJoystickDemoActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityDualJoystickBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.appBar.toolbar.setTitle(R.string.demo_dual_joystick)
        binding.appBar.toolbar.setNavigationOnClickListener { finish() }
        binding.content.padForBottomSystemBars()

        binding.leftReadout.text = getString(R.string.dual_left_readout, 0, 0)
        binding.rightReadout.text = getString(R.string.dual_right_readout, 0, 0)

        // Each stick is an ordinary JoystickView, so everything from the single-stick
        // demo applies to each one individually.
        binding.dualJoystick.leftJoystick.doOnMoved { x, y ->
            binding.leftReadout.text = getString(R.string.dual_left_readout, x, y)
        }

        binding.dualJoystick.rightJoystick.doOnMoved { x, y ->
            binding.rightReadout.text = getString(R.string.dual_right_readout, x, y)
        }
    }
}
