package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.Camera3DState
import com.example.engine.HeightMapBuilder
import com.example.engine.PositionPoint
import com.example.engine.SignalPoint3D
import com.example.ui.Screen
import com.example.ui.WifiViewModel
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalWifiColors
import kotlin.math.atan2

private enum class SignalFilter { ALL, STRONG, OKAY, WEAK }

@Composable
fun SessionDetailScreen(sessionId: Long, viewModel: WifiViewModel) {
    BackHandler { viewModel.navigateTo(Screen.History) }

    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current

    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val session = sessions.find { it.id == sessionId }
    val samples by viewModel.selectedSessionSamples.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf(SignalFilter.ALL) }
    var showFilterDropdown by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf(Camera3DState()) }

    val animMs = if (colors.animationsEnabled) 200 else 0
    val chevronRot by animateFloatAsState(
        targetValue = if (showFilterDropdown) 180f else 0f,
        animationSpec = tween(animMs),
        label = "dropdownArrow"
    )

    val filteredSamples = remember(samples, filter) {
        when (filter) {
            SignalFilter.STRONG -> samples.filter { it.score >= 0.70f }
            SignalFilter.OKAY -> samples.filter { it.score in 0.35f..0.699f }
            SignalFilter.WEAK -> samples.filter { it.score < 0.35f }
            SignalFilter.ALL -> samples
        }
    }

    val signalPoints = remember(filteredSamples) {
        filteredSamples.map { SignalPoint3D(it.x, it.y, it.rssi, it.score) }
    }
    val walkPath = remember(samples) {
        samples.map { PositionPoint(it.x, it.y, it.timestamp) }
    }
    val lastPoint = samples.lastOrNull()
    val finalHeading = remember(samples) {
        if (samples.size >= 2) {
            val prev = samples[samples.size - 2]
            val curr = samples.last()
            atan2((curr.x - prev.x).toDouble(), (curr.y - prev.y).toDouble()).toFloat()
        } else 0f
    }

    fun filterLabel(f: SignalFilter): String = when (f) {
        SignalFilter.ALL -> strings.filterAll
        SignalFilter.STRONG -> strings.filterStrong
        SignalFilter.OKAY -> strings.filterOkay
        SignalFilter.WEAK -> strings.filterWeak
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen interactive 3D height-map canvas (with walked path + ➤ arrow on screen)
        Wifi3DMapCanvas(
            samples = signalPoints,
            pathPoints = walkPath,
            currentX = lastPoint?.x ?: 0f,
            currentY = lastPoint?.y ?: 0f,
            currentHeadingRad = finalHeading,
            camera = camera,
            onCameraChange = { camera = it },
            showOverlays = true,
            modifier = Modifier.fillMaxSize()
        )

        // Top Bar: Back, Session Title, Custom Animated Filter Dropdown, Reset View
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FrostedIconButton(
                    onClick = { viewModel.navigateTo(Screen.History) },
                    testTag = "session_back_button"
                ) {
                    IconChevronLeft(size = 22.dp, tint = colors.textPrimary)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session?.ssid ?: strings.appName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${filteredSamples.size} / ${samples.size} ${strings.samplesLabel.lowercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                // Custom Compose Filter Dropdown (no built-in Spinner)
                Box {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showFilterDropdown = !showFilterDropdown }
                            .testTag("session_filter_dropdown"),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardFill,
                        border = BorderStroke(1.dp, colors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = filterLabel(filter),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                            IconChevronDown(
                                size = 18.dp,
                                tint = colors.textPrimary,
                                modifier = Modifier.rotate(chevronRot)
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showFilterDropdown,
                        enter = fadeIn(tween(animMs)) + expandVertically(tween(animMs)),
                        exit = fadeOut(tween(animMs)) + shrinkVertically(tween(animMs)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 54.dp)
                    ) {
                        Surface(
                            modifier = Modifier.width(176.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            shadowElevation = 8.dp
                        ) {
                            Column(modifier = Modifier.padding(6.dp)) {
                                SignalFilter.entries.forEach { option ->
                                    val selected = option == filter
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selected) colors.accentStart.copy(alpha = 0.18f)
                                                else Color.Transparent
                                            )
                                            .clickable {
                                                filter = option
                                                showFilterDropdown = false
                                            }
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = filterLabel(option),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (selected) colors.accentStart else colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reset View row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { camera = Camera3DState() }
                        .testTag("session_reset_view_button"),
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
        }

        // Bottom Stats + Export Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (session != null) {
                val activePositionScore = remember(filteredSamples, lastPoint, session) {
                    val active = filteredSamples.lastOrNull() ?: lastPoint
                    active?.score ?: HeightMapBuilder.normalizeRssi(session.avgRssi.toInt())
                }
                FrostedCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatBadge(
                                label = "MAX",
                                value = "${session.maxRssi} dBm",
                                valueColor = HeightMapBuilder.scoreToComposeColor(HeightMapBuilder.normalizeRssi(session.maxRssi))
                            )
                            StatBadge(
                                label = strings.avgLabel.uppercase(),
                                value = "${session.avgRssi.toInt()} dBm",
                                valueColor = HeightMapBuilder.scoreToComposeColor(HeightMapBuilder.normalizeRssi(session.avgRssi.toInt()))
                            )
                            StatBadge(
                                label = "MIN",
                                value = "${session.minRssi} dBm",
                                valueColor = HeightMapBuilder.scoreToComposeColor(HeightMapBuilder.normalizeRssi(session.minRssi))
                            )
                        }
                        AnimatedSignalGradientBar(
                            score = activePositionScore,
                            weakLabel = strings.weakestLabel,
                            strongLabel = strings.strongestLabel
                        )
                    }
                }
            }

            GradientActionButton(
                text = strings.exportTitle,
                onClick = { showExportDialog = true },
                modifier = Modifier.fillMaxWidth(),
                testTag = "session_export_button",
                icon = { IconDownload(size = 20.dp, tint = Color.White) }
            )
        }

        // Custom Export Dialog
        CustomExportDialog(
            visible = showExportDialog && session != null,
            onDismiss = { showExportDialog = false },
            onExportPdf = {
                session?.let {
                    viewModel.exportSessionFormat(it, "PDF", strings.exportSavedPrefix, strings.exportFailed)
                }
            },
            onExportPng = {
                session?.let {
                    viewModel.exportSessionFormat(it, "PNG", strings.exportSavedPrefix, strings.exportFailed)
                }
            },
            onExportJpg = {
                session?.let {
                    viewModel.exportSessionFormat(it, "JPG", strings.exportSavedPrefix, strings.exportFailed)
                }
            },
            onExportSvg = {
                session?.let {
                    viewModel.exportSessionFormat(it, "SVG", strings.exportSavedPrefix, strings.exportFailed)
                }
            },
            onExportCsv = {
                session?.let {
                    viewModel.exportSessionFormat(it, "CSV", strings.exportSavedPrefix, strings.exportFailed)
                }
            }
        )
    }
}

@Composable
private fun StatBadge(label: String, value: String, valueColor: Color) {
    val colors = LocalWifiColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = valueColor
        )
    }
}
