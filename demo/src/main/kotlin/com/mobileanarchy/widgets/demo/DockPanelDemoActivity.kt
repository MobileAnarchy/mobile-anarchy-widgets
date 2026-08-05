package com.mobileanarchy.widgets.demo

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mobileanarchy.widgets.demo.databinding.ActivityDockPanelBinding
import com.mobileanarchy.widgets.dockpanel.DockPanel

/**
 * A filter panel over a live list.
 *
 * The thing to notice: while the panel is open you can still scroll the list behind it.
 * That is the difference between `DockPanel` and `DrawerLayout` — no scrim, nothing
 * blocked, so a panel can be a persistent tool rather than a modal detour.
 *
 * It also shows two widgets composing: the debounced [com.mobileanarchy.widgets.edittext.ThresholdEditText]
 * inside the panel filters the list without firing a query per keystroke.
 */
class DockPanelDemoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDockPanelBinding
    private val adapter = ItemAdapter()

    /** Stand-in dataset. In a real app this would come from a repository. */
    private val allItems = List(120) { index ->
        "%s %02d".format(PREFIXES[index % PREFIXES.size], index + 1)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDockPanelBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.appBar.toolbar.setTitle(R.string.demo_dock_panel)
        binding.appBar.toolbar.setNavigationOnClickListener { finish() }
        binding.positionCard.padForBottomSystemBars()
        binding.edgeGroup.check(R.id.dockEnd)

        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        applyFilter("")

        // Fires 250ms after the user stops typing, not on every keystroke.
        binding.filterField.doOnThresholdTextChanged { text ->
            applyFilter(text?.toString().orEmpty())
        }

        binding.edgeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            moveTo(
                when (checkedId) {
                    R.id.dockStart -> DockPanel.DockPosition.START
                    R.id.dockTop -> DockPanel.DockPosition.TOP
                    R.id.dockBottom -> DockPanel.DockPosition.BOTTOM
                    else -> DockPanel.DockPosition.END
                },
            )
        }
    }

    private fun applyFilter(query: String) {
        val matches = if (query.isBlank()) {
            allItems
        } else {
            allItems.filter { it.contains(query, ignoreCase = true) }
        }
        adapter.submit(matches)
        binding.resultCount.text =
            getString(R.string.dock_filter_count, matches.size, allItems.size)

        // A chip beats a toast for showing an active filter: it persists, and it says what
        // the filter actually is.
        binding.filterChip.isVisible = query.isNotBlank()
        if (query.isNotBlank()) binding.filterChip.text = query
    }

    /**
     * Moving the panel is two things: telling the panel which edge it belongs to, and
     * telling its parent where to sit. The panel does the first; the second is ordinary
     * layout work, spelled out here rather than hidden.
     *
     * START and END are used in preference to LEFT and RIGHT so the panel mirrors
     * correctly in a right-to-left locale.
     */
    private fun moveTo(position: DockPanel.DockPosition) {
        binding.dockPanel.position = position

        val params = binding.dockPanel.layoutParams as FrameLayout.LayoutParams
        if (position.isHorizontalEdge()) {
            params.width = FrameLayout.LayoutParams.WRAP_CONTENT
            params.height = FrameLayout.LayoutParams.MATCH_PARENT
        } else {
            params.width = FrameLayout.LayoutParams.MATCH_PARENT
            params.height = FrameLayout.LayoutParams.WRAP_CONTENT
        }
        params.gravity = when (position) {
            DockPanel.DockPosition.START -> Gravity.START
            DockPanel.DockPosition.END -> Gravity.END
            DockPanel.DockPosition.LEFT -> Gravity.LEFT
            DockPanel.DockPosition.RIGHT -> Gravity.RIGHT
            DockPanel.DockPosition.TOP -> Gravity.TOP
            DockPanel.DockPosition.BOTTOM -> Gravity.BOTTOM
        }
        binding.dockPanel.layoutParams = params
    }

    private fun DockPanel.DockPosition.isHorizontalEdge(): Boolean = this in setOf(
        DockPanel.DockPosition.START,
        DockPanel.DockPosition.END,
        DockPanel.DockPosition.LEFT,
        DockPanel.DockPosition.RIGHT,
    )

    /** The plainest adapter that will do the job. */
    private class ItemAdapter : RecyclerView.Adapter<ItemAdapter.ViewHolder>() {

        private var items: List<String> = emptyList()

        class ViewHolder(val label: TextView) : RecyclerView.ViewHolder(label)

        @SuppressWarnings("NotifyDataSetChanged")
        fun submit(newItems: List<String>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_device, parent, false) as TextView
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.label.text = items[position]
        }

        override fun getItemCount(): Int = items.size
    }

    private companion object {
        val PREFIXES = listOf("Sensor", "Camera", "Relay", "Motor", "Beacon", "Gateway")
    }
}
