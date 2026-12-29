package com.maran.ai.avatar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maran.ai.avatar.manager.AvatarStateManager
import com.maran.ai.avatar.model.AvatarConfig
import com.maran.ai.avatar.model.AvatarState
import com.maran.ai.avatar.model.MouthShape

@Composable
fun AvatarCompanionView(
    config: AvatarConfig,
    stateManager: AvatarStateManager = AvatarStateManager.getInstance(),
    size: Dp = 160.dp,
    showSpeechBubble: Boolean = true,
    showStateBadge: Boolean = true,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val currentState by stateManager.currentState.collectAsState()
    val mouthShape by stateManager.currentMouthShape.collectAsState()
    val speechText by stateManager.speechText.collectAsState()

    var isPressed by remember { mutableStateOf(false) }
    val tapScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(),
        label = "avatar_tap_scale"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Speech Bubble
        if (showSpeechBubble && config.speechBubbleEnabled) {
            AnimatedVisibility(
                visible = !speechText.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                speechText?.let { text ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 4.dp,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .widthIn(max = 280.dp)
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Animated Avatar Canvas
        Box(
            modifier = Modifier
                .size(size)
                .scale(tapScale)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    isPressed = true
                    stateManager.interact()
                    onTap?.invoke()
                    isPressed = false
                },
            contentAlignment = Alignment.Center
        ) {
            AvatarRenderer(
                state = currentState,
                config = config,
                mouthShape = mouthShape,
                modifier = Modifier.fillMaxSize()
            )
        }

        // State Badge Pill
        if (showStateBadge) {
            Spacer(modifier = Modifier.height(4.dp))
            AvatarStateBadge(state = currentState)
        }
    }
}

/**
 * Visual status badge reflecting current behavior.
 */
@Composable
private fun AvatarStateBadge(state: AvatarState) {
    val (bgColor, textColor, text) = when (state) {
        AvatarState.IDLE -> Triple(Color(0xFFE2E8F0), Color(0xFF475569), "Online")
        AvatarState.LISTENING -> Triple(Color(0xFFDBEAFE), Color(0xFF2563EB), "Listening...")
        AvatarState.THINKING -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), "Thinking...")
        AvatarState.SPEAKING -> Triple(Color(0xFFDCFCE7), Color(0xFF16A34A), "Speaking...")
        AvatarState.HAPPY -> Triple(Color(0xFFFCE7F3), Color(0xFFDB2777), "Happy!")
        AvatarState.ALERT -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), "Alert!")
        AvatarState.LOCKED -> Triple(Color(0xFFF1F5F9), Color(0xFF64748B), "Locked")
        AvatarState.SLEEPING -> Triple(Color(0xFFEDE9FE), Color(0xFF7C3AED), "Sleeping")
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(textColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
