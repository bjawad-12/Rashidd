package com.example.domain.model

import java.net.URI

enum class ExternalSearchTab(
    val titleAr: String,
    val subtitleAr: String,
    val engineAffiliation: EngineAffiliation,
    val allowedDomains: List<String>,
    val siteOperatorClause: String,
    val queryPlaceholderAr: String
) {
    ISLAMIC(
        titleAr = "البحث الشرعي الخارجي",
        subtitleAr = "بحث محصور في المكتبة الشاملة (shamela.ws) وموسوعة الدرر السنية (dorar.net) — يُضاف إلى مكتبة المحرك الشرعي حصراً.",
        engineAffiliation = EngineAffiliation.ENGINE_ISLAMIC,
        allowedDomains = listOf("shamela.ws", "dorar.net"),
        siteOperatorClause = "site:shamela.ws OR site:dorar.net",
        queryPlaceholderAr = "مثال: حكم بيع الغرر"
    ),
    LEGAL(
        titleAr = "البحث القانوني الخارجي",
        subtitleAr = "بحث محصور في ليجيفرانس (legifrance.gouv.fr) وجوريكاف (juricaf.org) — يُضاف إلى مكتبة المحرك القانوني حصراً.",
        engineAffiliation = EngineAffiliation.ENGINE_LEGAL,
        allowedDomains = listOf("legifrance.gouv.fr", "juricaf.org"),
        siteOperatorClause = "site:legifrance.gouv.fr OR site:juricaf.org",
        queryPlaceholderAr = "مثال: Article 1101 Code civil"
    )
}

data class ExternalSourceCandidate(
    val candidateId: String,
    val title: String,
    val directUrl: String,
    val snippet: String,
    val citation: String,
    val domain: String,
    val engineAffiliation: EngineAffiliation
)

data class ExternalUrlExtractionResult(
    val directUrl: String,
    val title: String,
    val extractedText: String,
    val author: String? = null,
    val citation: String? = null,
    val extractionMethod: String = ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD
)

object ExternalConnectorPolicy {
    const val GEMINI_URL_CONTEXT_METHOD = "GEMINI_URL_CONTEXT"
    const val URL_READ_ERROR_AR = "تعذر قراءة الصفحة. يرجى فتح الرابط يدوياً ونسخ النص."

    fun allowedDomainsFor(engine: EngineAffiliation): List<String> = when (engine) {
        EngineAffiliation.ENGINE_ISLAMIC -> ExternalSearchTab.ISLAMIC.allowedDomains
        EngineAffiliation.ENGINE_LEGAL -> ExternalSearchTab.LEGAL.allowedDomains
        EngineAffiliation.ENGINE_NEUTRAL -> emptyList()
    }

    fun siteClauseFor(engine: EngineAffiliation): String = when (engine) {
        EngineAffiliation.ENGINE_ISLAMIC -> ExternalSearchTab.ISLAMIC.siteOperatorClause
        EngineAffiliation.ENGINE_LEGAL -> ExternalSearchTab.LEGAL.siteOperatorClause
        EngineAffiliation.ENGINE_NEUTRAL -> ""
    }

    fun buildDomainRestrictedSearchQuery(
        userQuery: String,
        tab: ExternalSearchTab
    ): String {
        val clean = userQuery.trim()
        return if (clean.isEmpty()) {
            tab.siteOperatorClause
        } else {
            "$clean ${tab.siteOperatorClause}"
        }
    }

    fun extractDomainHost(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            URI(withScheme).host.orEmpty().lowercase().removePrefix("www.")
        }.getOrDefault("")
    }

    fun isUrlAllowedForEngine(url: String, engine: EngineAffiliation): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        val host = extractDomainHost(trimmed)
        if (host.isEmpty()) return false
        val allowed = allowedDomainsFor(engine)
        if (allowed.isEmpty()) return false
        return allowed.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
    }

    fun inferSourceCategoryForExternalUrl(
        url: String,
        title: String,
        engine: EngineAffiliation
    ): SourceCategory {
        val lowerUrl = url.lowercase()
        val lowerTitle = title.lowercase()
        return when (engine) {
            EngineAffiliation.ENGINE_ISLAMIC -> when {
                lowerUrl.contains("dorar.net/hadith") ||
                    lowerTitle.contains("حديث") ||
                    lowerTitle.contains("تفسير") -> SourceCategory.HADITH_TAFSIR
                lowerUrl.contains("shamela.ws") -> SourceCategory.ISLAMIC_HERITAGE
                else -> SourceCategory.FIQH_USUL
            }
            EngineAffiliation.ENGINE_LEGAL -> when {
                lowerUrl.contains("juricaf.org") ||
                    lowerUrl.contains("/juri") ||
                    lowerTitle.contains("arrêt") ||
                    lowerTitle.contains("cassation") ||
                    lowerTitle.contains("قرار") -> SourceCategory.JUDICIAL_DECISION
                else -> SourceCategory.LEGISLATION
            }
            EngineAffiliation.ENGINE_NEUTRAL -> SourceCategory.OTHER
        }
    }

    fun defaultAuthorForDomain(domain: String, engine: EngineAffiliation): String = when {
        domain.contains("shamela.ws") -> "المكتبة الشاملة (shamela.ws)"
        domain.contains("dorar.net") -> "موسوعة الدرر السنية (dorar.net)"
        domain.contains("legifrance.gouv.fr") -> "Légifrance (legifrance.gouv.fr)"
        domain.contains("juricaf.org") -> "Juricaf / Cour de cassation (juricaf.org)"
        engine == EngineAffiliation.ENGINE_ISLAMIC -> "مصدر شرعي خارجي"
        engine == EngineAffiliation.ENGINE_LEGAL -> "مصدر قانوني خارجي"
        else -> "مصدر خارجي"
    }
}
