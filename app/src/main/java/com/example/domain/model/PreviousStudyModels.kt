package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class StudyAnalysisStatus(val labelAr: String) {
    METADATA_ONLY("بيانات وصفية فقط"),
    ABSTRACT_ANALYZED("تحليل الملخص فقط"),
    FULLTEXT_ANALYZED("تحليل النص الكامل");

    companion object {
        fun fromRaw(raw: String?): StudyAnalysisStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: METADATA_ONLY
    }
}

enum class FindingsAlignment(val labelAr: String) {
    UNASSESSED("لم يقيّمها الباحث بعد"),
    AGREEMENT("توافق في النتائج"),
    PARTIAL("توافق جزئي"),
    DISAGREEMENT("تباين / تعارض في النتائج");

    companion object {
        fun fromRaw(raw: String?): FindingsAlignment =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNASSESSED
    }
}

@Keep
@IgnoreExtraProperties
data class StudyFinding(
    val findingText: String = "",
    val passageId: String = "",
    val pageNumber: Long? = null
)

@Keep
@IgnoreExtraProperties
data class PreviousStudyRecord(
    @DocumentId val id: String = "",
    val studyId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sourceId: String = "",
    val author: String = "",
    val title: String = "",
    val institution: String = "",
    val year: String = "",
    val researchTopic: String = "",
    val researchQuestion: String = "",
    val methodology: String? = null,
    val mainFindings: List<StudyFinding>? = null,
    val sourcesUsed: List<String> = emptyList(),
    val fullTextAvailable: Boolean = false,
    val analysisStatus: String = StudyAnalysisStatus.METADATA_ONLY.name,
    val findingsAlignment: String = FindingsAlignment.UNASSESSED.name,
    val identifiedGaps: List<String> = emptyList(),
    val researcherNotes: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedStudyId(): String = studyId.ifBlank { id }
    fun statusEnum(): StudyAnalysisStatus = StudyAnalysisStatus.fromRaw(analysisStatus)
    fun alignmentEnum(): FindingsAlignment = FindingsAlignment.fromRaw(findingsAlignment)
}

data class PreviousStudyComparisonRow(
    val studyId: String,
    val title: String,
    val author: String,
    val institution: String,
    val year: String,
    val researchQuestion: String,
    val questionSimilaritySummary: String,
    val methodologyDisplay: String,
    val fullTextAvailable: Boolean,
    val analysisStatus: StudyAnalysisStatus,
    val findingsAlignment: FindingsAlignment,
    val identifiedGaps: List<String>,
    val researcherNotes: String
)

data class PreviousStudyComparisonTable(
    val yearRangeLabel: String,
    val totalStudies: Int,
    val fullTextCount: Int,
    val metadataOnlyCount: Int,
    val rows: List<PreviousStudyComparisonRow>,
    val researcherConclusion: String
)

data class GapAnalysisEligibility(
    val eligible: Boolean,
    val fullTextAnalyzedCount: Int,
    val requiredCount: Int,
    val analyzedStudies: List<PreviousStudyRecord>,
    val reasonAr: String?
)

data class ResearchGapHypothesis(
    val gapTitle: String,
    val gapDescription: String,
    val label: String = PreviousStudiesEngine.LABEL_HYPOTHESIS,
    val supportingStudyIds: List<String> = emptyList(),
    val verificationAdvice: String = PreviousStudiesEngine.VERIFY_EXTERNAL_NOTICE
)

data class GapAnalysisResult(
    val searchScope: List<String>,
    val databasesUsed: String = PreviousStudiesEngine.DATABASES_NONE,
    val keywordsUsed: List<String>,
    val limitations: String = PreviousStudiesEngine.MANDATORY_LIMITATIONS_TEXT,
    val possibleGaps: List<ResearchGapHypothesis>,
    val analyzedStudyIds: List<String> = emptyList()
)

object PreviousStudiesEngine {

    const val DEFAULT_MIN_FULLTEXT_STUDIES = 3
    const val LABEL_HYPOTHESIS = "HYPOTHESIS"
    const val DATABASES_NONE = "NONE"

