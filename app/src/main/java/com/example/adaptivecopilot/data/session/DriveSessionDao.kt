package com.example.adaptivecopilot.data.session

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DriveSessionDao {
    @Insert
    suspend fun insert(session: DriveSession)

    @Query("SELECT * FROM drive_sessions ORDER BY endTimestamp DESC")
    fun getAllSessions(): Flow<List<DriveSession>>

    @Query("SELECT * FROM drive_sessions ORDER BY endTimestamp DESC LIMIT 1")
    fun getLatestSession(): Flow<DriveSession?>

    @Query("SELECT * FROM drive_sessions WHERE id = :id")
    fun getSessionById(id: Long): Flow<DriveSession?>

    @Query("SELECT COUNT(*) FROM drive_sessions")
    fun getSessionCount(): Flow<Int>

    @Query("SELECT SUM(durationMinutes) FROM drive_sessions")
    fun getTotalMinutes(): Flow<Int?>

    @Query("SELECT SUM(alertsCount) FROM drive_sessions")
    fun getTotalAlerts(): Flow<Int?>
    
    @Query("SELECT SUM(drowsySeconds) FROM drive_sessions")
    fun getTotalDrowsySeconds(): Flow<Int?>
    
    @Query("SELECT SUM(veryDrowsySeconds) FROM drive_sessions")
    fun getTotalVeryDrowsySeconds(): Flow<Int?>
    
    @Query("SELECT SUM(highRiskEvents) FROM drive_sessions")
    fun getTotalHighRiskEvents(): Flow<Int?>
    
    @Query("SELECT IFNULL(SUM(yawn_count), 0) FROM drive_sessions")
    fun getTotalYawns(): Flow<Int?>
}

