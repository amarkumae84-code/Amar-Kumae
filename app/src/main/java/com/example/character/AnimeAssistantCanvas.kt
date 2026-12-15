package com.example.character

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.settings.CharacterVisualPreset
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun AnimeAssistantCanvas(
    state: CharacterState,
    mouthOpenness: Float,
    mouthWidthFactor: Float,
    preset: CharacterVisualPreset,
    motionIntensity: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "character_motion")
    val breathPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breath_phase"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    // Natural eye blinking coroutine
    var blinkProgress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state) {
        if (state == CharacterState.OFFLINE) {
            blinkProgress = 0.85f
            return@LaunchedEffect
        }
        blinkProgress = 0f
        while (true) {
            delay(2800L)
            blinkProgress = 1f
            delay(115L)
            blinkProgress = 0f
            if ((System.currentTimeMillis() % 3L) == 0L) {
                delay(140L)
                blinkProgress = 1f
                delay(90L)
                blinkProgress = 0f
            }
        }
    }

    val baseAccent = when (preset) {
        CharacterVisualPreset.AURORA_CYAN -> CyberCyan
        CharacterVisualPreset.NEBULA_VIOLET -> NeuralViolet
        CharacterVisualPreset.EMERALD_PULSE -> AuroraMint
    }
    val stateAccent by animateColorAsState(
        targetValue = when (state) {
            CharacterState.IDLE -> baseAccent
            CharacterState.LISTENING -> AuroraMint
            CharacterState.THINKING -> NeuralViolet
            CharacterState.SPEAKING -> baseAccent
            CharacterState.HAPPY -> SignalAmber
            CharacterState.WAITING -> baseAccent.copy(alpha = 0.7f)
            CharacterState.ERROR -> SignalCoral
            CharacterState.OFFLINE -> Color(0xFF64748B)
        },
        label = "state_accent"
    )

    val hairMain = when (preset) {
        CharacterVisualPreset.AURORA_CYAN -> Color(0xFF1D2E5C)
        CharacterVisualPreset.NEBULA_VIOLET -> Color(0xFF2D1E4F)
        CharacterVisualPreset.EMERALD_PULSE -> Color(0xFF12363B)
    }
    val hairHighlight = stateAccent.copy(alpha = 0.55f)
    val skinTone = Color(0xFFFFE5D9)
    val skinShadow = Color(0xFFF3C6B6)
    val outfitDark = Color(0xFF0E172A)
    val surfaceColor = MaterialTheme.colorScheme.surface

    val bobOffset = sin(breathPhase) * 6f * motionIntensity
    val headTilt = when (state) {
        CharacterState.LISTENING -> 4.5f + sin(breathPhase) * 1.5f
        CharacterState.THINKING -> -5.0f + cos(breathPhase) * 1.4f
        CharacterState.SPEAKING -> sin(breathPhase * 2f) * 2.0f
        CharacterState.HAPPY -> sin(breathPhase * 2f) * 3.0f
        CharacterState.OFFLINE -> -6.0f
        CharacterState.ERROR -> sin(breathPhase * 6f) * 2.2f
        else -> sin(breathPhase) * 1.2f
    } * motionIntensity

    Box(
        modifier = modifier.semantics {
            contentDescription = "JARVIS AI animated 2D anime assistant in ${state.displayLabel} state"
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.44f + bobOffset
            val unit = minOf(w, h) / 300f

            // Ambient neural backdrop glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        stateAccent.copy(alpha = 0.24f * pulse),
                        surfaceColor.copy(alpha = 0.0f)
                    ),
                    center = Offset(cx, cy),
                    radius = 165f * unit
                ),
                radius = 165f * unit,
                center = Offset(cx, cy)
            )

            // Outer holographic ring(s)
            rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                drawArc(
                    color = stateAccent.copy(alpha = if (state == CharacterState.OFFLINE) 0.2f else 0.55f),
                    startAngle = 12f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - 122f * unit, cy - 122f * unit),
                    size = Size(244f * unit, 244f * unit),
                    style = Stroke(width = 3f * unit, cap = StrokeCap.Round)
                )
                drawArc(
                    color = stateAccent.copy(alpha = 0.35f),
                    startAngle = 195f,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = Offset(cx - 122f * unit, cy - 122f * unit),
                    size = Size(244f * unit, 244f * unit),
                    style = Stroke(width = 2.2f * unit, cap = StrokeCap.Round)
                )
            }

            if (state == CharacterState.THINKING) {
                rotate(degrees = -orbitAngle * 1.8f, pivot = Offset(cx, cy)) {
                    for (i in 0..2) {
                        val angleRad = (i * 120.0) * PI / 180.0
                        val ox = cx + cos(angleRad).toFloat() * 112f * unit
                        val oy = cy + sin(angleRad).toFloat() * 112f * unit
                        drawCircle(color = stateAccent, radius = 5.5f * unit, center = Offset(ox, oy))
                    }
                }
            }

            if (state == CharacterState.LISTENING) {
                drawCircle(
                    color = AuroraMint.copy(alpha = 0.28f * (1f - pulse * 0.5f)),
                    radius = (118f + pulse * 24f) * unit,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f * unit)
                )
            }

            // Shoulders / Futuristic Collar Jacket
            val torsoPath = Path().apply {
                moveTo(cx - 72f * unit, h * 0.98f)
                quadraticTo(cx - 64f * unit, cy + 72f * unit, cx - 22f * unit, cy + 62f * unit)
                lineTo(cx + 22f * unit, cy + 62f * unit)
                quadraticTo(cx + 64f * unit, cy + 72f * unit, cx + 72f * unit, h * 0.98f)
                close()
            }
            drawPath(torsoPath, color = outfitDark)
            drawPath(
                torsoPath,
                color = stateAccent.copy(alpha = 0.6f),
                style = Stroke(width = 2.2f * unit)
            )
            // Collar glowing V-emblem
            drawLine(
                color = stateAccent,
                start = Offset(cx - 22f * unit, cy + 70f * unit),
                end = Offset(cx, cy + 102f * unit),
                strokeWidth = 3f * unit,
                cap = StrokeCap.Round
            )
            drawLine(
                color = stateAccent,
                start = Offset(cx + 22f * unit, cy + 70f * unit),
                end = Offset(cx, cy + 102f * unit),
                strokeWidth = 3f * unit,
                cap = StrokeCap.Round
            )

            rotate(degrees = headTilt, pivot = Offset(cx, cy + 45f * unit)) {
                // Back hair layer
                val backHair = Path().apply {
                    moveTo(cx - 68f * unit, cy - 10f * unit)
                    quadraticTo(cx - 82f * unit, cy + 62f * unit, cx - 56f * unit, cy + 108f * unit)
                    quadraticTo(cx, cy + 92f * unit, cx + 56f * unit, cy + 108f * unit)
                    quadraticTo(cx + 82f * unit, cy + 62f * unit, cx + 68f * unit, cy - 10f * unit)
                    quadraticTo(cx + 62f * unit, cy - 86f * unit, cx, cy - 88f * unit)
                    quadraticTo(cx - 62f * unit, cy - 86f * unit, cx - 68f * unit, cy - 10f * unit)
                    close()
                }
                drawPath(backHair, color = hairMain)

                // Neck
                drawRoundRect(
                    color = skinShadow,
                    topLeft = Offset(cx - 13f * unit, cy + 36f * unit),
                    size = Size(26f * unit, 32f * unit),
                    cornerRadius = CornerRadius(10f * unit, 10f * unit)
                )

                // Face silhouette
                val facePath = Path().apply {
                    moveTo(cx - 46f * unit, cy - 22f * unit)
                    quadraticTo(cx - 48f * unit, cy + 22f * unit, cx - 22f * unit, cy + 40f * unit)
                    quadraticTo(cx, cy + 50f * unit, cx + 22f * unit, cy + 40f * unit)
                    quadraticTo(cx + 48f * unit, cy + 22f * unit, cx + 46f * unit, cy - 22f * unit)
                    quadraticTo(cx + 42f * unit, cy - 64f * unit, cx, cy - 64f * unit)
                    quadraticTo(cx - 42f * unit, cy - 64f * unit, cx - 46f * unit, cy - 22f * unit)
                    close()
                }
                drawPath(facePath, color = skinTone)

                // Soft cheek blush
                val blushAlpha = if (state == CharacterState.HAPPY) 0.36f else 0.18f
                drawOval(
                    color = Color(0xFFFF7B9C).copy(alpha = blushAlpha),
                    topLeft = Offset(cx - 34f * unit, cy + 8f * unit),
                    size = Size(16f * unit, 8f * unit)
                )
                drawOval(
                    color = Color(0xFFFF7B9C).copy(alpha = blushAlpha),
                    topLeft = Offset(cx + 18f * unit, cy + 8f * unit),
                    size = Size(16f * unit, 8f * unit)
                )

                // Futuristic neural headset ear-pads
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(cx - 56f * unit, cy - 16f * unit),
                    size = Size(14f * unit, 30f * unit),
                    cornerRadius = CornerRadius(7f * unit, 7f * unit)
                )
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(cx + 42f * unit, cy - 16f * unit),
                    size = Size(14f * unit, 30f * unit),
                    cornerRadius = CornerRadius(7f * unit, 7f * unit)
                )
                drawCircle(
                    color = stateAccent,
                    radius = 4f * unit,
                    center = Offset(cx - 49f * unit, cy - 1f * unit)
                )
                drawCircle(
                    color = stateAccent,
                    radius = 4f * unit,
                    center = Offset(cx + 49f * unit, cy - 1f * unit)
                )

                // Eyes (left and right)
                val eyeHeight = (18f * (1f - blinkProgress * 0.9f)).coerceAtLeast(2.2f) * unit
                val eyeY = cy - 4f * unit
                val leftEyeX = cx - 21f * unit
                val rightEyeX = cx + 21f * unit

                listOf(leftEyeX, rightEyeX).forEach { ex ->
                    if (state == CharacterState.HAPPY) {
                        // Happy smiling crescent eyes
                        drawArc(
                            color = Color(0xFF1E293B),
                            startAngle = 190f,
                            sweepAngle = 160f,
                            useCenter = false,
                            topLeft = Offset(ex - 11f * unit, eyeY - 6f * unit),
                            size = Size(22f * unit, 14f * unit),
                            style = Stroke(width = 3.2f * unit, cap = StrokeCap.Round)
                        )
                    } else if (blinkProgress > 0.65f) {
                        drawLine(
                            color = Color(0xFF1E293B),
                            start = Offset(ex - 11f * unit, eyeY),
                            end = Offset(ex + 11f * unit, eyeY),
                            strokeWidth = 3f * unit,
                            cap = StrokeCap.Round
                        )
                    } else {
                        // Sclera
                        drawOval(
                            color = Color.White,
                            topLeft = Offset(ex - 11.5f * unit, eyeY - eyeHeight / 2f),
                            size = Size(23f * unit, eyeHeight)
                        )
                        // Iris
                        val irisHeight = (eyeHeight * 0.88f).coerceAtLeast(2f * unit)
                        drawOval(
                            brush = Brush.verticalGradient(
                                colors = listOf(hairMain, stateAccent)
                            ),
                            topLeft = Offset(ex - 7.5f * unit, eyeY - irisHeight / 2f),
                            size = Size(15f * unit, irisHeight)
                        )
                        // Pupil
                        drawCircle(
                            color = Color(0xFF0A0F1E),
                            radius = (3.4f * (1f - blinkProgress * 0.6f)) * unit,
                            center = Offset(ex, eyeY + 1f * unit)
                        )
                        // Specular anime highlights
                        drawCircle(
                            color = Color.White,
                            radius = 2.6f * unit,
                            center = Offset(ex - 3.2f * unit, eyeY - 3.2f * unit)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f),
                            radius = 1.4f * unit,
                            center = Offset(ex + 3f * unit, eyeY + 2.8f * unit)
                        )
                        // Upper lash arc
                        drawArc(
                            color = Color(0xFF0F172A),
                            startAngle = 195f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(ex - 12.5f * unit, eyeY - eyeHeight / 2f - 1.5f * unit),
                            size = Size(25f * unit, eyeHeight * 0.8f),
                            style = Stroke(width = 3.2f * unit, cap = StrokeCap.Round)
                        )
                    }
                }

                // Expressive Eyebrows
                val browOffsetY = when (state) {
                    CharacterState.LISTENING, CharacterState.HAPPY -> -2.5f * unit
                    CharacterState.THINKING -> -1.5f * unit
                    CharacterState.ERROR -> 2.5f * unit
                    else -> 0f
                }
                val browTilt = if (state == CharacterState.ERROR) 3.5f * unit else 0f
                drawLine(
                    color = hairMain,
                    start = Offset(leftEyeX - 10f * unit, eyeY - 15f * unit + browOffsetY),
                    end = Offset(leftEyeX + 10f * unit, eyeY - 16f * unit + browOffsetY + browTilt),
                    strokeWidth = 2.5f * unit,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = hairMain,
                    start = Offset(rightEyeX - 10f * unit, eyeY - 16f * unit + browOffsetY + browTilt),
                    end = Offset(rightEyeX + 10f * unit, eyeY - 15f * unit + browOffsetY),
                    strokeWidth = 2.5f * unit,
                    cap = StrokeCap.Round
                )

                // Subtle nose dot
                drawCircle(
                    color = skinShadow,
                    radius = 1.3f * unit,
                    center = Offset(cx, cy + 12f * unit)
                )

                // Lip-synced Animated Mouth
                val mouthY = cy + 25f * unit
                val openAmount = if (state == CharacterState.SPEAKING) mouthOpenness else 0f
                if (openAmount > 0.08f) {
                    val mw = 14f * mouthWidthFactor * unit
                    val mh = (4f + openAmount * 12f) * unit
                    drawOval(
                        color = Color(0xFF9F1239),
                        topLeft = Offset(cx - mw / 2f, mouthY - mh / 2f),
                        size = Size(mw, mh)
                    )
                    drawOval(
                        color = Color(0xFFFB7185),
                        topLeft = Offset(cx - mw * 0.35f, mouthY),
                        size = Size(mw * 0.7f, mh * 0.42f)
                    )
                } else {
                    when (state) {
                        CharacterState.HAPPY -> {
                            drawArc(
                                color = Color(0xFFB91C1C),
                                startAngle = 15f,
                                sweepAngle = 150f,
                                useCenter = false,
                                topLeft = Offset(cx - 10f * unit, mouthY - 5f * unit),
                                size = Size(20f * unit, 10f * unit),
                                style = Stroke(width = 2.6f * unit, cap = StrokeCap.Round)
                            )
                        }
                        CharacterState.ERROR -> {
                            drawArc(
                                color = Color(0xFF7F1D1D),
                                startAngle = 200f,
                                sweepAngle = 140f,
                                useCenter = false,
                                topLeft = Offset(cx - 8f * unit, mouthY - 1f * unit),
                                size = Size(16f * unit, 8f * unit),
                                style = Stroke(width = 2.4f * unit, cap = StrokeCap.Round)
                            )
                        }
                        else -> {
                            drawArc(
                                color = Color(0xFF9D174D),
                                startAngle = 20f,
                                sweepAngle = 140f,
                                useCenter = false,
                                topLeft = Offset(cx - 7f * unit, mouthY - 3.5f * unit),
                                size = Size(14f * unit, 7f * unit),
                                style = Stroke(width = 2.3f * unit, cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // Front Anime Bangs & Side Locks
                val bangsPath = Path().apply {
                    moveTo(cx - 48f * unit, cy - 26f * unit)
                    quadraticTo(cx - 42f * unit, cy - 78f * unit, cx, cy - 82f * unit)
                    quadraticTo(cx + 42f * unit, cy - 78f * unit, cx + 48f * unit, cy - 26f * unit)
                    lineTo(cx + 38f * unit, cy - 12f * unit)
                    lineTo(cx + 26f * unit, cy - 34f * unit)
                    lineTo(cx + 12f * unit, cy - 14f * unit)
                    lineTo(cx, cy - 36f * unit)
                    lineTo(cx - 14f * unit, cy - 12f * unit)
                    lineTo(cx - 28f * unit, cy - 34f * unit)
                    lineTo(cx - 38f * unit, cy - 14f * unit)
                    close()
                }
                drawPath(bangsPath, color = hairMain)

                // Hair highlight & neural pin
                drawArc(
                    color = hairHighlight,
                    startAngle = 215f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - 34f * unit, cy - 72f * unit),
                    size = Size(68f * unit, 32f * unit),
                    style = Stroke(width = 3f * unit, cap = StrokeCap.Round)
                )
                drawRoundRect(
                    color = stateAccent,
                    topLeft = Offset(cx + 20f * unit, cy - 42f * unit),
                    size = Size(14f * unit, 4f * unit),
                    cornerRadius = CornerRadius(2f * unit, 2f * unit)
                )
            }
        }
    }
}
