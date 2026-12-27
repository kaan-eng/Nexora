package com.example.nexora

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

object TextReplacer {

    // Yalnızca düz metin uzantıları
    private val ALLOWED = setOf(
        "txt", "md", "py", "lua", "json", "csv", "ini", "cfg",
        "xml", "yaml", "yml", "js", "html", "css"
    )

    fun isAllowed(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in ALLOWED

    fun displayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) return it.getString(0) ?: "" }
        return uri.lastPathSegment ?: ""
    }

    // Dosya ikili veriyse ya da UTF-8 değilse null döner
    fun readText(context: Context, uri: Uri): String? {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.any { it == 0.toByte() }) return null
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (e: Exception) {
            null
        }
    }

    // Büyük/küçük harf duyarsız, kelime parçalarını da yakalayan arama
    fun regexFor(search: String): Regex =
        Regex(Regex.escape(search), RegexOption.IGNORE_CASE)

    fun writeText(context: Context, uri: Uri, text: String) {
        context.contentResolver.openOutputStream(uri, "wt")?.use {
            it.write(text.toByteArray(Charsets.UTF_8))
        } ?: error("Dosya yazılamadı")
    }
}
