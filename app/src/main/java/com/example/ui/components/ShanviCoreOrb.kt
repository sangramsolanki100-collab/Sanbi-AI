package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CoreState
import com.example.ui.theme.LocalShanviColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ShanviHudBackdrop(
    modifier: Modifier = Modifier,
    coreState: CoreState = CoreState.IDLE,
    content: @Composable BoxScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val auraColor by animateColorAsState(
        targetValue = when (coreState) {
            CoreState.AWAITING_CONFIRM -> colorScheme.secondary.copy(alpha = 0.16f)
            CoreState.ERROR -> colorScheme.error.copy(alpha = 0.16f)
            CoreState.LISTENING -> colorScheme.primary.copy(alpha = 0.24f)
            CoreState.THINKING -> colorScheme.tertiary.copy(alpha = 0.22f)
            CoreState.SPEAKING -> colorScheme.primary.copy(alpha = 0.20f)
            CoreState.IDLE -> colorScheme.primary.copy(alpha = 0.13f)
        },
        animationSpec = tween(420),
        label = "hudAura"
    )
    val gridColor = colorScheme.outline.copy(alpha = 0.12f)
    val bgBase = colorScheme.background
    val bgMid = colorScheme.surface

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgMid, bgBase, bgBase)
                )
            )
            .drawBehind {
                val centerTop = Offset(size.width * 0.5f, size.height * 0.22f)
                val radius = size.maxDimension * 0.58f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(auraColor, Color.Transparent),
                        center = centerTop,
                        radius = radius
                    ),
                    center = centerTop,
                    radius = radius
                )

                // Subtle precision telemetry coordinate circles
                val ringBase = size.minDimension * 0.42f
                listOf(ringBase, ringBase * 1.45f).forEach { r ->
                    drawCircle(
                        color = gridColor,
                        radius = r,
                        center = centerTop,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Subtle bottom ambient reflection
                val bottomCenter = Offset(size.width * 0.5f, size.height * 0.96f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colorScheme.primary.copy(alpha = 0.06f), Color.Transparent),
                        center = bottomCenter,
                        radius = size.width * 0.7f
                    ),
                    center = bottomCenter,
                    radius = size.width * 0.7f
                )
            },
        content = content
    )
}

