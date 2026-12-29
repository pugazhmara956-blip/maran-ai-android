package com.maran.ai.avatar.manager

import com.maran.ai.avatar.model.AvatarState
import com.maran.ai.avatar.model.MouthShape
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Central state coordinator for MARAN AI's animated companion avatar.
 * Handles transitions, auto-reversions, and lip-sync state.
 */
class AvatarStateManager private constructor() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var temporaryStateJob: Job? = null

    private val _currentState = MutableStateFlow(AvatarState.IDLE)
    val currentState: StateFlow<AvatarState> = _currentState.asStateFlow()

    private val _currentMouthShape = MutableStateFlow(MouthShape.CLOSED)
    val currentMouthShape: StateFlow<MouthShape> = _currentMouthShape.asStateFlow()

    private val _speechText = MutableStateFlow<String?>(null)
    val speechText: StateFlow<String?> = _speechText.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _isSleeping = MutableStateFlow(false)
    val isSleeping: StateFlow<Boolean> = _isSleeping.asStateFlow()

    // Cache baseline state when entering temporary reactions
    private var baselineState: AvatarState = AvatarState.IDLE

    fun setIdle() {
        if (_isLocked.value) {
            _currentState.value = AvatarState.LOCKED
            return
        }
        if (_isSleeping.value) {
            _currentState.value = AvatarState.SLEEPING
            return
        }
        temporaryStateJob?.cancel()
        baselineState = AvatarState.IDLE
        _currentState.value = AvatarState.IDLE
        _currentMouthShape.value = MouthShape.CLOSED
    }

    fun setListening() {
        if (_isLocked.value) return
        temporaryStateJob?.cancel()
        baselineState = AvatarState.LISTENING
        _currentState.value = AvatarState.LISTENING
        _speechText.value = "Listening to you... / கேட்கிறேன்..."
    }

    fun setThinking() {
        if (_isLocked.value) return
        temporaryStateJob?.cancel()
        baselineState = AvatarState.THINKING
        _currentState.value = AvatarState.THINKING
        _speechText.value = "Thinking... / யோசிக்கிறேன்..."
        _currentMouthShape.value = MouthShape.CLOSED
    }

    fun setSpeaking(text: String) {
        if (_isLocked.value) return
        temporaryStateJob?.cancel()
        baselineState = AvatarState.SPEAKING
        _currentState.value = AvatarState.SPEAKING
        _speechText.value = text
    }

    fun setMouthShape(shape: MouthShape) {
        _currentMouthShape.value = shape
    }

    /**
     * Triggered on completing tasks, approving actions, or user compliments.
     */
    fun setHappy(reason: String = "Great job! / அருமை!", durationMs: Long = 3500L) {
        if (_isLocked.value) return
        temporaryStateJob?.cancel()
        _currentState.value = AvatarState.HAPPY
        _speechText.value = reason
        _currentMouthShape.value = MouthShape.WIDE

        temporaryStateJob = scope.launch {
            delay(durationMs)
            _currentState.value = if (baselineState == AvatarState.HAPPY) AvatarState.IDLE else baselineState
            _speechText.value = null
            _currentMouthShape.value = MouthShape.CLOSED
        }
    }

    /**
     * Triggered on urgent missed calls or alarm reminders.
     */
    fun setAlert(message: String, durationMs: Long = 5000L) {
        if (_isLocked.value) return
        temporaryStateJob?.cancel()
        _currentState.value = AvatarState.ALERT
        _speechText.value = message
        _currentMouthShape.value = MouthShape.OPEN

        temporaryStateJob = scope.launch {
            delay(durationMs)
            _currentState.value = baselineState
            _speechText.value = null
            _currentMouthShape.value = MouthShape.CLOSED
        }
    }

    /**
     * App lock screen state.
     */
    fun setLocked(locked: Boolean) {
        _isLocked.value = locked
        if (locked) {
            temporaryStateJob?.cancel()
            _currentState.value = AvatarState.LOCKED
            _speechText.value = "App is locked / பாதுகாக்கப்பட்டது"
            _currentMouthShape.value = MouthShape.CLOSED
        } else {
            _currentState.value = AvatarState.HAPPY
            _speechText.value = "Welcome back, Maran! / வணக்கம் மாறன்!"
            temporaryStateJob = scope.launch {
                delay(2000L)
                setIdle()
                _speechText.value = null
            }
        }
    }

    /**
     * Standby sleep mode.
     */
    fun setSleeping(sleeping: Boolean) {
        _isSleeping.value = sleeping
        if (sleeping) {
            temporaryStateJob?.cancel()
            _currentState.value = AvatarState.SLEEPING
            _speechText.value = "Zzz..."
            _currentMouthShape.value = MouthShape.CLOSED
        } else {
            setIdle()
            _speechText.value = null
        }
    }

    /**
     * Interactive tap reaction when Maran taps the companion avatar.
     */
    fun interact(customReaction: String? = null) {
        if (_isLocked.value) return
        val friendlyGreetings = listOf(
            "Vanakkam Maran! / வணக்கம் மாறன்!",
            "Eppadi irukinga? / எப்படி இருக்கீங்க?",
            "Always here for you! / எப்போதும் உங்களுடன்!",
            "Maran AI ready! / மாறன் தயார்!"
        )
        val text = customReaction ?: friendlyGreetings.random()
        setHappy(reason = text, durationMs = 3000L)
    }

    fun clearSpeechText() {
        _speechText.value = null
    }

    companion object {
        @Volatile
        private var instance: AvatarStateManager? = null

        fun getInstance(): AvatarStateManager {
            return instance ?: synchronized(this) {
                instance ?: AvatarStateManager().also { instance = it }
            }
        }
    }
}
