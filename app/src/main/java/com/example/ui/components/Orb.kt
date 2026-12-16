package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ActiveTimer
import com.example.model.AssistantStatus
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanSoft
import com.example.ui.theme.JarvisDeepBlue
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisTextSecondary
import kotlin.math.PI
import kotlin.math.sin

// Animated Iron Man JARVIS arc-reactor orb reflecting Ready, Listening, Thinking, and Speaking states
@Composable
fun Orb(
    status: AssistantStatus,
    partialTranscript: String,
    activeTimer: ActiveTimer?,
    onCancelTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_orb")

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (status) {
                    AssistantStatus.THINKING -> 2000
                    AssistantStatus.LISTENING -> 4200
                    AssistantStatus.SPEAKING -> 3200
                    AssistantStatus.READY -> 9000
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_rotation",
    )

    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (status) {
                    AssistantStatus.LISTENING -> 950
                    AssistantStatus.SPEAKING -> 650
                    AssistantStatus.THINKING -> 800
                    AssistantStatus.READY -> 2400
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_pulse",
    )

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_wave",
    )

    val statusLabel = when (status) {
        AssistantStatus.READY -> stringResource(R.string.status_ready)
        AssistantStatus.LISTENING -> stringResource(R.string.status_listening)
        AssistantStatus.THINKING -> stringResource(R.string.status_thinking)
        AssistantStatus.SPEAKING -> stringResource(R.string.status_speaking)
    }

    val primaryGlow = when (status) {
        AssistantStatus.THINKING -> JarvisElectricBlue
        AssistantStatus.SPEAKING -> JarvisCyanSoft
        else -> JarvisCyan
    }

    Column(
        modifier = modifier.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .testTag("jarvis_orb"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(132.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = size.minDimension * 0.28f

                // Outer aura glow
                val auraRadius = baseRadius * (1.75f + 0.25f * pulsePhase)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(
                                alpha = when (status) {
                                    AssistantStatus.THINKING -> 0.42f
                                    AssistantStatus.LISTENING -> 0.34f
                                    AssistantStatus.SPEAKING -> 0.38f
                                    AssistantStatus.READY -> 0.18f
                                },
                            ),
                            JarvisDeepBlue.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = auraRadius,
                    ),
                    radius = auraRadius,
                    center = center,
                )

                // Expanding wave rings when speaking or listening
                if (status == AssistantStatus.SPEAKING || status == AssistantStatus.LISTENING) {
                    val waveScale1 = ((sin(wavePhase) + 1f) / 2f)
                    val waveScale2 = ((sin(wavePhase + PI.toFloat()) + 1f) / 2f)
                    drawCircle(
                        color = primaryGlow.copy(alpha = 0.45f * (1f - waveScale1)),
                        radius = baseRadius * (1.25f + 0.55f * waveScale1),
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    if (status == AssistantStatus.SPEAKING) {
                        drawCircle(
                            color = JarvisElectricBlue.copy(alpha = 0.4f * (1f - waveScale2)),
                            radius = baseRadius * (1.25f + 0.55f * waveScale2),
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                }

                // Segmented rotating HUD outer arcs
                val outerArcRadius = baseRadius * 1.46f
                val arcTopLeft = Offset(center.x - outerArcRadius, center.y - outerArcRadius)
                val arcSize = Size(outerArcRadius * 2f, outerArcRadius * 2f)
                for (i in 0 until 3) {
                    drawArc(
                        color = primaryGlow.copy(alpha = 0.72f),
                        startAngle = rotationAngle + i * 120f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Counter-rotating inner tech ring
                val innerArcRadius = baseRadius * 1.18f
                val innerTopLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius)
                val innerSize = Size(innerArcRadius * 2f, innerArcRadius * 2f)
                for (i in 0 until 4) {
                    drawArc(
                        color = JarvisElectricBlue.copy(alpha = 0.85f),
                        startAngle = -rotationAngle * 1.4f + i * 90f,
                        sweepAngle = 45f,
                        useCenter = false,
                        topLeft = innerTopLeft,
                        size = innerSize,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Core reactor sphere
                val coreRadius = baseRadius * (0.86f + 0.14f * pulsePhase)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            primaryGlow,
                            JarvisElectricBlue.copy(alpha = 0.85f),
                        ),
                        center = center,
                        radius = coreRadius,
                    ),
                    radius = coreRadius,
                    center = center,
                )
            }
        }

        Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium,
            color = primaryGlow,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("jarvis_status_text"),
        )

        AnimatedVisibility(visible = partialTranscript.isNotBlank()) {
            Text(
                text = "\"$partialTranscript\"",
                style = MaterialTheme.typography.bodyMedium,
                color = JarvisTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
            )
        }

        AnimatedVisibility(visible = activeTimer != null) {
            if (activeTimer != null) {
                val mins = activeTimer.remainingSeconds / 60
                val secs = activeTimer.remainingSeconds % 60
                val formatted = String.format("%02d:%02d", mins, secs)
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = JarvisSurface.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("active_timer_pill"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Active Timer",
                            tint = JarvisCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Timer: $formatted",
                            style = MaterialTheme.typography.labelMedium,
                            color = JarvisCyanSoft,
                        )
                        IconButton(
                            onClick = onCancelTimer,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("cancel_timer_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Timer band karein",
                                tint = JarvisTextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
