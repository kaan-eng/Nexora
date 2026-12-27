package com.example.nexora

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object Prefs {
    private const val FILE = "nexora_secure"
    private const val KEY_API = "api_key"
    private const val KEY_MODEL = "model"
    const val DEFAULT_MODEL = "qwen/qwen3-coder:free"

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        FILE,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun apiKey(context: Context): String =
        prefs(context).getString(KEY_API, "") ?: ""

    fun model(context: Context): String =
        prefs(context).getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    fun save(context: Context, key: String, model: String) {
        prefs(context).edit()
            .putString(KEY_API, key.trim())
            .putString(KEY_MODEL, model.trim().ifEmpty { DEFAULT_MODEL })
            .apply()
    }
}
