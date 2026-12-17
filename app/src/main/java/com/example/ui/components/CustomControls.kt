package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.HeightMapBuilder
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalWifiColors
import com.example.ui.theme.SignalMedium
import com.example.ui.theme.SignalStrong
import com.example.ui.theme.SignalStrongest
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SignalWeakest

/**
 * Adaptive full-screen pattern background using the custom dark/light PNG assets.
 * Automatically rescales proportionally to any screen aspect ratio (phones, foldables, tablets,
 * portrait & landscape) with seamless repeated tiling and smooth theme crossfade.
 */
@Composable
fun TiledWifiBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalWifiColors.current
    val animMs = if (colors.animationsEnabled) 280 else 0
    val darkTile = ImageBitmap.imageResource(id = R.drawable.bg_pattern_dark)
    val lightTile = ImageBitmap.imageResource(id = R.drawable.bg_pattern_light)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Crossfade(
            targetState = colors.isDark,
            animationSpec = tween(animMs),
            modifier = Modifier.fillMaxSize(),
            label = "backgroundThemeFade"
        ) { isDarkMode ->
            val tile = if (isDarkMode) darkTile else lightTile

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f || tile.width <= 0 || tile.height <= 0) return@Canvas

                // Automatically scale square tile proportionally to screen size & aspect ratio
                // and tile seamlessly edge-to-edge with zero distortion or GPU shader issues.
                val shortSide = minOf(w, h)
                val aspectRatio = maxOf(w, h) / shortSide.coerceAtLeast(1f)
                val tilePx = (shortSide * (0.95f + (aspectRatio - 1f).coerceIn(0f, 1.2f) * 0.1f))
                    .toInt()
                    .coerceIn(480, 1440)

                val cols = (w / tilePx).toInt() + 2
                val rows = (h / tilePx).toInt() + 2
                val dstSize = IntSize(tilePx, tilePx)

                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawImage(
                            image = tile,
                            dstOffset = IntOffset(c * tilePx, r * tilePx),
                            dstSize = dstSize,
                            filterQuality = FilterQuality.Medium
                        )
                    }
                }
            }
        }
        content()
    }
}

/**
 * 18dp rounded frosted translucent panel with theme-aware thin border (#1e293b dark, #e2e8f0 light).
 * Animates on hover and press (respecting system remove-animations setting).
 */
@Composable
fun FrostedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalWifiColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetScale = when {
        !colors.animationsEnabled || onClick == null -> 1f
        isPressed -> 0.97f
        isHovered -> 1.012f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (colors.animationsEnabled) spring(stiffness = 500f) else tween(0),
        label = "cardScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (onClick != null && isHovered) colors.accentStart.copy(alpha = 0.55f) else colors.cardBorder,
        animationSpec = tween(if (colors.animationsEnabled) 180 else 0),
        label = "cardBorder"
    )

    val clickMod = if (onClick != null) {
        Modifier
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .then(clickMod),
        shape = shape,
        color = colors.cardFill,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(content = content)
    }
}

/**
 * Custom animated gradient button (Accent -> #E11D48) with hover + press animations and 48dp+ touch target.
 */
@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    startColor: Color? = null,
    endColor: Color? = null,
    icon: (@Composable () -> Unit)? = null
) {
    val colors = LocalWifiColors.current
    val shape = RoundedCornerShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetScale = when {
        !colors.animationsEnabled -> 1f
        isPressed -> 0.96f
        isHovered -> 1.02f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (colors.animationsEnabled) spring(stiffness = 600f) else tween(0),
        label = "btnScale"
    )

    val brush = Brush.horizontalGradient(
        colors = listOf(startColor ?: colors.accentStart, endColor ?: colors.accentEnd)
    )

    Box(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .scale(scale)
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(brush)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                icon()
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 48dp x 48dp frosted icon button with hover + press animations and proper rounded border.
 */
@Composable
fun FrostedIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalWifiColors.current
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetScale = when {
        !colors.animationsEnabled -> 1f
        isPressed -> 0.91f
        isHovered -> 1.04f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (colors.animationsEnabled) spring(stiffness = 600f) else tween(0),
        label = "iconBtnScale"
    )

    Surface(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .scale(scale)
            .size(48.dp)
            .clip(shape)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = shape,
        color = backgroundColor ?: colors.cardFill,
        border = BorderStroke(1.dp, borderColor ?: colors.cardBorder)
    ) {
        Box(contentAlignment = Alignment.Center, content = content)
    }
}

/**
 * Custom Jetpack Compose animated toggle switch (no built-in Android Switch).
 */
@Composable
fun CustomToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val colors = LocalWifiColors.current
    val animMs = if (colors.animationsEnabled) 220 else 0
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accentStart else colors.cardBorder,
        animationSpec = tween(animMs),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 4.dp,
        animationSpec = if (colors.animationsEnabled) spring(dampingRatio = 0.7f, stiffness = 450f) else tween(0),
        label = "switchThumb"
    )

    Box(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .heightIn(min = 48.dp)
            .widthIn(min = 56.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(trackColor),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

/**
 * Custom Jetpack Compose animated slider (no built-in Material Slider) for user height calibration.
 */
@Composable
fun CustomValueSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val colors = LocalWifiColors.current
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = if (colors.animationsEnabled) spring(stiffness = 500f) else tween(0),
        label = "sliderFrac"
    )

    BoxWithConstraints(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val newVal = valueRange.start + f * (valueRange.endInclusive - valueRange.start)
                    onValueChange((newVal * 100).toInt() / 100f)
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val newVal = valueRange.start + f * (valueRange.endInclusive - valueRange.start)
                    onValueChange((newVal * 100).toInt() / 100f)
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Track background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.cardBorder)
        )
        // Active gradient fill
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction.coerceAtLeast(0.02f))
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.horizontalGradient(listOf(colors.accentStart, colors.accentEnd)))
        )
        // Draggable thumb
        val thumbSize = 24.dp
        val xOffset = (maxWidth - thumbSize) * animatedFraction
        Box(
            modifier = Modifier
                .offset(x = xOffset)
                .size(thumbSize)
                .clip(CircleShape)
                .background(Color.White)
                .border(3.dp, colors.accentStart, CircleShape)
        )
    }
}

