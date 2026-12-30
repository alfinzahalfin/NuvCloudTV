package com.nuvio.tv.core.runtime

import android.content.Context

object TvPerformance {
    const val KEY = "performanceMode"

    enum class Mode(val label: String) {
        AUTO("Auto"), ULTRA_LITE("Ultra Lite"), BALANCED("Balanced"), QUALITY("Quality");

        companion object {
            fun from(value: String?): Mode = entries.firstOrNull { it.name == value } ?: AUTO
        }
    }

    data class Limits(val maxSources: Int, val parallelism: Int, val autoRotate: Boolean)

    fun current(context: Context): Limits {
        val prefs = context.getSharedPreferences("tv_options", Context.MODE_PRIVATE)
        return resolve(Mode.from(prefs.getString(KEY, null)), DeviceMemoryProfile.isLowRam)
    }

    // Auto keeps the original CloudMix limits. Manual modes can only reduce the hardware budget.
    fun resolve(mode: Mode, lowRam: Boolean): Limits {
        val hardware = if (lowRam) Limits(3, 1, true) else Limits(8, 3, true)
        return when (mode) {
            Mode.AUTO, Mode.QUALITY -> hardware
            Mode.ULTRA_LITE -> Limits(2, 1, false)
            Mode.BALANCED -> Limits(minOf(5, hardware.maxSources), minOf(2, hardware.parallelism), true)
        }
    }
}
