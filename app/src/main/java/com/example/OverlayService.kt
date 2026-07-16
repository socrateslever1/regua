package com.example

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class OverlayService : Service() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job)

    private lateinit var prefs: OverlayPreferences
    private lateinit var overlayManager: OverlayManager
    private var isHidden = false
    private var isLocked = false
    private var lastConfig: OverlayConfig? = null

    override fun onCreate() {
        super.onCreate()
        Log.d("OverlayService", "onCreate")
        prefs = OverlayPreferences(this)
        overlayManager = OverlayManager(this, scope,
            onPositionChanged = { newY ->
                scope.launch {
                    prefs.updatePositionY(newY)
                }
            },
            onQuickSettingsAction = { action ->
                handleQuickAction(action)
            }
        )

        NotificationHelper.createNotificationChannel(this)

        // Start foreground immediately with default or empty state
        val notification = NotificationHelper.buildNotification(this, isHidden, isLocked, lastConfig?.mode ?: 0)
        startForeground(NotificationHelper.NOTIFICATION_ID, notification)

        // Observe preferences
        scope.launch {
            prefs.overlayConfigFlow.collect { config ->
                val prevLocked = isLocked
                val prevMode = lastConfig?.mode
                lastConfig = config
                isLocked = config.positionLocked
                
                if (config.rulerEnabled) {
                    overlayManager.updateConfig(config, isHidden)
                    // Only update the notification when states that actually affect its display change
                    if (prevLocked != isLocked || prevMode != config.mode) {
                        updateNotification()
                    }
                } else {
                    stopSelf()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        Log.d("OverlayService", "onStartCommand action: $action")
        if (action != null) {
            handleNotificationAction(action)
        }
        return START_STICKY
    }

    private fun handleNotificationAction(action: String) {
        when (action) {
            NotificationHelper.ACTION_TOGGLE_VISIBILITY -> {
                isHidden = !isHidden
                lastConfig?.let { overlayManager.updateConfig(it, isHidden) }
                updateNotification()
            }
            NotificationHelper.ACTION_TOGGLE_LOCK -> {
                scope.launch {
                    val currentLocked = lastConfig?.positionLocked ?: false
                    prefs.updatePositionLocked(!currentLocked)
                    triggerVibration()
                }
            }
            NotificationHelper.ACTION_TOGGLE_MODE -> {
                scope.launch {
                    val currentMode = lastConfig?.mode ?: 0
                    val nextMode = (currentMode + 1) % 3
                    prefs.updateMode(nextMode)
                }
            }
            NotificationHelper.ACTION_STOP -> {
                scope.launch {
                    prefs.updateRulerEnabled(false)
                }
                stopSelf()
            }
        }
    }

    private fun handleQuickAction(action: String) {
        when (action) {
            "height_up" -> {
                scope.launch {
                    val currentHeight = lastConfig?.height ?: 80
                    prefs.updateHeight((currentHeight + 12).coerceAtMost(180))
                }
            }
            "height_down" -> {
                scope.launch {
                    val currentHeight = lastConfig?.height ?: 80
                    prefs.updateHeight((currentHeight - 12).coerceAtLeast(32))
                }
            }
            "opacity_up" -> {
                scope.launch {
                    val currentOpacity = lastConfig?.transparency ?: 0.35f
                    prefs.updateTransparency((currentOpacity + 0.1f).coerceAtMost(0.7f))
                }
            }
            "opacity_down" -> {
                scope.launch {
                    val currentOpacity = lastConfig?.transparency ?: 0.35f
                    prefs.updateTransparency((currentOpacity - 0.1f).coerceAtLeast(0.1f))
                }
            }
            "toggle_mode" -> {
                scope.launch {
                    val currentMode = lastConfig?.mode ?: 0
                    val nextMode = (currentMode + 1) % 3
                    prefs.updateMode(nextMode)
                }
            }
            "toggle_lock" -> {
                scope.launch {
                    val currentLocked = lastConfig?.positionLocked ?: false
                    prefs.updatePositionLocked(!currentLocked)
                    triggerVibration()
                }
            }
            "hide" -> {
                isHidden = true
                lastConfig?.let { overlayManager.updateConfig(it, isHidden) }
                updateNotification()
            }
            "stop" -> {
                scope.launch {
                    prefs.updateRulerEnabled(false)
                }
                stopSelf()
            }
        }
    }

    private fun updateNotification() {
        val notification = NotificationHelper.buildNotification(this, isHidden, isLocked, lastConfig?.mode ?: 0)
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.notify(NotificationHelper.NOTIFICATION_ID, notification)
    }

    private fun triggerVibration() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(60)
            }
        } catch (e: Exception) {
            Log.e("OverlayService", "Vibration failed", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d("OverlayService", "onDestroy")
        overlayManager.destroy()
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
