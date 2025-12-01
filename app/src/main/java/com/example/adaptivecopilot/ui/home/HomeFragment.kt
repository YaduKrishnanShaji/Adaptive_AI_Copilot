package com.example.adaptivecopilot.ui.home

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.adaptivecopilot.R

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var pulseAnimator: ObjectAnimator? = null
    private var iconHaloAnimator: ValueAnimator? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val iconHalo = view.findViewById<View>(R.id.iconHalo)
        val startButton = view.findViewById<View>(R.id.buttonStartDrive)
        val analyticsButton = view.findViewById<View>(R.id.buttonViewAnalytics)
        val settingsButton = view.findViewById<View>(R.id.buttonSettings)
        val featureCards = listOf(
            view.findViewById<View>(R.id.cardMonitoring),
            view.findViewById<View>(R.id.cardSafety),
            view.findViewById<View>(R.id.cardCoaching)
        )
        // TODO: Hook feature cards to their respective deep links when available.

        animateIconHalo(iconHalo)
        animateFeatureCards(featureCards)
        animateStartButton(startButton)

        analyticsButton.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_analytics)
        }
        settingsButton.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_tools)
        }
        startButton.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_monitoring)
        }
    }

    override fun onDestroyView() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        iconHaloAnimator?.cancel()
        iconHaloAnimator = null
        super.onDestroyView()
    }

    private fun animateIconHalo(haloView: View) {
        haloView.scaleX = 0.95f
        haloView.scaleY = 0.95f
        haloView.alpha = 0.9f
        iconHaloAnimator?.cancel()
        val duration = resources.getInteger(R.integer.pulse_animation_duration).toLong() * 2
        iconHaloAnimator = ValueAnimator.ofFloat(0.95f, 1.05f).apply {
            this.duration = duration
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { animator ->
                val scale = animator.animatedValue as Float
                haloView.scaleX = scale
                haloView.scaleY = scale
                haloView.alpha = 0.85f + (scale - 0.95f) * 2.5f
            }
        }
        haloView.post { iconHaloAnimator?.start() }
    }

    private fun animateStartButton(button: View) {
        val duration = resources.getInteger(R.integer.pulse_animation_duration).toLong()
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
            button,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.05f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.05f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.9f, 1f)
        ).apply {
            this.duration = duration
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        button.post { pulseAnimator?.start() }
    }

    private fun animateFeatureCards(cards: List<View>) {
        if (cards.isEmpty()) return

        val duration = resources.getInteger(R.integer.entry_animation_duration).toLong()
        val stagger = resources.getInteger(R.integer.entry_animation_stagger).toLong()
        cards.forEach { card ->
            card.alpha = 0f
            card.translationY = 50f
        }

        cards.first().doOnPreDraw {
            cards.forEachIndexed { index, card ->
                card.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(duration)
                    .setStartDelay(stagger * index)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
    }
    private fun fadeInStatusBar(statusBar: View) {
    }
} // <--- Add this closing brace here
