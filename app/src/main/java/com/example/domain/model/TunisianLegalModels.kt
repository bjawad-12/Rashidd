package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class LegalSourceClass(
    val labelAr: String,
    val priorityTier: Int,
    val priorityRank: Int
) {
    OFFICIAL_LEGISLATION("نص تشريعي رسمي", priorityTier = 1, priorityRank = 1),
    AMENDMENT_TEXT("نص تعديل تشريعي", priorityTier = 1, priorityRank = 2),
    REPEAL_TEXT("نص إلغاء تشريعي", priorityTier = 1, priorityRank = 3),
    TRANSITIONAL_PROVISION("حكم انتقالي", priorityTier = 1, priorityRank = 4),
    OFFICIAL_JOURNAL_PUBLICATION("منشور بالرائد الرسمي", priorityTier = 2, priorityRank = 5),
    JUDICIAL_DECISION_COURT_OF_CASSATION("قرار محكمة التعقيب", priorityTier = 3, priorityRank = 6),
    JUDICIAL_DECISION_COURT_OF_APPEAL("قرار محكمة الاستئناف", priorityTier = 3, priorityRank = 7),
    JUDICIAL_DECISION_FIRST_INSTANCE("حكم المحكمة الابتدائية", priorityTier = 3, priorityRank = 8),
    DOCTRINAL_COMMENTARY("تعليق أو شرح فقهي", priorityTier = 4, priorityRank = 9),
    ACADEMIC_STUDY("دراسة أو رسالة أكاديمية", priorityTier = 4, priorityRank = 10),
    UNIVERSITY_LECTURE("محاضرة جامعية", priorityTier = 5, priorityRank = 11),
    RESEARCHER_ANALYSIS("تحليل الباحث الشخصي", priorityTier = 6, priorityRank = 12);

    fun isLegislative(): Boolean = priorityTier in 1..2

    fun isJudicial(): Boolean = this == JUDICIAL_DECISION_COURT_OF_CASSATION ||
        this == JUDICIAL_DECISION_COURT_OF_APPEAL ||
        this == JUDICIAL_DECISION_FIRST_INSTANCE

    fun isDoctrinal(): Boolean = this == DOCTRINAL_COMMENTARY ||
        this == ACADEMIC_STUDY ||
        this == UNIVERSITY_LECTURE

    fun isResearcherOwned(): Boolean = this == RESEARCHER_ANALYSIS

    fun defaultStatementKind(): LegalStatementKind = when {
        isLegislative() -> LegalStatementKind.LEGAL_TEXT
        isJudicial() -> LegalStatementKind.JUDICIAL_INTERPRETATION
        isDoctrinal() -> LegalStatementKind.DOCTRINAL_OPINION
        isResearcherOwned() -> LegalStatementKind.RESEARCHER_REASONING
        else -> LegalStatementKind.AI_ANALYSIS
    }

    companion object {
        val LEGAL_ELIGIBLE_CATEGORIES: Set<SourceCategory> = setOf(
            SourceCategory.LEGISLATION,
            SourceCategory.JUDICIAL_DECISION,
            SourceCategory.LEGAL_BOOK,
            SourceCategory.ARTICLE
        )

        fun isEligibleCategory(category: SourceCategory): Boolean = category in LEGAL_ELIGIBLE_CATEGORIES

        fun fromRaw(raw: String?): LegalSourceClass? =
            raw?.trim()?.takeIf { it.isNotEmpty() }?.let { clean ->
                entries.firstOrNull { it.name.equals(clean, ignoreCase = true) }
            }
    }
}

enum class LegalTemporalStatus(val labelAr: String) {
    IN_FORCE("نافذ"),
    AMENDED("معدّل / محيّن"),
    REPEALED("ملغى"),
    TRANSITIONAL("انتقالي"),
    UNKNOWN("غير محدد زمنياً");

