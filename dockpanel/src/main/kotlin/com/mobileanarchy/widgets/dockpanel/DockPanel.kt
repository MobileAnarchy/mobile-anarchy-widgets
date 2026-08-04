package com.mobileanarchy.widgets.dockpanel

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.core.content.withStyledAttributes
import androidx.core.view.isNotEmpty
import androidx.core.view.isVisible
import com.mobileanarchy.widgets.core.Motion
import com.mobileanarchy.widgets.core.dpToPxInt
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A non-modal panel that docks to any one of the four screen edges and retracts behind a
 * handle. Unlike `DrawerLayout` it does not dim or block the content behind it, and unlike
 * `BottomSheetBehavior` it is not limited to the bottom edge.
 *
 * Put your content straight inside the tag; the handle is created for you:
 * ```
 * <com.mobileanarchy.widgets.dockpanel.DockPanel
 *     android:layout_width="wrap_content"
 *     android:layout_height="match_parent"
 *     app:dock_position="left"
 *     app:dock_open="false">
 *
 *     <LinearLayout ... >  <!-- your panel content -->
 *
 * </com.mobileanarchy.widgets.dockpanel.DockPanel>
 * ```
 *
 * In 1.x the content had to be passed as a layout resource id and the panel used the
 * legacy `Animation` API, which animated only where the panel was *drawn*. This version
 * animates the content's real measured size, so hit testing and focus stay correct
 * throughout the transition.
 */
public class DockPanel @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {

    /** Which screen edge the panel is docked to. */
    public enum class DockPosition {
        LEFT, TOP, RIGHT, BOTTOM;

        /** True when the panel slides horizontally. */
        internal val isHorizontal: Boolean get() = this == LEFT || this == RIGHT

        internal companion object {
            fun fromAttr(value: Int): DockPosition = entries.getOrElse(value) { LEFT }
        }
    }

    /** Notified when the panel opens or closes. */
    public interface OnStateChangeListener {
        /** [open] is true when the panel has finished opening. */
        public fun onStateChanged(panel: DockPanel, open: Boolean)
    }

    // =========================================================================
    // Views
    // =========================================================================

    private val contentContainer = FrameLayout(context)

    /** The button that opens and closes the panel. Style it freely. */
    public val handle: ImageButton = ImageButton(context)

    // =========================================================================
    // Configuration
    // =========================================================================

    /** Which edge the panel docks to. Changing this re-lays out the panel. */
    public var position: DockPosition = DockPosition.LEFT
        set(value) {
            field = value
            applyPosition()
        }

    /** Duration of the open/close animation, in milliseconds. */
    public var animationDuration: Long = Motion.DEFAULT_DURATION_MS

    /** Whether dragging the handle opens and closes the panel. */
    public var swipeToToggle: Boolean = true

    /** Set to be notified of open/close transitions. */
    public var onStateChangeListener: OnStateChangeListener? = null

    /** True when the panel is fully or partly open. */
    public val isOpen: Boolean
        get() = openFraction > 0f

    // =========================================================================
    // Animation state
    // =========================================================================

    /** 0 = fully retracted, 1 = fully extended. The single source of truth. */
    private var openFraction: Float = 1f

    /** Natural size of the content along the docking axis, in pixels. */
    private var contentNaturalSize: Int = 0

    private var animator: ValueAnimator? = null

    // =========================================================================
    // Drag tracking
    // =========================================================================

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val minFlingVelocity = ViewConfiguration.get(context).scaledMinimumFlingVelocity
    private var velocityTracker: VelocityTracker? = null
    private var dragStartCoordinate = 0f
    private var dragStartFraction = 0f
    private var isDragging = false

    init {
        // Read attributes before the first child is inflated, so onFinishInflate can
        // assemble everything in the right order.
        var startOpen = true
        var handleSize = context.dpToPxInt(DEFAULT_HANDLE_SIZE_DP)
        var handleDrawableRes = R.drawable.maw_ic_dock_handle
        var handleBackgroundColor = Color.TRANSPARENT

        context.withStyledAttributes(attrs, R.styleable.DockPanel, defStyleAttr, 0) {
            position = DockPosition.fromAttr(getInt(R.styleable.DockPanel_dock_position, 0))
            startOpen = getBoolean(R.styleable.DockPanel_dock_open, true)
            animationDuration = getInt(
                R.styleable.DockPanel_dock_animationDuration,
                Motion.DEFAULT_DURATION_MS.toInt(),
            ).toLong()
            swipeToToggle = getBoolean(R.styleable.DockPanel_dock_swipeToToggle, true)
            handleSize = getDimensionPixelSize(
                R.styleable.DockPanel_dock_handleSize,
                context.dpToPxInt(DEFAULT_HANDLE_SIZE_DP),
            )
            handleDrawableRes = getResourceId(
                R.styleable.DockPanel_dock_handleDrawable,
                R.drawable.maw_ic_dock_handle,
            )
            handleBackgroundColor =
                getColor(R.styleable.DockPanel_dock_handleBackground, Color.TRANSPARENT)
        }

        openFraction = if (startOpen) 1f else 0f

        handle.apply {
            setImageResource(handleDrawableRes)
            setBackgroundColor(handleBackgroundColor)
            scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
            // Note: LinearLayout.LayoutParams' third argument is weight, not gravity.
            layoutParams = LayoutParams(handleSize, handleSize).apply { gravity = Gravity.CENTER }
            setOnClickListener { toggle() }
        }

        applyPosition()
    }

