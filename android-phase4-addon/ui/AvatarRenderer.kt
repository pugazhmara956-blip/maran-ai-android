package com.maran.ai.avatar.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.maran.ai.avatar.model.*
import kotlin.math.sin

@Composable
fun AvatarRenderer(
    state: AvatarState,
    config: AvatarConfig,
    mouthShape: MouthShape,
    modifier: Modifier = Modifier
) {
    val isStatic = config.batteryMode == AnimationBatteryMode.STATIC_OFF
    val isBatterySaver = config.batteryMode == AnimationBatteryMode.BATTERY_SAVER_15FPS

    // 1. Breathing Cycle Animation
    val infiniteTransition = rememberInfiniteTransition(label = "avatar_motion")

    val breathingScale by if (isStatic) {
        remember { mutableFloatStateOf(1.0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0.985f,
            targetValue = 1.015f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (state == AvatarState.SLEEPING) 2400 else 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathing"
        )
    }

    // 2. Natural Periodic Eye Blink
    var isBlinking by remember { mutableStateOf(false) }
    if (!isStatic && state != AvatarState.SLEEPING && state != AvatarState.LOCKED) {
        LaunchedEffect(Unit) {
            while (true) {
                kotlinx.coroutines.delay((3000L..5000L).random())
                isBlinking = true
                kotlinx.coroutines.delay(120L)
                isBlinking = false
            }
        }
    }

    // 3. Head Tilt depending on AvatarState
    val targetHeadAngle = when (state) {
        AvatarState.LISTENING -> 4f
        AvatarState.THINKING -> -7f
        AvatarState.HAPPY -> 2f
        AvatarState.SLEEPING -> 5f
        else -> 0f
    }

    val headAngle by animateFloatAsState(
        targetValue = targetHeadAngle,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "head_tilt"
    )

    // 4. Acoustic pulse / halo ring animation
    val pulseProgress by if (isStatic || (state != AvatarState.LISTENING && state != AvatarState.ALERT)) {
        remember { mutableFloatStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse_ring"
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val centerX = w / 2f
        val centerY = h * 0.46f
        val headRadius = minOf(w, h) * 0.32f

        // A. Draw Background Aura / Atmosphere
        drawBackgroundAura(config.background, size)

        // B. State Aura Rings (Listening / Alert)
        if (!isStatic && (state == AvatarState.LISTENING || state == AvatarState.ALERT)) {
            val auraColor = if (state == AvatarState.ALERT) Color(0xFFEF4444) else Color(0xFF38BDF8)
            val ringRadius = headRadius * (1.15f + pulseProgress * 0.35f)
            val alpha = (1f - pulseProgress).coerceIn(0f, 0.8f)
            drawCircle(
                color = auraColor.copy(alpha = alpha),
                radius = ringRadius,
                center = Offset(centerX, centerY),
                style = Stroke(width = 4.dp.toPx())
            )
        }

        // Apply Head Rotation & Breathing Scale
        rotate(degrees = headAngle, pivot = Offset(centerX, centerY)) {
            // C. Draw Body & Outfit
            drawBodyOutfit(
                centerX = centerX,
                centerY = centerY,
                headRadius = headRadius,
                outfit = config.outfit,
                character = config.character,
                breathingScale = breathingScale
            )

            // D. Draw Ears
            drawEars(
                centerX = centerX,
                centerY = centerY,
                headRadius = headRadius,
                character = config.character,
                state = state
            )

            // E. Draw Head Base
            drawHeadBase(
                centerX = centerX,
                centerY = centerY,
                headRadius = headRadius,
                character = config.character,
                breathingScale = breathingScale
            )

            // F. Draw Facial Details (Cheeks, Nose)
            drawFacialDetails(
                centerX = centerX,
                centerY = centerY,
                headRadius = headRadius,
                character = config.character,
                state = state
            )

            // G. Draw Eyes
            val closedEyes = isBlinking || state == AvatarState.SLEEPING || state == AvatarState.HAPPY
            drawEyes(
                centerX = centerX,
                centerY = centerY,
                headRadius = headRadius,
                character = config.character,
                state = state,
                isEyesClosed = closedEyes
            )

            // H. Draw Eyewear (Sunglasses, Visor, Glasses)
            if (config.eyewear != AvatarEyewear.NONE) {
                drawEyewear(
                    centerX = centerX,
                    centerY = centerY,
                    headRadius = headRadius,
                    eyewear = config.eyewear
                )
            }

            // I. Draw Mouth (Lip-sync & Expressions)
            drawMouth(
                centerX = centerX,
                centerY = centerY,
                headRadius = headRadius,
                state = state,
                mouthShape = mouthShape
            )

            // J. State Floating Particles (Thinking sparkles, Sleeping Zzz, Locked icon, Alert badge)
            drawStateDecorations(
                centerX = centerX,
                centerY = centerY,
                headRadius = headRadius,
                state = state,
                isStatic = isStatic
            )
        }
    }
}

/**
 * Atmospheric background gradient.
 */
private fun DrawScope.drawBackgroundAura(bg: AvatarBackground, size: Size) {
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(bg.endColor.copy(alpha = 0.6f), bg.startColor.copy(alpha = 0.2f), Color.Transparent),
            center = Offset(size.width / 2f, size.height * 0.45f),
            radius = size.width * 0.75f
        ),
        size = size
    )
}

