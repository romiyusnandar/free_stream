package com.freestream.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.freestream.app.ui.theme.ExpressiveMotion
import com.freestream.app.ui.theme.LocalIsDarkTheme

data class IosTabItem(
    val label: String,
    val icon: ImageVector
)

@Composable
fun IosGroupedSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }

        val isDark = LocalIsDarkTheme.current
        val cardColor = if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = cardColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }

        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
    }
}

enum class SettingsCardPosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

@Composable
fun SettingsSectionGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content
        )
    }
}

@Composable
fun SettingsCardSurface(
    position: SettingsCardPosition = SettingsCardPosition.SINGLE,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val outer = 22.dp
    val inner = 4.dp
    val shape = when (position) {
        SettingsCardPosition.SINGLE -> RoundedCornerShape(outer)
        SettingsCardPosition.TOP -> RoundedCornerShape(
            topStart = outer,
            topEnd = outer,
            bottomStart = inner,
            bottomEnd = inner
        )
        SettingsCardPosition.MIDDLE -> RoundedCornerShape(inner)
        SettingsCardPosition.BOTTOM -> RoundedCornerShape(
            topStart = inner,
            topEnd = inner,
            bottomStart = outer,
            bottomEnd = outer
        )
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(enabled = enabled, onClick = onClick)
    } else {
        Modifier
    }

    val isDark = LocalIsDarkTheme.current
    val cardColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(clickableMod),
        shape = shape,
        color = cardColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun IosInsetDivider(
    startPadding: Dp = 58.dp
) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startPadding),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
    )
}

@Composable
fun IosIconBadge(
    icon: ImageVector,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.White,
    size: Dp = 30.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(size * 0.6f)
        )
    }
}

@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val trackWidth = 52.dp
    val trackHeight = 32.dp
    val view = LocalView.current
    val colorScheme = MaterialTheme.colorScheme

    val trackColor by animateColorAsState(
        targetValue = if (checked) colorScheme.primary else colorScheme.surfaceContainerHighest,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "m3SwitchTrackColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) colorScheme.primary else colorScheme.outline,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "m3SwitchBorderColor"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colorScheme.onPrimary else colorScheme.outline,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "m3SwitchThumbColor"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 24.dp else 16.dp,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "m3SwitchThumbSize"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - 24.dp - 4.dp else 8.dp,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "m3SwitchThumbOffset"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(trackColor)
            .border(width = 1.5.dp, color = borderColor, shape = CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null
            ) {
                val nextChecked = !checked
                val hapticType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    if (nextChecked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
                view.performHapticFeedback(hapticType)
                onCheckedChange(nextChecked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

/**
 * Material 3 Expressive Connected Button Group:
 * - Segments separated by 2.dp gap
 * - Outer ends use full pill corners (21.dp); inner corners stay tight (6.dp) when unselected
 *   and morph smoothly to full pill (21.dp) when selected.
 */
@Composable
fun IosSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onCardSurface: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current
    val colorScheme = MaterialTheme.colorScheme

    val unselectedContainer = when {
        onCardSurface && isDark -> colorScheme.surfaceContainerHighest
        onCardSurface && !isDark -> colorScheme.surfaceContainer
        !onCardSurface && isDark -> colorScheme.surfaceContainerHigh
        else -> colorScheme.surfaceContainerLowest
    }

    val lastIdx = options.lastIndex

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val isFirst = index == 0
            val isLast = index == lastIdx

            val startCorner by animateDpAsState(
                targetValue = if (isSelected || isFirst) 21.dp else 6.dp,
                animationSpec = ExpressiveMotion.fastSpatial(),
                label = "cbgStartCorner_$index"
            )
            val endCorner by animateDpAsState(
                targetValue = if (isSelected || isLast) 21.dp else 6.dp,
                animationSpec = ExpressiveMotion.fastSpatial(),
                label = "cbgEndCorner_$index"
            )
            val segmentWeight by animateFloatAsState(
                targetValue = if (isSelected) 1.18f else 1.0f,
                animationSpec = ExpressiveMotion.fastSpatial(),
                label = "cbgWeight_$index"
            )
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) colorScheme.primary else unselectedContainer,
                animationSpec = ExpressiveMotion.fastEffects(),
                label = "cbgContainer_$index"
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                animationSpec = ExpressiveMotion.fastEffects(),
                label = "cbgContent_$index"
            )

            val shape = RoundedCornerShape(
                topStart = startCorner,
                bottomStart = startCorner,
                topEnd = endCorner,
                bottomEnd = endCorner
            )

            Surface(
                onClick = {
                    if (!isSelected) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    onOptionSelected(index)
                },
                modifier = Modifier
                    .weight(segmentWeight)
                    .fillMaxHeight(),
                shape = shape,
                color = containerColor,
                contentColor = contentColor
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun IosAlertDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructiveConfirm: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dismissText,
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isDestructiveConfirm) {
                                    colorScheme.errorContainer
                                } else {
                                    colorScheme.primaryContainer
                                }
                            )
                            .clickable(onClick = onConfirm)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = confirmText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDestructiveConfirm) {
                                colorScheme.onErrorContainer
                            } else {
                                colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IosGlassTabBar(
    items: List<IosTabItem>,
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current
    val colorScheme = MaterialTheme.colorScheme
    val capsuleShape = CircleShape

    // Clean translucent floating capsule matching reference style, synced with Material You system palette
    val containerColor = if (isDark) {
        colorScheme.surfaceContainerLow.copy(alpha = 0.82f)
    } else {
        colorScheme.surfaceContainerLowest.copy(alpha = 0.85f)
    }

    val containerBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        colorScheme.outlineVariant.copy(alpha = 0.72f)
    }

    val activePillColor = if (isDark) {
        colorScheme.surfaceContainerHighest
    } else {
        colorScheme.secondaryContainer
    }

    val activeContentColor = colorScheme.primary
    val inactiveContentColor = if (isDark) {
        colorScheme.onSurface.copy(alpha = 0.88f)
    } else {
        colorScheme.onSurfaceVariant
    }

    val shadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        Color.Black.copy(alpha = 0.12f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = capsuleShape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                    clip = false
                )
                .clip(capsuleShape)
                .background(containerColor)
                .border(
                    width = 1.dp,
                    color = containerBorderColor,
                    shape = capsuleShape
                )
                .padding(5.dp)
        ) {
            val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
            val tabWidth = maxWidth / items.size.coerceAtLeast(1)
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * safeIndex,
                animationSpec = ExpressiveMotion.defaultSpatial(),
                label = "navCapsulePillOffset"
            )

            // Sliding active pill capsule
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(capsuleShape)
                    .background(activePillColor)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == safeIndex
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) activeContentColor else inactiveContentColor,
                        animationSpec = ExpressiveMotion.fastEffects(),
                        label = "navCapsuleTabColor"
                    )
                    val itemScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.04f else 0.94f,
                        animationSpec = ExpressiveMotion.fastSpatial(),
                        label = "navCapsuleTabScale"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(capsuleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                val hapticType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    HapticFeedbackConstants.CONTEXT_CLICK
                                } else {
                                    HapticFeedbackConstants.CLOCK_TICK
                                }
                                view.performHapticFeedback(hapticType)
                                onItemClick(index)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.scale(itemScale),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = contentColor,
                                modifier = Modifier.size(if (isSelected) 22.dp else 24.dp)
                            )
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn(ExpressiveMotion.fastEffects()) +
                                    expandVertically(ExpressiveMotion.fastSpatial()),
                                exit = fadeOut(ExpressiveMotion.fastEffects()) +
                                    shrinkVertically(ExpressiveMotion.fastSpatial())
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Material 3 Expressive Shape-Morphing Loading Indicator:
 * Rotates smoothly while morphing between soft organic clover/burst/pill silhouettes.
 */
