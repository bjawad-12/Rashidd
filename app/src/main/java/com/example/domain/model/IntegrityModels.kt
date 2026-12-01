package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class IntegrityCheckType(val labelAr: String) {
    CITATION_INSPECTION("فحص التوثيق والإحالات"),
    SIMILARITY_DETECTION("فحص التقارب النصي مع مكتبة الباحث"),
    FULL_INTEGRITY_AUDIT("فحص النزاهة العلمية الشامل")
}

enum class IntegrityIssueType(val labelAr: String) {
    QUOTATION_WITHOUT_CITATION("اقتباس مباشر بدون هامش توثيقي"),
    CITATION_WITHOUT_SOURCE("إحالة إلى مصدر غير موجود في المكتبة"),
    MISSING_PAGE_REFERENCE("إحالة موثقة بدون رقم صفحة"),
    INCOMPLETE_BIBLIOGRAPHIC_INFO("بيانات ببليوغرافية ناقصة للمصدر المستشهد به"),
    PARAPHRASE_TOO_CLOSE("صياغة شديدة القرب من النص المصدري دون تنصيص"),
    CLAIM_WITHOUT_EVIDENCE("ادعاء علمي أو رقمي غير موثق بدليل أو إشارة تحليل"),
    INCONSISTENT_ATTRIBUTION("تباين في نسبة نفس الادعاء إلى مصادر مختلفة")
}

enum class IntegritySeverity(val labelAr: String) {
    LOW("منخفضة"),
    MEDIUM("متوسطة"),
    HIGH("مرتفعة")
}

enum class IssueResolutionStatus(val labelAr: String) {
    OPEN("قيد التنبيه"),
    REVIEWED("تمت المراجعة"),
    DISMISSED("مُتجاوَز بقرار الباحث")
}

enum class SimilarityClassification(val labelAr: String) {
    LEGITIMATE_QUOTE("اقتباس مشروع موثق"),
    PROPER_PARAPHRASE("إعادة صياغة موثقة"),
    SUSPICIOUS_PARAPHRASE("تقارب لفظي يحتاج مراجعة"),
    VERBATIM_UNCITED("تطابق حرفي غير محال إليه"),
    COMMON_PHRASE("عبارة اصطلاحية أو شائعة")
}

@Keep
@IgnoreExtraProperties
data class ManuscriptParagraphRef(
    val sectionId: String = "",
    val sectionTitle: String = "",
    val paragraphIndex: Long = 0L,
    val charStart: Long = 0L,
    val charEnd: Long = 0L
) {
    fun charRangeLabel(): String = "$charStart..$charEnd"
}

@Keep
@IgnoreExtraProperties
data class IntegrityCheckRecord(
    @DocumentId val id: String = "",
    val checkId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val checkType: String = IntegrityCheckType.FULL_INTEGRITY_AUDIT.name,
    val similarityThreshold: Double = AcademicIntegrityEngine.DEFAULT_SIMILARITY_THRESHOLD,
    val totalIssues: Long = 0L,
    val totalCandidates: Long = 0L,
    val summaryAr: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedCheckId(): String = checkId.ifBlank { id }
    fun checkTypeEnum(): IntegrityCheckType =
        safeEnumValueOf(checkType, IntegrityCheckType.FULL_INTEGRITY_AUDIT)
}

@Keep
@IgnoreExtraProperties
data class IntegrityIssue(
    @DocumentId val id: String = "",
    val issueId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val checkId: String = "",
    val issueType: String = IntegrityIssueType.CLAIM_WITHOUT_EVIDENCE.name,
    val severity: String = IntegritySeverity.MEDIUM.name,
    val sectionId: String? = null,
    val sectionTitle: String? = null,
    val paragraphIndex: Long? = null,
    val charStart: Long? = null,
    val charEnd: Long? = null,
    val excerpt: String? = null,
    val footnoteId: String? = null,
    val sourceId: String? = null,
    val passageId: String? = null,
    val descriptionAr: String = "",
    val recommendationAr: String? = null,
    val status: String = IssueResolutionStatus.OPEN.name,
    val warningOnly: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedIssueId(): String = issueId.ifBlank { id }
    fun issueTypeEnum(): IntegrityIssueType =
        safeEnumValueOf(issueType, IntegrityIssueType.CLAIM_WITHOUT_EVIDENCE)

    fun severityEnum(): IntegritySeverity =
        safeEnumValueOf(severity, IntegritySeverity.MEDIUM)

    fun statusEnum(): IssueResolutionStatus =
        safeEnumValueOf(status, IssueResolutionStatus.OPEN)
}

@Keep
@IgnoreExtraProperties
data class SimilarityCandidate(
    @DocumentId val id: String = "",
    val candidateId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val checkId: String = "",
    val manuscriptParagraphRef: ManuscriptParagraphRef = ManuscriptParagraphRef(),
    val manuscriptExcerpt: String = "",
    val sourcePassageId: String = "",
    val sourceId: String = "",
    val sourceTitle: String = "",
    val sourcePageNumber: Long = 1L,
    val sourceExcerpt: String = "",
    val similarityScore: Double = 0.0,
    val overlapLength: Long = 0L,
    val classification: String = SimilarityClassification.SUSPICIOUS_PARAPHRASE.name,
    val matchedTokens: List<String> = emptyList(),
    val createdAt: Timestamp? = null
) {
    fun resolvedCandidateId(): String = candidateId.ifBlank { id }
    fun classificationEnum(): SimilarityClassification =
        safeEnumValueOf(classification, SimilarityClassification.SUSPICIOUS_PARAPHRASE)

    fun percentageLabel(): String = "${(similarityScore.coerceIn(0.0, 1.0) * 100.0).roundToInt()}%"
}

