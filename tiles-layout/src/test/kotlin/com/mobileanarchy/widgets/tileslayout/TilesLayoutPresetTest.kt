package com.mobileanarchy.widgets.tileslayout

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Preset geometry is pure arithmetic, so it can be tested without an emulator.
 * These tests are the guard rail against the class of bug that made 1.x's tiles
 * drift: a preset must tile its area exactly, with no gaps and no overlaps.
 */
class TilesLayoutPresetTest {

    @Test
    fun `grid produces one tile per cell`() {
        assertThat(TilesLayoutPreset.grid(4, 3).tileCount).isEqualTo(12)
    }

    @Test
    fun `grid tiles cover the whole area exactly once`() {
        val preset = TilesLayoutPreset.grid(3, 3)
        assertThat(preset.totalArea()).isWithin(TOLERANCE).of(1f)
        assertThat(preset.hasOverlaps()).isFalse()
    }

    @Test
    fun `grid tiles stay inside the unit square`() {
        TilesLayoutPreset.grid(4, 4).tiles.forEach { tile ->
            assertThat(tile.x).isAtLeast(0f)
            assertThat(tile.y).isAtLeast(0f)
            assertThat(tile.x + tile.width).isAtMost(1f + TOLERANCE)
            assertThat(tile.y + tile.height).isAtMost(1f + TOLERANCE)
        }
    }

    @Test
    fun `spotlight puts the primary tile first and largest`() {
        val preset = TilesLayoutPreset.SPOTLIGHT_1_PLUS_5
        val primary = preset.tiles.first()
        assertThat(primary.x).isEqualTo(0f)
        assertThat(primary.y).isEqualTo(0f)
        preset.tiles.drop(1).forEach { other ->
            assertThat(primary.width * primary.height).isGreaterThan(other.width * other.height)
        }
    }

    @Test
    fun `spotlight 1 plus 5 has six tiles that tile the area exactly`() {
        val preset = TilesLayoutPreset.SPOTLIGHT_1_PLUS_5
        assertThat(preset.tileCount).isEqualTo(6)
        assertThat(preset.totalArea()).isWithin(TOLERANCE).of(1f)
        assertThat(preset.hasOverlaps()).isFalse()
    }

    @Test
    fun `every built-in preset tiles its area exactly`() {
        TilesLayoutPreset.BUILT_IN.forEach { preset ->
            assertThat(preset.totalArea()).isWithin(TOLERANCE).of(1f)
            assertThat(preset.hasOverlaps()).isFalse()
        }
    }

    @Test
    fun `built-in presets are ordered from fewest tiles to most`() {
        val counts = TilesLayoutPreset.BUILT_IN.map { it.tileCount }
        assertThat(counts).isInOrder()
    }

    @Test
    fun `a zero-sized tile is rejected`() {
        runCatching { TileRect(0f, 0f, 0f, 0.5f) }.also {
            assertThat(it.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        }
    }

    @Test
    fun `an empty preset is rejected`() {
        runCatching { TilesLayoutPreset("broken", emptyList()) }.also {
            assertThat(it.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        }
    }

    @Test
    fun `spotlight rejects a span that leaves no room for thumbnails`() {
        runCatching { TilesLayoutPreset.spotlight(divisions = 3, spotlightSpan = 3) }.also {
            assertThat(it.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        }
    }

    private fun TilesLayoutPreset.totalArea(): Float =
        tiles.sumOf { (it.width * it.height).toDouble() }.toFloat()

    /** True when any two tiles share more than a hairline of area. */
    private fun TilesLayoutPreset.hasOverlaps(): Boolean {
        for (i in tiles.indices) {
            for (j in i + 1 until tiles.size) {
                val a = tiles[i]
                val b = tiles[j]
                val overlapWidth =
                    minOf(a.x + a.width, b.x + b.width) - maxOf(a.x, b.x)
                val overlapHeight =
                    minOf(a.y + a.height, b.y + b.height) - maxOf(a.y, b.y)
                if (overlapWidth > TOLERANCE && overlapHeight > TOLERANCE) return true
            }
        }
        return false
    }

    private companion object {
        const val TOLERANCE = 0.0001f
    }
}
