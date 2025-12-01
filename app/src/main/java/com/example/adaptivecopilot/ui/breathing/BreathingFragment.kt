package com.example.adaptivecopilot.ui.breathing

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.adaptivecopilot.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class BreathingFragment : Fragment(R.layout.fragment_breathing) {

    private enum class Phase(val label: String) {
        IN("Breathe In"),
        HOLD("Hold"),
        OUT("Breathe Out")
    }

    private val phaseOrder = listOf(Phase.IN, Phase.HOLD, Phase.OUT)

    private var currentPhaseIndex = 0
    private var roundsCompleted = 0
    private var elapsedSeconds = 0
    private var isRunning = false

    private var phaseAnimator: ValueAnimator? = null
    private var glowAnimator: ValueAnimator? = null
    private var timerJob: Job? = null

    private lateinit var circle: View
    private lateinit var glow: View
    private lateinit var phaseText: TextView
    private lateinit var timerText: TextView
    private lateinit var roundsText: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        circle = view.findViewById(R.id.breathingCircle)
        glow = view.findViewById(R.id.breathingGlow)
        phaseText = view.findViewById(R.id.textPhase)
        timerText = view.findViewById(R.id.textTimer)
        roundsText = view.findViewById(R.id.textRounds)

        view.findViewById<View>(R.id.textBack).setOnClickListener { findNavController().popBackStack() }
        view.findViewById<View>(R.id.buttonStart).setOnClickListener { startOrResume() }
        view.findViewById<View>(R.id.buttonPause).setOnClickListener { pauseSession() }
        view.findViewById<View>(R.id.buttonEnd).setOnClickListener { endSession() }

        updatePhaseLabel()
        updateTimer()
        updateRounds()
    }

    override fun onDestroyView() {
        phaseAnimator?.cancel()
        glowAnimator?.cancel()
        timerJob?.cancel()
        super.onDestroyView()
    }

    private fun startOrResume() {
        if (isRunning) return
        isRunning = true

        if (phaseAnimator?.isPaused == true) {
            phaseAnimator?.resume()
            glowAnimator?.resume()
        } else {
            startPhase(currentPhase())
        }
        startTimer()
    }

    private fun pauseSession() {
        if (!isRunning) return
        isRunning = false
        phaseAnimator?.pause()
        glowAnimator?.pause()
        timerJob?.cancel()
    }

    private fun endSession() {
        isRunning = false
        currentPhaseIndex = 0
        roundsCompleted = 0
        elapsedSeconds = 0
        phaseAnimator?.cancel()
        glowAnimator?.cancel()
        timerJob?.cancel()
        resetVisuals()
        updatePhaseLabel()
        updateTimer()
        updateRounds()
    }

    private fun startPhase(phase: Phase) {
        updatePhaseLabel()
        val duration = phaseDuration(phase)
        val (startScale, endScale) = when (phase) {
            Phase.IN -> 0.9f to 1.1f
            Phase.HOLD -> 1.1f to 1.1f
            Phase.OUT -> 1.1f to 0.9f
        }

        phaseAnimator?.cancel()
        phaseAnimator = ValueAnimator.ofFloat(startScale, endScale).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val scale = animator.animatedValue as Float
                circle.scaleX = scale
                circle.scaleY = scale
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!isRunning) return
                    advancePhase()
                }
            })
            start()
        }

        glowAnimator?.cancel()
        glowAnimator = ValueAnimator.ofFloat(0.3f, 0.7f).apply {
            this.duration = duration
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { glow.alpha = it.animatedValue as Float }
            start()
        }
    }

    private fun advancePhase() {
        currentPhaseIndex = (currentPhaseIndex + 1) % phaseOrder.size
        if (currentPhase() == Phase.IN) {
            roundsCompleted++
            updateRounds()
        }
        startPhase(currentPhase())
    }

    private fun phaseDuration(phase: Phase): Long = when (phase) {
        Phase.IN -> IN_DURATION_MS
        Phase.HOLD -> HOLD_DURATION_MS
        Phase.OUT -> OUT_DURATION_MS
    }

    private fun currentPhase(): Phase = phaseOrder[currentPhaseIndex]

    private fun updatePhaseLabel() {
        phaseText.text = currentPhase().label
    }

    private fun updateRounds() {
        roundsText.text = roundsCompleted.toString()
    }

    private fun updateTimer() {
        val minutes = elapsedSeconds / 60
        val seconds = elapsedSeconds % 60
        timerText.text = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }

    private fun resetVisuals() {
        circle.scaleX = 1f
        circle.scaleY = 1f
        glow.alpha = 0.3f
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewLifecycleOwner.lifecycleScope.launch {
            while (isRunning) {
                delay(1000)
                elapsedSeconds++
                updateTimer()
            }
        }
    }

    companion object {
        private const val IN_DURATION_MS = 4000L
        private const val HOLD_DURATION_MS = 2000L
        private const val OUT_DURATION_MS = 4000L
    }
}
