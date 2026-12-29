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
import com.maran.ai.ui.screens.approvals.ApprovalsScreen
import com.maran.ai.ui.screens.approvals.ApprovalsViewModel
import com.maran.ai.ui.screens.calls.CallLogsViewModel
import com.maran.ai.ui.screens.calls.CallSummaryScreen
import com.maran.ai.ui.screens.chat.ChatScreen
import com.maran.ai.ui.screens.chat.ChatViewModel
import com.maran.ai.ui.screens.lock.LockScreen
import com.maran.ai.ui.screens.reminders.RemindersScreen
import com.maran.ai.ui.screens.settings.SettingsScreen
import com.maran.ai.ui.screens.settings.SettingsViewModel
import com.maran.ai.ui.screens.vault.MemoryVaultScreen
import com.maran.ai.ui.theme.MaranAITheme

class MainActivity : FragmentActivity() {

    private val chatViewModel: ChatViewModel by viewModels()
    private val callLogsViewModel: CallLogsViewModel by viewModels()
    private val approvalsViewModel: ApprovalsViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()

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

        try {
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
                            chatViewModel = chatViewModel,
                            callLogsViewModel = callLogsViewModel,
                            approvalsViewModel = approvalsViewModel,
                            settingsViewModel = settingsViewModel,
                            onLockApp = { isAppLocked = true }
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            android.util.Log.e("MainActivity", "Fatal crash during MainActivity.onCreate: ${t.message}", t)
            com.maran.ai.crash.CrashLogger.reportCrash(this, t)
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            val app = application as? MaranApplication
            if (app != null && !app.securityManager.isUnlocked) {
                isAppLocked = true
            }
        } catch (_: Throwable) {}
    }

    override fun onStop() {
        super.onStop()
        try {
            val app = application as? MaranApplication
            app?.securityManager?.lock()
            isAppLocked = true
        } catch (_: Throwable) {}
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
    chatViewModel: ChatViewModel,
    callLogsViewModel: CallLogsViewModel,
    approvalsViewModel: ApprovalsViewModel,
    settingsViewModel: SettingsViewModel,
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
                    viewModel = chatViewModel,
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

            composable(Screen.Calls.route) {
                CallSummaryScreen(
                    viewModel = callLogsViewModel,
                    onNavigateToSettings = {
                        navController.navigate(Screen.Settings.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(Screen.Approvals.route) {
                ApprovalsScreen(
                    viewModel = approvalsViewModel,
                    onNavigateToSettings = {
                        navController.navigate(Screen.Settings.route) {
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
                RemindersScreen(viewModel = chatViewModel)
            }

            composable(Screen.Vault.route) {
                MemoryVaultScreen(viewModel = chatViewModel)
            }

            composable(Screen.Settings.route) {
                SettingsScreen(viewModel = settingsViewModel)
            }
        }
    }
}
