package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.Screen
import com.example.ui.WifiViewModel
import com.example.ui.components.CustomToggleSwitch
import com.example.ui.components.CustomValueSlider
import com.example.ui.components.FrostedCard
import com.example.ui.components.FrostedIconButton
import com.example.ui.components.GradientActionButton
import com.example.ui.components.IconChevronLeft
import com.example.ui.components.IconPlay
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun SettingsScreen(viewModel: WifiViewModel) {
    BackHandler { viewModel.navigateTo(Screen.Home) }

    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()

    val animMs = if (colors.animationsEnabled) 220 else 0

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
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FrostedIconButton(
                    onClick = { viewModel.navigateTo(Screen.Home) },
                    testTag = "settings_back_button"
                ) {
                    IconChevronLeft(size = 22.dp, tint = colors.textPrimary)
                }
                Text(
                    text = strings.settings,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
            }

            // 1. Appearance Theme (Dark / Light) — persisted in DataStore
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.appearanceTheme,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        CustomToggleSwitch(
                            checked = settings.darkTheme,
                            onCheckedChange = { viewModel.setTheme(it) },
                            testTag = "theme_toggle_switch"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CustomSegmentOption(
                            label = strings.darkMode,
                            selected = settings.darkTheme,
                            onClick = { viewModel.setTheme(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_dark_option"),
                            animMs = animMs
                        )
                        CustomSegmentOption(
                            label = strings.lightMode,
                            selected = !settings.darkTheme,
                            onClick = { viewModel.setTheme(false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_light_option"),
                            animMs = animMs
                        )
                    }
                }
            }

            // 2. Language (English / French) — persisted in DataStore & updates live via strings.xml / values-fr
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.language,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CustomSegmentOption(
                            label = "English",
                            selected = settings.language == "en",
                            onClick = { viewModel.setLanguage("en") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lang_en_option"),
                            animMs = animMs
                        )
                        CustomSegmentOption(
                            label = "Français",
                            selected = settings.language == "fr",
                            onClick = { viewModel.setLanguage("fr") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lang_fr_option"),
                            animMs = animMs
                        )
                    }
                }
            }

            // 3. Accent Color (Ocean Blue, Orange, Green, Violet -> #E11D48 gradient)
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.accentColor,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )

                    val accentChoices = listOf(
                        AccentOption.BLUE to strings.accentBlue,
                        AccentOption.ORANGE to strings.accentOrange,
                        AccentOption.GREEN to strings.accentGreen,
                        AccentOption.VIOLET to strings.accentViolet
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        accentChoices.forEach { (option, label) ->
                            val isSelected = settings.accentColor.equals(option.key, ignoreCase = true)
                            val shape = RoundedCornerShape(14.dp)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 60.dp)
                                    .clip(shape)
                                    .clickable { viewModel.setAccentColor(option.key) }
                                    .testTag("accent_${option.key.lowercase()}"),
                                shape = shape,
                                color = if (isSelected) option.primary.copy(alpha = 0.18f) else colors.background.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) option.primary else colors.cardBorder
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.horizontalGradient(listOf(option.primary, CrimsonEnd))
                                            )
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) option.primary else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. User Height & Step Length Calibration (0.415 × height) with custom Compose slider
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.heightCalibration,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${strings.stepLengthFormula} ${String.format(Locale.US, "%.2f m", settings.userHeightMeters * 0.415f)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%.2f m", settings.userHeightMeters),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = colors.accentSecondary
                        )
                    }

                    CustomValueSlider(
                        value = settings.userHeightMeters,
                        valueRange = 1.40f..2.10f,
                        onValueChange = { viewModel.setUserHeight(it) },
                        testTag = "height_slider"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1.60f, 1.70f, 1.75f, 1.80f, 1.90f).forEach { h ->
                            val selected = kotlin.math.abs(settings.userHeightMeters - h) < 0.015f
                            val shape = RoundedCornerShape(12.dp)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(shape)
                                    .clickable { viewModel.setUserHeight(h) }
                                    .testTag("height_${(h * 100).toInt()}"),
                                shape = shape,
                                color = if (selected) colors.accentSecondary else colors.background.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, if (selected) colors.accentSecondary else colors.cardBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = String.format(Locale.US, "%.2f", h),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (selected) Color(0xFF0F172A) else colors.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. About App Info + Preview Welcome Screen (always available in Settings)
            FrostedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.aboutAppTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = strings.aboutAppHomeSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AboutInfoRow(label = strings.aboutAppVersionLabel, value = "1.0")
                        AboutInfoRow(label = strings.aboutAppIdLabel, value = "com.Wifi.Mapper")
                        AboutInfoRow(label = strings.aboutAppModeLabel, value = strings.aboutAppModeValue)
                    }

                    Text(
                        text = strings.offlineNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalStrongest
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = strings.previewWelcomeHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )

                    GradientActionButton(
                        text = strings.previewWelcomeButton,
                        onClick = { viewModel.openWelcomePreview() },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "preview_welcome_button",
                        icon = { IconPlay(size = 18.dp, tint = Color.White) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    val colors = LocalWifiColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = colors.textPrimary
        )
    }
}

@Composable
private fun CustomSegmentOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    animMs: Int
) {
    val colors = LocalWifiColors.current
    val shape = RoundedCornerShape(14.dp)
    val bg by animateColorAsState(
        targetValue = if (selected) colors.accentStart else colors.background.copy(alpha = 0.65f),
        animationSpec = tween(animMs),
        label = "segBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) colors.accentStart else colors.cardBorder,
        animationSpec = tween(animMs),
        label = "segBorder"
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else colors.textPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}
