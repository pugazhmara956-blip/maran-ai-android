package com.maran.ai.ui.screens.approvals

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maran.ai.data.action.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApprovalsScreen(
    viewModel: ApprovalsViewModel,
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val filteredActions by viewModel.filteredActions.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val googleAuthStatus by viewModel.googleAuthStatus.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()
    val actionInProgressId by viewModel.actionInProgressId.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val successMessage by viewModel.successMessage.collectAsState()

    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    // Send Email confirmation dialog state
    var emailActionToConfirm by remember { mutableStateOf<PendingAction?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Approvals",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Approval Queue",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        if (pendingCount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Badge(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ) {
                                Text(
                                    text = "$pendingCount",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refresh() },
                        enabled = !isRefreshing
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh actions"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. Google Workspace Connection Banner
            GoogleWorkspaceStatusCard(
                status = googleAuthStatus,
                onConnectClick = {
                    openBrowser(context, "${viewModel.repository.baseUrl.trimEnd('/')}/api/auth/google")
                }
            )

            // 2. Success Banner
            AnimatedVisibility(visible = successMessage != null) {
                successMessage?.let { msg ->
                    Surface(
                        color = Color(0xFF14532D).copy(alpha = 0.15f),
                        contentColor = Color(0xFF15803D),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearMessages() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Error Banner
            AnimatedVisibility(visible = errorMessage != null) {
                errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearMessages() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Filter Chips Row
            ApprovalFilterRow(
                selectedFilter = selectedFilter,
                pendingCount = pendingCount,
                onFilterSelected = { viewModel.setFilter(it) }
            )

            // 5. Actions List / States
            when (uiState) {
                is ApprovalsUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Checking approval queue...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is ApprovalsUiState.Error -> {
                    val errorState = uiState as ApprovalsUiState.Error
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = if (errorState.isNotConnected) Icons.Default.CloudOff else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (errorState.isNotConnected) "Integrator Backend Not Connected" else "Connection Error",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (errorState.isNotConnected)
                                        "The MARAN AI Integrator backend is not reachable at:\n${viewModel.repository.baseUrl}\n\nTo manage Gmail, Calendar & Tasks approvals, ensure your backend is running and update the URL in Settings."
                                    else
                                        errorState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedButton(onClick = { viewModel.refresh() }) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry")
                                    }
                                    Button(onClick = onNavigateToSettings) {
                                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Settings")
                                    }
                                }
                            }
                        }
                    }
                }

                is ApprovalsUiState.Empty -> {
                    EmptyApprovalsState(filter = selectedFilter)
                }

                is ApprovalsUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(filteredActions, key = { it.id }) { action ->
                            ActionCard(
                                action = action,
                                isExecuting = actionInProgressId == action.id,
                                onApprove = {
                                    if (action.actionType == ActionTypes.SEND_EMAIL) {
                                        emailActionToConfirm = action
                                    } else {
                                        viewModel.approveAction(action)
                                    }
                                },
                                onReject = { viewModel.rejectAction(action) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Confirmation Dialog for High-Impact SEND_EMAIL
    emailActionToConfirm?.let { action ->
        val emailPayload = action.parseEmailPayload()
        AlertDialog(
            onDismissRequest = { emailActionToConfirm = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Email,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(text = "Send Email Confirmation")
            },
            text = {
                Column {
                    Text(
                        text = "Are you sure you want to send this email immediately via your Gmail account?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "To: ${emailPayload?.to.orEmpty()}",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Subject: ${emailPayload?.subject.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toExecute = action
                        emailActionToConfirm = null
                        viewModel.approveAction(toExecute)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Send Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { emailActionToConfirm = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Google Workspace connection status banner.
 */
@Composable
private fun GoogleWorkspaceStatusCard(
    status: GoogleAuthStatus,
    onConnectClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (status.connected) {
                Color(0xFF0F291E)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (status.connected) Color(0xFF15803D).copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (status.connected) Icons.Default.CheckCircle else Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = if (status.connected) Color(0xFF4ADE80) else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = if (status.connected) "Google Workspace Connected" else "Link Google Workspace",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (status.connected) Color(0xFF4ADE80) else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (status.connected) {
                            status.email ?: "Gmail, Calendar & Tasks Active"
                        } else {
                            "Required to draft emails & schedule events"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!status.connected) {
                Button(
                    onClick = onConnectClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Connect", fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * Filter row with approval status chips.
 */
@Composable
private fun ApprovalFilterRow(
    selectedFilter: ApprovalFilter,
    pendingCount: Int,
    onFilterSelected: (ApprovalFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ApprovalFilter.values().forEach { filter ->
            val isSelected = selectedFilter == filter
            FilterChip(
                selected = isSelected,
                onClick = { onFilterSelected(filter) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(filter.label)
                        if (filter == ApprovalFilter.PENDING && pendingCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Badge(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
                            ) {
                                Text(
                                    text = "$pendingCount",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            )
        }
    }
}

/**
 * Action Card representing a single staged action awaiting or possessing Maran's decision.
 */
@Composable
private fun ActionCard(
    action: PendingAction,
    isExecuting: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Action Type Chip + Status Pill + Timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ActionTypeBadge(actionType = action.actionType)
                ActionStatusPill(status = action.status)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Title
            Text(
                text = action.title,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Date / Time created
            Text(
                text = formatDateTime(action.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Structured Payload View
            ActionPayloadView(action = action)

            // Error message if FAILED
            if (action.status == ActionStatuses.FAILED && !action.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Execution Error: ${action.errorMessage}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            // Human-in-the-Loop Decision Buttons (Only rendered when status == PENDING)
            if (action.status == ActionStatuses.PENDING) {
                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isExecuting,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reject")
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = onApprove,
                        enabled = !isExecuting,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isExecuting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Executing...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (action.actionType == ActionTypes.SEND_EMAIL) "Approve & Send"
                                else "Approve"
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Color-coded action type badge.
 */
@Composable
private fun ActionTypeBadge(actionType: String) {
    val (containerColor, contentColor, icon, label) = when (actionType) {
        ActionTypes.SEND_EMAIL -> Tuple4(
            Color(0xFFFEE2E2),
            Color(0xFFDC2626),
            Icons.Default.Send,
            "SEND EMAIL"
        )
        ActionTypes.DRAFT_EMAIL -> Tuple4(
            Color(0xFFDBEAFE),
            Color(0xFF2563EB),
            Icons.Default.Email,
            "GMAIL DRAFT"
        )
        ActionTypes.CREATE_EVENT -> Tuple4(
            Color(0xFFDCFCE7),
            Color(0xFF16A34A),
            Icons.Default.DateRange,
            "CALENDAR EVENT"
        )
        ActionTypes.CREATE_TASK -> Tuple4(
            Color(0xFFF3E8FF),
            Color(0xFF9333EA),
            Icons.Default.CheckCircle,
            "GOOGLE TASK"
        )
        ActionTypes.SAVE_NOTE -> Tuple4(
            Color(0xFFFEF3C7),
            Color(0xFFD97706),
            Icons.Default.Edit,
            "PERSONAL NOTE"
        )
        else -> Tuple4(
            Color(0xFFF1F5F9),
            Color(0xFF475569),
            Icons.Default.Info,
            actionType
        )
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Status pill for action cards.
 */
@Composable
private fun ActionStatusPill(status: String) {
    val (bgColor, textColor, text) = when (status) {
        ActionStatuses.PENDING -> Triple(
            Color(0xFFFEF3C7),
            Color(0xFFB45309),
            "Awaiting Maran"
        )
        ActionStatuses.EXECUTED -> Triple(
            Color(0xFFDCFCE7),
            Color(0xFF15803D),
            "Executed"
        )
        ActionStatuses.REJECTED -> Triple(
            Color(0xFFF1F5F9),
            Color(0xFF64748B),
            "Rejected"
        )
        ActionStatuses.FAILED -> Triple(
            Color(0xFFFEE2E2),
            Color(0xFFDC2626),
            "Failed"
        )
        else -> Triple(
            Color(0xFFF1F5F9),
            Color(0xFF475569),
            status
        )
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

/**
 * Formats and renders specific payload details by action type.
 */
@Composable
private fun ActionPayloadView(action: PendingAction) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            when (action.actionType) {
                ActionTypes.SEND_EMAIL, ActionTypes.DRAFT_EMAIL -> {
                    val email = action.parseEmailPayload()
                    if (email != null) {
                        PayloadField(label = "To", value = email.to)
                        PayloadField(label = "Subject", value = email.subject)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = email.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        Text(text = action.payload.toString(), style = MaterialTheme.typography.bodySmall)
                    }
                }

                ActionTypes.CREATE_EVENT -> {
                    val event = action.parseEventPayload()
                    if (event != null) {
                        PayloadField(label = "Event", value = event.summary)
                        PayloadField(label = "Start", value = formatDateTime(event.start))
                        PayloadField(label = "End", value = formatDateTime(event.end))
                        if (!event.location.isNullOrBlank()) {
                            PayloadField(label = "Location", value = event.location)
                        }
                    } else {
                        Text(text = action.payload.toString(), style = MaterialTheme.typography.bodySmall)
                    }
                }

                ActionTypes.CREATE_TASK -> {
                    val task = action.parseTaskPayload()
                    if (task != null) {
                        PayloadField(label = "Task", value = task.title)
                        if (!task.due.isNullOrBlank()) {
                            PayloadField(label = "Due Date", value = formatDateTime(task.due))
                        }
                        if (!task.notes.isNullOrBlank()) {
                            PayloadField(label = "Notes", value = task.notes)
                        }
                    } else {
                        Text(text = action.payload.toString(), style = MaterialTheme.typography.bodySmall)
                    }
                }

                ActionTypes.SAVE_NOTE -> {
                    val note = action.parseNotePayload()
                    if (note != null) {
                        PayloadField(label = "Note Title", value = note.title)
                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (note.tags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = note.tags.joinToString(" ") { "#$it" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(text = action.payload.toString(), style = MaterialTheme.typography.bodySmall)
                    }
                }

                else -> {
                    Text(
                        text = action.payload.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun PayloadField(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = "$label: ",
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Empty state for when no actions match the filter.
 */
@Composable
private fun EmptyApprovalsState(filter: ApprovalFilter) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = when (filter) {
                    ApprovalFilter.PENDING -> "All caught up! / எல்லாம் முடிந்தது"
                    ApprovalFilter.EXECUTED -> "No executed actions yet"
                    ApprovalFilter.REJECTED -> "No rejected actions"
                    ApprovalFilter.ALL -> "No actions in queue"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Ask MARAN AI in chat:\n\"Send email to Suresh about the project\"\n\"Schedule meeting with team tomorrow at 3 PM\"",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

private fun formatDateTime(isoString: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.getDefault())
        val date = parser.parse(isoString.substringBefore('.')) ?: return isoString
        val formatter = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
        formatter.format(date)
    } catch (_: Exception) {
        isoString
    }
}

private fun openBrowser(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        // Fallback or ignore
    }
}

private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
