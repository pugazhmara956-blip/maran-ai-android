package com.maran.ai.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Chat : Screen("chat", "Chat", Icons.Default.Chat)
    object Avatar : Screen("avatar", "Avatar", Icons.Default.Face)
    object Reminders : Screen("reminders", "Reminders", Icons.Default.Alarm)
    object Vault : Screen("vault", "Memory Vault", Icons.Default.Inventory2)

    companion object {
        val items = listOf(Chat, Avatar, Reminders, Vault)
    }
}
