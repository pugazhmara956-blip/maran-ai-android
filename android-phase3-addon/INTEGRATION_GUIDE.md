# MARAN AI Phase 3 ("The Integrator") Android Integration Guide

This guide describes how to connect the **Human-in-the-Loop Approval Queue & Action Cards** (`android-phase3-addon/`) into the MARAN AI Android app.

---

## 1. File Placement

Copy the files from `android-phase3-addon/` into your Android app source tree under `app/src/main/java/com/maran/ai/`:

| Addon File | Target Location | Description |
|---|---|---|
| `PendingAction.kt` | `app/src/main/java/com/maran/ai/data/action/PendingAction.kt` | Data models & payload parsers (`EmailPayload`, `EventPayload`, etc.) |
| `ActionsRepository.kt` | `app/src/main/java/com/maran/ai/data/action/ActionsRepository.kt` | OkHttp client for approval queue, auth check, and agent planning |
| `ApprovalsViewModel.kt` | `app/src/main/java/com/maran/ai/ui/screens/approvals/ApprovalsViewModel.kt` | ViewModel managing approval state, filters, and executions |
| `ApprovalsScreen.kt` | `app/src/main/java/com/maran/ai/ui/screens/approvals/ApprovalsScreen.kt` | Jetpack Compose Material 3 Approval Queue UI |

---

## 2. BuildConfig Setup

Ensure `app/build.gradle.kts` injects the backend endpoint and shared Bearer auth secret into `BuildConfig`:

```kotlin
android {
    defaultConfig {
        // Read from local.properties or environment variables
        val properties = java.util.Properties()
        val localPropertiesFile = project.rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            properties.load(localPropertiesFile.inputStream())
        }

        val backendUrl = properties.getProperty("GUARDIAN_BACKEND_URL")
            ?: System.getenv("GUARDIAN_BACKEND_URL")
            ?: "https://maran-ai-guardian.onrender.com"

        val authToken = properties.getProperty("GUARDIAN_AUTH_TOKEN")
            ?: System.getenv("GUARDIAN_AUTH_TOKEN")
            ?: ""

        buildConfigField("String", "GUARDIAN_BACKEND_URL", "\"$backendUrl\"")
        buildConfigField("String", "GUARDIAN_AUTH_TOKEN", "\"$authToken\"")
    }
}
```

In your `local.properties`:
```properties
GUARDIAN_BACKEND_URL=https://maran-ai-guardian.onrender.com
GUARDIAN_AUTH_TOKEN=your_super_secret_bearer_token_here
```

---

## 3. Updating Navigation & MainActivity

### Step A: Add Approvals to `NavigationItem`

```kotlin
sealed class NavigationItem(val route: String, val title: String, val icon: ImageVector) {
    object Chat : NavigationItem("chat", "Chat", Icons.Default.Chat)
    object Calls : NavigationItem("calls", "Calls", Icons.Default.PhoneMissed)
    object Approvals : NavigationItem("approvals", "Approvals", Icons.Default.CheckCircle)
    object Reminders : NavigationItem("reminders", "Reminders", Icons.Default.Notifications)
    object Vault : NavigationItem("vault", "Vault", Icons.Default.Lock)
}
```

### Step B: Wire ApprovalsViewModel & Bottom Navigation in `MainActivity.kt`

```kotlin
val approvalsViewModel: ApprovalsViewModel = viewModel()
val pendingApprovalsCount by approvalsViewModel.pendingCount.collectAsState()

NavigationBar {
    val navItems = listOf(
        NavigationItem.Chat,
        NavigationItem.Calls,
        NavigationItem.Approvals,
        NavigationItem.Reminders,
        NavigationItem.Vault
    )

    navItems.forEach { item ->
        val selected = currentRoute == item.route
        NavigationBarItem(
            icon = {
                BadgedBox(badge = {
                    if (item is NavigationItem.Approvals && pendingApprovalsCount > 0) {
                        Badge { Text("$pendingApprovalsCount") }
                    }
                }) {
                    Icon(item.icon, contentDescription = item.title)
                }
            },
            label = { Text(item.title) },
            selected = selected,
            onClick = { currentRoute = item.route }
        )
    }
}
```

### Step C: Render `ApprovalsScreen` in Navigation Host

```kotlin
when (currentRoute) {
    NavigationItem.Chat.route -> ChatScreen(viewModel = chatViewModel)
    NavigationItem.Calls.route -> CallSummaryScreen(viewModel = callLogsViewModel)
    NavigationItem.Approvals.route -> ApprovalsScreen(viewModel = approvalsViewModel)
    NavigationItem.Reminders.route -> RemindersScreen(viewModel = remindersViewModel)
    NavigationItem.Vault.route -> MemoryVaultScreen(viewModel = vaultViewModel)
}
```

---

## 4. Connecting Chat to the Integrator Planner

When the user asks Maran AI to take an action in chat (via text or voice):
```kotlin
// In ChatViewModel.kt
fun sendUserMessage(message: String) {
    viewModelScope.launch {
        // Query /api/agent/plan on the Guardian backend
        actionsRepository.planAgentActions(message)
            .onSuccess { planResponse ->
                // Add MARAN AI's conversational reply to chat history
                addMessageToChat(Sender.AI, planResponse.reply ?: "Prepared actions for your review.")
                
                // If any actions were staged, prompt user to review in the Approvals tab
                if (planResponse.actions.isNotEmpty()) {
                    addMessageToChat(
                        Sender.AI,
                        "💡 I've staged ${planResponse.actions.size} action(s) in your Approvals queue. Tap Approvals to review and approve."
                    )
                    // Refresh approvals badge
                    approvalsViewModel.refresh()
                }
            }
            .onFailure {
                // Fallback to local Gemini client if offline
            }
    }
}
```

---

## 5. Security Principles Enforced
1. **Zero Direct Writes:** Even if the planner determines an email must be sent, it creates a `PENDING` record in Supabase. Only an explicit user interaction via the "Approve" button invokes the write endpoint.
2. **Confirmation Dialog for Emails:** `SEND_EMAIL` presents a mandatory `AlertDialog` summarizing recipient and subject before execution.
3. **Encrypted Tokens:** Google OAuth refresh tokens are stored encrypted via AES-256-GCM.
