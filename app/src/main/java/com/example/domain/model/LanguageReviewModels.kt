package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.UUID

enum class ReviewScope(val labelAr: String) {
    SENTENCE("جملة"),
    PARAGRAPH("فقرة"),
    SECTION("مبحث"),
    CHAPTER("فصل"),
    FULL_RESEARCH("البحث كاملاً")
}

enum class ReviewDimension(val labelAr: String, val isPartB: Boolean) {
    LANGUAGE("اللغة", false),
    STYLE("الأسلوب", false),
    METHODOLOGY("المنهجية", true),
    SCIENCE("العلمية", true),
    TERMINOLOGY("الاصطلاحية", true),
    STRUCTURE("الهيكلية", true),
    GUIDE_COMPLIANCE("مطابقة دليل الجامعة", true);

    companion object {
        fun fromRaw(raw: String?): ReviewDimension? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class LanguageIssueType(val labelAr: String, val groupAr: String) {
    GRAMMAR("نحو", "السلامة اللغوية"),
    MORPHOLOGY("صرف", "السلامة اللغوية"),
    SPELLING("إملاء", "السلامة اللغوية"),
    PUNCTUATION("ترقيم", "السلامة اللغوية"),
    SENTENCE_STRUCTURE("بناء الجملة", "الصياغة والتركيب"),
    CLARITY("وضوح", "الصياغة والتركيب"),
    WORDINESS("حشو", "الاقتصاد اللغوي"),
    REPETITION("تكرار", "الاقتصاد اللغوي"),
    TRANSITION("انتقال", "الترابط والانسجام"),
    COHESION("تماسك الفقرة", "الترابط والانسجام"),
    LITERAL_TRANSLATION("ترجمة حرفية", "الأصالة الأسلوبية"),
    ARTIFICIAL_CONSTRUCTION("تركيب اصطناعي", "الأصالة الأسلوبية"),
    GENERIC_AI_STYLE("أسلوب آلي نمطي", "الأصالة الأسلوبية")
}

enum class AcademicIssueType(
    val dimension: ReviewDimension,
    val labelAr: String,
    val groupAr: String
) {
    // 1. Methodology (المنهجية — الباب 8 §5، الباب 20 §4)
    METHOD_MISSING(ReviewDimension.METHODOLOGY, "غياب المنهج المعلن", "المراجعة المنهجية"),
    METHOD_CONTRADICTION(ReviewDimension.METHODOLOGY, "تعارض مع المنهج المعلن", "المراجعة المنهجية"),
    METHOD_UNDERUSED(ReviewDimension.METHODOLOGY, "ضعف توظيف المنهج", "المراجعة المنهجية"),
    METHOD_OVERAPPLIED(ReviewDimension.METHODOLOGY, "إفراط في توظيف منهج ثانوي", "المراجعة المنهجية"),

    // 2. Scientific (العلمية — الباب 20 §5)
    UNSUPPORTED_CLAIM(ReviewDimension.SCIENCE, "ادعاء غير مسند بمصدر", "المراجعة العلمية والتوثيقية"),
    INTERNAL_CONTRADICTION(ReviewDimension.SCIENCE, "تعارض داخلي في المتن", "المراجعة العلمية والتوثيقية"),
    CIRCULAR_REASONING(ReviewDimension.SCIENCE, "استدلال دائري / مصادرة على المطلوب", "المراجعة العلمية والتوثيقية"),
    OVERGENERALIZATION(ReviewDimension.SCIENCE, "تعميم غير مقيّد", "المراجعة العلمية والتوثيقية"),
    POSSIBLE_MISATTRIBUTION(ReviewDimension.SCIENCE, "احتمال خطأ في العزو للمصدر", "المراجعة العلمية والتوثيقية"),
    UNVERIFIED_AGAINST_SOURCE(ReviewDimension.SCIENCE, "إحالة غير متحقق منها لغياب النص", "المراجعة العلمية والتوثيقية"),

    // 3. Terminology (الاصطلاحية — الباب 5، الباب 8)
    TERM_INCONSISTENCY(ReviewDimension.TERMINOLOGY, "اضطراب وتباين اصطلاحي", "المراجعة الاصطلاحية"),
    TERM_IMPRECISION(ReviewDimension.TERMINOLOGY, "عدم دقة المصطلح", "المراجعة الاصطلاحية"),
    DISCIPLINE_MISMATCH(ReviewDimension.TERMINOLOGY, "خلط اصطلاحي بين التخصصات", "المراجعة الاصطلاحية"),
    TERM_PROJECTION(ReviewDimension.TERMINOLOGY, "إسقاط اصطلاحي متعسّف", "المراجعة الاصطلاحية"),

    // 4. Structural (الهيكلية — الباب 8)
    HEADING_CONTENT_MISMATCH(ReviewDimension.STRUCTURE, "تباين العنوان مع المضمون", "المراجعة الهيكلية"),
    CHAPTER_REDUNDANCY(ReviewDimension.STRUCTURE, "تكرار وتداخل بين الفصول/المباحث", "المراجعة الهيكلية"),
    UNBALANCED_STRUCTURE(ReviewDimension.STRUCTURE, "عدم توازن البناء الهيكلي", "المراجعة الهيكلية"),
    BROKEN_PROGRESSION(ReviewDimension.STRUCTURE, "انقطاع التسلسل المنطقي", "المراجعة الهيكلية"),
    MISSING_TRANSITION(ReviewDimension.STRUCTURE, "غياب الربط الهيكلي بين الأقسام", "المراجعة الهيكلية"),
    OUTLINE_DRIFT(ReviewDimension.STRUCTURE, "انحراف عن الخطة العلمية المعتمدة", "المراجعة الهيكلية"),

    // 5. Guide Compliance (مطابقة دليل الجامعة)
    GUIDE_REQUIRED_SECTION_MISSING(ReviewDimension.GUIDE_COMPLIANCE, "قسم إلزامي مفقود وفق الدليل", "مطابقة دليل الجامعة"),
    GUIDE_PAGE_LIMIT_EXCEEDED(ReviewDimension.GUIDE_COMPLIANCE, "مخالفة حد الصفحات في الدليل", "مطابقة دليل الجامعة"),
    GUIDE_HEADING_FORMAT(ReviewDimension.GUIDE_COMPLIANCE, "تنسيق العناوين وفق الدليل", "مطابقة دليل الجامعة"),
    GUIDE_FOOTNOTE_FORMAT(ReviewDimension.GUIDE_COMPLIANCE, "نظام الهوامش وفق الدليل", "مطابقة دليل الجامعة"),
    GUIDE_BIBLIOGRAPHY_FORMAT(ReviewDimension.GUIDE_COMPLIANCE, "قائمة المراجع وفق الدليل", "مطابقة دليل الجامعة"),
    GUIDE_RULE_UNVERIFIED(ReviewDimension.GUIDE_COMPLIANCE, "قاعدة إرشادية غير متحقق منها", "مطابقة دليل الجامعة");

    companion object {
        fun fromRaw(raw: String?): AcademicIssueType? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }

        fun forDimension(dimension: ReviewDimension): List<AcademicIssueType> =
            entries.filter { it.dimension == dimension }
    }
}

fun defaultDimensionForIssue(issueType: String): String {
    val clean = issueType.trim().uppercase()
    AcademicIssueType.fromRaw(clean)?.let { return it.dimension.name }
    return when (clean) {
        LanguageIssueType.TRANSITION.name,
        LanguageIssueType.COHESION.name,
        LanguageIssueType.LITERAL_TRANSLATION.name,
        LanguageIssueType.ARTIFICIAL_CONSTRUCTION.name,
        LanguageIssueType.GENERIC_AI_STYLE.name -> ReviewDimension.STYLE.name
        else -> ReviewDimension.LANGUAGE.name
    }
}

enum class ReviewSeverity(val labelAr: String) {
    MINOR("طفيف"),
    MODERATE("متوسط"),
    MAJOR("جوهري")
}

enum class SuggestionStatus(val labelAr: String) {
    PENDING("بانتظار القرار"),
    ACCEPTED("معتمد"),
    REJECTED("مرفوض"),
    EDITED("معدل ومعتمد")
}

data class CentralTermDefinition(
    val canonicalTerm: String,
    val definition: String = "",
    val discipline: String = DisciplineCategory.LAW.name,
    val conflictingVariants: List<String> = emptyList(),
    val authoritativeSourceTitle: String? = null
)

data class MethodologyProfile(
    val primaryMethodology: String = "",
    val secondaryMethodologies: List<String> = emptyList(),
    val discipline: String = DisciplineCategory.LAW.name,
    val legalSystemOrMadhhab: String? = null,
    val methodologyNotes: String? = null,
    val centralTerms: List<CentralTermDefinition> = emptyList()
) {
    fun disciplineEnum(): DisciplineCategory = safeEnumValueOf(discipline, DisciplineCategory.LAW)
}

fun ResearchProject.toMethodologyProfile(
    extraCentralTerms: List<CentralTermDefinition> = emptyList()
): MethodologyProfile {
    val parsedTerms = buildList {
        addAll(extraCentralTerms)
        val notes = methodologyNotes.orEmpty()
        if (notes.isNotBlank()) {
            notes.lines().forEach { line ->
                val trimmed = line.trim()
                val prefixes = listOf("مصطلح:", "المصطلح:", "term:")
                val prefix = prefixes.firstOrNull { trimmed.startsWith(it, ignoreCase = true) }
                if (prefix != null) {
                    val body = trimmed.removePrefix(prefix).trim()
                    val parts = body.split("=", ":", "—", "|").map { it.trim() }.filter { it.isNotEmpty() }
                    val term = parts.firstOrNull().orEmpty()
                    if (term.isNotBlank()) {
                        val variantsRaw = parts.getOrNull(1).orEmpty()
                        val variants = variantsRaw.split("،", ",").map { it.trim() }.filter { it.isNotBlank() && it != term }
                        add(
                            CentralTermDefinition(
                                canonicalTerm = term,
                                definition = parts.getOrNull(2).orEmpty(),
                                discipline = discipline,
                                conflictingVariants = variants,
                                authoritativeSourceTitle = "ملف الهوية المنهجية"
                            )
                        )
                    }
                }
            }
        }
    }.distinctBy { it.canonicalTerm.trim() }

    return MethodologyProfile(
        primaryMethodology = primaryMethodology,
        secondaryMethodologies = secondaryMethodologies,
        discipline = discipline,
        legalSystemOrMadhhab = legalSystemOrMadhhab,
        methodologyNotes = methodologyNotes,
        centralTerms = parsedTerms
    )
}

@Keep
@IgnoreExtraProperties
data class ReviewTargetRef(
    val sectionId: String = "",
    val paragraphIndex: Long = 0L,
    val startOffset: Long = 0L,
    val endOffset: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class ReviewSuggestion(
    @DocumentId val id: String = "",
    val suggestionId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sessionId: String = "",
    val dimension: String = ReviewDimension.LANGUAGE.name,
    val scope: String = ReviewScope.PARAGRAPH.name,
    val targetRef: ReviewTargetRef = ReviewTargetRef(),
    val passageId: String = "",
    val originalText: String = "",
    val proposedText: String = "",
    val issueType: String = LanguageIssueType.CLARITY.name,
    val explanation: String = "",
    val severity: String = ReviewSeverity.MINOR.name,
    val status: String = SuggestionStatus.PENDING.name,
    val researcherEditedText: String? = null,
    val linkedFootnoteId: String? = null,
    val linkedPassageId: String? = null,
    val linkedGuideRuleId: String? = null,
    val targetOutlineNodeId: String? = null,
    val appliedRevisionId: String? = null,
    val appliedDecisionLogId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val reviewedAt: Timestamp? = null
) {
    fun resolvedSuggestionId(): String = suggestionId.ifBlank { id }
    fun scopeEnum(): ReviewScope = safeEnumValueOf(scope, ReviewScope.PARAGRAPH)
    fun dimensionEnum(): ReviewDimension =
        ReviewDimension.fromRaw(dimension) ?: ReviewDimension.valueOf(defaultDimensionForIssue(issueType))
    fun issueTypeEnum(): LanguageIssueType = safeEnumValueOf(issueType, LanguageIssueType.CLARITY)
    fun academicIssueTypeEnum(): AcademicIssueType? = AcademicIssueType.fromRaw(issueType)
    fun resolvedIssueLabelAr(): String =
        academicIssueTypeEnum()?.labelAr ?: issueTypeEnum().labelAr
    fun resolvedIssueGroupAr(): String =
        academicIssueTypeEnum()?.groupAr ?: issueTypeEnum().groupAr
    fun severityEnum(): ReviewSeverity = safeEnumValueOf(severity, ReviewSeverity.MINOR)
    fun statusEnum(): SuggestionStatus = safeEnumValueOf(status, SuggestionStatus.PENDING)
    fun isGuideRuleUnverifiedNotice(): Boolean =
        issueType == AcademicIssueType.GUIDE_RULE_UNVERIFIED.name
    fun isUnverifiedSourceNotice(): Boolean =
        issueType == AcademicIssueType.UNVERIFIED_AGAINST_SOURCE.name
    fun isDirectTextPatchApplicable(sectionContent: String): Boolean {
        if (dimensionEnum().isPartB && isGuideRuleUnverifiedNotice()) return false
        if (originalText.isBlank() || proposedText.isBlank() || originalText == proposedText) return false
        return sectionContent.contains(originalText) && !dimensionEnum().isPartB
    }
}

@Keep
@IgnoreExtraProperties
data class ReviewSession(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val dimension: String = ReviewDimension.LANGUAGE.name,
    val scope: String = ReviewScope.PARAGRAPH.name,
    val targetRef: ReviewTargetRef = ReviewTargetRef(),
    val language: String = "AR",
    val suggestionsGenerated: Long = 0L,
    val suggestionsAccepted: Long = 0L,
    val suggestionsRejected: Long = 0L,
    val startedAt: Timestamp? = null,
    val completedAt: Timestamp? = null,
    val aiInvoked: Boolean = false
) {
    fun resolvedSessionId(): String = sessionId.ifBlank { id }
    fun dimensionEnum(): ReviewDimension = safeEnumValueOf(dimension, ReviewDimension.LANGUAGE)
    fun scopeEnum(): ReviewScope = safeEnumValueOf(scope, ReviewScope.PARAGRAPH)
    fun isCompleted(): Boolean = completedAt != null
}

data class OutOfScopeNotice(
    val flag: String = LanguageStyleReviewEngine.OUT_OF_SCOPE_FOR_8A,
    val categoryAr: String,
    val reasonAr: String,
    val excerpt: String = ""
)

data class LanguageReviewOutput(
    val scope: ReviewScope,
    val targetRef: ReviewTargetRef,
    val language: String = "AR",
    val suggestions: List<ReviewSuggestion>,
    val outOfScopeNotices: List<OutOfScopeNotice> = emptyList(),
    val aiInvoked: Boolean = false,
    val verificationNotice: String = "",
    val dimension: ReviewDimension = ReviewDimension.LANGUAGE
)

data class RawLanguageSuggestionCandidate(
    val sectionId: String = "",
    val paragraphIndex: Int = 0,
    val originalText: String = "",
    val proposedText: String = "",
    val issueTypeRaw: String = "",
    val explanation: String = "",
    val severityRaw: String = "",
    val linkedFootnoteId: String? = null,
    val linkedPassageId: String? = null,
    val linkedGuideRuleId: String? = null,
    val targetOutlineNodeId: String? = null
)

data class SectionTextUnit(
    val section: DocumentSection,
    val paragraphs: List<ParagraphSpan>
)

data class ParagraphSpan(
    val paragraphIndex: Int,
    val text: String,
    val startOffset: Int,
    val endOffset: Int
)

data class SentenceSpan(
    val paragraphIndex: Int,
    val sentenceIndex: Int,
    val text: String,
    val startOffset: Int,
    val endOffset: Int
)

/**
 * Academic Language and Style Review Engine (Prompt 8a — Part A ONLY).
 *
 * Covers Arabic grammar, morphology, spelling, punctuation, sentence structure, clarity,
 * wordiness, repetition, transitions, paragraph cohesion, literal translation calques,
 * artificial constructions, and generic AI style across 5 scopes (SENTENCE, PARAGRAPH,
 * SECTION, CHAPTER, FULL_RESEARCH).
 *
 * Strictly refuses and flags Part B items (methodological, scientific/evidential,
 * terminological, structural, or university-guide compliance) with OUT_OF_SCOPE_FOR_8A.
 */
object LanguageStyleReviewEngine {

    const val OUT_OF_SCOPE_FOR_8A = "OUT_OF_SCOPE_FOR_8A"
    const val LANGUAGE_AR = "AR"

    private val SENTENCE_SPLIT_REGEX = Regex("""(?<=[.!؟؛])\s+""")

    private data class PatternRule(
        val regex: Regex,
        val replacement: (MatchResult) -> String,
        val issueType: LanguageIssueType,
        val severity: ReviewSeverity,
        val explanation: String
    )

    private const val WB_START = """(?<=^|[\s،؛.!؟«»"()])"""
    private const val WB_END = """(?=$|[\s،؛.!؟«»"()])"""

    private val DETERMINISTIC_RULES: List<PatternRule> = listOf(
        // GRAMMAR (نحو)
        PatternRule(
            regex = Regex("""$WB_START(على|في|من|إلى|عن|ب|ل)\s+الباحثون$WB_END"""),
            replacement = { m -> "${m.groupValues[1]} الباحثين" },
            issueType = LanguageIssueType.GRAMMAR,
            severity = ReviewSeverity.MAJOR,
            explanation = "الاسم المجرور بحرف الجر من جمع المذكر السالم يُجرّ بالياء لا بالواو."
        ),
        PatternRule(
            regex = Regex("""${WB_START}إن\s+الباحثون$WB_END"""),
            replacement = { "إن الباحثين" },
            issueType = LanguageIssueType.GRAMMAR,
            severity = ReviewSeverity.MAJOR,
            explanation = "اسم «إنّ» منصوب بالياء لأنه جمع مذكر سالم."
        ),
        PatternRule(
            regex = Regex("""${WB_START}كان\s+الباحثين$WB_END"""),
            replacement = { "كان الباحثون" },
            issueType = LanguageIssueType.GRAMMAR,
            severity = ReviewSeverity.MAJOR,
            explanation = "اسم «كان» مرفوع بالواو لأنه جمع مذكر سالم."
        ),
        PatternRule(
            regex = Regex("""$WB_START(القانون|النص|الفصل|الحكم|المنهج)\s+التي$WB_END"""),
            replacement = { m -> "${m.groupValues[1]} الذي" },
            issueType = LanguageIssueType.GRAMMAR,
            severity = ReviewSeverity.MODERATE,
            explanation = "يطابق الاسم الموصول منعوته المذكّر المفرد فيُكتب «الذي»."
        ),
        PatternRule(
            regex = Regex("""$WB_START(الدراسة|المسألة|الفقرة|القاعدة|المحكمة)\s+الذي$WB_END"""),
            replacement = { m -> "${m.groupValues[1]} التي" },
            issueType = LanguageIssueType.GRAMMAR,
            severity = ReviewSeverity.MODERATE,
            explanation = "يطابق الاسم الموصول منعوته المؤنث المفرد فيُكتب «التي»."
        ),

        // MORPHOLOGY (صرف)
        PatternRule(
            regex = Regex("""${WB_START}الغير\s+(قانوني|شرعي|منطقي|دقيق|مباشر|مكتمل|صحيح|مطبق|محدود|مناسب)(ة)?$WB_END"""),
            replacement = { m -> "غير ال${m.groupValues[1]}${m.groupValues[2]}" },
            issueType = LanguageIssueType.MORPHOLOGY,
            severity = ReviewSeverity.MODERATE,
            explanation = "لا تدخل «ال» التعريف على لفظ «غير»، بل تُضاف إلى الاسم المعرّف بعدها."
        ),
        PatternRule(
            regex = Regex("""${WB_START}استبيانات$WB_END"""),
            replacement = { "استبانات" },
            issueType = LanguageIssueType.MORPHOLOGY,
            severity = ReviewSeverity.MINOR,
            explanation = "جمع «استبانة» الصحيح صرفياً هو «استبانات» لانتمائه إلى الفعل استبان."
        ),
        PatternRule(
            regex = Regex("""${WB_START}مدراء$WB_END"""),
            replacement = { "مديرين" },
            issueType = LanguageIssueType.MORPHOLOGY,
            severity = ReviewSeverity.MINOR,
            explanation = "يُجمع اسم الفاعل «مدير» جمع مذكر سالماً لا على صيغة «فعلاء»."
        ),

        // SPELLING (إملاء)
        PatternRule(
            regex = Regex("""$WB_START(قانونيه|علميه|شرعيه|اقتصاديه|منهجيه|قضائيه|تشريعيه|تونسيه|فقهيه|بحثيه|المدرسه|المساله|الهيئه|الرساله|الجامعه)$WB_END"""),
            replacement = { m ->
                when (val w = m.value) {
                    "الهيئه" -> "الهيئة"
                    "المساله" -> "المسألة"
                    else -> w.dropLast(1) + "ة"
                }
            },
            issueType = LanguageIssueType.SPELLING,
            severity = ReviewSeverity.MODERATE,
            explanation = "تُكتب التاء المربوطة منقوطةً في أواخر الأسماء والصفات المؤنثة تمييزاً لها عن الهاء."
        ),
        PatternRule(
            regex = Regex("""${WB_START}ذالك$WB_END"""),
            replacement = { "ذلك" },
            issueType = LanguageIssueType.SPELLING,
            severity = ReviewSeverity.MAJOR,
            explanation = "يُحذف الألف رسماً في اسم الإشارة «ذلك» وفق قواعد الإملاء القياسية."
        ),
        PatternRule(
            regex = Regex("""${WB_START}لاكن$WB_END"""),
            replacement = { "لكن" },
            issueType = LanguageIssueType.SPELLING,
            severity = ReviewSeverity.MAJOR,
            explanation = "تُكتب «لكن» بغير ألف بعد اللام في الرسم الإملائي الصحيح."
        ),
        PatternRule(
            regex = Regex("""${WB_START}شئ$WB_END"""),
            replacement = { "شيء" },
            issueType = LanguageIssueType.SPELLING,
            severity = ReviewSeverity.MODERATE,
            explanation = "تُكتب الهمزة المتطرفة في «شيء» على السطر بعد الياء الساكنة."
        ),

        // PUNCTUATION (ترقيم)
        PatternRule(
            regex = Regex("""\s+([،؛.!؟])"""),
            replacement = { m -> m.groupValues[1] },
            issueType = LanguageIssueType.PUNCTUATION,
            severity = ReviewSeverity.MINOR,
            explanation = "تُلاصق علامة الترقيم الكلمة السابقة لها مباشرة دون فراغ يسبقها."
        ),
        PatternRule(
            regex = Regex("""([،؛])\s*([،؛])|\.\.{1}(?!\.)|\?!|!\?"""),
            replacement = { m ->
                when {
                    m.value.contains("،") -> "،"
                    m.value.contains("؛") -> "؛"
                    m.value.contains("؟") -> "؟"
                    else -> "."
                }
            },
            issueType = LanguageIssueType.PUNCTUATION,
            severity = ReviewSeverity.MINOR,
            explanation = "يُكتفى بعلامة ترقيم واحدة مناسبة للمعنى في السياق الأكاديمي."
        ),

        // LITERAL_TRANSLATION (ترجمة حرفية)
        PatternRule(
            regex = Regex("""يلعب\s+دوراً?\s+(هاماً?|مهماً?|أساسياً?|كبيراً?)"""),
            replacement = { "يؤدي دوراً رئيساً" },
            issueType = LanguageIssueType.LITERAL_TRANSLATION,
            severity = ReviewSeverity.MODERATE,
            explanation = "تعبير «يلعب دوراً» ترجمة حرفية مألوفة، والأفصح في العربية الأكاديمية «يؤدي دوراً» أو «يسهم في»."
        ),
        PatternRule(
            regex = Regex("""يلقي\s+الضوء\s+على"""),
            replacement = { "يكشف عن أو يوضح" },
            issueType = LanguageIssueType.LITERAL_TRANSLATION,
            severity = ReviewSeverity.MINOR,
            explanation = "عبارة «يلقي الضوء على» ترجمة حرفية شائعة ويُستحسن استبدال فعل عربي مباشر بها."
        ),
        PatternRule(
            regex = Regex("""في\s+نهاية\s+المطاف"""),
            replacement = { "في المحصلة" },
            issueType = LanguageIssueType.LITERAL_TRANSLATION,
            severity = ReviewSeverity.MINOR,
            explanation = "عبارة «في نهاية المطاف» من التراكيب المترجمة حرفياً، والأرصن علمياً «في المحصلة» أو «خلاصة القول»."
        ),
        PatternRule(
            regex = Regex("""الأخذ\s+بعين\s+الاعتبار"""),
            replacement = { "مراعاة" },
            issueType = LanguageIssueType.LITERAL_TRANSLATION,
            severity = ReviewSeverity.MINOR,
            explanation = "تُستبدل بتركيب «الأخذ بعين الاعتبار» صيغةٌ عربية أوجز مثل «مراعاة» أو «استحضار»."
        ),
        PatternRule(
            regex = Regex("""من\s+وجهة\s+نظر\s+"""),
            replacement = { "من منظور " },
            issueType = LanguageIssueType.LITERAL_TRANSLATION,
            severity = ReviewSeverity.MINOR,
            explanation = "صيغة «من منظور» أو «وفق تقدير» أكثر إحكاماً وأقرب إلى الفصحى الأكاديمية من «من وجهة نظر»."
        ),

        // ARTIFICIAL_CONSTRUCTION (تركيب اصطناعي)
        PatternRule(
            regex = Regex("""يقوم\s+الباحث\s+بـ?(دراسة|تحليل|عرض|بيان|مناقشة)"""),
            replacement = { m ->
                when (m.groupValues[1]) {
                    "دراسة" -> "يدرس الباحث"
                    "تحليل" -> "يحلل الباحث"
                    "عرض" -> "يعرض الباحث"
                    "بيان" -> "يبيّن الباحث"
                    else -> "يناقش الباحث"
                }
            },
            issueType = LanguageIssueType.ARTIFICIAL_CONSTRUCTION,
            severity = ReviewSeverity.MODERATE,
            explanation = "الفعل المباشر «يدرس/يحلل» أقوى وأسلم سبكاً من التركيب الاصطناعي «يقوم بـ + مصدر»."
        ),
        PatternRule(
            regex = Regex("""يتم\s+(القيام\s+بـ?|معالجة|دراسة|تحليل|اعتماد)$WB_END"""),
            replacement = { m ->
                when {
                    m.groupValues[1].contains("معالجة") -> "تُعالج"
                    m.groupValues[1].contains("دراسة") -> "تُدرس"
                    m.groupValues[1].contains("تحليل") -> "يُحلل"
                    m.groupValues[1].contains("اعتماد") -> "يُعتمد"
                    else -> "يُنجز"
                }
            },
            issueType = LanguageIssueType.ARTIFICIAL_CONSTRUCTION,
            severity = ReviewSeverity.MODERATE,
            explanation = "المبني للمجهول الصرفي أو الفعل المباشر يغني عن التركيب الاصطناعي «يتم + مصدر»."
        ),
        PatternRule(
            regex = Regex("""عملية\s+(تحليل|دراسة|توثيق|صياغة|تقويم)"""),
            replacement = { m -> m.groupValues[1] },
            issueType = LanguageIssueType.ARTIFICIAL_CONSTRUCTION,
            severity = ReviewSeverity.MINOR,
            explanation = "إقحام لفظ «عملية» قبل المصدر تركيب اصطناعي لا يضيف معنى جديداً."
        ),

        // GENERIC_AI_STYLE (أسلوب آلي نمطي)
        PatternRule(
            regex = Regex("""في\s+عالم\s+اليوم\s+سريع\s+التغي[ّ]?ر[^.،]*[،,]?"""),
            replacement = { "في السياق المعاصر لهذه المسألة،" },
            issueType = LanguageIssueType.GENERIC_AI_STYLE,
            severity = ReviewSeverity.MAJOR,
            explanation = "هذه الافتتاحية من القوالب الآلية النمطية العامة ولا تلائم التوطئة العلمية الدقيقة."
        ),
        PatternRule(
            regex = Regex("""شهدت\s+العقود\s+الأخيرة\s+تطوراً?\s+متسارعاً?[^.،]*[،,]?"""),
            replacement = { "تطورت المعالجة العلمية لهذه القضية حديثاً،" },
            issueType = LanguageIssueType.GENERIC_AI_STYLE,
            severity = ReviewSeverity.MODERATE,
            explanation = "تُستبدل بهذه العبارة النمطية صياغة محددة متصلة بموضوع البحث مباشرة."
        ),
        PatternRule(
            regex = Regex("""مما\s+لا\s+شك\s+فيه\s+أن\s+هذا\s+الموضوع\s+يكتسي\s+أهمية\s+بالغة"""),
            replacement = { "تستمد هذه المسألة أهميتها من أثرها العلمي المباشر" },
            issueType = LanguageIssueType.GENERIC_AI_STYLE,
            severity = ReviewSeverity.MODERATE,
            explanation = "العبارة إنشائية نمطية عامة ويُفضّل ربط الأهمية بمسوغ تعبيري محدد."
        ),
        PatternRule(
            regex = Regex("""في\s+ختام\s+هذا\s+المطاف"""),
            replacement = { "وخلاصةً لهذا التحليل" },
            issueType = LanguageIssueType.GENERIC_AI_STYLE,
            severity = ReviewSeverity.MODERATE,
            explanation = "صياغة آلية مكررة يُفضّل استبدال رابط ختامي أكاديمي رصين بها."
        ),

        // WORDINESS (حشو)
        PatternRule(
            regex = Regex("""من\s+الجدير\s+بالذكر\s+أنه\s+يجب\s+علينا\s+أن"""),
            replacement = { "ينبغي" },
            issueType = LanguageIssueType.WORDINESS,
            severity = ReviewSeverity.MODERATE,
            explanation = "في العبارة حشو لفظي طويل يمكن تكثيفه في فعل دال واحد دون فقدان المعنى."
        ),
        PatternRule(
            regex = Regex("""في\s+حقيقة\s+الأمر\s+والواقع"""),
            replacement = { "في الواقع" },
            issueType = LanguageIssueType.WORDINESS,
            severity = ReviewSeverity.MINOR,
            explanation = "ترادف «حقيقة الأمر» و«الواقع» يُعدّ حشواً لفظياً لا يضيف معنى مستقلاً."
        ),
        PatternRule(
            regex = Regex("""بشكل\s+كبير\s+جداً\s+جداً"""),
            replacement = { "بدرجة ملحوظة" },
            issueType = LanguageIssueType.WORDINESS,
            severity = ReviewSeverity.MINOR,
            explanation = "تكرار التوكيد بعبارات عامية («جداً جداً») يضعف الرصانة الأكاديمية."
        ),
        PatternRule(
            regex = Regex("""لا\s+بد\s+من\s+الإشارة\s+والتنويه\s+إلى\s+أن"""),
            replacement = { "تجدر الإشارة إلى أن" },
            issueType = LanguageIssueType.WORDINESS,
            severity = ReviewSeverity.MINOR,
            explanation = "الجمع بين «الإشارة والتنويه» ترادف غير مسوّغ في الأسلوب العلمي."
        ),

        // CLARITY (وضوح)
        PatternRule(
            regex = Regex("""هذا\s+الشيء\s+المذكور\s+أعلاه"""),
            replacement = { "هذا المعطى السابق" },
            issueType = LanguageIssueType.CLARITY,
            severity = ReviewSeverity.MODERATE,
            explanation = "لفظ «الشيء» مبهم في الكتابة العلمية ويُفضّل استبداله باسم محدد واضح الدلالة."
        ),
        PatternRule(
            regex = Regex("""بعض\s+الأشياء\s+المتعددة"""),
            replacement = { "جملة من العناصر" },
            issueType = LanguageIssueType.CLARITY,
            severity = ReviewSeverity.MINOR,
            explanation = "الجمع بين «بعض» و«المتعددة» مع لفظ «الأشياء» يورث غموضاً دلالياً."
        )
    )

    private val PART_B_GUARD_PATTERNS: List<Pair<String, Regex>> = listOf(
        "المراجعة المنهجية (الباب 8ب)" to Regex(
            """(تقييم\s+المنهج|صحة\s+الفرضية|صياغة\s+الإشكالية\s+المنهجية|العينة\s+الإحصائية|المنهج\s+الاستقرائي|المراجعة\s+المنهجية|منهجية\s+البحث\s+غير\s+كافية)"""
        ),
        "التحقق العلمي وكفاية الأدلة (الباب 8ب)" to Regex(
            """(كفاية\s+الأدلة|نقص\s+التخريج|تخريج\s+الحديث|صحة\s+السند|بطلان\s+الاستدلال\s+العلمي|حجية\s+الدليل\s+القانوني|نسبة\s+القول\s+للمذهب|صحة\s+المعلومة\s+العلمية)"""
        ),
        "المراجعة الاصطلاحية (الباب 8ب)" to Regex(
            """(ضبط\s+المصطلح|الإسقاط\s+الاصطلاحي|التكييف\s+القانوني\s+للمفهوم|المصطلح\s+الفقهي\s+الدقيق|تغيير\s+المصطلح\s+الشرعي|المراجعة\s+الاصطلاحية)"""
        ),
        "المراجعة الهيكلية وبنية الخطة (الباب 8ب)" to Regex(
            """(إعادة\s+هيكلة\s+الفصول|توازن\s+الأبواب|دمج\s+المبحث|ترتيب\s+خطة\s+البحث|نقل\s+الفصل\s+الثاني|المراجعة\s+الهيكلية)"""
        ),
        "مطابقة دليل الجامعة والتنسيق المطبعي (الباب 8ب)" to Regex(
            """(حجم\s+الخط\s+في\s+الدليل|نظام\s+الهوامش\s+وفق\s+دليل\s+الجامعة|عدد\s+الصفحات\s+الإلزامي|هوامش\s+الصفحة\s+المطبعية|مخالفة\s+دليل\s+الجامعة)"""
        )
    )

    private val STOPWORDS = setOf(
        "في", "من", "على", "إلى", "عن", "أن", "إن", "كان", "كانت", "التي", "الذي",
        "الذين", "هذا", "هذه", "ذلك", "تلك", "كما", "حيث", "بين", "خلال", "عند",
        "بعد", "قبل", "مع", "قد", "لقد", "أما", "أو", "ثم", "بل", "لكن", "حتى",
        "لأن", "إذا", "ما", "لا", "لم", "لن", "هو", "هي", "هم"
    )

    fun buildPassageId(
        sectionId: String,
        paragraphIndex: Int,
        startOffset: Int,
        endOffset: Int
    ): String {
        val cleanSec = sectionId.ifBlank { "global" }.replace(Regex("""[^a-zA-Z0-9_\-]"""), "_")
        return "sec_${cleanSec}_p${paragraphIndex}_${startOffset}_${endOffset}"
    }

    fun disciplineRegisterGuidance(discipline: DisciplineCategory): String = when (discipline) {
        DisciplineCategory.LAW ->
            "السجل اللغوي المطلوب: عربية قانونية أكاديمية محكمة ودقيقة السبك (نحو التقرير والتقنين والتعليل)، دون المساس بالتكييف أو المصطلح القانوني."
        DisciplineCategory.ISLAMIC_STUDIES ->
            "السجل اللغوي المطلوب: عربية علمية تراثية رصينة واضحة العبارة، دون المساس بتحرير الأقوال أو نسبة المذاهب أو المصطلح الأصولي."
        DisciplineCategory.COMPARATIVE ->
            "السجل اللغوي المطلوب: عربية أكاديمية مقارنة متزنة تراعي سلاسة الانتقال اللغوي بين الصياغات دون إسقاط أو تعديل اصطلاحي."
    }

    fun disciplineRegisterSummaryAr(discipline: DisciplineCategory): String = when (discipline) {
        DisciplineCategory.LAW -> "سجل قانوني أكاديمي رصين (مراجعة لغوية وأسلوبية فقط)"
        DisciplineCategory.ISLAMIC_STUDIES -> "سجل شرعي تراثي رصين (مراجعة لغوية وأسلوبية فقط)"
        DisciplineCategory.COMPARATIVE -> "سجل تحليلي مقارن متزن (مراجعة لغوية وأسلوبية فقط)"
    }

    fun splitParagraphs(text: String): List<ParagraphSpan> {
        if (text.isEmpty()) return emptyList()
        val spans = mutableListOf<ParagraphSpan>()
        var cursor = 0
        var pIndex = 0
        while (cursor < text.length) {
            while (cursor < text.length && (text[cursor] == '\n' || text[cursor] == '\r')) {
                cursor++
            }
            if (cursor >= text.length) break
            var end = cursor
            while (end < text.length && text[end] != '\n' && text[end] != '\r') {
                end++
            }
            val rawSlice = text.substring(cursor, end)
            val trimmed = rawSlice.trim()
            if (trimmed.isNotEmpty()) {
                val leadingSpaces = rawSlice.indexOf(trimmed.first()).coerceAtLeast(0)
                val absStart = cursor + leadingSpaces
                val absEnd = absStart + trimmed.length
                spans.add(
                    ParagraphSpan(
                        paragraphIndex = pIndex,
                        text = trimmed,
                        startOffset = absStart,
                        endOffset = absEnd
                    )
                )
                pIndex++
            }
            cursor = end
        }
        return spans
    }

    fun splitSentences(paragraph: ParagraphSpan): List<SentenceSpan> {
        val text = paragraph.text
        if (text.isBlank()) return emptyList()
        val results = mutableListOf<SentenceSpan>()
        val parts = SENTENCE_SPLIT_REGEX.split(text)
        var searchFrom = 0
        var sIdx = 0
        for (part in parts) {
            val clean = part.trim()
            if (clean.isEmpty()) continue
            val relIdx = text.indexOf(clean, startIndex = searchFrom).coerceAtLeast(0)
            val absStart = paragraph.startOffset + relIdx
            val absEnd = absStart + clean.length
            results.add(
                SentenceSpan(
                    paragraphIndex = paragraph.paragraphIndex,
                    sentenceIndex = sIdx,
                    text = clean,
                    startOffset = absStart,
                    endOffset = absEnd
                )
            )
            searchFrom = (relIdx + clean.length).coerceAtMost(text.length)
            sIdx++
        }
        return results
    }

    /**
     * Resolves all DocumentSections belonging to a CHAPTER OutlineNode, including
     * nested SECTION / SUBSECTION / BRANCH nodes under that chapter.
     */
    fun resolveChapterSections(
        chapterNode: OutlineNode,
        allOutlineNodes: List<OutlineNode>,
        allSections: List<DocumentSection>
    ): List<DocumentSection> {
        val childrenByParent = allOutlineNodes.groupBy { it.parentId }
        val collectedNodeIds = linkedSetOf(chapterNode.id)
        val queue = ArrayDeque<String>()
        queue.add(chapterNode.id)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            childrenByParent[current].orEmpty().forEach { child ->
                if (collectedNodeIds.add(child.id)) {
                    queue.add(child.id)
                }
            }
        }
        val explicitLinkedIds = allOutlineNodes
            .filter { it.id in collectedNodeIds }
            .mapNotNull { it.linkedSectionId?.takeIf { sid -> sid.isNotBlank() } }
            .toSet()

        return allSections.filter { sec ->
            sec.outlineNodeId in collectedNodeIds ||
                sec.id in explicitLinkedIds ||
                (chapterNode.linkedSectionId != null && sec.id == chapterNode.linkedSectionId)
        }
    }

    /**
     * Checks whether a review directive or raw issue/text crosses into Part B
     * (methodological, scientific/evidence, terminological, structural, or guide compliance).
     */
    fun detectOutOfScopePartB(
        text: String,
        requestedInstruction: String? = null
    ): List<OutOfScopeNotice> {
        val notices = mutableListOf<OutOfScopeNotice>()
        val probe = listOfNotNull(requestedInstruction?.trim(), text.take(1200).trim())
            .filter { it.isNotEmpty() }
            .joinToString("\n")

        if (probe.isEmpty()) return emptyList()

        for ((categoryAr, regex) in PART_B_GUARD_PATTERNS) {
            val match = regex.find(probe)
            if (match != null) {
                notices.add(
                    OutOfScopeNotice(
                        flag = OUT_OF_SCOPE_FOR_8A,
                        categoryAr = categoryAr,
                        reasonAr = "تم استبعاد بند متعلق بـ«$categoryAr» لأنه خارج نطاق المراجعة اللغوية والأسلوبية (الجزء أ) ومخصّص للجزء ب ($OUT_OF_SCOPE_FOR_8A).",
                        excerpt = match.value
                    )
                )
            }
        }
        return notices.distinctBy { it.categoryAr }
    }

    fun isOutOfScopeCandidate(candidate: RawLanguageSuggestionCandidate): OutOfScopeNotice? {
        val upperType = candidate.issueTypeRaw.trim().uppercase()
        val forbiddenTypes = setOf(
            "METHODOLOGY", "METHODOLOGICAL", "SCIENTIFIC", "EVIDENCE", "CITATIONS",
            "TERMINOLOGY", "TERMINOLOGICAL", "STRUCTURAL", "STRUCTURE",
            "GUIDE_COMPLIANCE", "UNIVERSITY_GUIDE", OUT_OF_SCOPE_FOR_8A
        )
        if (upperType in forbiddenTypes) {
            return OutOfScopeNotice(
                flag = OUT_OF_SCOPE_FOR_8A,
                categoryAr = "تصنيف خارج الجزء أ ($upperType)",
                reasonAr = "رفض المحرك مقترحاً مصنفاً خارج المراجعة اللغوية والأسلوبية ($OUT_OF_SCOPE_FOR_8A).",
                excerpt = candidate.originalText.take(120)
            )
        }
        val combined = "${candidate.explanation}\n${candidate.proposedText}"
        return detectOutOfScopePartB(combined).firstOrNull()
    }

    fun analyzeOffline(
        project: ResearchProject,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        targetSectionId: String? = null,
        targetParagraphIndex: Int = 0,
        targetSentenceIndex: Int = 0,
        requestedInstruction: String? = null,
        sessionId: String = "sess_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    ): LanguageReviewOutput {
        val activeSections = when (scope) {
            ReviewScope.SENTENCE, ReviewScope.PARAGRAPH, ReviewScope.SECTION -> {
                val chosen = sections.firstOrNull { it.id == targetSectionId } ?: sections.firstOrNull()
                if (chosen != null) listOf(chosen) else emptyList()
            }
            ReviewScope.CHAPTER, ReviewScope.FULL_RESEARCH -> sections.filter { it.content.isNotBlank() }
        }

        val combinedProbe = activeSections.joinToString("\n") { it.content }
        val instructionNotices = if (!requestedInstruction.isNullOrBlank()) {
            detectOutOfScopePartB("", requestedInstruction)
        } else {
            emptyList()
        }
        val contentNotices = detectOutOfScopePartB(combinedProbe)
        val outOfScopeNotices = (instructionNotices + contentNotices).distinctBy { it.categoryAr }

        // If the caller explicitly asked ONLY for a Part B review dimension, refuse to emit suggestions.
        if (instructionNotices.isNotEmpty()) {
            val targetRef = buildDefaultTargetRef(scope, activeSections, targetParagraphIndex, targetSentenceIndex)
            return LanguageReviewOutput(
                scope = scope,
                targetRef = targetRef,
                language = LANGUAGE_AR,
                suggestions = emptyList(),
                outOfScopeNotices = outOfScopeNotices,
                aiInvoked = false,
                verificationNotice = "$OUT_OF_SCOPE_FOR_8A: الطلب المصنّف خارج المراجعة اللغوية والأسلوبية (الجزء أ)."
            )
        }

        val collectedSuggestions = mutableListOf<ReviewSuggestion>()
        val registerLabel = disciplineRegisterSummaryAr(project.disciplineEnum())

        when (scope) {
            ReviewScope.SENTENCE -> {
                val sec = activeSections.firstOrNull()
                if (sec != null) {
                    val paragraphs = splitParagraphs(sec.content)
                    val para = paragraphs.firstOrNull { it.paragraphIndex == targetParagraphIndex }
                        ?: paragraphs.firstOrNull()
                    if (para != null) {
                        val sentences = splitSentences(para)
                        val sent = sentences.firstOrNull { it.sentenceIndex == targetSentenceIndex }
                            ?: sentences.firstOrNull()
                        if (sent != null) {
                            collectedSuggestions += analyzeSentenceSpan(
                                userId = project.userId,
                                projectId = project.id,
                                sessionId = sessionId,
                                scope = ReviewScope.SENTENCE,
                                section = sec,
                                sentence = sent
                            )
                        }
                    }
                }
            }

            ReviewScope.PARAGRAPH -> {
                val sec = activeSections.firstOrNull()
                if (sec != null) {
                    val paragraphs = splitParagraphs(sec.content)
                    val para = paragraphs.firstOrNull { it.paragraphIndex == targetParagraphIndex }
                        ?: paragraphs.firstOrNull()
                    if (para != null) {
                        collectedSuggestions += analyzeParagraphSpan(
                            userId = project.userId,
                            projectId = project.id,
                            sessionId = sessionId,
                            scope = ReviewScope.PARAGRAPH,
                            section = sec,
                            paragraph = para,
                            previousParagraph = paragraphs.getOrNull(para.paragraphIndex - 1)
                        )
                    }
                }
            }

            ReviewScope.SECTION -> {
                val sec = activeSections.firstOrNull()
                if (sec != null) {
                    collectedSuggestions += analyzeSingleSection(
                        userId = project.userId,
                        projectId = project.id,
                        sessionId = sessionId,
                        scope = ReviewScope.SECTION,
                        section = sec
                    )
                }
            }

            ReviewScope.CHAPTER, ReviewScope.FULL_RESEARCH -> {
                activeSections.forEach { sec ->
                    collectedSuggestions += analyzeSingleSection(
                        userId = project.userId,
                        projectId = project.id,
                        sessionId = sessionId,
                        scope = scope,
                        section = sec
                    )
                }
                if (activeSections.size >= 2) {
                    collectedSuggestions += analyzeCrossSectionRepetition(
                        userId = project.userId,
                        projectId = project.id,
                        sessionId = sessionId,
                        scope = scope,
                        sections = activeSections
                    )
                }
            }
        }

        val deduplicated = collectedSuggestions.distinctBy {
            "${it.targetRef.sectionId}:${it.targetRef.startOffset}:${it.targetRef.endOffset}:${it.issueType}:${it.originalText}"
        }
        val targetRef = buildDefaultTargetRef(scope, activeSections, targetParagraphIndex, targetSentenceIndex)

        return LanguageReviewOutput(
            scope = scope,
            targetRef = targetRef,
            language = LANGUAGE_AR,
            suggestions = deduplicated,
            outOfScopeNotices = outOfScopeNotices,
            aiInvoked = false,
            verificationNotice = "فحص لغوي وأسلوبي محلي (${scope.labelAr}) وفق $registerLabel — التعديلات استشارية غير مدمّرة."
        )
    }

    private fun buildDefaultTargetRef(
        scope: ReviewScope,
        sections: List<DocumentSection>,
        paragraphIndex: Int,
        sentenceIndex: Int
    ): ReviewTargetRef {
        val sec = sections.firstOrNull() ?: return ReviewTargetRef()
        if (scope == ReviewScope.FULL_RESEARCH && sections.size > 1) {
            return ReviewTargetRef(
                sectionId = sec.id,
                paragraphIndex = 0L,
                startOffset = 0L,
                endOffset = sec.content.length.toLong()
            )
        }
        val paragraphs = splitParagraphs(sec.content)
        return when (scope) {
            ReviewScope.SENTENCE -> {
                val para = paragraphs.firstOrNull { it.paragraphIndex == paragraphIndex } ?: paragraphs.firstOrNull()
                val sent = para?.let { splitSentences(it).getOrNull(sentenceIndex) ?: splitSentences(it).firstOrNull() }
                if (sent != null) {
                    ReviewTargetRef(
                        sectionId = sec.id,
                        paragraphIndex = sent.paragraphIndex.toLong(),
                        startOffset = sent.startOffset.toLong(),
                        endOffset = sent.endOffset.toLong()
                    )
                } else {
                    ReviewTargetRef(sectionId = sec.id, paragraphIndex = 0L, startOffset = 0L, endOffset = 0L)
                }
            }
            ReviewScope.PARAGRAPH -> {
                val para = paragraphs.firstOrNull { it.paragraphIndex == paragraphIndex } ?: paragraphs.firstOrNull()
                if (para != null) {
                    ReviewTargetRef(
                        sectionId = sec.id,
                        paragraphIndex = para.paragraphIndex.toLong(),
                        startOffset = para.startOffset.toLong(),
                        endOffset = para.endOffset.toLong()
                    )
                } else {
                    ReviewTargetRef(sectionId = sec.id, paragraphIndex = 0L, startOffset = 0L, endOffset = 0L)
                }
            }
            ReviewScope.SECTION, ReviewScope.CHAPTER, ReviewScope.FULL_RESEARCH -> {
                ReviewTargetRef(
                    sectionId = sec.id,
                    paragraphIndex = 0L,
                    startOffset = 0L,
                    endOffset = sec.content.length.toLong()
                )
            }
        }
    }

    private fun analyzeSingleSection(
        userId: String,
        projectId: String,
        sessionId: String,
        scope: ReviewScope,
        section: DocumentSection
    ): List<ReviewSuggestion> {
        val paragraphs = splitParagraphs(section.content)
        val out = mutableListOf<ReviewSuggestion>()
        paragraphs.forEachIndexed { idx, para ->
            out += analyzeParagraphSpan(
                userId = userId,
                projectId = projectId,
                sessionId = sessionId,
                scope = scope,
                section = section,
                paragraph = para,
                previousParagraph = paragraphs.getOrNull(idx - 1)
            )
        }
        return out
    }

    private fun analyzeParagraphSpan(
        userId: String,
        projectId: String,
        sessionId: String,
        scope: ReviewScope,
        section: DocumentSection,
        paragraph: ParagraphSpan,
        previousParagraph: ParagraphSpan?
    ): List<ReviewSuggestion> {
        val suggestions = mutableListOf<ReviewSuggestion>()
        val sentences = splitSentences(paragraph)

        // 1. Sentence-level checks aggregated into paragraph/section/chapter/full research
        sentences.forEach { sentence ->
            suggestions += analyzeSentenceSpan(
                userId = userId,
                projectId = projectId,
                sessionId = sessionId,
                scope = scope,
                section = section,
                sentence = sentence
            )
        }

        // 2. Paragraph-level REPETITION check (same non-stopword stem/word repeated >= 3 times)
        val words = Regex("""[\p{InArabic}]{4,}""").findAll(paragraph.text).toList()
        val freq = words.groupBy { ArabicTextNormalizer.normalize(it.value) }
            .filterKeys { it !in STOPWORDS && it.length >= 4 }
        val overRepeated = freq.entries.firstOrNull { it.value.size >= 3 }
        if (overRepeated != null) {
            val lastOccurrence = overRepeated.value.last()
            val absStart = paragraph.startOffset + lastOccurrence.range.first
            val absEnd = paragraph.startOffset + lastOccurrence.range.last + 1
            val exactSlice = section.content.substring(absStart, absEnd)
            suggestions += createSuggestion(
                userId = userId,
                projectId = projectId,
                sessionId = sessionId,
                scope = scope,
                sectionId = section.id,
                paragraphIndex = paragraph.paragraphIndex,
                startOffset = absStart,
                endOffset = absEnd,
                originalText = exactSlice,
                proposedText = "المشار إليه",
                issueType = LanguageIssueType.REPETITION,
                explanation = "تكرّر لفظ «$exactSlice» ثلاث مرات أو أكثر داخل الفقرة الواحدة ويُفضّل تنويع الإشارة أو الإحالة بالضمير.",
                severity = ReviewSeverity.MODERATE
            )
        }

        // 3. Paragraph-level COHESION check (fragmented short disconnected sentences or clashing connectors)
        if (sentences.size >= 3 && sentences.all { it.text.split(Regex("""\s+""")).size <= 5 }) {
            val firstSentence = sentences.first()
            val secondSentence = sentences[1]
            val spanStart = firstSentence.startOffset
            val spanEnd = secondSentence.endOffset
            val originalPair = section.content.substring(spanStart, spanEnd)
            val joined = "${firstSentence.text.trimEnd('.', ' ')}، و${secondSentence.text.trimStart()}"
            suggestions += createSuggestion(
                userId = userId,
                projectId = projectId,
                sessionId = sessionId,
                scope = scope,
                sectionId = section.id,
                paragraphIndex = paragraph.paragraphIndex,
                startOffset = spanStart,
                endOffset = spanEnd,
                originalText = originalPair,
                proposedText = joined,
                issueType = LanguageIssueType.COHESION,
                explanation = "تتقطع الفقرة إلى جمل شديدة القِصر دون روابط دلالية، وضمّها يحسن تماسك الفقرة.",
                severity = ReviewSeverity.MODERATE
            )
        }

        // 4. Inter-paragraph / intra-paragraph TRANSITION check
        if (previousParagraph != null && paragraph.text.length >= 30 && previousParagraph.text.length >= 30) {
            val transitionMarkers = listOf(
                "وفي هذا السياق", "بناءً على ذلك", "فضلاً عن", "علاوةً على", "غير أن",
                "إلا أن", "من جهة أخرى", "تأسيساً على", "وبالمقابل", "أما", "ولذلك", "ومن ثم", "انطلاقاً من"
            )
            val firstSentence = sentences.firstOrNull()
            val startsWithTransition = transitionMarkers.any { paragraph.text.startsWith(it) }
            val mechanicalOpening = listOf("أيضاً ", "كذلك أيضاً", "ثم بعد ذلك أيضاً").firstOrNull {
                paragraph.text.startsWith(it)
            }
            if (mechanicalOpening != null && firstSentence != null) {
                val sliceEnd = (firstSentence.startOffset + mechanicalOpening.length).coerceAtMost(section.content.length)
                val exactOrig = section.content.substring(firstSentence.startOffset, sliceEnd)
                suggestions += createSuggestion(
                    userId = userId,
                    projectId = projectId,
                    sessionId = sessionId,
                    scope = scope,
                    sectionId = section.id,
                    paragraphIndex = paragraph.paragraphIndex,
                    startOffset = firstSentence.startOffset,
                    endOffset = sliceEnd,
                    originalText = exactOrig,
                    proposedText = "وتأسيساً على ما سبق، ",
                    issueType = LanguageIssueType.TRANSITION,
                    explanation = "تفتقر افتتاحية الفقرة إلى رابط انتقالي علمي دقيق يربطها بسابقتها.",
                    severity = ReviewSeverity.MINOR
                )
            } else if (!startsWithTransition && firstSentence != null &&
                paragraph.text.startsWith("تختلف ") || paragraph.text.startsWith("يعالج ")
            ) {
                val firstWordEnd = paragraph.text.indexOf(' ').let { if (it > 0) it else paragraph.text.length }
                val absEnd = (paragraph.startOffset + firstWordEnd).coerceAtMost(section.content.length)
                val exactOrig = section.content.substring(paragraph.startOffset, absEnd)
                suggestions += createSuggestion(
                    userId = userId,
                    projectId = projectId,
                    sessionId = sessionId,
                    scope = scope,
                    sectionId = section.id,
                    paragraphIndex = paragraph.paragraphIndex,
                    startOffset = paragraph.startOffset,
                    endOffset = absEnd,
                    originalText = exactOrig,
                    proposedText = "وفي هذا الإطار، $exactOrig",
                    issueType = LanguageIssueType.TRANSITION,
                    explanation = "إضافة رابط انتقالي في مستهل الفقرة يمنع الانقطاع الفجائي عن الفكرة السابقة.",
                    severity = ReviewSeverity.MINOR
                )
            }
        }

        return suggestions
    }

    private fun analyzeSentenceSpan(
        userId: String,
        projectId: String,
        sessionId: String,
        scope: ReviewScope,
        section: DocumentSection,
        sentence: SentenceSpan
    ): List<ReviewSuggestion> {
        val out = mutableListOf<ReviewSuggestion>()

        // Apply deterministic pattern rules
        for (rule in DETERMINISTIC_RULES) {
            val match = rule.regex.find(sentence.text)
            if (match != null) {
                val absStart = sentence.startOffset + match.range.first
                val absEnd = sentence.startOffset + match.range.last + 1
                if (absStart >= 0 && absEnd <= section.content.length && absStart < absEnd) {
                    val originalSlice = section.content.substring(absStart, absEnd)
                    val proposed = rule.replacement(match)
                    if (proposed != originalSlice && proposed.isNotBlank()) {
                        out += createSuggestion(
                            userId = userId,
                            projectId = projectId,
                            sessionId = sessionId,
                            scope = scope,
                            sectionId = section.id,
                            paragraphIndex = sentence.paragraphIndex,
                            startOffset = absStart,
                            endOffset = absEnd,
                            originalText = originalSlice,
                            proposedText = proposed,
                            issueType = rule.issueType,
                            explanation = rule.explanation,
                            severity = rule.severity
                        )
                    }
                }
            }
        }

        // SENTENCE_STRUCTURE: excessively long sentence (> 42 words without internal break)
        val wordList = sentence.text.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (wordList.size > 42 && !sentence.text.contains('؛')) {
            val midIdx = sentence.text.indexOf(" و", startIndex = sentence.text.length / 3)
            if (midIdx > 10 && midIdx + 2 < sentence.text.length) {
                val absStart = sentence.startOffset + midIdx
                val absEnd = (absStart + 2).coerceAtMost(section.content.length)
                val slice = section.content.substring(absStart, absEnd)
                out += createSuggestion(
                    userId = userId,
                    projectId = projectId,
                    sessionId = sessionId,
                    scope = scope,
                    sectionId = section.id,
                    paragraphIndex = sentence.paragraphIndex,
                    startOffset = absStart,
                    endOffset = absEnd,
                    originalText = slice,
                    proposedText = "؛ و",
                    issueType = LanguageIssueType.SENTENCE_STRUCTURE,
                    explanation = "تجاوزت الجملة اثنين وأربعين كلمة، وتقسيمها بفاصلة منقوطة أو جملتين مترابطتين يحسّن بناء الجملة.",
                    severity = ReviewSeverity.MODERATE
                )
            }
        }

        return out
    }

    private fun analyzeCrossSectionRepetition(
        userId: String,
        projectId: String,
        sessionId: String,
        scope: ReviewScope,
        sections: List<DocumentSection>
    ): List<ReviewSuggestion> {
        val phraseToLocations = mutableMapOf<String, MutableList<Pair<DocumentSection, ParagraphSpan>>>()
        val phraseRegex = Regex("""[\p{InArabic}]{4,}\s+[\p{InArabic}]{4,}\s+[\p{InArabic}]{4,}""")
        for (sec in sections) {
            for (para in splitParagraphs(sec.content)) {
                phraseRegex.findAll(para.text).forEach { m ->
                    val norm = ArabicTextNormalizer.normalize(m.value)
                    phraseToLocations.getOrPut(norm) { mutableListOf() }.add(sec to para)
                }
            }
        }
        val repeatedAcrossSections = phraseToLocations.entries
            .firstOrNull { entry -> entry.value.map { it.first.id }.distinct().size >= 2 }
            ?: return emptyList()

        val (targetSec, targetPara) = repeatedAcrossSections.value.last()
        val foundMatch = phraseRegex.findAll(targetPara.text).firstOrNull {
            ArabicTextNormalizer.normalize(it.value) == repeatedAcrossSections.key
        } ?: return emptyList()

        val absStart = targetPara.startOffset + foundMatch.range.first
        val absEnd = targetPara.startOffset + foundMatch.range.last + 1
        val orig = targetSec.content.substring(absStart, absEnd)

        return listOf(
            createSuggestion(
                userId = userId,
                projectId = projectId,
                sessionId = sessionId,
                scope = scope,
                sectionId = targetSec.id,
                paragraphIndex = targetPara.paragraphIndex,
                startOffset = absStart,
                endOffset = absEnd,
                originalText = orig,
                proposedText = "المعطى المذكور آنفاً",
                issueType = LanguageIssueType.REPETITION,
                explanation = "تكرّرت العبارة نفسها حرفياً عبر أكثر من مبحث ويُستحسن تنويع الصياغة على مستوى البحث.",
                severity = ReviewSeverity.MINOR
            )
        )
    }

    private fun createSuggestion(
        userId: String,
        projectId: String,
        sessionId: String,
        scope: ReviewScope,
        sectionId: String,
        paragraphIndex: Int,
        startOffset: Int,
        endOffset: Int,
        originalText: String,
        proposedText: String,
        issueType: LanguageIssueType,
        explanation: String,
        severity: ReviewSeverity
    ): ReviewSuggestion {
        val suggId = "sug_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return ReviewSuggestion(
            id = suggId,
            suggestionId = suggId,
            userId = userId,
            projectId = projectId,
            sessionId = sessionId,
            dimension = defaultDimensionForIssue(issueType.name),
            scope = scope.name,
            targetRef = ReviewTargetRef(
                sectionId = sectionId,
                paragraphIndex = paragraphIndex.toLong(),
                startOffset = startOffset.toLong(),
                endOffset = endOffset.toLong()
            ),
            passageId = buildPassageId(sectionId, paragraphIndex, startOffset, endOffset),
            originalText = originalText,
            proposedText = proposedText,
            issueType = issueType.name,
            explanation = normalizeSingleSentenceArabic(explanation),
            severity = severity.name,
            status = SuggestionStatus.PENDING.name,
            researcherEditedText = null
        )
    }

