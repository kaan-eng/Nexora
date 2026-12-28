@file:OptIn(ExperimentalMaterial3Api::class)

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
import androidx.compose.foundation.lazy.itemsIndexed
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
import kotlinx.coroutines.launch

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

class Session(var title: String) {
    val messages = mutableStateListOf<ChatItem>()
}

private fun setAssistant(s: Session, text: String) {
    if (s.messages.isNotEmpty()) s.messages[s.messages.lastIndex] = ChatItem("assistant", text)
}

@Composable
fun ChatScreen() {
    val context = LocalContext.current
    val main = remember { Handler(Looper.getMainLooper()) }
    val sessions = remember { mutableStateListOf(Session("Yeni sohbet")) }
    var current by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val session = sessions[current]
    val listState = rememberLazyListState()

    val lastText = session.messages.lastOrNull()?.text ?: ""
    LaunchedEffect(current, session.messages.size, lastText) {
        if (session.messages.isNotEmpty()) listState.animateScrollToItem(session.messages.size - 1)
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

        val target = session
        val history = target.messages.map { Msg(it.role, it.text) } + Msg("user", text)
        if (target.messages.isEmpty()) target.title = text.take(30)
        target.messages.add(ChatItem("user", text))
        target.messages.add(ChatItem("assistant", ""))
        input = ""
        busy = true
        val model = Prefs.model(context)

        Thread {
            var acc = ""
            try {
                GeminiApi.stream(key, model, history) { piece ->
                    acc += piece
                    val snapshot = acc
                    main.post { setAssistant(target, snapshot) }
                }
                if (acc.isEmpty()) main.post { setAssistant(target, "(Boş cevap geldi)") }
            } catch (e: Exception) {
                val msg = "Hata: ${e.message ?: e.javaClass.simpleName}"
                main.post { setAssistant(target, msg) }
            } finally {
                main.post { busy = false }
            }
        }.start()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.fillMaxHeight()) {
                    Text(
                        "Sohbetler",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("+ Yeni sohbet") },
                        selected = false,
                        onClick = {
                            sessions.add(0, Session("Yeni sohbet"))
                            current = 0
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        itemsIndexed(sessions) { i, s ->
                            NavigationDrawerItem(
                                label = { Text(s.title, maxLines = 1) },
                                selected = i == current,
                                onClick = {
                                    current = i
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )
                        }
                    }
                    NavigationDrawerItem(
                        label = { Text("Bu sohbeti temizle") },
                        selected = false,
                        onClick = {
                            session.messages.clear()
                            session.title = "Yeni sohbet"
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                    NavigationDrawerItem(
                        label = { Text("Ayarlar") },
                        selected = false,
                        onClick = {
                            showSettings = true
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { scope.launch { drawerState.open() } }) {
                        Text("≡", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        session.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            },
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Bir şey sor veya kod iste...") },
                        maxLines = 5,
                        shape = RoundedCornerShape(28.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { send() }, enabled = !busy && input.isNotBlank()) {
                        Text(if (busy) "..." else "Gönder")
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(session.messages) { item -> Bubble(item) }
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
                    onValueChange = { key = it }xx,
                    label = { Text("OpenRouter API key") },
                    single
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