/**
 * Custom animated Compose confirmation dialog (no built-in AlertDialog).
 */
@Composable
fun CustomConfirmDialog(
    visible: Boolean,
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalWifiColors.current
    val animMs = if (colors.animationsEnabled) 200 else 0

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(animMs)),
        exit = fadeOut(tween(animMs))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(tween(animMs), initialScale = 0.92f) + fadeIn(tween(animMs)),
                exit = scaleOut(tween(animMs), targetScale = 0.92f) + fadeOut(tween(animMs))
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .widthIn(max = 420.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onDismiss)
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cancelText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.danger)
                                    .clickable(onClick = onConfirm)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = confirmText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Custom animated Export Format chooser overlay (PDF, PNG, JPG, SVG, CSV).
 */
@Composable
fun CustomExportDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onExportPdf: () -> Unit,
    onExportPng: () -> Unit,
    onExportJpg: () -> Unit,
    onExportSvg: () -> Unit,
    onExportCsv: () -> Unit
) {
    val colors = LocalWifiColors.current
    val strings = LocalAppStrings.current
    val animMs = if (colors.animationsEnabled) 220 else 0

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(animMs)),
        exit = fadeOut(tween(animMs))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(16.dp)
                    .navigationBarsPadding()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.exportTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = strings.exportSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        FrostedIconButton(onClick = onDismiss) {
                            IconClose(size = 18.dp, tint = colors.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val options = listOf(
                        Triple(strings.exportPdf, "PDF", onExportPdf),
                        Triple(strings.exportPng, "PNG", onExportPng),
                        Triple(strings.exportJpg, "JPG", onExportJpg),
                        Triple(strings.exportSvg, "SVG", onExportSvg),
                        Triple(strings.exportCsv, "CSV", onExportCsv)
                    )

                    options.forEach { (label, ext, action) ->
                        val itemShape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(itemShape)
                                .background(colors.background.copy(alpha = 0.7f))
                                .border(1.dp, colors.cardBorder, itemShape)
                                .clickable {
                                    action()
                                    onDismiss()
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.accentStart.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = ext,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accentStart
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary
                                )
                            }
                            IconExport(size = 18.dp, tint = colors.accentStart)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 5-stop continuous signal gradient chart with a smoothly animated indicator dot
 * that tracks the user's position signal score (0 = dark red, 0.5 = amber/yellow, 1.0 = emerald green).
 */
@Composable
fun AnimatedSignalGradientBar(
    score: Float,
    modifier: Modifier = Modifier,
    weakLabel: String? = null,
    strongLabel: String? = null
) {
    val colors = LocalWifiColors.current
    val clampedScore = score.coerceIn(0f, 1f)

    val animatedScore by animateFloatAsState(
        targetValue = clampedScore,
        animationSpec = if (colors.animationsEnabled) {
            spring(dampingRatio = 0.78f, stiffness = 190f)
        } else {
            tween(0)
        },
        label = "signalBarPosition"
    )

    val dotColor by animateColorAsState(
        targetValue = HeightMapBuilder.scoreToComposeColor(clampedScore),
        animationSpec = tween(if (colors.animationsEnabled) 260 else 0),
        label = "signalBarDotColor"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            // 5-stop continuous gradient track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                SignalWeakest,
                                SignalWeak,
                                SignalMedium,
                                SignalStrong,
                                SignalStrongest
                            )
                        )
                    )
            )

            // Smoothly gliding indicator dot with color-matched halo
            val dotOuterSize = 20.dp
            val travelWidth = (maxWidth - dotOuterSize).coerceAtLeast(0.dp)
            val xOffset = travelWidth * animatedScore.coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .offset(x = xOffset)
                    .size(dotOuterSize),
                contentAlignment = Alignment.Center
            ) {
                // Soft outer halo tinted with the active signal color
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = 0.35f))
                )
                // Crisp inner indicator dot
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.5.dp, dotColor, CircleShape)
                )
            }
        }

        if (weakLabel != null && strongLabel != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = weakLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = strongLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

