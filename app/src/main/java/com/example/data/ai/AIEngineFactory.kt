package com.example.data.ai

import android.content.Context

object AIEngineFactory {
    fun createService(context: Context, configManager: AIConfigManager? = null): RasheedAiService {
        val manager = configManager ?: AIConfigManager(context)
        return if (manager.provider.equals("REST", ignoreCase = true)) {
            val keys = manager.getApiKeys()
            if (keys.isNotEmpty()) {
                RestRasheedAiService(manager)
            } else {
                // Fallback to Firebase if REST provider selected but no keys configured
                FirebaseRasheedAiService()
            }
        } else {
            FirebaseRasheedAiService()
        }
    }
}
