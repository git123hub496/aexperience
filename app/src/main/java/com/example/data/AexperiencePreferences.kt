package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.system.DeviceButtonLocator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aexperienceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aexperience_settings",
)

data class AexperienceConfig(
    val notchOffsetXDp: Float = 0f,
    val notchOffsetYDp: Float = 0f,
    val notchExtraWidthDp: Float = 0f,
    val volumeBezelRightSide: Boolean = DeviceButtonLocator.detectProfile().volumeRightSide,
    val volumeBezelVerticalFraction: Float = DeviceButtonLocator.detectProfile().volumeVerticalFraction,
    val powerBezelRightSide: Boolean = DeviceButtonLocator.detectProfile().powerRightSide,
    val powerBezelVerticalFraction: Float = DeviceButtonLocator.detectProfile().powerVerticalFraction,
    val bezelStretchIntensity: Float = 1.15f,
    val weatherPinned: Boolean = true,
    val blurNotch: Boolean = false,
    val hideNotchOnInnerScreen: Boolean = false,
    val detectedDeviceLabel: String = DeviceButtonLocator.detectProfile().deviceLabel,
)

class AexperiencePreferencesRepository(private val context: Context) {

    private val profile = DeviceButtonLocator.detectProfile()

    private object Keys {
        val NOTCH_OFFSET_X = floatPreferencesKey("notch_offset_x")
        val NOTCH_OFFSET_Y = floatPreferencesKey("notch_offset_y")
        val NOTCH_EXTRA_WIDTH = floatPreferencesKey("notch_extra_width")
        val VOLUME_BEZEL_RIGHT_SIDE = booleanPreferencesKey("volume_bezel_right_side")
        val VOLUME_BEZEL_VERTICAL_FRACTION = floatPreferencesKey("volume_bezel_vertical_fraction")
        val POWER_BEZEL_RIGHT_SIDE = booleanPreferencesKey("power_bezel_right_side")
        val POWER_BEZEL_VERTICAL_FRACTION = floatPreferencesKey("power_bezel_vertical_fraction")
        val BEZEL_STRETCH_INTENSITY = floatPreferencesKey("bezel_stretch_intensity")
        val WEATHER_PINNED = booleanPreferencesKey("weather_pinned")
        val BLUR_NOTCH = booleanPreferencesKey("blur_notch")
        val HIDE_NOTCH_INNER_SCREEN = booleanPreferencesKey("hide_notch_inner_screen")
    }

    val configFlow: Flow<AexperienceConfig> = context.aexperienceDataStore.data.map { prefs ->
        AexperienceConfig(
            notchOffsetXDp = prefs[Keys.NOTCH_OFFSET_X] ?: 0f,
            notchOffsetYDp = prefs[Keys.NOTCH_OFFSET_Y] ?: 0f,
            notchExtraWidthDp = prefs[Keys.NOTCH_EXTRA_WIDTH] ?: 0f,
            volumeBezelRightSide = prefs[Keys.VOLUME_BEZEL_RIGHT_SIDE] ?: profile.volumeRightSide,
            volumeBezelVerticalFraction = prefs[Keys.VOLUME_BEZEL_VERTICAL_FRACTION]
                ?: profile.volumeVerticalFraction,
            powerBezelRightSide = prefs[Keys.POWER_BEZEL_RIGHT_SIDE] ?: profile.powerRightSide,
            powerBezelVerticalFraction = prefs[Keys.POWER_BEZEL_VERTICAL_FRACTION]
                ?: profile.powerVerticalFraction,
            bezelStretchIntensity = prefs[Keys.BEZEL_STRETCH_INTENSITY] ?: 1.15f,
            weatherPinned = prefs[Keys.WEATHER_PINNED] ?: true,
            blurNotch = prefs[Keys.BLUR_NOTCH] ?: false,
            hideNotchOnInnerScreen = prefs[Keys.HIDE_NOTCH_INNER_SCREEN] ?: false,
            detectedDeviceLabel = profile.deviceLabel,
        )
    }

    suspend fun updateNotchOffsetX(value: Float) {
        context.aexperienceDataStore.edit { it[Keys.NOTCH_OFFSET_X] = value.coerceIn(-48f, 48f) }
    }

    suspend fun updateNotchOffsetY(value: Float) {
        context.aexperienceDataStore.edit { it[Keys.NOTCH_OFFSET_Y] = value.coerceIn(-12f, 24f) }
    }

    suspend fun updateNotchExtraWidth(value: Float) {
        context.aexperienceDataStore.edit { it[Keys.NOTCH_EXTRA_WIDTH] = value.coerceIn(-16f, 60f) }
    }

    suspend fun updateVolumeBezelSide(rightSide: Boolean) {
        context.aexperienceDataStore.edit { it[Keys.VOLUME_BEZEL_RIGHT_SIDE] = rightSide }
    }

    suspend fun updateVolumeBezelVerticalFraction(fraction: Float) {
        context.aexperienceDataStore.edit {
            it[Keys.VOLUME_BEZEL_VERTICAL_FRACTION] = fraction.coerceIn(0.14f, 0.84f)
        }
    }

    suspend fun updatePowerBezelSide(rightSide: Boolean) {
        context.aexperienceDataStore.edit { it[Keys.POWER_BEZEL_RIGHT_SIDE] = rightSide }
    }

    suspend fun updatePowerBezelVerticalFraction(fraction: Float) {
        context.aexperienceDataStore.edit {
            it[Keys.POWER_BEZEL_VERTICAL_FRACTION] = fraction.coerceIn(0.14f, 0.84f)
        }
    }

    suspend fun applyDetectedDeviceProfile() {
        val detected = DeviceButtonLocator.detectProfile()
        context.aexperienceDataStore.edit {
            it[Keys.VOLUME_BEZEL_RIGHT_SIDE] = detected.volumeRightSide
            it[Keys.VOLUME_BEZEL_VERTICAL_FRACTION] = detected.volumeVerticalFraction
            it[Keys.POWER_BEZEL_RIGHT_SIDE] = detected.powerRightSide
            it[Keys.POWER_BEZEL_VERTICAL_FRACTION] = detected.powerVerticalFraction
        }
    }

    suspend fun updateBezelStretchIntensity(intensity: Float) {
        context.aexperienceDataStore.edit {
            it[Keys.BEZEL_STRETCH_INTENSITY] = intensity.coerceIn(0.6f, 1.6f)
        }
    }

    suspend fun updateBlurNotch(blur: Boolean) {
        context.aexperienceDataStore.edit { it[Keys.BLUR_NOTCH] = blur }
    }

    suspend fun updateWeatherPinned(pinned: Boolean) {
        context.aexperienceDataStore.edit { it[Keys.WEATHER_PINNED] = pinned }
    }

    suspend fun updateHideNotchOnInnerScreen(hide: Boolean) {
        context.aexperienceDataStore.edit { it[Keys.HIDE_NOTCH_INNER_SCREEN] = hide }
    }

    suspend fun resetDefaults() {
        context.aexperienceDataStore.edit { it.clear() }
    }
}
