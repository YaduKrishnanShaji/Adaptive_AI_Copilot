package com.example.adaptivecopilot.domain.fatigue

import com.example.adaptivecopilot.ui.monitoring.FatigueSignals

/**
 * Calculates the current fatigue stage based on fatigue signals and eye closure duration.
 * 
 * This function implements the core logic for determining fatigue stage:
 * - Checks if face is present (DISTRACTED if not) - highest priority for safety
 * - Checks if looking away (head yaw) for sufficient duration → DISTRACTED
 * - Evaluates eye closure duration against thresholds
 * - Considers head pitch angle for micro-sleep detection
 * 
 * @param signals Current fatigue signals from MediaPipe
 * @param eyeClosedDurationMs Accumulated duration (milliseconds) that eyes have been closed
 * @param distractionDurationMs Accumulated duration (milliseconds) that driver has been looking away
 * @return The current fatigue stage
 */
object FatigueStageCalculator {
    
    fun determineFatigueStage(
        signals: FatigueSignals?,
        eyeClosedDurationMs: Long,
        distractionDurationMs: Long = 0L
    ): FatigueStage {
        // Priority 1: No face present → DISTRACTED (highest priority for safety)
        if (signals == null || !signals.facePresent) {
            return FatigueStage.DISTRACTED
        }
        
        // Priority 2: Face present but looking away for sufficient duration → DISTRACTED
        if (distractionDurationMs >= FatigueConfig.DISTRACTION_MIN_DURATION_MS) {
            return FatigueStage.DISTRACTED
        }
        
        // Priority 3: Check for head-down posture (micro-sleep pattern)
        val headDown = signals.headPitchDeg >= FatigueConfig.HEAD_PITCH_DOWN_THRESHOLD_DEG
        
        // Determine stage based on eye closure duration
        // Note: Blinks (< BLINK_MAX_DURATION_MS) will never reach HEAVY_DROOP_MS, so they stay ALERT
        return when {
            // Most severe: eyes closed for very long duration + head down
            eyeClosedDurationMs >= FatigueConfig.VERY_DROWSY_MS && headDown -> {
                FatigueStage.VERY_DROWSY_HEAD_DOWN
            }
            // Very drowsy: eyes closed for very long duration
            eyeClosedDurationMs >= FatigueConfig.VERY_DROWSY_MS -> {
                FatigueStage.VERY_DROWSY
            }
            // Drowsy: eyes closed for moderate duration
            eyeClosedDurationMs >= FatigueConfig.DROWSY_MS -> {
                FatigueStage.DROWSY
            }
            // Heavy droop: eyes closed for short duration
            eyeClosedDurationMs >= FatigueConfig.HEAVY_DROOP_MS -> {
                FatigueStage.HEAVY_DROOP
            }
            // Alert: eyes generally open or brief closures (blinks)
            else -> FatigueStage.ALERT
        }
    }
}

