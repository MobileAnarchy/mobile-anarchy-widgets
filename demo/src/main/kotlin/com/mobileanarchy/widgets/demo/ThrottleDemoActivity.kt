package com.mobileanarchy.widgets.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityThrottleBinding

/**
 * The throttle slider, with its three interesting options exposed as toggles.
 *
 * Turn on detents and drag slowly to feel the handle catch; turn on return-to-zero and let
 * go, which is the behaviour a motor controller wants when the operator lifts their thumb.
 */
class ThrottleDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityThrottleBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityThrottleBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.throttle.doOnValueChanged { value ->
            binding.value.text = getString(R.string.throttle_value, value)
        }
        binding.value.text = getString(R.string.throttle_value, binding.throttle.value)

        binding.toggleBipolar.setOnClickListener {
            val bipolar = !binding.throttle.bipolar
            binding.throttle.bipolar = bipolar
            binding.toggleBipolar.setText(
                if (bipolar) R.string.throttle_bipolar_on else R.string.throttle_bipolar_off,
            )
        }

        binding.toggleDetents.setOnClickListener {
            val on = binding.throttle.detentCount == 0
            binding.throttle.detentCount = if (on) DETENT_COUNT else 0
            binding.toggleDetents.setText(
                if (on) R.string.throttle_detents_on else R.string.throttle_detents_off,
            )
        }

        binding.toggleSpring.setOnClickListener {
            val on = !binding.throttle.returnToZeroOnRelease
            binding.throttle.returnToZeroOnRelease = on
            binding.toggleSpring.setText(
                if (on) R.string.throttle_spring_on else R.string.throttle_spring_off,
            )
        }
    }

    private companion object {
        const val DETENT_COUNT = 5
    }
}
