package com.maran.ai.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.maran.ai.MaranApplication
import com.maran.ai.avatar.ui.AvatarCustomizationScreen
import com.maran.ai.ui.navigation.MaranBottomNavBar
import com.maran.ai.ui.navigation.Screen
import com.maran.ai.ui.screens.chat.ChatScreen
import com.maran.ai.ui.screens.chat.ChatViewModel
import com.maran.ai.ui.screens.lock.LockScreen
import com.maran.ai.ui.screens.reminders.RemindersScreen
import com.maran.ai.ui.screens.vault.MemoryVaultScreen
import com.maran.ai.ui.theme.MaranAITheme

class MainActivity : FragmentActivity() {

    private val chatViewModel: ChatViewModel by viewModels()

    // App Lock State (locked by default on launch & background resume)
    private var isAppLocked by mutableStateOf(true)

    // Permission launcher for RECORD_AUDIO & POST_NOTIFICATIONS
    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Permissions granted or denied handled gracefully in UI
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Request essential runtime permissions on launch
        requestNecessaryPermissions()

        setContent {
            MaranAITheme {
                val app = application as MaranApplication

                if (isAppLocked) {
                    LockScreen(
                        securityManager = app.securityManager,
                        onUnlocked = {
                            isAppLocked = false
                        }
                    )
                } else {
                    MainAppScaffold(
                        viewModel = chatViewModel,
                        onLockApp = { isAppLocked = true }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as MaranApplication
        // If app lock is enabled, ensure locked state on resume if lock timed out
        if (!app.securityManager.isUnlocked) {
            isAppLocked = true
        }
    }

    override fun onStop() {
        super.onStop()
        val app = application as MaranApplication
        // Lock app on going to background to protect personal data
        app.securityManager.lock()
        isAppLocked = true
    }

    private fun requestNecessaryPermissions() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val ungranted = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (ungranted.isNotEmpty()) {
            requestPermissionsLauncher.launch(ungranted.toTypedArray())
        }
    }
}

@Composable
fun MainAppScaffold(
    viewModel: ChatViewModel,
    onLockApp: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Chat.route

    Scaffold(
        bottomBar = {
            MaranBottomNavBar(
                currentRoute = currentRoute,
                onNavigate = { screen ->
                    if (currentRoute != screen.route) {
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Chat.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Chat.route) {
                ChatScreen(
                    viewModel = viewModel,
                    onNavigateToReminders = {
                        navController.navigate(Screen.Reminders.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToVault = {
                        navController.navigate(Screen.Vault.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(Screen.Avatar.route) {
                val app = LocalContext.current.applicationContext as MaranApplication
                AvatarCustomizationScreen(preferencesRepository = app.avatarPreferencesRepository)
            }

            composable(Screen.Reminders.route) {
                RemindersScreen(viewModel = viewModel)
            }

            composable(Screen.Vault.route) {
                MemoryVaultScreen(viewModel = viewModel)
            }
        }
    }
}
