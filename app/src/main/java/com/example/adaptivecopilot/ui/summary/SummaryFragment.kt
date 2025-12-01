package com.example.adaptivecopilot.ui.summary

import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.adaptivecopilot.R
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlin.math.roundToInt

class SummaryFragment : Fragment(R.layout.fragment_summary) {

    data class SummaryUiState(
        val durationMinutes: Int,
        val alertsCount: Int,
        val avgRiskPercent: Int,
        val maxRiskPercent: Int = 0,
        val drowsySeconds: Int = 0,
        val veryDrowsySeconds: Int = 0,
        val highRiskEvents: Int = 0,
        val yawnCount: Int = 0
    ) {
        val formattedDuration: String
            get() = if (durationMinutes > 0) {
                val hrs = durationMinutes / 60
                val mins = durationMinutes % 60
                if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
            } else {
                "—"
            }
        val safetyScore: Int
            get() = (100 - avgRiskPercent).coerceIn(0, 100)
        val driveQuality: String
            get() = when {
                avgRiskPercent <= 30 -> "Safe drive"
                avgRiskPercent <= 60 -> "Moderate risk"
                else -> "High risk"
            }
        val chartData: List<Int>
            get() = listOf(
                avgRiskPercent.coerceIn(5, 100),
                (avgRiskPercent * 0.7f).toInt().coerceIn(5, 100),
                (avgRiskPercent * 0.4f).toInt().coerceIn(5, 100)
            )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val state = buildStateFromArgs()
        bindState(view, state)
        playEntryAnimations(view)
        view.findViewById<View>(R.id.textBack).setOnClickListener {
            findNavController().popBackStack(R.id.homeFragment, false)
        }
    }

    private fun buildStateFromArgs(): SummaryUiState {
        val args = arguments ?: Bundle()
        val duration = args.getInt("durationMinutes", 0)
        val alerts = args.getInt("alertsCount", 0)
        val avgRisk = args.getInt("avgRiskPercent", 25)
        val maxRisk = args.getInt("maxRiskPercent", 0)
        val drowsySeconds = args.getInt("drowsySeconds", 0)
        val veryDrowsySeconds = args.getInt("veryDrowsySeconds", 0)
        val highRiskEvents = args.getInt("highRiskEvents", 0)
        val yawnCount = args.getInt("yawnCount", 0)
        return SummaryUiState(
            durationMinutes = duration,
            alertsCount = alerts,
            avgRiskPercent = avgRisk.coerceIn(0, 100),
            maxRiskPercent = maxRisk.coerceIn(0, 100),
            drowsySeconds = drowsySeconds,
            veryDrowsySeconds = veryDrowsySeconds,
            highRiskEvents = highRiskEvents,
            yawnCount = yawnCount
        )
    }

