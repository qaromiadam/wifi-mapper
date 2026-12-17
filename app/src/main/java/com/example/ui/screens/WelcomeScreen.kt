package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.Screen
import com.example.ui.WifiViewModel
import com.example.ui.components.*
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalWifiColors
import com.example.ui.theme.SignalStrongest

@Composable
fun WelcomeScreen(
    viewModel: WifiViewModel,
    isPreview: Boolean
) {
    BackHandler(enabled = isPreview) {
        viewModel.navigateTo(Screen.Settings)
    }

    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()

    val animMs = if (colors.animationsEnabled) 320 else 0
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Back button (when previewing from Settings) + live English / Français switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPreview) {
                    FrostedIconButton(
                        onClick = { viewModel.navigateTo(Screen.Settings) },
                        testTag = "welcome_back_button"
                    ) {
                        IconChevronLeft(size = 22.dp, tint = colors.textPrimary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }

                // Live English / Français selector pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardFill)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WelcomeLanguageChip(
                        label = "EN",
                        selected = settings.language == "en",
                        onClick = { viewModel.setLanguage("en") },
                        animMs = animMs,
                        testTag = "welcome_lang_en"
                    )
                    WelcomeLanguageChip(
                        label = "FR",
                        selected = settings.language == "fr",
                        onClick = { viewModel.setLanguage("fr") },
                        animMs = animMs,
                        testTag = "welcome_lang_fr"
                    )
                }
            }

            // Hero Badge & Title
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(animMs)) + slideInVertically(tween(animMs)) { -24 }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(listOf(colors.accentStart, colors.accentEnd))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        IconWifi(size = 38.dp, tint = Color.White)
                    }

                    Text(
                        text = strings.welcomeTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = strings.welcomeSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            // 3 Animated Feature Highlights
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(animMs, delayMillis = if (colors.animationsEnabled) 80 else 0)) +
                    slideInVertically(tween(animMs)) { 24 }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WelcomeFeatureCard(
                        title = strings.welcomeFeat1Title,
                        description = strings.welcomeFeat1Desc,
                        accent = colors.accentStart,
                        icon = { IconBox3d(size = 24.dp, tint = colors.accentStart) }
                    )
                    WelcomeFeatureCard(
                        title = strings.welcomeFeat2Title,
                        description = strings.welcomeFeat2Desc,
                        accent = SignalStrongest,
                        icon = { IconWifi(size = 24.dp, tint = SignalStrongest) }
                    )
                    WelcomeFeatureCard(
                        title = strings.welcomeFeat3Title,
                        description = strings.welcomeFeat3Desc,
                        accent = colors.accentSecondary,
                        icon = { IconPdfDocument(size = 24.dp, tint = colors.accentSecondary) }
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = false))

            // Primary Action CTA
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(animMs, delayMillis = if (colors.animationsEnabled) 140 else 0)) +
                    slideInVertically(tween(animMs)) { 30 }
            ) {
                GradientActionButton(
                    text = if (isPreview) strings.welcomeBackToSettings else strings.welcomeGetStarted,
                    onClick = {
                        if (isPreview) {
                            viewModel.navigateTo(Screen.Settings)
                        } else {
                            viewModel.completeWelcome()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "welcome_continue_button",
                    icon = {
                        if (isPreview) {
                            IconChevronLeft(size = 20.dp, tint = Color.White)
                        } else {
                            IconPlay(size = 20.dp, tint = Color.White)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun WelcomeLanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    animMs: Int,
    testTag: String
) {
    val colors = LocalWifiColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) colors.accentStart else Color.Transparent,
        animationSpec = tween(animMs),
        label = "welcomeLangBg"
    )
    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else colors.textSecondary
        )
    }
}

@Composable
private fun WelcomeFeatureCard(
    title: String,
    description: String,
    accent: Color,
    icon: @Composable () -> Unit
) {
    val colors = LocalWifiColors.current
    FrostedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}
