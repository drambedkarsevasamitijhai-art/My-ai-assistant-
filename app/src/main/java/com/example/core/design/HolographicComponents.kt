package com.example.core.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun rememberIsScreenActive(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isActive by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isActive = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isActive = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isActive
}

@Composable
fun CommandCenterBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalAiInfinityColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.primaryBg,
                        colors.secondaryBg,
                        colors.primaryBg
                    )
                )
            )
            .drawBehind {
                if (colors.isDark) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.deepPurple.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.15f, size.height * 0.12f),
                            radius = size.width * 0.7f
                        ),
                        radius = size.width * 0.7f,
                        center = Offset(size.width * 0.15f, size.height * 0.12f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.cyberCyan.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.36f),
                            radius = size.width * 0.65f
                        ),
                        radius = size.width * 0.65f,
                        center = Offset(size.width * 0.88f, size.height * 0.36f)
                    )
                }
            }
    ) {
        content()
    }
}

@Composable
fun HolographicPanel(
    modifier: Modifier = Modifier,
    accentColor: Color = LocalAiInfinityColors.current.cyberCyan,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalAiInfinityColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(
                    colors.cardBg.copy(alpha = if (colors.isDark) 0.88f else 0.96f),
                    colors.cardBgElevated.copy(alpha = if (colors.isDark) 0.72f else 0.92f)
                )
            )
        )
        .border(
            BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.45f),
                        colors.deepPurple.copy(alpha = 0.25f),
                        colors.goldenCircuit.copy(alpha = 0.22f)
                    )
                )
            ),
            shape = shape
        )
        .let { m ->
            if (onClick != null) {
                m.minimumInteractiveComponentSize().clickable(onClick = onClick)
            } else {
                m
            }
        }

    Column(
        modifier = baseModifier.padding(16.dp),
        content = content
    )
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    pulse: Boolean = false
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StudioTopBar(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    statusLabel: String? = null,
    statusColor: Color = LocalAiInfinityColors.current.cyberCyan,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val colors = LocalAiInfinityColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.cardBg.copy(alpha = 0.85f))
                    .border(1.dp, colors.borderGlow, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Navigate back",
                    tint = colors.softWhite
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.softWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (statusLabel != null) {
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(label = statusLabel, color = statusColor)
        }
        if (trailingAction != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingAction()
        }
    }
}

@Composable
fun AiBrainHologram(
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    animationIntensity: AnimationIntensity = AnimationIntensity.FULL,
    isProcessing: Boolean = false,
    coreLabel: String = "AI CORE ACTIVE",
    statusSubLabel: String = "NEURAL MATRIX READY"
) {
    val colors = LocalAiInfinityColors.current
    val isActive = rememberIsScreenActive()
    val shouldAnimate = isActive && animationIntensity != AnimationIntensity.REDUCED

    val infiniteTransition = rememberInfiniteTransition(label = "ai_brain_hologram")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isProcessing) 7000 else 18000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_ring_rotation"
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isProcessing) 5000 else 13000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_ring_rotation"
    )
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val effectiveOuter = if (shouldAnimate) outerAngle else 22f
    val effectiveInner = if (shouldAnimate) innerAngle else -18f
    val effectiveGlow = if (shouldAnimate) glowPulse else 0.7f

    Column(
        modifier = modifier.semantics { contentDescription = "$coreLabel, $statusSubLabel" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            // Holographic Rings, Neural Nodes & Scanning Line
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val outerR = this.size.minDimension * 0.48f
                val innerR = this.size.minDimension * 0.41f

                // Ambient halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.electricViolet.copy(alpha = 0.28f * effectiveGlow),
                            colors.cyberCyan.copy(alpha = 0.16f * effectiveGlow),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerR * 1.1f
                    ),
                    radius = outerR * 1.1f,
                    center = center
                )

                // Outer segmented cyan-gold ring
                rotate(effectiveOuter, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                colors.cyberCyan.copy(alpha = 0.85f),
                                colors.deepPurple.copy(alpha = 0.25f),
                                colors.goldenCircuit.copy(alpha = 0.85f),
                                colors.cyberCyan.copy(alpha = 0.85f)
                            )
                        ),
                        radius = outerR,
                        center = center,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 14f), 0f),
                            cap = StrokeCap.Round
                        )
                    )
                }

                // Inner counter-rotating neural ring
                rotate(effectiveInner, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                colors.electricViolet.copy(alpha = 0.75f),
                                colors.cyberCyan.copy(alpha = 0.4f),
                                colors.goldenCircuit.copy(alpha = 0.65f),
                                colors.electricViolet.copy(alpha = 0.75f)
                            )
                        ),
                        radius = innerR,
                        center = center,
                        style = Stroke(
                            width = 1.6.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 18f), 0f)
                        )
                    )
                }

                // Orbital neural nodes & subtle particles (disabled in balanced/reduced for GPU savings)
                if (animationIntensity == AnimationIntensity.FULL) {
                    for (i in 0 until 6) {
                        val rad = Math.toRadians((effectiveOuter + i * 60.0))
                        val nodeX = center.x + (outerR * cos(rad)).toFloat()
                        val nodeY = center.y + (outerR * sin(rad)).toFloat()
                        val nodeColor = when (i % 3) {
                            0 -> colors.cyberCyan
                            1 -> colors.goldenCircuit
                            else -> colors.electricViolet
                        }
                        drawCircle(
                            color = nodeColor.copy(alpha = 0.85f),
                            radius = 3.5.dp.toPx(),
                            center = Offset(nodeX, nodeY)
                        )
                    }
                }
            }

            // Signature AI Brain Reference Image
            Box(
                modifier = Modifier
                    .size(size * 0.76f)
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                colors.electricViolet.copy(alpha = 0.8f),
                                colors.cyberCyan.copy(alpha = 0.85f),
                                colors.goldenCircuit.copy(alpha = 0.8f)
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ai_brain_1797087718512),
                    contentDescription = "AI Infinity Holographic Brain Core",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Moving holographic scanning line
                if (shouldAnimate) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val y = this.size.height * scanProgress
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    colors.cyberCyan.copy(alpha = 0.55f),
                                    colors.goldenCircuit.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(0f, y),
                            end = Offset(this.size.width, y),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        StatusPill(
            label = "$coreLabel • $statusSubLabel",
            color = if (isProcessing) colors.goldenCircuit else colors.cyberCyan
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    accent: Color = LocalAiInfinityColors.current.cyberCyan,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalAiInfinityColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.softWhite,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun MetricChip(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    Surface(
        color = colors.cardBg.copy(alpha = 0.85f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.softWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
