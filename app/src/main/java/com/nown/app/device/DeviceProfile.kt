package com.nown.app.device

import android.os.Build
import com.nown.app.diagnostics.DeviceDiagnostics

enum class ReliabilityProfile(val usagePollIntervalMs: Long, val accessibilityPollIntervalMs: Long) {
    STANDARD(
        usagePollIntervalMs = 240L,
        accessibilityPollIntervalMs = 180L,
    ),
    HYPER_OS(
        usagePollIntervalMs = 110L,
        accessibilityPollIntervalMs = 100L,
    ),
}

data class DeviceProfile(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val reliabilityProfile: ReliabilityProfile,
) {
    val displayName: String
        get() = listOf(brand, model)
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .joinToString(" ")
            .ifBlank { model.ifBlank { manufacturer.ifBlank { "Android" } } }

    val isXiaomiFamily: Boolean
        get() = reliabilityProfile == ReliabilityProfile.HYPER_OS

    companion object {
        fun current(): DeviceProfile {
            val manufacturer = Build.MANUFACTURER.orEmpty()
            val brand = Build.BRAND.orEmpty()
            val model = Build.MODEL.orEmpty()
            val identity = "$manufacturer $brand".lowercase()
            val isXiaomiFamily = listOf("xiaomi", "redmi", "poco").any(identity::contains)
            val profile = if (isXiaomiFamily) ReliabilityProfile.HYPER_OS else ReliabilityProfile.STANDARD

            return DeviceProfile(
                manufacturer = manufacturer,
                brand = brand,
                model = model,
                reliabilityProfile = profile,
            ).also {
                DeviceDiagnostics.event(
                    "device.profile",
                    "$manufacturer $brand $model profile=$profile sdk=${Build.VERSION.SDK_INT}",
                )
            }
        }
    }
}
