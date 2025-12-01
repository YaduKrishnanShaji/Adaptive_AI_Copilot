package com.example.adaptivecopilot.ui.tools

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.adaptivecopilot.R
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial

class ToolsFragment : Fragment(R.layout.fragment_tools) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navController = findNavController()

        setupCard(view.findViewById(R.id.tileBreathing)) {
            navController.navigate(R.id.action_toolsFragment_to_breathingFragment)
        }

        setupCard(view.findViewById(R.id.tileCalibration)) {
            navController.navigate(R.id.action_toolsFragment_to_calibrationFragment)
        }

        setupCard(view.findViewById(R.id.tileHistory)) {
            navController.navigate(R.id.historyFragment)
        }

        setupCard(view.findViewById(R.id.tileAnalytics)) {
            navController.navigate(R.id.action_toolsFragment_to_analyticsFragment)
        }

        setupCard(view.findViewById(R.id.tileRouteSafety)) {
            navController.navigate(R.id.routeSafetyFragment)
        }

        setupCard(view.findViewById(R.id.tileAlerts)) {
            navController.navigate(R.id.action_toolsFragment_to_settingsFragment)
        }

        setupCard(view.findViewById(R.id.tileTheme)) {
            Toast.makeText(requireContext(), "Theme controls coming soon", Toast.LENGTH_SHORT).show()
        }

        setupCard(view.findViewById(R.id.tilePrivacy)) {
            Toast.makeText(requireContext(), "Privacy dashboard coming soon", Toast.LENGTH_SHORT).show()
        }

        view.findViewById<View>(R.id.textToolsBack).setOnClickListener {
            navController.popBackStack()
        }

        view.findViewById<SwitchMaterial>(R.id.switchPushNotifications).setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                requireContext(),
                if (isChecked) "Push alerts enabled" else "Push alerts disabled",
                Toast.LENGTH_SHORT
            ).show()
        }

        view.findViewById<SwitchMaterial>(R.id.switchVoiceAlerts).setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                requireContext(),
                if (isChecked) "Voice alerts enabled" else "Voice alerts disabled",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun setupCard(card: MaterialCardView, onClick: () -> Unit) {
        card.setOnClickListener {
            card.animate()
                .scaleX(0.96f)
                .scaleY(0.96f)
                .setDuration(80)
                .withEndAction {
                    card.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(140)
                        .start()
                    onClick()
                }
                .start()
        }
    }
}

