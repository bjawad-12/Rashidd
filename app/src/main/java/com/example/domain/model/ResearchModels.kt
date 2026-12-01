package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class DegreeLevel(val labelAr: String, val guidanceSummaryAr: String) {
    LICENSE("إجازة / ليسانس", "تركيز على بناء الإشكالية، سلامة التقسيم، والتمييز بين العرض والتحليل."),
    MASTER("ماجستير / ماستر", "تعميق المراجعة النظرية، ربط الدراسات السابقة، وتدقيق التوثيق والاستدلال."),
    DOCTORATE("أطروحة دكتوراه", "أصالة علمية عالية، إضافة معرفية متماسكة، ومناقشة معمقة للمدارس والاتجاهات."),
    INDEPENDENT("بحث أكاديمي مستقل", "تحكيم منهجي مرن وفق الغرض البحثي والمصادر الأولية المعتمدة.")
}

enum class DisciplineCategory(val labelAr: String, val focusSummaryAr: String) {
    LAW(
        "القانون",
        "التمييز بين النص التشريعي النافذ والملغى والمحين، والأحكام القضائية، والفقه القانوني، مع مراعاة خصوصية القانون التونسي عند اختياره."
    ),
    ISLAMIC_STUDIES(
        "الشريعة والعلوم الإسلامية",
        "تحرير محل النزاع، نسبة الأقوال إلى أصحابها ومذاهبها بدقة، التفريق بين المتن والشرح والتحقيق، وتجنب خلط المذاهب."
    ),
    COMPARATIVE(
        "الدراسات المقارنة",
        "معالجة كل نظام قانوني أو مذهب فقهي في إطاره ومصادره أولاً ثم استخلاص أوجه الاتفاق والاختلاف دون إسقاط اصطلاحي."
    )
}

enum class TitleStatus(val labelAr: String) {
    TEMPORARY("عنوان مؤقت"),
    FINAL("عنوان نهائي")
}

enum class ResearchLanguage(val labelAr: String) {
    ARABIC("العربية"),
    ARABIC_FRENCH("العربية مع نصوص فرنسية"),
    ARABIC_ENGLISH("العربية مع نصوص إنجليزية"),
    MULTILINGUAL("متعددة اللغات")
}

enum class ProjectStatus(val labelAr: String) {
    PLANNING("مرحلة التخطيط والإشكالية"),
    WRITING("مرحلة التحرير"),
    REVIEWING("مرحلة المراجعة والتدقيق"),
    COMPLETED("جاهز للإخراج")
}

enum class OutlineLevel(val labelAr: String) {
    PART("باب"),
    CHAPTER("فصل"),
    SECTION("مبحث"),
    SUBSECTION("مطلب"),
    BRANCH("فرع")
}

enum class OutlineNodeStatus(val labelAr: String) {
    PLANNED("مخطط"),
    IN_PROGRESS("قيد التحرير"),
    DRAFTED("مسودة مكتملة"),
    REVIEWED("تمت مراجعته")
}

enum class RevisionActionType(val labelAr: String) {
    MANUAL("تعديل يدوي"),
    AI_ACCEPTED("اعتماد مقترح ذكي"),
    AI_MODIFIED("تعديل بمقترح ذكي"),
    RESTORE("استعادة نسخة سابقة")
}

enum class SourceType(val labelAr: String) {
    BOOK("كتاب"),
    ARTICLE("مقال علمي"),
    THESIS("رسالة / أطروحة"),
    LEGISLATION("نص تشريعي"),
    COURT_RULING("حكم / قرار قضائي"),
    HERITAGE_BOOK("مصدر تراثي / فقهي"),
    WEB_SOURCE("مصدر إلكتروني"),
    OTHER("مصدر آخر")
}

enum class SupervisorNoteType(val labelAr: String) {
    DELETE("حذف"),
    ADD("إضافة"),
    REPHRASE("إعادة صياغة"),
    EXPAND("توسيع"),
    CONDENSE("اختصار"),
    ADD_SOURCE("إضافة مصدر"),
    OUTLINE_EDIT("تعديل الخطة"),
    METHODOLOGY_FIX("تصحيح منهجي"),
    RESULT_REVIEW("مراجعة نتيجة")
}

