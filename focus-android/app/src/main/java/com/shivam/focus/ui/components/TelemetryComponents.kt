package com.shivam.focus.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shivam.focus.engine.FeedbackEngine
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusMotion
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Minimal borderless elevated card with tactile press micro-scale. */
@Composable
fun TelemetryCard(
    modifier: Modifier = Modifier,
    outerRadius: Dp = FocusRadii.CardOuter,
    padding: Dp = FocusRadii.CardPadding,
    containerColor: Color = FocusColors.SurfaceCard,
    borderColor: Color = FocusColors.BorderHairline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(outerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.978f else 1f,
        animationSpec = FocusMotion.tactileSpring(),
        label = "cardScale"
    )
    val surfaceGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF171C18),
            containerColor,
            Color(0xFF0D100E)
        )
    )
    val rimBorder = Brush.verticalGradient(
        colors = listOf(
            Color(0x28FFFFFF),
            borderColor,
            Color(0x06FFFFFF)
        )
    )
    val baseModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .shadow(elevation = 8.dp, shape = shape, ambientColor = Color.Black, spotColor = Color(0xCC000000))
        .clip(shape)
        .background(surfaceGradient)
        .border(0.85.dp, rimBorder, shape)
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick
                )
            } else {
                Modifier
            }
        )
        .padding(padding)
    Column(modifier = baseModifier, content = content)
}

/** Bold crisp white primary pill CTA matching high-craft minimal dark apps. */
@Composable
fun TelemetryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = FocusColors.CtaWhite,
    contentColor: Color = FocusColors.CtaWhiteContent,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.962f else 1f,
        animationSpec = FocusMotion.tactileSpring(),
        label = "pillScale"
    )
    val view = LocalView.current
    Button(
        onClick = {
            FeedbackEngine.playTap(view = view)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(FocusRadii.Pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = FocusColors.SurfaceElevated,
            disabledContentColor = FocusColors.TextMuted
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        if (leadingContent != null) {
            leadingContent()
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) contentColor else FocusColors.TextMuted
        )
    }
}

@Composable
fun TelemetrySelectableRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.982f else 1f,
        animationSpec = FocusMotion.tactileSpring(),
        label = "rowScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) FocusColors.AccentPrimary else FocusColors.BorderHairline,
        animationSpec = FocusMotion.microTween(),
        label = "rowBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) FocusColors.AccentPrimaryDim else FocusColors.SurfaceCard,
        animationSpec = FocusMotion.microTween(),
        label = "rowBg"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.25.dp else 0.75.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = FocusColors.TextPrimary)
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = FocusColors.TextSecondary)
                }
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) FocusColors.AccentPrimary else Color.Transparent)
                    .border(
                        width = if (selected) 0.dp else 1.5.dp,
                        color = if (selected) FocusColors.AccentPrimary else FocusColors.TextMuted,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(FocusColors.CtaWhiteContent)
                    )
                }
            }
        }
    }
}

/** Progress ring gauge with optional gentle breathing aura during active deep-work sessions. */
@Composable
fun TelemetryRingGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    strokeWidth: Dp = 14.dp,
    accentColor: Color = FocusColors.AccentPrimary,
    trackColor: Color = FocusColors.SurfaceElevated,
    breathing: Boolean = false,
    centerContent: @Composable BoxScope.() -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = FocusMotion.ringSpring(),
        label = "ringProgress"
    )
    val auraAlphaState = if (breathing) {
        val pulseTransition = rememberInfiniteTransition(label = "ringAura")
        pulseTransition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.34f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FocusMotion.Easing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "auraAlpha"
        )
    } else {
        null
    }
    val breathScaleState = if (breathing) {
        val scaleTransition = rememberInfiniteTransition(label = "ringBreath")
        scaleTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.022f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FocusMotion.Easing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathScale"
        )
    } else {
        null
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val s = breathScaleState?.value ?: 1f
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val effectiveAura = auraAlphaState?.value ?: if (animatedProgress > 0.01f) 0.10f else 0f
            if (effectiveAura > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = effectiveAura), Color.Transparent),
                        radius = this.size.minDimension * 0.58f
                    )
                )
            }
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = stroke
                )
            }
        }
        centerContent()
    }
}

