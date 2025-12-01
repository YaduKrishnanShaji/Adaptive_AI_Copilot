package com.example.adaptivecopilot.domain.fatigue

import com.example.adaptivecopilot.ui.monitoring.FatigueSignals
import kotlin.math.roundToInt

/**
 * Calculates risk percentage and driver state labels based on fatigue stage and signals.
 * 
 * This function implements the risk mapping logic:
 * - Maps fatigue stage to minimum risk levels
 * - Applies smoothing to avoid jumpy values
 * - Handles special cases (yawning, light droop)
 * - Generates appropriate driver state and fatigue labels
 * 
 * @param currentRisk Current risk percentage (0-100)
 * @param stage Current fatigue stage
 * @param signals Current fatigue signals (for yawning and light droop detection)
 * @param mouthOpenDurationMs Duration (milliseconds) that mouth has been open
 * @return Triple of (riskPercent, driverStateLabel, fatigueLabel)
 */
object RiskCalculator {
    
    /**
     * Updates risk percentage based on fatigue stage and applies smoothing.
     * 
     * @param currentRisk Current risk value
     * @param stage Current fatigue stage
     * @param signals Current fatigue signals (optional, for additional checks)
     * @param mouthOpenDurationMs Duration mouth has been open (for yawning)
     * @param recentYawnCount Number of yawns in the recent time window
     * @param distractionDurationMs Duration driver has been looking away
     * @return Updated risk percentage (0-100)
     */
    fun updateRisk(
        currentRisk: Int,
        stage: FatigueStage,
        signals: FatigueSignals? = null,
        mouthOpenDurationMs: Long = 0L,
        recentYawnCount: Int = 0,
        distractionDurationMs: Long = 0L
    ): Int {
        var risk = currentRisk
        
        // Determine target risk based on stage
        val targetRisk = when (stage) {
            FatigueStage.DISTRACTED -> FatigueConfig.MIN_RISK_DISTRACTED
            FatigueStage.ALERT -> {
                // In alert state, risk decreases toward baseline
                // Allow risk to decay below MIN_RISK_ALERT if it was previously high
                val decreased = currentRisk - FatigueConfig.RISK_DECREASE_PER_TICK_ALERT
                decreased.coerceAtLeast(0) // Allow going to 0, but MIN_RISK_ALERT is the floor for new sessions
            }
            FatigueStage.HEAVY_DROOP -> FatigueConfig.MIN_RISK_HEAVY_DROOP
            FatigueStage.DROWSY -> FatigueConfig.MIN_RISK_DROWSY
            FatigueStage.VERY_DROWSY -> FatigueConfig.MIN_RISK_VERY_DROWSY
            FatigueStage.VERY_DROWSY_HEAD_DOWN -> FatigueConfig.MIN_RISK_VERY_DROWSY_HEAD_DOWN
        }
        
        // Apply smoothing for risk increases (but not for decreases in ALERT)
        risk = if (stage == FatigueStage.ALERT && targetRisk < currentRisk) {
            // Direct decrease in ALERT stage - allow risk to decay quickly back to safe levels
            targetRisk
        } else if (targetRisk > currentRisk) {
            // Smooth increase toward target
            val delta = (targetRisk - currentRisk) * FatigueConfig.RISK_INCREASE_SMOOTHING_FACTOR
            (currentRisk + delta.roundToInt()).coerceAtMost(100)
        } else {
            // Already at or above target
            currentRisk.coerceAtMost(100)
        }
        
        // Handle special cases: yawning and light droop (only in ALERT stage)
        if (stage == FatigueStage.ALERT && signals != null) {
            // Check for yawning (mouth open for minimum duration)
            if (mouthOpenDurationMs >= FatigueConfig.YAWN_MIN_DURATION_MS) {
                risk = maxOf(risk, FatigueConfig.MIN_RISK_YAWNING)
            }
            
            // Check for light/heavy droop from eye openness (not duration-based)
            when {
                signals.eyeOpenRatio < FatigueConfig.EAR_HEAVY_DROOP -> {
                    risk = maxOf(risk, FatigueConfig.MIN_RISK_HEAVY_DROOP_FROM_EAR)
                }
                signals.eyeOpenRatio < FatigueConfig.EAR_LIGHT_DROOP -> {
                    risk = maxOf(risk, FatigueConfig.MIN_RISK_LIGHT_DROOP)
                }
            }
        }
        
        // Yawning can also contribute when eyes are closed (but don't override HIGH RISK)
        if (signals != null && 
            mouthOpenDurationMs >= FatigueConfig.YAWN_MIN_DURATION_MS &&
            stage != FatigueStage.VERY_DROWSY && 
            stage != FatigueStage.VERY_DROWSY_HEAD_DOWN) {
            risk = maxOf(risk, FatigueConfig.MIN_RISK_YAWNING)
        }
        
        // Apply yawning influence: frequent yawns indicate accumulating fatigue
        // This adds a gradual risk increase based on recent yawn frequency
        // Yawning alone should not jump to VERY_DROWSY, but should gently push risk up
        if (recentYawnCount > 0) {
            val yawnBonus = FatigueConfig.YAWN_RISK_BONUS_PER_YAWN * 
                           minOf(recentYawnCount, FatigueConfig.YAWN_RECENT_COUNT_MAX)
            // Cap total yawning bonus to prevent excessive risk
            val cappedBonus = minOf(yawnBonus, FatigueConfig.YAWN_RISK_BONUS_MAX)
            risk = (risk + cappedBonus).coerceAtMost(100)
        }
        
        // Apply distraction influence: looking away is a safety risk
        if (stage == FatigueStage.DISTRACTED) {
            // Ensure minimum risk for distraction
            risk = maxOf(risk, FatigueConfig.MIN_RISK_DISTRACTED)
            
            // Add bonus if distraction has been ongoing for extended periods
            if (distractionDurationMs >= FatigueConfig.DISTRACTION_MIN_DURATION_MS * 2) {
                risk = (risk + FatigueConfig.DISTRACTION_RISK_BONUS).coerceAtMost(100)
            }
        }
        
        return risk.coerceIn(0, 100)
    }
    
