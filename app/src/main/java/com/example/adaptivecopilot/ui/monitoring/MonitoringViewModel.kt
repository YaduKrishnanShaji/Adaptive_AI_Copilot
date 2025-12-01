package com.example.adaptivecopilot.ui.monitoring

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.adaptivecopilot.data.session.DriveSession
import com.example.adaptivecopilot.data.session.DriveSessionRepository
import com.example.adaptivecopilot.domain.fatigue.FatigueConfig
import com.example.adaptivecopilot.domain.fatigue.FatigueStage
import com.example.adaptivecopilot.domain.fatigue.FatigueStageCalculator
import com.example.adaptivecopilot.domain.fatigue.RiskCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

data class MonitoringUiState(
    val elapsedMinutes: Int,
    val riskPercent: Int,
    val driverStateLabel: String,
    val alertsCount: Int,
    val fatigueLabel: String = "Alert",
    val debugMouthOpenRatio: Float = 0f,
    val debugYawnCount: Int = 0,
    val debugEyeOpenRatio: Float = 0f,
    val debugEyeClosedMs: Long = 0L,
    val debugFatigueStage: String = "ALERT"
)

class MonitoringViewModel(
    private val repository: DriveSessionRepository
) : ViewModel() {

    private val startTimeMillis = System.currentTimeMillis()
    private var latestFatigueSignals: FatigueSignals? = null
    
    // Track eye closure duration using timestamps
    private var lastSignals: FatigueSignals? = null
    private var eyeClosedDurationMs: Long = 0L
    private var mouthOpenDurationMs: Long = 0L
    private var lastUpdateTimeMs: Long = System.currentTimeMillis()
    
    // Debug logging for eye closure
    private var lastEyeLogTime: Long = 0L
    private val eyeLogIntervalMs: Long = 1000L // Log every 1 second
    
    // Yawning detection state
    private var mouthOpenStartTimeMs: Long? = null
    private var sessionYawnCount: Int = 0
    private var recentYawnTimestamps: MutableList<Long> = mutableListOf()
    private var yawnCountedForCurrentSegment: Boolean = false
    
    // Distraction detection state
    private var distractionDurationMs: Long = 0L
    
    // Base risk that changes slowly
    private var baseRisk: Int = FatigueConfig.BASE_RISK_INITIAL
    
    // Session fatigue metrics tracking
    private var sessionMaxRisk: Int = 0
    private var sessionDrowsyMs: Long = 0L
    private var sessionVeryDrowsyMs: Long = 0L
    private var sessionHighRiskEvents: Int = 0
    private var lastFatigueStage: FatigueStage = FatigueStage.ALERT
    private var sessionLastUpdateTimeMs: Long = System.currentTimeMillis()
    
    init {
        resetSessionMetrics()
    }
    
    private fun resetSessionMetrics() {
        sessionMaxRisk = 0
        sessionDrowsyMs = 0L
        sessionVeryDrowsyMs = 0L
        sessionHighRiskEvents = 0
        lastFatigueStage = FatigueStage.ALERT
        sessionLastUpdateTimeMs = System.currentTimeMillis()
        sessionYawnCount = 0
        recentYawnTimestamps.clear()
        mouthOpenStartTimeMs = null
        yawnCountedForCurrentSegment = false
        distractionDurationMs = 0L
    }

    private val _uiState = MutableLiveData(
        MonitoringUiState(
            elapsedMinutes = 0,
            riskPercent = FatigueConfig.BASE_RISK_INITIAL,
            driverStateLabel = "SAFE",
            alertsCount = 0,
            fatigueLabel = "Alert",
            debugFatigueStage = "ALERT"
        )
    )
    val uiState: LiveData<MonitoringUiState> = _uiState

    data class SessionMetrics(
        val maxRisk: Int,
        val drowsySeconds: Int,
        val veryDrowsySeconds: Int,
        val highRiskEvents: Int,
        val yawnCount: Int
    )
    
    fun getSessionMetrics(): SessionMetrics {
        return SessionMetrics(
            maxRisk = sessionMaxRisk,
            drowsySeconds = (sessionDrowsyMs / 1000L).toInt(),
            veryDrowsySeconds = (sessionVeryDrowsyMs / 1000L).toInt(),
            highRiskEvents = sessionHighRiskEvents,
            yawnCount = sessionYawnCount
        )
    }
    
    fun onFatigueSignals(signals: FatigueSignals) {
        val previous = lastSignals
        lastSignals = signals
        latestFatigueSignals = signals

        if (previous == null) {
            lastUpdateTimeMs = signals.timestampMillis
            return
        }

        // Compute delta time
        val dt = signals.timestampMillis - lastUpdateTimeMs
        lastUpdateTimeMs = signals.timestampMillis
        
        // Ignore weird time jumps (negative or too large)
        if (dt !in 0..2000L) {
            return
        }

        if (!signals.facePresent) {
            // Treat as distraction, but don't add to eye-closed duration
            // Slowly decay the duration
            eyeClosedDurationMs = (eyeClosedDurationMs - dt).coerceAtLeast(0L)
            mouthOpenDurationMs = (mouthOpenDurationMs - dt).coerceAtLeast(0L)
            // Track distraction duration
            distractionDurationMs += dt
            // Don't reset yawning tracking immediately - allow brief face detection gaps
            // Only reset if we've been without a face for a long time (e.g., > 2 seconds)
            if (mouthOpenStartTimeMs != null) {
                val timeSinceMouthOpen = signals.timestampMillis - mouthOpenStartTimeMs!!
                if (timeSinceMouthOpen > 2000L) {
                    // Been tracking for too long without face - reset
                    mouthOpenStartTimeMs = null
                    yawnCountedForCurrentSegment = false
                }
            }
            return
        }

        // Update eye closure duration with hysteresis to avoid flicker
        // Use EYE_CLOSED_THRESHOLD and EYE_OPEN_THRESHOLD for hysteresis
        if (signals.eyeOpenRatio < FatigueConfig.EYE_CLOSED_THRESHOLD) {
            // Eyes closed during this interval
            eyeClosedDurationMs += dt
        } else if (signals.eyeOpenRatio > FatigueConfig.EYE_OPEN_THRESHOLD) {
            // Eyes fully open → reset immediately (no decay, instant reset)
            eyeClosedDurationMs = 0L
        }
        // If eyeOpenRatio is between EYE_CLOSED_THRESHOLD and EYE_OPEN_THRESHOLD,
        // keep previous eyeClosedDurationMs (hysteresis - avoids flicker)
        
        // Get current stage for debug logging
        val currentStage = FatigueStageCalculator.determineFatigueStage(
            signals,
            eyeClosedDurationMs,
            distractionDurationMs
        )
        
        // Debug logging for eye closure (throttled)
        val shouldLogEye = (signals.timestampMillis - lastEyeLogTime >= eyeLogIntervalMs)
        if (shouldLogEye) {
            lastEyeLogTime = signals.timestampMillis
            android.util.Log.d("EyeDebug", "eye=${signals.eyeOpenRatio} closedMs=$eyeClosedDurationMs stage=$currentStage")
        }

        // Also update yawning state based on mouthOpenRatio
        updateYawnState(signals, dt)

        // Track distraction from head yaw (looking away)
        val headYawAbs = kotlin.math.abs(signals.headYawDeg)
        if (headYawAbs >= FatigueConfig.DISTRACTION_HEAD_YAW_THRESHOLD_DEG) {
            // Head is turned away - accumulate distraction duration
            distractionDurationMs += dt
            // Debug log when distraction is accumulating
            if (distractionDurationMs >= FatigueConfig.DISTRACTION_MIN_DURATION_MS) {
                android.util.Log.d("FatigueDebug", "Distraction detected: headYaw=${signals.headYawDeg}deg, duration=${distractionDurationMs}ms")
            }
        } else {
            // Head is forward - reset distraction duration
            if (distractionDurationMs > 0L) {
                android.util.Log.d("FatigueDebug", "Distraction reset: headYaw=${signals.headYawDeg}deg (was ${distractionDurationMs}ms)")
            }
            distractionDurationMs = 0L
        }
        
        // Clean up old yawn timestamps (keep only recent window)
        val currentTime = signals.timestampMillis
        recentYawnTimestamps.removeAll { yawnTime ->
            (currentTime - yawnTime) > FatigueConfig.YAWN_RECENT_WINDOW_MS
        }
    }
    
    /**
     * Updates yawning detection state based on mouth openness.
     * Tracks continuous mouth-open segments and counts yawns when threshold is met.
     */
    private fun updateYawnState(signals: FatigueSignals, deltaTimeMs: Long) {
        // Track mouth opening for yawning detection
        if (signals.mouthOpenRatio >= FatigueConfig.MOUTH_OPEN_YAWN_THRESHOLD) {
            // Mouth is open enough to potentially be a yawn
            if (mouthOpenStartTimeMs == null) {
                // Start tracking a new mouth-open segment
                mouthOpenStartTimeMs = signals.timestampMillis
                yawnCountedForCurrentSegment = false
                android.util.Log.d("YawnDebug", "Mouth open segment started: ratio=${signals.mouthOpenRatio}")
            } else {
                // Check if this segment has been open long enough to count as a yawn
                val openDuration = signals.timestampMillis - mouthOpenStartTimeMs!!
                if (openDuration >= FatigueConfig.YAWN_MIN_DURATION_MS && !yawnCountedForCurrentSegment) {
                    // Count this as a yawn (only once per continuous open segment)
                    sessionYawnCount++
                    recentYawnTimestamps.add(signals.timestampMillis)
                    yawnCountedForCurrentSegment = true
                    android.util.Log.d("YawnDebug", "YAWN DETECTED! sessionYawnCount=$sessionYawnCount, openDuration=${openDuration}ms, ratio=${signals.mouthOpenRatio}")
                }
            }
            // Track mouth open duration for risk calculation
            mouthOpenDurationMs += deltaTimeMs
        } else {
            // Mouth is closed or not open enough
            // IMPORTANT: Check for yawn completion BEFORE resetting tracking
            if (mouthOpenStartTimeMs != null) {
                val segmentDuration = signals.timestampMillis - mouthOpenStartTimeMs!!
                // If the segment was long enough and we haven't counted it yet, count it now
                if (segmentDuration >= FatigueConfig.YAWN_MIN_DURATION_MS && !yawnCountedForCurrentSegment) {
                    sessionYawnCount++
                    recentYawnTimestamps.add(signals.timestampMillis)
                    yawnCountedForCurrentSegment = true
                    android.util.Log.d("YawnDebug", "YAWN DETECTED (on close)! sessionYawnCount=$sessionYawnCount, segmentDuration=${segmentDuration}ms")
                } else {
                    android.util.Log.d("YawnDebug", "Mouth closed, resetting tracking. Segment duration=${segmentDuration}ms (needed ${FatigueConfig.YAWN_MIN_DURATION_MS}ms), counted=$yawnCountedForCurrentSegment")
                }
            }
            // Reset tracking
            mouthOpenStartTimeMs = null
            yawnCountedForCurrentSegment = false
            mouthOpenDurationMs = (mouthOpenDurationMs - deltaTimeMs).coerceAtLeast(0L)
        }
    }

    init {
        startMockTelemetry()
    }

    fun logSessionSnapshot(state: MonitoringUiState) {
        val duration = state.elapsedMinutes.coerceAtLeast(0)
        val endTimestamp = System.currentTimeMillis()
        
        // Convert session metrics to seconds
        val drowsySeconds = (sessionDrowsyMs / 1000L).toInt()
        val veryDrowsySeconds = (sessionVeryDrowsyMs / 1000L).toInt()
        
        // Use the actual start time from when monitoring began
        android.util.Log.d("YawnDebug", "Saving session with yawnCount=$sessionYawnCount")
        val session = DriveSession(
            startTimestamp = startTimeMillis,
            endTimestamp = endTimestamp,
            durationMinutes = duration,
            alertsCount = state.alertsCount,
            avgRiskPercent = state.riskPercent,
            maxRiskPercent = sessionMaxRisk,
            drowsySeconds = drowsySeconds,
            veryDrowsySeconds = veryDrowsySeconds,
            highRiskEvents = sessionHighRiskEvents,
            yawnCount = sessionYawnCount
        )
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertSession(session)
        }
        
        // Reset metrics for next session
        resetSessionMetrics()
    }

    private fun startMockTelemetry() {
        viewModelScope.launch {
            var alerts = 0
            val cycleDurationMs = 300L // Update cycle duration
            while (isActive) {
                delay(cycleDurationMs)
                
                val now = System.currentTimeMillis()
                lastUpdateTimeMs = now
                
                // Calculate dt since last update for session metrics
                val dt = (now - sessionLastUpdateTimeMs).coerceAtLeast(0L).coerceAtMost(cycleDurationMs * 2)
                sessionLastUpdateTimeMs = now
                
                // Base risk changes slowly (reduced randomness)
                baseRisk += Random.nextInt(
                    -FatigueConfig.BASE_RISK_RANDOM_VARIATION,
                    FatigueConfig.BASE_RISK_RANDOM_VARIATION + 1
                )
                baseRisk = baseRisk.coerceIn(FatigueConfig.BASE_RISK_MIN, FatigueConfig.BASE_RISK_MAX)
                
                // Get current fatigue stage for tracking
                val currentStage = FatigueStageCalculator.determineFatigueStage(
                    latestFatigueSignals,
                    eyeClosedDurationMs,
                    distractionDurationMs
                )
                
                // Get recent yawn count for risk calculation
                val recentYawnCount = recentYawnTimestamps.size
                
                // Compute risk and labels based on fatigue stage
                val finalRisk = RiskCalculator.updateRisk(
                    currentRisk = baseRisk,
                    stage = currentStage,
                    signals = latestFatigueSignals,
                    mouthOpenDurationMs = mouthOpenDurationMs,
                    recentYawnCount = recentYawnCount,
                    distractionDurationMs = distractionDurationMs
                )
                
                val driverStateLabel = RiskCalculator.mapRiskToDriverStateLabel(finalRisk, currentStage)
                val fatigueLabel = RiskCalculator.mapStageToFatigueLabel(
                    stage = currentStage,
                    signals = latestFatigueSignals,
                    mouthOpenDurationMs = mouthOpenDurationMs
                )
                
                // Debug logging for stage and risk
                android.util.Log.d("FatigueDebug", "stage=$currentStage risk=$finalRisk facePresent=${latestFatigueSignals?.facePresent ?: false} eyeClosedMs=$eyeClosedDurationMs")
                
                // Update session time counters based on fatigue stage
                when (currentStage) {
                    FatigueStage.DROWSY -> {
                        sessionDrowsyMs += dt
                    }
                    FatigueStage.VERY_DROWSY,
                    FatigueStage.VERY_DROWSY_HEAD_DOWN -> {
                        sessionVeryDrowsyMs += dt
                    }
                    else -> { /* no-op */ }
                }
                
                // Detect transitions into HIGH RISK
                val isHighRiskNow = (currentStage == FatigueStage.VERY_DROWSY || 
                                    currentStage == FatigueStage.VERY_DROWSY_HEAD_DOWN)
                val wasHighRiskBefore = (lastFatigueStage == FatigueStage.VERY_DROWSY || 
                                        lastFatigueStage == FatigueStage.VERY_DROWSY_HEAD_DOWN)
                
                if (isHighRiskNow && !wasHighRiskBefore) {
                    sessionHighRiskEvents++
                }
                
                lastFatigueStage = currentStage
                
                // Track maximum risk
                sessionMaxRisk = maxOf(sessionMaxRisk, finalRisk)
                
                // Logic fix: Always increment alerts if High Risk, so the user sees immediate feedback.
                if (driverStateLabel == "HIGH RISK") {
                    alerts++
                }
                
                // Calculate elapsed minutes from real wall-clock time
                val elapsedMs = now - startTimeMillis
                val elapsedMinutes = (elapsedMs / 60_000L).toInt()
                
                _uiState.postValue(
                    MonitoringUiState(
                        elapsedMinutes = elapsedMinutes,
                        riskPercent = finalRisk,
                        driverStateLabel = driverStateLabel,
                        alertsCount = alerts,
                        fatigueLabel = fatigueLabel,
                        debugMouthOpenRatio = latestFatigueSignals?.mouthOpenRatio ?: 0f,
                        debugYawnCount = sessionYawnCount,
                        debugEyeOpenRatio = latestFatigueSignals?.eyeOpenRatio ?: 0f,
                        debugEyeClosedMs = eyeClosedDurationMs,
                        debugFatigueStage = currentStage.name
                    )
                )
            }
        }
    }


    class Factory(
        private val repository: DriveSessionRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MonitoringViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return MonitoringViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}