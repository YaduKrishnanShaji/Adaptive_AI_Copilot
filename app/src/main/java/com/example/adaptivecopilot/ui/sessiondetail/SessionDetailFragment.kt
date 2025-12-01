package com.example.adaptivecopilot.ui.sessiondetail

import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.adaptivecopilot.R
import com.example.adaptivecopilot.data.session.DriveSessionRepository
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.CircularProgressIndicator
import kotlinx.coroutines.launch

class SessionDetailFragment : Fragment(R.layout.fragment_session_detail) {

    private val viewModel: SessionDetailViewModel by viewModels {
        val sessionId = arguments?.getLong("sessionId") ?: 0L
        SessionDetailViewModel.Factory(
            DriveSessionRepository.getInstance(requireContext().applicationContext),
            sessionId
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<View>(R.id.textBack).setOnClickListener {
            findNavController().popBackStack()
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

    private fun bindState(root: View, state: SessionDetailUiState) {
        if (state.isLoading) {
            root.findViewById<View>(R.id.progressLoading).isVisible = true
            root.findViewById<View>(R.id.contentContainer).isVisible = false
            root.findViewById<View>(R.id.textNotFound).isVisible = false
            return
        }

        if (state.sessionNotFound) {
            root.findViewById<View>(R.id.progressLoading).isVisible = false
            root.findViewById<View>(R.id.contentContainer).isVisible = false
            root.findViewById<View>(R.id.textNotFound).isVisible = true
            return
        }

        root.findViewById<View>(R.id.progressLoading).isVisible = false
        root.findViewById<View>(R.id.contentContainer).isVisible = true
        root.findViewById<View>(R.id.textNotFound).isVisible = false

        // Date and time
        root.findViewById<TextView>(R.id.textSessionDate).text = state.formattedDate
        root.findViewById<TextView>(R.id.textSessionTime).text = state.formattedTime
        root.findViewById<TextView>(R.id.textSessionDuration).text = state.formattedDuration

        // Overall risk label
        root.findViewById<TextView>(R.id.textOverallRiskLabel).text = state.overallRiskLabel

        // Safety score (based on max risk)
        val safetyScore = (100 - state.maxRiskPercent).coerceIn(0, 100)
        root.findViewById<TextView>(R.id.textScoreValue).text = safetyScore.toString()
        root.findViewById<CircularProgressIndicator>(R.id.progressSafety).progress = safetyScore

        // Risk summary stats
        root.findViewById<TextView>(R.id.textMaxRiskValue).text = getString(R.string.risk_percent_format, state.maxRiskPercent)
        root.findViewById<TextView>(R.id.textAvgRiskValue).text = getString(R.string.risk_percent_format, state.avgRiskPercent)
        root.findViewById<TextView>(R.id.textAlertsValue).text = state.alertsCount.toString()

        // Fatigue metrics
        root.findViewById<TextView>(R.id.textDrowsySecondsValue).text = formatSeconds(state.drowsySeconds)
        root.findViewById<TextView>(R.id.textVeryDrowsySecondsValue).text = formatSeconds(state.veryDrowsySeconds)
        root.findViewById<TextView>(R.id.textHighRiskEventsValue).text = state.highRiskEvents.toString()
        
        val yawnCountView = root.findViewById<TextView>(R.id.textYawnCountValue)
        if (yawnCountView != null) {
            yawnCountView.text = state.yawnCount.toString()
        }
    }

    private fun formatSeconds(seconds: Int): String {
        if (seconds < 60) {
            return getString(R.string.seconds_format, seconds)
        }
        val minutes = seconds / 60
        val remainingSeconds = seconds % 60
        return when {
            remainingSeconds > 0 -> getString(R.string.minutes_seconds_format, minutes, remainingSeconds)
            else -> getString(R.string.minutes_format, minutes)
        }
    }

    private fun playEntryAnimations(root: View) {
        val mainCard = root.findViewById<MaterialCardView>(R.id.cardSummary)
        val statCards = listOf(
            root.findViewById<MaterialCardView>(R.id.cardRiskSummary),
            root.findViewById<MaterialCardView>(R.id.cardFatigueMetrics)
        )

        mainCard?.apply {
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
            card?.apply {
                alpha = 0f
                translationY = 30f
                animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(200L + index * 120L)
                    .setDuration(350)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
    }
}