@Keep
@IgnoreExtraProperties
data class OwnershipQuestionAnswer(
    val questionIndex: Int = 0,
    val questionAr: String = "",
    val answer: String = ""
)

@Keep
@IgnoreExtraProperties
data class OwnershipTestRecord(
    @DocumentId val id: String = "",
    val testId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sectionId: String = "",
    val sectionTitle: String = "",
    val questionsAndAnswers: List<OwnershipQuestionAnswer> = emptyList(),
    val disclaimerAr: String = AcademicIntegrityEngine.OWNERSHIP_TEST_DISCLAIMER,
    val completedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedTestId(): String = testId.ifBlank { id }
    fun answeredCount(): Int = questionsAndAnswers.count { it.answer.isNotBlank() }
}

data class AiInterventionSummary(
    val totalInterventions: Int = 0,
    val loggedCount: Int = 0,
    val countsByType: Map<AiInterventionType, Int> = emptyMap(),
    val countsByDecision: Map<AiDecision, Int> = emptyMap(),
    val logs: List<AiInterventionLog> = emptyList()
)

data class RevisionHistorySummary(
    val totalRevisions: Int = 0,
    val countsByActionType: Map<RevisionActionType, Int> = emptyMap(),
    val recentRevisions: List<RevisionEntry> = emptyList()
)

data class IntegrityReport(
    val projectId: String,
    val projectTitle: String,
    val generatedAtMillis: Long,
    val similarityThreshold: Double,
    val citationIssues: List<IntegrityIssue>,
    val similarityCandidates: List<SimilarityCandidate>,
    val aiInterventionSummary: AiInterventionSummary,
    val revisionHistorySummary: RevisionHistorySummary,
    val ownershipTests: List<OwnershipTestRecord>,
    val disclaimer: String = AcademicIntegrityEngine.INTEGRITY_REPORT_DISCLAIMER
)

object AcademicIntegrityEngine {

    const val DEFAULT_SIMILARITY_THRESHOLD: Double = 0.65

    const val OWNERSHIP_TEST_DISCLAIMER: String =
        "أداة تعليمية للاستعداد للمناقشة — ليست اختباراً لأصالة التأليف"

    const val INTEGRITY_REPORT_DISCLAIMER: String =
        "This report covers only the researcher's own source library and available materials. " +
            "It does not access external plagiarism databases and cannot guarantee detection of all forms of academic integrity concerns."

    val OWNERSHIP_QUESTIONS: List<String> = listOf(
        "لماذا اخترت هذا المنهج/المقاربة هنا؟",
        "ما هي الحجة الرئيسية في هذا المبحث؟",
        "كيف يتصل هذا القسم بإشكالية البحث؟",
        "ما هي أبرز نقطة ضعف أو استثناء في هذه الحجة؟",
        "ما هي أهم مصدرَين استندت إليهما هنا ولماذا؟",
        "لو اعترض المناقش على هذه النتيجة، بمَ تجيب؟"
    )

    val DEFAULT_COMMON_PHRASES: List<String> = listOf(
        "العقد شريعة المتعاقدين",
        "لا جريمة ولا عقوبة إلا بنص",
        "البينة على من ادعى واليمين على من أنكر",
        "الأصل براءة الذمة",
        "درء المفاسد مقدم على جلب المصالح",
        "المشقة تجلب التيسير",
        "الضرر يزال",
        "العادة محكمة",
        "الأمور بمقاصدها",
        "اليقين لا يزول بالشك",
        "مجلة الالتزامات والعقود",
        "مجلة الأحوال الشخصية",
        "المجلة الجزائية",
        "المجلة التجارية",
        "محكمة التعقيب التونسية",
        "المجلس الأعلى للقضاء",
        "الحمد لله رب العالمين",
        "بسم الله الرحمن الرحيم",
        "صلى الله عليه وسلم",
        "رضي الله عنه",
        "في حقيقة الأمر",
        "بناء على ما تقدم",
        "في ضوء ما سبق"
    )

    private val STOP_WORDS = setOf(
        "في", "من", "الى", "على", "عن", "مع", "او", "ان", "ما", "لا", "لم", "لن",
        "قد", "هو", "هي", "هم", "هذا", "هذه", "ذلك", "تلك", "التي", "الذي", "الذين",
        "كان", "كانت", "يكون", "بين", "عند", "بعد", "قبل", "كل", "بعض", "انها", "انه",
        "حيث", "كما", "ايضا", "غير", "دون", "له", "لها", "لهم", "به", "بها", "فيه", "فيها",
        "de", "du", "des", "la", "le", "les", "et", "en", "un", "une", "pour",
        "the", "and", "of", "in", "to", "for", "on", "is", "are"
    )

    private val QUOTE_REGEX = Regex("""«([^»]{4,})»|"([^"]{4,})"|“([^”]{4,})”""")
    private val SENTENCE_SPLIT_REGEX = Regex("""(?<=[.!؟؛\n])""")
    private val FACTUAL_CLAIM_PATTERN = Regex(
        """(?:\b(?:1[0-9]{3}|20[0-9]{2})\b|\d+\s*[%٪]|(?:الفصل|فصل|المادة|مادة|القرار\s+عدد|الحكم\s+عدد|القانون\s+عدد)\s*\d+|(?:بلغت?\s+نسبة|أصدر\s+المشرع|تأسست?|حكمت\s+المحكمة|تشير\s+الإحصاءات|ثبت\s+تاريخياً|ينص\s+القانون|أقرت\s+المحكمة|قضت\s+محكمة))"""
    )
    private val RESEARCHER_ANALYSIS_MARKERS = listOf(
        "يرى الباحث",
        "نرى أن",
        "في تقديرنا",
        "في رأينا",
        "تحليل الباحث",
        "يخلص الباحث",
        "وجهة نظر الباحث",
        "نستنتج أن",
        "من منظور الباحث",
        "تحليل شخصي",
        "اجتهاد الباحث"
    )

