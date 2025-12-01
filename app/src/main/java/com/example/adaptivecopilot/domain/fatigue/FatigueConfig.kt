package com.example.adaptivecopilot.domain.fatigue

/**
 * Central configuration object for fatigue detection and risk calculation.
 * 
 * This object contains all tunable thresholds and parameters used in the fatigue detection
 * pipeline: FatigueSignals → FatigueStage → riskPercent + labels.
 * 
 * Adjusting these values allows fine-tuning the sensitivity and responsiveness of the
 * fatigue detection system without modifying the core logic.
 */
object FatigueConfig {
    
    // ========== Eye Closure Detection ==========
    
    /**
     * Eye Aspect Ratio (EAR) threshold below which eyes are considered closed.
     * Lower values = more sensitive (detects closure earlier).
     * Typical range: 0.13-0.20
     */
    const val EAR_CLOSED_THRESHOLD = 0.15f
    
    /**
     * Maximum duration (milliseconds) for a blink to be considered just a blink.
     * Closures shorter than this are ignored and won't trigger fatigue stages.
     */
    const val BLINK_MAX_DURATION_MS = 250L
    
    /**
     * Eye closure duration (milliseconds) threshold for HEAVY_DROOP stage.
     * Eyes closed for this duration or longer trigger heavy droop warnings.
     */
    const val HEAVY_DROOP_MS = 600L
    
    /**
     * Eye closure duration (milliseconds) threshold for DROWSY stage.
     * Eyes closed for this duration or longer indicate drowsiness.
     */
    const val DROWSY_MS = 1000L
    
    /**
     * Eye closure duration (milliseconds) threshold for VERY_DROWSY stage.
     * Eyes closed for this duration or longer indicate severe drowsiness.
     */
    const val VERY_DROWSY_MS = 1600L
    
    // Legacy constants for backward compatibility (deprecated, use new names above)
    const val EYE_CLOSED_HEAVY_DROOP_MS = HEAVY_DROOP_MS
    const val EYE_CLOSED_DROWSY_MS = DROWSY_MS
    const val EYE_CLOSED_VERY_DROWSY_MS = VERY_DROWSY_MS
    
    /**
     * Head pitch angle (degrees) threshold for detecting head-down posture.
     * Positive values indicate looking down. Values >= this threshold indicate
     * the driver's head is tilted down significantly.
     */
    const val HEAD_PITCH_DOWN_THRESHOLD_DEG = 20f
    
    // ========== Distraction Detection ==========
    
    /**
     * Minimum duration (milliseconds) that head must be turned away to count as distraction.
     * Brief glances away are not considered distracting.
     * Distraction is treated as short-term safety risk - the driver is not looking at the road.
     */
    const val DISTRACTION_MIN_DURATION_MS = 1000L
    
    /**
     * Head yaw angle (degrees) threshold for detecting "looking away" distraction.
     * Positive values = looking right, negative = looking left.
     * Absolute values >= this threshold indicate the driver is looking significantly
     * away from forward (e.g., checking mirrors, looking at passenger, etc.).
     */
    const val DISTRACTION_HEAD_YAW_THRESHOLD_DEG = 30f
    
    /**
     * Risk bonus when distracted (looking away) for extended periods.
     * This ensures distraction is clearly identified as a risky condition.
     */
    const val DISTRACTION_RISK_BONUS = 8
    
    // ========== Eye Openness Thresholds ==========
    
    /**
     * Scale factor for normalizing eye aspect ratio to 0-1 range.
     * Raw EAR values are typically small (0.01-0.04), so we scale them up.
     */
    const val EYE_RATIO_SCALE = 20f
    
    /**
     * Eye openness threshold below which eyes are considered closed.
     * Used with hysteresis to avoid flicker between open/closed states.
     * After inversion: values below this indicate eyes are closed.
     */
    const val EYE_CLOSED_THRESHOLD = 0.25f
    
    /**
     * Eye openness threshold above which eyes are considered definitely open.
     * Used with hysteresis to avoid flicker between open/closed states.
     * After inversion: values above this indicate eyes are clearly open.
     */
    const val EYE_OPEN_THRESHOLD = 0.35f
    
    /**
     * Eye Aspect Ratio threshold for light droop detection.
     * Eyes with EAR below this but above EYE_CLOSED_THRESHOLD indicate light droop.
     */
    const val EAR_LIGHT_DROOP = 0.22f
    
    /**
     * Eye Aspect Ratio threshold for heavy droop detection.
     * Eyes with EAR below this but above EYE_CLOSED_THRESHOLD indicate heavy droop.
     */
    const val EAR_HEAVY_DROOP = 0.18f
    
    // ========== Mouth/Yawning Detection ==========
    
