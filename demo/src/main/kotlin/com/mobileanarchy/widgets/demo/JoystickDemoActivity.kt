package com.mobileanarchy.widgets.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityJoystickBinding
import com.mobileanarchy.widgets.joystick.JoystickView

/**
 * Single joystick with a live readout.
 *
 * The stick itself is configured entirely in `activity_joystick.xml`; this class only
 * listens for movement and toggles a few options so you can feel the difference.
 */
class JoystickDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityJoystickBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityJoystickBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // The whole integration is this one listener. `x` and `y` arrive already scaled
        // to app:joystick_movementRange (100 in the layout), so they are ready to send
        // straight to a motor controller or a game loop.
        binding.joystick.listener = object : JoystickView.JoystickListener {
            override fun onMoved(x: Int, y: Int) {
                binding.readout.text = getString(R.string.joystick_readout, x, y)
                binding.detail.text = getString(
                    R.string.joystick_detail,
                    binding.joystick.angleDegrees,
                    binding.joystick.distance,
                )
            }

            override fun onReturnedToCenter() {
                binding.detail.text = getString(R.string.joystick_idle)
            }
        }

        binding.toggleConstraint.setOnClickListener {
            val circle = binding.joystick.movementConstraint == JoystickView.MovementConstraint.CIRCLE
            binding.joystick.movementConstraint =
                if (circle) JoystickView.MovementConstraint.BOX
                else JoystickView.MovementConstraint.CIRCLE
            binding.toggleConstraint.setText(
                if (circle) R.string.joystick_constraint_box else R.string.joystick_constraint_circle,
            )
        }

        binding.toggleCoordinates.setOnClickListener {
            val cartesian =
                binding.joystick.coordinateSystem == JoystickView.CoordinateSystem.CARTESIAN
            binding.joystick.coordinateSystem =
                if (cartesian) JoystickView.CoordinateSystem.DIFFERENTIAL
                else JoystickView.CoordinateSystem.CARTESIAN
            binding.toggleCoordinates.setText(
                if (cartesian) R.string.joystick_coords_differential
                else R.string.joystick_coords_cartesian,
            )
        }

        binding.toggleRecenter.setOnClickListener {
            val enabled = !binding.joystick.autoRecenter
            binding.joystick.autoRecenter = enabled
            if (!enabled) binding.joystick.resetPosition()
            binding.toggleRecenter.setText(
                if (enabled) R.string.joystick_recenter_on else R.string.joystick_recenter_off,
            )
        }
    }
}
