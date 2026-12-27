package com.shivam.focus.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shivam.focus.ui.theme.FocusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Cached GPU radial aura behind top of screen — zero per-frame allocation. */
@Composable
fun AmbientTopAura(
    modifier: Modifier = Modifier,
    tint: Color = FocusColors.BgAuraTop
) {
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val brush = Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.width * 0.95f
                )
                onDrawBehind { drawRect(brush = brush) }
            }
    )
}

/**
 * Zero-recomposition GPU-layer sweeping radar with real recognizable app icons
 * (Instagram, YouTube, X, Snapchat) lighting up as the beam sweeps past.
 */
@Composable
fun AnimatedFocusRadar(
    modifier: Modifier = Modifier,
    size: Dp = 310.dp
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val angleState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarSweep"
    )
    val corePulseState = transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "corePulse"
    )

    val targets = remember {
        listOf(
            RadarBlip(0, 34f, 0.48f),   // Instagram
            RadarBlip(1, 138f, 0.68f),  // YouTube
            RadarBlip(2, 228f, 0.56f),  // X
            RadarBlip(3, 316f, 0.72f)   // Snapchat
        )
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val r = this.size.minDimension / 2f
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val bgBrush = Brush.radialGradient(
                        colors = listOf(Color(0xFF0E1B11), Color(0xFF050605)),
                        center = center,
                        radius = r
                    )
                    val ringStroke = Stroke(width = 1.dp.toPx())
                    onDrawBehind {
                        drawCircle(brush = bgBrush, radius = r, center = center)
                        listOf(0.28f, 0.52f, 0.76f, 0.98f).forEach { factor ->
                            drawCircle(
                                color = FocusColors.AccentPrimary.copy(alpha = 0.14f),
                                radius = r * factor,
                                center = center,
                                style = ringStroke
                            )
                        }
                        drawLine(
                            color = FocusColors.AccentPrimary.copy(alpha = 0.08f),
                            start = Offset(center.x - r, center.y),
                            end = Offset(center.x + r, center.y),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = FocusColors.AccentPrimary.copy(alpha = 0.08f),
                            start = Offset(center.x, center.y - r),
                            end = Offset(center.x, center.y + r),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
        )

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = angleState.value }
                .drawWithCache {
                    val r = this.size.minDimension / 2f
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val sweepBrush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.78f to Color.Transparent,
                        0.96f to FocusColors.AccentPrimary.copy(alpha = 0.28f),
                        1.0f to FocusColors.AccentPrimary.copy(alpha = 0.65f),
                        center = center
                    )
                    val lineStroke = 2.dp.toPx()
                    onDrawBehind {
                        drawCircle(brush = sweepBrush, radius = r * 0.98f, center = center)
                        drawLine(
                            color = FocusColors.AccentPrimary.copy(alpha = 0.85f),
                            start = center,
                            end = Offset(center.x + r * 0.98f, center.y),
                            strokeWidth = lineStroke
                        )
                    }
                }
        )

        // Orbiting 3D-shaded satellite with cast dish shadow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val satAngleRad = (angleState.value - 28f) * PI / 180.0
            val orbitR = r * 0.82f
            val sx = center.x + (cos(satAngleRad) * orbitR).toFloat()
            val sy = center.y + (sin(satAngleRad) * orbitR).toFloat()

            // Soft cast shadow beneath satellite onto the radar dish
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xB3000000), Color.Transparent),
                    center = Offset(sx + 4.dp.toPx(), sy + 7.dp.toPx()),
                    radius = 16.dp.toPx()
                ),
                radius = 16.dp.toPx(),
                center = Offset(sx + 4.dp.toPx(), sy + 7.dp.toPx())
            )

            // Solar panels (left & right wings)
            val wingW = 7.dp.toPx()
            val wingH = 4.dp.toPx()
            val bodyR = 5.5.dp.toPx()
            drawRoundRect(
                color = Color(0xFF38BDF8).copy(alpha = 0.78f),
                topLeft = Offset(sx - bodyR - wingW - 1.dp.toPx(), sy - wingH / 2f),
                size = Size(wingW, wingH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF38BDF8).copy(alpha = 0.78f),
                topLeft = Offset(sx + bodyR + 1.dp.toPx(), sy - wingH / 2f),
                size = Size(wingW, wingH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )

            // 3D shaded metallic satellite capsule
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE5FCE5), FocusColors.AccentPrimary, Color(0xFF15803D)),
                    center = Offset(sx - bodyR * 0.3f, sy - bodyR * 0.3f),
                    radius = bodyR * 1.4f
                ),
                radius = bodyR,
                center = Offset(sx, sy)
            )
        }

        targets.forEach { blip ->
            val rad = (blip.angleDeg * PI / 180.0)
            val radiusDp = (size.value * 0.45f * blip.radiusFraction)
            val dxDp = (cos(rad) * radiusDp).dp
            val dyDp = (sin(rad) * radiusDp).dp

            Box(
                modifier = Modifier
                    .offset(x = dxDp, y = dyDp)
                    .graphicsLayer {
                        val angularDist = ((angleState.value - blip.angleDeg + 360f) % 360f)
                        val lit = angularDist in 0f..110f
                        alpha = if (lit) 1f - (angularDist / 130f) * 0.45f else 0.45f
                        val s = if (lit) 1.12f else 0.94f
                        scaleX = s
                        scaleY = s
                    }
                    .shadow(6.dp, RoundedCornerShape(10.dp), ambientColor = Color.Black, spotColor = Color.Black)
                    .size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                when (blip.kind) {
                    0 -> InstagramGlyph(size = 34.dp)
                    1 -> YouTubeGlyph(size = 34.dp)
                    2 -> XSocialGlyph(size = 34.dp)
                    else -> SnapchatGlyph(size = 34.dp)
                }
            }
        }

        Canvas(
            modifier = Modifier
                .size(38.dp)
                .graphicsLayer {
                    val p = corePulseState.value
                    scaleX = p
                    scaleY = p
                }
        ) {
            val w = this.size.width
            val h = this.size.height
            val path = Path().apply {
                moveTo(w * 0.18f, h * 0.16f)
                lineTo(w * 0.82f, h * 0.16f)
                lineTo(w * 0.56f, h * 0.5f)
                lineTo(w * 0.82f, h * 0.84f)
                lineTo(w * 0.18f, h * 0.84f)
                lineTo(w * 0.44f, h * 0.5f)
                close()
            }
            drawPath(path, color = FocusColors.AccentPrimary)
        }
    }
}

