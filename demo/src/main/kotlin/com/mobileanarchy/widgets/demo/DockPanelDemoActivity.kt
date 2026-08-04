package com.mobileanarchy.widgets.demo

import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityDockPanelBinding
import com.mobileanarchy.widgets.dockpanel.DockPanel

/**
 * A dock panel you can move between all four edges at runtime.
 *
 * Try dragging the handle rather than tapping it — the panel follows your finger and
 * settles based on where you let go, or on a flick.
 */
class DockPanelDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDockPanelBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDockPanelBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.dockPanel.onStateChangeListener = object : DockPanel.OnStateChangeListener {
            override fun onStateChanged(panel: DockPanel, open: Boolean) {
                Toast.makeText(
                    this@DockPanelDemoActivity,
                    if (open) R.string.dock_state_open else R.string.dock_state_closed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }

        binding.dockLeft.setOnClickListener { moveTo(DockPanel.DockPosition.LEFT) }
        binding.dockTop.setOnClickListener { moveTo(DockPanel.DockPosition.TOP) }
        binding.dockRight.setOnClickListener { moveTo(DockPanel.DockPosition.RIGHT) }
        binding.dockBottom.setOnClickListener { moveTo(DockPanel.DockPosition.BOTTOM) }

        binding.toggle.setOnClickListener { binding.dockPanel.toggle() }
    }

    /**
     * Moving the panel means two things: telling the panel which edge it belongs to, and
     * telling its parent where to put it. The panel handles the first; the second is
     * ordinary layout work, shown here so it is not a mystery.
     */
    private fun moveTo(position: DockPanel.DockPosition) {
        binding.dockPanel.position = position

        val params = binding.dockPanel.layoutParams as FrameLayout.LayoutParams
        when (position) {
            DockPanel.DockPosition.LEFT, DockPanel.DockPosition.RIGHT -> {
                params.width = FrameLayout.LayoutParams.WRAP_CONTENT
                params.height = FrameLayout.LayoutParams.MATCH_PARENT
            }

            DockPanel.DockPosition.TOP, DockPanel.DockPosition.BOTTOM -> {
                params.width = FrameLayout.LayoutParams.MATCH_PARENT
                params.height = FrameLayout.LayoutParams.WRAP_CONTENT
            }
        }
        params.gravity = when (position) {
            DockPanel.DockPosition.LEFT -> Gravity.START
            DockPanel.DockPosition.RIGHT -> Gravity.END
            DockPanel.DockPosition.TOP -> Gravity.TOP
            DockPanel.DockPosition.BOTTOM -> Gravity.BOTTOM
        }
        binding.dockPanel.layoutParams = params
    }
}
