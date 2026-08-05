package com.mobileanarchy.widgets.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityCockpitBinding
import com.mobileanarchy.widgets.demo.databinding.ViewCameraTileBinding
import com.mobileanarchy.widgets.dpad.DpadView

/**
 * Everything at once: a rover cockpit.
 *
 * The other demos each show one widget in isolation, which is right for reference code but
 * leaves an obvious question — what does an app built out of these actually look like? This
 * is the answer. Five widgets share one screen, and the only thing connecting them is
 * ordinary layout and a handful of listeners. There is no shared base class, no framework,
 * and nothing here that a host app could not do.
 */
class CockpitDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCockpitBinding

    /** Simulated rover state, driven by the controls. */
    private var heading = 0f
    private var speed = 0f
    private var steering = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCockpitBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.appBar.toolbar.setTitle(R.string.demo_cockpit)
        binding.appBar.toolbar.setNavigationOnClickListener { finish() }
        binding.content.padForBottomSystemBars()

        addCameras()

        // The stick steers. Only the X axis matters here; the throttle owns speed.
        binding.steering.doOnMoved { x, _ ->
            steering = x
            heading = binding.steering.angleDegrees
            updateTelemetry()
        }

        // The throttle owns forward and reverse. It is bipolar and springs back to zero,
        // so letting go stops the rover.
        binding.throttle.doOnValueChanged { value ->
            speed = value
            updateTelemetry()
        }

        // The d-pad issues discrete nudges, with auto-repeat while held.
        binding.steps.doOnDirectionChanged { direction ->
            if (direction == DpadView.Direction.NONE) return@doOnDirectionChanged
            binding.stepLog.text = getString(R.string.cockpit_step, direction.name)
        }

        // Tap a camera to maximise it, exactly as in the video wall demo.
        binding.cameras.onTileClickListener =
            com.mobileanarchy.widgets.tileslayout.TilesLayout.OnTileClickListener { index, _ ->
                if (binding.cameras.focusedTileIndex == index) {
                    binding.cameras.clearTileFocus()
                } else {
                    binding.cameras.focusTile(index)
                }
            }

        updateTelemetry()
    }

    private fun addCameras() {
        repeat(CAMERA_COUNT) { index ->
            val tile = ViewCameraTileBinding.inflate(layoutInflater, binding.cameras, false)
            tile.cameraLabel.text = getString(R.string.wall_camera_label, index + 1)
            binding.cameras.addView(tile.root)
        }
    }

    private fun updateTelemetry() {
        binding.telemetry.text = getString(R.string.cockpit_telemetry, heading, speed, steering)
    }

    private companion object {
        const val CAMERA_COUNT = 2
    }
}
