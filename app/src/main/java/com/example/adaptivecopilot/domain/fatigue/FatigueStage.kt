package com.example.adaptivecopilot.domain.fatigue

/**
 * Enum representing different stages of driver fatigue/drowsiness.
 * 
 * Stages are ordered from least severe (ALERT) to most severe (VERY_DROWSY_HEAD_DOWN).
 * The DISTRACTED stage indicates the driver's face is not detected, which may indicate
 * distraction or the driver looking away from the camera.
 */
enum class FatigueStage {
    /** Normal alert state - no significant fatigue detected */
    ALERT,
    
    /** Heavy eye droop detected - eyes partially closed */
    HEAVY_DROOP,
    
    /** Drowsiness detected - eyes closed for moderate duration */
    DROWSY,
    
    /** Severe drowsiness detected - eyes closed for extended duration */
    VERY_DROWSY,
    
    /** Critical drowsiness - eyes closed with head tilted down (micro-sleep pattern) */
    VERY_DROWSY_HEAD_DOWN,
    
    /** Face not detected - potential distraction or driver looking away */
    DISTRACTED
}

