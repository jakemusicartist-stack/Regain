package com.shivam.focus.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.tabular

enum class CompanionMood { HAPPY, STUDYING, CHEERING }

/**
 * Clean-room animated Focus companion spirit rendered in 60fps Canvas
 * with 3D radial shading, blinking eyes, gentle floating bob, and mood props.
 */
@Composable
fun FocusCompanionAvatar(
    mood: CompanionMood = CompanionMood.HAPPY,
    size: Dp = 74.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "buddy")
    val bobState = transition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )
    val blinkScaleState = transition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3600
                1f at 0 using LinearEasing
                1f at 3320 using LinearEasing
                0.08f at 3420 using LinearEasing
                1f at 3560 using LinearEasing
            }
        ),
        label = "blink"
    )

    val containerShape = RoundedCornerShape((size.value * 0.24f).dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(containerShape)
            .background(Color(0xFF0E130F))
            .border(1.25.dp, FocusColors.AccentPrimary.copy(alpha = 0.40f), containerShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = bobState.value }
        ) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h * 0.50f

            // Soft botanical mint glow behind cubic mascot
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(FocusColors.AccentPrimary.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(cx, cy)
            )

            val bodyW = w * 0.54f
            val bodyH = h * 0.44f
            val bodyLeft = cx - bodyW / 2f
            val bodyTop = cy - bodyH / 2f - h * 0.02f
            val cubeRadius = CornerRadius(w * 0.07f, w * 0.07f)

            // Blocky side pixel ears / arms (cubic mascot silhouette in emerald green)
            val earW = w * 0.09f
            val earH = bodyH * 0.38f
            val earY = bodyTop + bodyH * 0.28f
            drawRoundRect(
                color = Color(0xFF22C55E),
                topLeft = Offset(bodyLeft - earW * 0.85f, earY),
                size = Size(earW, earH),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            drawRoundRect(
                color = Color(0xFF22C55E),
                topLeft = Offset(bodyLeft + bodyW - earW * 0.15f, earY),
                size = Size(earW, earH),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )

            // Blocky 4 pixel feet along bottom
            val footW = bodyW * 0.16f
            val footH = h * 0.11f
            val footY = bodyTop + bodyH - h * 0.01f
            listOf(0.08f, 0.28f, 0.56f, 0.76f).forEach { xFrac ->
                drawRoundRect(
                    color = Color(0xFF15803D),
                    topLeft = Offset(bodyLeft + bodyW * xFrac, footY),
                    size = Size(footW, footH),
                    cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                )
            }

            // Main 3D shaded Regain-green cubic mascot body
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF86EFAC), Color(0xFF5CE65C), Color(0xFF16A34A)),
                    start = Offset(bodyLeft, bodyTop),
                    end = Offset(bodyLeft + bodyW, bodyTop + bodyH)
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = cubeRadius
            )

            // Top chamfer highlight strip for crisp cubic bevel
            drawRoundRect(
                color = Color(0x40FFFFFF),
                topLeft = Offset(bodyLeft + w * 0.03f, bodyTop + h * 0.018f),
                size = Size(bodyW - w * 0.06f, h * 0.035f),
                cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
            )

            // Sharp dark pixel eyes (blink vertically via blinkScaleState)
            val eyeY = bodyTop + bodyH * 0.38f
            val eyeOffset = bodyW * 0.23f
            val eyeW = bodyW * 0.13f
            val eyeH = bodyH * 0.24f
            val blink = blinkScaleState.value

            listOf(-1f, 1f).forEach { dir ->
                val ex = cx + dir * eyeOffset
                if (mood == CompanionMood.CHEERING) {
                    drawRect(
                        color = Color(0xFF07130A),
                        topLeft = Offset(ex - eyeW * 0.55f, eyeY - eyeH * 0.15f),
                        size = Size(eyeW * 1.1f, eyeH * 0.45f)
                    )
                } else {
                    val curH = (eyeH * blink).coerceAtLeast(2f)
                    drawRoundRect(
                        color = Color(0xFF07130A),
                        topLeft = Offset(ex - eyeW / 2f, eyeY - curH / 2f),
                        size = Size(eyeW, curH),
                        cornerRadius = CornerRadius(w * 0.015f, w * 0.015f)
                    )
                }
            }

            // Rectangular study glasses when STUDYING
            if (mood == CompanionMood.STUDYING) {
                val frameW = eyeW * 1.85f
                val frameH = eyeH * 1.45f
                val rimStroke = Stroke(width = w * 0.024f)
                drawRoundRect(
                    color = Color(0xFFFBBF24),
                    topLeft = Offset(cx - eyeOffset - frameW / 2f, eyeY - frameH / 2f),
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(w * 0.02f, w * 0.02f),
                    style = rimStroke
                )
                drawRoundRect(
                    color = Color(0xFFFBBF24),
                    topLeft = Offset(cx + eyeOffset - frameW / 2f, eyeY - frameH / 2f),
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(w * 0.02f, w * 0.02f),
                    style = rimStroke
                )
                drawLine(
                    color = Color(0xFFFBBF24),
                    start = Offset(cx - eyeOffset + frameW / 2f, eyeY),
                    end = Offset(cx + eyeOffset - frameW / 2f, eyeY),
                    strokeWidth = w * 0.024f
                )
            }

            // Crisp blocky pixel sparkles when CHEERING
            if (mood == CompanionMood.CHEERING) {
                val sp = w * 0.055f
                drawRect(Color(0xFFFBBF24), topLeft = Offset(w * 0.16f, h * 0.22f), size = Size(sp, sp))
                drawRect(Color(0xFF5CE65C), topLeft = Offset(w * 0.78f, h * 0.20f), size = Size(sp, sp))
                drawRect(Color(0xFFFBBF24), topLeft = Offset(w * 0.76f, h * 0.76f), size = Size(sp * 0.85f, sp * 0.85f))
            }
        }
    }
}