    private data class ParagraphSpan(
        val sectionId: String,
        val sectionTitle: String,
        val paragraphIndex: Int,
        val charStart: Int,
        val charEnd: Int,
        val rawText: String,
        val plainText: String,
        val tokens: List<String>,
        val linkedFootnotes: List<FootnoteRecord>
    )

    private data class QuotedSpan(
        val text: String,
        val startInPara: Int,
        val endInPara: Int
    )

    private data class CitedClaimRecord(
        val sectionId: String,
        val sectionTitle: String,
        val paragraphIndex: Int,
        val footnoteId: String,
        val sourceId: String,
        val claimText: String,
        val tokens: List<String>
    )

    fun inspectCitations(
        project: ResearchProject,
        sections: List<DocumentSection>,
        footnotes: List<FootnoteRecord>,
        sources: List<SourceRecord>,
        passages: List<SourcePassage> = emptyList(),
        checkId: String = "chk_${System.currentTimeMillis()}"
    ): List<IntegrityIssue> {
        val issues = mutableListOf<IntegrityIssue>()
        val sourceMap = sources.associateBy { it.resolvedSourceId() }
        val sectionMap = sections.associateBy { it.id }
        val footnoteById = footnotes.associateBy { it.resolvedFootnoteId() }
        val footnotesBySectionPara = footnotes.groupBy { it.sectionId to it.anchorPosition.paragraphIndex.toInt() }

        // 1. Validate Footnote -> Source bindings & completeness
        val incompleteSourceSeen = mutableSetOf<String>()
        for (fn in footnotes) {
            val fnId = fn.resolvedFootnoteId()
            val sec = sectionMap[fn.sectionId]
            val secTitle = sec?.title ?: "مقطع غير محدد"
            val sid = fn.sourceId?.trim()?.takeIf { it.isNotEmpty() }

            if (sid == null) {
                if (fn.isManualUnverified) {
                    issues.add(
                        buildIssue(
                            project = project,
                            checkId = checkId,
                            seed = "fn_nosrc_$fnId",
                            issueType = IntegrityIssueType.CITATION_WITHOUT_SOURCE,
                            severity = IntegritySeverity.MEDIUM,
                            sectionId = fn.sectionId,
                            sectionTitle = secTitle,
                            paragraphIndex = fn.anchorPosition.paragraphIndex,
                            footnoteId = fnId,
                            excerpt = fn.footnoteText.take(240),
                            descriptionAr = "الحاشية (${fn.displayNumber()}) في «$secTitle» مُدخلة يدوياً ولا ترتبط بسجل مصدر موثق في مكتبة المشروع.",
                            recommendationAr = "اربط الحاشية بسجل مصدر في المكتبة لتوحيد التوثيق وقائمة المراجع."
                        )
                    )
                }
                continue
            }

            val linkedSource = sourceMap[sid]
            if (linkedSource == null) {
                issues.add(
                    buildIssue(
                        project = project,
                        checkId = checkId,
                        seed = "fn_missing_src_${fnId}_$sid",
                        issueType = IntegrityIssueType.CITATION_WITHOUT_SOURCE,
                        severity = IntegritySeverity.HIGH,
                        sectionId = fn.sectionId,
                        sectionTitle = secTitle,
                        paragraphIndex = fn.anchorPosition.paragraphIndex,
                        footnoteId = fnId,
                        sourceId = sid,
                        excerpt = fn.footnoteText.take(240),
                        descriptionAr = "الحاشية (${fn.displayNumber()}) في «$secTitle» تحيل إلى معرف مصدر ($sid) غير موجود في مكتبة المشروع.",
                        recommendationAr = "تحقق من استعادة المصدر أو إعادة ربط الحاشية بمصدر قائم في المكتبة."
                    )
                )
                continue
            }

            if (fn.citedPage == null || fn.citedPage <= 0L) {
                issues.add(
                    buildIssue(
                        project = project,
                        checkId = checkId,
                        seed = "fn_nopage_$fnId",
                        issueType = IntegrityIssueType.MISSING_PAGE_REFERENCE,
                        severity = IntegritySeverity.MEDIUM,
                        sectionId = fn.sectionId,
                        sectionTitle = secTitle,
                        paragraphIndex = fn.anchorPosition.paragraphIndex,
                        footnoteId = fnId,
                        sourceId = sid,
                        excerpt = fn.footnoteText.take(240),
                        descriptionAr = "الحاشية (${fn.displayNumber()}) في «$secTitle» مرتبطة بالمصدر «${linkedSource.title}» لكنها تفتقر إلى رقم الصفحة.",
                        recommendationAr = "أضف رقم الصفحة المستشهد بها في الحاشية التوثيقية."
                    )
                )
            }

            if (sid !in incompleteSourceSeen) {
                val missing = mutableListOf<String>()
                if (linkedSource.author.isBlank()) missing.add("المؤلف")
                if (linkedSource.title.isBlank()) missing.add("العنوان")
                if (linkedSource.publicationYear.isNullOrBlank()) missing.add("سنة النشر")
                if (missing.isNotEmpty()) {
                    incompleteSourceSeen.add(sid)
                    issues.add(
                        buildIssue(
                            project = project,
                            checkId = checkId,
                            seed = "src_incomplete_$sid",
                            issueType = IntegrityIssueType.INCOMPLETE_BIBLIOGRAPHIC_INFO,
                            severity = IntegritySeverity.LOW,
                            sectionId = fn.sectionId,
                            sectionTitle = secTitle,
                            sourceId = sid,
                            excerpt = linkedSource.title.ifBlank { sid },
                            descriptionAr = "المصدر المستشهد به «${linkedSource.title.ifBlank { sid }}» تنقصه بيانات ببليوغرافية أساسية: ${missing.joinToString("، ")}.",
                            recommendationAr = "استكمل بيانات المصدر في مكتبة المراجع لضمان سلامة قائمة المصادر."
                        )
                    )
                }
            }
        }

        val paragraphSpans = sections.flatMap { sec ->
            extractParagraphSpans(sec, footnoteById, footnotesBySectionPara)
        }

        // 2. Direct Quotation without Citation & Claim without Evidence
        for (para in paragraphSpans) {
            val hasAnyMarkerInPara = FootnoteAnchorEngine.MARKER_REGEX.containsMatchIn(para.rawText)
            val quotes = extractQuotedSpans(para.rawText)

            for (quote in quotes) {
                val hasAssociatedCitation = hasFootnoteForQuote(
                    rawParagraph = para.rawText,
                    quote = quote,
                    hasAnyMarkerInPara = hasAnyMarkerInPara,
                    paraFootnotes = para.linkedFootnotes
                )
                if (!hasAssociatedCitation) {
                    val matchingPassage = findMatchingPassageForQuote(quote.text, passages)
                    val quoteWords = primaryTokens(quote.text).size
                    if (matchingPassage != null || quoteWords >= 4) {
                        issues.add(
                            buildIssue(
                                project = project,
                                checkId = checkId,
                                seed = "quote_nocite_${para.sectionId}_${para.paragraphIndex}_${quote.startInPara}",
                                issueType = IntegrityIssueType.QUOTATION_WITHOUT_CITATION,
                                severity = if (matchingPassage != null) IntegritySeverity.HIGH else IntegritySeverity.MEDIUM,
                                sectionId = para.sectionId,
                                sectionTitle = para.sectionTitle,
                                paragraphIndex = para.paragraphIndex.toLong(),
                                charStart = (para.charStart + quote.startInPara).toLong(),
                                charEnd = (para.charStart + quote.endInPara).toLong(),
                                excerpt = quote.text.take(260),
                                sourceId = matchingPassage?.sourceId,
                                passageId = matchingPassage?.resolvedPassageId(),
                                descriptionAr = if (matchingPassage != null) {
                                    "تنصيص مباشر في «${para.sectionTitle}» (الفقرة ${para.paragraphIndex + 1}) يطابق مقطعاً من «${matchingPassage.documentTitle}» ص ${matchingPassage.pageNumber} دون هامش توثيقي مرافق."
                                } else {
                                    "تنصيص مباشر في «${para.sectionTitle}» (الفقرة ${para.paragraphIndex + 1}) غير مقترن بهامش توثيقي."
                                },
                                recommendationAr = "أدرج هامشاً توثيقياً عقب علامة التنصيص مع رقم الصفحة."
                            )
                        )
                    }
                }
            }

            // 3. Factual claims without evidence or researcher analysis label
            val sentences = splitIntoSentences(para.rawText)
            for ((sIdx, rawSentence) in sentences.withIndex()) {
                val plainSentence = FootnoteAnchorEngine.stripMarkersForPlainReading(rawSentence).trim()
                if (plainSentence.length < 18) continue
                if (plainSentence.endsWith("؟")) continue
                if (isResearcherAnalysisStatement(plainSentence)) continue
                if (!isFactualClaimStatement(plainSentence)) continue

                val hasSentenceMarker = FootnoteAnchorEngine.MARKER_REGEX.containsMatchIn(rawSentence)
                val hasParagraphFallbackAnchor = !hasAnyMarkerInPara && para.linkedFootnotes.isNotEmpty()
                if (!hasSentenceMarker && !hasParagraphFallbackAnchor) {
                    issues.add(
                        buildIssue(
                            project = project,
                            checkId = checkId,
                            seed = "claim_noev_${para.sectionId}_${para.paragraphIndex}_$sIdx",
                            issueType = IntegrityIssueType.CLAIM_WITHOUT_EVIDENCE,
                            severity = IntegritySeverity.MEDIUM,
                            sectionId = para.sectionId,
                            sectionTitle = para.sectionTitle,
                            paragraphIndex = para.paragraphIndex.toLong(),
                            charStart = para.charStart.toLong(),
                            charEnd = para.charEnd.toLong(),
                            excerpt = plainSentence.take(260),
                            descriptionAr = "ادعاء تقريري أو معطى رقمي/تاريخي في «${para.sectionTitle}» (الفقرة ${para.paragraphIndex + 1}) غير محال إلى هامش ولا موسوم بوصفه تحليلاً شخصياً للباحث.",
                            recommendationAr = "وثّق المعطى بهامش مصدري أو صرّح بنسبة الرأي إلى تحليل الباحث إذا كان استنتاجاً شخصياً."
                        )
                    )
                }
            }
        }

        // 4. Paraphrase Too Close (driven by similarity against researcher's own library)
        val simCandidates = detectSimilarity(
            project = project,
            sections = sections,
            footnotes = footnotes,
            passages = passages,
            checkId = checkId
        )
        for (cand in simCandidates) {
            val classification = cand.classificationEnum()
            if (classification == SimilarityClassification.LEGITIMATE_QUOTE ||
                classification == SimilarityClassification.COMMON_PHRASE
            ) {
                continue
            }
            val span = paragraphSpans.firstOrNull {
                it.sectionId == cand.manuscriptParagraphRef.sectionId &&
                    it.paragraphIndex.toLong() == cand.manuscriptParagraphRef.paragraphIndex
            }
            val hasQuotes = span != null && QUOTE_REGEX.containsMatchIn(span.rawText)
            if (!hasQuotes) {
                issues.add(
                    buildIssue(
                        project = project,
                        checkId = checkId,
                        seed = "paraphrase_close_${cand.manuscriptParagraphRef.sectionId}_${cand.manuscriptParagraphRef.paragraphIndex}_${cand.sourcePassageId}",
                        issueType = IntegrityIssueType.PARAPHRASE_TOO_CLOSE,
                        severity = if (cand.similarityScore >= 0.80) IntegritySeverity.HIGH else IntegritySeverity.MEDIUM,
                        sectionId = cand.manuscriptParagraphRef.sectionId,
                        sectionTitle = cand.manuscriptParagraphRef.sectionTitle,
                        paragraphIndex = cand.manuscriptParagraphRef.paragraphIndex,
                        charStart = cand.manuscriptParagraphRef.charStart,
                        charEnd = cand.manuscriptParagraphRef.charEnd,
                        excerpt = cand.manuscriptExcerpt.take(260),
                        sourceId = cand.sourceId,
                        passageId = cand.sourcePassageId,
                        descriptionAr = "صياغة في «${cand.manuscriptParagraphRef.sectionTitle}» (الفقرة ${cand.manuscriptParagraphRef.paragraphIndex + 1}) تتقارب بنسبة ${cand.percentageLabel()} مع «${cand.sourceTitle}» ص ${cand.sourcePageNumber} دون وضعها بين علامتي تنصيص.",
                        recommendationAr = "أعد صياغة الفكرة بأسلوبك الخاص مع إبقاء الإحالة، أو ضع النص الحرفي بين علامتي تنصيص."
                    )
                )
            }
        }

        // 5. Inconsistent Attribution: same claim attributed to different sources across manuscript
        val citedClaims = mutableListOf<CitedClaimRecord>()
        for (para in paragraphSpans) {
            if (para.linkedFootnotes.isEmpty()) continue
            val hasMarkers = FootnoteAnchorEngine.MARKER_REGEX.containsMatchIn(para.rawText)
            if (hasMarkers) {
                for (rawSentence in splitIntoSentences(para.rawText)) {
                    val fnIds = FootnoteAnchorEngine.MARKER_REGEX.findAll(rawSentence)
                        .map { it.groupValues[1] }
                        .toList()
                    if (fnIds.isEmpty()) continue
                    val clean = FootnoteAnchorEngine.stripMarkersForPlainReading(rawSentence).trim()
                    val tokens = primaryTokens(clean)
                    if (tokens.size < 4) continue
                    for (fnId in fnIds) {
                        val fn = footnoteById[fnId] ?: continue
                        val sid = fn.sourceId?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                        citedClaims.add(
                            CitedClaimRecord(
                                sectionId = para.sectionId,
                                sectionTitle = para.sectionTitle,
                                paragraphIndex = para.paragraphIndex,
                                footnoteId = fnId,
                                sourceId = sid,
                                claimText = clean,
                                tokens = tokens
                            )
                        )
                    }
                }
            } else {
                val tokens = para.tokens
                if (tokens.size >= 4) {
                    for (fn in para.linkedFootnotes) {
                        val sid = fn.sourceId?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                        citedClaims.add(
                            CitedClaimRecord(
                                sectionId = para.sectionId,
                                sectionTitle = para.sectionTitle,
                                paragraphIndex = para.paragraphIndex,
                                footnoteId = fn.resolvedFootnoteId(),
                                sourceId = sid,
                                claimText = para.plainText,
                                tokens = tokens
                            )
                        )
                    }
                }
            }
        }

        val reportedAttributionPairs = mutableSetOf<String>()
        for (i in citedClaims.indices) {
            for (j in i + 1 until citedClaims.size) {
                val a = citedClaims[i]
                val b = citedClaims[j]
                if (a.sourceId == b.sourceId) continue
                val pairKey = listOf(a.sourceId, b.sourceId).sorted().joinToString("|") +
                    "|${a.sectionId}:${a.paragraphIndex}|${b.sectionId}:${b.paragraphIndex}"
                if (pairKey in reportedAttributionPairs) continue

                val overlap = computeTokenOverlapMetrics(a.tokens, b.tokens)
                if (overlap.matchedCount >= 4 && overlap.score >= 0.60) {
                    reportedAttributionPairs.add(pairKey)
                    val titleA = sourceMap[a.sourceId]?.title ?: a.sourceId
                    val titleB = sourceMap[b.sourceId]?.title ?: b.sourceId
                    issues.add(
                        buildIssue(
                            project = project,
                            checkId = checkId,
                            seed = "inconsistent_attr_$pairKey",
                            issueType = IntegrityIssueType.INCONSISTENT_ATTRIBUTION,
                            severity = IntegritySeverity.HIGH,
                            sectionId = b.sectionId,
                            sectionTitle = b.sectionTitle,
                            paragraphIndex = b.paragraphIndex.toLong(),
                            excerpt = b.claimText.take(260),
                            footnoteId = b.footnoteId,
                            sourceId = b.sourceId,
                            descriptionAr = "نُسبت فكرة متقاربة إلى مصدرين مختلفين: «$titleA» (في «${a.sectionTitle}») و«$titleB» (في «${b.sectionTitle}»).",
                            recommendationAr = "تحقق من المصدر الأصلي للمعلومة ووحّد الإحالة أو وضّح سبب تعدد الإسناد."
                        )
                    )
                }
            }
        }

        return issues.distinctBy { it.resolvedIssueId() }
    }

