package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.example.engine.Camera3DState
import com.example.engine.HeightMapBuilder
import com.example.engine.SignalPoint3D
import com.example.ui.WifiViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun MappingScreen(viewModel: WifiViewModel) {
    BackHandler { viewModel.stopMapping() }

    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current

    val currentRssi by viewModel.mappingEngine.currentRssi.collectAsStateWithLifecycle()
    val currentSsid by viewModel.mappingEngine.currentSsid.collectAsStateWithLifecycle()
    val currentX by viewModel.mappingEngine.currentX.collectAsStateWithLifecycle()
    val currentY by viewModel.mappingEngine.currentY.collectAsStateWithLifecycle()
    val currentHeading by viewModel.mappingEngine.currentHeading.collectAsStateWithLifecycle()
    val stepCount by viewModel.mappingEngine.stepCount.collectAsStateWithLifecycle()
    val pathPoints by viewModel.mappingEngine.pathPoints.collectAsStateWithLifecycle()
    val samples by viewModel.mappingEngine.samples.collectAsStateWithLifecycle()
    val warningMessage by viewModel.mappingEngine.warningMessage.collectAsStateWithLifecycle()
    val durationMs by viewModel.activeSessionDuration.collectAsStateWithLifecycle()

    var camera by remember { mutableStateOf(Camera3DState()) }

    val signalPoints = remember(samples) {
        samples.map { SignalPoint3D(it.x, it.y, it.rssi, it.score) }
    }

    val durationSec = durationMs / 1000
    val minutes = durationSec / 60
    val seconds = durationSec % 60
    val positionScore = remember(currentX, currentY, currentRssi, signalPoints) {
        val liveRssiScore = HeightMapBuilder.normalizeRssi(currentRssi)
        if (signalPoints.isEmpty()) {
            liveRssiScore
        } else {
            val (surfaceHeight, coverage) = HeightMapBuilder.evaluatePoint(currentX, currentY, signalPoints)
            if (coverage > 0.12f) {
                val surfaceScore = (surfaceHeight / coverage).coerceIn(0f, 1f)
                // Reflect the exact color under the ➤ marker on the 3D chart
                (surfaceScore * 0.7f + liveRssiScore * 0.3f).coerceIn(0f, 1f)
            } else {
                liveRssiScore
            }
        }
    }
    val rssiColor = HeightMapBuilder.scoreToComposeColor(positionScore)

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen interactive 3D height-map canvas with walked path line & rotating ➤ arrow
        Wifi3DMapCanvas(
            samples = signalPoints,
            pathPoints = pathPoints,
            currentX = currentX,
            currentY = currentY,
            currentHeadingRad = currentHeading,
            camera = camera,
            onCameraChange = { camera = it },
            showOverlays = true,
            modifier = Modifier.fillMaxSize()
        )

        // Top HUD Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FrostedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1.3f)) {
                        Text(
                            text = currentSsid.ifBlank { strings.notConnected },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentStart,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$currentRssi dBm",
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = rssiColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(30.dp)
                            .background(colors.cardBorder)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.durationLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", minutes, seconds),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = colors.textPrimary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(30.dp)
                            .background(colors.cardBorder)
                    )

                    Column(
                        modifier = Modifier.weight(0.9f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = strings.stepsLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "$stepCount • ${samples.size}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = colors.textPrimary
                        )
                    }
                }
            }

            // Reset View floating pill + gesture hint
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = colors.cardFill,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Text(
                        text = strings.gestureHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { camera = Camera3DState() }
                        .testTag("reset_view_button"),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardFill,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconBox3d(size = 16.dp, tint = colors.accentStart)
                        Text(
                            text = strings.resetView,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Warning banner (Wi-Fi off / Location off / Missing step sensor)
            AnimatedVisibility(
                visible = warningMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.dangerFill,
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconWarning(size = 18.dp, tint = colors.danger)
                        Text(
                            text = warningMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        // Bottom Controls Overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact frosted drift notice & live position-tracked signal gradient chart
            FrostedCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedSignalGradientBar(
                        score = positionScore,
                        weakLabel = strings.weakestLabel,
                        strongLabel = strings.strongestLabel
                    )
                    Text(
                        text = strings.driftNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Reset to Origin button
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { viewModel.mappingEngine.resetToOrigin() }
                        .testTag("reset_origin_button"),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardFill,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        IconTargetOrigin(size = 20.dp, tint = colors.accentStart)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.resetOrigin,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Stop & Save button
                GradientActionButton(
                    text = strings.stopAndSave,
                    onClick = { viewModel.stopMapping() },
                    modifier = Modifier.weight(1f),
                    testTag = "stop_mapping_button",
                    startColor = Color(0xFFDC2626),
                    endColor = CrimsonEnd,
                    icon = { IconStop(size = 18.dp, tint = Color.White) }
                )
            }
        }
    }
}
