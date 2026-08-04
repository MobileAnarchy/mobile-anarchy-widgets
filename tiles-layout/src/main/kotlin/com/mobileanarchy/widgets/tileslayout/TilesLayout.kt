package com.mobileanarchy.widgets.tileslayout

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.content.withStyledAttributes
import androidx.core.view.isVisible
import androidx.transition.ChangeBounds
import androidx.transition.Fade
import androidx.transition.TransitionManager
import androidx.transition.TransitionSet
import com.mobileanarchy.widgets.core.Motion
import com.mobileanarchy.widgets.core.dpToPxInt
import kotlin.math.roundToInt

/**
 * A layout that arranges its children into a [TilesLayoutPreset] and animates between
 * presets at runtime — a video wall, in other words.
 *
 * Add one child per source, then switch layouts:
 * ```
 * tilesLayout.setPreset(TilesLayoutPreset.GRID_2X2)   // show four cameras
 * tilesLayout.focusTile(2)                            // blow camera 3 up to full screen
 * tilesLayout.clearTileFocus()                        // and back again
 * ```
 *
 * Children beyond the preset's [TilesLayoutPreset.tileCount] are hidden rather than
 * dropped, so a 16-camera wall can switch to a 2x2 view and back without rebuilding
 * or reconnecting anything.
 *
 * ### Why this version animates properly
 * 1.x drove the transition with the legacy `android.view.animation` API, which moves only
 * where a view is *drawn*, never where it actually *is*. Every animation therefore had to
 * be chased by a manual `setLayoutParams` in `onAnimationEnd` plus a 1ms dummy animation to
 * mask the flicker — and because each tile's animation was added both to the tile and to a
 * parent `AnimationSet`, they were driven twice. That is the bug the old source flagged and
 * gave up on. Here a single `ChangeBounds` transition animates the real layout bounds, so
 * tiles land exactly where they are laid out and touch targets track the animation.
 */
public class TilesLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : ViewGroup(context, attrs, defStyleAttr) {

    /** Notified when a tile is tapped. */
    public fun interface OnTileClickListener {
        /** [index] is the child's index; [tile] is the child view itself. */
        public fun onTileClick(index: Int, tile: View)
    }

    /** The arrangement currently applied. Change it with [setPreset]. */
    public var preset: TilesLayoutPreset = TilesLayoutPreset.GRID_2X2
        private set

    /** Gap between adjacent tiles, in pixels. */
    public var tileSpacing: Int = context.dpToPxInt(DEFAULT_SPACING_DP)
        set(value) {
            field = value
            requestLayout()
        }

    /** Duration of a preset change, in milliseconds. */
    public var animationDuration: Long = Motion.DEFAULT_DURATION_MS

    /** Whether preset changes animate by default. */
    public var animateChanges: Boolean = true

    /** Background applied to every tile that does not set its own. */
    public var tileBackground: Drawable? = null
        set(value) {
            field = value
            forEachTile { child -> if (child.background == null) child.background = value }
        }

    /** Set to be told when a tile is tapped. */
    public var onTileClickListener: OnTileClickListener? = null
        set(value) {
            field = value
            attachTileClickListeners()
        }

    /**
     * Index of the child currently blown up to fill the layout, or `-1` when the full
     * preset is showing.
     */
    public var focusedTileIndex: Int = NO_FOCUS
        private set

    init {
        context.withStyledAttributes(attrs, R.styleable.TilesLayout, defStyleAttr, 0) {
            tileSpacing = getDimensionPixelSize(
                R.styleable.TilesLayout_tiles_spacing,
                context.dpToPxInt(DEFAULT_SPACING_DP),
            )
            animationDuration = getInt(
                R.styleable.TilesLayout_tiles_animationDuration,
                Motion.DEFAULT_DURATION_MS.toInt(),
            ).toLong()
            animateChanges = getBoolean(R.styleable.TilesLayout_tiles_animateChanges, true)
            tileBackground = getDrawable(R.styleable.TilesLayout_tiles_tileBackground)

            val presetIndex = getInt(R.styleable.TilesLayout_tiles_preset, -1)
            if (presetIndex >= 0) {
                preset = TilesLayoutPreset.BUILT_IN.getOrElse(presetIndex) { preset }
            }
        }
    }

    // =========================================================================
    // Public API
    // =========================================================================

    /**
     * Applies [preset], animating from the current arrangement unless [animate] says otherwise.
     * Clears any focused tile.
     */
    @JvmOverloads
    public fun setPreset(preset: TilesLayoutPreset, animate: Boolean = animateChanges) {
        if (this.preset == preset && focusedTileIndex == NO_FOCUS) return
        beginTransition(animate)
        this.preset = preset
        focusedTileIndex = NO_FOCUS
        requestLayout()
    }

    /**
     * Expands the child at [index] to fill the whole layout, hiding the others. Call
     * [clearTileFocus] to return to the current preset.
     */
    @JvmOverloads
    public fun focusTile(index: Int, animate: Boolean = animateChanges) {
        require(index in 0 until childCount) {
            "No tile at index $index; this layout has $childCount children"
        }
        if (focusedTileIndex == index) return
        beginTransition(animate)
        focusedTileIndex = index
        requestLayout()
    }

