package com.mobileanarchy.widgets.dockpanel

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * Covers the state machine and the geometry — the parts a host app depends on. Animation
 * is switched off with `animate = false` so assertions describe the settled state rather
 * than racing a `ValueAnimator`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DockPanelTest {

    private lateinit var controller: ActivityController<Activity>
    private lateinit var activity: Activity
    private lateinit var panel: DockPanel

    @Before
    fun setUp() {
        controller = Robolectric.buildActivity(Activity::class.java)
        activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        controller.setup()

        panel = buildPanel()
    }

    @After
    fun tearDown() {
        controller.close()
    }

    /** A panel with one fixed-size content child, attached and laid out. */
    private fun buildPanel(position: DockPanel.DockPosition = DockPanel.DockPosition.START): DockPanel {
        val root = FrameLayout(activity)
        activity.setContentView(root)

        return DockPanel(activity).apply {
            id = View.generateViewId()
            this.position = position
            addView(
                TextView(activity).apply {
                    text = "panel content"
                    layoutParams = FrameLayout.LayoutParams(CONTENT_WIDTH, CONTENT_HEIGHT)
                },
            )
            root.addView(this)
            measureAndLayout(this)
        }
    }

    /**
     * Measures with AT_MOST rather than EXACTLY so the panel reports the size it actually
     * wants. Under an EXACTLY spec it can only ever report the size it was handed, which
     * would make the collapse assertions vacuous.
     */
    private fun measureAndLayout(view: View) {
        val widthSpec = View.MeasureSpec.makeMeasureSpec(ROOT_SIZE, View.MeasureSpec.AT_MOST)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(ROOT_SIZE, View.MeasureSpec.AT_MOST)
        view.measure(widthSpec, heightSpec)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
    }

    // =========================================================================
    // Open / close state
    // =========================================================================

    @Test
    fun `starts open by default`() {
        assertThat(panel.isOpen).isTrue()
    }

    @Test
    fun `close then open returns to open`() {
        panel.close(animate = false)
        assertThat(panel.isOpen).isFalse()

        panel.open(animate = false)
        assertThat(panel.isOpen).isTrue()
    }

    @Test
    fun `toggle flips the state`() {
        val initial = panel.isOpen
        panel.toggle(animate = false)
        assertThat(panel.isOpen).isNotEqualTo(initial)

        panel.toggle(animate = false)
        assertThat(panel.isOpen).isEqualTo(initial)
    }

    @Test
    fun `the state change listener reports opening and closing`() {
        val states = mutableListOf<Boolean>()
        panel.onStateChangeListener = object : DockPanel.OnStateChangeListener {
            override fun onStateChanged(panel: DockPanel, open: Boolean) {
                states += open
            }
        }

        panel.close(animate = false)
        panel.open(animate = false)

        assertThat(states).containsExactly(false, true).inOrder()
    }

    // =========================================================================
    // Geometry
    // =========================================================================

    @Test
    fun `the handle stays visible when the panel is closed`() {
        panel.close(animate = false)
        measureAndLayout(panel)

        // This is the entire point of a dock panel: retracting must not take the
        // affordance that brings it back with it.
        assertThat(panel.handle.visibility).isEqualTo(View.VISIBLE)
        assertThat(panel.handle.measuredWidth).isGreaterThan(0)
    }

    @Test
    fun `closing collapses the panel to roughly the handle size`() {
        measureAndLayout(panel)
        val openWidth = panel.measuredWidth

        panel.close(animate = false)
        measureAndLayout(panel)

        assertThat(panel.measuredWidth).isLessThan(openWidth)
        assertThat(panel.measuredWidth).isAtMost(panel.handle.measuredWidth + SLACK)
    }

    @Test
    fun `a horizontal panel lays out horizontally and a vertical one vertically`() {
        assertThat(panel.orientation).isEqualTo(android.widget.LinearLayout.HORIZONTAL)

        panel.position = DockPanel.DockPosition.BOTTOM
        assertThat(panel.orientation).isEqualTo(android.widget.LinearLayout.VERTICAL)
    }

    @Test
    fun `every dock position lays out without error and keeps the handle`() {
        DockPanel.DockPosition.entries.forEach { position ->
            val fresh = buildPanel(position)
            fresh.close(animate = false)
            measureAndLayout(fresh)
            assertThat(fresh.handle.visibility).isEqualTo(View.VISIBLE)

            fresh.open(animate = false)
            measureAndLayout(fresh)
            assertThat(fresh.isOpen).isTrue()
        }
    }

    // =========================================================================
    // Right-to-left
    // =========================================================================

    @Test
    fun `START resolves to the left edge in a left-to-right layout`() {
        assertThat(DockPanel.DockPosition.START.resolve(isRtl = false))
            .isEqualTo(DockPanel.DockPosition.LEFT)
        assertThat(DockPanel.DockPosition.END.resolve(isRtl = false))
            .isEqualTo(DockPanel.DockPosition.RIGHT)
    }

    @Test
    fun `START resolves to the right edge in a right-to-left layout`() {
        assertThat(DockPanel.DockPosition.START.resolve(isRtl = true))
            .isEqualTo(DockPanel.DockPosition.RIGHT)
        assertThat(DockPanel.DockPosition.END.resolve(isRtl = true))
            .isEqualTo(DockPanel.DockPosition.LEFT)
    }

    @Test
    fun `LEFT and RIGHT ignore layout direction`() {
        // The whole reason both spellings exist: these must not mirror.
        assertThat(DockPanel.DockPosition.LEFT.resolve(isRtl = true))
            .isEqualTo(DockPanel.DockPosition.LEFT)
        assertThat(DockPanel.DockPosition.RIGHT.resolve(isRtl = true))
            .isEqualTo(DockPanel.DockPosition.RIGHT)
    }

    @Test
    fun `retraction direction mirrors for START but not for LEFT`() {
        assertThat(DockPanel.DockPosition.START.retractsTowardsOrigin(isRtl = false)).isTrue()
        assertThat(DockPanel.DockPosition.START.retractsTowardsOrigin(isRtl = true)).isFalse()

        assertThat(DockPanel.DockPosition.LEFT.retractsTowardsOrigin(isRtl = false)).isTrue()
        assertThat(DockPanel.DockPosition.LEFT.retractsTowardsOrigin(isRtl = true)).isTrue()
    }

    @Test
    fun `TOP and BOTTOM are unaffected by layout direction`() {
        listOf(DockPanel.DockPosition.TOP, DockPanel.DockPosition.BOTTOM).forEach { position ->
            assertThat(position.resolve(isRtl = true)).isEqualTo(position)
            assertThat(position.isHorizontal).isFalse()
        }
    }

    // =========================================================================
    // State preservation
    // =========================================================================

    @Test
    fun `the closed state survives save and restore`() {
        panel.close(animate = false)
        assertThat(roundTripState(panel, startOpen = true).isOpen).isFalse()
    }

    @Test
    fun `the open state survives save and restore`() {
        panel.open(animate = false)
        assertThat(roundTripState(panel, startOpen = false).isOpen).isTrue()
    }

    /**
     * Saves [source]'s state through the real view-hierarchy mechanism the framework uses
     * on rotation, and restores it into a fresh panel in the opposite state.
     */
    private fun roundTripState(source: DockPanel, startOpen: Boolean): DockPanel {
        val container = android.util.SparseArray<android.os.Parcelable>()
        source.saveHierarchyState(container)

        return buildPanel().apply {
            id = source.id
            if (startOpen) open(animate = false) else close(animate = false)
            restoreHierarchyState(container)
        }
    }

    // =========================================================================
    // Content adoption
    // =========================================================================

    @Test
    fun `content declared inside the tag becomes the panel body`() {
        // 1.x took the content as a layout resource id; children are the 2.0 contract.
        val labels = mutableListOf<String>()
        fun collect(view: View) {
            if (view is TextView) labels += view.text.toString()
            if (view is android.view.ViewGroup) {
                for (i in 0 until view.childCount) collect(view.getChildAt(i))
            }
        }
        collect(panel)

        assertThat(labels).contains("panel content")
    }

    @Test
    fun `the panel holds exactly the content container and the handle`() {
        assertThat(panel.childCount).isEqualTo(2)
        assertThat((0 until panel.childCount).map { panel.getChildAt(it) })
            .contains(panel.handle)
    }

    private companion object {
        const val ROOT_SIZE = 1000
        const val CONTENT_WIDTH = 240
        const val CONTENT_HEIGHT = 400
        const val SLACK = 4
    }
}
