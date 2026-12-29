package com.maran.ai.ui.screens.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.maran.ai.security.SecurityManager

@Composable
fun LockScreen(
    securityManager: SecurityManager,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val isPinAlreadySet = remember { securityManager.isPinSet() }

    // Setup mode state (if PIN is not set yet)
    var isSettingUpPin by remember { mutableStateOf(!isPinAlreadySet) }
    var setupInitialPin by remember { mutableStateOf("") }
    var isConfirmingSetupPin by remember { mutableStateOf(false) }

    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Biometric prompt launcher helper
    val launchBiometricPrompt = remember {
        {
            try {
                if (context is FragmentActivity && securityManager.canAuthenticateBiometrics()) {
                    val executor = ContextCompat.getMainExecutor(context)
                    val prompt = BiometricPrompt(
                        context,
                        executor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                super.onAuthenticationSucceeded(result)
                                com.maran.ai.avatar.manager.AvatarStateManager.getInstance().setLocked(false)
                                securityManager.unlock()
                                onUnlocked()
                            }

                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                super.onAuthenticationError(errorCode, errString)
                                // User can always use PIN fallback
                                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                                ) {
                                    errorMessage = errString.toString()
                                }
                            }
                        }
                    )

                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock MARAN AI")
                        .setSubtitle("Use Biometric to access your private vault & assistant")
                        .setNegativeButtonText("Use PIN")
                        .setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                    BiometricManager.Authenticators.BIOMETRIC_WEAK
                        )
                        .build()

                    prompt.authenticate(promptInfo)
                }
            } catch (t: Throwable) {
                android.util.Log.e("LockScreen", "Biometric authentication failed to initialize/launch: ${t.message}", t)
                errorMessage = "Biometrics unavailable. Please enter your 4-digit PIN."
            }
        }
    }

    // Auto-launch biometrics on launch if PIN is already configured
    LaunchedEffect(Unit) {
        if (!isSettingUpPin && securityManager.canAuthenticateBiometrics()) {
            launchBiometricPrompt()
        }
    }

    // Process complete 4-digit PIN input
    LaunchedEffect(enteredPin) {
        if (enteredPin.length == 4) {
            if (isSettingUpPin) {
                if (!isConfirmingSetupPin) {
                    setupInitialPin = enteredPin
                    enteredPin = ""
                    isConfirmingSetupPin = true
                    errorMessage = null
                } else {
                    if (enteredPin == setupInitialPin) {
                        securityManager.setPin(enteredPin)
                        securityManager.unlock()
                        onUnlocked()
                    } else {
                        errorMessage = "PINs do not match. Try again."
                        enteredPin = ""
                        isConfirmingSetupPin = false
                        setupInitialPin = ""
                    }
                }
            } else {
                val verified = securityManager.verifyPin(enteredPin)
                if (verified) {
                    com.maran.ai.avatar.manager.AvatarStateManager.getInstance().setLocked(false)
                    onUnlocked()
                } else {
                    errorMessage = "Incorrect PIN. Please try again."
                    enteredPin = ""
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Header Section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val config by com.maran.ai.MaranApplication.instance.avatarPreferencesRepository.config.collectAsState()
                val stateManager = remember { com.maran.ai.avatar.manager.AvatarStateManager.getInstance() }

                LaunchedEffect(Unit) {
                    stateManager.setLocked(true)
                }

                com.maran.ai.avatar.ui.AvatarCompanionView(
                    config = config,
                    stateManager = stateManager,
                    size = 110.dp,
                    showSpeechBubble = true,
                    showStateBadge = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "MARAN AI",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = when {
                        isSettingUpPin && !isConfirmingSetupPin -> "Create a 4-digit security PIN"
                        isSettingUpPin && isConfirmingSetupPin -> "Confirm your 4-digit security PIN"
                        else -> "Enter your 4-digit security PIN"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(28.dp))

                // 4 PIN Dots Indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { index ->
                        val isFilled = index < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFilled) MaterialTheme.colorScheme.primary
                                    else Color.Transparent
                                )
                                .border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                // Error message
                AnimatedVisibility(visible = errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }

            // Numeric Keypad
            Keypad(
                canUseBiometric = !isSettingUpPin && securityManager.canAuthenticateBiometrics(),
                onDigit = { digit ->
                    if (enteredPin.length < 4) {
                        errorMessage = null
                        enteredPin += digit
                    }
                },
                onBackspace = {
                    if (enteredPin.isNotEmpty()) {
                        errorMessage = null
                        enteredPin = enteredPin.dropLast(1)
                    }
                },
                onBiometric = launchBiometricPrompt
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Keypad(
    canUseBiometric: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("BIO", "0", "DEL")
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    when (key) {
                        "BIO" -> {
                            if (canUseBiometric) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onBiometric),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = "Biometric Login",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(72.dp))
                            }
                        }
                        "DEL" -> {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onBackspace),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Backspace,
                                    contentDescription = "Backspace",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { onDigit(key) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
