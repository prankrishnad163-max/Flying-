package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.RegaMood
import com.example.ui.theme.CoralRose
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SoftIndigo
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberBright

/**
 * Animated Compose vector Focus Companion ("Rega") supporting 5 moods
 * and locally unlocked Coin Badges/Hats.
 */
@Composable
fun RegaMascot(
    mood: RegaMood,
    badgeName: String = "Scholar",
    size: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "rega_anim")
    val floatOffset by transition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rega_bob"
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rega_glow"
    )

    val auraColor = when (mood) {
        RegaMood.IDLE -> WarmAmber
        RegaMood.FOCUSED -> SoftIndigo
        RegaMood.CHEERING -> SageEmerald
        RegaMood.SLEEPY -> Color(0xFF64748B)
        RegaMood.WARNING -> CoralRose
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Rega study companion mascot feeling ${mood.name.lowercase()}" }
    ) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val cx = w / 2f
        val cy = h / 2f + floatOffset

        // Ambient aura
        drawCircle(
            color = auraColor.copy(alpha = glowAlpha),
            radius = w * 0.46f,
            center = Offset(cx, cy)
        )

        // Owl-inspired rounded study body
        val bodyColor = Color(0xFF1E2638)
        val bodyStroke = auraColor.copy(alpha = 0.85f)
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(w * 0.22f, h * 0.24f + floatOffset),
            size = Size(w * 0.56f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
        )
        drawRoundRect(
            color = bodyStroke,
            topLeft = Offset(w * 0.22f, h * 0.24f + floatOffset),
            size = Size(w * 0.56f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
            style = Stroke(width = w * 0.035f)
        )

        // Ears / tuft accents
        val leftEar = Path().apply {
            moveTo(w * 0.26f, h * 0.30f + floatOffset)
            lineTo(w * 0.20f, h * 0.17f + floatOffset)
            lineTo(w * 0.36f, h * 0.25f + floatOffset)
            close()
        }
        val rightEar = Path().apply {
            moveTo(w * 0.74f, h * 0.30f + floatOffset)
            lineTo(w * 0.80f, h * 0.17f + floatOffset)
            lineTo(w * 0.64f, h * 0.25f + floatOffset)
            close()
        }
        drawPath(leftEar, color = auraColor)
        drawPath(rightEar, color = auraColor)

        // Belly chest badge
        drawOval(
            color = Color(0xFF28334A),
            topLeft = Offset(w * 0.33f, h * 0.52f + floatOffset),
            size = Size(w * 0.34f, h * 0.24f)
        )

        // Hat / Crown badge overlay
        when (badgeName) {
            "Amber Crown" -> {
                val crown = Path().apply {
                    moveTo(w * 0.36f, h * 0.24f + floatOffset)
                    lineTo(w * 0.40f, h * 0.13f + floatOffset)
                    lineTo(w * 0.50f, h * 0.20f + floatOffset)
                    lineTo(w * 0.60f, h * 0.13f + floatOffset)
                    lineTo(w * 0.64f, h * 0.24f + floatOffset)
                    close()
                }
                drawPath(crown, color = WarmAmberBright)
            }
            "Topper Cap" -> {
                drawRect(
                    color = WarmAmber,
                    topLeft = Offset(w * 0.34f, h * 0.16f + floatOffset),
                    size = Size(w * 0.32f, h * 0.06f)
                )
                drawLine(
                    color = WarmAmberBright,
                    start = Offset(w * 0.64f, h * 0.18f + floatOffset),
                    end = Offset(w * 0.68f, h * 0.28f + floatOffset),
                    strokeWidth = w * 0.025f
                )
            }
            "Zen Halo" -> {
                drawOval(
                    color = SageEmerald,
                    topLeft = Offset(w * 0.33f, h * 0.11f + floatOffset),
                    size = Size(w * 0.34f, h * 0.07f),
                    style = Stroke(width = w * 0.025f)
                )
            }
        }

        // Eyes & expressions
        val eyeY = h * 0.42f + floatOffset
        val leftEyeX = w * 0.40f
        val rightEyeX = w * 0.60f
        when (mood) {
            RegaMood.SLEEPY -> {
                drawLine(WarmAmberBright, Offset(leftEyeX - w * 0.05f, eyeY), Offset(leftEyeX + w * 0.05f, eyeY), w * 0.03f, StrokeCap.Round)
                drawLine(WarmAmberBright, Offset(rightEyeX - w * 0.05f, eyeY), Offset(rightEyeX + w * 0.05f, eyeY), w * 0.03f, StrokeCap.Round)
            }
            RegaMood.CHEERING -> {
                drawArc(
                    color = SageEmerald,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(leftEyeX - w * 0.05f, eyeY - h * 0.04f),
                    size = Size(w * 0.10f, h * 0.08f),
                    style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = SageEmerald,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(rightEyeX - w * 0.05f, eyeY - h * 0.04f),
                    size = Size(w * 0.10f, h * 0.08f),
                    style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
                )
            }
            RegaMood.WARNING -> {
                drawCircle(CoralRose, w * 0.055f, Offset(leftEyeX, eyeY))
                drawCircle(CoralRose, w * 0.055f, Offset(rightEyeX, eyeY))
                drawCircle(Color(0xFF0B0E14), w * 0.025f, Offset(leftEyeX, eyeY))
                drawCircle(Color(0xFF0B0E14), w * 0.025f, Offset(rightEyeX, eyeY))
            }
            else -> {
                // Bright attentive eyes
                drawCircle(Color.White, w * 0.065f, Offset(leftEyeX, eyeY))
                drawCircle(Color.White, w * 0.065f, Offset(rightEyeX, eyeY))
                drawCircle(Color(0xFF0B0E14), w * 0.032f, Offset(leftEyeX, eyeY))
                drawCircle(Color(0xFF0B0E14), w * 0.032f, Offset(rightEyeX, eyeY))
                drawCircle(Color.White, w * 0.012f, Offset(leftEyeX - w * 0.015f, eyeY - h * 0.015f))
                drawCircle(Color.White, w * 0.012f, Offset(rightEyeX - w * 0.015f, eyeY - h * 0.015f))
                if (mood == RegaMood.FOCUSED) {
                    // Study glasses bridge
                    drawLine(WarmAmber, Offset(leftEyeX + w * 0.06f, eyeY), Offset(rightEyeX - w * 0.06f, eyeY), w * 0.022f)
                }
            }
        }

        // Cute amber beak
        val beak = Path().apply {
            moveTo(cx - w * 0.04f, h * 0.48f + floatOffset)
            lineTo(cx + w * 0.04f, h * 0.48f + floatOffset)
            lineTo(cx, h * 0.54f + floatOffset)
            close()
        }
        drawPath(beak, color = WarmAmberBright)

        // Sparkles when cheering
        if (mood == RegaMood.CHEERING) {
            drawCircle(WarmAmberBright, w * 0.022f, Offset(w * 0.14f, h * 0.25f))
            drawCircle(SageEmerald, w * 0.025f, Offset(w * 0.86f, h * 0.28f))
            drawCircle(WarmAmber, w * 0.018f, Offset(w * 0.82f, h * 0.72f))
        }
    }
}
