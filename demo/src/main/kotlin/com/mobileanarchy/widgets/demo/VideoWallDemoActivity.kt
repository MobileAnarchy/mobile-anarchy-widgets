package com.mobileanarchy.widgets.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mobileanarchy.widgets.demo.databinding.ActivityVideoWallBinding
import com.mobileanarchy.widgets.demo.databinding.ViewCameraTileBinding
import com.mobileanarchy.widgets.tileslayout.TilesLayout
import com.mobileanarchy.widgets.tileslayout.TilesLayoutPreset

/**
 * A CCTV video wall: sixteen cameras, switchable layouts, tap to maximise.
 *
 * This is the shape of the app TilesLayout was originally written for. The important
 * detail is that the tiles are added **once**, at startup — switching preset or focusing
 * a camera never detaches a child, so a real feed behind each tile keeps streaming
 * through every layout change.
 */
class VideoWallDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVideoWallBinding

    /** The layouts this wall offers, largest view first. */
    private val presets = listOf(
        TilesLayoutPreset.SINGLE,
        TilesLayoutPreset.SIDE_BY_SIDE,
        TilesLayoutPreset.GRID_2X2,
        TilesLayoutPreset.SPOTLIGHT_1_PLUS_5,
        TilesLayoutPreset.GRID_3X3,
        TilesLayoutPreset.GRID_4X4,
    )

    private var presetIndex = 2 // GRID_2X2, matching the layout file.

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVideoWallBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.appBar.toolbar.setTitle(R.string.demo_video_wall)
        binding.appBar.toolbar.setNavigationOnClickListener { finish() }

        addCameras(CAMERA_COUNT)

        // Tapping a tile maximises it; tapping the maximised tile returns to the grid.
        binding.videoWall.onTileClickListener = TilesLayout.OnTileClickListener { index, _ ->
            if (binding.videoWall.focusedTileIndex == index) {
                binding.videoWall.clearTileFocus()
            } else {
                binding.videoWall.focusTile(index)
            }
            updatePresetLabel()
        }

        binding.cyclePreset.setOnClickListener {
            presetIndex = (presetIndex + 1) % presets.size
            binding.videoWall.setPreset(presets[presetIndex])
            updatePresetLabel()
        }

        updatePresetLabel()
    }

    /**
     * Adds one child per camera. TilesLayout hides the children the current preset has no
     * room for, so it is safe — and intended — to add more cameras than any single
     * layout displays.
     */
    private fun addCameras(count: Int) {
        repeat(count) { index ->
            val tile = ViewCameraTileBinding.inflate(layoutInflater, binding.videoWall, false)
            tile.cameraLabel.text = getString(R.string.wall_camera_label, index + 1)
            binding.videoWall.addView(tile.root)
        }
    }

    private fun updatePresetLabel() {
        val focused = binding.videoWall.focusedTileIndex
        // Title carries the state; the line beneath carries the affordance. Cramming both
        // into one string made neither easy to scan.
        binding.presetLabel.text = when {
            focused >= 0 -> getString(R.string.wall_focused, focused + 1)
            else -> getString(R.string.wall_preset, binding.videoWall.preset.name)
        }
        binding.presetHint.setText(R.string.wall_focus_hint)
    }

    private companion object {
        const val CAMERA_COUNT = 16
    }
}
