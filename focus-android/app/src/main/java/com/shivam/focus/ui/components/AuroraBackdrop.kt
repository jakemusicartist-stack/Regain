package com.shivam.focus.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.shivam.focus.ui.theme.FocusColors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Animated northern-lights aurora + subtle starfield backdrop for Focus Timer
 * and Hero cards. Reads animation state strictly inside Canvas draw phase.
 */
@Composable
fun AuroraFocusBackdrop(
    modifier: Modifier = Modifier,
    accent: Color = FocusColors.AccentPrimary
) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraPhase"
    )

    val stars = remember {
        val rng = Random(2026)
        List(36) {
            StarPoint(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat() * 0.65f,
                radius = 1.0f + rng.nextFloat() * 1.6f,
                alpha = 0.20f + rng.nextFloat() * 0.45f,
                twinkleOffset = rng.nextFloat() * 6.28f
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val p = phaseState.value

        // Subtle stars
        stars.forEach { st ->
            val twinkle = (0.55f + 0.45f * sin(p + st.twinkleOffset)).coerceIn(0.15f, 1f)
            drawCircle(
                color = Color.White.copy(alpha = st.alpha * twinkle),
                radius = st.radius,
                center = Offset(st.xFrac * w, st.yFrac * h)
            )
        }

        // Smooth Bezier primary aurora curtain
        val ribbon1 = buildSmoothAuroraPath(
            w = w,
            baseY = h * 0.25f,
            amp = h * 0.045f,
            bottomY = h * 0.64f,
            phase = p,
            freq = 0.52f
        )
        drawPath(
            path = ribbon1,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    accent.copy(alpha = 0.24f),
                    Color(0xFF10B981).copy(alpha = 0.14f),
                    Color.Transparent
                ),
                startY = h * 0.12f,
                endY = h * 0.66f
            )
        )

        // Smooth Bezier secondary curtain
        val ribbon2 = buildSmoothAuroraPath(
            w = w,
            baseY = h * 0.35f,
            amp = h * 0.036f,
            bottomY = h * 0.72f,
            phase = -p * 0.8f + 1.2f,
            freq = 0.68f
        )
        drawPath(
            path = ribbon2,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    accent.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                startY = h * 0.22f,
                endY = h * 0.72f
            )
        )
    }
}

private fun buildSmoothAuroraPath(
    w: Float,
    baseY: Float,
    amp: Float,
    bottomY: Float,
    phase: Float,
    freq: Float
): Path {
    val steps = 16
    val pts = (0..steps).map { i ->
        val x = (i.toFloat() / steps) * w
        val y = baseY + sin(phase + i * freq) * amp
        Offset(x, y)
    }
    return Path().apply {
        moveTo(0f, bottomY)
        lineTo(pts.first().x, pts.first().y)
        for (i in 0 until pts.lastIndex) {
            val cur = pts[i]
            val next = pts[i + 1]
            val midX = (cur.x + next.x) / 2f
            val midY = (cur.y + next.y) / 2f
            quadraticTo(cur.x, cur.y, midX, midY)
        }
        lineTo(pts.last().x, pts.last().y)
        lineTo(w, bottomY)
        close()
    }
}

private data class StarPoint(
    val xFrac: Float,
    val yFrac: Float,
    val radius: Float,
    val alpha: Float,
    val twinkleOffset: Float
)
