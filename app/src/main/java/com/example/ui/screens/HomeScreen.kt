package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.HeightMapBuilder
import com.example.ui.Screen
import com.example.ui.WifiViewModel
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    viewModel: WifiViewModel,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit
) {
    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current

    val currentRssi by viewModel.mappingEngine.currentRssi.collectAsStateWithLifecycle()
    val currentSsid by viewModel.mappingEngine.currentSsid.collectAsStateWithLifecycle()
    val isWifiConnected by viewModel.mappingEngine.isWifiConnected.collectAsStateWithLifecycle()
    val isLocationEnabled by viewModel.mappingEngine.isLocationEnabled.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()

    val animMs = if (colors.animationsEnabled) 320 else 0
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val score = if (isWifiConnected) HeightMapBuilder.normalizeRssi(currentRssi) else 0f
    val animatedScore by animateFloatAsState(
        targetValue = score,
        animationSpec = tween(if (colors.animationsEnabled) 450 else 0),
        label = "homeScore"
    )
    val signalColor by animateColorAsState(
        targetValue = if (isWifiConnected) HeightMapBuilder.scoreToComposeColor(score) else colors.danger,
        animationSpec = tween(if (colors.animationsEnabled) 350 else 0),
        label = "signalColor"
    )

    val signalQualityLabel = when {
        !isWifiConnected -> strings.notConnected
        score >= 0.75f -> strings.signalExcellent
        score >= 0.50f -> strings.signalGood
        score >= 0.25f -> strings.signalFair
        else -> strings.signalWeak
    }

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
            // Top Brand Header
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(animMs)) + slideInVertically(tween(animMs)) { -24 }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(listOf(colors.accentStart, colors.accentEnd))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            IconBox3d(size = 24.dp, tint = Color.White)
                        }
                        Column {
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = strings.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Large Live RSSI Hero Card (updating once per second)
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(animMs, delayMillis = if (colors.animationsEnabled) 60 else 0))
            ) {
                FrostedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(signalColor)
                            )
                            Text(
                                text = strings.connectedNetwork,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconWifi(size = 20.dp, tint = signalColor)
                            Text(
                                text = if (isWifiConnected && currentSsid.isNotBlank()) currentSsid else strings.notConnected,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (isWifiConnected) "$currentRssi" else "--",
                                style = MaterialTheme.typography.displayLarge,
                                color = signalColor
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "dBm",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Quality chip
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(signalColor.copy(alpha = 0.16f))
                                .border(1.dp, signalColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = signalQualityLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = signalColor
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // 5-stop continuous gradient signal meter with smoothly gliding indicator dot
                        AnimatedSignalGradientBar(
                            score = score,
                            weakLabel = strings.weakestLabel,
                            strongLabel = strings.strongestLabel
                        )
                    }
                }
            }

            // Runtime Permission / Location / Wi-Fi warnings with clear explanation per permission
            if (!hasPermissions || !isLocationEnabled || !isWifiConnected) {
                FrostedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!hasPermissions) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconWarning(size = 20.dp, tint = AccentAmber)
                                Text(
                                    text = strings.permissionsNeededTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                            }
                            Text(text = strings.permFineLocation, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Text(text = strings.permWifiState, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Text(text = strings.permNetworkState, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Text(text = strings.permActivity, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            GradientActionButton(
                                text = strings.grantPermissions,
                                onClick = onRequestPermissions,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "grant_permissions_button"
                            )
                        }
                        if (!isLocationEnabled) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IconWarning(size = 20.dp, tint = colors.danger)
                                Text(
                                    text = strings.locationOffWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                        if (!isWifiConnected) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IconWarning(size = 20.dp, tint = colors.danger)
                                Text(
                                    text = strings.wifiOffWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = false))

            // Primary Action Buttons
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(animMs, delayMillis = if (colors.animationsEnabled) 120 else 0)) +
                    slideInVertically(tween(animMs)) { 28 }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GradientActionButton(
                        text = strings.startMapping,
                        onClick = { viewModel.startMapping() },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "start_mapping_button",
                        icon = { IconPlay(size = 20.dp, tint = Color.White) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FrostedCard(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("history_button"),
                            onClick = { viewModel.navigateTo(Screen.History) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconHistory(size = 24.dp, tint = colors.accentStart)
                                Text(
                                    text = strings.history,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${sessions.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        FrostedCard(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_button"),
                            onClick = { viewModel.navigateTo(Screen.Settings) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconSettings(size = 24.dp, tint = colors.accentSecondary)
                                Text(
                                    text = strings.settings,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (colors.isDark) strings.darkMode else strings.lightMode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Always-visible App Info summary card
            FrostedCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.aboutAppTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "v1.0",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = colors.accentStart
                        )
                    }
                    Text(
                        text = strings.aboutAppHomeSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Text(
                        text = strings.offlineNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalStrongest
                    )
                }
            }
        }
    }
}
