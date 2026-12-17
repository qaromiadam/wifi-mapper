package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark theme (Deep Charcoal Slate with Ocean accents)
val OceanDarkBg = Color(0xFF0B141A)
val OceanDarkSurface = Color(0xFF0E1628)
val OceanDarkCardFill = Color(0xCC0F172A) // Frosted translucent panel
val OceanDarkBorder = Color(0xFF1E293B)
val OceanDarkTextPrimary = Color(0xFFF8FAFC)
val OceanDarkTextSecondary = Color(0xFF94A3B8)

// Light theme (Warm Parchment with Frost panels)
val OceanLightBg = Color(0xFFEFEAE2)
val OceanLightSurface = Color(0xFFFFFFFF)
val OceanLightCardFill = Color(0xEBFFFFFF) // Frosted translucent panel
val OceanLightBorder = Color(0xFFE2E8F0)
val OceanLightTextPrimary = Color(0xFF0F172A)
val OceanLightTextSecondary = Color(0xFF475569)

// Accent options (buttons use gradient from accent to CrimsonEnd #E11D48)
val AccentBlue = Color(0xFF3A86FF)
val AccentAmber = Color(0xFFFFB703)
val AccentOrange = Color(0xFFF97316)
val AccentGreen = Color(0xFF10B981)
val AccentViolet = Color(0xFF8B5CF6)
val CrimsonEnd = Color(0xFFE11D48)

// Signal Strength 5-Stop Continuous Gradient (Green -> Lime Green -> Orange -> Red -> Dark Red)
val SignalStrongest = Color(0xFF10B981) // 1.00 (-50 dBm or better) Emerald Green
val SignalStrong = Color(0xFF84CC16)    // 0.75 (-60 dBm) Light / Lime Green
val SignalMedium = Color(0xFFF59E0B)    // 0.50 (-70 dBm) Amber / Orange
val SignalWeak = Color(0xFFDC2626)      // 0.25 (-80 dBm) Red
val SignalWeakest = Color(0xFF991B1B)   // 0.00 (-90 dBm or worse) Dark Red

enum class AccentOption(val key: String, val primary: Color, val secondary: Color) {
    BLUE("Blue", AccentBlue, AccentAmber),
    ORANGE("Orange", AccentOrange, AccentAmber),
    GREEN("Green", AccentGreen, AccentBlue),
    VIOLET("Violet", AccentViolet, AccentAmber);

    companion object {
        fun fromKey(key: String): AccentOption =
            entries.find { it.key.equals(key, ignoreCase = true) } ?: BLUE
    }
}
