package com.maran.ai.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Chat : Screen("chat", "Chat", Icons.Default.Chat)
    object Calls : Screen("calls", "Calls", Icons.Default.Call)
    object Approvals : Screen("approvals", "Approvals", Icons.Default.CheckCircle)
    object Avatar : Screen("avatar", "Avatar", Icons.Default.Face)
    object Reminders : Screen("reminders", "Reminders", Icons.Default.Alarm)
    object Vault : Screen("vault", "Vault", Icons.Default.Inventory2)
    object Settings : Screen("settings", "Settings", Icons.Default.Settings)

    companion object {
        val items = listOf(Chat, Calls, Approvals, Avatar, Reminders, Vault, Settings)
    }
}
