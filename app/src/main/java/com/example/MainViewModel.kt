package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = OverlayPreferences(application)

    // Expose overlay config
    val overlayConfig: StateFlow<OverlayConfig> = prefs.overlayConfigFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OverlayConfig(
            rulerEnabled = OverlayPreferences.Defaults.RULER_ENABLED,
            mode = OverlayPreferences.Defaults.MODE,
            colorName = OverlayPreferences.Defaults.COLOR_NAME,
            transparency = OverlayPreferences.Defaults.TRANSPARENCY,
            height = OverlayPreferences.Defaults.HEIGHT,
            dimIntensity = OverlayPreferences.Defaults.DIM_INTENSITY,
            positionY = OverlayPreferences.Defaults.POSITION_Y,
            handlePosition = OverlayPreferences.Defaults.HANDLE_POSITION,
            cornerRadius = OverlayPreferences.Defaults.CORNER_RADIUS,
            positionLocked = OverlayPreferences.Defaults.POSITION_LOCKED,
            theme = OverlayPreferences.Defaults.THEME,
            borderContrast = OverlayPreferences.Defaults.BORDER_CONTRAST,
            onboardingCompleted = OverlayPreferences.Defaults.ONBOARDING_COMPLETED
        )
    )

    private val _isOverlayPermissionGranted = MutableStateFlow(false)
    val isOverlayPermissionGranted: StateFlow<Boolean> = _isOverlayPermissionGranted.asStateFlow()

    private val _isNotificationPermissionGranted = MutableStateFlow(false)
    val isNotificationPermissionGranted: StateFlow<Boolean> = _isNotificationPermissionGranted.asStateFlow()

    init {
        checkPermissions()
    }

    fun checkPermissions() {
        val context = getApplication<Application>()
        _isOverlayPermissionGranted.value = Settings.canDrawOverlays(context)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotificationPermission = context.checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            _isNotificationPermissionGranted.value = hasNotificationPermission
        } else {
            _isNotificationPermissionGranted.value = true
        }
    }

    fun toggleRuler(context: Context) {
        viewModelScope.launch {
            val currentlyEnabled = overlayConfig.value.rulerEnabled
            val newEnabled = !currentlyEnabled
            
            if (newEnabled) {
                // Ensure permissions before allowing start
                if (Settings.canDrawOverlays(context)) {
                    prefs.updateRulerEnabled(true)
                    startOverlayService(context)
                }
            } else {
                prefs.updateRulerEnabled(false)
                stopOverlayService(context)
            }
        }
    }

    private fun startOverlayService(context: Context) {
        val intent = Intent(context, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    private fun stopOverlayService(context: Context) {
        val intent = Intent(context, OverlayService::class.java)
        context.stopService(intent)
    }

    fun updateMode(mode: Int) {
        viewModelScope.launch { prefs.updateMode(mode) }
    }

    fun updateColorName(colorName: String) {
        viewModelScope.launch { prefs.updateColorName(colorName) }
    }

    fun updateTransparency(transparency: Float) {
        viewModelScope.launch { prefs.updateTransparency(transparency) }
    }

    fun updateHeight(height: Int) {
        viewModelScope.launch { prefs.updateHeight(height) }
    }

    fun updateDimIntensity(intensity: Float) {
        viewModelScope.launch { prefs.updateDimIntensity(intensity) }
    }

    fun updateHandlePosition(position: String) {
        viewModelScope.launch { prefs.updateHandlePosition(position) }
    }

    fun updateCornerRadius(radius: Int) {
        viewModelScope.launch { prefs.updateCornerRadius(radius) }
    }

    fun updateBorderContrast(show: Boolean) {
        viewModelScope.launch { prefs.updateBorderContrast(show) }
    }

    fun updateTheme(theme: String) {
        viewModelScope.launch { prefs.updateTheme(theme) }
    }

    fun updateOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch { prefs.updateOnboardingCompleted(completed) }
    }

    fun restoreDefaults() {
        viewModelScope.launch { prefs.restoreDefaults() }
    }
}
