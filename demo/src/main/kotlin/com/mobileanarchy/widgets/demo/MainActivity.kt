package com.mobileanarchy.widgets.demo

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityMainBinding
import com.mobileanarchy.widgets.demo.databinding.ItemDemoEntryBinding

/**
 * Launcher screen. Every entry below opens one self-contained Activity — there is no
 * shared base class or framework to understand before you can read a sample.
 */
class MainActivity : AppCompatActivity() {

    private data class Demo(
        val titleRes: Int,
        val summaryRes: Int,
        val activity: Class<out AppCompatActivity>,
    )

    private val demos = listOf(
        Demo(R.string.demo_cockpit, R.string.demo_cockpit_summary, CockpitDemoActivity::class.java),
        Demo(R.string.demo_joystick, R.string.demo_joystick_summary, JoystickDemoActivity::class.java),
        Demo(
            R.string.demo_dual_joystick,
            R.string.demo_dual_joystick_summary,
            DualJoystickDemoActivity::class.java,
        ),
        Demo(R.string.demo_dpad, R.string.demo_dpad_summary, DpadDemoActivity::class.java),
        Demo(R.string.demo_throttle, R.string.demo_throttle_summary, ThrottleDemoActivity::class.java),
        Demo(R.string.demo_video_wall, R.string.demo_video_wall_summary, VideoWallDemoActivity::class.java),
        Demo(R.string.demo_dock_panel, R.string.demo_dock_panel_summary, DockPanelDemoActivity::class.java),
        Demo(
            R.string.demo_threshold,
            R.string.demo_threshold_summary,
            ThresholdEditTextDemoActivity::class.java,
        ),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        demos.forEach { demo ->
            val entry = ItemDemoEntryBinding.inflate(layoutInflater, binding.demoList, true)
            entry.title.setText(demo.titleRes)
            entry.summary.setText(demo.summaryRes)
            entry.root.setOnClickListener {
                startActivity(Intent(this, demo.activity))
            }
        }
    }
}
