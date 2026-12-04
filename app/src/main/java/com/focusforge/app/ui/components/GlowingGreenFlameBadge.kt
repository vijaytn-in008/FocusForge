package com.focusforge.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.focusforge.app.util.StreakMilestoneHelper

/**
 * Custom Canvas emerald-green glowing flame badge with distinct geometry per milestone tier:
 * - 0d: Dimmed unlit ember outline
 * - 1–6d: Emerald Spark (single flame + orbiting spark)
 * - 7–29d: Twin Blaze (dual-tongue emerald flame)
 * - 30–99d: Verdant Mastery (diamond shield halo + radiant emerald flame)
 * - 100+d: Century Crown (3-point crown + electric emerald-gold flame)
 */
@Composable
fun GlowingGreenFlameBadge(
    days: Int,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val milestone = StreakMilestoneHelper.resolve(days)
    val transition = rememberInfiniteTransition(label = "greenFlamePulse")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flameGlowScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            // Ambient emerald radial glow
            if (days > 0) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            milestone.accentColor.copy(alpha = 0.48f),
                            milestone.secondaryColor.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy * 1.04f),
                        radius = (w * 0.52f) * pulse
                    ),
                    radius = (w * 0.52f) * pulse,
                    center = Offset(cx, cy * 1.04f)
                )
            }

            // Tier 30–99d: Diamond crest frame behind flame
            if (days in 30..99) {
                val diamond = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.90f, cy)
                    lineTo(cx, h * 0.92f)
                    lineTo(w * 0.10f, cy)
                    close()
                }
                drawPath(
                    path = diamond,
                    color = milestone.secondaryColor.copy(alpha = 0.55f),
                    style = Stroke(width = w * 0.035f, join = StrokeJoin.Round)
                )
            }

            // Tier 100–364d (Level 4): Century Crown — single halo + 3-point crown
            if (days in 100..364) {
                drawCircle(
                    color = Color(0xFFA3E635).copy(alpha = 0.55f),
                    radius = w * 0.44f,
                    center = Offset(cx, cy),
                    style = Stroke(width = w * 0.03f)
                )
                val crown = Path().apply {
                    moveTo(w * 0.30f, h * 0.22f)
                    lineTo(w * 0.35f, h * 0.08f)
                    lineTo(w * 0.44f, h * 0.16f)
                    lineTo(cx, h * 0.04f)
                    lineTo(w * 0.56f, h * 0.16f)
                    lineTo(w * 0.65f, h * 0.08f)
                    lineTo(w * 0.70f, h * 0.22f)
                    close()
                }
                drawPath(
                    path = crown,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFA3E635), Color(0xFF10B981))
                    )
                )
            }

            // Tier 365+d (Level 5): Eternal Vanguard — double orbital rings + 8-point starburst + 5-point royal crown
            if (days >= 365) {
                val vanguardStar = Path().apply {
                    val outerR = w * 0.47f
                    val innerR = w * 0.34f
                    for (i in 0 until 16) {
                        val angle = Math.toRadians((i * 22.5 - 90))
                        val r = if (i % 2 == 0) outerR else innerR
                        val x = cx + (r * kotlin.math.cos(angle)).toFloat()
                        val y = cy + (r * kotlin.math.sin(angle)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(
                    path = vanguardStar,
                    color = Color(0xFFFACC15).copy(alpha = 0.28f),
                    style = Stroke(width = w * 0.024f, join = StrokeJoin.Round)
                )
                drawCircle(
                    color = Color(0xFFFACC15).copy(alpha = 0.72f),
                    radius = w * 0.42f,
                    center = Offset(cx, cy),
                    style = Stroke(width = w * 0.032f)
                )
                drawCircle(
                    color = Color(0xFF34D399).copy(alpha = 0.55f),
                    radius = w * 0.36f,
                    center = Offset(cx, cy),
                    style = Stroke(width = w * 0.02f)
                )
                val sovereignCrown = Path().apply {
                    moveTo(w * 0.26f, h * 0.23f)
                    lineTo(w * 0.28f, h * 0.09f)
                    lineTo(w * 0.37f, h * 0.16f)
                    lineTo(w * 0.43f, h * 0.05f)
                    lineTo(cx, h * 0.14f)
                    lineTo(w * 0.57f, h * 0.05f)
                    lineTo(w * 0.63f, h * 0.16f)
                    lineTo(w * 0.72f, h * 0.09f)
                    lineTo(w * 0.74f, h * 0.23f)
                    close()
                }
                drawPath(
                    path = sovereignCrown,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFDE047), Color(0xFFF59E0B))
                    )
                )
            }

            // Main outer flame path
            val topY = if (days >= 100) h * 0.24f else h * 0.14f
            val botY = h * 0.86f
            val outerFlame = Path().apply {
                moveTo(cx, topY)
                cubicTo(
                    w * 0.74f, h * 0.34f,
                    w * 0.80f, h * 0.64f,
                    cx, botY
                )
                cubicTo(
                    w * 0.20f, h * 0.64f,
                    w * 0.26f, h * 0.34f,
                    cx, topY
                )
                close()
            }

            if (days == 0) {
                drawPath(
                    path = outerFlame,
                    color = milestone.accentColor.copy(alpha = 0.45f),
                    style = Stroke(width = w * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            } else {
                drawPath(
                    path = outerFlame,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            milestone.secondaryColor,
                            milestone.accentColor,
                            Color(0xFF047857)
                        )
                    )
                )

                // Tier 7–29d: Twin secondary flame tongue
                if (days in 7..29) {
                    val twinTongue = Path().apply {
                        moveTo(w * 0.66f, h * 0.24f)
                        cubicTo(w * 0.82f, h * 0.44f, w * 0.78f, h * 0.70f, cx, botY * 0.96f)
                        cubicTo(w * 0.60f, h * 0.66f, w * 0.58f, h * 0.42f, w * 0.66f, h * 0.24f)
                        close()
                    }
                    drawPath(
                        path = twinTongue,
                        color = Color(0xFF6EE7B7).copy(alpha = 0.65f)
                    )
                }

                // Inner luminous mint-white core
                val innerFlame = Path().apply {
                    moveTo(cx, topY + (botY - topY) * 0.32f)
                    cubicTo(
                        w * 0.62f, h * 0.50f,
                        w * 0.64f, h * 0.72f,
                        cx, botY * 0.94f
                    )
                    cubicTo(
                        w * 0.36f, h * 0.72f,
                        w * 0.38f, h * 0.50f,
                        cx, topY + (botY - topY) * 0.32f
                    )
                    close()
                }
                drawPath(
                    path = innerFlame,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFECFDF5), Color(0xFF6EE7B7))
                    )
                )

                // Tier 1–6d: Spark dot
                if (days in 1..6) {
                    drawCircle(
                        color = Color(0xFFA7F3D0),
                        radius = w * 0.055f,
                        center = Offset(w * 0.76f, h * 0.26f)
                    )
                }
            }
        }
    }
}

