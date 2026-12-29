package com.maran.pangali

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PangaliApp() }
    }
}

private fun prefs(context: Context) = context.getSharedPreferences("pangali", Context.MODE_PRIVATE)
private fun hash(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

private fun loadList(context: Context, key: String): MutableList<String> {
    val raw = prefs(context).getString(key, "[]") ?: "[]"
    val array = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
    return MutableList(array.length()) { array.optString(it) }
}

private fun saveList(context: Context, key: String, list: List<String>) {
    prefs(context).edit().putString(key, JSONArray(list).toString()).apply()
}

@Composable
fun PangaliApp() {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF7CFFB2), background = Color(0xFF07130C), surface = Color(0xFF102018))) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!unlocked) LockScreen { unlocked = true } else HomeScreen { unlocked = false }
        }
    }
}

@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val savedHash = remember { prefs(context).getString("pin_hash", "") ?: "" }
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf(if (savedHash.isEmpty()) "Puthu 4-digit PIN set pannu mapla" else "PIN sollu mapla") }
    var attempts by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Avatar("locked")
        Spacer(Modifier.height(16.dp))
        Text("PANGALI", fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text(message, color = Color.LightGray)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
            label = { Text("4-digit PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = {
            if (pin.length != 4) {
                message = "Full 4-digit PIN podu mapla"
                return@Button
            }
            if (savedHash.isEmpty()) {
                prefs(context).edit().putString("pin_hash", hash(pin)).apply()
                onUnlocked()
            } else if (hash(pin) == savedHash) {
                onUnlocked()
            } else {
                attempts++
                pin = ""
                message = if (attempts >= 3) "3 wrong attempts. Konjam wait panni try pannu" else "Wrong PIN. ${3 - attempts} chance iruku"
            }
        }) { Text(if (savedHash.isEmpty()) "PIN Set Pannu" else "Unlock") }
    }
}

@Composable
fun Avatar(state: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(104.dp).background(Color(0xFF173B25), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text("🐼", fontSize = 58.sp) }
        Spacer(Modifier.height(6.dp))
        Text(state, color = Color(0xFF7CFFB2), fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HomeScreen(onLock: () -> Unit) {
    var tab by remember { mutableStateOf("Chat") }
    var avatarState by remember { mutableStateOf("idle") }
    val tabs = listOf("Chat", "Memory", "Reminders", "Calls", "Approvals", "Settings")

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(avatarState)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("PANGALI", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Maran oda personal partner", color = Color.LightGray)
            }
            TextButton(onClick = onLock) { Text("Lock") }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            tabs.forEach { name ->
                FilterChip(selected = tab == name, onClick = { tab = name }, label = { Text(name) })
                Spacer(Modifier.width(8.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        when (tab) {
            "Chat" -> ChatScreen { avatarState = it }
            "Memory" -> ListScreen("Memory", "memories", "Remember panna vendiyadhu type pannu")
            "Reminders" -> ListScreen("Reminders", "reminders", "Reminder type pannu")
            "Calls" -> SetupScreen("Call Summary", "Missed call agent setup innum mudiyala mapla. Virtual number + call forwarding + backend connect panna, caller peru, vishayam, urgency inga varum. WhatsApp summary-um approm dhaan work aagum.")
            "Approvals" -> SetupScreen("Approvals", "Gmail, Calendar, message, payment maari veliya pora work ellam nee Approve panna dhaan Pangali seiyum. Google account connect panna apram inga approval cards varum.")
            else -> SettingsScreen()
        }
    }
}

@Composable
fun ChatScreen(onState: (String) -> Unit) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var voiceReply by remember { mutableStateOf(prefs(context).getBoolean("voice_reply", false)) }
    val messages = remember {
        mutableStateListOf("Pangali: Sollu mapla, naan ready 🐼")
    }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale("ta", "IN")
        }
        onDispose { tts?.shutdown() }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) input = text
        onState("idle")
    }

    fun send() {
        val prompt = input.trim()
        if (prompt.isEmpty() || busy) return
        input = ""
        messages.add("Maran: $prompt")
        busy = true
        onState("thinking")
        val apiKey = prefs(context).getString("gemini_key", "") ?: ""
        thread {
            val reply = if (apiKey.isBlank()) {
                "Mapla, Settings-la Gemini API key podu. Apram naan full-a pesuven."
            } else {
                askGemini(apiKey, prompt)
            }
            (context as? Activity)?.runOnUiThread {
                messages.add("Pangali: $reply")
                busy = false
                onState("speaking")
                if (voiceReply) tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "pangali")
                onState("idle")
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages) { message ->
                Card(shape = RoundedCornerShape(16.dp)) {
                    Text(message, modifier = Modifier.padding(12.dp))
                }
            }
            if (busy) item { Text("Pangali yosikudhu...", color = Color.LightGray) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Voice reply")
            Switch(checked = voiceReply, onCheckedChange = {
                voiceReply = it
                prefs(context).edit().putBoolean("voice_reply", it).apply()
            })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Pangali kitta sollu") },
                modifier = Modifier.weight(1f),
                singleLine = false
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(context as Activity, arrayOf(Manifest.permission.RECORD_AUDIO), 1001)
                } else {
                    onState("listening")
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Sollu mapla")
                    }
                    try { speechLauncher.launch(intent) } catch (_: Exception) { onState("idle") }
                }
            }) { Text("🎙") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { send() }, enabled = !busy) { Text("Send") }
        }
    }
}