/**
 * Companion ears by character type.
 */
private fun DrawScope.drawEars(
    centerX: Float,
    centerY: Float,
    headRadius: Float,
    character: CompanionCharacter,
    state: AvatarState
) {
    val earOffset = headRadius * 0.72f
    val earY = centerY - headRadius * 0.76f

    when (character) {
        CompanionCharacter.PANDA -> {
            // Round panda ears with soft pink interior
            val earRadius = headRadius * 0.32f
            // Left ear
            drawCircle(Color(0xFF1E293B), earRadius, Offset(centerX - earOffset, earY))
            drawCircle(Color(0xFFF472B6).copy(alpha = 0.45f), earRadius * 0.58f, Offset(centerX - earOffset, earY))

            // Right ear
            drawCircle(Color(0xFF1E293B), earRadius, Offset(centerX + earOffset, earY))
            drawCircle(Color(0xFFF472B6).copy(alpha = 0.45f), earRadius * 0.58f, Offset(centerX + earOffset, earY))
        }

        CompanionCharacter.VENGAI -> {
            // Royal Tiger pointed ears with black tips
            val earW = headRadius * 0.48f
            val earH = headRadius * 0.56f
            val perk = if (state == AvatarState.LISTENING) -6f else 0f

            // Left pointed ear
            val leftPath = Path().apply {
                moveTo(centerX - earOffset - earW / 2, earY + earH / 2)
                lineTo(centerX - earOffset, earY - earH / 2 + perk)
                lineTo(centerX - earOffset + earW / 2, earY + earH / 2)
                close()
            }
            drawPath(leftPath, Color(0xFFF59E0B))
            drawPath(leftPath, Color(0xFF1E293B), style = Stroke(width = 3.dp.toPx()))

            // Right pointed ear
            val rightPath = Path().apply {
                moveTo(centerX + earOffset - earW / 2, earY + earH / 2)
                lineTo(centerX + earOffset, earY - earH / 2 + perk)
                lineTo(centerX + earOffset + earW / 2, earY + earH / 2)
                close()
            }
            drawPath(rightPath, Color(0xFFF59E0B))
            drawPath(rightPath, Color(0xFF1E293B), style = Stroke(width = 3.dp.toPx()))
        }

        CompanionCharacter.ROBO -> {
            // Antenna bolt and titanium ear cups
            val cupW = headRadius * 0.22f
            val cupH = headRadius * 0.48f
            drawRoundRect(Color(0xFF0284C7), Offset(centerX - earOffset - cupW, earY), Size(cupW, cupH), CornerRadius(6f, 6f))
            drawRoundRect(Color(0xFF0284C7), Offset(centerX + earOffset, earY), Size(cupW, cupH), CornerRadius(6f, 6f))

            // Center antenna
            drawLine(
                color = Color(0xFF38BDF8),
                start = Offset(centerX, centerY - headRadius),
                end = Offset(centerX, centerY - headRadius * 1.35f),
                strokeWidth = 3.dp.toPx()
            )
            drawCircle(Color(0xFF38BDF8), headRadius * 0.10f, Offset(centerX, centerY - headRadius * 1.35f))
        }

        CompanionCharacter.MARAN_CLASSIC -> {
            // Stylized undercut hair tuft over head
            val hairPath = Path().apply {
                moveTo(centerX - headRadius * 0.95f, centerY - headRadius * 0.3f)
                cubicTo(
                    centerX - headRadius * 0.8f, centerY - headRadius * 1.25f,
                    centerX + headRadius * 0.8f, centerY - headRadius * 1.25f,
                    centerX + headRadius * 0.95f, centerY - headRadius * 0.3f
                )
                close()
            }
            drawPath(hairPath, Color(0xFF1E293B))
        }
    }
}