    companion object {
        fun fromRaw(raw: String?): LegalTemporalStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

enum class LegalStatementKind(val labelAr: String) {
    LEGAL_TEXT("النص القانوني / التشريعي"),
    JUDICIAL_INTERPRETATION("التأويل القضائي"),
    DOCTRINAL_OPINION("الرأي الفقهي القانوني"),
    RESEARCHER_REASONING("اجتهاد الباحث وتحليله"),
    AI_ANALYSIS("التحليل الاسترشادي بالذكاء الاصطناعي");

    companion object {
        fun fromRaw(raw: String?): LegalStatementKind =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AI_ANALYSIS
    }
}

enum class LegalVerificationLevel(val labelAr: String) {
    VERIFIED("موثق ومؤكد"),
    PARTIALLY_VERIFIED("موثق جزئياً"),
    UNVERIFIED("غير محقق");

    companion object {
        fun fromRaw(raw: String?): LegalVerificationLevel =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNVERIFIED
    }
}

data class LegalProvisionExtract(
    val passageId: String,
    val sourceId: String,
    val documentTitle: String,
    val articleNumber: String?,
    val chapterNumber: String?,
    val provisionText: String,
    val sourcePage: Long
)

data class JudicialDecisionExtract(
    val passageId: String,
    val sourceId: String,
    val documentTitle: String,
    val court: String?,
    val chamber: String?,
    val decisionDate: String?,
    val caseNumber: String?,
    val legalIssue: String?,
    val reasoningExcerpt: String?,
    val outcome: String?,
    val sourcePage: Long,
    val missingFieldNotes: Map<String, String> = emptyMap()
)

data class LegalRetrievedHit(
    val hit: PassageSearchHit,
    val source: SourceRecord,
    val legalSourceClass: LegalSourceClass,
    val temporalStatus: LegalTemporalStatus,
    val temporalConfirmed: Boolean,
    val temporalWarning: String?,
    val priorityTier: Int,
    val priorityRank: Int,
    val provisionExtract: LegalProvisionExtract? = null,
    val judicialExtract: JudicialDecisionExtract? = null
)

@Keep
@IgnoreExtraProperties
data class LegalAppliedSource(
    val passageId: String = "",
    val sourceId: String = "",
    val documentTitle: String = "",
    val pageNumber: Long = 1L,
    val sourceClass: String = "",
    val temporalStatus: String = LegalTemporalStatus.UNKNOWN.name,
    val relevance: String = ""
) {
    fun sourceClassEnum(): LegalSourceClass? = LegalSourceClass.fromRaw(sourceClass)
    fun temporalStatusEnum(): LegalTemporalStatus = LegalTemporalStatus.fromRaw(temporalStatus)
}

@Keep
@IgnoreExtraProperties
data class LegalClaim(
    val claimText: String = "",
    val statementKind: String = LegalStatementKind.AI_ANALYSIS.name,
    val passageIds: List<String> = emptyList(),
    val supportingPassageIds: List<String> = emptyList(),
    val conflictingPassageIds: List<String> = emptyList(),
    val confidence: String = RuleConfidence.MEDIUM.name,
    val verificationStatus: String = LegalVerificationLevel.UNVERIFIED.name
) {
    fun statementKindEnum(): LegalStatementKind = LegalStatementKind.fromRaw(statementKind)
    fun confidenceEnum(): RuleConfidence = RuleConfidence.fromWireValue(confidence)
    fun verificationEnum(): LegalVerificationLevel = LegalVerificationLevel.fromRaw(verificationStatus)
}

@Keep
@IgnoreExtraProperties
data class LegalUncertainty(
    val issue: String = "",
    val reason: String = ""
)

@Keep
@IgnoreExtraProperties
data class LegalMissingEvidence(
    val issue: String = "",
    val suggestion: String = ""
)

@Keep
@IgnoreExtraProperties
data class LegalAnalysisSession(
    @DocumentId val id: String = "",
    val analysisId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val legalQuestion: String = "",
    val sourceClassFilter: String? = null,
    val temporalStatusFilter: String? = null,
    val appliedSources: List<LegalAppliedSource> = emptyList(),
    val analysisNarrative: String = "",
    val claims: List<LegalClaim> = emptyList(),
    val uncertainties: List<LegalUncertainty> = emptyList(),
    val missingEvidence: List<LegalMissingEvidence> = emptyList(),
    val acceptedPassageIds: List<String> = emptyList(),
    val rejectedPassageIds: List<String> = emptyList(),
    val hasSufficientEvidence: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedAnalysisId(): String = analysisId.ifBlank { id }
}

object TunisianLegalEngine {

    const val NOT_FOUND_IN_SOURCE = "not found in source"

    private val ARTICLE_REGEX = Regex(
        """(?i)(?:الفصل|المادة|Article)\s+(?:عدد\s+)?([0-9]+(?:\s+(?:مكرر|أولا|ثانيا|ثالثا|bis|ter))?|الأول|الثاني|الثالث|الرابع|الخامس|السادس|السابع|الثامن|التاسع|العاشر)(?=$|\s|:|،|\.|؛|\))"""
    )

    private val CHAPTER_REGEX = Regex(
        """(?i)(?:الباب|الكتاب|القسم|Chapitre|Livre|Titre)\s+(?:عدد\s+)?([0-9]+|الأول|الثاني|الثالث|الرابع|الخامس|[IVX]+)(?=$|\s|:|،|\.|؛|\))"""
    )

    private val COURT_REGEX = Regex(
        """(?i)(محكمة\s+التعقيب|محكمة\s+الاستئناف(?:\s+ب[\p{IsArabic}]+)?|المحكمة\s+الابتدائية(?:\s+ب[\p{IsArabic}]+)?|المحكمة\s+الإدارية|المجلس\s+الدستوري|Cour\s+de\s+cassation|Cour\s+d'appel(?:\s+de\s+[A-Za-zÀ-ÿ\-]+)?)"""
    )

    private val CHAMBER_REGEX = Regex(
        """(?i)(الدائرة\s+(?:المدنية|التجارية|الجزائية|العقارية|الأحوال\s+الشخصية|الجنائية|المجتمعة|الأولى|الثانية|الثالثة|الرابعة)(?:\s+عدد\s+[0-9]+)?|Chambre\s+[A-Za-zÀ-ÿ\-]+(?:\s+[0-9]+)?)"""
    )

    private val DECISION_DATE_REGEX = Regex(
        """(?i)(?:بتاريخ|المؤرخ\s+في|صادر\s+في|du)\s*[:：]?\s*([0-9]{1,2}[/\-.][0-9]{1,2}[/\-.][0-9]{2,4}|[0-9]{4}[/\-.][0-9]{1,2}[/\-.][0-9]{1,2}|[0-9]{1,2}\s+(?:جانفي|فيفري|مارس|أفريل|ماي|جوان|جويلية|أوت|سبتمبر|أكتوبر|نوفمبر|ديسمبر|يناير|فبراير|أبريل|مايو|يونيو|يوليو|أغسطس)\s+[0-9]{4})"""
    )

    private val CASE_NUMBER_REGEX = Regex(
        """(?i)(?:قرار\s+(?:تعقيبي|استئنافي|مدني|جزائي)?\s*(?:عدد|رقم)|القضية\s*(?:عدد|رقم)|عدد\s+القضية|Pourvoi\s*n°?|Arrêt\s*n°?)\s*[:：]?\s*([0-9]+(?:/[0-9]+)*)"""
    )

    private val LEGAL_ISSUE_REGEX = Regex(
        """(?i)(?:المسألة\s+القانونية|موضوع\s+النزاع|الإشكال\s+القانوني|المبدأ)\s*[:：]\s*([^\n\r]{6,300})"""
    )

    private val REASONING_REGEX = Regex(
        """(?i)((?:وحيث|حيث\s+أن|حيث\s+إن|لما\s+كان|تأسيساً\s+على|Attendu\s+que)[^\n\r.]{12,320}[.]?)"""
    )

    private val OUTCOME_REGEX = Regex(
        """(?i)((?:لهذه\s+الأسباب|وقضت\s+المحكمة|قررت\s+المحكمة|حكمت\s+المحكمة|تقرر\s+نقض|تقرر\s+رفض|رفض\s+التعقيب|نقض\s+القرار|Par\s+ces\s+motifs)[^\n\r]{4,240})"""
    )

    private val NEGATIVE_DISPOSITION_MARKERS = listOf(
        "لا يجوز", "لا يصح", "باطل", "بطلان", "يمنع", "يحظر", "لا يعتد",
        "غير ملزم", "غير نافذ", "ملغى", "لا ينعقد", "nul", "nullite", "interdit", "abroge"
    )

    private val AFFIRMATIVE_DISPOSITION_MARKERS = listOf(
        "يجوز", "يصح", "صحيح", "ملزم", "نافذ", "يعتد به", "ينعقد", "ساري المفعول",
        "valable", "licite", "en vigueur"
    )

    fun filterAndPrioritizeLegalHits(
        hits: List<PassageSearchHit>,
        sourcesById: Map<String, SourceRecord>,
        classFilter: LegalSourceClass? = null,
        temporalFilter: LegalTemporalStatus? = null
    ): List<LegalRetrievedHit> {
        return hits.asSequence()
            .mapNotNull { hit ->
                val source = sourcesById[hit.passage.sourceId] ?: return@mapNotNull null
                if (!source.supportsLegalClassification()) return@mapNotNull null
                val legalClass = source.legalSourceClassEnum() ?: return@mapNotNull null
                if (classFilter != null && legalClass != classFilter) return@mapNotNull null

                val tStatus = source.temporalStatusEnum()
                if (temporalFilter != null && tStatus != temporalFilter) return@mapNotNull null

                val provision = if (legalClass.isLegislative()) {
                    extractLegalProvision(hit.passage)
                } else null

                val judicial = if (legalClass.isJudicial()) {
                    extractJudicialDecision(hit.passage)
                } else null

                LegalRetrievedHit(
                    hit = hit,
                    source = source,
                    legalSourceClass = legalClass,
                    temporalStatus = tStatus,
                    temporalConfirmed = source.temporalStatusConfirmed,
                    temporalWarning = temporalWarningFor(source),
                    priorityTier = legalClass.priorityTier,
                    priorityRank = legalClass.priorityRank,
                    provisionExtract = provision,
                    judicialExtract = judicial
                )
            }
            .sortedWith(
                compareBy<LegalRetrievedHit>(
                    { it.priorityTier },
                    { it.priorityRank },
                    { -it.hit.score }
                )
            )
            .toList()
    }

    fun canAssertTextInForce(source: SourceRecord): Boolean {
        return source.temporalStatusEnum() == LegalTemporalStatus.IN_FORCE &&
            source.temporalStatusConfirmed
    }

    fun temporalWarningFor(source: SourceRecord): String? {
        val status = source.temporalStatusEnum()
        return when {
            status == LegalTemporalStatus.UNKNOWN ->
                "تنبيه التحقق الزمني: الحالة الزمنية لهذا النص غير محددة (UNKNOWN) — لا يجوز الجزم بنفاذه."
            !source.temporalStatusConfirmed ->
                "تنبيه التحقق الزمني: الحالة (${status.labelAr}) غير مؤكدة من الباحث بعد — لا يجوز الجزم بنفاذ النص."
            status == LegalTemporalStatus.REPEALED ->
                "تنبيه زمني: نص ملغى${source.repealDate?.takeIf { it.isNotBlank() }?.let { " بتاريخ $it" }.orEmpty()} — يُستشهد به للسياق التاريخي أو المقارن فقط."
            status == LegalTemporalStatus.AMENDED ->
                "تنبيه زمني: نص معدّل/محيّن${source.lastAmendedDate?.takeIf { it.isNotBlank() }?.let { " (آخر تعديل: $it)" }.orEmpty()} — تحقق من الصيغة المحيّنة النافذة."
            status == LegalTemporalStatus.TRANSITIONAL ->
                "تنبيه زمني: حكم انتقالي مقيد بنطاقه الزمني وشروطه الخاصة."
            else -> null
        }
    }

    fun extractLegalProvision(passage: SourcePassage): LegalProvisionExtract {
        val raw = passage.text
        val article = ARTICLE_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }
        val chapter = CHAPTER_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }
            ?: passage.sectionHeading?.let { CHAPTER_REGEX.find(it)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null } }

