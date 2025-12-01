package com.example.adaptivecopilot.ui.calibration

import android.animation.ValueAnimator
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.adaptivecopilot.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.CircularProgressIndicator

class CalibrationFragment : Fragment(R.layout.fragment_calibration) {

    private enum class CalibrationStep { STEP1, STEP2, STEP3, DONE }

    private var currentStep = CalibrationStep.STEP1
    private var countdownTimer: CountDownTimer? = null
    private var borderAnimator: ValueAnimator? = null
    private var isTimerRunning = false

    private lateinit var primaryButton: MaterialButton
    private lateinit var doneButton: MaterialButton
    private lateinit var recordingLabel: TextView
    private lateinit var countdownText: TextView
    private lateinit var cameraHint: TextView
    private lateinit var progressIndicator: CircularProgressIndicator
    private lateinit var cameraIcon: ImageView
    private lateinit var cameraCard: MaterialCardView
    private lateinit var stepCard1: MaterialCardView
    private lateinit var stepCard2: MaterialCardView
    private lateinit var stepCard3: MaterialCardView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        primaryButton = view.findViewById(R.id.buttonStartCalibration)
        doneButton = view.findViewById(R.id.buttonDoneCalibration)
        recordingLabel = view.findViewById(R.id.textRecording)
        countdownText = view.findViewById(R.id.textCountdown)
        cameraHint = view.findViewById(R.id.textCameraHint)
        progressIndicator = view.findViewById(R.id.progressCalibration)
        cameraIcon = view.findViewById(R.id.iconCameraState)
        cameraCard = view.findViewById(R.id.cardCameraPreview)
        stepCard1 = view.findViewById(R.id.cardStep1)
        stepCard2 = view.findViewById(R.id.cardStep2)
        stepCard3 = view.findViewById(R.id.cardStep3)
        progressIndicator.max = CALIBRATION_SECONDS

        view.findViewById<View>(R.id.textCalibrationBack).setOnClickListener {
            findNavController().popBackStack()
        }
        primaryButton.setOnClickListener { handlePrimaryAction() }
        doneButton.setOnClickListener {
            findNavController().popBackStack()
        }

        updateUiForStep(currentStep)
    }

    override fun onDestroyView() {
        countdownTimer?.cancel()
        borderAnimator?.cancel()
        super.onDestroyView()
    }

    private fun handlePrimaryAction() {
        when (currentStep) {
            CalibrationStep.STEP1 -> {
                currentStep = CalibrationStep.STEP2
                updateUiForStep(currentStep)
            }
            CalibrationStep.STEP2 -> {
                currentStep = CalibrationStep.STEP3
                updateUiForStep(currentStep)
            }
            CalibrationStep.STEP3 -> {
                if (!isTimerRunning) startCalibrationTimer()
            }
            CalibrationStep.DONE -> Unit
        }
    }

    private fun updateUiForStep(step: CalibrationStep) {
        highlightStepCards(step)
        when (step) {
            CalibrationStep.STEP1 -> {
                primaryButton.isEnabled = true
                primaryButton.text = getString(R.string.calibration_action_next)
                recordingLabel.visibility = View.GONE
                countdownText.visibility = View.GONE
                progressIndicator.visibility = View.GONE
                doneButton.visibility = View.GONE
                cameraHint.text = getString(R.string.calibration_hint_step1)
            }
            CalibrationStep.STEP2 -> {
                primaryButton.isEnabled = true
                primaryButton.text = getString(R.string.calibration_action_next)
                recordingLabel.visibility = View.GONE
                countdownText.visibility = View.GONE
                progressIndicator.visibility = View.GONE
                doneButton.visibility = View.GONE
                cameraHint.text = getString(R.string.calibration_hint_step2)
            }
            CalibrationStep.STEP3 -> {
                primaryButton.isEnabled = !isTimerRunning
                primaryButton.text = getString(R.string.start_calibration)
                recordingLabel.visibility = if (isTimerRunning) View.VISIBLE else View.GONE
                countdownText.visibility = View.VISIBLE
                countdownText.text = getString(R.string.calibration_seconds_format, CALIBRATION_SECONDS)
                progressIndicator.visibility = View.VISIBLE
                progressIndicator.progress = 0
                doneButton.visibility = View.GONE
                cameraHint.text = getString(R.string.calibration_hint_step3)
            }
            CalibrationStep.DONE -> {
                primaryButton.isEnabled = false
                recordingLabel.visibility = View.VISIBLE
                recordingLabel.text = getString(R.string.calibration_complete)
                countdownText.visibility = View.VISIBLE
                countdownText.text = getString(R.string.calibration_done)
                progressIndicator.visibility = View.GONE
                doneButton.visibility = View.VISIBLE
                cameraHint.text = getString(R.string.calibration_complete_hint)
                cameraIcon.setImageResource(R.drawable.ic_success_check)
                cameraIcon.visibility = View.VISIBLE
            }
        }
    }

    private fun highlightStepCards(step: CalibrationStep) {
        setCardActive(stepCard1, step == CalibrationStep.STEP1)
        setCardActive(stepCard2, step == CalibrationStep.STEP2)
        setCardActive(stepCard3, step == CalibrationStep.STEP3 || step == CalibrationStep.DONE)
    }

    private fun setCardActive(card: MaterialCardView, active: Boolean) {
        val activeColor = ContextCompat.getColor(requireContext(), R.color.home_card_background)
        val inactiveColor = ContextCompat.getColor(requireContext(), R.color.home_card_secondary)
        card.setCardBackgroundColor(if (active) activeColor else inactiveColor)
        card.strokeWidth = if (active) dpToPx(2f) else 0
        card.strokeColor = ContextCompat.getColor(requireContext(), R.color.home_primary_teal)
    }

    private fun startCalibrationTimer() {
        // TODO: Integrate real camera/ML baseline capture instead of the mock timer.
        isTimerRunning = true
        primaryButton.isEnabled = false
        recordingLabel.text = getString(R.string.calibrating_recording)
        recordingLabel.visibility = View.VISIBLE
        cameraHint.text = getString(R.string.calibrating_hint)
        startBorderPulse()
        countdownTimer?.cancel()
        countdownTimer = object : CountDownTimer(CALIBRATION_DURATION_MS, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val secondsRemaining = (millisUntilFinished / 1000L).toInt()
                val elapsed = CALIBRATION_SECONDS - secondsRemaining
                countdownText.text = getString(R.string.calibration_seconds_format, secondsRemaining)
                progressIndicator.progress = elapsed
            }

            override fun onFinish() {
                progressIndicator.progress = CALIBRATION_SECONDS
                stopBorderPulse()
                isTimerRunning = false
                currentStep = CalibrationStep.DONE
                updateUiForStep(currentStep)
            }
        }.start()
    }

    private fun startBorderPulse() {
        borderAnimator?.cancel()
        val min = dpToPx(2f)
        val max = dpToPx(8f)
        borderAnimator = ValueAnimator.ofInt(min, max).apply {
            duration = 1200L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { cameraCard.strokeWidth = it.animatedValue as Int }
            start()
        }
    }

    private fun stopBorderPulse() {
        borderAnimator?.cancel()
        cameraCard.strokeWidth = dpToPx(2f)
    }

    private fun dpToPx(value: Float): Int {
        val density = resources.displayMetrics.density
        return (value * density).toInt()
    }

    companion object {
        private const val CALIBRATION_SECONDS = 30
        private const val CALIBRATION_DURATION_MS = CALIBRATION_SECONDS * 1000L
        // TODO: replace mock timer with real camera/ML pipeline once available.
    }
}