    /**
     * Maps risk percentage to driver state label (SAFE / WARNING / HIGH RISK).
     * 
     * HIGH RISK is primarily driven by numeric risk thresholds, not just fatigue stage.
     * This prevents showing HIGH RISK when risk is low (e.g., 26-30) even if stage is VERY_DROWSY.
     * 
     * @param risk Risk percentage (0-100)
     * @param stage Current fatigue stage (for special cases)
     * @return Driver state label string
     */
    fun mapRiskToDriverStateLabel(risk: Int, stage: FatigueStage): String {
        return when {
            // HIGH RISK: primarily based on risk threshold (>= 80)
            // Exception: VERY_DROWSY_HEAD_DOWN (most severe) can trigger at risk >= 70
            risk >= 80 || (stage == FatigueStage.VERY_DROWSY_HEAD_DOWN && risk >= 70) -> "HIGH RISK"
            // WARNING: moderate risk or distracted
            risk >= 45 || stage == FatigueStage.DISTRACTED -> "WARNING"
            // SAFE: low risk and not distracted
            else -> "SAFE"
        }
    }
    
    /**
     * Maps fatigue stage and signals to fatigue label string.
     * 
     * @param stage Current fatigue stage
     * @param signals Current fatigue signals (for yawning and light droop)
     * @param mouthOpenDurationMs Duration mouth has been open
     * @return Fatigue label string
     */
    fun mapStageToFatigueLabel(
        stage: FatigueStage,
        signals: FatigueSignals? = null,
        mouthOpenDurationMs: Long = 0L
    ): String {
        // Check for yawning first (can occur in any stage except very drowsy)
        if (signals != null && 
            mouthOpenDurationMs >= FatigueConfig.YAWN_MIN_DURATION_MS &&
            stage != FatigueStage.VERY_DROWSY && 
            stage != FatigueStage.VERY_DROWSY_HEAD_DOWN) {
            return "Yawning"
        }
        
        // Check for light/heavy droop from eye openness in ALERT stage
        if (stage == FatigueStage.ALERT && signals != null) {
            when {
                signals.eyeOpenRatio < FatigueConfig.EAR_HEAVY_DROOP -> return "Heavy droop"
                signals.eyeOpenRatio < FatigueConfig.EAR_LIGHT_DROOP -> return "Light droop"
            }
        }
        
        // Map stage to label
        return when (stage) {
            FatigueStage.ALERT -> "Alert"
            FatigueStage.HEAVY_DROOP -> "Heavy droop"
            FatigueStage.DROWSY -> "Drowsy"
            FatigueStage.VERY_DROWSY -> "Very drowsy"
            FatigueStage.VERY_DROWSY_HEAD_DOWN -> "Very drowsy (head down)"
            FatigueStage.DISTRACTED -> "Distracted / Not Detected"
        }
    }
}

