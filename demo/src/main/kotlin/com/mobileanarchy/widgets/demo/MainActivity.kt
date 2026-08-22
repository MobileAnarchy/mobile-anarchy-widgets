package com.mobileanarchy.widgets.demo

import android.content.Intent
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityMainBinding
import com.mobileanarchy.widgets.demo.databinding.ItemDemoEntryBinding

/**
 * Launcher screen. Every entry opens one self-contained Activity — there is no shared base
 * class or framework to understand before you can read a sample.
 */
class MainActivity : AppCompatActivity() {

    private data class Demo(
        @StringRes val titleRes: Int,
        @StringRes val summaryRes: Int,
        @DrawableRes val iconRes: Int,
        val activity: Class<out AppCompatActivity>,
    )

    /**
     * Ordered by what best shows the library off, not alphabetically: the composed cockpit
     * first, then individual widgets roughly by how distinctive they are.
     */
    private val demos = listOf(
        Demo(
            R.string.demo_cockpit,
            R.string.demo_cockpit_summary,
            R.drawable.ic_cockpit,
            CockpitDemoActivity::class.java,
        ),
        Demo(
            R.string.demo_joystick,
            R.string.demo_joystick_summary,
            R.drawable.ic_joystick,
            JoystickDemoActivity::class.java,
        ),
        Demo(
            R.string.demo_dual_joystick,
            R.string.demo_dual_joystick_summary,
            R.drawable.ic_dual_joystick,
            DualJoystickDemoActivity::class.java,
        ),
        Demo(
            R.string.demo_video_wall,
            R.string.demo_video_wall_summary,
            R.drawable.ic_tiles,
            VideoWallDemoActivity::class.java,
        ),
        Demo(
            R.string.demo_dpad,
            R.string.demo_dpad_summary,
            R.drawable.ic_dpad,
            DpadDemoActivity::class.java,
        ),
        Demo(
            R.string.demo_throttle,
            R.string.demo_throttle_summary,
            R.drawable.ic_throttle,
            ThrottleDemoActivity::class.java,
        ),
        Demo(
            R.string.demo_actuate,
            R.string.demo_actuate_summary,
            R.drawable.ic_actuate,
            ActuationDemoActivity::class.java,
        ),
        Demo(
            R.string.demo_dock_panel,
            R.string.demo_dock_panel_summary,
            R.drawable.ic_dock,
            DockPanelDemoActivity::class.java,
        ),
        Demo(
            R.string.demo_threshold,
            R.string.demo_threshold_summary,
            R.drawable.ic_search,
            ThresholdEditTextDemoActivity::class.java,
        ),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.scroller.padForBottomSystemBars()

        demos.forEach { demo ->
            val entry = ItemDemoEntryBinding.inflate(layoutInflater, binding.demoList, true)
            entry.title.setText(demo.titleRes)
            entry.summary.setText(demo.summaryRes)
            entry.icon.setImageResource(demo.iconRes)
            // The card carries the click so the ripple covers the whole row.
            entry.card.setOnClickListener {
                startActivity(Intent(this, demo.activity))
            }
        }
    }
}