@Composable
fun CompanionSpeechBanner(
    mood: CompanionMood,
    message: AnnotatedString,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FocusCompanionAvatar(mood = mood, size = 62.dp)
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(FocusColors.SurfaceCard)
                .border(0.75.dp, FocusColors.BorderHairline, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = FocusColors.TextPrimary
            )
        }
    }
}

/**
 * Interactive dark phone-bezel showcase for Onboarding feature parity
 * (Shorts/Reels intercept & Notification batching with WhatsApp + Instagram badges).
 */
@Composable
fun PhoneFeatureShowcase(
    slideIndex: Int, // 0 = Shorts & Reels, 1 = Notifications, 2 = Goal Widget
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(310.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(238.dp)
                .height(302.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(Color(0xFF0A0C0B))
                .border(3.dp, Color(0xFF282E2A), RoundedCornerShape(34.dp))
                .padding(14.dp)
        ) {
            when (slideIndex) {
                0 -> {
                    // Shorts & Reels shield phone card
                    AuroraFocusBackdrop(accent = FocusColors.StateBlocked.copy(alpha = 0.5f))
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(FocusRadii.Pill))
                                .background(FocusColors.AccentPrimary)
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            Text(
                                "SHORTS & REELS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = FocusColors.CtaWhiteContent
                            )
                        }
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                YouTubeShortsGlyph(size = 52.dp)
                                InstagramGlyph(size = 52.dp)
                            }
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(FocusColors.AccentWarning),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Lock, null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            text = "Short feeds\nblocked automatically",
                            style = MaterialTheme.typography.titleMedium,
                            color = FocusColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                1 -> {
                    // Lock-screen notifications silenced showcase
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "9:41",
                            style = MaterialTheme.typography.displayMedium.tabular(),
                            color = FocusColors.TextPrimary
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(FocusRadii.Pill))
                                .background(FocusColors.AccentPrimaryDim)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.NotificationsOff, null, tint = FocusColors.AccentPrimary, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Batched quietly", style = MaterialTheme.typography.labelSmall, color = FocusColors.AccentPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        ShowcaseNotifRow(
                            icon = { WhatsAppGlyph(26.dp) },
                            title = "Weekend plans",
                            body = "Are we still on tonight?"
                        )
                        ShowcaseNotifRow(
                            icon = { InstagramGlyph(26.dp) },
                            title = "Instagram",
                            body = "Maya sent you a reel."
                        )
                    }
                }
                else -> {
                    // Aurora Goal Widget preview inside phone
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF101815))
                                .border(1.dp, FocusColors.AccentPrimary.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                        ) {
                            AuroraFocusBackdrop()
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().weight(1f),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TelemetryRingGauge(
                                        progress = 0.72f,
                                        size = 76.dp,
                                        strokeWidth = 8.dp
                                    ) {
                                        Text(
                                            "3h",
                                            style = MaterialTheme.typography.titleMedium.tabular(),
                                            color = FocusColors.TextPrimary
                                        )
                                    }
                                    Text(
                                        "On track!",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = FocusColors.TextPrimary
                                    )
                                }
                                FocusCompanionAvatar(mood = CompanionMood.STUDYING, size = 64.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShowcaseNotifRow(
    icon: @Composable () -> Unit,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF161A17))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = FocusColors.TextPrimary)
            Text(body, fontSize = 11.sp, color = FocusColors.TextSecondary)
        }
    }
}
