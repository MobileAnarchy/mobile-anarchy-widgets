package com.mobileanarchy.widgets.demo

import android.os.Bundle
import android.os.SystemClock
import android.widget.SeekBar
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doOnTextChanged
import com.mobileanarchy.widgets.demo.databinding.ActivityThresholdBinding

/**
 * Shows the debounce doing its job.
 *
 * Two listeners are attached to the same field: an ordinary `doOnTextChanged`, which fires
 * on every keystroke, and the threshold callback, which fires only once you pause. The log
 * makes the difference obvious — and makes clear how many network calls the naive version
 * would have made.
 */
class ThresholdEditTextDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityThresholdBinding
    private val logLines = mutableListOf<String>()
    private var lastKeystrokeAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityThresholdBinding.inflate(layoutInflater)
        setContentView(binding.root)

        updateDelayLabel(binding.searchField.threshold.toInt())

        // Fires on every single keystroke.
        binding.searchField.doOnTextChanged { text, _, _, _ ->
            lastKeystrokeAt = SystemClock.elapsedRealtime()
            appendLog(getString(R.string.threshold_keystroke, text))
        }

        // Fires once, after the user stops typing. This is the one you would hang a
        // network request off.
        binding.searchField.doOnThresholdTextChanged { text ->
            val elapsed = SystemClock.elapsedRealtime() - lastKeystrokeAt
            appendLog(getString(R.string.threshold_fired, elapsed, text))
        }

        binding.delaySlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                // The threshold can be changed at any time; it applies to the next keystroke.
                binding.searchField.threshold = progress.toLong()
                updateDelayLabel(progress)
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })

        binding.clearLog.setOnClickListener {
            logLines.clear()
            binding.log.text = ""
        }
    }

    private fun updateDelayLabel(millis: Int) {
        binding.delayLabel.text = getString(R.string.threshold_delay_label, millis)
    }

    private fun appendLog(line: String) {
        logLines.add(0, line)
        if (logLines.size > MAX_LOG_LINES) logLines.removeAt(logLines.lastIndex)
        binding.log.text = logLines.joinToString("\n")
    }

    private companion object {
        const val MAX_LOG_LINES = 60
    }
}
