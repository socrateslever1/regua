package com.example

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "overlay_preferences")

class OverlayPreferences(private val context: Context) {

    companion object {
        val RULER_ENABLED = booleanPreferencesKey("ruler_enabled")
        val MODE = intPreferencesKey("mode") // 0 = Destaque, 1 = Janela de Foco
        val COLOR_NAME = stringPreferencesKey("color_name") // "green", "yellow", "blue", "pink", "purple", "grey"
        val TRANSPARENCY = floatPreferencesKey("transparency")
        val HEIGHT = intPreferencesKey("height") // in dp
        val DIM_INTENSITY = floatPreferencesKey("dim_intensity")
        val POSITION_Y = floatPreferencesKey("position_y")
        val HANDLE_POSITION = stringPreferencesKey("handle_position") // "left", "right"
        val CORNER_RADIUS = intPreferencesKey("corner_radius") // in dp
        val POSITION_LOCKED = booleanPreferencesKey("position_locked")
        val THEME = stringPreferencesKey("theme") // "light", "dark", "system"
        val BORDER_CONTRAST = booleanPreferencesKey("border_contrast")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    // Default values
    object Defaults {
        const val RULER_ENABLED = false
        const val MODE = 0
        const val COLOR_NAME = "yellow"
        const val TRANSPARENCY = 0.35f
        const val HEIGHT = 80
        const val DIM_INTENSITY = 0.5f
        const val POSITION_Y = -1f // centered
        const val HANDLE_POSITION = "right"
        const val CORNER_RADIUS = 8
        const val POSITION_LOCKED = false
        const val THEME = "system"
        const val BORDER_CONTRAST = true
        const val ONBOARDING_COMPLETED = false
    }

    // Flow for observing all preferences in a single configuration object
    val overlayConfigFlow: Flow<OverlayConfig> = context.dataStore.data.map { prefs ->
        OverlayConfig(
            rulerEnabled = prefs[RULER_ENABLED] ?: Defaults.RULER_ENABLED,
            mode = prefs[MODE] ?: Defaults.MODE,
            colorName = prefs[COLOR_NAME] ?: Defaults.COLOR_NAME,
            transparency = prefs[TRANSPARENCY] ?: Defaults.TRANSPARENCY,
            height = prefs[HEIGHT] ?: Defaults.HEIGHT,
            dimIntensity = prefs[DIM_INTENSITY] ?: Defaults.DIM_INTENSITY,
            positionY = prefs[POSITION_Y] ?: Defaults.POSITION_Y,
            handlePosition = prefs[HANDLE_POSITION] ?: Defaults.HANDLE_POSITION,
            cornerRadius = prefs[CORNER_RADIUS] ?: Defaults.CORNER_RADIUS,
            positionLocked = prefs[POSITION_LOCKED] ?: Defaults.POSITION_LOCKED,
            theme = prefs[THEME] ?: Defaults.THEME,
            borderContrast = prefs[BORDER_CONTRAST] ?: Defaults.BORDER_CONTRAST,
            onboardingCompleted = prefs[ONBOARDING_COMPLETED] ?: Defaults.ONBOARDING_COMPLETED
        )
    }

    suspend fun updateRulerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[RULER_ENABLED] = enabled }
    }

    suspend fun updateMode(mode: Int) {
        context.dataStore.edit { it[MODE] = mode }
    }

    suspend fun updateColorName(colorName: String) {
        context.dataStore.edit { it[COLOR_NAME] = colorName }
    }

    suspend fun updateTransparency(transparency: Float) {
        context.dataStore.edit { it[TRANSPARENCY] = transparency }
    }

    suspend fun updateHeight(height: Int) {
        context.dataStore.edit { it[HEIGHT] = height }
    }

    suspend fun updateDimIntensity(intensity: Float) {
        context.dataStore.edit { it[DIM_INTENSITY] = intensity }
    }

    suspend fun updatePositionY(positionY: Float) {
        context.dataStore.edit { it[POSITION_Y] = positionY }
    }

    suspend fun updateHandlePosition(position: String) {
        context.dataStore.edit { it[HANDLE_POSITION] = position }
    }

    suspend fun updateCornerRadius(radius: Int) {
        context.dataStore.edit { it[CORNER_RADIUS] = radius }
    }

    suspend fun updatePositionLocked(locked: Boolean) {
        context.dataStore.edit { it[POSITION_LOCKED] = locked }
    }

    suspend fun updateTheme(theme: String) {
        context.dataStore.edit { it[THEME] = theme }
    }

    suspend fun updateBorderContrast(show: Boolean) {
        context.dataStore.edit { it[BORDER_CONTRAST] = show }
    }

    suspend fun updateOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[ONBOARDING_COMPLETED] = completed }
    }

    suspend fun restoreDefaults() {
        context.dataStore.edit { prefs ->
            prefs[RULER_ENABLED] = Defaults.RULER_ENABLED
            prefs[MODE] = Defaults.MODE
            prefs[COLOR_NAME] = Defaults.COLOR_NAME
            prefs[TRANSPARENCY] = Defaults.TRANSPARENCY
            prefs[HEIGHT] = Defaults.HEIGHT
            prefs[DIM_INTENSITY] = Defaults.DIM_INTENSITY
            prefs[POSITION_Y] = Defaults.POSITION_Y
            prefs[HANDLE_POSITION] = Defaults.HANDLE_POSITION
            prefs[CORNER_RADIUS] = Defaults.CORNER_RADIUS
            prefs[POSITION_LOCKED] = Defaults.POSITION_LOCKED
            prefs[THEME] = Defaults.THEME
            prefs[BORDER_CONTRAST] = Defaults.BORDER_CONTRAST
            // Note: Onboarding is NOT reset here, so user doesn't have to re-onboard when resetting ruler styles
        }
    }
}

data class OverlayConfig(
    val rulerEnabled: Boolean,
    val mode: Int,
    val colorName: String,
    val transparency: Float,
    val height: Int,
    val dimIntensity: Float,
    val positionY: Float,
    val handlePosition: String,
    val cornerRadius: Int,
    val positionLocked: Boolean,
    val theme: String,
    val borderContrast: Boolean,
    val onboardingCompleted: Boolean
)