enum class SupervisorNoteStatus(val labelAr: String) {
    NEW("جديدة"),
    IN_PROGRESS("قيد المعالجة"),
    IMPLEMENTED("نُفذت"),
    PARTIAL("نُفذت جزئياً"),
    NOT_IMPLEMENTED("لم تُنفذ"),
    NEEDS_CLARIFICATION("تحتاج استفساراً من المشرف")
}

enum class GuideRuleCategory(val labelAr: String) {
    STRUCTURE("البنية والتقسيم"),
    FORMATTING("الخطوط والهوامش والتنسيق"),
    CITATIONS("نظام الحواشي والإحالات"),
    BIBLIOGRAPHY("قائمة المراجع والفهارس"),
    PAGES("عدد الصفحات والحجم"),
    OTHER("شروط إيداع ومناقشة")
}

enum class ClarityLevel(val labelAr: String) {
    CLEAR("واضحة ومحددة"),
    AMBIGUOUS("تحتاج توضيحاً"),
    CONFLICTING("متعارضة بين الأدلة")
}

enum class AiAssistanceMode(val labelAr: String) {
    RESEARCHER_ASSIST("مساعدة الباحث"),
    EDITORIAL_ASSIST("مساعدة تحريرية"),
    ANALYTICAL_ASSIST("مساعدة تحليلية")
}

enum class AiDecision(val labelAr: String) {
    PENDING("بانتظار قرار الباحث"),
    ACCEPTED("معتمد"),
    MODIFIED("معتمد مع تعديل"),
    EDITED_ACCEPTED("معتمد مع تعديل الباحث"),
    REJECTED("مرفوض")
}

enum class AiInterventionType(val labelAr: String) {
    LANGUAGE_REVIEW("مراجعة لغوية"),
    STYLE_REVIEW("مراجعة أسلوبية"),
    METHODOLOGY_REVIEW("مراجعة منهجية"),
    SCIENCE_REVIEW("مراجعة علمية"),
    TERMINOLOGY_REVIEW("مراجعة اصطلاحية"),
    STRUCTURE_REVIEW("مراجعة هيكلية"),
    GUIDE_COMPLIANCE("مطابقة دليل الجامعة"),
    LEGAL_ANALYSIS("تحليل قانوني"),
    ISLAMIC_ANALYSIS("تحليل شرعي فقهي"),
    COMPARATIVE_ANALYSIS("تحليل مقارن"),
    PREVIOUS_STUDIES_ANALYSIS("تحليل الدراسات السابقة"),
    RESEARCH_QUESTION_REVIEW("مراجعة الإشكالية والبحث")
}

inline fun <reified T : Enum<T>> safeEnumValueOf(raw: String?, fallback: T): T {
    if (raw.isNullOrBlank()) return fallback
    return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
}