    /**
     * Validates and filters AI-generated candidates against Part A strict boundaries.
     * Drops and flags any candidate touching Part B (methodology, scientific evidence,
     * terminology, structure, university guide compliance) with OUT_OF_SCOPE_FOR_8A.
     */
    fun sanitizeAiCandidates(
        project: ResearchProject,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        candidates: List<RawLanguageSuggestionCandidate>,
        sessionId: String = "sess_${UUID.randomUUID().toString().replace("-", "").take(12)}",
        requestedInstruction: String? = null
    ): LanguageReviewOutput {
        val outOfScopeNotices = mutableListOf<OutOfScopeNotice>()
        if (!requestedInstruction.isNullOrBlank()) {
            outOfScopeNotices += detectOutOfScopePartB("", requestedInstruction)
        }
        val sectionsById = sections.associateBy { it.id }
        val validSuggestions = mutableListOf<ReviewSuggestion>()

        for (candidate in candidates) {
            val partBNotice = isOutOfScopeCandidate(candidate)
            if (partBNotice != null) {
                outOfScopeNotices += partBNotice
                continue
            }

            val issueType = LanguageIssueType.entries.firstOrNull {
                it.name == candidate.issueTypeRaw.trim().uppercase()
            } ?: continue

            val orig = candidate.originalText.trim()
            val prop = candidate.proposedText.trim()
            if (orig.isEmpty() || prop.isEmpty() || orig == prop) continue

            val targetSection = sectionsById[candidate.sectionId]
                ?: sections.firstOrNull { it.content.contains(orig) }
                ?: continue

            val exactIdx = targetSection.content.indexOf(orig)
            if (exactIdx < 0) continue

            val absStart = exactIdx
            val absEnd = exactIdx + orig.length
            val paraIndex = splitParagraphs(targetSection.content)
                .firstOrNull { absStart >= it.startOffset && absStart <= it.endOffset }
                ?.paragraphIndex
                ?: candidate.paragraphIndex.coerceAtLeast(0)

            val severity = ReviewSeverity.entries.firstOrNull {
                it.name == candidate.severityRaw.trim().uppercase()
            } ?: ReviewSeverity.MODERATE

            val explanation = normalizeSingleSentenceArabic(
                candidate.explanation.ifBlank { "تحسين الصياغة وفق معيار ${issueType.labelAr}." }
            )

            validSuggestions += createSuggestion(
                userId = project.userId,
                projectId = project.id,
                sessionId = sessionId,
                scope = scope,
                sectionId = targetSection.id,
                paragraphIndex = paraIndex,
                startOffset = absStart,
                endOffset = absEnd,
                originalText = orig,
                proposedText = prop,
                issueType = issueType,
                explanation = explanation,
                severity = severity
            )
        }

        val targetRef = buildDefaultTargetRef(scope, sections, 0, 0)
        return LanguageReviewOutput(
            scope = scope,
            targetRef = targetRef,
            language = LANGUAGE_AR,
            suggestions = validSuggestions.distinctBy {
                "${it.targetRef.sectionId}:${it.targetRef.startOffset}:${it.targetRef.endOffset}:${it.issueType}"
            },
            outOfScopeNotices = outOfScopeNotices.distinctBy { "${it.categoryAr}:${it.excerpt}" },
            aiInvoked = true,
            verificationNotice = "مراجعة لغوية وأسلوبية استشارية (${scope.labelAr}) عبر النموذج الذكي — التعديلات تتطلب موافقة الباحث."
        )
    }