private data class RadarBlip(
    val kind: Int,
    val angleDeg: Float,
    val radiusFraction: Float
)

private object AppIconMemoryCache {
    val bitmaps = ConcurrentHashMap<String, ImageBitmap>()
}

@Composable
fun AppIconAvatar(
    packageName: String,
    appName: String,
    size: Dp = 38.dp
) {
    val context = LocalContext.current
    var bitmap by remember(packageName) { mutableStateOf(AppIconMemoryCache.bitmaps[packageName]) }

    LaunchedEffect(packageName) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                loadPackageIconBitmap(context, packageName)?.also {
                    AppIconMemoryCache.bitmaps[packageName] = it
                }
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = appName,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        when {
            packageName.contains("instagram") -> InstagramGlyph(size = size)
            packageName.contains("youtube") -> YouTubeGlyph(size = size)
            packageName.contains("chrome") -> ChromeWebGlyph(size = size)
            packageName.contains("twitter") -> XSocialGlyph(size = size)
            packageName.contains("snapchat") -> SnapchatGlyph(size = size)
            else -> Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(10.dp))
                    .background(FocusColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appName.take(1).uppercase(),
                    color = FocusColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

private fun loadPackageIconBitmap(context: Context, packageName: String): ImageBitmap? {
    return runCatching {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            drawable.bitmap.asImageBitmap()
        } else {
            val w = drawable.intrinsicWidth.coerceIn(48, 128)
            val h = drawable.intrinsicHeight.coerceIn(48, 128)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(canvas)
            bmp.asImageBitmap()
        }
    }.getOrNull()
}
