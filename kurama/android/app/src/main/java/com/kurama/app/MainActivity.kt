package com.kurama.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.kurama.app.settings.AppSettings
import com.kurama.app.ui.ChatScreen
import com.kurama.app.ui.ChatViewModel
import com.kurama.app.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val settings by lazy { AppSettings(applicationContext) }

    private val chatViewModel: ChatViewModel by viewModels {
        ChatViewModel.Factory(settings)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    KuramaApp()
                }
            }
        }
    }

    @Composable
    private fun KuramaApp() {
        var showSettings by rememberSaveable { mutableStateOf(false) }
        val chatState by chatViewModel.state.collectAsState()
        val providerId by settings.providerId.collectAsState()

        if (showSettings) {
            SettingsScreen(
                providers = settings.availableProviders,
                selectedId = providerId,
                onSelect = settings::selectProvider,
                onBack = { showSettings = false },
            )
        } else {
            ChatScreen(
                state = chatState,
                onSend = chatViewModel::send,
                onOpenSettings = { showSettings = true },
            )
        }
    }
}
