package com.kurama.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kurama.app.llm.ChatMessage
import com.kurama.app.settings.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    val showError: Boolean = false,
)

class ChatViewModel(private val settings: AppSettings) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    /** Sends the user's text to the selected provider and appends the reply. */
    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _state.value.isThinking) return

        val history = _state.value.messages + ChatMessage(ChatMessage.Role.USER, trimmed)
        _state.value = _state.value.copy(messages = history, isThinking = true, showError = false)

        viewModelScope.launch {
            val result = settings.currentProvider().reply(history)
            _state.value = result.fold(
                onSuccess = { reply ->
                    _state.value.copy(
                        messages = _state.value.messages + ChatMessage(ChatMessage.Role.ASSISTANT, reply),
                        isThinking = false,
                    )
                },
                onFailure = {
                    _state.value.copy(isThinking = false, showError = true)
                },
            )
        }
    }

    class Factory(private val settings: AppSettings) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ChatViewModel(settings) as T
    }
}