    /**
     * Mouth open ratio threshold for yawning detection.
     * Mouth open ratio above this value indicates potential yawning.
     * Yawns are treated as medium-term fatigue evidence - frequent yawning
     * indicates accumulating fatigue even when eyes are open.
     * 
     * NOTE: thresholds currently relaxed for debugging.
     * Once confirmed working, we can increase MOUTH_OPEN_YAWN_THRESHOLD and YAWN_MIN_DURATION_MS again.
     */
    const val MOUTH_OPEN_YAWN_THRESHOLD = 0.35f // Temporarily relaxed for debugging (was 0.65f)
    
    /**
     * Minimum duration (milliseconds) that mouth must be open to count as a yawn.
     * This prevents brief mouth openings from being counted as yawns.
     */
    const val YAWN_MIN_DURATION_MS = 700L // Temporarily relaxed for debugging (was 1000L)
    
    /**
     * Time window (milliseconds) for tracking recent yawns.
     * Yawns within this window are considered when calculating fatigue risk.
     * Default: 2 minutes (120000ms).
     */
    const val YAWN_RECENT_WINDOW_MS = 60_000L // Temporarily reduced to 1 minute for debugging
    
    /**
     * Risk bonus per recent yawn when calculating fatigue risk.
     * Each yawn within the recent window adds this amount to risk (capped).
     * This allows frequent yawning to gradually increase risk even when eyes are open.
     */
    const val YAWN_RISK_BONUS_PER_YAWN = 4
    
    /**
     * Maximum total risk bonus from yawning.
     * Prevents yawning from causing excessive risk increases.
     */
    const val YAWN_RISK_BONUS_MAX = 15
    
    /**
     * Maximum number of recent yawns to consider for risk calculation.
     * Prevents excessive risk from many yawns in a short period.
     */
    const val YAWN_RECENT_COUNT_MAX = 3
    
    // ========== Minimum Risk Levels ==========
    
    /**
     * Baseline minimum risk when in ALERT stage.
     * Risk will gently decrease toward this value when no fatigue is detected.
     * Note: Risk can decay below this value if it was previously high (allows recovery to SAFE).
     */
    const val MIN_RISK_ALERT = 10
    
    /**
     * Minimum risk level when in HEAVY_DROOP stage.
     * Risk will be at least this value when heavy droop is detected.
     */
    const val MIN_RISK_HEAVY_DROOP = 65
    
    /**
     * Minimum risk level when in DROWSY stage.
     * Risk will be at least this value when drowsiness is detected.
     */
    const val MIN_RISK_DROWSY = 75
    
    /**
     * Minimum risk level when in VERY_DROWSY stage.
     * Risk will be at least this value when severe drowsiness is detected.
     */
    const val MIN_RISK_VERY_DROWSY = 85
    
    /**
     * Minimum risk level when in VERY_DROWSY_HEAD_DOWN stage.
     * This is the highest risk level, indicating severe drowsiness with head down.
     */
    const val MIN_RISK_VERY_DROWSY_HEAD_DOWN = 95
    
    /**
     * Minimum risk level when in DISTRACTED stage (no face detected).
     * Risk will be at least this value when face is not detected.
     */
    const val MIN_RISK_DISTRACTED = 60
    
    /**
     * Minimum risk for light droop (when eyes are partially closed but not fully).
     */
    const val MIN_RISK_LIGHT_DROOP = 45
    
    /**
     * Minimum risk for heavy droop from eye openness (not duration-based).
     */
    const val MIN_RISK_HEAVY_DROOP_FROM_EAR = 50
    
    /**
     * Minimum risk when yawning is detected.
     */
    const val MIN_RISK_YAWNING = 65
    
    // ========== Risk Smoothing & Dynamics ==========
    
    /**
     * Amount by which risk decreases per update cycle when in ALERT stage.
     * Higher values = faster return to baseline when no fatigue is detected.
     * Reduced from 4 to 2 for smoother decay.
     */
    const val RISK_DECREASE_PER_TICK_ALERT = 2
    
    /**
     * Smoothing factor for risk increases (0.0-1.0).
     * Lower values = smoother, slower risk increases.
     * Higher values = more responsive, faster risk increases.
     * Typical range: 0.15-0.3
     */
    const val RISK_INCREASE_SMOOTHING_FACTOR = 0.2f
    
    // ========== Eye Closure Decay ==========
    
    /**
     * Multiplier for eye closure duration decay when eyes are open.
     * Higher values = faster decay (more forgiving of brief closures).
     * A value of 2 means the duration decreases twice as fast as time passes.
     */
    const val EYE_CLOSURE_DECAY_MULTIPLIER = 2
    
    // ========== Base Risk Range ==========
    
    /**
     * Minimum base risk value (baseline when no fatigue signals).
     */
    const val BASE_RISK_MIN = 10
    
    /**
     * Maximum base risk value (baseline when no fatigue signals).
     */
    const val BASE_RISK_MAX = 40
    
    /**
     * Initial base risk value at session start.
     */
    const val BASE_RISK_INITIAL = 15
    
    /**
     * Random variation range for base risk per update cycle.
     * Base risk changes by this amount randomly to simulate natural variation.
     */
    const val BASE_RISK_RANDOM_VARIATION = 2
}