    /**
     * Non-destructive text patcher: replaces ONLY the exact span targeted by [suggestion]
     * with either [editedTextOverride] (for EDITED) or [suggestion.proposedText] (for ACCEPTED).
     * Never silently overwrites unrelated text.
     */
    fun applySuggestionToSectionContent(
        currentContent: String,
        suggestion: ReviewSuggestion,
        editedTextOverride: String? = null
    ): Result<String> {
        val replacement = (editedTextOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: suggestion.proposedText)
        if (replacement.isEmpty()) {
            return Result.failure(IllegalArgumentException("النص البديل لا يمكن أن يكون فارغاً."))
        }
        val orig = suggestion.originalText
        if (orig.isEmpty()) {
            return Result.failure(IllegalArgumentException("النص الأصلي للمقترح فارغ."))
        }

        val start = suggestion.targetRef.startOffset.toInt()
        val end = suggestion.targetRef.endOffset.toInt()
        if (start >= 0 && end <= currentContent.length && start < end) {
            if (currentContent.substring(start, end) == orig) {
                val updated = currentContent.substring(0, start) + replacement + currentContent.substring(end)
                return Result.success(updated)
            }
        }

        val firstIdx = currentContent.indexOf(orig)
        if (firstIdx < 0) {
            return Result.failure(IllegalStateException("لم يعد النص الأصلي موجوداً في المقطع بصورته الأصلية؛ تعذر التطبيق الآلي الآمن."))
        }
        val secondIdx = currentContent.indexOf(orig, startIndex = firstIdx + orig.length)
        if (secondIdx >= 0) {
            return Result.failure(IllegalStateException("تكرّر النص الأصلي في أكثر من موضع بعد تغيّر الإزاحات؛ يرجى مراجعته يدوياً."))
        }

        val updated = currentContent.substring(0, firstIdx) + replacement + currentContent.substring(firstIdx + orig.length)
        return Result.success(updated)
    }

    fun normalizeSingleSentenceArabic(raw: String): String {
        val cleaned = raw.trim().replace(Regex("""\s+"""), " ")
        if (cleaned.isEmpty()) return "تحسين لغوي وأسلوبي لصياغة المقطع."
        val firstSentence = cleaned.split(Regex("""(?<=[.!؟])\s+""")).firstOrNull()?.trim().orEmpty()
        val base = firstSentence.ifEmpty { cleaned }.take(280)
        return if (base.endsWith(".") || base.endsWith("؟") || base.endsWith("!")) base else "$base."
    }
}