    const val MANDATORY_LIMITATIONS_TEXT =
        "based only on the researcher's own source library, not a comprehensive external search — بناءً على مكتبة الباحث المتاحة في هذا المشروع فقط، وليس بحثاً خارجياً شاملاً في قواعد البيانات."

    const val VERIFY_EXTERNAL_NOTICE =
        "based on the sources available in this library, the following may be under-explored — verify against external databases. (استناداً إلى المصادر المتاحة في هذه المكتبة فقط، قد تكون هذه النقطة بحاجة لمزيد بحث — يلزم التحقق في قواعد البيانات الخارجية)."

    const val METADATA_ONLY_WARNING =
        "النص الكامل غير متاح — بيانات وصفية فقط (METADATA_ONLY). يُمنع استنتاج المنهج أو النتائج من العنوان أو الملخص."

    private val ABSOLUTE_NOVELTY_PATTERNS = listOf(
        Regex("""(?i)\bthis\s+topic\s+has\s+never\s+been\s+studied\b"""),
        Regex("""(?i)\bnever\s+been\s+studied\b"""),
        Regex("""(?i)\bthis\s+is\s+a\s+(?:completely\s+)?new\s+topic\b"""),
        Regex("""(?i)\bno\s+prior\s+(?:research|studies)\s+exist\b"""),
        Regex("""لم\s+يسبق\s+(?:بحث|دراسة|تناول)\s+هذا\s+الموضوع"""),
        Regex("""لم\s+يُدرس\s+(?:هذا\s+الموضوع\s+)?(?:من\s+قبل|أبداً|قط)"""),
        Regex("""موضوع\s+جديد\s+تماماً"""),
        Regex("""أول\s+دراسة\s+على\s+الإطلاق""")
    )

    private val YEAR_REGEX = Regex("""\b(1[0-9]{3}|20[0-9]{2})\b""")

    /**
     * Enforces الباب 13 rule:
     * If fullTextAvailable = false, methodology and mainFindings MUST remain null
     * and analysisStatus MUST be METADATA_ONLY.
     */
    fun sanitizeStudyRecord(record: PreviousStudyRecord): PreviousStudyRecord {
        if (!record.fullTextAvailable) {
            return record.copy(
                methodology = null,
                mainFindings = null,
                analysisStatus = StudyAnalysisStatus.METADATA_ONLY.name
            )
        }
        val cleanMethodology = record.methodology?.trim()?.takeIf { it.isNotEmpty() }?.take(4000)
        val cleanFindings = record.mainFindings
            ?.mapNotNull { f ->
                val text = f.findingText.trim().take(1200)
                val pid = f.passageId.trim().take(128)
                if (text.isBlank() || pid.isBlank()) null
                else StudyFinding(
                    findingText = text,
                    passageId = pid,
                    pageNumber = f.pageNumber?.takeIf { it >= 1L }
                )
            }
            ?.take(50)
            ?.takeIf { it.isNotEmpty() }

        val resolvedStatus = when (record.statusEnum()) {
            StudyAnalysisStatus.FULLTEXT_ANALYZED -> StudyAnalysisStatus.FULLTEXT_ANALYZED
            StudyAnalysisStatus.ABSTRACT_ANALYZED -> StudyAnalysisStatus.ABSTRACT_ANALYZED
            StudyAnalysisStatus.METADATA_ONLY -> StudyAnalysisStatus.METADATA_ONLY
        }
        return record.copy(
            methodology = cleanMethodology,
            mainFindings = cleanFindings,
            analysisStatus = resolvedStatus.name
        )
    }

    fun fromSourceRecord(
        source: SourceRecord,
        institution: String = source.publisher ?: "",
        researchTopic: String = source.subject ?: "",
        researchQuestion: String = "",
        fullTextAvailable: Boolean = source.discoveryMethodEnum() == DiscoveryMethod.UPLOADED_FILE &&
            source.extractionStatusEnum() in setOf(
                SourceExtractionStatus.EXTRACTED,
                SourceExtractionStatus.PARTIAL,
                SourceExtractionStatus.NEEDS_VERIFICATION
            )
    ): PreviousStudyRecord {
        val base = PreviousStudyRecord(
            userId = source.userId,
            projectId = source.projectId,
            sourceId = source.resolvedSourceId(),
            author = source.author.trim(),
            title = source.title.trim(),
            institution = institution.trim(),
            year = source.publicationYear?.trim().orEmpty(),
            researchTopic = researchTopic.trim(),
            researchQuestion = researchQuestion.trim(),
            methodology = null,
            mainFindings = null,
            sourcesUsed = emptyList(),
            fullTextAvailable = fullTextAvailable,
            analysisStatus = StudyAnalysisStatus.METADATA_ONLY.name,
            findingsAlignment = FindingsAlignment.UNASSESSED.name,
            identifiedGaps = emptyList(),
            researcherNotes = source.readingNotes?.trim()?.takeIf { it.isNotEmpty() }
        )
        return sanitizeStudyRecord(base)
    }