/**
 * Custom geometric emblem for Real Focus-Hour Badges (5h..10,000h) with distinct tier shapes:
 * - 5h–25h: Hexagonal Emerald Crest
 * - 50h–100h: Double-Ringed Shield Emblem
 * - 1,000h–10,000h: Crowned Vanguard Star Emblem
 */
@Composable
fun FocusHourBadgeEmblem(
    hoursRequired: Int,
    earned: Boolean,
    accentColor: Color,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val activeStroke = if (earned) accentColor else Color(0xFF64748B).copy(alpha = 0.45f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            if (earned) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = w * 0.52f
                    ),
                    radius = w * 0.52f,
                    center = Offset(cx, cy)
                )
            }

            when {
                hoursRequired >= 1000 -> {
                    // 8-point Vanguard Star
                    val star = Path().apply {
                        val outerR = w * 0.44f
                        val innerR = w * 0.22f
                        for (i in 0 until 8) {
                            val angle = Math.toRadians((i * 45 - 90).toDouble())
                            val r = if (i % 2 == 0) outerR else innerR
                            val x = cx + (r * kotlin.math.cos(angle)).toFloat()
                            val y = cy + (r * kotlin.math.sin(angle)).toFloat()
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    if (earned) {
                        drawPath(star, brush = Brush.verticalGradient(listOf(accentColor, Color(0xFF047857))))
                    } else {
                        drawPath(star, color = activeStroke, style = Stroke(width = w * 0.055f, join = StrokeJoin.Round))
                    }
                }
                hoursRequired >= 50 -> {
                    // Shield Crest
                    val shield = Path().apply {
                        moveTo(cx, h * 0.10f)
                        lineTo(w * 0.86f, h * 0.26f)
                        lineTo(w * 0.78f, h * 0.68f)
                        lineTo(cx, h * 0.92f)
                        lineTo(w * 0.22f, h * 0.68f)
                        lineTo(w * 0.14f, h * 0.26f)
                        close()
                    }
                    if (earned) {
                        drawPath(shield, brush = Brush.verticalGradient(listOf(accentColor, Color(0xFF065F46))))
                    } else {
                        drawPath(shield, color = activeStroke, style = Stroke(width = w * 0.055f, join = StrokeJoin.Round))
                    }
                }
                else -> {
                    // Hexagonal Crest
                    val hex = Path().apply {
                        val r = w * 0.42f
                        for (i in 0 until 6) {
                            val angle = Math.toRadians((i * 60 - 90).toDouble())
                            val x = cx + (r * kotlin.math.cos(angle)).toFloat()
                            val y = cy + (r * kotlin.math.sin(angle)).toFloat()
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    if (earned) {
                        drawPath(hex, brush = Brush.verticalGradient(listOf(accentColor, Color(0xFF047857))))
                    } else {
                        drawPath(hex, color = activeStroke, style = Stroke(width = w * 0.055f, join = StrokeJoin.Round))
                    }
                }
            }
        }
        androidx.compose.material3.Text(
            text = when {
                hoursRequired >= 10000 -> "10K"
                hoursRequired >= 1000 -> "1K"
                else -> "${hoursRequired}h"
            },
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            color = if (earned) Color.White else activeStroke
        )
    }
}
