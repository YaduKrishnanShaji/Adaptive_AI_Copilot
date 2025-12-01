package com.example.adaptivecopilot.ui.analytics

import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.adaptivecopilot.R
import com.example.adaptivecopilot.data.session.DriveSessionRepository
import com.google.android.material.card.MaterialCardView
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import java.util.Locale

data class AnalyticsUiState(
    val totalMinutes: Int = 0,
    val totalAlerts: Int = 0,
    val totalBreaks: Int = 0,
    val riskPercentages: List<Int> = emptyList(),
    val timeLowRisk: String = "0h 00m",
    val timeMediumRisk: String = "0h 00m",
    val timeHighRisk: String = "0h 00m",
    val hazardsReported: Int = 0,
    val longestDriveMinutes: Int = 0,
    val totalDrowsySeconds: Int = 0,
    val totalVeryDrowsySeconds: Int = 0,
    val totalHighRiskEvents: Int = 0,
    val averageMaxRisk: Int = 0,
    val totalYawns: Int = 0,
    val averageYawnsPerSession: Double = 0.0
)

class AnalyticsFragment : Fragment(R.layout.fragment_analytics) {

    private val viewModel: AnalyticsViewModel by viewModels {
        AnalyticsViewModel.Factory(
            DriveSessionRepository.getInstance(requireContext().applicationContext)
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.textAnalyticsBack).setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    bindState(view, state)
                }
            }
        }

        playEntryAnimations(view)
    }

    private fun bindState(root: View, state: AnalyticsUiState) {
        root.findViewById<TextView>(R.id.textTotalTime).text = formatDuration(state.totalMinutes)
        root.findViewById<TextView>(R.id.textTotalAlerts).text = state.totalAlerts.toString()
        root.findViewById<TextView>(R.id.textTotalBreaks).text = state.totalBreaks.toString()

        root.findViewById<TextView>(R.id.textLowRiskTime).text = state.timeLowRisk
        root.findViewById<TextView>(R.id.textMediumRiskTime).text = state.timeMediumRisk
        root.findViewById<TextView>(R.id.textHighRiskTime).text = state.timeHighRisk
        root.findViewById<TextView>(R.id.textHazardCount).text = state.hazardsReported.toString()
        root.findViewById<TextView>(R.id.textLongestDrive).text = formatDuration(state.longestDriveMinutes)
        
        // Display fatigue metrics if available
        val totalDrowsyView = root.findViewById<TextView>(R.id.textTotalDrowsyTime)
        if (totalDrowsyView != null) {
            totalDrowsyView.text = formatSeconds(state.totalDrowsySeconds)
        }
        
        val totalVeryDrowsyView = root.findViewById<TextView>(R.id.textTotalVeryDrowsyTime)
        if (totalVeryDrowsyView != null) {
            totalVeryDrowsyView.text = formatSeconds(state.totalVeryDrowsySeconds)
        }
        
        val totalHighRiskEventsView = root.findViewById<TextView>(R.id.textTotalHighRiskEvents)
        if (totalHighRiskEventsView != null) {
            totalHighRiskEventsView.text = state.totalHighRiskEvents.toString()
        }
        
        val avgMaxRiskView = root.findViewById<TextView>(R.id.textAverageMaxRisk)
        if (avgMaxRiskView != null) {
            avgMaxRiskView.text = getString(R.string.risk_percent_format, state.averageMaxRisk)
        }
        
        val totalYawnsView = root.findViewById<TextView>(R.id.textTotalYawns)
        if (totalYawnsView != null) {
            totalYawnsView.text = state.totalYawns.toString()
        }
        
        val avgYawnsView = root.findViewById<TextView>(R.id.textAverageYawnsPerSession)
        if (avgYawnsView != null) {
            avgYawnsView.text = String.format(java.util.Locale.getDefault(), "%.1f", state.averageYawnsPerSession)
        }

        val chartContainer = root.findViewById<LinearLayout>(R.id.barChartContainer)
        renderBars(chartContainer, state.riskPercentages)
    }

    private fun renderBars(container: LinearLayout, values: List<Int>) {
        container.removeAllViews()
        if (values.isEmpty()) return
        val max = values.maxOrNull() ?: 1
        val maxHeight = resources.getDimensionPixelSize(R.dimen.risk_bar_max_height)
        values.forEachIndexed { index, value ->
            val ratio = value.toFloat() / max
            val height = (maxHeight * ratio).roundToInt().coerceAtLeast(20)
            val bar = View(requireContext()).apply {
                setBackgroundResource(R.drawable.bg_risk_bar)
                layoutParams = LinearLayout.LayoutParams(0, height).apply {
                    weight = 1f
                    marginStart = resources.getDimensionPixelSize(R.dimen.spacing_xs)
                    marginEnd = resources.getDimensionPixelSize(R.dimen.spacing_xs)
                }
            }
            container.addView(bar)
        }
    }

    private fun playEntryAnimations(root: View) {
        val mainCard = root.findViewById<MaterialCardView>(R.id.cardAnalyticsSummary)
        val metricCards = listOf(
            root.findViewById<MaterialCardView>(R.id.cardRiskZone),
            root.findViewById<MaterialCardView>(R.id.cardHazards),
            root.findViewById<MaterialCardView>(R.id.cardLongestDrive),
            root.findViewById<MaterialCardView>(R.id.cardFatigueAnalytics)
        )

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

        metricCards.forEachIndexed { index, card ->
            card.alpha = 0f
            card.translationY = 30f
            card.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(200L + index * 120L)
                .setDuration(350)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun formatDuration(totalMinutes: Int): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return String.format(Locale.getDefault(), "%dh %02dm", hours, minutes)
    }
    
    private fun formatSeconds(seconds: Int): String {
        if (seconds < 60) {
            return getString(R.string.seconds_format, seconds)
        }
        val minutes = seconds / 60
        val hours = minutes / 60
        val remainingMinutes = minutes % 60
        val remainingSeconds = seconds % 60
        return when {
            hours > 0 -> String.format(Locale.getDefault(), "%dh %02dm", hours, remainingMinutes)
            remainingSeconds > 0 -> getString(R.string.minutes_seconds_format, minutes, remainingSeconds)
            else -> getString(R.string.minutes_format, minutes)
        }
    }
}

