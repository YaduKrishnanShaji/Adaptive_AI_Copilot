package com.example.adaptivecopilot.ui.history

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

class HistoryViewModel(
    repository: DriveSessionRepository
) : ViewModel() {

    val sessions = repository.sessions
        .map { list -> list.map { it.toHistorySession() } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private fun DriveSession.toHistorySession(): HistorySession {
        val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        val dateText = formatter.format(Date(endTimestamp))
        val durationText = formatDuration(durationMinutes)
        val riskLabel = when {
            avgRiskPercent >= 70 -> "High"
            avgRiskPercent >= 35 -> "Medium"
            else -> "Low"
        }
        return HistorySession(
            id = id,
            date = dateText,
            duration = durationText,
            alerts = alertsCount,
            riskLevel = riskLabel,
            maxRisk = maxRiskPercent,
            drowsySeconds = drowsySeconds,
            veryDrowsySeconds = veryDrowsySeconds,
            highRiskEvents = highRiskEvents,
            yawnCount = yawnCount
        )
    }

    private fun formatDuration(minutes: Int): String {
        val hrs = minutes / 60
        val mins = minutes % 60
        return if (hrs > 0) {
            "${hrs}h ${mins}m"
        } else {
            "$mins min"
        }
    }

    class Factory(
        private val repository: DriveSessionRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HistoryViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return HistoryViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

