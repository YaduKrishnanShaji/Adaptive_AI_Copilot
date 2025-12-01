package com.example.adaptivecopilot.ui.monitoring

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import com.example.adaptivecopilot.R

/**
 * Manages playing alert sounds for high-risk driver states.
 * Prevents sound spamming by enforcing a minimum interval between plays.
 */
class AlertSoundManager(
    private val context: Context
) {
    private var mediaPlayer: MediaPlayer? = null
    private var soundPool: SoundPool? = null
    private var systemSoundId: Int = 0
    private var lastPlayTimeMillis: Long = 0L
    private val minIntervalMillis = 10_000L // 10 seconds between plays
    private val tag = "AlertSoundManager"

    init {
        // Initialize SoundPool for system sound fallback
        soundPool = SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
    }

    /**
     * Plays the alert sound if enough time has passed since the last play.
     * TODO: Read a 'voice alerts enabled' flag from Settings/SharedPreferences
     * before playing the sound, so the user can turn it off in SettingsFragment.
     */
    fun playAlert() {
        val now = System.currentTimeMillis()
        if (now - lastPlayTimeMillis < minIntervalMillis) {
            Log.d(tag, "Alert sound skipped - too soon since last play")
            return // avoid spamming the sound
        }
        lastPlayTimeMillis = now

        mediaPlayer?.release()
        mediaPlayer = null

        // Try to load the custom alert sound
        try {
            mediaPlayer = MediaPlayer.create(context, R.raw.alert_beep)?.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setOnCompletionListener {
                    it.release()
                    if (mediaPlayer === it) mediaPlayer = null
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(tag, "MediaPlayer error: what=$what, extra=$extra")
                    release()
                    if (mediaPlayer === this) mediaPlayer = null
                    // Fallback to system sound on error
                    playSystemSoundFallback()
                    true
                }
                start()
                Log.d(tag, "Custom alert sound started successfully")
                return
            }
        } catch (e: Exception) {
            Log.e(tag, "Error creating MediaPlayer for custom sound", e)
        }
        
        // If custom sound failed to load, use system sound fallback
        Log.w(tag, "Custom alert sound not found, using system sound fallback")
        playSystemSoundFallback()
    }
    
    private fun playSystemSoundFallback() {
        try {
            // Use SoundPool to play a simple beep tone
            // This is more reliable than Ringtone on some devices
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val volume = audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION).toFloat()
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION).toFloat()
            val volumeRatio = if (maxVolume > 0) volume / maxVolume else 0.5f
            
            // Try to use system notification sound via SoundPool
            // If that fails, we'll generate a simple tone
            soundPool?.let { pool ->
                if (systemSoundId == 0) {
                    // Load system notification sound
                    val notificationUri = android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
                    try {
                        context.contentResolver.openAssetFileDescriptor(notificationUri, "r")?.use { afd ->
                            systemSoundId = pool.load(afd, 1)
                        }
                    } catch (e: Exception) {
                        Log.w(tag, "Could not load system notification sound", e)
                    }
                }
                
                if (systemSoundId > 0) {
                    pool.play(systemSoundId, volumeRatio, volumeRatio, 1, 0, 1f)
                    Log.d(tag, "System sound played via SoundPool")
                    return
                }
            }
            
            // Last resort: Use MediaPlayer with system notification URI
            try {
                val notificationUri = android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
                mediaPlayer = MediaPlayer.create(context, notificationUri)?.apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setOnCompletionListener {
                        it.release()
                        if (mediaPlayer === it) mediaPlayer = null
                    }
                    start()
                    Log.d(tag, "System notification sound played via MediaPlayer")
                }
            } catch (e: Exception) {
                Log.e(tag, "Failed to play system notification sound", e)
            }
        } catch (e: Exception) {
            Log.e(tag, "Error in system sound fallback", e)
        }
    }

    /**
     * Releases all resources. Call this when the fragment is destroyed.
     */
    fun release() {
        mediaPlayer?.release()
        mediaPlayer = null
        soundPool?.release()
        soundPool = null
        systemSoundId = 0
    }
}

