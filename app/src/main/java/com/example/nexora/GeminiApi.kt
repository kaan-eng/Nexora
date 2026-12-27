package com.example.nexora

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Msg(val role: String, val content: String)

object GeminiApi {
    private const val ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"

    private const val SYSTEM_PROMPT =
        "Sen uzman bir yazılım asistanısın. Türkçe yanıt ver. " +
        "Kod içeren cevaplarda kodu her zaman Markdown kod bloklarında (```dil) ver."

    fun stream(apiKey: String, model: String, messages: List<Msg>, onChunk: (String) -> Unit) {
        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 120_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("HTTP-Referer", "https://nexora.app")
            setRequestProperty("X-Title", "Nexora AI")
        }

        val body = JSONObject().apply {
            put("model", model)
            put("stream", true)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                messages.forEach {
                    put(JSONObject().put("role", it.role).put("content", it.content))
                }
            })
        }

        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

        val code = conn.responseCode
        if (code !in 200..299) {
            val err = (conn.errorStream ?: conn.inputStream)?.bufferedReader()?.readText() ?: ""
            conn.disconnect()
            throw IllegalStateException(
                when (code) {
                    401, 403 -> "API key hatalı (HTTP $code). Ayarlara doğru OpenRouter anahtarını gir."
                    404 -> "Model bulunamadı. Ayarlardaki model adını OpenRouter'dan kontrol et."
                    429 -> "Ücretsiz limit doldu, biraz bekleyip tekrar dene (HTTP 429)."
                    else -> "Sunucu hatası (HTTP $code): ${err.take(200)}"
                }
            )
        }

        conn.inputStream.bufferedReader().use { reader ->
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]") break
                val piece = JSONObject(data)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("delta")
                    ?.optString("content", "") ?: ""
                if (piece.isNotEmpty()) onChunk(piece)
            }
        }
        conn.disconnect()
    }
}
