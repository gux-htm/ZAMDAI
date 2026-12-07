package com.zamdai.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zamdai.app.ui.theme.LocalZamdaiColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Subtle sketchbook dot-grid paper backdrop.
 */
fun Modifier.sketchbookPaper(spacingDp: Dp = 22.dp): Modifier = composed {
    val dotColor = LocalZamdaiColors.current.paperDot
    val bgColor = MaterialTheme.colorScheme.background
    this
        .background(bgColor)
        .drawBehind {
            val step = spacingDp.toPx()
            val radius = 1.15.dp.toPx()
            var y = step * 0.6f
            while (y < size.height) {
                var x = step * 0.6f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = Offset(x, y),
                    )
                    x += step
                }
                y += step
            }
        }
}

/**
 * Signature indie-sketchbook card: crisp chunky ink outline + offset comic shadow.
 * Supports optional click with playful tactile press-down onto the shadow.
 */
@Composable
fun DoodleCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shadowOffset: Dp = 3.dp,
    borderWidth: Dp = 2.dp,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressShift by animateDpAsState(
        targetValue = if (pressed && onClick != null) (shadowOffset * 0.75f) else 0.dp,
        animationSpec = spring(stiffness = 700f),
        label = "doodle_card_press",
    )
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .padding(end = shadowOffset, bottom = shadowOffset)
            .drawBehind {
                val shiftPx = shadowOffset.toPx()
                val cr = cornerRadius.toPx()
                drawRoundRect(
                    color = extended.hardShadow,
                    topLeft = Offset(shiftPx, shiftPx),
                    size = size,
                    cornerRadius = CornerRadius(cr, cr),
                )
            },
    ) {
        Surface(
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, extended.inkBorder),
            modifier = Modifier
                .fillMaxWidth()
                .offset(x = pressShift, y = pressShift)
                .then(
                    if (onClick != null) {
                        Modifier.clip(shape).clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Box(content = content)
        }
    }
}

/**
 * Tactile chunky-ink sketchbook button with spring press depression onto its comic shadow.
 */
@Composable
fun DoodleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    shadowOffset: Dp = 3.dp,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shift by animateDpAsState(
        targetValue = if (pressed && enabled) shadowOffset else 0.dp,
        animationSpec = spring(stiffness = 800f),
        label = "doodle_btn_press",
    )
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedBg = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceVariant
    val resolvedFg = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .padding(end = shadowOffset, bottom = shadowOffset)
            .drawBehind {
                val offsetPx = shadowOffset.toPx()
                val cr = cornerRadius.toPx()
                drawRoundRect(
                    color = if (enabled) extended.hardShadow else extended.hairline,
                    topLeft = Offset(offsetPx, offsetPx),
                    size = size,
                    cornerRadius = CornerRadius(cr, cr),
                )
            },
    ) {
        Surface(
            shape = shape,
            color = resolvedBg,
            border = BorderStroke(2.dp, if (enabled) extended.inkBorder else extended.hairline),
            modifier = Modifier
                .offset(x = shift, y = shift)
                .defaultMinSize(minHeight = 48.dp)
                .clip(shape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
        ) {
            CompositionLocalProvider(LocalContentColor provides resolvedFg) {
                Row(
                    modifier = Modifier.padding(contentPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    content = content,
                )
            }
        }
    }
}

/**
 * Outlined paper-surface sketchbook button.
 */
@Composable
fun DoodleOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    DoodleButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        shadowOffset = 2.5.dp,
        cornerRadius = 15.dp,
        contentPadding = contentPadding,
        content = content,
    )
}

/**
 * Chunky-ink pill chip for model selector, tabs, filters, and prompt starters.
 */
@Composable
fun DoodlePill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectedColor: Color = LocalZamdaiColors.current.accentSoft,
    unselectedColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val shadowDp = if (selected) 2.5.dp else 1.5.dp
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shift by animateDpAsState(
        targetValue = if (pressed) shadowDp else 0.dp,
        animationSpec = spring(stiffness = 800f),
        label = "doodle_pill_press",
    )
    val shape: Shape = CircleShape

    Box(
        modifier = modifier
            .padding(end = shadowDp, bottom = shadowDp)
            .drawBehind {
                val px = shadowDp.toPx()
                drawRoundRect(
                    color = extended.hardShadow,
                    topLeft = Offset(px, px),
                    size = size,
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
            },
    ) {
        Surface(
            shape = shape,
            color = if (selected) selectedColor else unselectedColor,
            border = BorderStroke(1.8.dp, extended.inkBorder),
            modifier = Modifier
                .offset(x = shift, y = shift)
                .defaultMinSize(minHeight = 36.dp)
                .clip(shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
        ) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Row(
                    modifier = Modifier.padding(contentPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    content = content,
                )
            }
        }
    }
}

