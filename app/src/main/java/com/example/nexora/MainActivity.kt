package com.example.nexora

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    NexoraScreen()
                }
            }
        }
    }
}

@Composable
fun NexoraScreen() {
    val context = LocalContext.current

    var fileUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("Dosya seçilmedi") }
    var content by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var showConfirm by remember { mutableStateOf(false) }

    val regex = if (search.isEmpty()) null else TextReplacer.regexFor(search)
    val matchCount = regex?.findAll(content)?.count() ?: 0

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult

        val name = TextReplacer.displayName(context, uri)
        if (!TextReplacer.isAllowed(name)) {
            status = "Bu dosya türü desteklenmiyor."
            return@rememberLauncherForActivityResult
        }

        val text = TextReplacer.readText(context, uri)
        if (text == null) {
            status = "Dosya düz metin değil veya UTF-8 değil."
            return@rememberLauncherForActivityResult
        }

        fileUri = uri
        fileName = name
        content = text
        status = "Dosya yüklendi."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Nexora", style = MaterialTheme.typography.headlineMedium)
        Text(fileName, style = MaterialTheme.typography.bodyMedium)

        Button(
            onClick = { picker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Dosya seç")
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Aranacak metin") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = replacement,
            onValueChange = { replacement = it },
            label = { Text("Yerine yazılacak metin") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (search.isNotEmpty()) {
            Text("$matchCount yer bulundu")
        }

        Button(
            onClick = { showConfirm = true },
            enabled = fileUri != null && matchCount > 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Değiştir")
        }

        if (status.isNotEmpty()) {
            Text(status)
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Emin misin?") },
            text = {
                Text("$matchCount yer \"$search\" yerine \"$replacement\" ile değiştirilecek. Önce yedek alınacak.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    status = try {
                        val uri = fileUri!!
                        val backup = File(context.filesDir, "$fileName.${System.currentTimeMillis()}.bak")
                        backup.writeText(content, Charsets.UTF_8)

                        val newText = regex!!.replace(content) { replacement }
                        TextReplacer.writeText(context, uri, newText)
                        content = newText

                        "Tamamlandı: $matchCount yer değiştirildi. Yedek: ${backup.name}"
                    } catch (e: Exception) {
                        "Hata: ${e.message}"
                    }
                }) {
                    Text("Evet")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("İptal")
                }
            }
        )
    }
}