/**
 * Main head base geometry.
 */
private fun DrawScope.drawHeadBase(
    centerX: Float,
    centerY: Float,
    headRadius: Float,
    character: CompanionCharacter,
    breathingScale: Float
) {
    val scaledRadius = headRadius * breathingScale

    when (character) {
        CompanionCharacter.PANDA -> {
            // Pristine soft white panda head
            drawCircle(
                color = Color(0xFFFFFFFF),
                radius = scaledRadius,
                center = Offset(centerX, centerY)
            )
            drawCircle(
                color = Color(0xFFE2E8F0),
                radius = scaledRadius,
                center = Offset(centerX, centerY),
                style = Stroke(width = 3.dp.toPx())
            )
        }

        CompanionCharacter.VENGAI -> {
            // Amber Tiger face with white muzzle and warrior stripes
            drawCircle(
                color = Color(0xFFF59E0B),
                radius = scaledRadius,
                center = Offset(centerX, centerY)
            )
            // White lower muzzle
            drawOval(
                color = Color(0xFFFEF3C7),
                topLeft = Offset(centerX - headRadius * 0.55f, centerY + headRadius * 0.12f),
                size = Size(headRadius * 1.1f, headRadius * 0.72f)
            )
            // Tiger forehead stripes
            val stripePaint = Color(0xFF78350F)
            drawLine(stripePaint, Offset(centerX, centerY - headRadius * 0.85f), Offset(centerX, centerY - headRadius * 0.45f), 4.dp.toPx())
            drawLine(stripePaint, Offset(centerX - headRadius * 0.28f, centerY - headRadius * 0.75f), Offset(centerX - headRadius * 0.12f, centerY - headRadius * 0.48f), 3.dp.toPx())
            drawLine(stripePaint, Offset(centerX + headRadius * 0.28f, centerY - headRadius * 0.75f), Offset(centerX + headRadius * 0.12f, centerY - headRadius * 0.48f), 3.dp.toPx())
        }

        CompanionCharacter.ROBO -> {
            // Cyber titanium head with bevel
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(centerX - scaledRadius, centerY - scaledRadius * 0.95f),
                size = Size(scaledRadius * 2f, scaledRadius * 1.9f),
                cornerRadius = CornerRadius(scaledRadius * 0.45f, scaledRadius * 0.45f)
            )
            drawRoundRect(
                color = Color(0xFF0284C7),
                topLeft = Offset(centerX - scaledRadius, centerY - scaledRadius * 0.95f),
                size = Size(scaledRadius * 2f, scaledRadius * 1.9f),
                cornerRadius = CornerRadius(scaledRadius * 0.45f, scaledRadius * 0.45f),
                style = Stroke(width = 3.dp.toPx())
            )
        }

        CompanionCharacter.MARAN_CLASSIC -> {
            // Smooth warm tone human face
            drawCircle(
                color = Color(0xFFFDE68A),
                radius = scaledRadius,
                center = Offset(centerX, centerY)
            )
        }
    }
}

/**
 * Facial cheeks, nose, and character hallmarks.
 */
