package com.maran.ai.ui.screens.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maran.ai.data.call.CallLogItem
import com.maran.ai.data.call.CallLogsRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed class CallLogsUiState {
    object Loading : CallLogsUiState()
    data class Success(val calls: List<CallLogItem>) : CallLogsUiState()
    data class Error(val message: String, val isNotConnected: Boolean = false) : CallLogsUiState()
}

enum class UrgencyFilter(val label: String) {
    ALL("All"),
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low")
}

class CallLogsViewModel(
    val repository: CallLogsRepository = CallLogsRepository()
) : ViewModel() {

    private val _rawCalls = MutableStateFlow<List<CallLogItem>>(emptyList())

    private val _uiState = MutableStateFlow<CallLogsUiState>(CallLogsUiState.Loading)
    val uiState: StateFlow<CallLogsUiState> = _uiState.asStateFlow()

    private val _selectedFilter = MutableStateFlow(UrgencyFilter.ALL)
    val selectedFilter: StateFlow<UrgencyFilter> = _selectedFilter.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val filteredCalls: StateFlow<List<CallLogItem>> = combine(_rawCalls, _selectedFilter) { calls, filter ->
        when (filter) {
            UrgencyFilter.ALL -> calls
            UrgencyFilter.HIGH -> calls.filter { it.urgency.equals("High", ignoreCase = true) }
            UrgencyFilter.MEDIUM -> calls.filter { it.urgency.equals("Medium", ignoreCase = true) }
            UrgencyFilter.LOW -> calls.filter { it.urgency.equals("Low", ignoreCase = true) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadCallLogs()
    }

    fun setUrgencyFilter(filter: UrgencyFilter) {
        _selectedFilter.value = filter
    }

    fun loadCallLogs(isPullToRefresh: Boolean = false) {
        viewModelScope.launch {
            if (isPullToRefresh) {
                _isRefreshing.value = true
            } else if (_rawCalls.value.isEmpty()) {
                _uiState.value = CallLogsUiState.Loading
            }

            val result = repository.fetchRecentCallLogs(limit = 50)
            result.onSuccess { items ->
                _rawCalls.value = items
                _uiState.value = CallLogsUiState.Success(items)

                // Trigger Avatar ALERT state if high urgency call detected
                items.firstOrNull { it.urgency.equals("High", ignoreCase = true) }?.let { urgentCall ->
                    com.maran.ai.avatar.manager.AvatarStateManager.getInstance().setAlert(
                        "Urgent call from ${urgentCall.callerName ?: urgentCall.callerNumber}!"
                    )
                }
            }.onFailure { error ->
                if (_rawCalls.value.isEmpty()) {
                    val msg = error.localizedMessage ?: "Could not reach Guardian server"
                    val isConnectionIssue = msg.contains("Failed to connect", ignoreCase = true) ||
                            msg.contains("Unable to resolve", ignoreCase = true) ||
                            msg.contains("timeout", ignoreCase = true) ||
                            msg.contains("ECONNREFUSED", ignoreCase = true)
                    _uiState.value = CallLogsUiState.Error(
                        message = msg,
                        isNotConnected = isConnectionIssue
                    )
                }
            }

            _isRefreshing.value = false
        }
    }
}
