package com.maran.ai.ui.screens.approvals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maran.ai.data.action.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ApprovalFilter(val label: String) {
    PENDING("Pending"),
    EXECUTED("Executed"),
    REJECTED("Rejected"),
    ALL("All")
}

sealed interface ApprovalsUiState {
    data object Loading : ApprovalsUiState
    data object Success : ApprovalsUiState
    data object Empty : ApprovalsUiState
    data class Error(val message: String, val isNotConnected: Boolean = false) : ApprovalsUiState
}

class ApprovalsViewModel(
    val repository: ActionsRepository = ActionsRepository()
) : ViewModel() {

    private val _actions = MutableStateFlow<List<PendingAction>>(emptyList())
    val actions: StateFlow<List<PendingAction>> = _actions.asStateFlow()

    private val _selectedFilter = MutableStateFlow(ApprovalFilter.PENDING)
    val selectedFilter: StateFlow<ApprovalFilter> = _selectedFilter.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _googleAuthStatus = MutableStateFlow(GoogleAuthStatus())
    val googleAuthStatus: StateFlow<GoogleAuthStatus> = _googleAuthStatus.asStateFlow()

    private val _actionInProgressId = MutableStateFlow<String?>(null)
    val actionInProgressId: StateFlow<String?> = _actionInProgressId.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    val pendingCount: StateFlow<Int> = _actions.combine(_selectedFilter) { list, _ ->
        list.count { it.status == ActionStatuses.PENDING }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val filteredActions: StateFlow<List<PendingAction>> = combine(_actions, _selectedFilter) { list, filter ->
        when (filter) {
            ApprovalFilter.PENDING -> list.filter { it.status == ActionStatuses.PENDING }
            ApprovalFilter.EXECUTED -> list.filter { it.status == ActionStatuses.EXECUTED }
            ApprovalFilter.REJECTED -> list.filter { it.status == ActionStatuses.REJECTED }
            ApprovalFilter.ALL -> list
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<ApprovalsUiState> = combine(
        _isLoading,
        filteredActions,
        _errorMessage
    ) { loading, list, error ->
        when {
            loading && list.isEmpty() -> ApprovalsUiState.Loading
            error != null && list.isEmpty() -> {
                val isConnectionIssue = error.contains("Failed to connect", ignoreCase = true) ||
                        error.contains("Unable to resolve", ignoreCase = true) ||
                        error.contains("timeout", ignoreCase = true)
                ApprovalsUiState.Error(error, isNotConnected = isConnectionIssue)
            }
            list.isEmpty() -> ApprovalsUiState.Empty
            else -> ApprovalsUiState.Success
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ApprovalsUiState.Loading)

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            _errorMessage.value = null
            checkGoogleAuth()
            loadActionsInternal()
            _isRefreshing.value = false
        }
    }

    fun setFilter(filter: ApprovalFilter) {
        _selectedFilter.value = filter
    }

    fun checkGoogleAuth() {
        viewModelScope.launch {
            repository.checkGoogleAuthStatus().onSuccess { status ->
                _googleAuthStatus.value = status
            }
        }
    }

    fun approveAction(action: PendingAction, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _actionInProgressId.value = action.id
            _errorMessage.value = null

            repository.approveAction(action.id)
                .onSuccess { updatedAction ->
                    _actions.value = _actions.value.map {
                        if (it.id == updatedAction.id) updatedAction else it
                    }
                    _successMessage.value = "Action \"${action.title}\" executed successfully!"
                    com.maran.ai.avatar.manager.AvatarStateManager.getInstance().setHappy(
                        "Action \"${action.title}\" executed! / முடிந்தது!"
                    )
                    onComplete()
                }
                .onFailure { error ->
                    _errorMessage.value = "Approval failed: ${error.message}"
                }

            _actionInProgressId.value = null
        }
    }

    fun rejectAction(action: PendingAction, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _actionInProgressId.value = action.id
            _errorMessage.value = null

            repository.rejectAction(action.id)
                .onSuccess { updatedAction ->
                    _actions.value = _actions.value.map {
                        if (it.id == updatedAction.id) updatedAction else it
                    }
                    _successMessage.value = "Action \"${action.title}\" rejected."
                    onComplete()
                }
                .onFailure { error ->
                    _errorMessage.value = "Rejection failed: ${error.message}"
                }

            _actionInProgressId.value = null
        }
    }

    fun clearMessages() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    private suspend fun loadActionsInternal() {
        _isLoading.value = true
        repository.fetchActions(null)
            .onSuccess { list ->
                _actions.value = list
            }
            .onFailure { error ->
                _errorMessage.value = error.message ?: "Failed to connect to backend."
            }
        _isLoading.value = false
    }
}
