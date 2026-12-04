package com.example.data.ai

import android.content.Context

object AIEngineFactory {
    fun createService(context: Context, configManager: AIConfigManager? = null): RasheedAiService {
        val manager = configManager ?: AIConfigManager(context)
        return when (manager.providerEnum) {
            AiProvider.LOCAL -> LocalRasheedAiService(context.applicationContext ?: context)
            AiProvider.REST -> {
                val keys = manager.getApiKeys()
                if (keys.isNotEmpty()) {
                    RestRasheedAiService(manager)
                } else {
                    // Fallback to Firebase if REST provider selected but no keys configured
                    FirebaseRasheedAiService()
                }
            }
            AiProvider.FIREBASE -> FirebaseRasheedAiService()
        }
    }
}
