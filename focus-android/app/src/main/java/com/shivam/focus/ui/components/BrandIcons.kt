package com.shivam.focus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shivam.focus.ui.theme.FocusColors

@Composable
fun InstagramGlyph(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
    ) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF833AB4), Color(0xFFFD1D1D), Color(0xFFFCB045)),
                start = Offset(0f, 0f),
                end = Offset(this.size.width, this.size.height)
            )
        )
        val inset = this.size.minDimension * 0.2f
        val rectSize = this.size.minDimension - inset * 2f
        val strokeW = (this.size.minDimension * 0.085f).coerceAtLeast(1.5f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(inset, inset),
            size = Size(rectSize, rectSize),
            cornerRadius = CornerRadius(rectSize * 0.28f, rectSize * 0.28f),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = Color.White,
            radius = rectSize * 0.24f,
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = Color.White,
            radius = strokeW * 0.65f,
            center = Offset(this.size.width * 0.72f, this.size.height * 0.28f)
        )
    }
}

@Composable
fun YouTubeGlyph(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    ) {
        drawCircle(color = Color(0xFFFF0000))
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.22f
        val tri = Path().apply {
            moveTo(cx - r * 0.65f, cy - r * 0.85f)
            lineTo(cx + r * 1.05f, cy)
            lineTo(cx - r * 0.65f, cy + r * 0.85f)
            close()
        }
        drawPath(tri, color = Color.White)
    }
}

@Composable
fun YouTubeShortsGlyph(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
    ) {
        drawRect(color = Color(0xFF1F1214))
        val w = this.size.width
        val h = this.size.height
        val sPath = Path().apply {
            moveTo(w * 0.64f, h * 0.18f)
            lineTo(w * 0.28f, h * 0.38f)
            lineTo(w * 0.28f, h * 0.54f)
            lineTo(w * 0.44f, h * 0.60f)
            lineTo(w * 0.28f, h * 0.68f)
            lineTo(w * 0.36f, h * 0.84f)
            lineTo(w * 0.72f, h * 0.64f)
            lineTo(w * 0.72f, h * 0.48f)
            lineTo(w * 0.56f, h * 0.42f)
            lineTo(w * 0.72f, h * 0.34f)
            close()
        }
        drawPath(sPath, color = Color(0xFFFF0033))
        val tri = Path().apply {
            moveTo(w * 0.44f, h * 0.42f)
            lineTo(w * 0.61f, h * 0.51f)
            lineTo(w * 0.44f, h * 0.60f)
            close()
        }
        drawPath(tri, color = Color.White)
    }
}

@Composable
fun XSocialGlyph(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
    ) {
        drawCircle(color = Color(0xFF0B0B0B))
        val p = this.size.minDimension * 0.3f
        val end = this.size.minDimension - p
        val sw = (this.size.minDimension * 0.09f).coerceAtLeast(1.8f)
        drawLine(Color.White, Offset(p, p), Offset(end, end), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(end, p), Offset(p, end), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun SnapchatGlyph(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    ) {
        drawCircle(color = Color(0xFFFFFC00))
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.23f
        drawCircle(
            color = Color.Black,
            radius = r,
            center = Offset(cx, cy - r * 0.15f),
            style = Stroke(width = 2.dp.toPx())
        )
        drawArc(
            color = Color.Black,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - r * 1.25f, cy - r * 0.1f),
            size = Size(r * 2.5f, r * 1.6f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun ChromeWebGlyph(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f
        drawArc(Color(0xFFEA4335), -150f, 120f, true)
        drawArc(Color(0xFFFBBC05), -30f, 120f, true)
        drawArc(Color(0xFF34A853), 90f, 120f, true)
        drawCircle(Color.White, radius = r * 0.44f, center = Offset(cx, cy))
        drawCircle(Color(0xFF4285F4), radius = r * 0.34f, center = Offset(cx, cy))
    }
}

@Composable
fun WhatsAppGlyph(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    ) {
        drawCircle(color = Color(0xFF25D366))
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.28f
        drawCircle(
            color = Color.White,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )
        drawArc(
            color = Color.White,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.55f, cy - r * 0.45f),
            size = Size(r * 1.1f, r * 0.9f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun RedditGlyph(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    ) {
        drawCircle(color = Color(0xFFFF4500))
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.27f
        drawCircle(color = Color.White, radius = r, center = Offset(cx, cy + r * 0.1f))
        drawCircle(color = Color(0xFFFF4500), radius = r * 0.18f, center = Offset(cx - r * 0.36f, cy + r * 0.05f))
        drawCircle(color = Color(0xFFFF4500), radius = r * 0.18f, center = Offset(cx + r * 0.36f, cy + r * 0.05f))
    }
}

@Composable
fun DistractionIconStack(iconSize: Dp = 22.dp, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((-5).dp)
    ) {
        YouTubeGlyph(size = iconSize)
        InstagramGlyph(size = iconSize)
        XSocialGlyph(size = iconSize)
        ChromeWebGlyph(size = iconSize)
    }
}
