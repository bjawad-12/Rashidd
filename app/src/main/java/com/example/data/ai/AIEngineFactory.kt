package com.example.data.ai

import android.content.Context
import com.example.core.firebase.isFirebaseConfigured

object AIEngineFactory {
    fun createService(context: Context, configManager: AIConfigManager? = null): RasheedAiService {
        val appContext = context.applicationContext ?: context
        val manager = configManager ?: AIConfigManager(appContext)
        return when (manager.providerEnum) {
            AiProvider.LOCAL -> LocalRasheedAiService(appContext)
            AiProvider.REST -> {
                val keys = manager.getApiKeys()
                if (keys.isNotEmpty()) {
                    RestRasheedAiService(manager)
                } else {
                    // Fallback to Firebase if REST provider selected but no keys configured
                    FirebaseRasheedAiService()
                }
            }
            AiProvider.FIREBASE -> {
                if (isFirebaseConfigured(appContext)) {
                    FirebaseRasheedAiService()
                } else {
                    LocalRasheedAiService(appContext)
                }
            }
        }
    }
}
