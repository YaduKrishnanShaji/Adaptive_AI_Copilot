package com.example.adaptivecopilot.ui.splash

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.example.adaptivecopilot.R
import com.example.adaptivecopilot.databinding.FragmentSplashBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashFragment : Fragment() {

    private var _binding: FragmentSplashBinding? = null
    private val binding get() = _binding!!

    private var progressAnimator: ValueAnimator? = null
    private var haloAnimator: ValueAnimator? = null
    private var navigationJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSplashBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        startLoadingAnimation()
        startIconPulse()
        scheduleNavigation()
    }

    override fun onDestroyView() {
        progressAnimator?.cancel()
        haloAnimator?.cancel()
        navigationJob?.cancel()
        _binding = null
        super.onDestroyView()
    }

    private fun startLoadingAnimation() {
        val targetProgress = binding.loadingBar.max
        progressAnimator = ValueAnimator.ofInt(0, targetProgress).apply {
            duration = SPLASH_DURATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                binding.loadingBar.progress = animator.animatedValue as Int
            }
        }
        binding.loadingBar.post { progressAnimator?.start() }
    }

    private fun startIconPulse() {
        val haloView = binding.iconHalo
        haloView.scaleX = 0.95f
        haloView.scaleY = 0.95f
        haloAnimator = ValueAnimator.ofFloat(0.95f, 1.08f).apply {
            duration = SPLASH_DURATION_MS / 2
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { animator ->
                val scale = animator.animatedValue as Float
                haloView.scaleX = scale
                haloView.scaleY = scale
                haloView.alpha = 0.85f + (scale - 0.95f) * 2
            }
        }
        haloView.post { haloAnimator?.start() }
    }

    private fun scheduleNavigation() {
        navigationJob?.cancel()
        navigationJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(SPLASH_DURATION_MS + NAVIGATION_BUFFER_MS)
            navigateToHome()
        }
    }

    private fun navigateToHome() {
        if (!isAdded) return
        val navController = findNavController()
        navController.navigate(
            R.id.homeFragment,
            null,
            navOptions {
                popUpTo(R.id.splashFragment) {
                    inclusive = true
                }
            }
        )
    }

    companion object {
        private const val SPLASH_DURATION_MS = 2500L
        private const val NAVIGATION_BUFFER_MS = 150L
    }
}

