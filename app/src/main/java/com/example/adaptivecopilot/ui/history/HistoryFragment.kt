package com.example.adaptivecopilot.ui.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.adaptivecopilot.R
import com.example.adaptivecopilot.data.session.DriveSessionRepository
import kotlinx.coroutines.launch

data class HistorySession(
    val id: Long,
    val date: String,
    val duration: String,
    val alerts: Int,
    val riskLevel: String,
    val maxRisk: Int = 0,
    val drowsySeconds: Int = 0,
    val veryDrowsySeconds: Int = 0,
    val highRiskEvents: Int = 0,
    val yawnCount: Int = 0
)

class HistoryFragment : Fragment(R.layout.fragment_history) {

    private lateinit var viewModel: HistoryViewModel
    private val historyAdapter = HistoryAdapter()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(
            this,
            HistoryViewModel.Factory(
                DriveSessionRepository.getInstance(requireContext().applicationContext)
            )
        )[HistoryViewModel::class.java]

        val recycler = view.findViewById<RecyclerView>(R.id.recyclerHistory)
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = historyAdapter
        val emptyView = view.findViewById<View>(R.id.textHistoryEmpty)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.sessions.collect { sessions ->
                    historyAdapter.submitList(sessions)
                    recycler.isVisible = sessions.isNotEmpty()
                    emptyView.isVisible = sessions.isEmpty()
                }
            }
        }

        // Set click listener for adapter items
        historyAdapter.onItemClick = { sessionId ->
            findNavController().navigate(
                R.id.action_historyFragment_to_sessionDetailFragment,
                androidx.core.os.bundleOf("sessionId" to sessionId)
            )
        }

        view.findViewById<View>(R.id.textHistoryBack).setOnClickListener {
            findNavController().popBackStack()
        }
    }
}

private class HistoryAdapter :
    ListAdapter<HistorySession, HistoryViewHolder>(object : DiffUtil.ItemCallback<HistorySession>() {
        override fun areItemsTheSame(oldItem: HistorySession, newItem: HistorySession): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: HistorySession, newItem: HistorySession): Boolean =
            oldItem == newItem
    }) {

    var onItemClick: ((Long) -> Unit)? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history_session, parent, false)
        return HistoryViewHolder(view) { sessionId ->
            onItemClick?.invoke(sessionId)
        }
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(getItem(position), position)
    }
}

private class HistoryViewHolder(
    itemView: View,
    private val onItemClick: (Long) -> Unit
) : RecyclerView.ViewHolder(itemView) {

    private val dateView: TextView = itemView.findViewById(R.id.textSessionDate)
    private val durationView: TextView = itemView.findViewById(R.id.textDuration)
    private val alertsView: TextView = itemView.findViewById(R.id.textAlerts)
    private val riskChip: TextView = itemView.findViewById(R.id.textRiskChip)
    private val fatigueMetricsView: TextView? = itemView.findViewById(R.id.textFatigueMetrics)

    init {
        itemView.setOnClickListener {
            val session = (itemView.tag as? HistorySession)
            session?.let { onItemClick(it.id) }
        }
    }

    fun bind(session: HistorySession, position: Int) {
        itemView.tag = session
        dateView.text = session.date
        durationView.text = session.duration
        alertsView.text = itemView.context.getString(R.string.history_alerts_format, session.alerts)
        riskChip.text = session.riskLevel.uppercase()
        applyChipTint(session.riskLevel)
        
        // Display fatigue metrics if available
        if (fatigueMetricsView != null) {
            val metrics: MutableList<String> = mutableListOf()
            val context = itemView.context
            if (session.maxRisk > 0) {
                metrics.add(context.getString(R.string.max_risk_format, session.maxRisk))
            }
            if (session.drowsySeconds > 0) {
                metrics.add(context.getString(R.string.drowsy_format, formatSeconds(session.drowsySeconds)))
            }
            if (session.veryDrowsySeconds > 0) {
                metrics.add(context.getString(R.string.very_drowsy_format, formatSeconds(session.veryDrowsySeconds)))
            }
            if (session.highRiskEvents > 0) {
                metrics.add(context.getString(R.string.high_risk_events_format, session.highRiskEvents))
            }
            if (session.yawnCount > 0) {
                metrics.add(context.getString(R.string.yawns_format, session.yawnCount))
            }
            if (metrics.isNotEmpty()) {
                fatigueMetricsView.text = metrics.joinToString(separator = " · ")
                fatigueMetricsView.visibility = View.VISIBLE
            } else {
                fatigueMetricsView.visibility = View.GONE
            }
        }
        
        animateIfNeeded(position)
    }
    
    private fun formatSeconds(seconds: Int): String {
        if (seconds < 60) {
            return itemView.context.getString(R.string.seconds_format, seconds)
        }
        val minutes = seconds / 60
        val remainingSeconds = seconds % 60
        return if (remainingSeconds > 0) {
            itemView.context.getString(R.string.minutes_seconds_format, minutes, remainingSeconds)
        } else {
            itemView.context.getString(R.string.minutes_format, minutes)
        }
    }

    private fun applyChipTint(level: String) {
        val (colorRes, textColorRes) = when (level.lowercase()) {
            "high" -> R.color.monitoring_status_high to android.R.color.white
            "medium" -> R.color.monitoring_status_warning to android.R.color.black
            else -> R.color.monitoring_status_safe to android.R.color.black
        }
        val base = AppCompatResources.getDrawable(itemView.context, R.drawable.bg_risk_chip)
        base?.let {
            val wrapped = DrawableCompat.wrap(it.mutate())
            DrawableCompat.setTint(wrapped, itemView.context.getColor(colorRes))
            riskChip.background = wrapped
        }
        riskChip.setTextColor(itemView.context.getColor(textColorRes))
    }

    private fun animateIfNeeded(position: Int) {
        if (itemView.alpha == 1f) return
        itemView.alpha = 0f
        itemView.translationY = 30f
        itemView.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(100L * position)
            .setDuration(350L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }
}