private fun askGemini(apiKey: String, prompt: String): String {
    return try {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-lite-latest:generateContent")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        val body = JSONObject().apply {
            put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "You are Pangali, Maran's loyal personal partner agent. Reply short in Tanglish. Ask approval before external actions."))))
            put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
        }
        connection.outputStream.use { it.write(body.toString().toByteArray()) }
        val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        val json = JSONObject(response)
        json.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
            ?.optString("text")?.takeIf { it.isNotBlank() }
            ?: "Mapla, Gemini reply varala. API key check pannu."
    } catch (e: Exception) {
        "Mapla, network/API problem: ${e.message ?: "unknown error"}"
    }
}

@Composable
fun ListScreen(title: String, key: String, hint: String) {
    val context = LocalContext.current
    val items = remember { mutableStateListOf<String>().apply { addAll(loadList(context, key)) } }
    var input by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items) { item ->
                Card {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            items.remove(item)
                            saveList(context, key, items)
                        }) { Text("Delete") }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text(hint) }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                if (input.isNotBlank()) {
                    items.add(input.trim())
                    saveList(context, key, items)
                    input = ""
                }
            }) { Text("Add") }
        }
    }
}

@Composable
fun SetupScreen(title: String, body: String) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(body, color = Color.LightGray)
        }
    }
}

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    var apiKey by remember { mutableStateOf(prefs(context).getString("gemini_key", "") ?: "") }
    var backendUrl by remember { mutableStateOf(prefs(context).getString("backend_url", "") ?: "") }
    var backendToken by remember { mutableStateOf(prefs(context).getString("backend_token", "") ?: "") }
    var saved by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(apiKey, { apiKey = it }, label = { Text("Gemini API key") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
        OutlinedTextField(backendUrl, { backendUrl = it }, label = { Text("Backend URL") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(backendToken, { backendToken = it }, label = { Text("Backend token") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
        Button(onClick = {
            prefs(context).edit()
                .putString("gemini_key", apiKey.trim())
                .putString("backend_url", backendUrl.trim())
                .putString("backend_token", backendToken.trim())
                .apply()
            saved = "Save panniten mapla ✅"
        }) { Text("Save") }
        if (saved.isNotEmpty()) Text(saved, color = Color(0xFF7CFFB2))
    }
}