    fun detectSimilarity(
        project: ResearchProject,
        sections: List<DocumentSection>,
        footnotes: List<FootnoteRecord>,
        passages: List<SourcePassage>,
        thresholdOverride: Double? = null,
        commonPhrasesOverride: List<String>? = null,
        excludedSourcesOverride: List<String>? = null,
        checkId: String = "chk_${System.currentTimeMillis()}"
    ): List<SimilarityCandidate> {
        val threshold = (thresholdOverride ?: project.similarityThreshold).coerceIn(0.1, 0.99)
        val excluded = (excludedSourcesOverride ?: project.excludedSources).toSet()
        val effectivePassages = passages.filter { it.sourceId !in excluded && it.text.isNotBlank() }
        if (effectivePassages.isEmpty() || sections.isEmpty()) return emptyList()

        val commonPhrasesNormalized = (DEFAULT_COMMON_PHRASES + (commonPhrasesOverride ?: project.commonPhrases))
            .map { ArabicTextNormalizer.normalize(it) }
            .filter { it.isNotBlank() }
            .distinct()

        val footnoteById = footnotes.associateBy { it.resolvedFootnoteId() }
        val footnotesBySectionPara = footnotes.groupBy { it.sectionId to it.anchorPosition.paragraphIndex.toInt() }
        val paragraphSpans = sections.flatMap { sec ->
            extractParagraphSpans(sec, footnoteById, footnotesBySectionPara)
        }

        val passageTokensCache = effectivePassages.associateWith { primaryTokens(it.text) }
        val candidates = mutableListOf<SimilarityCandidate>()

        for (para in paragraphSpans) {
            if (para.tokens.size < 3) continue
            val paraNorm = ArabicTextNormalizer.normalize(para.plainText)
            val paraQuotedSegments = extractQuotedSpans(para.rawText)
            val paraCitedSourceIds = para.linkedFootnotes.mapNotNull { it.sourceId?.takeIf { sid -> sid.isNotBlank() } }.toSet()

            for (passage in effectivePassages) {
                val passageTokens = passageTokensCache[passage].orEmpty()
                if (passageTokens.size < 3) continue

                val metrics = computeTokenOverlapMetrics(para.tokens, passageTokens)
                if (metrics.matchedCount < 3 || metrics.score < threshold) continue

                val passageNorm = ArabicTextNormalizer.normalize(passage.text)
                val isCommonPhrase = isMatchedCommonPhrase(
                    paraNorm = paraNorm,
                    passageNorm = passageNorm,
                    matchedTokens = metrics.matchedTokens,
                    commonPhrasesNormalized = commonPhrasesNormalized
                )

                val hasExplicitQuotesAroundMatch = paraQuotedSegments.any { q ->
                    val qTokens = primaryTokens(q.text)
                    val qOverlap = computeTokenOverlapMetrics(qTokens, passageTokens)
                    qOverlap.matchedCount >= 3 && (qOverlap.score >= 0.45 || qOverlap.matchedCount >= metrics.matchedCount / 2)
                }

                val hasFootnoteToExactSource = passage.sourceId in paraCitedSourceIds

                val isContiguousVerbatim = hasConsecutiveWordMatch(paraNorm, passageNorm, minRunWords = 5)
                val classification = when {
                    isCommonPhrase -> SimilarityClassification.COMMON_PHRASE
                    hasExplicitQuotesAroundMatch -> SimilarityClassification.LEGITIMATE_QUOTE
                    hasFootnoteToExactSource -> SimilarityClassification.PROPER_PARAPHRASE
                    metrics.score >= 0.85 || isContiguousVerbatim -> SimilarityClassification.VERBATIM_UNCITED
                    else -> SimilarityClassification.SUSPICIOUS_PARAPHRASE
                }

                val overlapChars = estimateOverlapCharLength(para.plainText, metrics.matchedTokens)
                val candidateId = deterministicId(
                    prefix = "sim",
                    parts = listOf(
                        para.sectionId,
                        para.paragraphIndex.toString(),
                        passage.resolvedPassageId()
                    )
                )

                candidates.add(
                    SimilarityCandidate(
                        id = candidateId,
                        candidateId = candidateId,
                        userId = project.userId,
                        projectId = project.id,
                        checkId = checkId,
                        manuscriptParagraphRef = ManuscriptParagraphRef(
                            sectionId = para.sectionId,
                            sectionTitle = para.sectionTitle,
                            paragraphIndex = para.paragraphIndex.toLong(),
                            charStart = para.charStart.toLong(),
                            charEnd = para.charEnd.toLong()
                        ),
                        manuscriptExcerpt = para.plainText.take(2000),
                        sourcePassageId = passage.resolvedPassageId(),
                        sourceId = passage.sourceId,
                        sourceTitle = passage.documentTitle,
                        sourcePageNumber = passage.pageNumber.coerceAtLeast(1L),
                        sourceExcerpt = passage.text.take(2000),
                        similarityScore = (metrics.score * 1000.0).roundToInt() / 1000.0,
                        overlapLength = overlapChars.toLong(),
                        classification = classification.name,
                        matchedTokens = metrics.matchedTokens.take(40)
                    )
                )
            }
        }

        return candidates.sortedWith(
            compareByDescending<SimilarityCandidate> { it.similarityScore }
                .thenBy { it.manuscriptParagraphRef.sectionId }
                .thenBy { it.manuscriptParagraphRef.paragraphIndex }
        )
    }

