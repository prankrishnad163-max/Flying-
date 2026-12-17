package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.domain.FocusTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FocusThemeBackdrop(
    theme: FocusTheme,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "theme_backdrop")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "backdrop_phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        when (theme) {
            FocusTheme.CALM_DARK -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF0B0E14), Color(0xFF131823), Color(0xFF0B0E14))
                    )
                )
                val r = (w * 0.7f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x28F59E0B), Color.Transparent),
                        center = Offset(w * (0.5f + 0.08f * cos(phase)), h * 0.25f),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(w * (0.5f + 0.08f * cos(phase)), h * 0.25f)
                )
            }
            FocusTheme.LOFI_NIGHT_DESK -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF140E1A), Color(0xFF211622), Color(0xFF0D0A10))
                    )
                )
                // Warm desk lamp cone
                val r = (w * 0.75f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x3BFBBF24), Color.Transparent),
                        center = Offset(w * 0.22f, h * 0.22f),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(w * 0.22f, h * 0.22f)
                )
                // Subtle rain streaks
                for (i in 0..14) {
                    val x = (w / 15f) * i + (sin(phase + i) * 10f)
                    val yStart = ((phase * 80f + i * 95f) % h)
                    drawLine(
                        color = Color(0x2293C5FD),
                        start = Offset(x, yStart),
                        end = Offset(x - 6f, yStart + 28f),
                        strokeWidth = 2f
                    )
                }
            }
            FocusTheme.FOREST_MIST -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF071612), Color(0xFF0C241D), Color(0xFF081410))
                    )
                )
                val r = (w * 0.8f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x3034D399), Color.Transparent),
                        center = Offset(w * (0.5f + 0.12f * sin(phase)), h * 0.35f),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(w * (0.5f + 0.12f * sin(phase)), h * 0.35f)
                )
            }
            FocusTheme.SPACE_AURORA -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF060919), Color(0xFF0E1535), Color(0xFF050814))
                    )
                )
                val r1 = (w * 0.7f).coerceAtLeast(1f)
                val r2 = (w * 0.65f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x32818CF8), Color.Transparent),
                        center = Offset(w * 0.7f, h * 0.22f),
                        radius = r1
                    ),
                    radius = r1,
                    center = Offset(w * 0.7f, h * 0.22f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x2834D399), Color.Transparent),
                        center = Offset(w * (0.3f + 0.15f * cos(phase)), h * 0.45f),
                        radius = r2
                    ),
                    radius = r2,
                    center = Offset(w * (0.3f + 0.15f * cos(phase)), h * 0.45f)
                )
                for (i in 0..22) {
                    val sx = ((i * 137) % 100) / 100f * w
                    val sy = ((i * 251) % 100) / 100f * h
                    val twinkle = 0.3f + 0.5f * ((sin(phase * 2f + i) + 1f) / 2f)
                    drawCircle(Color.White.copy(alpha = twinkle), radius = 2.2f, center = Offset(sx, sy))
                }
            }
        }
    }
}