        return LegalProvisionExtract(
            passageId = passage.resolvedPassageId(),
            sourceId = passage.sourceId,
            documentTitle = passage.documentTitle,
            articleNumber = article,
            chapterNumber = chapter,
            provisionText = raw.trim(),
            sourcePage = passage.pageNumber
        )
    }

    fun extractJudicialDecision(passage: SourcePassage): JudicialDecisionExtract {
        val raw = passage.text
        val court = COURT_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }
        val chamber = CHAMBER_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }
        val decisionDate = DECISION_DATE_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }
        val caseNumber = CASE_NUMBER_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }
        val legalIssue = LEGAL_ISSUE_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }
        val reasoningExcerpt = REASONING_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }
        val outcome = OUTCOME_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()?.ifEmpty { null }

        val missing = linkedMapOf<String, String>()
        if (court == null) missing["court"] = NOT_FOUND_IN_SOURCE
        if (chamber == null) missing["chamber"] = NOT_FOUND_IN_SOURCE
        if (decisionDate == null) missing["decisionDate"] = NOT_FOUND_IN_SOURCE
        if (caseNumber == null) missing["caseNumber"] = NOT_FOUND_IN_SOURCE
        if (legalIssue == null) missing["legalIssue"] = NOT_FOUND_IN_SOURCE
        if (reasoningExcerpt == null) missing["reasoningExcerpt"] = NOT_FOUND_IN_SOURCE
        if (outcome == null) missing["outcome"] = NOT_FOUND_IN_SOURCE

        return JudicialDecisionExtract(
            passageId = passage.resolvedPassageId(),
            sourceId = passage.sourceId,
            documentTitle = passage.documentTitle,
            court = court,
            chamber = chamber,
            decisionDate = decisionDate,
            caseNumber = caseNumber,
            legalIssue = legalIssue,
            reasoningExcerpt = reasoningExcerpt,
            outcome = outcome,
            sourcePage = passage.pageNumber,
            missingFieldNotes = missing
        )
    }

    fun enforceStatementKind(
        requestedKind: LegalStatementKind?,
        supportingHits: List<LegalRetrievedHit>
    ): LegalStatementKind {
        if (supportingHits.isEmpty()) {
            return if (requestedKind == LegalStatementKind.LEGAL_TEXT) {
                LegalStatementKind.AI_ANALYSIS
            } else {
                requestedKind ?: LegalStatementKind.AI_ANALYSIS
            }
        }

        val allJudicial = supportingHits.all { it.legalSourceClass.isJudicial() }
        val allDoctrinal = supportingHits.all { it.legalSourceClass.isDoctrinal() }
        val allResearcher = supportingHits.all { it.legalSourceClass.isResearcherOwned() }
        val allLegislative = supportingHits.all { it.legalSourceClass.isLegislative() }
        val anyLegislative = supportingHits.any { it.legalSourceClass.isLegislative() }

        return when {
            allJudicial -> LegalStatementKind.JUDICIAL_INTERPRETATION
            allDoctrinal -> LegalStatementKind.DOCTRINAL_OPINION
            allResearcher -> LegalStatementKind.RESEARCHER_REASONING
            allLegislative -> when (requestedKind) {
                LegalStatementKind.AI_ANALYSIS -> LegalStatementKind.AI_ANALYSIS
                else -> LegalStatementKind.LEGAL_TEXT
            }
            requestedKind == LegalStatementKind.LEGAL_TEXT && !anyLegislative -> {
                supportingHits.minByOrNull { it.priorityTier }
                    ?.legalSourceClass
                    ?.defaultStatementKind()
                    ?: LegalStatementKind.AI_ANALYSIS
            }
            requestedKind != null -> requestedKind
            else -> LegalStatementKind.AI_ANALYSIS
        }
    }

    fun detectConflictingPassages(hits: List<LegalRetrievedHit>): Map<String, List<String>> {
        if (hits.size < 2) return emptyMap()

        data class PolarityInfo(
            val passageId: String,
            val sourceId: String,
            val hasAffirmative: Boolean,
            val hasNegative: Boolean,
            val temporal: LegalTemporalStatus,
            val tokens: Set<String>
        )

        val infos = hits.map { lh ->
            val norm = ArabicTextNormalizer.normalize(lh.hit.passage.text)
            val hasNeg = NEGATIVE_DISPOSITION_MARKERS.any { m ->
                norm.contains(ArabicTextNormalizer.normalize(m))
            }
            // Strip negative phrases before checking affirmative to avoid matching "يجوز" inside "لا يجوز"
            var strippedForAff = norm
            for (neg in NEGATIVE_DISPOSITION_MARKERS) {
                strippedForAff = strippedForAff.replace(ArabicTextNormalizer.normalize(neg), " ")
            }
            val hasAff = AFFIRMATIVE_DISPOSITION_MARKERS.any { m ->
                strippedForAff.contains(ArabicTextNormalizer.normalize(m))
            }
            PolarityInfo(
                passageId = lh.hit.passage.resolvedPassageId(),
                sourceId = lh.source.resolvedSourceId(),
                hasAffirmative = hasAff,
                hasNegative = hasNeg,
                temporal = lh.temporalStatus,
                tokens = ArabicTextNormalizer.tokenize(lh.hit.passage.text, maxTokens = 40).toSet()
            )
        }

        val conflictMap = linkedMapOf<String, LinkedHashSet<String>>()
        for (i in infos.indices) {
            for (j in (i + 1) until infos.size) {
                val a = infos[i]
                val b = infos[j]
                if (a.passageId == b.passageId) continue
                val sharedTokens = a.tokens.intersect(b.tokens)
                val oppositePolarity = (a.hasAffirmative && !a.hasNegative && b.hasNegative && !b.hasAffirmative) ||
                    (b.hasAffirmative && !b.hasNegative && a.hasNegative && !a.hasAffirmative)
                val temporalConflict = a.sourceId != b.sourceId &&
                    ((a.temporal == LegalTemporalStatus.REPEALED && b.temporal == LegalTemporalStatus.IN_FORCE) ||
                        (b.temporal == LegalTemporalStatus.REPEALED && a.temporal == LegalTemporalStatus.IN_FORCE))

                if ((oppositePolarity && sharedTokens.isNotEmpty()) || temporalConflict) {
                    conflictMap.getOrPut(a.passageId) { linkedSetOf() }.add(b.passageId)
                    conflictMap.getOrPut(b.passageId) { linkedSetOf() }.add(a.passageId)
                }
            }
        }
        return conflictMap.mapValues { it.value.toList() }
    }

    fun buildResearcherReasoningClaims(
        sources: List<SourceRecord>,
        query: String = ""
    ): List<LegalClaim> {
        val qTokens = ArabicTextNormalizer.tokenize(query).toSet()
        return sources.asSequence()
            .filter { src ->
                src.legalSourceClassEnum() == LegalSourceClass.RESEARCHER_ANALYSIS ||
                    (src.supportsLegalClassification() &&
                        src.legalSourceClassEnum() != null &&
                        !src.readingNotes.isNullOrBlank())
            }
            .mapNotNull { src ->
                val note = src.readingNotes?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                if (qTokens.isNotEmpty()) {
                    val noteTokens = ArabicTextNormalizer.tokenize("${src.title} $note").toSet()
                    if (noteTokens.intersect(qTokens).isEmpty() &&
                        src.legalSourceClassEnum() != LegalSourceClass.RESEARCHER_ANALYSIS
                    ) {
                        return@mapNotNull null
                    }
                }
                LegalClaim(
                    claimText = "${src.title}: ${note.take(400)}",
                    statementKind = LegalStatementKind.RESEARCHER_REASONING.name,
                    passageIds = emptyList(),
                    supportingPassageIds = emptyList(),
                    conflictingPassageIds = emptyList(),
                    confidence = RuleConfidence.MEDIUM.name,
                    verificationStatus = LegalVerificationLevel.PARTIALLY_VERIFIED.name
                )
            }
            .toList()
    }
}