    fun generateIntegrityReport(
        project: ResearchProject,
        sections: List<DocumentSection>,
        footnotes: List<FootnoteRecord>,
        sources: List<SourceRecord>,
        passages: List<SourcePassage>,
        aiLogs: List<AiInterventionLog>,
        revisions: List<RevisionEntry>,
        ownershipTests: List<OwnershipTestRecord>,
        existingIssues: List<IntegrityIssue>? = null,
        existingCandidates: List<SimilarityCandidate>? = null,
        generatedAtMillis: Long = System.currentTimeMillis()
    ): IntegrityReport {
        val checkId = "rpt_$generatedAtMillis"
        val issues = existingIssues ?: inspectCitations(
            project = project,
            sections = sections,
            footnotes = footnotes,
            sources = sources,
            passages = passages,
            checkId = checkId
        )
        val candidates = existingCandidates ?: detectSimilarity(
            project = project,
            sections = sections,
            footnotes = footnotes,
            passages = passages,
            checkId = checkId
        )

        val countsByType = aiLogs.groupingBy { it.interventionTypeEnum() }.eachCount()
        val countsByDecision = aiLogs.groupingBy { it.decisionEnum() }.eachCount()
        val aiSummary = AiInterventionSummary(
            totalInterventions = aiLogs.size,
            loggedCount = aiLogs.count { it.logged },
            countsByType = countsByType,
            countsByDecision = countsByDecision,
            logs = aiLogs
        )

        val revCounts = revisions.groupingBy { it.actionTypeEnum() }.eachCount()
        val revisionSummary = RevisionHistorySummary(
            totalRevisions = revisions.size,
            countsByActionType = revCounts,
            recentRevisions = revisions.take(25)
        )

        return IntegrityReport(
            projectId = project.id,
            projectTitle = project.title,
            generatedAtMillis = generatedAtMillis,
            similarityThreshold = project.resolvedSimilarityThreshold(),
            citationIssues = issues,
            similarityCandidates = candidates,
            aiInterventionSummary = aiSummary,
            revisionHistorySummary = revisionSummary,
            ownershipTests = ownershipTests,
            disclaimer = INTEGRITY_REPORT_DISCLAIMER
        )
    }

