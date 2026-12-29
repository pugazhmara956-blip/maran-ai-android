package com.maran.ai.ui.screens.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maran.ai.MaranApplication
import com.maran.ai.data.gemini.AssistantAction
import com.maran.ai.data.gemini.GeminiService
import com.maran.ai.data.model.ActionType
import com.maran.ai.data.model.ChatMessage
import com.maran.ai.data.model.Memory
import com.maran.ai.data.model.MessageSender
import com.maran.ai.data.model.Reminder
import com.maran.ai.data.voice.SpeechRecognizerHelper
import com.maran.ai.data.voice.VoiceState
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MaranApplication
    private val geminiService by lazy { GeminiService() }
    val speechHelper by lazy { SpeechRecognizerHelper(application) }

    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = "Vanakkam nanba! I am MARAN AI (மாறன்), your loyal personal assistant.\nI speak English, Tamil, and Tanglish. Ask me anything, tell me facts to remember, or set reminders!"
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Default voice language: Tamil India ("ta-IN"), fallback to English ("en-IN")
    private val _voiceLanguage = MutableStateFlow("ta-IN")
    val voiceLanguage: StateFlow<String> = _voiceLanguage.asStateFlow()

    val allMemories: StateFlow<List<Memory>> = flow {
        try {
            emitAll(app.database.memoryDao().getAllMemories())
        } catch (t: Throwable) {
            android.util.Log.e("ChatViewModel", "Failed to query memories lazily: ${t.message}", t)
            emit(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeReminders: StateFlow<List<Reminder>> = flow {
        try {
            emitAll(app.database.reminderDao().getActiveReminders())
        } catch (t: Throwable) {
            android.util.Log.e("ChatViewModel", "Failed to query active reminders lazily: ${t.message}", t)
            emit(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedReminders: StateFlow<List<Reminder>> = flow {
        try {
            emitAll(app.database.reminderDao().getCompletedReminders())
        } catch (t: Throwable) {
            android.util.Log.e("ChatViewModel", "Failed to query completed reminders lazily: ${t.message}", t)
            emit(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Observe partial voice text lazily
        viewModelScope.launch {
            try {
                speechHelper.partialText.collect { partial ->
                    if (partial.isNotBlank()) {
                        _inputText.value = partial
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }

    fun toggleVoiceLanguage() {
        _voiceLanguage.value = if (_voiceLanguage.value == "ta-IN") "en-IN" else "ta-IN"
    }

    fun startVoiceRecognition() {
        speechHelper.startListening(
            preferredLanguage = _voiceLanguage.value,
            onResult = { spokenText ->
                _inputText.value = spokenText
                sendMessage(spokenText)
            }
        )
    }

    fun stopVoiceRecognition() {
        speechHelper.stopListening()
    }

    fun sendMessage(textOverride: String? = null) {
        val query = (textOverride ?: _inputText.value).trim()
        if (query.isBlank()) return

        _inputText.value = ""
        val userMsg = ChatMessage(
            sender = MessageSender.USER,
            text = query
        )
        _messages.value = _messages.value + userMsg

        viewModelScope.launch {
            _isLoading.value = true
            try {
                // Prepare conversation history
                val history = _messages.value.takeLast(10).map {
                    (if (it.sender == MessageSender.USER) "USER" else "MODEL") to it.text
                }

                // Gather facts from memory vault for personalized prompt grounding
                val vaultFacts = allMemories.value.take(20).map { "[${it.category}] ${it.content}" }

                val reply = geminiService.generateResponse(
                    history = history,
                    currentVaultMemories = vaultFacts
                )

                var actionType: ActionType? = null
                var actionDetail: String? = null

                when (val action = reply.action) {
                    is AssistantAction.SaveMemory -> {
                        val memory = Memory(
                            category = action.category,
                            content = action.content
                        )
                        val insertedId = app.database.memoryDao().insertMemory(memory)
                        actionType = ActionType.SAVE_MEMORY
                        actionDetail = "Saved to Memory Vault: \"${action.content}\" (${action.category})"
                    }
                    is AssistantAction.SetReminder -> {
                        val reminder = Reminder(
                            title = action.title,
                            remindAt = action.remindAtMillis,
                            isCompleted = false
                        )
                        val reminderId = app.database.reminderDao().insertReminder(reminder)
                        app.reminderScheduler.schedule(
                            reminderId = reminderId,
                            title = action.title,
                            triggerAtMillis = action.remindAtMillis
                        )

                        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                        val timeStr = sdf.format(Date(action.remindAtMillis))
                        actionType = ActionType.SET_REMINDER
                        actionDetail = "Reminder set for $timeStr: \"${action.title}\""
                    }
                    null -> {}
                }

                val assistantMsg = ChatMessage(
                    sender = MessageSender.ASSISTANT,
                    text = reply.messageText,
                    actionType = actionType,
                    actionDetail = actionDetail
                )
                _messages.value = _messages.value + assistantMsg
            } catch (e: Exception) {
                _messages.value = _messages.value + ChatMessage(
                    sender = MessageSender.ASSISTANT,
                    text = "Ayyayo, error nanba: ${e.localizedMessage ?: "Unknown error"}"
                )
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun addManualReminder(title: String, timeMillis: Long) {
        viewModelScope.launch {
            val reminder = Reminder(
                title = title,
                remindAt = timeMillis,
                isCompleted = false
            )
            val id = app.database.reminderDao().insertReminder(reminder)
            app.reminderScheduler.schedule(id, title, timeMillis)
        }
    }

    fun toggleReminderCompleted(reminder: Reminder) {
        viewModelScope.launch {
            val updatedStatus = !reminder.isCompleted
            app.database.reminderDao().setCompleted(reminder.id, updatedStatus)
            if (updatedStatus) {
                app.reminderScheduler.cancel(reminder.id)
            } else {
                if (reminder.remindAt > System.currentTimeMillis()) {
                    app.reminderScheduler.schedule(reminder.id, reminder.title, reminder.remindAt)
                }
            }
        }
    }

    fun deleteReminder(reminder: Reminder) {
        viewModelScope.launch {
            app.reminderScheduler.cancel(reminder.id)
            app.database.reminderDao().deleteReminder(reminder)
        }
    }

    fun deleteMemory(memory: Memory) {
        viewModelScope.launch {
            app.database.memoryDao().deleteMemory(memory)
        }
    }

    fun addManualMemory(category: String, content: String) {
        viewModelScope.launch {
            val memory = Memory(
                category = category.trim().ifBlank { "general" },
                content = content.trim()
            )
            app.database.memoryDao().insertMemory(memory)
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechHelper.stopListening()
    }
}
