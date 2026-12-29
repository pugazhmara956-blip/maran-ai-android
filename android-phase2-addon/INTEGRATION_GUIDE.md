# MARAN AI Phase 2 Android Integration Guide

This directory contains the plug-and-play addon files to integrate **The Guardian (Missed Call Summaries)** into the Phase 1 Android application.

---

## 📁 Files Included
1. `CallLogItem.kt` — Data models (`CallLogItem`, `CallLogsResponse`) with `@Serializable`.
2. `CallLogsRepository.kt` — OkHttp network client querying `GET /api/calls` with Bearer auth.
3. `CallLogsViewModel.kt` — `StateFlow` reactive ViewModel with urgency filtering and pull-to-refresh.
4. `CallSummaryScreen.kt` — Material 3 Jetpack Compose screen with urgency badges (`High`, `Medium`, `Low`), expandable transcripts, and one-tap **Call Back** and **WhatsApp** intent triggers.

---

## 🔌 3-Step Integration into Phase 1

### Step 1: Copy Source Files
Copy the 4 files into your Phase 1 app module directory:
```bash
cp CallLogItem.kt app/src/main/java/com/maran/ai/data/call/
cp CallLogsRepository.kt app/src/main/java/com/maran/ai/data/call/
cp CallLogsViewModel.kt app/src/main/java/com/maran/ai/ui/screens/calls/
cp CallSummaryScreen.kt app/src/main/java/com/maran/ai/ui/screens/calls/
```

---

### Step 2: Add Config in `app/build.gradle.kts`
Inside `android { defaultConfig { ... } }`:

```kotlin
val guardianBackendUrl: String = (project.findProperty("GUARDIAN_BACKEND_URL") as? String)
    ?: System.getenv("GUARDIAN_BACKEND_URL")
    ?: localProperties.getProperty("GUARDIAN_BACKEND_URL")
    ?: "https://maran-ai-guardian.onrender.com"

val guardianAuthToken: String = (project.findProperty("GUARDIAN_AUTH_TOKEN") as? String)
    ?: System.getenv("GUARDIAN_AUTH_TOKEN")
    ?: localProperties.getProperty("GUARDIAN_AUTH_TOKEN")
    ?: ""

buildConfigField("String", "GUARDIAN_BACKEND_URL", "\"$guardianBackendUrl\"")
buildConfigField("String", "GUARDIAN_AUTH_TOKEN", "\"$guardianAuthToken\"")
```

---

### Step 3: Add Guardian Tab to Navigation & Scaffold

#### In `app/src/main/java/com/maran/ai/ui/navigation/Screen.kt`:
```kotlin
sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Chat : Screen("chat", "Chat", Icons.Default.Chat)
    object Calls : Screen("calls", "Guardian", Icons.Default.PhoneMissed) // <--- Add this!
    object Reminders : Screen("reminders", "Reminders", Icons.Default.Alarm)
    object Vault : Screen("vault", "Memory Vault", Icons.Default.Inventory2)

    companion object {
        val items = listOf(Chat, Calls, Reminders, Vault)
    }
}
```

#### In `app/src/main/java/com/maran/ai/ui/MainActivity.kt`:
Add `callsViewModel` and the route destination:
```kotlin
val callLogsViewModel: CallLogsViewModel = viewModel()

NavHost(navController = navController, startDestination = Screen.Chat.route) {
    // ... Existing routes ...
    composable(Screen.Calls.route) {
        CallSummaryScreen(viewModel = callLogsViewModel)
    }
}
```

---

## 🚀 Features Enabled
- **Real-Time Call Log Stream**: Shows voicemails transcribed from your Exotel number by Gemini 3.5 Flash Lite.
- **Color-Coded Badges**:
  - 🔴 **High**: Immediate emergency or business urgency
  - 🟡 **Medium**: Standard callbacks or questions
  - 🟢 **Low**: Casual remarks or social check-ins
- **One-Tap Dialing**: Calls back the caller directly using `android.content.Intent.ACTION_DIAL`.
- **One-Tap WhatsApp**: Launches WhatsApp direct chat to `https://wa.me/<digits>`.