/**
 * Continuous 10-second amber hold-to-exit control for Strict Mode / Device Admin escapes.
 * Early release immediately resets progress to zero.
 */
@Composable
fun EmergencyHoldButton(
    label: String = "Hold 10s to Exit",
    holdDurationMs: Long = 10_000L,
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var holding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val remainingSeconds = ((1f - progress) * (holdDurationMs / 1000f)).toInt().coerceAtLeast(0)
    val shape = RoundedCornerShape(FocusRadii.Pill)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(FocusColors.SurfaceElevated)
            .border(1.dp, FocusColors.AccentWarning.copy(alpha = 0.55f), shape)
            .pointerInput(holdDurationMs) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    holding = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val job = scope.launch {
                        val started = System.currentTimeMillis()
                        while (holding) {
                            val elapsed = System.currentTimeMillis() - started
                            progress = (elapsed.toFloat() / holdDurationMs).coerceIn(0f, 1f)
                            if (progress >= 1f) {
                                holding = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCompleted()
                                break
                            }
                            delay(32L)
                        }
                    }
                    waitForUpOrCancellation()
                    holding = false
                    job.cancel()
                    progress = 0f
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .align(Alignment.CenterStart)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(54.dp)
                        .background(FocusColors.AccentWarning.copy(alpha = 0.28f))
                )
            }
        }
        Text(
            text = if (holding) "Keep holding • ${remainingSeconds}s" else label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
            color = FocusColors.AccentWarning
        )
    }
}

/** Custom spring-animated emerald capsule toggle replacing stock Material Switch. */
@Composable
fun RegainSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val trackColor by animateColorAsState(
        targetValue = if (checked) FocusColors.AccentPrimary else Color(0xFF1A201C),
        animationSpec = FocusMotion.microTween(),
        label = "switchTrack"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) FocusColors.AccentPrimary.copy(alpha = 0.85f) else Color(0x28FFFFFF),
        animationSpec = FocusMotion.microTween(),
        label = "switchBorder"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 3.dp,
        animationSpec = FocusMotion.tactileSpring(),
        label = "switchThumbX"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed) 24.dp else 21.dp,
        animationSpec = FocusMotion.tactileSpring(),
        label = "switchThumbW"
    )

    val view = LocalView.current
    Box(
        modifier = modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, trackBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onClick = {
                    FeedbackEngine.playTap(view = view)
                    onCheckedChange(!checked)
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = if (checked && pressed) 19.dp else thumbOffset)
                .width(thumbWidth)
                .height(21.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(if (checked) Color(0xFFFFFFFF) else Color(0xFFD1D8D3))
        )
    }
}

/** Tactile dark-glass pill chip replacing boxy Material FilterChip. */
@Composable
fun RegainPillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = FocusColors.AccentPrimary,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = FocusMotion.tactileSpring(),
        label = "chipScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.20f) else Color(0xFF161A17),
        animationSpec = FocusMotion.microTween(),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.72f) else Color(0x1EFFFFFF),
        animationSpec = FocusMotion.microTween(),
        label = "chipBorder"
    )
    val contentColor by animateColorAsState(
        targetValue = if (!enabled) FocusColors.TextMuted else if (selected) accentColor else FocusColors.TextSecondary,
        animationSpec = FocusMotion.microTween(),
        label = "chipText"
    )

    val view = LocalView.current
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(FocusRadii.Pill))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(FocusRadii.Pill))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                enabled = enabled,
                onClick = {
                    FeedbackEngine.playTap(view = view)
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = textStyle.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = contentColor,
            maxLines = 1
        )
    }
}

/** Custom filled obsidian input well replacing stock Material OutlinedTextField. */
@Composable
fun RegainInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (focused) FocusColors.AccentPrimary.copy(alpha = 0.85f) else Color(0x1FFFFFFF),
        animationSpec = FocusMotion.microTween(),
        label = "inputBorder"
    )
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0B0E0C))
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = FocusColors.TextMuted
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            interactionSource = interactionSource,
            keyboardOptions = keyboardOptions,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = FocusColors.TextPrimary),
            cursorBrush = SolidColor(FocusColors.AccentPrimary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
