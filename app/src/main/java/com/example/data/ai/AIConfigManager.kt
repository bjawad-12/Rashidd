package com.example.data.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray

enum class AiProvider(val code: String) {
    FIREBASE("FIREBASE"),
    REST("REST"),
    LOCAL("LOCAL");

    companion object {
        fun fromCode(code: String?): AiProvider {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FIREBASE
        }
    }
}

class AIConfigManager internal constructor(
    private val sharedPreferences: SharedPreferences
) {
    constructor(context: Context) : this(createEncryptedPrefs(context))

    var provider: String
        get() = sharedPreferences.getString(KEY_PROVIDER, PROVIDER_FIREBASE) ?: PROVIDER_FIREBASE
        set(value) = sharedPreferences.edit().putString(KEY_PROVIDER, value).apply()

    val providerEnum: AiProvider
        get() = AiProvider.fromCode(provider)

    val bundledLocalModelAssetPath: String
        get() = LOCAL_MODEL_ASSET_PATH

    var model: String
        get() = sharedPreferences.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(value) = sharedPreferences.edit().putString(KEY_MODEL, value).apply()

    var autoRotate: Boolean
        get() = sharedPreferences.getBoolean(KEY_AUTO_ROTATE, true)
        set(value) = sharedPreferences.edit().putBoolean(KEY_AUTO_ROTATE, value).apply()

    var currentKeyIndex: Int
        get() = sharedPreferences.getInt(KEY_CURRENT_INDEX, 0).coerceAtLeast(0)
        set(value) = sharedPreferences.edit().putInt(KEY_CURRENT_INDEX, value.coerceAtLeast(0)).apply()

    fun getApiKeys(): List<String> {
        val jsonStr = sharedPreferences.getString(KEY_API_KEYS_JSON, "[]") ?: "[]"
        return try {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setApiKeys(keys: List<String>) {
        val sanitized = keys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val arr = JSONArray()
        sanitized.forEach { arr.put(it) }
        sharedPreferences.edit().putString(KEY_API_KEYS_JSON, arr.toString()).apply()
        if (sanitized.isEmpty() || currentKeyIndex >= sanitized.size) {
            currentKeyIndex = 0
        }
    }

    fun addApiKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return
        val current = getApiKeys().toMutableList()
        if (!current.contains(trimmed)) {
            current.add(trimmed)
            setApiKeys(current)
        }
    }

    fun removeApiKey(key: String) {
        val current = getApiKeys().toMutableList()
        if (current.remove(key)) {
            setApiKeys(current)
        }
    }

    companion object {
        const val PREFS_FILE_NAME = "ai_secure_prefs"
        const val PROVIDER_FIREBASE = "FIREBASE"
        const val PROVIDER_REST = "REST"
        const val PROVIDER_LOCAL = "LOCAL"
        const val LOCAL_MODEL_ASSET_PATH = "models/model.gguf"
        const val DEFAULT_MODEL = "gemini-3.8-flash-lite"

        private const val KEY_PROVIDER = "ai_provider"
        private const val KEY_MODEL = "ai_model"
        private const val KEY_AUTO_ROTATE = "ai_auto_rotate"
        private const val KEY_CURRENT_INDEX = "ai_current_key_index"
        private const val KEY_API_KEYS_JSON = "ai_api_keys_json"

        private fun createEncryptedPrefs(context: Context): SharedPreferences {
            val masterKey = MasterKey.Builder(context.applicationContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            return EncryptedSharedPreferences.create(
                context.applicationContext,
                PREFS_FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
    }
}