private fun DrawScope.drawFacialDetails(
    centerX: Float,
    centerY: Float,
    headRadius: Float,
    character: CompanionCharacter,
    state: AvatarState
) {
    // Rosy cheeks for happy/speaking
    if (state == AvatarState.HAPPY || state == AvatarState.SPEAKING) {
        val blushColor = Color(0xFFF43F5E).copy(alpha = 0.35f)
        val cheekOffset = headRadius * 0.58f
        val cheekY = centerY + headRadius * 0.22f
        drawCircle(blushColor, headRadius * 0.18f, Offset(centerX - cheekOffset, cheekY))
        drawCircle(blushColor, headRadius * 0.18f, Offset(centerX + cheekOffset, cheekY))
    }

    // Button Nose
    val noseY = centerY + headRadius * 0.15f
    val noseColor = when (character) {
        CompanionCharacter.ROBO -> Color(0xFF38BDF8)
        CompanionCharacter.VENGAI -> Color(0xFFDC2626)
        else -> Color(0xFF1E293B)
    }

    val nosePath = Path().apply {
        moveTo(centerX - headRadius * 0.09f, noseY)
        lineTo(centerX + headRadius * 0.09f, noseY)
        lineTo(centerX, noseY + headRadius * 0.08f)
        close()
    }
    drawPath(nosePath, noseColor)
}

/**
 * Dynamic eye rendering (open, blinking, crescent smiling, sunglasses).
 */
private fun DrawScope.drawEyes(
    centerX: Float,
    centerY: Float,
    headRadius: Float,
    character: CompanionCharacter,
    state: AvatarState,
    isEyesClosed: Boolean
) {
    val eyeSpacing = headRadius * 0.44f
    val eyeY = centerY - headRadius * 0.05f
    val eyeRadius = headRadius * 0.14f

    // Panda Dark Eye Patches
    if (character == CompanionCharacter.PANDA) {
        drawOval(
            color = Color(0xFF1E293B),
            topLeft = Offset(centerX - eyeSpacing - eyeRadius * 1.6f, eyeY - eyeRadius * 1.5f),
            size = Size(eyeRadius * 3.2f, eyeRadius * 2.8f)
        )
        drawOval(
            color = Color(0xFF1E293B),
            topLeft = Offset(centerX + eyeSpacing - eyeRadius * 1.6f, eyeY - eyeRadius * 1.5f),
            size = Size(eyeRadius * 3.2f, eyeRadius * 2.8f)
        )
    }

    if (isEyesClosed) {
        // Happy / Sleeping crescent eye arcs (^_^)
        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        val leftArc = Path().apply {
            moveTo(centerX - eyeSpacing - eyeRadius, eyeY)
            quadraticBezierTo(centerX - eyeSpacing, eyeY - eyeRadius * 0.9f, centerX - eyeSpacing + eyeRadius, eyeY)
        }
        val rightArc = Path().apply {
            moveTo(centerX + eyeSpacing - eyeRadius, eyeY)
            quadraticBezierTo(centerX + eyeSpacing, eyeY - eyeRadius * 0.9f, centerX + eyeSpacing + eyeRadius, eyeY)
        }
        val arcColor = if (character == CompanionCharacter.PANDA) Color.White else Color(0xFF1E293B)
        drawPath(leftArc, arcColor, style = stroke)
        drawPath(rightArc, arcColor, style = stroke)
    } else {
        // Open expressive eyes
        val eyeColor = if (character == CompanionCharacter.ROBO) Color(0xFF38BDF8) else Color.White
        val pupilColor = if (character == CompanionCharacter.ROBO) Color(0xFF0284C7) else Color(0xFF0F172A)

        // Eyeballs
        drawCircle(eyeColor, eyeRadius, Offset(centerX - eyeSpacing, eyeY))
        drawCircle(eyeColor, eyeRadius, Offset(centerX + eyeSpacing, eyeY))

        // Pupils looking up in THINKING state
        val lookOffsetY = if (state == AvatarState.THINKING) -eyeRadius * 0.45f else 0f
        val lookOffsetX = if (state == AvatarState.THINKING) eyeRadius * 0.35f else 0f

        val pupilRadius = if (state == AvatarState.ALERT) eyeRadius * 0.42f else eyeRadius * 0.65f
        drawCircle(pupilColor, pupilRadius, Offset(centerX - eyeSpacing + lookOffsetX, eyeY + lookOffsetY))
        drawCircle(pupilColor, pupilRadius, Offset(centerX + eyeSpacing + lookOffsetX, eyeY + lookOffsetY))

        // Eye highlights (sparkle)
        drawCircle(Color.White, pupilRadius * 0.35f, Offset(centerX - eyeSpacing - pupilRadius * 0.3f, eyeY - pupilRadius * 0.3f))
        drawCircle(Color.White, pupilRadius * 0.35f, Offset(centerX + eyeSpacing - pupilRadius * 0.3f, eyeY - pupilRadius * 0.3f))
    }
}