    fun buildDefaultOwnershipQuestions(): List<OwnershipQuestionAnswer> =
        OWNERSHIP_QUESTIONS.mapIndexed { idx, q ->
            OwnershipQuestionAnswer(questionIndex = idx, questionAr = q, answer = "")
        }

    fun deterministicId(prefix: String, parts: List<String>): String {
        val canonical = parts.joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "${prefix}_${hex.take(24)}"
    }

    private fun buildIssue(
        project: ResearchProject,
        checkId: String,
        seed: String,
        issueType: IntegrityIssueType,
        severity: IntegritySeverity,
        sectionId: String? = null,
        sectionTitle: String? = null,
        paragraphIndex: Long? = null,
        charStart: Long? = null,
        charEnd: Long? = null,
        excerpt: String? = null,
        footnoteId: String? = null,
        sourceId: String? = null,
        passageId: String? = null,
        descriptionAr: String,
        recommendationAr: String? = null
    ): IntegrityIssue {
        val id = deterministicId("iss", listOf(issueType.name, seed))
        return IntegrityIssue(
            id = id,
            issueId = id,
            userId = project.userId,
            projectId = project.id,
            checkId = checkId,
            issueType = issueType.name,
            severity = severity.name,
            sectionId = sectionId,
            sectionTitle = sectionTitle,
            paragraphIndex = paragraphIndex,
            charStart = charStart,
            charEnd = charEnd,
            excerpt = excerpt,
            footnoteId = footnoteId,
            sourceId = sourceId,
            passageId = passageId,
            descriptionAr = descriptionAr,
            recommendationAr = recommendationAr,
            status = IssueResolutionStatus.OPEN.name,
            warningOnly = true
        )
    }