@Composable
fun ShanviCoreOrb(
    coreState: CoreState,
    voiceRms: Float,
    compact: Boolean,
    contentDescriptionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalShanviColors.current

    val targetSize: Dp = if (compact) 108.dp else 204.dp
    val orbSize by animateDpAsState(
        targetValue = targetSize,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "orbSize"
    )

    val primaryAccent by animateColorAsState(
        targetValue = when (coreState) {
            CoreState.AWAITING_CONFIRM -> colorScheme.secondary
            CoreState.ERROR -> colorScheme.error
            CoreState.LISTENING -> colorScheme.primary
            CoreState.THINKING -> extended.coreIce
            CoreState.SPEAKING -> colorScheme.primary
            CoreState.IDLE -> colorScheme.primary
        },
        animationSpec = tween(280),
        label = "orbPrimary"
    )

    val secondaryAccent by animateColorAsState(
        targetValue = when (coreState) {
            CoreState.AWAITING_CONFIRM -> colorScheme.error
            CoreState.ERROR -> colorScheme.secondary
            else -> colorScheme.secondary
        },
        animationSpec = tween(280),
        label = "orbSecondary"
    )

    val smoothedRms by animateFloatAsState(
        targetValue = when (coreState) {
            CoreState.LISTENING -> voiceRms.coerceIn(0.15f, 1f)
            CoreState.SPEAKING -> 0.55f
            CoreState.THINKING -> 0.45f
            else -> 0.12f
        },
        animationSpec = tween(90),
        label = "orbRms"
    )

    val infinite = rememberInfiniteTransition(label = "shanviCore")
    val slowAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing)
        ),
        label = "slowAngle"
    )
    val mediumAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_000, easing = LinearEasing)
        ),
        label = "mediumAngle"
    )
    val fastAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing)
        ),
        label = "fastAngle"
    )
    val breath by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_100, easing = LinearEasing)
        ),
        label = "wavePhase"
    )

    val speedMultiplier = when (coreState) {
        CoreState.THINKING -> 3.6f
        CoreState.LISTENING -> 2.1f
        CoreState.SPEAKING -> 1.8f
        else -> 1f
    }

    val coreIce = extended.coreIce
    val surfaceBg = colorScheme.surface
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .clip(CircleShape)
            .testTag("shanvi_core_orb")
            .semantics { contentDescription = contentDescriptionText }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = primaryAccent),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = minDim / 2f
            val pulseScale = when (coreState) {
                CoreState.LISTENING -> 0.94f + smoothedRms * 0.14f
                CoreState.SPEAKING -> 0.96f + (sin(wavePhase) * 0.05f)
                CoreState.THINKING -> 0.98f + (sin(wavePhase * 1.5f) * 0.04f)
                else -> 0.95f + (breath - 0.88f) * 0.4f
            }

            // 1. Ambient outer glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.28f * pulseScale),
                        primaryAccent.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // 2. Dark obsidian housing disc
            val housingR = maxR * 0.86f
            drawCircle(
                color = surfaceBg.copy(alpha = 0.92f),
                radius = housingR,
                center = center
            )

            // 3. Perimeter hairline ring + precision ticks
            val outerR = maxR * 0.88f
            drawCircle(
                color = primaryAccent.copy(alpha = 0.35f),
                radius = outerR,
                center = center,
                style = Stroke(width = (minDim * 0.01f).coerceAtLeast(1.dp.toPx()))
            )

            val tickCount = if (minDim > 140.dp.toPx()) 48 else 24
            for (i in 0 until tickCount) {
                val deg = i * (360f / tickCount) + slowAngle * 0.5f
                val rad = Math.toRadians(deg.toDouble())
                val isMajor = i % 6 == 0
                val innerTick = outerR - (if (isMajor) minDim * 0.048f else minDim * 0.024f)
                val start = Offset(
                    center.x + (cos(rad) * innerTick).toFloat(),
                    center.y + (sin(rad) * innerTick).toFloat()
                )
                val end = Offset(
                    center.x + (cos(rad) * outerR).toFloat(),
                    center.y + (sin(rad) * outerR).toFloat()
                )
                drawLine(
                    color = primaryAccent.copy(alpha = if (isMajor) 0.7f else 0.25f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 4. Outer segmented counter-rotating arcs
            val segR = maxR * 0.74f
            val segStroke = (minDim * 0.028f).coerceAtLeast(2.2.dp.toPx())
            rotate(degrees = slowAngle * speedMultiplier, pivot = center) {
                val arcSize = Size(segR * 2f, segR * 2f)
                val topLeft = Offset(center.x - segR, center.y - segR)
                listOf(10f to 105f, 138f to 78f, 240f to 96f).forEach { (start, sweep) ->
                    drawArc(
                        color = primaryAccent.copy(alpha = 0.9f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = segStroke, cap = StrokeCap.Butt)
                    )
                }
            }

            // 5. Middle precision arc + warm amber telemetry accent
            val midR = maxR * 0.60f
            val midStroke = (minDim * 0.020f).coerceAtLeast(1.8.dp.toPx())
            rotate(degrees = mediumAngle * speedMultiplier, pivot = center) {
                val arcSize = Size(midR * 2f, midR * 2f)
                val topLeft = Offset(center.x - midR, center.y - midR)
                drawArc(
                    color = coreIce.copy(alpha = 0.72f),
                    startAngle = 150f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = midStroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = secondaryAccent.copy(alpha = 0.92f),
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = midStroke * 1.15f, cap = StrokeCap.Round)
                )
            }

            // 6. Voice-reactive radial bars when listening or speaking
            if (coreState == CoreState.LISTENING || coreState == CoreState.SPEAKING) {
                val bars = 28
                val barBaseR = maxR * 0.42f
                val amp = if (coreState == CoreState.LISTENING) {
                    maxR * (0.09f + smoothedRms * 0.14f)
                } else {
                    maxR * 0.13f
                }
                for (i in 0 until bars) {
                    val deg = i * (360f / bars)
                    val rad = Math.toRadians(deg.toDouble())
                    val mod = (sin(wavePhase + i * 0.75f) + 1f) * 0.5f
                    val len = amp * (0.3f + mod * 0.7f)
                    val p0 = Offset(
                        center.x + (cos(rad) * (barBaseR - len * 0.25f)).toFloat(),
                        center.y + (sin(rad) * (barBaseR - len * 0.25f)).toFloat()
                    )
                    val p1 = Offset(
                        center.x + (cos(rad) * (barBaseR + len)).toFloat(),
                        center.y + (sin(rad) * (barBaseR + len)).toFloat()
                    )
                    drawLine(
                        color = coreIce.copy(alpha = 0.85f),
                        start = p0,
                        end = p1,
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // 7. Fast inner scanner sweep when thinking
            if (coreState == CoreState.THINKING) {
                val scanR = maxR * 0.44f
                rotate(degrees = fastAngle, pivot = center) {
                    drawArc(
                        color = coreIce,
                        startAngle = 0f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = Offset(center.x - scanR, center.y - scanR),
                        size = Size(scanR * 2f, scanR * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = secondaryAccent,
                        startAngle = 180f,
                        sweepAngle = 48f,
                        useCenter = false,
                        topLeft = Offset(center.x - scanR, center.y - scanR),
                        size = Size(scanR * 2f, scanR * 2f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 8. Inner framing ring
            val innerR = maxR * 0.36f * pulseScale
            drawCircle(
                color = coreIce.copy(alpha = 0.55f),
                radius = innerR,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            // 9. Luminous central diamond core (matches custom launcher icon)
            val dH = maxR * 0.21f * pulseScale
            val dW = maxR * 0.145f * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreIce.copy(alpha = 0.72f),
                        primaryAccent.copy(alpha = 0.25f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = dH * 1.6f
                ),
                radius = dH * 1.6f,
                center = center
            )

            val diamond = Path().apply {
                moveTo(center.x, center.y - dH)
                lineTo(center.x + dW, center.y)
                lineTo(center.x, center.y + dH)
                lineTo(center.x - dW, center.y)
                close()
            }
            drawPath(
                path = diamond,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.96f), primaryAccent),
                    startY = center.y - dH,
                    endY = center.y + dH
                )
            )
        }
    }
}

@Composable
fun HudPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f),
    cornerRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(width = 1.dp, color = borderColor, shape = shape),
        content = content
    )
}