    fun metadataOnlyFlagMessage(study: PreviousStudyRecord): String? {
        return if (!study.fullTextAvailable || study.statusEnum() == StudyAnalysisStatus.METADATA_ONLY) {
            METADATA_ONLY_WARNING
        } else null
    }

    fun buildComparisonTable(
        studies: List<PreviousStudyRecord>,
        researcherConclusion: String = ""
    ): PreviousStudyComparisonTable {
        val numericYears = studies.mapNotNull { st ->
            YEAR_REGEX.find(st.year)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }
        val yearRange = when {
            numericYears.isEmpty() -> "غير محدد"
            numericYears.min() == numericYears.max() -> numericYears.min().toString()
            else -> "${numericYears.min()} – ${numericYears.max()}"
        }

        val tokenSets = studies.associate { st ->
            val key = st.resolvedStudyId().ifBlank { st.title }
            key to ArabicTextNormalizer.tokenize("${st.researchQuestion} ${st.researchTopic}", maxTokens = 30).toSet()
        }

        val rows = studies.mapIndexed { idx, st ->
            val key = st.resolvedStudyId().ifBlank { "${st.title}_$idx" }
            val myTokens = tokenSets[st.resolvedStudyId().ifBlank { st.title }].orEmpty()
            val peerBestOverlap = if (myTokens.isEmpty() || studies.size < 2) {
                null
            } else {
                studies.filterIndexed { otherIdx, _ -> otherIdx != idx }
                    .maxOfOrNull { peer ->
                        val peerTokens = tokenSets[peer.resolvedStudyId().ifBlank { peer.title }].orEmpty()
                        if (peerTokens.isEmpty()) 0
                        else {
                            val union = (myTokens + peerTokens).size.coerceAtLeast(1)
                            (myTokens.intersect(peerTokens).size * 100) / union
                        }
                    }
            }

            val similaritySummary = when {
                st.researchQuestion.isBlank() -> "لم تُحدد إشكالية الدراسة بعد"
                peerBestOverlap == null -> "دراسة مرجعية وحيدة في الجدول"
                peerBestOverlap >= 45 -> "تقاطع موضوعي مرتفع مع دراسات أخرى ($peerBestOverlap%)"
                peerBestOverlap >= 20 -> "تقاطع موضوعي متوسط مع دراسات أخرى ($peerBestOverlap%)"
                else -> "زاوية معالجة متمايزة ($peerBestOverlap%)"
            }

            val methodologyDisplay = if (!st.fullTextAvailable || st.methodology.isNullOrBlank()) {
                "غير متاح (النص الكامل غير مرفق — بيانات وصفية فقط)"
            } else {
                st.methodology.trim()
            }

            PreviousStudyComparisonRow(
                studyId = st.resolvedStudyId().ifBlank { key },
                title = st.title,
                author = st.author,
                institution = st.institution.ifBlank { "غير محددة" },
                year = st.year.ifBlank { "د.ت" },
                researchQuestion = st.researchQuestion.ifBlank { "لم تُسجَّل إشكالية الدراسة" },
                questionSimilaritySummary = similaritySummary,
                methodologyDisplay = methodologyDisplay,
                fullTextAvailable = st.fullTextAvailable,
                analysisStatus = if (!st.fullTextAvailable) StudyAnalysisStatus.METADATA_ONLY else st.statusEnum(),
                findingsAlignment = st.alignmentEnum(),
                identifiedGaps = st.identifiedGaps,
                researcherNotes = st.researcherNotes.orEmpty()
            )
        }

        return PreviousStudyComparisonTable(
            yearRangeLabel = yearRange,
            totalStudies = studies.size,
            fullTextCount = studies.count { it.fullTextAvailable && it.statusEnum() == StudyAnalysisStatus.FULLTEXT_ANALYZED },
            metadataOnlyCount = studies.count { !it.fullTextAvailable || it.statusEnum() == StudyAnalysisStatus.METADATA_ONLY },
            rows = rows,
            researcherConclusion = researcherConclusion.trim()
        )
    }

