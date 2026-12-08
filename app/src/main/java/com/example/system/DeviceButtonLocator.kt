package com.example.system

import android.os.Build

data class DeviceHardwareButtonProfile(
    val deviceLabel: String,
    val volumeRightSide: Boolean,
    val volumeVerticalFraction: Float,
    val powerRightSide: Boolean,
    val powerVerticalFraction: Float,
)

object DeviceButtonLocator {

    fun detectProfile(): DeviceHardwareButtonProfile {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val brand = Build.BRAND.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val fingerprint = "$manufacturer $brand $model".lowercase()
        val displayLabel = listOf(manufacturer, model)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Android Device" }

        return when {
            "nothing" in fingerprint -> DeviceHardwareButtonProfile(
                deviceLabel = displayLabel,
                volumeRightSide = false,
                volumeVerticalFraction = 0.42f,
                powerRightSide = true,
                powerVerticalFraction = 0.42f,
            )
            "oneplus" in fingerprint -> DeviceHardwareButtonProfile(
                deviceLabel = displayLabel,
                volumeRightSide = false,
                volumeVerticalFraction = 0.41f,
                powerRightSide = true,
                powerVerticalFraction = 0.43f,
            )
            "pixel" in fingerprint || "google" in fingerprint -> DeviceHardwareButtonProfile(
                deviceLabel = displayLabel,
                volumeRightSide = true,
                volumeVerticalFraction = 0.48f,
                powerRightSide = true,
                powerVerticalFraction = 0.34f,
            )
            "samsung" in fingerprint -> DeviceHardwareButtonProfile(
                deviceLabel = displayLabel,
                volumeRightSide = true,
                volumeVerticalFraction = 0.38f,
                powerRightSide = true,
                powerVerticalFraction = 0.52f,
            )
            "xiaomi" in fingerprint || "redmi" in fingerprint || "poco" in fingerprint ->
                DeviceHardwareButtonProfile(
                    deviceLabel = displayLabel,
                    volumeRightSide = true,
                    volumeVerticalFraction = 0.39f,
                    powerRightSide = true,
                    powerVerticalFraction = 0.51f,
                )
            "sony" in fingerprint -> DeviceHardwareButtonProfile(
                deviceLabel = displayLabel,
                volumeRightSide = true,
                volumeVerticalFraction = 0.56f,
                powerRightSide = true,
                powerVerticalFraction = 0.45f,
            )
            "motorola" in fingerprint || "moto" in fingerprint -> DeviceHardwareButtonProfile(
                deviceLabel = displayLabel,
                volumeRightSide = true,
                volumeVerticalFraction = 0.42f,
                powerRightSide = true,
                powerVerticalFraction = 0.54f,
            )
            else -> DeviceHardwareButtonProfile(
                deviceLabel = displayLabel,
                volumeRightSide = true,
                volumeVerticalFraction = 0.46f,
                powerRightSide = true,
                powerVerticalFraction = 0.32f,
            )
        }
    }
}
