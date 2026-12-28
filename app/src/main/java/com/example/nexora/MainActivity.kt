package com.example.nexora

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scheme = darkColorScheme(
            primary = Color(0xFF8AB4F8),
            background = Color(0xFF0E1116),
            surface = Color(0xFF151A22),
            surfaceVariant = Color(0xFF1F2633),
            onBackground = Color(0xFFE6E9EF),
            onSurface = Color(0xFFE6E9EF),
            onSurfaceVariant = Color(0xFFC3C9D6)
        )
        setContent {
            MaterialTheme(colorScheme = scheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ChatScreen()
                }
            }
        }
    }
}

data class ChatItem(val role: String, val text: String)

@Composable
fun ChatScreen() {
    val context = LocalContext.current
    val main = remember { Handler(Looper.getMainLooper()) }
    val chat = remember { mutableStateListOf<ChatItem>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(chat.size, chat.lastOrNull()?.text) {
        if (chat.isNotEmpty()) listState.animateScrollToItem(chat.size - 1)
    }

    fun setLast(text: String) {
        if (chat.isNotEmpty()) chat[chat.lastIndex] = ChatItem("assistant", text)
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return

        val key = Prefs.apiKey(context)
        if (key.isEmpty()) {
            Toast.makeText(context, "Önce ayarlardan API key gir", Toast.LENGTH_SHORT).show()
            showSettings = true
            return
        }

        val history = chat.map { Msg(it.role, it.text) } + Msg("user", text)
        chat.add(ChatItem("user", text))
        chat.add(ChatItem("assistant", ""))
        input = ""
        busy = true
        val model = Prefs.model(context)

        Thread {
            var acc = ""
            try {
                GeminiApi.stream(key, model, history) { piece ->
                    acc += piece
                    val snapshot = acc
                    main.post { setLast(snapshot) }
                }
                if (acc.isEmpty()) main.post { setLast("(Boş cevap geldi)") }
            } catch (e: Exception) {
                val msg = "Hata: ${e.message ?: e.javaClass.simpleName}"
                main.post { setLast(msg) }
            } finally {
                main.post { busy = false }
            }
        }.start()
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Nexora AI", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { chat.clear() }, enabled = !busy) { Text("Temizle") }
            TextButton(onClick = { showSettings = true }) { Text("Ayarlar") }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chat) { item -> Bubble(item) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Bir şey sor veya kod iste...") },
                maxLines = 5,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { send() }, enabled = !busy && input.isNotBlank()) {
                Text(if (busy) "..." else "Gönder")
            }
        }
    }

    if (showSettings) {
        SettingsDialog(onDismiss = { showSettings = false })
    }
}

@Composable
fun Bubble(item: ChatItem) {
    val isUser = item.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (item.text.isEmpty()) Text("...") else MessageText(item.text)
            }
        }
    }
}

// Metni ``` bloklarına göre ayırır: normal metin ve kod bloğu
@Composable
fun MessageText(text: String) {
    val parts = text.split("```")
    Column {
        parts.forEachIndexed { i, part ->
            if (i % 2 == 0) {
                if (part.isNotBlank()) Text(part.trim(), style = MaterialTheme.typography.bodyLarge)
            } else {
                // "```kotlin" gibi dil satırını atla
                val code = part.substringAfter('\n', part).trimEnd()
                CodeBlock(code)
            }
        }
    }
}

@Composable
fun CodeBlock(code: String) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Surface(
        color = Color(0xFF0B0E13),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(code))
                    Toast.makeText(context, "Kopyalandı", Toast.LENGTH_SHORT).show()
                }) { Text("Kopyala") }
            }
            Text(
                code,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            )
        }
    }
}

@Composable
fun SettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var key by remember { mutableStateOf(Prefs.apiKey(context)) }
    var model by remember { mutableStateOf(Prefs.model(context)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ayarlar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("OpenRouter API key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Prefs.save(context, key, model)
                onDismiss()
            }) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
