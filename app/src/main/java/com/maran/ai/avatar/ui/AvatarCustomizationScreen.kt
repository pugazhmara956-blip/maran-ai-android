package com.maran.ai.avatar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maran.ai.avatar.data.AvatarPreferencesRepository
import com.maran.ai.avatar.manager.AvatarStateManager
import com.maran.ai.avatar.model.*
import com.maran.ai.avatar.tts.AvatarSpeechManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarCustomizationScreen(
    preferencesRepository: AvatarPreferencesRepository,
    stateManager: AvatarStateManager = AvatarStateManager.getInstance(),
    modifier: Modifier = Modifier
) {
    val config by preferencesRepository.config.collectAsState()
    val context = LocalContext.current
    val speechManager = remember { AvatarSpeechManager(context, stateManager) }

    DisposableEffect(Unit) {
        onDispose {
            speechManager.shutdown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Face,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Avatar Companion",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Live Interactive Preview Stage
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = config.background.startColor
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AvatarCompanionView(
                            config = config,
                            stateManager = stateManager,
                            size = 180.dp,
                            showSpeechBubble = true,
                            showStateBadge = true
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Quick Test State Chips
                        Text(
                            text = "Live State Preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { stateManager.setListening() },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Listen", fontSize = 12.sp)
                            }
                            FilledTonalButton(
                                onClick = { stateManager.setThinking() },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Think", fontSize = 12.sp)
                            }
                            FilledTonalButton(
                                onClick = {
                                    speechManager.speak("வணக்கம் மாறன்! நான் உங்கள் மாறன் AI companion.")
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Speak", fontSize = 12.sp)
                            }
                            FilledTonalButton(
                                onClick = { stateManager.setHappy("Completed! / அருமை!") },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Happy", fontSize = 12.sp)
                            }
                            FilledTonalButton(
                                onClick = { stateManager.setAlert("Urgent Missed Call!") },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Alert", fontSize = 12.sp)
                            }
                            FilledTonalButton(
                                onClick = { stateManager.setIdle() },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Idle", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // 2. Companion Character Selector
            item {
                SectionHeader(title = "Companion Character", subtitle = "Choose your AI mascot style")
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompanionCharacter.values().forEach { character ->
                        val isSelected = config.character == character
                        SelectableCard(
                            title = character.title,
                            subtitle = character.description,
                            isSelected = isSelected,
                            colorIndicator = character.primaryColor,
                            onClick = { preferencesRepository.updateCharacter(character) }
                        )
                    }
                }
            }

            // 3. Outfits
            item {
                SectionHeader(title = "Wardrobe & Outfit", subtitle = "Dress your assistant for the occasion")
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvatarOutfit.values().forEach { outfit ->
                        val isSelected = config.outfit == outfit
                        SelectableCard(
                            title = outfit.title,
                            subtitle = "Primary: #${outfit.baseColor.value.toString(16).take(6)}",
                            isSelected = isSelected,
                            colorIndicator = outfit.baseColor,
                            onClick = { preferencesRepository.updateOutfit(outfit) }
                        )
                    }
                }
            }

            // 4. Sunglasses & Eyewear
            item {
                SectionHeader(title = "Eyewear & Sunglasses", subtitle = "Add accessories and shades")
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarEyewear.values().forEach { eyewear ->
                        val isSelected = config.eyewear == eyewear
                        FilterChip(
                            selected = isSelected,
                            onClick = { preferencesRepository.updateEyewear(eyewear) },
                            label = { Text(eyewear.title) }
                        )
                    }
                }
            }

            // 5. Background Atmosphere
            item {
                SectionHeader(title = "Background Atmosphere", subtitle = "Atmospheric setting for your companion")
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarBackground.values().forEach { bg ->
                        val isSelected = config.background == bg
                        FilterChip(
                            selected = isSelected,
                            onClick = { preferencesRepository.updateBackground(bg) },
                            label = { Text(bg.title) }
                        )
                    }
                }
            }

            // 6. Battery Saver & Performance Settings (tailored for Vivo Y100)
            item {
                SectionHeader(title = "Battery & Performance Mode", subtitle = "Optimize power consumption on your Vivo Y100")
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimationBatteryMode.values().forEach { mode ->
                        val isSelected = config.batteryMode == mode
                        SelectableCard(
                            title = mode.title,
                            subtitle = mode.description,
                            isSelected = isSelected,
                            colorIndicator = when (mode) {
                                AnimationBatteryMode.FULL_60FPS -> Color(0xFF10B981)
                                AnimationBatteryMode.BATTERY_SAVER_15FPS -> Color(0xFFF59E0B)
                                AnimationBatteryMode.STATIC_OFF -> Color(0xFF6B7280)
                            },
                            onClick = { preferencesRepository.updateBatteryMode(mode) }
                        )
                    }
                }
            }

            // 7. Voice Customization
            item {
                SectionHeader(title = "Voice & Text-To-Speech", subtitle = "Configure speech tone and language")
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Speech Rate: ${String.format("%.1fx", config.voiceSettings.speechRate)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Slider(
                            value = config.voiceSettings.speechRate,
                            onValueChange = { rate ->
                                val updated = config.voiceSettings.copy(speechRate = rate)
                                preferencesRepository.updateVoiceSettings(updated)
                                speechManager.applyVoiceSettings(updated)
                            },
                            valueRange = 0.6f..1.5f,
                            steps = 8
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Voice Pitch: ${String.format("%.1fx", config.voiceSettings.pitch)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Slider(
                            value = config.voiceSettings.pitch,
                            onValueChange = { pitch ->
                                val updated = config.voiceSettings.copy(pitch = pitch)
                                preferencesRepository.updateVoiceSettings(updated)
                                speechManager.applyVoiceSettings(updated)
                            },
                            valueRange = 0.7f..1.4f,
                            steps = 7
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Language: ${if (config.voiceSettings.languageCode == "ta-IN") "Tamil (தமிழ்)" else "English (Indian)"}")
                            FilledTonalButton(
                                onClick = {
                                    val nextLang = if (config.voiceSettings.languageCode == "ta-IN") "en-IN" else "ta-IN"
                                    val updated = config.voiceSettings.copy(languageCode = nextLang)
                                    preferencesRepository.updateVoiceSettings(updated)
                                    speechManager.applyVoiceSettings(updated)
                                }
                            ) {
                                Text("Switch")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SelectableCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    colorIndicator: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        tonalElevation = if (isSelected) 4.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colorIndicator)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
