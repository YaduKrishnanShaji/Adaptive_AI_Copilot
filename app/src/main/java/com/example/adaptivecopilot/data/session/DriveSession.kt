package com.example.adaptivecopilot.data.session

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "drive_sessions")
data class DriveSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startTimestamp: Long,
    val endTimestamp: Long,
    val durationMinutes: Int,
    val alertsCount: Int,
    val avgRiskPercent: Int,
    val maxRiskPercent: Int = 0,
    val drowsySeconds: Int = 0,
    val veryDrowsySeconds: Int = 0,
    val highRiskEvents: Int = 0,
    @ColumnInfo(name = "yawn_count") val yawnCount: Int = 0
)