    private fun extractParagraphSpans(
        section: DocumentSection,
        footnoteById: Map<String, FootnoteRecord>,
        footnotesBySectionPara: Map<Pair<String, Int>, List<FootnoteRecord>>
    ): List<ParagraphSpan> {
        val content = section.content
        if (content.isBlank()) return emptyList()

        val result = mutableListOf<ParagraphSpan>()
        val lines = content.split("\n")
        var cursor = 0
        for ((idx, line) in lines.withIndex()) {
            val start = cursor
            val end = start + line.length
            cursor = end + 1

            if (line.isBlank()) continue
            val plain = FootnoteAnchorEngine.stripMarkersForPlainReading(line).trim()
            val markerFootnotes = FootnoteAnchorEngine.MARKER_REGEX.findAll(line)
                .mapNotNull { footnoteById[it.groupValues[1]] }
                .toList()
            val positionFootnotes = footnotesBySectionPara[section.id to idx].orEmpty()
            val linkedFootnotes = (markerFootnotes + positionFootnotes)
                .distinctBy { it.resolvedFootnoteId() }

            result.add(
                ParagraphSpan(
                    sectionId = section.id,
                    sectionTitle = section.title,
                    paragraphIndex = idx,
                    charStart = start,
                    charEnd = end,
                    rawText = line,
                    plainText = plain,
                    tokens = primaryTokens(plain),
                    linkedFootnotes = linkedFootnotes
                )
            )
        }
        return result
    }

    private fun extractQuotedSpans(rawParagraph: String): List<QuotedSpan> {
        return QUOTE_REGEX.findAll(rawParagraph).mapNotNull { match ->
            val captured = match.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.trim()
                ?: return@mapNotNull null
            val clean = FootnoteAnchorEngine.stripMarkersForPlainReading(captured).trim()
            if (clean.length < 4) null
            else QuotedSpan(text = clean, startInPara = match.range.first, endInPara = match.range.last + 1)
        }.toList()
    }

    private fun hasFootnoteForQuote(
        rawParagraph: String,
        quote: QuotedSpan,
        hasAnyMarkerInPara: Boolean,
        paraFootnotes: List<FootnoteRecord>
    ): Boolean {
        if (!hasAnyMarkerInPara) {
            return paraFootnotes.isNotEmpty()
        }
        // Look inside the quote or immediately after its closing quote / within the same sentence
        val windowStart = max(0, quote.startInPara)
        val trailingStop = rawParagraph.indexOfAny(charArrayOf('.', '؟', '!', '؛', '\n'), startIndex = quote.endInPara)
            .let { if (it == -1) rawParagraph.length else min(rawParagraph.length, it + 1) }
        val windowEnd = max(quote.endInPara, min(rawParagraph.length, trailingStop + 24))
        val slice = rawParagraph.substring(windowStart, windowEnd)
        return FootnoteAnchorEngine.MARKER_REGEX.containsMatchIn(slice)
    }

