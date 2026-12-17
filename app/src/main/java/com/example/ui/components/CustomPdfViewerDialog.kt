package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalWifiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Custom Jetpack Compose in-app 4-page PDF report viewer.
 * Reopens any saved PDF from History directly using Android's PdfRenderer.
 */
@Composable
fun CustomPdfViewerDialog(
    pdfPath: String?,
    onDismiss: () -> Unit
) {
    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current
    val animMs = if (colors.animationsEnabled) 220 else 0

    var pages by remember(pdfPath) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var currentPageIndex by remember(pdfPath) { mutableIntStateOf(0) }
    var loadError by remember(pdfPath) { mutableStateOf(false) }

    LaunchedEffect(pdfPath) {
        if (pdfPath.isNullOrBlank()) {
            pages = emptyList()
            loadError = false
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.IO) {
            try {
                val file = File(pdfPath)
                if (!file.exists()) return@withContext emptyList<Bitmap>()
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                val list = mutableListOf<Bitmap>()
                for (i in 0 until renderer.pageCount) {
                    val page = renderer.openPage(i)
                    val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    list.add(bmp)
                }
                renderer.close()
                pfd.close()
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
        pages = rendered
        currentPageIndex = 0
        loadError = rendered.isEmpty()
    }

    AnimatedVisibility(
        visible = pdfPath != null,
        enter = fadeIn(tween(animMs)),
        exit = fadeOut(tween(animMs))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.9f)
                    .widthIn(max = 560.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconPdfDocument(size = 22.dp, tint = colors.accentStart)
                            Text(
                                text = strings.pdfViewerTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                        }
                        FrostedIconButton(onClick = onDismiss) {
                            IconClose(size = 18.dp, tint = colors.textPrimary)
                        }
                    }

                    // Page Viewport
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.background),
                        contentAlignment = Alignment.Center
                    ) {
                        if (pages.isNotEmpty()) {
                            AnimatedContent(
                                targetState = currentPageIndex,
                                transitionSpec = { fadeIn(tween(animMs)).togetherWith(fadeOut(tween(animMs))) },
                                label = "pdfPage"
                            ) { idx ->
                                val bmp = pages.getOrNull(idx)
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "PDF Page ${idx + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp)
                                    )
                                }
                            }
                        } else if (loadError) {
                            Text(
                                text = strings.pdfUnavailable,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    // Page Navigation Footer
                    if (pages.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FrostedIconButton(
                                onClick = { if (currentPageIndex > 0) currentPageIndex-- }
                            ) {
                                IconChevronLeft(
                                    size = 20.dp,
                                    tint = if (currentPageIndex > 0) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f)
                                )
                            }

                            Text(
                                text = String.format(strings.pdfPageIndicatorFormat, currentPageIndex + 1, pages.size),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = colors.textPrimary
                            )

                            FrostedIconButton(
                                onClick = { if (currentPageIndex < pages.size - 1) currentPageIndex++ }
                            ) {
                                IconChevron(
                                    size = 20.dp,
                                    tint = if (currentPageIndex < pages.size - 1) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
