package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.example.data.WifiSessionEntity
import com.example.engine.HeightMapBuilder
import com.example.ui.Screen
import com.example.ui.WifiViewModel
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalWifiColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(viewModel: WifiViewModel) {
    BackHandler { viewModel.navigateTo(Screen.Home) }

    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current

    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    var sessionToDelete by remember { mutableStateOf<WifiSessionEntity?>(null) }
    var sessionToExport by remember { mutableStateOf<WifiSessionEntity?>(null) }
    var pdfToPreviewPath by remember { mutableStateOf<String?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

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
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FrostedIconButton(
                    onClick = { viewModel.navigateTo(Screen.Home) },
                    testTag = "history_back_button"
                ) {
                    IconChevronLeft(size = 22.dp, tint = colors.textPrimary)
                }

                Text(
                    text = strings.history,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (sessions.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showDeleteAllDialog = true }
                            .testTag("delete_all_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.dangerFill,
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconTrash(size = 18.dp, tint = colors.danger)
                            Text(
                                text = strings.deleteAll,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.danger,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (sessions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    FrostedCard(modifier = Modifier.fillMaxWidth(0.9f)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconHistory(size = 44.dp, tint = colors.accentStart)
                            Text(
                                text = strings.noSessionsYet,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = strings.noSessionsHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        Box(modifier = Modifier.animateItem()) {
                            SessionHistoryCard(
                                session = session,
                                onOpen = { viewModel.loadSessionDetails(session.id) },
                                onOpenPdf = {
                                    if (session.pdfPath.isNotBlank() && File(session.pdfPath).exists()) {
                                        pdfToPreviewPath = session.pdfPath
                                    } else {
                                        viewModel.exportSessionFormat(
                                            session,
                                            "PDF",
                                            strings.exportSavedPrefix,
                                            strings.exportFailed
                                        )
                                    }
                                },
                                onExport = { sessionToExport = session },
                                onDelete = { sessionToDelete = session }
                            )
                        }
                    }
                }
            }
        }

        // In-app Saved 4-Page PDF Report Viewer
        CustomPdfViewerDialog(
            pdfPath = pdfToPreviewPath,
            onDismiss = { pdfToPreviewPath = null }
        )

        // Custom Export Dialog for any history item (PDF, PNG, JPG, SVG, CSV)
        CustomExportDialog(
            visible = sessionToExport != null,
            onDismiss = { sessionToExport = null },
            onExportPdf = {
                sessionToExport?.let {
                    viewModel.exportSessionFormat(it, "PDF", strings.exportSavedPrefix, strings.exportFailed)
                }
            },
            onExportPng = {
                sessionToExport?.let {
                    viewModel.exportSessionFormat(it, "PNG", strings.exportSavedPrefix, strings.exportFailed)
                }
            },
            onExportJpg = {
                sessionToExport?.let {
                    viewModel.exportSessionFormat(it, "JPG", strings.exportSavedPrefix, strings.exportFailed)
                }
            },
            onExportSvg = {
                sessionToExport?.let {
                    viewModel.exportSessionFormat(it, "SVG", strings.exportSavedPrefix, strings.exportFailed)
                }
            },
            onExportCsv = {
                sessionToExport?.let {
                    viewModel.exportSessionFormat(it, "CSV", strings.exportSavedPrefix, strings.exportFailed)
                }
            }
        )

        // Single Run Delete Confirmation Dialog
        CustomConfirmDialog(
            visible = sessionToDelete != null,
            title = strings.deleteConfirmTitle,
            message = strings.deleteConfirmMsg,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                sessionToDelete?.let { viewModel.deleteSession(it) }
                sessionToDelete = null
            },
            onDismiss = { sessionToDelete = null }
        )

        // Delete All Confirmation Dialog
        CustomConfirmDialog(
            visible = showDeleteAllDialog,
            title = strings.deleteAllTitle,
            message = strings.deleteAllMsg,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                viewModel.deleteAllSessions()
                showDeleteAllDialog = false
            },
            onDismiss = { showDeleteAllDialog = false }
        )
    }
}

@Composable
private fun SessionHistoryCard(
    session: WifiSessionEntity,
    onOpen: () -> Unit,
    onOpenPdf: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current

    val dateStr = remember(session.startTime) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(session.startTime))
    }
    val durationSec = session.durationMs / 1000
    val avgColor = HeightMapBuilder.scoreToComposeColor(HeightMapBuilder.normalizeRssi(session.avgRssi.toInt()))

    FrostedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_session_${session.id}"),
        onClick = onOpen
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 3D Map Thumbnail
                val thumbFile = remember(session.thumbnailPath) {
                    if (session.thumbnailPath.isNotBlank()) File(session.thumbnailPath) else null
                }
                if (thumbFile != null && thumbFile.exists()) {
                    Image(
                        painter = rememberAsyncImagePainter(model = thumbFile),
                        contentDescription = "3D Wi-Fi Map Thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 76.dp, height = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = 76.dp, height = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.background)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        IconBox3d(size = 24.dp, tint = colors.accentStart)
                    }
                }

                // Metadata
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = session.ssid,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (session.isDemo) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accentSecondary.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = strings.demoBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentSecondary
                                )
                            }
                        }
                    }

                    Text(
                        text = "$dateStr • ${durationSec / 60}m ${durationSec % 60}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${session.sampleCount} pts",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentStart
                        )
                        Text(
                            text = "${strings.avgLabel} ${session.avgRssi.toInt()} dBm",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = avgColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Action Row: Reopen Saved PDF + Export Menu (PDF/PNG/JPG/SVG/CSV) + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenPdf)
                        .testTag("open_pdf_session_${session.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.accentStart.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, colors.accentStart.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconPdfDocument(size = 18.dp, tint = colors.accentStart)
                        Text(
                            text = strings.openPdf,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentStart,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onExport)
                        .testTag("export_session_${session.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.background.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        IconExport(size = 18.dp, tint = colors.textPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.exportTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FrostedIconButton(
                    onClick = onDelete,
                    testTag = "delete_session_${session.id}",
                    backgroundColor = colors.dangerFill,
                    borderColor = colors.danger.copy(alpha = 0.35f)
                ) {
                    IconTrash(size = 20.dp, tint = colors.danger)
                }
            }
        }
    }
}