    private fun bindState(root: View, state: SummaryUiState) {
        root.findViewById<TextView>(R.id.textScoreValue).text = state.safetyScore.toString()
        root.findViewById<CircularProgressIndicator>(R.id.progressSafety).progress = state.safetyScore
        root.findViewById<TextView>(R.id.textDriveQuality).text = state.driveQuality

        root.findViewById<TextView>(R.id.textDurationValue).text = state.formattedDuration
        root.findViewById<TextView>(R.id.textAlertsValue).text = state.alertsCount.toString()
        root.findViewById<TextView>(R.id.textAvgRiskValue).text = getString(R.string.risk_percent_format, state.avgRiskPercent)
        
        // Display max risk if available
        val maxRiskView = root.findViewById<TextView>(R.id.textMaxRiskValue)
        if (maxRiskView != null) {
            maxRiskView.text = getString(R.string.risk_percent_format, state.maxRiskPercent)
        }

        root.findViewById<TextView>(R.id.textFocusValue).text = getString(R.string.risk_percent_format, state.safetyScore)
        root.findViewById<TextView>(R.id.textFocusDelta).text = formatDelta(0)
        root.findViewById<LinearProgressIndicator>(R.id.progressFocus).progress = state.safetyScore

        val drowsyPercent = (state.avgRiskPercent / 2).coerceIn(0, 100)
        root.findViewById<TextView>(R.id.textDrowsyValue).text = getString(R.string.risk_percent_format, drowsyPercent)
        root.findViewById<TextView>(R.id.textDrowsyDelta).text = formatDelta(-2)
        root.findViewById<LinearProgressIndicator>(R.id.progressDrowsy).progress = drowsyPercent
        
        // Display fatigue metrics if available
        val drowsySecondsView = root.findViewById<TextView>(R.id.textDrowsySecondsValue)
        if (drowsySecondsView != null) {
            drowsySecondsView.text = formatSeconds(state.drowsySeconds)
        }
        
        val veryDrowsySecondsView = root.findViewById<TextView>(R.id.textVeryDrowsySecondsValue)
        if (veryDrowsySecondsView != null) {
            veryDrowsySecondsView.text = formatSeconds(state.veryDrowsySeconds)
        }
        
        val highRiskEventsView = root.findViewById<TextView>(R.id.textHighRiskEventsValue)
        if (highRiskEventsView != null) {
            highRiskEventsView.text = state.highRiskEvents.toString()
        }
        
        val yawnCountView = root.findViewById<TextView>(R.id.textYawnCountValue)
        if (yawnCountView != null) {
            yawnCountView.text = state.yawnCount.toString()
        }

        root.findViewById<TextView>(R.id.textStressValue).text = getString(R.string.risk_percent_format, state.avgRiskPercent)
        root.findViewById<TextView>(R.id.textStressDelta).text = formatDelta(3)
        root.findViewById<LinearProgressIndicator>(R.id.progressStress).progress = state.avgRiskPercent

        val barContainer = root.findViewById<LinearLayout>(R.id.riskBarContainer)
        renderRiskBars(barContainer, state.chartData)
    }

    private fun renderRiskBars(container: LinearLayout, points: List<Int>) {
        val max = points.maxOrNull()?.takeIf { it > 0 } ?: 1
        val maxHeight = resources.getDimensionPixelSize(R.dimen.risk_bar_max_height)
        val spacing = resources.getDimensionPixelSize(R.dimen.risk_bar_spacing)
        container.removeAllViews()

        points.forEach { value ->
            val ratio = value / max.toFloat()
            val height = (maxHeight * ratio).roundToInt().coerceAtLeast(spacing)
            val params = LinearLayout.LayoutParams(0, height).apply {
                weight = 1f
                leftMargin = spacing / 2
                rightMargin = spacing / 2
            }
            val bar = View(requireContext()).apply {
                setBackgroundResource(R.drawable.bg_risk_bar)
            }
            container.addView(bar, params)
        }
    }

    private fun playEntryAnimations(root: View) {
        val mainCard = root.findViewById<MaterialCardView>(R.id.cardSummary)
        val statCards = listOf(
            root.findViewById<MaterialCardView>(R.id.cardFocus),
            root.findViewById<MaterialCardView>(R.id.cardDrowsiness),
            root.findViewById<MaterialCardView>(R.id.cardStress),
            root.findViewById<MaterialCardView>(R.id.cardFatigueMetrics)
        )

        mainCard.apply {
            alpha = 0f
            scaleX = 0.9f
            scaleY = 0.9f
            animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(450)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        statCards.forEachIndexed { index, card ->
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

    private fun formatDelta(value: Int): String {
        val prefix = if (value >= 0) "+" else ""
        return "$prefix$value% vs last drive"
    }
    
    private fun formatSeconds(seconds: Int): String {
        if (seconds < 60) {
            return getString(R.string.seconds_format, seconds)
        }
        val minutes = seconds / 60
        val remainingSeconds = seconds % 60
        return if (remainingSeconds > 0) {
            getString(R.string.minutes_seconds_format, minutes, remainingSeconds)
        } else {
            getString(R.string.minutes_format, minutes)
        }
    }
}
