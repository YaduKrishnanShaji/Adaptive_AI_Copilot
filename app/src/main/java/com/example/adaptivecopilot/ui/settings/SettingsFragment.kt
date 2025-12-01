package com.example.adaptivecopilot.ui.settings

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.adaptivecopilot.R
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private val prefs by lazy {
        requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val pushSwitch = view.findViewById<SwitchMaterial>(R.id.switchPushNotifications)
        val voiceSwitch = view.findViewById<SwitchMaterial>(R.id.switchVoiceAlerts)
        val sensitivitySlider = view.findViewById<Slider>(R.id.sliderSensitivity)
        val sensitivityLabel = view.findViewById<TextView>(R.id.textSensitivityValue)

        val pushEnabled = prefs.getBoolean(KEY_PUSH_NOTIFS, true)
        val voiceEnabled = prefs.getBoolean(KEY_VOICE_ALERTS, true)
        val sensitivity = prefs.getInt(KEY_SENSITIVITY, DEFAULT_SENSITIVITY)

        pushSwitch.isChecked = pushEnabled
        voiceSwitch.isChecked = voiceEnabled
        sensitivitySlider.value = sensitivity.toFloat()
        sensitivityLabel.text = sensitivityLabelFor(sensitivity)

        pushSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_PUSH_NOTIFS, isChecked).apply()
            Toast.makeText(
                requireContext(),
                if (isChecked) getString(R.string.settings_push_enabled) else getString(R.string.settings_push_disabled),
                Toast.LENGTH_SHORT
            ).show()
            // TODO wire push preference into push notification manager
        }

        voiceSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_VOICE_ALERTS, isChecked).commit()
            android.util.Log.d("SettingsFragment", "Voice alerts setting saved: $isChecked (key=$KEY_VOICE_ALERTS)")
            Toast.makeText(
                requireContext(),
                if (isChecked) getString(R.string.settings_voice_enabled) else getString(R.string.settings_voice_disabled),
                Toast.LENGTH_SHORT
            ).show()
            // MonitoringFragment now honors this flag to control alert sound playback
        }

        sensitivitySlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val level = value.toInt().coerceIn(0, 2)
            prefs.edit().putInt(KEY_SENSITIVITY, level).apply()
            sensitivityLabel.text = sensitivityLabelFor(level)
            // TODO: calibrate driver risk thresholds using this sensitivity
        }
    }

    private fun sensitivityLabelFor(level: Int): String =
        when (level) {
            0 -> getString(R.string.settings_sensitivity_low)
            2 -> getString(R.string.settings_sensitivity_high)
            else -> getString(R.string.settings_sensitivity_medium)
        }

    companion object {
        private const val PREFS_NAME = "adaptive_copilot_prefs"
        private const val KEY_PUSH_NOTIFS = "push_notifications_enabled"
        private const val KEY_VOICE_ALERTS = "voice_alerts_enabled"
        private const val KEY_SENSITIVITY = "alert_sensitivity"
        private const val DEFAULT_SENSITIVITY = 1
    }
}