/**
 * Hand-drawn capsule progress bar with thick ink border and sage fill.
 */
@Composable
fun DoodleProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    fillColor: Color = MaterialTheme.colorScheme.primary,
) {
    val extended = LocalZamdaiColors.current
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.8.dp, extended.inkBorder, CircleShape),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .background(fillColor),
            )
        }
    }
}

/**
 * Hand-drawn wavy ink section divider.
 */
@Composable
fun DoodleWavyDivider(
    modifier: Modifier = Modifier,
    color: Color = LocalZamdaiColors.current.hairline,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        val path = Path()
        val amplitude = 2.2.dp.toPx()
        val wavelength = 18.dp.toPx()
        val centerY = size.height / 2f
        path.moveTo(0f, centerY)
        var x = 0f
        while (x <= size.width) {
            val y = centerY + sin((x / wavelength) * 2f * PI.toFloat()) * amplitude
            path.lineTo(x, y)
            x += 4f
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

enum class BuddyMood {
    IDLE,
    THINKING,
    HAPPY,
    CURIOUS,
}

/**
 * Custom Jetpack Compose Canvas hand-drawn googly-eyed little sage buddy mascot!
 * Directly inspired by the user's chunky black-marker big-googly-eye doodles.
 * When mood == THINKING, its oversized pupils gently look around in curiosity!
 */
@Composable
fun DoodleBuddyAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    mood: BuddyMood = BuddyMood.IDLE,
    bodyColor: Color = MaterialTheme.colorScheme.primary,
) {
    val extended = LocalZamdaiColors.current
    val ink = extended.inkBorder
    val blush = extended.blush
    val eyeWhite = Color.White
    val pupilInk = Color(0xFF141414)

    val transition = rememberInfiniteTransition(label = "googly_eyes")
    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pupil_orbit",
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = (w * 0.068f).coerceAtLeast(1.8.dp.toPx())

        // Soft ground oval shadow
        drawOval(
            color = extended.hairline.copy(alpha = 0.7f),
            topLeft = Offset(w * 0.16f, h * 0.84f),
            size = Size(w * 0.68f, h * 0.14f),
        )

        // Chunky organic round buddy body
        val bodyTopLeft = Offset(w * 0.12f, h * 0.16f)
        val bodySize = Size(w * 0.76f, h * 0.72f)
        drawOval(color = bodyColor, topLeft = bodyTopLeft, size = bodySize)
        drawOval(
            color = ink,
            topLeft = bodyTopLeft,
            size = bodySize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        // Cute blush ovals on cheeks
        drawOval(
            color = blush,
            topLeft = Offset(w * 0.19f, h * 0.60f),
            size = Size(w * 0.15f, h * 0.09f),
        )
        drawOval(
            color = blush,
            topLeft = Offset(w * 0.66f, h * 0.59f),
            size = Size(w * 0.15f, h * 0.09f),
        )

        // Oversized slightly asymmetric googly eyes (left larger than right, just like the reference!)
        val leftEyeCenter = Offset(w * 0.35f, h * 0.42f)
        val leftEyeR = w * 0.21f
        val rightEyeCenter = Offset(w * 0.68f, h * 0.40f)
        val rightEyeR = w * 0.175f

        drawCircle(color = eyeWhite, radius = leftEyeR, center = leftEyeCenter)
        drawCircle(
            color = ink,
            radius = leftEyeR,
            center = leftEyeCenter,
            style = Stroke(width = stroke),
        )

        drawCircle(color = eyeWhite, radius = rightEyeR, center = rightEyeCenter)
        drawCircle(
            color = ink,
            radius = rightEyeR,
            center = rightEyeCenter,
            style = Stroke(width = stroke),
        )

        // Pupils — dart curiously in opposite directions when THINKING, or quirky gaze at rest
        val (leftOff, rightOff) = when (mood) {
            BuddyMood.THINKING -> {
                val dx1 = cos(orbitAngle) * leftEyeR * 0.35f
                val dy1 = sin(orbitAngle) * leftEyeR * 0.32f
                val dx2 = cos(-orbitAngle + 1.1f) * rightEyeR * 0.35f
                val dy2 = sin(-orbitAngle + 1.1f) * rightEyeR * 0.32f
                Offset(dx1, dy1) to Offset(dx2, dy2)
            }
            BuddyMood.CURIOUS -> {
                Offset(-leftEyeR * 0.16f, -leftEyeR * 0.28f) to Offset(rightEyeR * 0.24f, rightEyeR * 0.22f)
            }
            BuddyMood.HAPPY -> {
                Offset(leftEyeR * 0.08f, -leftEyeR * 0.06f) to Offset(-rightEyeR * 0.08f, -rightEyeR * 0.06f)
            }
            BuddyMood.IDLE -> {
                Offset(leftEyeR * 0.14f, -leftEyeR * 0.08f) to Offset(rightEyeR * 0.10f, -rightEyeR * 0.05f)
            }
        }

        val leftPupilCenter = leftEyeCenter + leftOff
        val rightPupilCenter = rightEyeCenter + rightOff
        drawCircle(color = pupilInk, radius = leftEyeR * 0.42f, center = leftPupilCenter)
        drawCircle(color = eyeWhite, radius = leftEyeR * 0.14f, center = leftPupilCenter + Offset(leftEyeR * 0.12f, -leftEyeR * 0.12f))

        drawCircle(color = pupilInk, radius = rightEyeR * 0.44f, center = rightPupilCenter)
        drawCircle(color = eyeWhite, radius = rightEyeR * 0.15f, center = rightPupilCenter + Offset(rightEyeR * 0.12f, -rightEyeR * 0.12f))

        // Tiny quirky hand-drawn mouth
        if (mood == BuddyMood.HAPPY) {
            val smile = Path().apply {
                moveTo(w * 0.44f, h * 0.67f)
                quadraticTo(w * 0.51f, h * 0.74f, w * 0.58f, h * 0.66f)
            }
            drawPath(smile, color = ink, style = Stroke(width = stroke * 0.8f, cap = StrokeCap.Round))
        } else {
            // Cute tiny deadpan dot/dash mouth
            drawLine(
                color = ink,
                start = Offset(w * 0.48f, h * 0.68f),
                end = Offset(w * 0.54f, h * 0.68f),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Tiny hand-drawn chunky-ink doodle cat face badge (nod to user's cat doodle reference).
 */
@Composable
fun DoodleCatBadge(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val extended = LocalZamdaiColors.current
    val ink = extended.inkBorder
    val blush = extended.blush
    val fill = MaterialTheme.colorScheme.surface
    val stripe = extended.hairline

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = (w * 0.068f).coerceAtLeast(1.8.dp.toPx())

        val headPath = Path().apply {
            moveTo(w * 0.20f, h * 0.42f)
            lineTo(w * 0.18f, h * 0.18f)
            quadraticTo(w * 0.20f, h * 0.13f, w * 0.36f, h * 0.25f)
            quadraticTo(w * 0.50f, h * 0.22f, w * 0.64f, h * 0.25f)
            quadraticTo(w * 0.80f, h * 0.13f, w * 0.82f, h * 0.18f)
            lineTo(w * 0.80f, h * 0.42f)
            quadraticTo(w * 0.84f, h * 0.80f, w * 0.50f, h * 0.82f)
            quadraticTo(w * 0.16f, h * 0.80f, w * 0.20f, h * 0.42f)
            close()
        }
        drawPath(headPath, color = fill)
        // Forehead gray stripes
        drawLine(stripe, Offset(w * 0.42f, h * 0.25f), Offset(w * 0.43f, h * 0.36f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
        drawLine(stripe, Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.36f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
        drawLine(stripe, Offset(w * 0.58f, h * 0.25f), Offset(w * 0.57f, h * 0.36f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)

        drawPath(headPath, color = ink, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Whiskers
        drawLine(ink, Offset(w * 0.08f, h * 0.50f), Offset(w * 0.18f, h * 0.53f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
        drawLine(ink, Offset(w * 0.07f, h * 0.60f), Offset(w * 0.17f, h * 0.60f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
        drawLine(ink, Offset(w * 0.82f, h * 0.53f), Offset(w * 0.92f, h * 0.50f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
        drawLine(ink, Offset(w * 0.83f, h * 0.60f), Offset(w * 0.93f, h * 0.60f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)

        // Big shiny eyes
        val eyeR = w * 0.135f
        val leftCenter = Offset(w * 0.35f, h * 0.56f)
        val rightCenter = Offset(w * 0.65f, h * 0.56f)
        drawCircle(ink, radius = eyeR, center = leftCenter)
        drawCircle(Color.White, radius = eyeR * 0.42f, center = leftCenter + Offset(-eyeR * 0.15f, -eyeR * 0.25f))
        drawCircle(ink, radius = eyeR, center = rightCenter)
        drawCircle(Color.White, radius = eyeR * 0.42f, center = rightCenter + Offset(-eyeR * 0.15f, -eyeR * 0.25f))

        // Pink blush cheeks
        drawOval(blush, topLeft = Offset(w * 0.17f, h * 0.65f), size = Size(w * 0.12f, h * 0.08f))
        drawOval(blush, topLeft = Offset(w * 0.71f, h * 0.65f), size = Size(w * 0.12f, h * 0.08f))
    }
}