    /**
     * Adopts whatever the developer declared inside the tag as the panel's content, then
     * assembles content + handle in the order the docking edge requires.
     */
    override fun onFinishInflate() {
        super.onFinishInflate()

        val declaredChildren = (0 until childCount).map { getChildAt(it) }
        removeAllViews()
        declaredChildren.forEach { child ->
            contentContainer.addView(child, child.layoutParams ?: generateDefaultLayoutParams())
        }

        contentContainer.isVisible = openFraction > 0f
        assembleChildren()
        updateHandleAppearance()
    }

    private fun assembleChildren() {
        removeAllViews()
        // The handle always sits on the *inner* side, so it stays on screen when the
        // content retracts past the edge.
        if (position == DockPosition.LEFT || position == DockPosition.TOP) {
            addView(contentContainer)
            addView(handle)
        } else {
            addView(handle)
            addView(contentContainer)
        }
        applyContentLayoutParams()
    }

    private fun applyPosition() {
        orientation = if (position.isHorizontal) HORIZONTAL else VERTICAL
        gravity = when (position) {
            DockPosition.LEFT -> Gravity.START or Gravity.CENTER_VERTICAL
            DockPosition.RIGHT -> Gravity.END or Gravity.CENTER_VERTICAL
            DockPosition.TOP -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
            DockPosition.BOTTOM -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }
        if (isNotEmpty()) {
            assembleChildren()
            updateHandleAppearance()
        }
    }

    private fun applyContentLayoutParams() {
        val params = contentContainer.layoutParams as? LayoutParams
            ?: LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        if (position.isHorizontal) {
            params.width = LayoutParams.WRAP_CONTENT
            params.height = LayoutParams.MATCH_PARENT
        } else {
            params.width = LayoutParams.MATCH_PARENT
            params.height = LayoutParams.WRAP_CONTENT
        }
        contentContainer.layoutParams = params
    }

    // =========================================================================
    // Public API
    // =========================================================================

    /** Opens the panel. */
    @JvmOverloads
    public fun open(animate: Boolean = true) {
        animateTo(targetFraction = 1f, animate = animate)
    }

    /** Closes the panel, leaving only the handle visible. */
    @JvmOverloads
    public fun close(animate: Boolean = true) {
        animateTo(targetFraction = 0f, animate = animate)
    }

    /** Opens the panel if it is closed, closes it if it is open. */
    @JvmOverloads
    public fun toggle(animate: Boolean = true) {
        if (isOpen) close(animate) else open(animate)
    }