@Keep
@IgnoreExtraProperties
data class ResearcherProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val university: String? = null,
    val college: String? = null,
    val department: String? = null,
    val degreeLevel: String = DegreeLevel.MASTER.name,
    val discipline: String = DisciplineCategory.LAW.name,
    val fineSpecialty: String? = null,
    val researchLanguage: String = ResearchLanguage.ARABIC.name,
    val approvedGuideName: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun degreeEnum(): DegreeLevel = safeEnumValueOf(degreeLevel, DegreeLevel.MASTER)
    fun disciplineEnum(): DisciplineCategory = safeEnumValueOf(discipline, DisciplineCategory.LAW)
    fun languageEnum(): ResearchLanguage = safeEnumValueOf(researchLanguage, ResearchLanguage.ARABIC)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "displayName" to displayName.trim().take(80),
        "university" to university?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
        "college" to college?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
        "department" to department?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
        "degreeLevel" to degreeEnum().name,
        "discipline" to disciplineEnum().name,
        "fineSpecialty" to fineSpecialty?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
        "researchLanguage" to languageEnum().name,
        "approvedGuideName" to approvedGuideName?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class ResearchProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val titleStatus: String = TitleStatus.TEMPORARY.name,
    val degreeLevel: String = DegreeLevel.MASTER.name,
    val discipline: String = DisciplineCategory.LAW.name,
    val subDiscipline: String? = null,
    val legalSystemOrMadhhab: String? = null,
    val university: String? = null,
    val college: String? = null,
    val department: String? = null,
    val researchTopic: String = "",
    val initialProblematic: String = "",
    val temporalScope: String? = null,
    val spatialScope: String? = null,
    val primaryMethodology: String = "",
    val secondaryMethodologies: List<String> = emptyList(),
    val methodologyNotes: String? = null,
    val language: String = ResearchLanguage.ARABIC.name,
    val initialPrimarySources: String? = null,
    val status: String = ProjectStatus.PLANNING.name,
    val lastOpenedSectionTitle: String? = null,
    val similarityThreshold: Double = 0.65,
    val commonPhrases: List<String> = emptyList(),
    val excludedSources: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun titleStatusEnum(): TitleStatus = safeEnumValueOf(titleStatus, TitleStatus.TEMPORARY)
    fun degreeEnum(): DegreeLevel = safeEnumValueOf(degreeLevel, DegreeLevel.MASTER)
    fun disciplineEnum(): DisciplineCategory = safeEnumValueOf(discipline, DisciplineCategory.LAW)
    fun languageEnum(): ResearchLanguage = safeEnumValueOf(language, ResearchLanguage.ARABIC)
    fun statusEnum(): ProjectStatus = safeEnumValueOf(status, ProjectStatus.PLANNING)
    fun resolvedSimilarityThreshold(): Double = similarityThreshold.coerceIn(0.1, 0.99)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.trim().take(240),
        "titleStatus" to titleStatusEnum().name,
        "degreeLevel" to degreeEnum().name,
        "discipline" to disciplineEnum().name,
        "subDiscipline" to subDiscipline?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
        "legalSystemOrMadhhab" to legalSystemOrMadhhab?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
        "university" to university?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
        "college" to college?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
        "department" to department?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
        "researchTopic" to researchTopic.trim().take(2000),
        "initialProblematic" to initialProblematic.trim().take(4000),
        "temporalScope" to temporalScope?.trim()?.takeIf { it.isNotEmpty() }?.take(240),
        "spatialScope" to spatialScope?.trim()?.takeIf { it.isNotEmpty() }?.take(240),
        "primaryMethodology" to primaryMethodology.trim().take(120),
        "secondaryMethodologies" to secondaryMethodologies.map { it.trim().take(120) }.filter { it.isNotEmpty() }.take(6),
        "methodologyNotes" to methodologyNotes?.trim()?.takeIf { it.isNotEmpty() }?.take(3000),
        "language" to languageEnum().name,
        "initialPrimarySources" to initialPrimarySources?.trim()?.takeIf { it.isNotEmpty() }?.take(3000),
        "status" to statusEnum().name,
        "lastOpenedSectionTitle" to lastOpenedSectionTitle?.trim()?.takeIf { it.isNotEmpty() }?.take(240),
        "similarityThreshold" to similarityThreshold.coerceIn(0.1, 0.99),
        "commonPhrases" to commonPhrases.map { it.trim().take(300) }.filter { it.isNotEmpty() }.distinct().take(100),
        "excludedSources" to excludedSources.map { it.trim().take(128) }.filter { it.isNotEmpty() }.distinct().take(200),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class OutlineNode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val parentId: String? = null,
    val level: String = OutlineLevel.CHAPTER.name,
    val title: String = "",
    val orderIndex: Long = 0L,
    val notes: String? = null,
    val status: String = OutlineNodeStatus.PLANNED.name,
    val linkedSectionId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun levelEnum(): OutlineLevel = safeEnumValueOf(level, OutlineLevel.CHAPTER)
    fun statusEnum(): OutlineNodeStatus = safeEnumValueOf(status, OutlineNodeStatus.PLANNED)
}

