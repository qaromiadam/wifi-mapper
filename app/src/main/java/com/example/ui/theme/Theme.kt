package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class WifiMapperColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val cardFill: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentStart: Color,
    val accentSecondary: Color,
    val accentEnd: Color,
    val patternTint: Color,
    val danger: Color,
    val dangerFill: Color,
    val animationsEnabled: Boolean
)

val LocalWifiColors = staticCompositionLocalOf {
    WifiMapperColors(
        isDark = true,
        background = OceanDarkBg,
        surface = OceanDarkSurface,
        cardFill = OceanDarkCardFill,
        cardBorder = OceanDarkBorder,
        textPrimary = OceanDarkTextPrimary,
        textSecondary = OceanDarkTextSecondary,
        accentStart = AccentBlue,
        accentSecondary = AccentAmber,
        accentEnd = CrimsonEnd,
        patternTint = Color.White.copy(alpha = 0.055f),
        danger = CrimsonEnd,
        dangerFill = CrimsonEnd.copy(alpha = 0.16f),
        animationsEnabled = true
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    accentKey: String = "Blue",
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale > 0f
        } catch (_: Exception) {
            true
        }
    }

    val accent = AccentOption.fromKey(accentKey)
    val duration = if (animationsEnabled) 260 else 0

    val bg by animateColorAsState(
        targetValue = if (darkTheme) OceanDarkBg else OceanLightBg,
        animationSpec = tween(duration), label = "bg"
    )
    val surface by animateColorAsState(
        targetValue = if (darkTheme) OceanDarkSurface else OceanLightSurface,
        animationSpec = tween(duration), label = "surface"
    )
    val cardFill by animateColorAsState(
        targetValue = if (darkTheme) OceanDarkCardFill else OceanLightCardFill,
        animationSpec = tween(duration), label = "cardFill"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (darkTheme) OceanDarkBorder else OceanLightBorder,
        animationSpec = tween(duration), label = "cardBorder"
    )
    val textPrimary by animateColorAsState(
        targetValue = if (darkTheme) OceanDarkTextPrimary else OceanLightTextPrimary,
        animationSpec = tween(duration), label = "textPrimary"
    )
    val textSecondary by animateColorAsState(
        targetValue = if (darkTheme) OceanDarkTextSecondary else OceanLightTextSecondary,
        animationSpec = tween(duration), label = "textSecondary"
    )
    val accentStart by animateColorAsState(
        targetValue = accent.primary,
        animationSpec = tween(duration), label = "accentStart"
    )
    val accentSecondary by animateColorAsState(
        targetValue = accent.secondary,
        animationSpec = tween(duration), label = "accentSecondary"
    )

    val wifiColors = WifiMapperColors(
        isDark = darkTheme,
        background = bg,
        surface = surface,
        cardFill = cardFill,
        cardBorder = cardBorder,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        accentStart = accentStart,
        accentSecondary = accentSecondary,
        accentEnd = CrimsonEnd,
        patternTint = if (darkTheme) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f),
        danger = CrimsonEnd,
        dangerFill = CrimsonEnd.copy(alpha = if (darkTheme) 0.18f else 0.12f),
        animationsEnabled = animationsEnabled
    )

    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = accentStart,
            secondary = accentSecondary,
            tertiary = CrimsonEnd,
            background = bg,
            surface = surface,
            onPrimary = Color.White,
            onSecondary = Color.Black,
            onBackground = textPrimary,
            onSurface = textPrimary,
            error = CrimsonEnd,
            errorContainer = Color(0xFF450A0A),
            onErrorContainer = Color(0xFFFCA5A5)
        )
    } else {
        lightColorScheme(
            primary = accentStart,
            secondary = accentSecondary,
            tertiary = CrimsonEnd,
            background = bg,
            surface = surface,
            onPrimary = Color.White,
            onSecondary = Color.Black,
            onBackground = textPrimary,
            onSurface = textPrimary,
            error = CrimsonEnd,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF991B1B)
        )
    }

    val strings = remember(context, languageCode) {
        AppStrings.fromResources(context, languageCode)
    }

    CompositionLocalProvider(
        LocalWifiColors provides wifiColors,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = Typography,
            content = content
        )
    }
}
