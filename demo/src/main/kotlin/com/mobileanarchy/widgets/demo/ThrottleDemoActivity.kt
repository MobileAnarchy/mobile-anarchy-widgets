package com.mobileanarchy.widgets.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityThrottleBinding

/**
 * The throttle slider, with its three interesting options exposed as switches.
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

        binding.appBar.toolbar.setTitle(R.string.demo_throttle)
        binding.appBar.toolbar.setNavigationOnClickListener { finish() }
        binding.content.padForBottomSystemBars()

        binding.throttle.doOnValueChanged { value ->
            binding.value.text = getString(R.string.throttle_value, value)
        }
        binding.value.text = getString(R.string.throttle_value, binding.throttle.value)
        updateRangeLabel()

        binding.bipolarSwitch.setOnCheckedChangeListener { button, bipolar ->
            binding.throttle.bipolar = bipolar
            button.setText(
                if (bipolar) R.string.throttle_bipolar_on else R.string.throttle_bipolar_off,
            )
            updateRangeLabel()
            binding.value.text = getString(R.string.throttle_value, binding.throttle.value)
        }

        binding.detentSwitch.setOnCheckedChangeListener { button, on ->
            binding.throttle.detentCount = if (on) DETENT_COUNT else 0
            button.setText(
                if (on) R.string.throttle_detents_on else R.string.throttle_detents_off,
            )
        }

        binding.springSwitch.setOnCheckedChangeListener { button, on ->
            binding.throttle.returnToZeroOnRelease = on
            button.setText(
                if (on) R.string.throttle_spring_on else R.string.throttle_spring_off,
            )
        }
    }

    private fun updateRangeLabel() {
        binding.range.setText(
            if (binding.throttle.bipolar) R.string.throttle_range_bipolar
            else R.string.throttle_range_unipolar,
        )
    }

    private companion object {
        const val DETENT_COUNT = 5
    }
}
