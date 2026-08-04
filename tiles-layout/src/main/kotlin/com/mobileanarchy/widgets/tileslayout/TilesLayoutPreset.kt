package com.mobileanarchy.widgets.tileslayout

/**
 * A single tile's position and size, expressed as fractions of the layout's content box.
 *
 * All four values run from `0f` to `1f`, so a preset is resolution independent: the same
 * preset lays out correctly on a phone, a tablet and a wall-mounted display.
 *
 * (1.x used 0-100 percentages. Fractions compose better with the rest of the Android
 * toolkit, and the [TilesLayoutPreset.grid] helpers mean you rarely write these by hand.)
 */
public data class TileRect(
    /** Distance from the left edge, `0f`..`1f`. */
    public val x: Float,
    /** Distance from the top edge, `0f`..`1f`. */
    public val y: Float,
    /** Width as a fraction of the layout, `0f`..`1f`. */
    public val width: Float,
    /** Height as a fraction of the layout, `0f`..`1f`. */
    public val height: Float,
) {
    init {
        require(width > 0f && height > 0f) { "A tile must have a positive size, got ${width}x$height" }
    }

    public companion object {
        /** A tile filling the entire layout. */
        public val FULL: TileRect = TileRect(0f, 0f, 1f, 1f)
    }
}

/**
 * A named arrangement of tiles that [TilesLayout] can animate between.
 *
 * The built-in presets cover the layouts a video wall or NVR dashboard actually uses;
 * build your own with [grid], [spotlight], or the constructor.
 */
public class TilesLayoutPreset(
    /** Human-readable name, handy for a preset picker or an accessibility announcement. */
    public val name: String,
    /** The tiles, in the order children are assigned to them. */
    public val tiles: List<TileRect>,
) {
    init {
        require(tiles.isNotEmpty()) { "Preset '$name' has no tiles" }
    }

    /** How many children this preset can show at once. */
    public val tileCount: Int get() = tiles.size

    override fun toString(): String = "TilesLayoutPreset($name, $tileCount tiles)"

    public companion object {

        /** One tile filling the layout. The classic "maximise this camera" view. */
        public val SINGLE: TilesLayoutPreset = TilesLayoutPreset("1-up", listOf(TileRect.FULL))

        /** Two tiles side by side. */
        public val SIDE_BY_SIDE: TilesLayoutPreset = grid(columns = 2, rows = 1, name = "2-up")

        /** Four tiles in a 2x2 grid — the most common multi-camera view. */
        public val GRID_2X2: TilesLayoutPreset = grid(columns = 2, rows = 2)

        /** Nine tiles in a 3x3 grid. */
        public val GRID_3X3: TilesLayoutPreset = grid(columns = 3, rows = 3)

        /** Sixteen tiles in a 4x4 grid. */
        public val GRID_4X4: TilesLayoutPreset = grid(columns = 4, rows = 4)

        /**
         * One large tile with five smaller ones wrapped along the right and bottom edges —
         * the "primary camera plus overview" layout most NVR software ships with.
         */
        public val SPOTLIGHT_1_PLUS_5: TilesLayoutPreset = spotlight()

        /** Every built-in preset, ordered from fewest tiles to most. */
        public val BUILT_IN: List<TilesLayoutPreset> = listOf(
            SINGLE,
            SIDE_BY_SIDE,
            GRID_2X2,
            SPOTLIGHT_1_PLUS_5,
            GRID_3X3,
            GRID_4X4,
        )

        /**
         * Builds an evenly divided [columns] x [rows] grid, filled left to right, top to bottom.
         */
        @JvmStatic
        @JvmOverloads
        public fun grid(
            columns: Int,
            rows: Int,
            name: String = "${columns}x$rows",
        ): TilesLayoutPreset {
            require(columns > 0 && rows > 0) { "A grid needs at least one column and one row" }
            val tileWidth = 1f / columns
            val tileHeight = 1f / rows
            val tiles = buildList {
                for (row in 0 until rows) {
                    for (column in 0 until columns) {
                        add(TileRect(column * tileWidth, row * tileHeight, tileWidth, tileHeight))
                    }
                }
            }
            return TilesLayoutPreset(name, tiles)
        }

        /**
         * Builds a spotlight layout: one large tile occupying the top-left
         * [spotlightSpan]/[divisions] of the layout, with the remaining L-shaped strip
         * divided into single cells.
         *
         * The default is the familiar 1-plus-5: a 2/3 primary tile with five thumbnails.
         */
        @JvmStatic
        @JvmOverloads
        public fun spotlight(
            divisions: Int = 3,
            spotlightSpan: Int = 2,
            name: String = "1+${divisions * divisions - spotlightSpan * spotlightSpan}",
        ): TilesLayoutPreset {
            require(divisions > 1) { "A spotlight layout needs at least 2 divisions" }
            require(spotlightSpan in 1 until divisions) {
                "spotlightSpan must be between 1 and ${divisions - 1}, was $spotlightSpan"
            }
            val cell = 1f / divisions
            val tiles = buildList {
                // The primary tile, anchored top-left.
                add(TileRect(0f, 0f, cell * spotlightSpan, cell * spotlightSpan))
                // The right-hand column beside it, top to bottom.
                for (row in 0 until spotlightSpan) {
                    for (column in spotlightSpan until divisions) {
                        add(TileRect(column * cell, row * cell, cell, cell))
                    }
                }
                // The full-width strip underneath, left to right.
                for (row in spotlightSpan until divisions) {
                    for (column in 0 until divisions) {
                        add(TileRect(column * cell, row * cell, cell, cell))
                    }
                }
            }
            return TilesLayoutPreset(name, tiles)
        }
    }
}