    /** Restores the current preset after a [focusTile] call. */
    @JvmOverloads
    public fun clearTileFocus(animate: Boolean = animateChanges) {
        if (focusedTileIndex == NO_FOCUS) return
        beginTransition(animate)
        focusedTileIndex = NO_FOCUS
        requestLayout()
    }

    /** Switches to the next built-in preset. Handy to wire straight to a toolbar button. */
    public fun cycleBuiltInPreset() {
        val presets = TilesLayoutPreset.BUILT_IN
        val next = (presets.indexOf(preset) + 1) % presets.size
        setPreset(presets[next])
    }

    /** How many children the current arrangement is showing. */
    public val visibleTileCount: Int
        get() = if (focusedTileIndex != NO_FOCUS) 1 else minOf(childCount, preset.tileCount)

    // =========================================================================
    // Measurement and layout
    // =========================================================================

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val contentWidth = width - paddingLeft - paddingRight
        val contentHeight = height - paddingTop - paddingBottom

        forEachIndexedChild { index, child ->
            val rect = rectFor(index)
            if (rect == null) {
                // Not shown by this arrangement: hide it, but keep it attached so any
                // video decoder or camera stream behind it stays alive.
                child.isVisible = false
                child.measure(ZERO_SPEC, ZERO_SPEC)
                return@forEachIndexedChild
            }
            child.isVisible = true
            val tileWidth = (rect.width * contentWidth).roundToInt() - tileSpacing
            val tileHeight = (rect.height * contentHeight).roundToInt() - tileSpacing
            child.measure(
                MeasureSpec.makeMeasureSpec(tileWidth.coerceAtLeast(0), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(tileHeight.coerceAtLeast(0), MeasureSpec.EXACTLY),
            )
        }

        setMeasuredDimension(
            resolveSize(width, widthMeasureSpec),
            resolveSize(height, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val contentWidth = r - l - paddingLeft - paddingRight
        val contentHeight = b - t - paddingTop - paddingBottom
        val halfSpacing = tileSpacing / 2

        forEachIndexedChild { index, child ->
            val rect = rectFor(index) ?: return@forEachIndexedChild
            val left = paddingLeft + (rect.x * contentWidth).roundToInt() + halfSpacing
            val top = paddingTop + (rect.y * contentHeight).roundToInt() + halfSpacing
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
        }
    }

    /** The rectangle child [index] occupies right now, or null when it is not shown. */
    private fun rectFor(index: Int): TileRect? = when {
        focusedTileIndex != NO_FOCUS -> if (index == focusedTileIndex) TileRect.FULL else null
        index < preset.tileCount -> preset.tiles[index]
        else -> null
    }

    private fun beginTransition(animate: Boolean) {
        if (!animate || !isLaidOut) return
        // ChangeBounds animates real layout bounds; Fade covers tiles entering and
        // leaving as the tile count changes between presets.
        val transition = TransitionSet().apply {
            ordering = TransitionSet.ORDERING_TOGETHER
            addTransition(ChangeBounds())
            addTransition(Fade())
            duration = animationDuration
            interpolator = Motion.STANDARD
        }
        TransitionManager.beginDelayedTransition(this, transition)
    }

    // =========================================================================
    // Children
    // =========================================================================

    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        if (child.background == null) tileBackground?.constantState?.let {
            child.background = it.newDrawable().mutate()
        }
        attachTileClickListener(child)
    }

    private fun attachTileClickListeners() {
        forEachTile { attachTileClickListener(it) }
    }

    private fun attachTileClickListener(child: View) {
        val listener = onTileClickListener
        if (listener == null) {
            child.setOnClickListener(null)
            child.isClickable = false
            return
        }
        child.setOnClickListener { view ->
            listener.onTileClick(indexOfChild(view), view)
        }
    }

    private inline fun forEachTile(action: (View) -> Unit) {
        for (i in 0 until childCount) action(getChildAt(i))
    }

    private inline fun forEachIndexedChild(action: (Int, View) -> Unit) {
        for (i in 0 until childCount) action(i, getChildAt(i))
    }

    // =========================================================================
    // State preservation
    // =========================================================================

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(STATE_SUPER, super.onSaveInstanceState())
        putInt(STATE_FOCUSED, focusedTileIndex)
        // Only built-in presets can be restored by name; a custom preset is the app's
        // to re-apply, because it may be built from data we cannot serialise.
        putInt(STATE_PRESET, TilesLayoutPreset.BUILT_IN.indexOf(preset))
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state is Bundle) {
            focusedTileIndex = state.getInt(STATE_FOCUSED, NO_FOCUS)
            val presetIndex = state.getInt(STATE_PRESET, -1)
            if (presetIndex >= 0) {
                preset = TilesLayoutPreset.BUILT_IN.getOrElse(presetIndex) { preset }
            }
            @Suppress("DEPRECATION")
            super.onRestoreInstanceState(state.getParcelable(STATE_SUPER))
            return
        }
        super.onRestoreInstanceState(state)
    }

    private companion object {
        const val DEFAULT_SPACING_DP = 4f
        const val NO_FOCUS = -1
        val ZERO_SPEC = MeasureSpec.makeMeasureSpec(0, MeasureSpec.EXACTLY)
        const val STATE_SUPER = "superState"
        const val STATE_FOCUSED = "focusedTileIndex"
        const val STATE_PRESET = "presetIndex"
    }
}