@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
) {
    val transition = rememberInfiniteTransition(label = "m3ExpressiveLoader")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "m3LoaderRotation"
    )
    val morphPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "m3LoaderMorph"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(size * 0.64f)
                .graphicsLayer { rotationZ = rotation }
        ) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val baseRadius = (this.size.minDimension / 2f) * 0.78f
            val lobeBlend = (sin(morphPhase.toDouble()).toFloat() + 1f) / 2f // 0..1
            val amp4 = baseRadius * (0.20f * lobeBlend + 0.04f)
            val amp8 = baseRadius * (0.14f * (1f - lobeBlend))

            val path = Path()
            val steps = 72
            for (i in 0..steps) {
                val theta = (i.toFloat() / steps) * (2.0 * PI)
                val r = baseRadius +
                    amp4 * cos(4.0 * theta).toFloat() +
                    amp8 * cos(8.0 * theta).toFloat()
                val x = cx + r * cos(theta).toFloat()
                val y = cy + r * sin(theta).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path = path, color = color)
        }
    }
}

/**
 * Material 3 Expressive Wavy Linear Progress Indicator:
 * Draws a smooth sinusoidal wave along the filled progress segment with a clean flat track.
 */
@Composable
fun WavyLinearProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    animateWave: Boolean = false
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = ExpressiveMotion.defaultSpatial(),
        label = "wavyProgressValue"
    )
    val phase = if (animateWave) {
        val transition = rememberInfiniteTransition(label = "wavyProgressPhase")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavyPhaseAnim"
        )
        p
    } else {
        0f
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val strokePx = 2.6.dp.toPx()
        val cy = size.height / 2f
        val ampPx = 1.9.dp.toPx()
        val wavelengthPx = 14.dp.toPx()
        val filledEndX = size.width * animatedProgress

        // Flat remainder track
        val trackStartX = (filledEndX + 3.dp.toPx()).coerceAtMost(size.width)
        if (trackStartX < size.width) {
            drawLine(
                color = trackColor,
                start = Offset(trackStartX, cy),
                end = Offset(size.width, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Wavy active progress path
        if (filledEndX > 2f) {
            val path = Path()
            val stepPx = 2f
            var x = 0f
            var first = true
            while (x <= filledEndX) {
                val rad = (x / wavelengthPx) * (2.0 * PI) - phase
                val y = cy + ampPx * sin(rad).toFloat()
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += stepPx
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Material 3 Expressive Interactive Button Surface:
 * Morphs its corner radius from full pill to softer rounded rectangle + spring scale on press.
 */
@Composable
fun ExpressivePressSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    normalRadius: Dp = 26.dp,
    pressedRadius: Dp = 12.dp,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed && enabled) pressedRadius else normalRadius,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "expressiveBtnCorner"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "expressiveBtnScale"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        content = content
    )
}