    private fun findMatchingPassageForQuote(
        quoteText: String,
        passages: List<SourcePassage>
    ): SourcePassage? {
        if (passages.isEmpty()) return null
        val qNorm = ArabicTextNormalizer.normalize(quoteText)
        val qTokens = primaryTokens(quoteText)
        if (qTokens.size < 2) return null

        var bestPassage: SourcePassage? = null
        var bestScore = 0.0
        for (p in passages) {
            val pNorm = ArabicTextNormalizer.normalize(p.text)
            if (qNorm.length >= 12 && pNorm.contains(qNorm)) return p
            val pTokens = primaryTokens(p.text)
            val metrics = computeTokenOverlapMetrics(qTokens, pTokens)
            val coverage = metrics.matchedCount.toDouble() / qTokens.size.toDouble()
            if (metrics.matchedCount >= 3 && (coverage >= 0.55 || metrics.score >= 0.50) && metrics.score > bestScore) {
                bestScore = metrics.score
                bestPassage = p
            }
        }
        return bestPassage
    }

    private fun splitIntoSentences(rawParagraph: String): List<String> =
        rawParagraph.split(SENTENCE_SPLIT_REGEX).map { it.trim() }.filter { it.isNotEmpty() }

    private fun isResearcherAnalysisStatement(plainSentence: String): Boolean {
        val norm = ArabicTextNormalizer.normalize(plainSentence)
        return RESEARCHER_ANALYSIS_MARKERS.any { marker ->
            norm.contains(ArabicTextNormalizer.normalize(marker))
        }
    }

    private fun isFactualClaimStatement(plainSentence: String): Boolean =
        FACTUAL_CLAIM_PATTERN.containsMatchIn(plainSentence)

    internal fun primaryTokens(raw: String): List<String> {
        val norm = ArabicTextNormalizer.normalize(raw)
        if (norm.isEmpty()) return emptyList()
        return norm.split(" ")
            .asSequence()
            .map { it.trim() }
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .toList()
    }

    private data class TokenOverlapMetrics(
        val matchedCount: Int,
        val score: Double,
        val matchedTokens: List<String>
    )

    private fun computeTokenOverlapMetrics(
        tokensA: List<String>,
        tokensB: List<String>
    ): TokenOverlapMetrics {
        if (tokensA.isEmpty() || tokensB.isEmpty()) {
            return TokenOverlapMetrics(0, 0.0, emptyList())
        }
        val distinctA = tokensA.distinct()
        val distinctB = tokensB.distinct()
        val variantsB = distinctB.associateWith { ArabicTextNormalizer.expandArabicVariants(it).toSet() }

        val matched = mutableListOf<String>()
        var matchedBCount = 0
        val usedB = mutableSetOf<String>()

        for (tokA in distinctA) {
            val varA = ArabicTextNormalizer.expandArabicVariants(tokA)
            val hitB = distinctB.firstOrNull { tokB ->
                tokB !in usedB && (tokA == tokB || varA.any { it in variantsB[tokB].orEmpty() })
            }
            if (hitB != null) {
                usedB.add(hitB)
                matched.add(tokA)
                matchedBCount++
            }
        }

        if (matched.isEmpty()) {
            return TokenOverlapMetrics(0, 0.0, emptyList())
        }

        val dice = (2.0 * matched.size.toDouble()) / (distinctA.size + distinctB.size).toDouble()
        val passageCoverage = matchedBCount.toDouble() / distinctB.size.toDouble()
        val paraCoverage = matched.size.toDouble() / distinctA.size.toDouble()
        val containment = if (matched.size >= 5) max(passageCoverage, paraCoverage) else 0.0
        val score = max(dice, containment).coerceIn(0.0, 1.0)
        return TokenOverlapMetrics(matchedCount = matched.size, score = score, matchedTokens = matched)
    }

    private fun isMatchedCommonPhrase(
        paraNorm: String,
        passageNorm: String,
        matchedTokens: List<String>,
        commonPhrasesNormalized: List<String>
    ): Boolean {
        for (phrase in commonPhrasesNormalized) {
            if (phrase.length < 4) continue
            if (paraNorm.contains(phrase) && passageNorm.contains(phrase)) {
                val phraseTokens = primaryTokens(phrase)
                if (phraseTokens.isNotEmpty()) {
                    val covered = matchedTokens.count { m ->
                        val vars = ArabicTextNormalizer.expandArabicVariants(m)
                        phraseTokens.any { pt -> pt == m || pt in vars }
                    }
                    if (covered.toDouble() / matchedTokens.size.toDouble() >= 0.50) {
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun hasConsecutiveWordMatch(
        paraNorm: String,
        passageNorm: String,
        minRunWords: Int
    ): Boolean {
        val paraWords = paraNorm.split(" ").filter { it.isNotBlank() }
        if (paraWords.size < minRunWords) return false
        for (i in 0..(paraWords.size - minRunWords)) {
            val window = paraWords.subList(i, i + minRunWords).joinToString(" ")
            if (passageNorm.contains(window)) return true
        }
        return false
    }

    private fun estimateOverlapCharLength(plainParagraph: String, matchedTokens: List<String>): Int {
        if (matchedTokens.isEmpty()) return 0
        val charSum = matchedTokens.sumOf { it.length } + (matchedTokens.size - 1).coerceAtLeast(0)
        return charSum.coerceIn(0, plainParagraph.length)
    }
}