/**
 * Sunglasses and eyewear customizations.
 */
private fun DrawScope.drawEyewear(
    centerX: Float,
    centerY: Float,
    headRadius: Float,
    eyewear: AvatarEyewear
) {
    val eyeSpacing = headRadius * 0.44f
    val eyeY = centerY - headRadius * 0.05f

    when (eyewear) {
        AvatarEyewear.AVIATOR_SUNGLASSES -> {
            val lensW = headRadius * 0.42f
            val lensH = headRadius * 0.34f

            // Left lens
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF334155))),
                topLeft = Offset(centerX - eyeSpacing - lensW / 2, eyeY - lensH / 2),
                size = Size(lensW, lensH),
                cornerRadius = CornerRadius(lensW * 0.3f, lensW * 0.3f)
            )
            // Right lens
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF334155))),
                topLeft = Offset(centerX + eyeSpacing - lensW / 2, eyeY - lensH / 2),
                size = Size(lensW, lensH),
                cornerRadius = CornerRadius(lensW * 0.3f, lensW * 0.3f)
            )
            // Golden bridge bar
            drawLine(
                color = Color(0xFFEAB308),
                start = Offset(centerX - eyeSpacing + lensW / 2, eyeY - lensH * 0.25f),
                end = Offset(centerX + eyeSpacing - lensW / 2, eyeY - lensH * 0.25f),
                strokeWidth = 3.dp.toPx()
            )
            // Light glare shine line
            drawLine(
                color = Color.White.copy(alpha = 0.5f),
                start = Offset(centerX - eyeSpacing - lensW * 0.2f, eyeY - lensH * 0.3f),
                end = Offset(centerX - eyeSpacing - lensW * 0.4f, eyeY + lensH * 0.2f),
                strokeWidth = 2.dp.toPx()
            )
        }

        AvatarEyewear.CYBER_VISOR -> {
            // Neon glowing cyber visor
            val visorW = headRadius * 1.4f
            val visorH = headRadius * 0.30f
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF00F0FF), Color(0xFF7000FF), Color(0xFF00F0FF))),
                topLeft = Offset(centerX - visorW / 2, eyeY - visorH / 2),
                size = Size(visorW, visorH),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.8f),
                topLeft = Offset(centerX - visorW / 2, eyeY - visorH / 2),
                size = Size(visorW, visorH),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        AvatarEyewear.GEEK_SPECS -> {
            val specsRadius = headRadius * 0.25f
            val frameColor = Color(0xFF0F172A)
            drawCircle(frameColor, specsRadius, Offset(centerX - eyeSpacing, eyeY), style = Stroke(width = 3.dp.toPx()))
            drawCircle(frameColor, specsRadius, Offset(centerX + eyeSpacing, eyeY), style = Stroke(width = 3.dp.toPx()))
            drawLine(frameColor, Offset(centerX - eyeSpacing + specsRadius, eyeY), Offset(centerX + eyeSpacing - specsRadius, eyeY), 3.dp.toPx())
        }

        AvatarEyewear.NONE -> Unit
    }
}

/**
 * Animated mouth rendering driving real-time lip sync during TTS.
 */
