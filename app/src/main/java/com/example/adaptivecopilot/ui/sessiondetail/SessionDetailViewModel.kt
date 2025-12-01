package com.example.adaptivecopilot.ui.sessiondetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.adaptivecopilot.data.session.DriveSession
import com.example.adaptivecopilot.data.session.DriveSessionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SessionDetailUiState(
    val isLoading: Boolean = true,
    val sessionNotFound: Boolean = false,
    val formattedDate: String = "",
    val formattedTime: String = "",
    val formattedDuration: String = "",
    val maxRiskPercent: Int = 0,
    val avgRiskPercent: Int = 0,
    val drowsySeconds: Int = 0,
    val veryDrowsySeconds: Int = 0,
    val highRiskEvents: Int = 0,
    val yawnCount: Int = 0,
    val overallRiskLabel: String = "",
    val alertsCount: Int = 0
)

class SessionDetailViewModel(
    private val repository: DriveSessionRepository,
    sessionId: Long
) : ViewModel() {

    private val sessionId: Long = sessionId

    val uiState = repository.getSessionById(sessionId)
        .map { session ->
            if (session == null) {
                SessionDetailUiState(
                    isLoading = false,
                    sessionNotFound = true
                )
            } else {
                mapSessionToUiState(session)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SessionDetailUiState(isLoading = true)
        )

    private fun mapSessionToUiState(session: DriveSession): SessionDetailUiState {
        val dateFormatter = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        val timeFormatter = SimpleDateFormat("h:mm a", Locale.getDefault())
        
        val startDate = Date(session.startTimestamp)
        val formattedDate = dateFormatter.format(startDate)
        val formattedTime = timeFormatter.format(startDate)
        
        val durationText = formatDuration(session.durationMinutes)
        
        val overallRiskLabel = computeOverallRiskLabel(
            maxRisk = session.maxRiskPercent,
            highRiskEvents = session.highRiskEvents
        )

        return SessionDetailUiState(
            isLoading = false,
            sessionNotFound = false,
            formattedDate = formattedDate,
            formattedTime = formattedTime,
            formattedDuration = durationText,
            maxRiskPercent = session.maxRiskPercent,
            avgRiskPercent = session.avgRiskPercent,
            drowsySeconds = session.drowsySeconds,
            veryDrowsySeconds = session.veryDrowsySeconds,
            highRiskEvents = session.highRiskEvents,
            yawnCount = session.yawnCount,
            overallRiskLabel = overallRiskLabel,
            alertsCount = session.alertsCount
        )
    }

    private fun formatDuration(durationMinutes: Int): String {
        val hours = durationMinutes / 60
        val minutes = durationMinutes % 60
        return when {
            hours > 0 -> String.format(Locale.getDefault(), "%dh %02dm", hours, minutes)
            else -> String.format(Locale.getDefault(), "%dm", minutes)
        }
    }

    private fun computeOverallRiskLabel(maxRisk: Int, highRiskEvents: Int): String {
        return when {
            maxRisk < 60 && highRiskEvents == 0 -> "Mostly Safe"
            maxRisk < 80 && highRiskEvents <= 1 -> "Moderate Fatigue"
            else -> "High Fatigue"
        }
    }

    class Factory(
        private val repository: DriveSessionRepository,
        private val sessionId: Long
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SessionDetailViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return SessionDetailViewModel(repository, sessionId) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