@Keep
@IgnoreExtraProperties
data class DocumentSection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val outlineNodeId: String? = null,
    val title: String = "",
    val content: String = "",
    val wordCount: Long = 0L,
    val lastChangeReason: String? = null,
    val footnoteAnchors: List<SectionFootnoteAnchor> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RevisionEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sectionId: String = "",
    val sectionTitle: String = "",
    val previousContent: String = "",
    val newContent: String = "",
    val actionType: String = RevisionActionType.MANUAL.name,
    val changeReason: String = "",
    val createdAt: Timestamp? = null
) {
    fun actionTypeEnum(): RevisionActionType = safeEnumValueOf(actionType, RevisionActionType.MANUAL)
}

@Keep
@IgnoreExtraProperties
data class ResearchSource(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sourceType: String = SourceType.BOOK.name,
    val title: String = "",
    val author: String = "",
    val publisher: String? = null,
    val edition: String? = null,
    val year: String? = null,
    val volumeOrPart: String? = null,
    val pageRange: String? = null,
    val legalStatus: String? = null,
    val madhhabOrJurisdiction: String? = null,
    val readingSummary: String? = null,
    val literalQuote: String? = null,
    val researcherComment: String? = null,
    val urlOrIdentifier: String? = null,
    val verifiedByResearcher: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun sourceTypeEnum(): SourceType = safeEnumValueOf(sourceType, SourceType.BOOK)
}

@Keep
@IgnoreExtraProperties
data class SupervisorNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val targetSectionTitle: String = "",
    val noteText: String = "",
    val noteType: String = SupervisorNoteType.METHODOLOGY_FIX.name,
    val status: String = SupervisorNoteStatus.NEW.name,
    val resolutionReason: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun noteTypeEnum(): SupervisorNoteType = safeEnumValueOf(noteType, SupervisorNoteType.METHODOLOGY_FIX)
    fun statusEnum(): SupervisorNoteStatus = safeEnumValueOf(status, SupervisorNoteStatus.NEW)
}

@Keep
@IgnoreExtraProperties
data class UniversityGuideRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val guideName: String = "",
    val issuingBody: String = "",
    val pageNumber: String = "",
    val ruleCategory: String = GuideRuleCategory.FORMATTING.name,
    val ruleText: String = "",
    val sourceExcerpt: String? = null,
    val clarityLevel: String = ClarityLevel.CLEAR.name,
    val confirmedByResearcher: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): GuideRuleCategory = safeEnumValueOf(ruleCategory, GuideRuleCategory.FORMATTING)
    fun clarityEnum(): ClarityLevel = safeEnumValueOf(clarityLevel, ClarityLevel.CLEAR)
}

@Keep
@IgnoreExtraProperties
data class AiInterventionLog(
    @DocumentId val id: String = "",
    val interventionId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sectionId: String? = null,
    val targetSectionId: String? = null,
    val assistanceMode: String = AiAssistanceMode.RESEARCHER_ASSIST.name,
    val interventionType: String = AiInterventionType.RESEARCH_QUESTION_REVIEW.name,
    val taskLabel: String = "",
    val researcherInstruction: String = "",
    val originalText: String = "",
    val suggestedText: String = "",
    val aiSuggestion: String = "",
    val researcherEdit: String? = null,
    val acceptedText: String? = null,
    val rationale: String? = null,
    val decision: String = AiDecision.PENDING.name,
    val modelName: String = "",
    val logged: Boolean = true,
    val timestamp: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun modeEnum(): AiAssistanceMode = safeEnumValueOf(assistanceMode, AiAssistanceMode.RESEARCHER_ASSIST)
    fun decisionEnum(): AiDecision = safeEnumValueOf(decision, AiDecision.PENDING)
    fun interventionTypeEnum(): AiInterventionType =
        safeEnumValueOf(interventionType, AiInterventionType.RESEARCH_QUESTION_REVIEW)

    fun resolvedInterventionId(): String = interventionId.ifBlank { id }
    fun resolvedTargetSectionId(): String? = targetSectionId?.takeIf { it.isNotBlank() } ?: sectionId?.takeIf { it.isNotBlank() }
    fun resolvedAiSuggestion(): String = aiSuggestion.ifBlank { suggestedText }
    fun resolvedInstruction(): String = researcherInstruction.ifBlank { taskLabel }
    fun resolvedTimestamp(): Timestamp? = timestamp ?: createdAt ?: updatedAt
}
