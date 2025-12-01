package com.example.adaptivecopilot.ui.monitoring

/**
 * Data class representing fatigue/drowsiness signals computed from MediaPipe face landmarks.
 */
data class FatigueSignals(
    val facePresent: Boolean,
    val eyeOpenRatio: Float,   // 0f..1f (0 = closed, 1 = very open)
    val mouthOpenRatio: Float, // 0f..1f (0 = closed, 1 = very open)
    val headPitchDeg: Float,   // positive = looking down, 0-10 = forward, 20+ = looking down
    val headYawDeg: Float,     // positive = looking right, negative = looking left, 0 = forward, |value| > 30 = looking away
    val timestampMillis: Long
)