private fun DrawScope.drawMouth(
    centerX: Float,
    centerY: Float,
    headRadius: Float,
    state: AvatarState,
    mouthShape: MouthShape
) {
    val mouthY = centerY + headRadius * 0.38f

    when (state) {
        AvatarState.SPEAKING -> {
            // Real-time animated viseme phoneme shape
            val baseW = headRadius * 0.36f * mouthShape.widthScale
            val baseH = headRadius * 0.28f * mouthShape.openness

            if (mouthShape == MouthShape.CLOSED) {
                // Closed smile line
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(centerX - baseW / 2, mouthY),
                    end = Offset(centerX + baseW / 2, mouthY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            } else {
                // Open vocalizing mouth cavity
                drawOval(
                    color = Color(0xFF881337), // Dark red mouth cavity
                    topLeft = Offset(centerX - baseW / 2, mouthY - baseH / 2),
                    size = Size(baseW, baseH)
                )
                // Tongue
                drawOval(
                    color = Color(0xFFFB7185),
                    topLeft = Offset(centerX - baseW * 0.35f, mouthY + baseH * 0.05f),
                    size = Size(baseW * 0.7f, baseH * 0.55f)
                )
                // Outline
                drawOval(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(centerX - baseW / 2, mouthY - baseH / 2),
                    size = Size(baseW, baseH),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        AvatarState.HAPPY -> {
            // Broad joyful open smile
            val smileW = headRadius * 0.42f
            val smileH = headRadius * 0.22f
            val smilePath = Path().apply {
                moveTo(centerX - smileW / 2, mouthY)
                quadraticBezierTo(centerX, mouthY + smileH, centerX + smileW / 2, mouthY)
                close()
            }
            drawPath(smilePath, Color(0xFFBE123C))
            drawPath(smilePath, Color(0xFF1E293B), style = Stroke(width = 3.dp.toPx()))
        }

        AvatarState.ALERT -> {
            // Small O-shape surprise/alert mouth
            drawCircle(Color(0xFF881337), headRadius * 0.10f, Offset(centerX, mouthY))
            drawCircle(Color(0xFF1E293B), headRadius * 0.10f, Offset(centerX, mouthY), style = Stroke(width = 2.dp.toPx()))
        }

        AvatarState.LOCKED -> {
            // Flat straight guarded line
            drawLine(
                color = Color(0xFF64748B),
                start = Offset(centerX - headRadius * 0.16f, mouthY),
                end = Offset(centerX + headRadius * 0.16f, mouthY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        else -> {
            // Gentle resting curved smile (IDLE, THINKING, SLEEPING)
            val restingW = headRadius * 0.22f
            val restingPath = Path().apply {
                moveTo(centerX - restingW / 2, mouthY)
                quadraticBezierTo(centerX, mouthY + headRadius * 0.08f, centerX + restingW / 2, mouthY)
            }
            drawPath(restingPath, Color(0xFF1E293B), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/**
 * Body and Outfit rendering.
 */
private fun DrawScope.drawBodyOutfit(
    centerX: Float,
    centerY: Float,
    headRadius: Float,
    outfit: AvatarOutfit,
    character: CompanionCharacter,
    breathingScale: Float
) {
    val bodyTop = centerY + headRadius * 0.75f
    val bodyW = headRadius * 1.8f * breathingScale
    val bodyH = headRadius * 1.2f

    // Base body curves
    drawRoundRect(
        color = outfit.baseColor,
        topLeft = Offset(centerX - bodyW / 2, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(24f, 24f)
    )

    when (outfit) {
        AvatarOutfit.HOODIE -> {
            // Tech Hoodie with drawstrings
            drawCircle(
                color = outfit.accentColor.copy(alpha = 0.2f),
                radius = headRadius * 0.18f,
                center = Offset(centerX, bodyTop + headRadius * 0.4f)
            )
            // Left drawstring
            drawLine(outfit.accentColor, Offset(centerX - headRadius * 0.2f, bodyTop + 4f), Offset(centerX - headRadius * 0.2f, bodyTop + headRadius * 0.45f), 3.dp.toPx(), cap = StrokeCap.Round)
            // Right drawstring
            drawLine(outfit.accentColor, Offset(centerX + headRadius * 0.2f, bodyTop + 4f), Offset(centerX + headRadius * 0.2f, bodyTop + headRadius * 0.45f), 3.dp.toPx(), cap = StrokeCap.Round)
        }

        AvatarOutfit.BLAZER -> {
            // White shirt collar V
            val collarPath = Path().apply {
                moveTo(centerX - headRadius * 0.3f, bodyTop)
                lineTo(centerX, bodyTop + headRadius * 0.45f)
                lineTo(centerX + headRadius * 0.3f, bodyTop)
                close()
            }
            drawPath(collarPath, Color.White)
            // Red necktie
            val tiePath = Path().apply {
                moveTo(centerX - headRadius * 0.07f, bodyTop + headRadius * 0.2f)
                lineTo(centerX + headRadius * 0.07f, bodyTop + headRadius * 0.2f)
                lineTo(centerX + headRadius * 0.10f, bodyTop + headRadius * 0.7f)
                lineTo(centerX, bodyTop + headRadius * 0.85f)
                lineTo(centerX - headRadius * 0.10f, bodyTop + headRadius * 0.7f)
                close()
            }
            drawPath(tiePath, Color(0xFFDC2626))
        }

        AvatarOutfit.KURTA_VESHTI -> {
            // Traditional Tamil silk Kurta with gold zari angavastram
            val zariPath = Path().apply {
                moveTo(centerX - bodyW * 0.45f, bodyTop)
                lineTo(centerX + bodyW * 0.2f, bodyTop + bodyH)
                lineTo(centerX + bodyW * 0.35f, bodyTop + bodyH)
                lineTo(centerX - bodyW * 0.3f, bodyTop)
                close()
            }
            drawPath(zariPath, Color(0xFFEAB308)) // Gold zari border
        }

        AvatarOutfit.CASUAL -> {
            // Graphic AI spark emblem on chest
            drawCircle(outfit.accentColor, headRadius * 0.12f, Offset(centerX, bodyTop + headRadius * 0.38f))
        }
    }
}

/**
 * State decoration badges (Thinking sparkles, Sleeping Zzz, Locked padlock, Alert exclamation).
 */
private fun DrawScope.drawStateDecorations(
    centerX: Float,
    centerY: Float,
    headRadius: Float,
    state: AvatarState,
    isStatic: Boolean
) {
    val decoX = centerX + headRadius * 0.85f
    val decoY = centerY - headRadius * 0.65f

    when (state) {
        AvatarState.THINKING -> {
            // Thinking orbiters / sparkles
            drawCircle(Color(0xFFFBBF24), 5.dp.toPx(), Offset(decoX, decoY))
            drawCircle(Color(0xFF38BDF8), 4.dp.toPx(), Offset(decoX + 16f, decoY - 14f))
            drawCircle(Color(0xFFA855F7), 3.dp.toPx(), Offset(decoX + 28f, decoY + 4f))
        }

        AvatarState.SLEEPING -> {
            // Gentle sleep particles (represented by curved soft nodes)
            drawCircle(Color(0xFF94A3B8).copy(alpha = 0.7f), 6.dp.toPx(), Offset(decoX, decoY))
            drawCircle(Color(0xFF94A3B8).copy(alpha = 0.5f), 8.dp.toPx(), Offset(decoX + 16f, decoY - 20f))
            drawCircle(Color(0xFF94A3B8).copy(alpha = 0.3f), 10.dp.toPx(), Offset(decoX + 32f, decoY - 42f))
        }

        AvatarState.ALERT -> {
            // Red/Orange alert exclamation badge
            val badgeRadius = 14.dp.toPx()
            drawCircle(Color(0xFFEF4444), badgeRadius, Offset(decoX, decoY))
            drawCircle(Color.White, 3.dp.toPx(), Offset(decoX, decoY + 5.dp.toPx()))
            drawLine(Color.White, Offset(decoX, decoY - 6.dp.toPx()), Offset(decoX, decoY + 1.dp.toPx()), 3.dp.toPx(), cap = StrokeCap.Round)
        }

        AvatarState.LOCKED -> {
            // Padlock badge on top corner
            val badgeRadius = 14.dp.toPx()
            drawCircle(Color(0xFF475569), badgeRadius, Offset(decoX, decoY))
            drawRoundRect(Color(0xFFFBBF24), Offset(decoX - 6.dp.toPx(), decoY - 2.dp.toPx()), Size(12.dp.toPx(), 9.dp.toPx()), CornerRadius(2f, 2f))
            drawCircle(Color(0xFFFBBF24), 4.dp.toPx(), Offset(decoX, decoY - 4.dp.toPx()), style = Stroke(width = 2.dp.toPx()))
        }

        AvatarState.HAPPY -> {
            // Celebration stars
            drawCircle(Color(0xFFFBBF24), 6.dp.toPx(), Offset(decoX, decoY))
            drawCircle(Color(0xFFF472B6), 5.dp.toPx(), Offset(centerX - headRadius * 0.85f, decoY))
        }

        else -> Unit
    }
}
