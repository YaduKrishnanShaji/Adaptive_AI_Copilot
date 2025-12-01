package com.example.adaptivecopilot.ui.monitoring

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Surface
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.observe
import androidx.navigation.fragment.findNavController
import com.example.adaptivecopilot.R
import com.example.adaptivecopilot.data.session.DriveSessionRepository
import com.example.adaptivecopilot.domain.fatigue.FatigueConfig
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MonitoringFragment : Fragment(R.layout.fragment_monitoring) {

    private val viewModel: MonitoringViewModel by viewModels {
        MonitoringViewModel.Factory(
            DriveSessionRepository.getInstance(requireContext().applicationContext)
        )
    }

    private val prefs by lazy {
        requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private var progressAnimator: ValueAnimator? = null
    private var rotateAnimator: ObjectAnimator? = null
    private var glowAnimator: ValueAnimator? = null
    private var statusFlashAnimator: ValueAnimator? = null
    private var riskPulseAnimator: ValueAnimator? = null
    private var buttonPulseAnimator: ValueAnimator? = null
    private var timerJob: Job? = null
    private var latestState: MonitoringUiState? = null
    private var displayedRisk: Int = 0
    private var lastDriverStateLabel: String? = null
    private var alertSoundManager: AlertSoundManager? = null
    private var faceLandmarkerHelper: FaceLandmarkerHelper? = null

    private var previewView: PreviewView? = null
    private var cameraStatusLabel: TextView? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var analysisUseCase: ImageAnalysis? = null
    private var previewUseCase: Preview? = null
    private val cameraExecutor: ExecutorService by lazy { Executors.newSingleThreadExecutor() }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCamera()
        } else {
            cameraStatusLabel?.text = getString(R.string.monitoring_camera_permission_required)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val statusText = view.findViewById<TextView>(R.id.textStatus)
        val statusContainer = view.findViewById<View>(R.id.statusPill)
        val riskValue = view.findViewById<TextView>(R.id.textRiskValue)
        val alertsText = view.findViewById<TextView>(R.id.textFocusStatus)
        val timerText = view.findViewById<TextView>(R.id.textTimer)
        val elapsedText = view.findViewById<TextView>(R.id.textElapsed)
        val progress = view.findViewById<CircularProgressIndicator>(R.id.progressRisk)
        val glowRing = view.findViewById<View>(R.id.glowRing)
        val endDriveButton = view.findViewById<MaterialButton>(R.id.buttonEndDrive)
        val vignetteOverlay = view.findViewById<View>(R.id.vignetteOverlay)
        val aiHintText = view.findViewById<TextView>(R.id.textAiHint)
        val fatigueStateText = view.findViewById<TextView>(R.id.textFatigueState)
        val debugMouthText = view.findViewById<TextView>(R.id.textDebugMouth)
        val debugEyeText = view.findViewById<TextView>(R.id.textDebugEye)
        previewView = view.findViewById(R.id.cameraPreviewView)
        cameraStatusLabel = view.findViewById(R.id.cameraStatusLabel)

        alertSoundManager = AlertSoundManager(requireContext())
        faceLandmarkerHelper = FaceLandmarkerHelper(requireContext())

        startGlowAnimation(glowRing)
        initializeCameraIfPossible()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            latestState = state
            animateRiskSmoothly(progress, riskValue, state.riskPercent)
            timerText.text = formatElapsed(state.elapsedMinutes)
            elapsedText.text = getString(R.string.monitoring_duration_format, state.elapsedMinutes)
            alertsText.text = state.alertsCount.toString()
            alertsText.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (state.alertsCount > 0) R.color.monitoring_status_warning else R.color.color_text_primary
                )
            )
            
            // Check for HIGH RISK transition and play alert sound
            val newLabel = state.driverStateLabel
            val oldLabel = lastDriverStateLabel
            lastDriverStateLabel = newLabel
            
            if (newLabel == "HIGH RISK" && oldLabel != "HIGH RISK") {
                // Read preference fresh each time to get latest value
                val voiceAlertsEnabled = prefs.getBoolean(KEY_VOICE_ALERTS, true)
                android.util.Log.d("MonitoringFragment", "HIGH RISK transition detected")
                android.util.Log.d("MonitoringFragment", "Reading voiceAlertsEnabled from prefs: $voiceAlertsEnabled (key=$KEY_VOICE_ALERTS)")
                if (voiceAlertsEnabled) {
                    android.util.Log.d("MonitoringFragment", "Voice alerts ENABLED - playing alert sound")
                    alertSoundManager?.playAlert()
                } else {
                    android.util.Log.d("MonitoringFragment", "Voice alerts DISABLED - skipping sound")
                }
            }
            
            updateStatusPill(statusText, statusContainer, state.driverStateLabel)
            updateVignette(vignetteOverlay, state.driverStateLabel)
            updateAiHint(aiHintText, state.driverStateLabel)
            updateButtonPulse(endDriveButton, state.driverStateLabel)
            
            // Update fatigue state label
            fatigueStateText.text = getString(R.string.monitoring_fatigue_state_format, state.fatigueLabel)
            
            // Update debug overlay
            if (debugMouthText != null) {
                val mouthRatio = String.format(Locale.getDefault(), "%.2f", state.debugMouthOpenRatio)
                debugMouthText.text = getString(R.string.monitoring_debug_mouth_format, mouthRatio, state.debugYawnCount)
            }
            if (debugEyeText != null) {
                val eyeRatio = String.format(Locale.getDefault(), "%.2f", state.debugEyeOpenRatio)
                debugEyeText.text = getString(R.string.monitoring_debug_eye_format, eyeRatio, state.debugEyeClosedMs, state.debugFatigueStage)
            }
        }

        // Fake timer updates for subtle UI motion between LiveData pushes
        timerJob?.cancel()
        timerJob = viewLifecycleOwner.lifecycleScope.launch {
            while (true) {
                delay(1000)
                val current = latestState ?: continue
                val formatted = formatElapsed(current.elapsedMinutes)
                timerText.text = formatted
                elapsedText.text = getString(R.string.monitoring_duration_format, current.elapsedMinutes)
            }
        }

        endDriveButton.setOnClickListener {
            val state = latestState ?: return@setOnClickListener
            // Get session metrics from ViewModel before logging
            val sessionMetrics = viewModel.getSessionMetrics()
            viewModel.logSessionSnapshot(state)
            val args = bundleOf(
                "durationMinutes" to state.elapsedMinutes,
                "alertsCount" to state.alertsCount,
                "avgRiskPercent" to state.riskPercent,
                "maxRiskPercent" to sessionMetrics.maxRisk,
                "drowsySeconds" to sessionMetrics.drowsySeconds,
                "veryDrowsySeconds" to sessionMetrics.veryDrowsySeconds,
                "highRiskEvents" to sessionMetrics.highRiskEvents,
                "yawnCount" to sessionMetrics.yawnCount
            )
            findNavController().navigate(R.id.action_monitoringFragment_to_summaryFragment, args)
        }
    }

    override fun onResume() {
        super.onResume()
        initializeCameraIfPossible()
    }

    override fun onPause() {
        cameraProvider?.unbindAll()
        super.onPause()
    }

    override fun onDestroyView() {
        progressAnimator?.cancel()
        rotateAnimator?.cancel()
        glowAnimator?.cancel()
        statusFlashAnimator?.cancel()
        riskPulseAnimator?.cancel()
        buttonPulseAnimator?.cancel()
        timerJob?.cancel()
        cameraProvider?.unbindAll()
        alertSoundManager?.release()
        faceLandmarkerHelper?.close()
        analysisUseCase = null
        previewUseCase = null
        previewView = null
        cameraStatusLabel = null
        alertSoundManager = null
        faceLandmarkerHelper = null
        progressAnimator = null
        rotateAnimator = null
        glowAnimator = null
        statusFlashAnimator = null
        riskPulseAnimator = null
        buttonPulseAnimator = null
        timerJob = null
        displayedRisk = 0
        lastDriverStateLabel = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }

    private fun animateRiskSmoothly(progress: CircularProgressIndicator, riskValueText: TextView, target: Int) {
        val clamped = target.coerceIn(0, progress.max)
        val startValue = displayedRisk
        progressAnimator?.cancel()
        progressAnimator = ValueAnimator.ofInt(startValue, clamped).apply {
            duration = 500
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { animator ->
                val currentValue = animator.animatedValue as Int
                displayedRisk = currentValue
                progress.progress = currentValue
                riskValueText.text = currentValue.toString()
            }
            start()
        }
        
        // Pulse glow ring on HIGH RISK transition
        if (clamped >= 70 && startValue < 70) {
            triggerRiskPulse(progress.parent as? View)
        }
    }
    
    private fun triggerRiskPulse(container: View?) {
        container ?: return
        riskPulseAnimator?.cancel()
        riskPulseAnimator = ValueAnimator.ofFloat(1f, 1.15f, 1f).apply {
            duration = 600
            addUpdateListener { animator ->
                val scale = animator.animatedValue as Float
                container.scaleX = scale
                container.scaleY = scale
            }
            start()
        }
    }

    private fun updateStatusPill(statusText: TextView, container: View, label: String) {
        val (displayLabel, color, background) = when (label.uppercase()) {
            "HIGH RISK" -> Triple("HIGH RISK", R.color.monitoring_status_high, R.drawable.bg_status_pill_high_overlay)
            "WARNING" -> Triple("WARNING", R.color.monitoring_status_warning, R.drawable.bg_status_pill_warning_overlay)
            else -> Triple("SAFE", R.color.monitoring_status_safe, R.drawable.bg_status_pill_safe_overlay)
        }
        statusText.text = displayLabel
        val targetColor = ContextCompat.getColor(requireContext(), color)
        container.setBackgroundResource(background)
        statusFlashAnimator?.cancel()
        val startColor = statusText.currentTextColor
        statusFlashAnimator = ValueAnimator.ofObject(ArgbEvaluator(), startColor, targetColor).apply {
            duration = 400
            addUpdateListener { animator ->
                val value = animator.animatedValue as Int
                statusText.setTextColor(value)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: Animator) {
                    statusText.animate().alpha(0.4f).setDuration(80).withEndAction {
                        statusText.animate().alpha(1f).setDuration(150).start()
                    }.start()
                }
            })
            start()
        }
    }

    private fun startGlowAnimation(glowRing: View) {
        rotateAnimator = ObjectAnimator.ofFloat(glowRing, View.ROTATION, 0f, 360f).apply {
            duration = 6000L
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        glowAnimator = ObjectAnimator.ofFloat(glowRing, View.ALPHA, 0.25f, 0.65f).apply {
            duration = 2000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }
    }

    private fun updateVignette(vignette: View, driverState: String) {
        val alpha = when (driverState.uppercase()) {
            "HIGH RISK" -> 0.5f
            "WARNING" -> 0.4f
            else -> 0.3f
        }
        vignette.animate()
            .alpha(alpha)
            .setDuration(400)
            .start()
        
        // Apply subtle color tint for HIGH RISK
        if (driverState.uppercase() == "HIGH RISK") {
            val colorFilter = android.graphics.PorterDuffColorFilter(
                ContextCompat.getColor(requireContext(), R.color.monitoring_status_high),
                android.graphics.PorterDuff.Mode.OVERLAY
            )
            vignette.background.colorFilter = colorFilter
        } else {
            vignette.background.colorFilter = null
        }
    }
    
    private fun updateAiHint(hintText: TextView, driverState: String) {
        val hintRes = when (driverState.uppercase()) {
            "HIGH RISK" -> R.string.monitoring_hint_high_risk
            "WARNING" -> R.string.monitoring_hint_warning
            else -> R.string.monitoring_hint_safe
        }
        hintText.text = getString(hintRes)
        hintText.animate()
            .alpha(0.7f)
            .setDuration(200)
            .withEndAction {
                hintText.animate()
                    .alpha(1f)
                    .setDuration(200)
                    .start()
            }
            .start()
    }
    
    private fun updateButtonPulse(button: MaterialButton, driverState: String) {
        buttonPulseAnimator?.cancel()
        if (driverState.uppercase() == "HIGH RISK") {
            buttonPulseAnimator = ValueAnimator.ofFloat(1f, 1.05f, 1f).apply {
                duration = 1500
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                addUpdateListener { animator ->
                    val scale = animator.animatedValue as Float
                    button.scaleX = scale
                    button.scaleY = scale
                }
                start()
            }
        } else {
            button.scaleX = 1f
            button.scaleY = 1f
        }
    }

    private fun formatElapsed(minutes: Int): String {
        val hours = minutes / 60
        val mins = minutes % 60
        return if (hours > 0) {
            getString(R.string.monitoring_elapsed_hours_format, hours, mins)
        } else {
            getString(R.string.monitoring_elapsed_minutes_format, mins)
        }
    }

    private fun hasCameraPermission(): Boolean {
        val context = context ?: return false
        return ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    private fun initializeCameraIfPossible() {
        if (hasCameraPermission()) {
            startCamera()
        } else {
            cameraStatusLabel?.text = getString(R.string.monitoring_camera_permission_required)
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val context = context ?: return
        val previewSurface = previewView ?: return
        cameraStatusLabel?.text = getString(R.string.monitoring_camera_initializing)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            val provider = cameraProviderFuture.get()
            cameraProvider = provider
            bindCameraUseCases(provider, previewSurface)
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindCameraUseCases(provider: ProcessCameraProvider, previewSurface: PreviewView) {
        provider.unbindAll()

        val preview = Preview.Builder()
            .build()
            .also { it.setSurfaceProvider(previewSurface.surfaceProvider) }

        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setTargetRotation(previewSurface.display?.rotation ?: Surface.ROTATION_0)
            .build()
            .also { it.setAnalyzer(cameraExecutor, FrameAnalyzer()) }

        val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

        provider.bindToLifecycle(viewLifecycleOwner, cameraSelector, preview, analysis)
        previewUseCase = preview
        analysisUseCase = analysis
    }

    private inner class FrameAnalyzer : ImageAnalysis.Analyzer {
        private var frameCount = 0
        private var lastTimestamp = System.currentTimeMillis()
        private var lastAnalysisTime = 0L
        private var lastMouthLogTime = 0L
        private val analysisIntervalMs = 500L // Analyze every ~500ms (2 FPS for face detection)
        private val mouthLogIntervalMs = 1000L // Log mouth ratio every 1 second to avoid spam
        private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

        override fun analyze(image: ImageProxy) {
            frameCount++
            val now = System.currentTimeMillis()
            if (now - lastTimestamp >= 1000) {
                val fps = frameCount * 1000f / (now - lastTimestamp)
                frameCount = 0
                lastTimestamp = now
                cameraStatusLabel?.post {
                    cameraStatusLabel?.text = getString(R.string.monitoring_camera_active, fps)
                }
            }

            // Throttle face landmark detection to avoid overloading
            if (now - lastAnalysisTime >= analysisIntervalMs) {
                lastAnalysisTime = now
                analyzeFaceLandmarks(image)
            }

            image.close()
        }

        private fun analyzeFaceLandmarks(imageProxy: ImageProxy) {
            val helper = faceLandmarkerHelper ?: return

            try {
                val timestampMs = System.currentTimeMillis()
                val result = helper.detectFromImageProxy(imageProxy, timestampMs)

                val signals = if (result != null && result.faceLandmarks().isNotEmpty()) {
                    // Face is present - use first face's landmarks
                    val landmarks = result.faceLandmarks()[0] // First face
                    computeFatigueSignals(landmarks, timestampMs)
                } else {
                    // No face detected - only set facePresent = false when truly no faces
                    android.util.Log.d("FatigueDebug", "No face detected in frame")
                    FatigueSignals(
                        facePresent = false,
                        eyeOpenRatio = 0f,
                        mouthOpenRatio = 0f,
                        headPitchDeg = 0f,
                        headYawDeg = 0f,
                        timestampMillis = timestampMs
                    )
                }

                // Send signals to ViewModel on main thread
                mainHandler.post {
                    viewModel.onFatigueSignals(signals)
                }
            } catch (e: Exception) {
                android.util.Log.e("FrameAnalyzer", "Error analyzing face landmarks", e)
            }
        }

        private fun computeFatigueSignals(landmarks: List<*>, timestampMs: Long): FatigueSignals {
            // MediaPipe face landmark indices (468 total landmarks)
            // Left eye EAR landmarks: [33, 160, 158, 133, 153, 144]
            val leftEyeP1 = 33   // left corner
            val leftEyeP2 = 160  // top
            val leftEyeP3 = 158  // top inner
            val leftEyeP4 = 133  // right corner
            val leftEyeP5 = 153  // bottom inner
            val leftEyeP6 = 144  // bottom
            
            // Right eye EAR landmarks: [362, 385, 387, 263, 373, 380]
            val rightEyeP1 = 362  // left corner
            val rightEyeP2 = 385  // top
            val rightEyeP3 = 387  // top inner
            val rightEyeP4 = 263  // right corner
            val rightEyeP5 = 373  // bottom inner
            val rightEyeP6 = 380  // bottom
            
            // Mouth landmarks (MediaPipe Face Mesh 468 landmarks)
            // Use inner lip landmarks for more accurate mouth opening detection
            val upperLipCenter = 13   // Upper inner lip center
            val lowerLipCenter = 14   // Lower inner lip center
            val leftMouthCorner = 61  // Left mouth corner
            val rightMouthCorner = 291 // Right mouth corner
            
            // Head pose landmarks for pitch estimation
            val leftEyeCenter = 33  // left eye inner corner (approximate center)
            val rightEyeCenter = 263  // right eye inner corner (approximate center)
            val noseTip = 4
            val chin = 18  // chin point

            // Ensure we have enough landmarks for reliable detection
            // MediaPipe Face Mesh has 468 landmarks, but we need at least key ones
            if (landmarks.size < 300) {
                // Not enough landmarks - treat as face not properly detected
                android.util.Log.w("FrameAnalyzer", "Insufficient landmarks: ${landmarks.size}")
                return FatigueSignals(
                    facePresent = false, // Not enough landmarks = unreliable detection
                    eyeOpenRatio = 0f,
                    mouthOpenRatio = 0f,
                    headPitchDeg = 0f,
                    headYawDeg = 0f,
                    timestampMillis = timestampMs
                )
            }

            // Helper function to calculate distance using reflection for MediaPipe landmarks
            fun distance(a: Any?, b: Any?): Float {
                if (a == null || b == null) return 0f
                try {
                    val aX = a.javaClass.getMethod("x").invoke(a) as? Float ?: 0f
                    val aY = a.javaClass.getMethod("y").invoke(a) as? Float ?: 0f
                    val bX = b.javaClass.getMethod("x").invoke(b) as? Float ?: 0f
                    val bY = b.javaClass.getMethod("y").invoke(b) as? Float ?: 0f
                    val dx = aX - bX
                    val dy = aY - bY
                    return kotlin.math.sqrt(dx * dx + dy * dy)
                } catch (e: Exception) {
                    android.util.Log.e("FrameAnalyzer", "Error calculating distance", e)
                    return 0f
                }
            }

            // Safely get landmarks with bounds checking
            fun getLandmark(index: Int): Any? {
                return if (index < landmarks.size) landmarks[index] else null
            }

            // Calculate EAR (Eye Aspect Ratio) for left eye
            // EAR = (||P2-P6|| + ||P3-P5||) / (2 * ||P1-P4||)
            val leftEyeVertical1 = distance(getLandmark(leftEyeP2), getLandmark(leftEyeP6))
            val leftEyeVertical2 = distance(getLandmark(leftEyeP3), getLandmark(leftEyeP5))
            val leftEyeHorizontal = distance(getLandmark(leftEyeP1), getLandmark(leftEyeP4))
            val leftRawEAR = if (leftEyeHorizontal > 0.001f) {
                (leftEyeVertical1 + leftEyeVertical2) / (2f * leftEyeHorizontal)
            } else 0f

            // Calculate EAR for right eye
            val rightEyeVertical1 = distance(getLandmark(rightEyeP2), getLandmark(rightEyeP6))
            val rightEyeVertical2 = distance(getLandmark(rightEyeP3), getLandmark(rightEyeP5))
            val rightEyeHorizontal = distance(getLandmark(rightEyeP1), getLandmark(rightEyeP4))
            val rightRawEAR = if (rightEyeHorizontal > 0.001f) {
                (rightEyeVertical1 + rightEyeVertical2) / (2f * rightEyeHorizontal)
            } else 0f

            // Average left and right eyes to get raw eye ratio
            val rawEyeRatio = (leftRawEAR + rightRawEAR) / 2f
            
            // Normalize: Raw EAR values are typically small (0.01-0.04), so scale them up
            // Scale factor of 20f should turn e.g. 0.02 → 0.4, 0.03 → 0.6, 0.04 → 0.8
            val eyeScaled = (rawEyeRatio * FatigueConfig.EYE_RATIO_SCALE).coerceIn(0f, 1f)
            
            // INVERT: We want 1.0 = open, 0.0 = closed
            // The raw EAR calculation appears to be inverted (high when closed, low when open),
            // so we invert the scaled value to get the correct behavior.
            val eyeOpenRatio = 1f - eyeScaled
            
            // Debug logging for eyeOpenRatio (throttled)
            val shouldLogEye = (timestampMs - lastMouthLogTime >= mouthLogIntervalMs)
            if (shouldLogEye) {
                android.util.Log.d("EyeDebug", "rawEyeRatio=$rawEyeRatio eyeScaled=$eyeScaled eyeOpenRatio=$eyeOpenRatio leftEAR=$leftRawEAR rightEAR=$rightRawEAR")
            }

            // Calculate mouth openness (normalized by horizontal width)
            // Use center vertical distance between upper and lower lip
            // Normalize by horizontal distance between mouth corners
            val upperLip = getLandmark(upperLipCenter)
            val lowerLip = getLandmark(lowerLipCenter)
            val leftMouth = getLandmark(leftMouthCorner)
            val rightMouth = getLandmark(rightMouthCorner)
            
            val mouthVertical = distance(upperLip, lowerLip)
            val mouthHorizontal = distance(leftMouth, rightMouth)
            
            // Compute raw ratio: vertical opening / horizontal width
            // Raw ratio is typically very small (e.g., 0.01-0.03 for closed, 0.02-0.04 for open)
            val rawRatio = if (mouthHorizontal > 0.001f) {
                mouthVertical / mouthHorizontal
            } else {
                0f
            }
            
            // Empirically, rawRatio is very small. Amplify it with a scale factor.
            // Scale factor of 20f should turn e.g. 0.01 → 0.2, 0.02 → 0.4, 0.03 → 0.6
            // This maps closed mouth (~0.01) to ~0.2, and wide open (~0.03-0.04) to ~0.6-0.8
            val mouthScaled = rawRatio * 20f
            
            // Clamp to 0-1 range
            val mouthOpenRatio = mouthScaled.coerceIn(0f, 1f)
            
            // Debug logging for mouthOpenRatio (throttled - log every 1 second or when mouth is open)
            val shouldLog = (timestampMs - lastMouthLogTime >= mouthLogIntervalMs) || 
                           (mouthOpenRatio >= FatigueConfig.MOUTH_OPEN_YAWN_THRESHOLD)
            if (shouldLog) {
                lastMouthLogTime = timestampMs
                android.util.Log.d("YawnDebug", "mouthVertical=$mouthVertical mouthHorizontal=$mouthHorizontal rawRatio=$rawRatio mouthOpenRatio=$mouthOpenRatio")
            }

            // Estimate head pitch (looking down = positive pitch)
            // Use vertical distance from eyes to nose relative to face height
            val leftEye = getLandmark(leftEyeCenter)
            val rightEye = getLandmark(rightEyeCenter)
            val nose = getLandmark(noseTip)
            val chinPoint = getLandmark(chin)
            
            val headPitchDeg = if (leftEye != null && rightEye != null && nose != null && chinPoint != null) {
                try {
                    // Get Y coordinates (vertical position in normalized coordinates)
                    val leftEyeY = leftEye.javaClass.getMethod("y").invoke(leftEye) as? Float ?: 0f
                    val rightEyeY = rightEye.javaClass.getMethod("y").invoke(rightEye) as? Float ?: 0f
                    val noseY = nose.javaClass.getMethod("y").invoke(nose) as? Float ?: 0f
                    val chinY = chinPoint.javaClass.getMethod("y").invoke(chinPoint) as? Float ?: 0f
                    
                    // Average eye Y position
                    val eyeCenterY = (leftEyeY + rightEyeY) / 2f
                    
                    // Face height (from eyes to chin)
                    val faceHeight = kotlin.math.abs(chinY - eyeCenterY)
                    
                    if (faceHeight > 0.01f) {
                        // Nose position relative to eyes
                        // When looking forward: noseY ≈ eyeCenterY (small difference)
                        // When looking down: noseY > eyeCenterY (nose is below eyes)
                        val noseOffset = noseY - eyeCenterY
                        
                        // Normalize by face height and convert to approximate degrees
                        // More nose below eyes = higher pitch angle
                        val normalizedOffset = (noseOffset / faceHeight).coerceIn(-0.5f, 0.5f)
                        
                        // Map to degrees: 0-10° forward, 20+° looking down
                        // Simple linear mapping: normalizedOffset of 0.1 → ~20 degrees
                        (normalizedOffset * 200f).coerceIn(0f, 45f)
                    } else {
                        0f
                    }
                } catch (e: Exception) {
                    android.util.Log.e("FrameAnalyzer", "Error calculating head pitch", e)
                    0f
                }
            } else {
                0f
            }

            // Estimate head yaw (left/right rotation) using relative positions of eyes and nose
            // When looking forward: nose is centered between eyes
            // When looking left: nose appears to shift right relative to eyes
            // When looking right: nose appears to shift left relative to eyes
            val headYawDeg = if (leftEye != null && rightEye != null && nose != null) {
                try {
                    // Get X coordinates (horizontal position in normalized coordinates)
                    val leftEyeX = leftEye.javaClass.getMethod("x").invoke(leftEye) as? Float ?: 0f
                    val rightEyeX = rightEye.javaClass.getMethod("x").invoke(rightEye) as? Float ?: 0f
                    val noseX = nose.javaClass.getMethod("x").invoke(nose) as? Float ?: 0f
                    
                    // Eye center X position
                    val eyeCenterX = (leftEyeX + rightEyeX) / 2f
                    
                    // Distance between eyes (face width at eye level)
                    val eyeDistance = kotlin.math.abs(rightEyeX - leftEyeX)
                    
                    if (eyeDistance > 0.01f) {
                        // Nose offset from eye center (normalized by eye distance)
                        // Positive = nose is to the right of center (looking left)
                        // Negative = nose is to the left of center (looking right)
                        val noseOffset = (noseX - eyeCenterX) / eyeDistance
                        
                        // Map to degrees: -45 to +45 degrees
                        // Simple linear mapping: offset of 0.1 → ~15 degrees
                        (noseOffset * 150f).coerceIn(-45f, 45f)
                    } else {
                        0f
                    }
                } catch (e: Exception) {
                    android.util.Log.e("FrameAnalyzer", "Error calculating head yaw", e)
                    0f
                }
            } else {
                0f
            }

            return FatigueSignals(
                facePresent = true,
                eyeOpenRatio = eyeOpenRatio,
                mouthOpenRatio = mouthOpenRatio,
                headPitchDeg = headPitchDeg,
                headYawDeg = headYawDeg,
                timestampMillis = timestampMs
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "adaptive_copilot_prefs"
        private const val KEY_VOICE_ALERTS = "voice_alerts_enabled"
    }
}
