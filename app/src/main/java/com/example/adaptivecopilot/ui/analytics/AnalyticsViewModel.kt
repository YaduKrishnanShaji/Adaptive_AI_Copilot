package com.example.adaptivecopilot.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.adaptivecopilot.data.session.DriveSession
import com.example.adaptivecopilot.data.session.DriveSessionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Locale

class AnalyticsViewModel(
    repository: DriveSessionRepository
) : ViewModel() {

    val uiState = combine(
        combine(
            repository.totalDurationMinutes,
            repository.totalAlerts,
            repository.sessionCount,
            repository.sessions
        ) { totalMinutes, totalAlerts, sessionCount, sessions ->
            Triple(totalMinutes, totalAlerts, Pair(sessionCount, sessions))
        },
        combine(
            repository.totalDrowsySeconds,
            repository.totalVeryDrowsySeconds,
            repository.totalHighRiskEvents,
            repository.totalYawns
        ) { totalDrowsy, totalVeryDrowsy, totalHighRisk, totalYawns ->
            Pair(Triple(totalDrowsy, totalVeryDrowsy, totalHighRisk), totalYawns)
        }
    ) { first, second ->
        val (totalMinutes, totalAlerts, sessionPair) = first
        val (sessionCount, sessions) = sessionPair
        val (fatigueTriple, totalYawns) = second
        val (totalDrowsy, totalVeryDrowsy, totalHighRisk) = fatigueTriple
        buildState(totalMinutes, totalAlerts, sessionCount, sessions, totalDrowsy, totalVeryDrowsy, totalHighRisk, totalYawns)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AnalyticsUiState()
    )

    private fun buildState(
        totalMinutes: Int,
        totalAlerts: Int,
        sessionCount: Int,
        sessions: List<DriveSession>,
        totalDrowsySeconds: Int,
        totalVeryDrowsySeconds: Int,
        totalHighRiskEvents: Int,
        totalYawns: Int
    ): AnalyticsUiState {
        val lowMinutes = sessions.filter { it.avgRiskPercent < 35 }.sumOf { it.durationMinutes }
        val mediumMinutes = sessions.filter { it.avgRiskPercent in 35..69 }.sumOf { it.durationMinutes }
        val highMinutes = sessions.filter { it.avgRiskPercent >= 70 }.sumOf { it.durationMinutes }
        val longestDrive = sessions.maxOfOrNull { it.durationMinutes } ?: 0
        val chartValues = sessions
            .take(8)
            .map { it.avgRiskPercent }
            .ifEmpty { listOf(10, 14, 9, 12, 8, 11, 13, 10) }
        
        val averageMaxRisk = if (sessions.isNotEmpty()) {
            sessions.map { it.maxRiskPercent }.average().toInt()
        } else {
            0
        }
        
        val averageYawnsPerSession = if (sessionCount > 0) {
            totalYawns.toDouble() / sessionCount
        } else {
            0.0
        }

        return AnalyticsUiState(
            totalMinutes = totalMinutes,
            totalAlerts = totalAlerts,
            totalBreaks = sessionCount,
            riskPercentages = chartValues,
            timeLowRisk = formatDuration(lowMinutes),
            timeMediumRisk = formatDuration(mediumMinutes),
            timeHighRisk = formatDuration(highMinutes),
            hazardsReported = totalAlerts,
            longestDriveMinutes = longestDrive,
            totalDrowsySeconds = totalDrowsySeconds,
            totalVeryDrowsySeconds = totalVeryDrowsySeconds,
            totalHighRiskEvents = totalHighRiskEvents,
            averageMaxRisk = averageMaxRisk,
            totalYawns = totalYawns,
            averageYawnsPerSession = averageYawnsPerSession
        )
    }

    private fun formatDuration(totalMinutes: Int): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return String.format(Locale.getDefault(), "%dh %02dm", hours, minutes)
    }

    class Factory(
        private val repository: DriveSessionRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AnalyticsViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return AnalyticsViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

