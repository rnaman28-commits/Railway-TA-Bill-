package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.AppBackgroundStyle
import com.example.ui.theme.railPalette

/**
 * Lightweight, zero-bitmap full-app background canvas harmonized with the active
 * Material 3 color scheme, Railway theme palette, and Light/Dark appearance.
 */
@Composable
fun AppBackgroundLayer(
    style: AppBackgroundStyle,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = MaterialTheme.railPalette
    val isDark = colorScheme.background.luminance() < 0.4f

    when (style) {
        AppBackgroundStyle.PLAIN -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(colorScheme.background)
            )
        }

        AppBackgroundStyle.SOFT_GRADIENT -> {
            val topTint = if (isDark) {
                palette.brandPrimary.copy(alpha = 0.85f)
            } else {
                colorScheme.primaryContainer.copy(alpha = 0.52f)
            }
            val midTint = if (isDark) {
                colorScheme.background
            } else {
                colorScheme.background
            }
            val bottomTint = if (isDark) {
                palette.brandMid.copy(alpha = 0.42f)
            } else {
                colorScheme.secondaryContainer.copy(alpha = 0.45f)
            }
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(topTint, midTint, bottomTint)
                        )
                    )
            )
        }

        AppBackgroundStyle.RAIL_TRACKS -> {
            val baseStart = if (isDark) palette.brandDeep else colorScheme.primaryContainer.copy(alpha = 0.38f)
            val baseEnd = if (isDark) palette.brandPrimary else colorScheme.background
            val railColor = if (isDark) {
                palette.brandAccent.copy(alpha = 0.12f)
            } else {
                palette.brandPrimary.copy(alpha = 0.10f)
            }
            val glowColor = if (isDark) {
                palette.brandAccent.copy(alpha = 0.10f)
            } else {
                palette.brandMid.copy(alpha = 0.08f)
            }

            Canvas(
                modifier = modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(colors = listOf(baseStart, colorScheme.background, baseEnd)))
            ) {
                val w = size.width
                val h = size.height

                // Soft atmospheric glow at top-right corner
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.14f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.88f, h * 0.14f)
                )

                // Sweeping twin railway tracks across the canvas
                val trackStroke = Stroke(width = 3.2f, cap = StrokeCap.Round)
                val sleeperStroke = Stroke(width = 2.0f, cap = StrokeCap.Round)

                val track1 = Path().apply {
                    moveTo(-w * 0.1f, h * 0.72f)
                    cubicTo(w * 0.25f, h * 0.52f, w * 0.68f, h * 0.36f, w * 1.15f, h * 0.12f)
                }
                val track2 = Path().apply {
                    moveTo(-w * 0.1f, h * 0.76f)
                    cubicTo(w * 0.25f, h * 0.56f, w * 0.68f, h * 0.40f, w * 1.15f, h * 0.16f)
                }
                drawPath(track1, color = railColor, style = trackStroke)
                drawPath(track2, color = railColor, style = trackStroke)

                // Subtle sleepers connecting the rails
                val steps = 20
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = (-0.08f + 1.2f * t) * w
                    val yTop = (0.72f - 0.60f * t - 0.04f * kotlin.math.sin(t * kotlin.math.PI).toFloat()) * h
                    drawLine(
                        color = railColor.copy(alpha = railColor.alpha * 0.7f),
                        start = Offset(x - 5f, yTop - 4f),
                        end = Offset(x + 9f, yTop + h * 0.036f),
                        strokeWidth = sleeperStroke.width
                    )
                }

                // Secondary subtle lower parallel curve
                val lowerTrack = Path().apply {
                    moveTo(-w * 0.05f, h * 0.96f)
                    quadraticTo(w * 0.45f, h * 0.80f, w * 1.08f, h * 0.66f)
                }
                drawPath(lowerTrack, color = railColor.copy(alpha = railColor.alpha * 0.65f), style = Stroke(width = 2.2f))
            }
        }

        AppBackgroundStyle.SUNSET_AURORA -> {
            val baseColor = if (isDark) palette.brandDeep else colorScheme.background
            val glow1 = if (isDark) palette.brandAccent.copy(alpha = 0.20f) else palette.brandAccent.copy(alpha = 0.34f)
            val glow2 = if (isDark) palette.brandMid.copy(alpha = 0.48f) else colorScheme.primaryContainer.copy(alpha = 0.62f)
            val glow3 = if (isDark) colorScheme.tertiary.copy(alpha = 0.22f) else colorScheme.tertiaryContainer.copy(alpha = 0.55f)

            Canvas(
                modifier = modifier
                    .fillMaxSize()
                    .background(baseColor)
            ) {
                val w = size.width
                val h = size.height

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow1, Color.Transparent),
                        center = Offset(w * 0.16f, h * 0.14f),
                        radius = w * 0.85f
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.16f, h * 0.14f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow2, Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.38f),
                        radius = w * 0.80f
                    ),
                    radius = w * 0.80f,
                    center = Offset(w * 0.92f, h * 0.38f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow3, Color.Transparent),
                        center = Offset(w * 0.32f, h * 0.88f),
                        radius = w * 0.78f
                    ),
                    radius = w * 0.78f,
                    center = Offset(w * 0.32f, h * 0.88f)
                )
            }
        }

        AppBackgroundStyle.BLUEPRINT_GRID -> {
            val baseStart = if (isDark) Color(0xFF06162B) else Color(0xFFEEF4FC)
            val baseEnd = if (isDark) palette.brandPrimary else colorScheme.background
            val lineColor = if (isDark) {
                palette.brandAccent.copy(alpha = 0.08f)
            } else {
                palette.brandPrimary.copy(alpha = 0.07f)
            }
            val arcColor = if (isDark) {
                palette.brandAccent.copy(alpha = 0.11f)
            } else {
                palette.brandMid.copy(alpha = 0.09f)
            }

            Canvas(
                modifier = modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(colors = listOf(baseStart, baseEnd)))
            ) {
                val stepPx = 42f * density.coerceAtLeast(1f)
                var x = 0f
                while (x <= size.width) {
                    drawLine(
                        color = lineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    x += stepPx
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += stepPx
                }
                // Faint engineering compass arcs at top-right and bottom-left
                drawCircle(
                    color = arcColor,
                    radius = size.width * 0.48f,
                    center = Offset(size.width * 0.96f, size.height * 0.08f),
                    style = Stroke(width = 2.2f)
                )
                drawCircle(
                    color = arcColor.copy(alpha = arcColor.alpha * 0.7f),
                    radius = size.width * 0.34f,
                    center = Offset(size.width * 0.96f, size.height * 0.08f),
                    style = Stroke(width = 1.4f)
                )
                drawCircle(
                    color = arcColor.copy(alpha = arcColor.alpha * 0.75f),
                    radius = size.width * 0.42f,
                    center = Offset(size.width * 0.02f, size.height * 0.96f),
                    style = Stroke(width = 2f)
                )
            }
        }
    }
}
