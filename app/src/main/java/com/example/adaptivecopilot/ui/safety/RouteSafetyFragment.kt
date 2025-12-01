package com.example.adaptivecopilot.ui.safety

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.adaptivecopilot.R
import com.google.android.material.card.MaterialCardView

data class RouteSegmentUiModel(
    val name: String,
    val distance: String,
    val riskLevel: String
)

class RouteSafetyFragment : Fragment(R.layout.fragment_route_safety) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.textRouteSafetyBack).setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        val recycler = view.findViewById<RecyclerView>(R.id.recyclerRouteSegments)
        val adapter = RouteSafetyAdapter()
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter

        val segments = listOf(
            RouteSegmentUiModel("City Streets", "12 min · 8 km", "Low"),
            RouteSegmentUiModel("Highway Stretch", "25 min · 35 km", "Low"),
            RouteSegmentUiModel("Curvy Mountain Road", "18 min · 12 km", "High"),
            RouteSegmentUiModel("Rural Road", "15 min · 18 km", "Medium"),
            RouteSegmentUiModel("Bridge Crossing", "5 min · 3 km", "Medium"),
            RouteSegmentUiModel("City Center", "8 min · 5 km", "Low")
        )
        adapter.submitList(segments)

        bindHeader(view, "LOW", "Mostly highway at night with some curves. One high-risk section ahead.")
        playEntryAnimations(view)
    }

    private fun bindHeader(view: View, risk: String, description: String) {
        val riskChip = view.findViewById<TextView>(R.id.textOverallRisk)
        val summary = view.findViewById<TextView>(R.id.textRouteSummary)
        summary.text = description
        riskChip.text = risk.uppercase()
        val colorRes = when (risk.lowercase()) {
            "high" -> R.color.monitoring_status_high
            "medium" -> R.color.monitoring_status_warning
            else -> R.color.monitoring_status_safe
        }
        riskChip.background = riskChip.background?.mutate()
        riskChip.background?.setTint(ContextCompat.getColor(requireContext(), colorRes))
    }

    private fun playEntryAnimations(root: View) {
        val mainCard = root.findViewById<MaterialCardView>(R.id.cardOverallRisk)
        val list = root.findViewById<RecyclerView>(R.id.recyclerRouteSegments)
        mainCard.alpha = 0f
        mainCard.scaleX = 0.9f
        mainCard.scaleY = 0.9f
        mainCard.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(450)
            .setInterpolator(DecelerateInterpolator())
            .start()

        list.alpha = 0f
        list.translationY = 20f
        list.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(200)
            .setDuration(350)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }
}

private class RouteSafetyAdapter :
    androidx.recyclerview.widget.ListAdapter<RouteSegmentUiModel, RouteSafetyViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RouteSafetyViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_route_segment, parent, false)
        return RouteSafetyViewHolder(view)
    }

    override fun onBindViewHolder(holder: RouteSafetyViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    private object DiffCallback : DiffUtil.ItemCallback<RouteSegmentUiModel>() {
        override fun areItemsTheSame(oldItem: RouteSegmentUiModel, newItem: RouteSegmentUiModel): Boolean =
            oldItem.name == newItem.name

        override fun areContentsTheSame(oldItem: RouteSegmentUiModel, newItem: RouteSegmentUiModel): Boolean =
            oldItem == newItem
    }
}

private class RouteSafetyViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
    private val nameView: TextView = itemView.findViewById(R.id.textSegmentName)
    private val detailsView: TextView = itemView.findViewById(R.id.textSegmentDetails)
    private val riskChip: TextView = itemView.findViewById(R.id.textSegmentRisk)

    fun bind(segment: RouteSegmentUiModel) {
        nameView.text = segment.name
        detailsView.text = segment.distance
        riskChip.text = segment.riskLevel.uppercase()
        val colorRes = when (segment.riskLevel.lowercase()) {
            "high" -> R.color.monitoring_status_high
            "medium" -> R.color.monitoring_status_warning
            else -> R.color.monitoring_status_safe
        }
        riskChip.background = riskChip.background?.mutate()
        riskChip.background?.setTint(ContextCompat.getColor(itemView.context, colorRes))
    }
}

