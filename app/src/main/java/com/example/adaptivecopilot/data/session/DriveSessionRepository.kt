package com.example.adaptivecopilot.data.session

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DriveSessionRepository private constructor(
    private val dao: DriveSessionDao
) {

    val sessions: Flow<List<DriveSession>> = dao.getAllSessions()
    val latestSession: Flow<DriveSession?> = dao.getLatestSession()
    val sessionCount: Flow<Int> = dao.getSessionCount()
    
    fun getSessionById(sessionId: Long): Flow<DriveSession?> = dao.getSessionById(sessionId)
    val totalDurationMinutes: Flow<Int> = dao.getTotalMinutes().map { it ?: 0 }
    val totalAlerts: Flow<Int> = dao.getTotalAlerts().map { it ?: 0 }
    val totalDrowsySeconds: Flow<Int> = dao.getTotalDrowsySeconds().map { it ?: 0 }
    val totalVeryDrowsySeconds: Flow<Int> = dao.getTotalVeryDrowsySeconds().map { it ?: 0 }
    val totalHighRiskEvents: Flow<Int> = dao.getTotalHighRiskEvents().map { it ?: 0 }
    val totalYawns: Flow<Int> = dao.getTotalYawns().map { it ?: 0 }

    suspend fun insertSession(session: DriveSession) {
        dao.insert(session)
    }

    companion object {
        @Volatile
        private var INSTANCE: DriveSessionRepository? = null

        fun getInstance(context: Context): DriveSessionRepository {
            return INSTANCE ?: synchronized(this) {
                val database = AdaptiveCopilotDatabase.getInstance(context)
                DriveSessionRepository(database.driveSessionDao()).also { INSTANCE = it }
            }
        }
    }
}