    // =========================================================================
    // Sizing and animation
    // =========================================================================

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Capture the content's natural size whenever it is measured unconstrained,
        // so a partly-open panel always knows what "fully open" means.
        if (openFraction == 1f) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            val measured =
                if (position.isHorizontal) contentContainer.measuredWidth
                else contentContainer.measuredHeight
            if (measured > 0) contentNaturalSize = measured
            return
        }

        if (contentNaturalSize == 0) measureContentNaturalSize(widthMeasureSpec, heightMeasureSpec)
        applyFractionToLayoutParams()
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun measureContentNaturalSize(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wasVisible = contentContainer.isVisible
        contentContainer.isVisible = true

        val unconstrained = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        if (position.isHorizontal) {
            contentContainer.measure(unconstrained, heightMeasureSpec)
            contentNaturalSize = contentContainer.measuredWidth
        } else {
            contentContainer.measure(widthMeasureSpec, unconstrained)
            contentNaturalSize = contentContainer.measuredHeight
        }

        contentContainer.isVisible = wasVisible
    }

    private fun applyFractionToLayoutParams() {
        val params = contentContainer.layoutParams as LayoutParams
        val size = (contentNaturalSize * openFraction).roundToInt()
        if (position.isHorizontal) params.width = size else params.height = size
        contentContainer.layoutParams = params
        contentContainer.isVisible = size > 0
    }

    private fun animateTo(targetFraction: Float, animate: Boolean) {
        animator?.cancel()

        if (!animate || !isLaidOut) {
            setFraction(targetFraction)
            notifyStateChanged(targetFraction > 0f)
            return
        }

        animator = ValueAnimator.ofFloat(openFraction, targetFraction).apply {
            duration = (animationDuration * abs(targetFraction - openFraction)).toLong()
                .coerceAtLeast(MIN_ANIMATION_MS)
            interpolator =
                if (targetFraction > openFraction) Motion.EMPHASIZED_DECELERATE
                else Motion.EMPHASIZED_ACCELERATE
            addUpdateListener { setFraction(it.animatedValue as Float) }
            doOnAnimationEnd {
                setFraction(targetFraction)
                notifyStateChanged(targetFraction > 0f)
            }
            start()
        }
    }

    private inline fun ValueAnimator.doOnAnimationEnd(crossinline action: () -> Unit) {
        addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) = action()
        })
    }

    private fun setFraction(fraction: Float) {
        openFraction = fraction.coerceIn(0f, 1f)
        if (openFraction == 1f) {
            val params = contentContainer.layoutParams as LayoutParams
            if (position.isHorizontal) {
                params.width = LayoutParams.WRAP_CONTENT
            } else {
                params.height = LayoutParams.WRAP_CONTENT
            }
            contentContainer.layoutParams = params
            contentContainer.isVisible = true
        } else {
            applyFractionToLayoutParams()
        }
        updateHandleAppearance()
        requestLayout()
    }

    private fun notifyStateChanged(open: Boolean) {
        onStateChangeListener?.onStateChanged(this, open)
    }

    /**
     * Points the handle's chevron the way the panel will move, and keeps its
     * content description honest for screen readers.
     */
    private fun updateHandleAppearance() {
        // The default chevron points left at 0 degrees.
        val closedRotation = when (position) {
            DockPosition.LEFT -> 0f
            DockPosition.RIGHT -> 180f
            DockPosition.TOP -> 90f
            DockPosition.BOTTOM -> 270f
        }
        handle.rotation = if (openFraction > 0.5f) closedRotation else closedRotation + 180f
        handle.contentDescription = context.getString(
            if (openFraction > 0.5f) R.string.maw_dock_collapse else R.string.maw_dock_expand,
        )
    }

    // =========================================================================
    // Drag to open/close
    // =========================================================================

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!swipeToToggle || !isEnabled) return false

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Only a drag that starts on the handle should move the panel; drags that
                // start on the content belong to the content (lists, sliders, and so on).
                if (!isPointInsideHandle(ev.x, ev.y)) return false
                dragStartCoordinate = if (position.isHorizontal) ev.x else ev.y
                dragStartFraction = openFraction
                isDragging = false
                velocityTracker = VelocityTracker.obtain().apply { addMovement(ev) }
            }

            MotionEvent.ACTION_MOVE -> {
                val current = if (position.isHorizontal) ev.x else ev.y
                if (abs(current - dragStartCoordinate) > touchSlop) {
                    isDragging = true
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> releaseVelocityTracker()
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!swipeToToggle || !isEnabled) return super.onTouchEvent(event)
        velocityTracker?.addMovement(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (!isDragging || contentNaturalSize == 0) return true
                val current = if (position.isHorizontal) event.x else event.y
                val delta = current - dragStartCoordinate
                // Dragging away from the docked edge opens the panel.
                val directedDelta =
                    if (position == DockPosition.LEFT || position == DockPosition.TOP) delta
                    else -delta
                setFraction(dragStartFraction + directedDelta / contentNaturalSize)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isDragging) {
                    releaseVelocityTracker()
                    // A touch that ended without ever becoming a drag is a plain tap, so
                    // route it through performClick() for accessibility services and for
                    // any OnClickListener the host set on the panel.
                    if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
                    return super.onTouchEvent(event)
                }
                settleAfterDrag()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /**
     * The panel itself has no click behaviour — [handle] is the clickable element, and it is
     * a real focusable button with its own content description. This override exists so the
     * accessibility contract for a view that consumes touch events is satisfied explicitly
     * rather than by omission.
     */
    override fun performClick(): Boolean = super.performClick()

    private fun settleAfterDrag() {
        val tracker = velocityTracker
        tracker?.computeCurrentVelocity(VELOCITY_UNITS)
        val velocity = when {
            tracker == null -> 0f
            position.isHorizontal -> tracker.xVelocity
            else -> tracker.yVelocity
        }
        val directedVelocity =
            if (position == DockPosition.LEFT || position == DockPosition.TOP) velocity
            else -velocity

        // A deliberate flick wins over where the finger happened to stop.
        val shouldOpen = when {
            abs(directedVelocity) > minFlingVelocity -> directedVelocity > 0
            else -> openFraction >= 0.5f
        }
        releaseVelocityTracker()
        isDragging = false
        animateTo(if (shouldOpen) 1f else 0f, animate = true)
    }

    private fun releaseVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun isPointInsideHandle(x: Float, y: Float): Boolean =
        x >= handle.left && x <= handle.right && y >= handle.top && y <= handle.bottom

    // =========================================================================
    // State preservation
    // =========================================================================

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(STATE_SUPER, super.onSaveInstanceState())
        putBoolean(STATE_OPEN, isOpen)
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state is Bundle) {
            openFraction = if (state.getBoolean(STATE_OPEN, true)) 1f else 0f
            @Suppress("DEPRECATION")
            super.onRestoreInstanceState(state.getParcelable(STATE_SUPER))
            setFraction(openFraction)
            return
        }
        super.onRestoreInstanceState(state)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        releaseVelocityTracker()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val DEFAULT_HANDLE_SIZE_DP = 40f
        const val MIN_ANIMATION_MS = 80L
        const val VELOCITY_UNITS = 1000
        const val STATE_SUPER = "superState"
        const val STATE_OPEN = "open"
    }
}