    fun checkGapAnalysisEligibility(
        studies: List<PreviousStudyRecord>,
        minStudies: Int = DEFAULT_MIN_FULLTEXT_STUDIES
    ): GapAnalysisEligibility {
        val threshold = minStudies.coerceAtLeast(1)
        val analyzed = studies.filter {
            it.fullTextAvailable && it.statusEnum() == StudyAnalysisStatus.FULLTEXT_ANALYZED
        }
        val eligible = analyzed.size >= threshold
        val reason = if (eligible) {
            null
        } else {
            "تحليل الفجوة البحثية المحتملة يتطلب توفر $threshold دراسات سابقة على الأقل بحالة «تحليل النص الكامل» (FULLTEXT_ANALYZED). المتاح حالياً: ${analyzed.size}."
        }
        return GapAnalysisEligibility(
            eligible = eligible,
            fullTextAnalyzedCount = analyzed.size,
            requiredCount = threshold,
            analyzedStudies = analyzed,
            reasonAr = reason
        )
    }

    fun filterPassagesForGapAnalysis(
        analyzedStudies: List<PreviousStudyRecord>,
        allPassages: List<SourcePassage>
    ): List<SourcePassage> {
        val validSourceIds = analyzedStudies
            .filter { it.fullTextAvailable && it.statusEnum() == StudyAnalysisStatus.FULLTEXT_ANALYZED }
            .map { it.sourceId }
            .filter { it.isNotBlank() }
            .toSet()
        if (validSourceIds.isEmpty()) return emptyList()
        return allPassages.filter { it.sourceId in validSourceIds }
    }

    fun scrubAbsoluteNoveltyClaims(text: String): String {
        var sanitized = text.trim()
        for (pattern in ABSOLUTE_NOVELTY_PATTERNS) {
            if (pattern.containsMatchIn(sanitized)) {
                sanitized = pattern.replace(
                    sanitized,
                    "قد يكون هذا الجانب أقل تناولاً في حدود المصادر المفحوصة بهذه المكتبة فقط"
                )
            }
        }
        return sanitized
    }

    fun sanitizeGapAnalysisResult(
        analyzedStudies: List<PreviousStudyRecord>,
        keywordsUsed: List<String>,
        rawGaps: List<ResearchGapHypothesis>
    ): GapAnalysisResult {
        val validStudyIds = analyzedStudies.map { it.resolvedStudyId() }.filter { it.isNotBlank() }.toSet()
        val scopeLabels = analyzedStudies.map { st ->
            "${st.title}${st.author.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()}${st.year.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()}"
        }
        val cleanGaps = rawGaps.mapNotNull { gap ->
            val desc = scrubAbsoluteNoveltyClaims(gap.gapDescription)
            val title = scrubAbsoluteNoveltyClaims(gap.gapTitle)
            if (desc.isBlank() && title.isBlank()) return@mapNotNull null
            ResearchGapHypothesis(
                gapTitle = title.ifBlank { "فرضية فجوة بحثية محتملة" }.take(240),
                gapDescription = desc.ifBlank { title }.take(2000),
                label = LABEL_HYPOTHESIS,
                supportingStudyIds = gap.supportingStudyIds.filter { it in validStudyIds }.distinct(),
                verificationAdvice = VERIFY_EXTERNAL_NOTICE
            )
        }
        return GapAnalysisResult(
            searchScope = scopeLabels,
            databasesUsed = DATABASES_NONE,
            keywordsUsed = keywordsUsed.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            limitations = MANDATORY_LIMITATIONS_TEXT,
            possibleGaps = cleanGaps,
            analyzedStudyIds = validStudyIds.toList()
        )
    }
}
