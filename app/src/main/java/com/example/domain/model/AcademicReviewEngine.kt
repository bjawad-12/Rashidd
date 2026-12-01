package com.example.domain.model

import java.util.UUID
import kotlin.math.ceil

/**
 * Academic Review Engine — Part B (Prompt 8b: الباب الخامس، الباب الثامن §3-5، الباب العشرون §4-5).
 *
 * Covers the five substantive/compliance academic review dimensions using the unified
 * [ReviewSuggestion] / [ReviewSession] / [LanguageReviewOutput] models from Prompt 8a:
 * 1. METHODOLOGY (المراجعة المنهجية)
 * 2. SCIENCE (المراجعة العلمية والتوثيقية)
 * 3. TERMINOLOGY (المراجعة الاصطلاحية)
 * 4. STRUCTURE (المراجعة الهيكلية)
 * 5. GUIDE_COMPLIANCE (مطابقة دليل الجامعة)
 *
 * Strict invariants:
 * - Never auto-applies suggestions (all emitted suggestions start PENDING).
 * - Never mutates manuscript, outline, or guide rules during review.
 * - Never declares a source misattributed or unsupported against a source without pointing to a passage
 *   (emits UNVERIFIED_AGAINST_SOURCE when passage is unavailable).
 * - Never marks a term wrong without citing MethodologyProfile.centralTerms or an authoritative source.
 * - Never marks an unapproved/low-confidence/unclear guide rule as a violation (emits GUIDE_RULE_UNVERIFIED).
 */
object AcademicReviewEngine {

    private val AR_TOKEN_REGEX = Regex("""[\p{InArabic}]{2,}""")
    private val NON_ALNUM_REGEX = Regex("""[^a-zA-Z0-9_\-]""")
    private val NUMBER_REGEX = Regex("""\d+""")

    private val STOPWORDS = setOf(
        "في", "من", "على", "إلى", "عن", "أن", "إن", "كان", "كانت", "التي", "الذي",
        "الذين", "هذا", "هذه", "ذلك", "تلك", "كما", "حيث", "بين", "خلال", "عند",
        "بعد", "قبل", "مع", "قد", "لقد", "أما", "أو", "ثم", "بل", "لكن", "حتى",
        "لأن", "إذا", "ما", "لا", "لم", "لن", "هو", "هي", "هم", "أكثر", "أقل",
        "حول", "بشأن", "وفق", "دون", "ضد", "لدى", "نحو", "بما", "فيما", "عليه"
    )

    // =========================================================================
    // 1. METHODOLOGICAL REVIEW (الباب 8 §5، الباب 20 §4)
    // =========================================================================

    fun reviewMethodology(
        project: ResearchProject,
        profile: MethodologyProfile = project.toMethodologyProfile(),
        sections: List<DocumentSection>,
        targetSectionId: String? = null,
        scope: ReviewScope = ReviewScope.SECTION,
        sessionId: String = newSessionId()
    ): LanguageReviewOutput {
        val activeSections = resolveTargetSections(sections, scope, targetSectionId)
        val out = mutableListOf<ReviewSuggestion>()

        val primaryRaw = profile.primaryMethodology.trim().ifBlank { project.primaryMethodology.trim() }
        val primaryNorm = ArabicTextNormalizer.normalize(primaryRaw)
        val secondaryList = profile.secondaryMethodologies.ifEmpty { project.secondaryMethodologies }

        for (sec in activeSections) {
            if (sec.content.isBlank()) continue
            val paras = LanguageStyleReviewEngine.splitParagraphs(sec.content)
            val fullNorm = ArabicTextNormalizer.normalize(sec.content)

            // Contradiction check: explicit rejection or normative prescription contradicting descriptive/historical scope
            val contradictionMatch = findMethodContradiction(sec.content, primaryNorm, profile.legalSystemOrMadhhab)
            if (contradictionMatch != null) {
                val (paraIdx, startOff, endOff, slice, msg) = contradictionMatch
                out += buildSuggestion(
                    project = project,
                    sessionId = sessionId,
                    dimension = ReviewDimension.METHODOLOGY,
                    scope = scope,
                    section = sec,
                    paragraphIndex = paraIdx,
                    startOffset = startOff,
                    endOffset = endOff,
                    originalText = slice,
                    proposedText = "مراجعة الصياغة بما يتسق مع المنهج المعلن ($primaryRaw) وإبراز خطواته التطبيقية.",
                    issueType = AcademicIssueType.METHOD_CONTRADICTION,
                    explanation = msg,
                    severity = ReviewSeverity.MAJOR
                )
            }

            // Primary method visibility check
            val isComparative = primaryNorm.contains("مقارن") ||
                profile.disciplineEnum() == DisciplineCategory.COMPARATIVE
            val isAnalytical = primaryNorm.contains("تحليل")
            val isHistorical = primaryNorm.contains("تاريخ")
            val isDescriptive = primaryNorm.contains("وصف")
            val isInductive = primaryNorm.contains("استقرا")

            if (isComparative) {
                val comparisonCues = listOf(
                    "مقارنة", "مقارناً", "مقابل", "بخلاف", "على خلاف", "أوجه الاتفاق",
                    "أوجه الاختلاف", "في حين", "بينما", "يختلف عن", "يتفق مع", "النظامين", "المذهبين"
                ).map { ArabicTextNormalizer.normalize(it) }
                val hasComparisonCue = comparisonCues.any { fullNorm.contains(it) }
                if (!hasComparisonCue) {
                    val anchorPara = paras.firstOrNull()
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.METHODOLOGY,
                        scope = scope,
                        section = sec,
                        paragraphIndex = anchorPara?.paragraphIndex ?: 0,
                        startOffset = anchorPara?.startOffset ?: 0,
                        endOffset = (anchorPara?.endOffset ?: sec.content.length).coerceAtMost(sec.content.length),
                        originalText = anchorPara?.text?.take(220) ?: sec.title,
                        proposedText = "إدراج فقرة مقارنة صريحة تبرز أوجه الاتفاق والاختلاف بين القطبين محل الدراسة وفق المنهج المقارن.",
                        issueType = AcademicIssueType.METHOD_MISSING,
                        explanation = "أُعلن في الهوية المنهجية اعتماد «$primaryRaw»، غير أن هذا المبحث يخلو من أي مؤشرات مقارنة صريحة بين الأنظمة أو المذاهب.",
                        severity = ReviewSeverity.MAJOR
                    )
                } else {
                    val mentionsLaw = fullNorm.contains("قانون") || fullNorm.contains("تشريع") || fullNorm.contains("فصل")
                    val mentionsFiqh = fullNorm.contains("فقه") || fullNorm.contains("مذهب") || fullNorm.contains("شرع")
                    if (profile.disciplineEnum() == DisciplineCategory.COMPARATIVE && (mentionsLaw xor mentionsFiqh)) {
                        val anchorPara = paras.firstOrNull()
                        val missingPole = if (mentionsLaw) "الجانب الفقهي/الشرعي" else "الجانب القانوني"
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.METHODOLOGY,
                            scope = scope,
                            section = sec,
                            paragraphIndex = anchorPara?.paragraphIndex ?: 0,
                            startOffset = anchorPara?.startOffset ?: 0,
                            endOffset = (anchorPara?.endOffset ?: sec.content.length).coerceAtMost(sec.content.length),
                            originalText = anchorPara?.text?.take(220) ?: sec.title,
                            proposedText = "استكمال معالجة $missingPole داخل المبحث لتحقيق التوازن في المنهج المقارن.",
                            issueType = AcademicIssueType.METHOD_UNDERUSED,
                            explanation = "تغطي المعالجة المقارنة قطباً واحداً فقط في هذا المبحث مع غياب توظيف $missingPole رغم الطابع المقارن للبحث.",
                            severity = ReviewSeverity.MODERATE
                        )
                    }
                }
            } else if (isAnalytical) {
                val analysisCues = listOf(
                    "يستخلص", "يستنتج", "تعليل", "تحليل", "تكييف", "نقد", "يترتب على",
                    "الأساس", "الدلالة", "تفسير", "مؤدى", "يلاحظ أن"
                ).map { ArabicTextNormalizer.normalize(it) }
                val cueCount = analysisCues.count { fullNorm.contains(it) }
                if (cueCount == 0 && paras.isNotEmpty()) {
                    val anchorPara = paras.first()
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.METHODOLOGY,
                        scope = scope,
                        section = sec,
                        paragraphIndex = anchorPara.paragraphIndex,
                        startOffset = anchorPara.startOffset,
                        endOffset = anchorPara.endOffset,
                        originalText = anchorPara.text.take(220),
                        proposedText = "إبراز التفكيك والتحليل والتعليل العلمي للنصوص بدلاً من الاقتصار على السرد الوصفي.",
                        issueType = AcademicIssueType.METHOD_MISSING,
                        explanation = "يغلب الطابع السردي على هذا المبحث دون ظهور خطوات المنهج التحليلي المعلن ($primaryRaw).",
                        severity = ReviewSeverity.MAJOR
                    )
                }
            } else if (isHistorical || isDescriptive || isInductive) {
                val cues = when {
                    isHistorical -> listOf("تطور", "تاريخ", "مرحلة", "قرن", "نشأة", "سنة")
                    isInductive -> listOf("استقراء", "تتبع", "حالات", "نصوص", "استنباط", "قاعدة عامة")
                    else -> listOf("يتميز", "خصائص", "يتكون", "وصف", "توصيف", "ملامح")
                }.map { ArabicTextNormalizer.normalize(it) }
                if (cues.none { fullNorm.contains(it) } && paras.isNotEmpty()) {
                    val anchorPara = paras.first()
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.METHODOLOGY,
                        scope = scope,
                        section = sec,
                        paragraphIndex = anchorPara.paragraphIndex,
                        startOffset = anchorPara.startOffset,
                        endOffset = anchorPara.endOffset,
                        originalText = anchorPara.text.take(220),
                        proposedText = "تفعيل أدوات «$primaryRaw» صراحةً في معالجة مادة هذا المبحث.",
                        issueType = AcademicIssueType.METHOD_MISSING,
                        explanation = "لا تظهر تطبيقات المنهج المعلن ($primaryRaw) بوضوح في متن هذا المبحث.",
                        severity = ReviewSeverity.MODERATE
                    )
                }
            }

            // Secondary methodologies check (underused vs overapplied)
            for (secMethod in secondaryList) {
                val cleanSecM = secMethod.trim()
                if (cleanSecM.isEmpty()) continue
                val normSecM = ArabicTextNormalizer.normalize(cleanSecM)
                val keywords = when {
                    normSecM.contains("تاريخ") -> listOf("تاريخ", "نشأة", "تطور", "قرن", "قديماً", "تشريع سابق", "سنة")
                    normSecM.contains("استقرا") -> listOf("استقراء", "تتبع", "أغلب", "سائر", "نماذج")
                    normSecM.contains("وصف") -> listOf("وصف", "تصنيف", "تحديد", "عناصر")
                    normSecM.contains("مقارن") -> listOf("مقارنة", "مقابل", "أوجه الاختلاف", "على خلاف")
                    else -> extractSignificantTokens(cleanSecM).take(3)
                }.map { ArabicTextNormalizer.normalize(it) }

                val hitCount = keywords.sumOf { kw -> countOccurrences(fullNorm, kw) }
                val anchorPara = paras.firstOrNull()
                if (hitCount == 0 && paras.size >= 2 && anchorPara != null) {
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.METHODOLOGY,
                        scope = scope,
                        section = sec,
                        paragraphIndex = anchorPara.paragraphIndex,
                        startOffset = anchorPara.startOffset,
                        endOffset = anchorPara.endOffset,
                        originalText = anchorPara.text.take(200),
                        proposedText = "توظيف المنهج الثانوي المعلن ($cleanSecM) عند الحاجة التمهيدية أو التوثيقية.",
                        issueType = AcademicIssueType.METHOD_UNDERUSED,
                        explanation = "أُدرج «$cleanSecM» ضمن المناهج المساندة دون ظهور أثر تطبيقي له في هذا المبحث.",
                        severity = ReviewSeverity.MINOR
                    )
                } else if (hitCount >= 5 && !isHistorical && normSecM.contains("تاريخ") && paras.isNotEmpty()) {
                    val histPara = paras.maxByOrNull { p ->
                        keywords.sumOf { kw -> countOccurrences(ArabicTextNormalizer.normalize(p.text), kw) }
                    } ?: paras.first()
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.METHODOLOGY,
                        scope = scope,
                        section = sec,
                        paragraphIndex = histPara.paragraphIndex,
                        startOffset = histPara.startOffset,
                        endOffset = histPara.endOffset,
                        originalText = histPara.text.take(220),
                        proposedText = "إيجاز السرد التاريخي والتركيز على المنهج الرئيسي ($primaryRaw).",
                        issueType = AcademicIssueType.METHOD_OVERAPPLIED,
                        explanation = "يستغرق السرد التاريخي مساحة مفرطة تطغى على المنهج الرئيسي ($primaryRaw) رغم كون التاريخي منهجاً مسانداً فقط.",
                        severity = ReviewSeverity.MODERATE
                    )
                }
            }
        }

        val targetRef = buildDefaultTargetRef(scope, activeSections)
        return LanguageReviewOutput(
            scope = scope,
            targetRef = targetRef,
            language = LanguageStyleReviewEngine.LANGUAGE_AR,
            suggestions = out.distinctBy { "${it.targetRef.sectionId}:${it.issueType}:${it.targetRef.paragraphIndex}" },
            aiInvoked = false,
            verificationNotice = "مراجعة منهجية استشارية (${scope.labelAr}) استناداً إلى ملف الهوية المنهجية — جميع المقترحات بانتظار قرار الباحث.",
            dimension = ReviewDimension.METHODOLOGY
        )
    }

    private data class MethodContradictionHit(
        val paraIndex: Int,
        val startOffset: Int,
        val endOffset: Int,
        val slice: String,
        val explanation: String
    )

    private fun findMethodContradiction(
        content: String,
        primaryNorm: String,
        legalSystemOrMadhhab: String?
    ): MethodContradictionHit? {
        val paras = LanguageStyleReviewEngine.splitParagraphs(content)
        val explicitContradictions = listOf(
            Regex("""(نرفض|لا\s+حاجة\s+إلى|نستبعد)\s+(المنهج\s+)?(المقارن|التحليلي|الاستقرائي|التاريخي)"""),
            Regex("""لا\s+يصح\s+الاعتماد\s+على\s+المقارنة""")
        )
        for (p in paras) {
            for (rx in explicitContradictions) {
                val m = rx.find(p.text)
                if (m != null) {
                    return MethodContradictionHit(
                        paraIndex = p.paragraphIndex,
                        startOffset = p.startOffset + m.range.first,
                        endOffset = p.startOffset + m.range.last + 1,
                        slice = m.value,
                        explanation = "يتضمن النص استبعاداً صريحاً لأداة منهجية تتعارض مع المنهج المعلن في المشروع."
                    )
                }
            }
            val pNorm = ArabicTextNormalizer.normalize(p.text)
            if ((primaryNorm.contains("وصفي فقط") || primaryNorm.contains("تاريخي بحت")) &&
                (pNorm.contains("يجب تعديل") || pNorm.contains("يلزم المشرع ان"))
            ) {
                return MethodContradictionHit(
                    paraIndex = p.paragraphIndex,
                    startOffset = p.startOffset,
                    endOffset = p.endOffset,
                    slice = p.text.take(200),
                    explanation = "تتضمن الفقرة حكماً تقويمياً وتشريعياً معيارياً يتعارض مع المنهج المعلن ذي الطابع الوصفي/التاريخي الصرف."
                )
            }
            if (primaryNorm.contains(ArabicTextNormalizer.normalize("مقارن")) &&
                (pNorm.contains(ArabicTextNormalizer.normalize("لا عبرة بأي نظام آخر")) ||
                    pNorm.contains(ArabicTextNormalizer.normalize("يقتصر الحق على مذهب واحد")))
            ) {
                return MethodContradictionHit(
                    paraIndex = p.paragraphIndex,
                    startOffset = p.startOffset,
                    endOffset = p.endOffset,
                    slice = p.text.take(200),
                    explanation = "يتعارض هذا الإطلاق الأحادي مع متطلبات المنهج المقارن المعلن في الهوية المنهجية (${legalSystemOrMadhhab ?: "الدراسة المقارنة"})."
                )
            }
        }
        return null
    }

    // =========================================================================
    // 2. SCIENTIFIC REVIEW (الباب 20 §5)
    // =========================================================================

    fun reviewScience(
        project: ResearchProject,
        sections: List<DocumentSection>,
        targetSectionId: String? = null,
        footnotes: List<FootnoteRecord> = emptyList(),
        passages: List<SourcePassage> = emptyList(),
        sources: List<SourceRecord> = emptyList(),
        allSections: List<DocumentSection> = sections,
        scope: ReviewScope = ReviewScope.SECTION,
        sessionId: String = newSessionId()
    ): LanguageReviewOutput {
        val activeSections = resolveTargetSections(sections, scope, targetSectionId)
        val out = mutableListOf<ReviewSuggestion>()
        val footnotesById = footnotes.associateBy { it.resolvedFootnoteId() }
        val passagesBySourceId = passages.groupBy { it.sourceId }
        val sourcesById = sources.associateBy { it.resolvedSourceId() }

        for (sec in activeSections) {
            if (sec.content.isBlank()) continue
            val paras = LanguageStyleReviewEngine.splitParagraphs(sec.content)
            val sectionFootnotes = footnotes.filter { it.sectionId == sec.id }

            for (para in paras) {
                val markerMatches = FootnoteAnchorEngine.MARKER_REGEX.findAll(para.text).toList()
                val anchoredInPara = sectionFootnotes.filter {
                    it.anchorPosition.paragraphIndex.toInt() == para.paragraphIndex
                }
                val paraFootnoteIds = (markerMatches.map { it.groupValues[1] } +
                    anchoredInPara.map { it.resolvedFootnoteId() }).distinct()

                // A. Check each cited footnote against source passages
                for (fnId in paraFootnoteIds) {
                    val fn = footnotesById[fnId]
                    if (fn == null) {
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.SCIENCE,
                            scope = scope,
                            section = sec,
                            paragraphIndex = para.paragraphIndex,
                            startOffset = para.startOffset,
                            endOffset = para.endOffset,
                            originalText = para.text.take(220),
                            proposedText = "ربط الإحالة ($fnId) بسجل هامش ومصدر مفهرس للتحقق من صحة العزو.",
                            issueType = AcademicIssueType.UNVERIFIED_AGAINST_SOURCE,
                            explanation = "الإحالة ($fnId) غير مرتبطة بسجل هامش أو مقطع مصدري متاح محلياً؛ لذا لا يمكن التحقق من صحة العزو دون نص المصدر.",
                            severity = ReviewSeverity.MODERATE,
                            linkedFootnoteId = fnId
                        )
                        continue
                    }

                    val srcId = fn.sourceId?.trim().orEmpty()
                    val candidatePassages = if (srcId.isNotEmpty()) {
                        val allForSrc = passagesBySourceId[srcId].orEmpty()
                        val pageFiltered = fn.citedPage?.let { pNum ->
                            allForSrc.filter { it.pageNumber == pNum }.ifEmpty { allForSrc }
                        } ?: allForSrc
                        pageFiltered
                    } else {
                        emptyList()
                    }

                    // STRICT RULE: Never declare a source misattributed without pointing to a source passage
                    if (fn.isManualUnverified || candidatePassages.isEmpty()) {
                        val srcTitle = sourcesById[srcId]?.title ?: fn.manualSourceEntry ?: fn.footnoteText.take(60)
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.SCIENCE,
                            scope = scope,
                            section = sec,
                            paragraphIndex = para.paragraphIndex,
                            startOffset = para.startOffset,
                            endOffset = para.endOffset,
                            originalText = para.text.take(220),
                            proposedText = "رفع المصدر أو فهرسة مقاطعه للتحقق المباشر من مطابقة النص المُحال إليه.",
                            issueType = AcademicIssueType.UNVERIFIED_AGAINST_SOURCE,
                            explanation = "تعذر التحقق من العزو في الهامش «$srcTitle» لأن نص المقطع المصدري غير متاح أو غير مفهرس بعد (حالة غير متحقق منها).",
                            severity = ReviewSeverity.MINOR,
                            linkedFootnoteId = fnId
                        )
                    } else {
                        val claimClean = para.text.replace(FootnoteAnchorEngine.MARKER_REGEX, " ").trim()
                        val mismatch = evaluatePassageMismatch(claimClean, candidatePassages)
                        if (mismatch != null) {
                            val (matchedPassage, reasonAr) = mismatch
                            val srcTitle = matchedPassage.documentTitle.ifBlank {
                                sourcesById[srcId]?.title ?: "المصدر"
                            }
                            out += buildSuggestion(
                                project = project,
                                sessionId = sessionId,
                                dimension = ReviewDimension.SCIENCE,
                                scope = scope,
                                section = sec,
                                paragraphIndex = para.paragraphIndex,
                                startOffset = para.startOffset,
                                endOffset = para.endOffset,
                                originalText = para.text.take(240),
                                proposedText = "مراجعة العزو أو تعديل الصياغة لتطابق نص «$srcTitle» (ص ${matchedPassage.pageNumber}).",
                                issueType = AcademicIssueType.POSSIBLE_MISATTRIBUTION,
                                explanation = "$reasonAr — النص المرجعي في «$srcTitle» (ص ${matchedPassage.pageNumber}): «${matchedPassage.text.take(150)}».",
                                severity = ReviewSeverity.MAJOR,
                                linkedFootnoteId = fnId,
                                linkedPassageId = matchedPassage.resolvedPassageId()
                            )
                        }
                    }
                }

                // B. UNSUPPORTED_CLAIM: factual/doctrinal/legal assertion without any footnote
                if (paraFootnoteIds.isEmpty() && looksLikeSubstantiveClaim(para.text)) {
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.SCIENCE,
                        scope = scope,
                        section = sec,
                        paragraphIndex = para.paragraphIndex,
                        startOffset = para.startOffset,
                        endOffset = para.endOffset,
                        originalText = para.text.take(240),
                        proposedText = "إضافة هامش موثق [[fn:...]] يربط هذا الادعاء بالمصدر المعتمد أو تقييد الصياغة بكونها رأياً تحليلياً للباحث.",
                        issueType = AcademicIssueType.UNSUPPORTED_CLAIM,
                        explanation = "تتضمن الفقرة تقريراً علمياً أو حكماً تشريعياً/فقهياً دون إحالة هامشية أو سند مصدري مرتبط بها.",
                        severity = ReviewSeverity.MAJOR
                    )
                }

                // C. OVERGENERALIZATION check
                val overgenRegex = Regex("""(دائماً|مطلقاً|جميع\s+التشريعات|كافة\s+الفقهاء|في\s+كل\s+الأحوال|بلا\s+استثناء|على\s+الإطلاق)""")
                val overgenMatch = overgenRegex.find(para.text)
                if (overgenMatch != null) {
                    val startOff = para.startOffset + overgenMatch.range.first
                    val endOff = para.startOffset + overgenMatch.range.last + 1
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.SCIENCE,
                        scope = scope,
                        section = sec,
                        paragraphIndex = para.paragraphIndex,
                        startOffset = startOff,
                        endOffset = endOff,
                        originalText = overgenMatch.value,
                        proposedText = "غالباً / في معظم الحالات المستقرأة",
                        issueType = AcademicIssueType.OVERGENERALIZATION,
                        explanation = "صيغة الإطلاق «${overgenMatch.value}» تمثل تعميماً مطلقاً يفتقر إلى التقييد المنهجي أو الإثبات الاستقرائي الشامل.",
                        severity = ReviewSeverity.MODERATE
                    )
                }

                // D. CIRCULAR_REASONING check
                if (detectCircularReasoning(para.text)) {
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.SCIENCE,
                        scope = scope,
                        section = sec,
                        paragraphIndex = para.paragraphIndex,
                        startOffset = para.startOffset,
                        endOffset = para.endOffset,
                        originalText = para.text.take(240),
                        proposedText = "تأسيس النتيجة على دليل أو علة مستقلة غير مكررة للمقدمة نفسها.",
                        issueType = AcademicIssueType.CIRCULAR_REASONING,
                        explanation = "تُبنى النتيجة في الفقرة على المقدمة نفسها بتعليل دائري (مصادرة على المطلوب) دون وسط استدلالي مستقل.",
                        severity = ReviewSeverity.MODERATE
                    )
                }
            }
        }

        // E. INTERNAL_CONTRADICTION across sections (or across paragraphs of target section)
        val comparisonPool = if (allSections.size >= 2) allSections else activeSections
        out += detectInternalContradictions(
            project = project,
            sessionId = sessionId,
            scope = scope,
            targetSections = activeSections,
            comparisonSections = comparisonPool
        )

        val targetRef = buildDefaultTargetRef(scope, activeSections)
        return LanguageReviewOutput(
            scope = scope,
            targetRef = targetRef,
            language = LanguageStyleReviewEngine.LANGUAGE_AR,
            suggestions = out.distinctBy {
                "${it.targetRef.sectionId}:${it.targetRef.paragraphIndex}:${it.issueType}:${it.linkedFootnoteId.orEmpty()}"
            },
            aiInvoked = false,
            verificationNotice = "مراجعة علمية استشارية (${scope.labelAr}) مرتبطة بالهوامش ومقاطع المصادر — لا تُعدّ بديلاً عن تحقق الباحث.",
            dimension = ReviewDimension.SCIENCE
        )
    }

    private fun looksLikeSubstantiveClaim(paragraphText: String): Boolean {
        val clean = paragraphText.replace(FootnoteAnchorEngine.MARKER_REGEX, " ").trim()
        if (clean.split(Regex("""\s+""")).size < 5) return false
        val norm = ArabicTextNormalizer.normalize(clean)
        val claimCues = listOf(
            "نص الفصل", "ينص القانون", "يقضي الفصل", "قررت محكمة", "اكدت المحكمة",
            "ذهب الجمهور", "اجمع الفقهاء", "اتفق الفقهاء", "اثبتت الدراسات",
            "تبين الإحصاءات", "ثبت علميا", "يشترط القانون", "يحظر القانون",
            "لا يجوز", "يلزم قانونا", "يرى الفقه", "استقر القضاء", "قررت المجلة"
        ).map { ArabicTextNormalizer.normalize(it) }
        return claimCues.any { norm.contains(it) } ||
            Regex("""\b\d{1,4}\s*%""").containsMatchIn(clean) ||
            Regex("""الفصل\s+\d+""").containsMatchIn(clean) ||
            Regex("""المادة\s+\d+""").containsMatchIn(clean)
    }

    private fun evaluatePassageMismatch(
        claimText: String,
        passages: List<SourcePassage>
    ): Pair<SourcePassage, String>? {
        val claimNorm = ArabicTextNormalizer.normalize(claimText)
        val claimTokens = extractSignificantTokens(claimText)
        if (claimTokens.isEmpty()) return null

        var bestPassage = passages.first()
        var bestOverlap = -1
        for (p in passages) {
            val pTokens = extractSignificantTokens(p.text)
            val overlap = claimTokens.count { it in pTokens }
            if (overlap > bestOverlap) {
                bestOverlap = overlap
                bestPassage = p
            }
        }

        val passageNorm = ArabicTextNormalizer.normalize(bestPassage.text)
        val positiveCues = listOf("يجوز", "اجاز", "اباح", "صحيح", "نافذ", "ملزم", "يقر", "ثبت")
        val negativeCues = listOf("لا يجوز", "حظر", "منع", "باطل", "الغى", "لا يصح", "ممنوع", "غير ملزم")

        val claimNeg = negativeCues.any { claimNorm.contains(ArabicTextNormalizer.normalize(it)) }
        val claimPos = !claimNeg && positiveCues.any { claimNorm.contains(ArabicTextNormalizer.normalize(it)) }
        val passNeg = negativeCues.any { passageNorm.contains(ArabicTextNormalizer.normalize(it)) }
        val passPos = !passNeg && positiveCues.any { passageNorm.contains(ArabicTextNormalizer.normalize(it)) }

        if ((claimPos && passNeg) || (claimNeg && passPos)) {
            return bestPassage to "يرد في المتن حكم يناقض دلالة النص المصدري المقتبس منه"
        }

        // Check quoted article number contradiction if claim mentions an explicit article number
        val claimArt = Regex("""الفصل\s+(\d+)""").find(claimText)?.groupValues?.get(1)
        val passArt = Regex("""الفصل\s+(\d+)""").find(bestPassage.text)?.groupValues?.get(1)
        if (claimArt != null && passArt != null && claimArt != passArt) {
            return bestPassage to "يشير المتن إلى الفصل ($claimArt) بينما يرد في المقطع المصدري الفصل ($passArt)"
        }

        // Total topic divergence: >= 4 substantial tokens in claim yet zero keyword intersection with passage
        if (claimTokens.size >= 4 && bestOverlap == 0) {
            return bestPassage to "لا تتقاطع الألفاظ المفتاحية للادعاء مع مضمون المقطع المصدري المستشهد به"
        }

        return null
    }

    private fun detectCircularReasoning(text: String): Boolean {
        val clean = text.replace(FootnoteAnchorEngine.MARKER_REGEX, " ").trim()
        val norm = ArabicTextNormalizer.normalize(clean)
        val connectorRegex = Regex("""(?:^|\s)(?:[وف])?(?:لانه|لانها|لانهم|لان|بما ان|نظرا لان)(?=\s|$)""")
        val parts = norm.split(connectorRegex).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 2) return false
        val firstTokens = extractSignificantTokens(parts[0])
        val restText = parts.drop(1).joinToString(" ")
        val secondTokens = extractSignificantTokens(restText)
        if (firstTokens.size < 2 || secondTokens.size < 2) return false
        val shared = firstTokens.intersect(secondTokens)
        if (shared.size >= 2 && (shared.size.toDouble() / minOf(firstTokens.size, secondTokens.size) >= 0.5)) {
            return true
        }
        // Catch direct tautological repetition where the predicate of the claim immediately recurs as the reason (e.g. "العقد صحيح لأنه صحيح...")
        val predicateToken = extractWordsNorm(parts[0]).lastOrNull { it.length >= 3 && it !in STOPWORDS }
        val reasonWords = extractWordsNorm(parts[1])
        val repeatsPredicateDirectly = predicateToken != null &&
            reasonWords.firstOrNull() == predicateToken
        val sharesRootFormAcrossClauses = shared.isNotEmpty() && reasonWords.any { rw ->
            val rStem = rw.removePrefix("ال").take(3)
            rStem.length >= 3 && firstTokens.any { ft -> ft.removePrefix("ال").startsWith(rStem) } &&
                reasonWords.count { it.removePrefix("ال").startsWith(rStem) } >= 2
        }
        return repeatsPredicateDirectly || sharesRootFormAcrossClauses
    }

    private fun detectInternalContradictions(
        project: ResearchProject,
        sessionId: String,
        scope: ReviewScope,
        targetSections: List<DocumentSection>,
        comparisonSections: List<DocumentSection>
    ): List<ReviewSuggestion> {
        val positiveWords = listOf("يجوز", "صحيح", "يصح", "يلتزم", "ثابت", "ملزم", "نافذ", "مشروع")
            .map { ArabicTextNormalizer.normalize(it) }
        val negativeWords = listOf("لا يجوز", "باطل", "لا يصح", "لا يلتزم", "منفي", "غير ملزم", "ملغى", "غير مشروع")
            .map { ArabicTextNormalizer.normalize(it) }
        val polaritySet = (positiveWords + negativeWords).flatMap { it.split(" ") }.toSet()

        data class StatementInfo(
            val section: DocumentSection,
            val para: ParagraphSpan,
            val isPositive: Boolean,
            val subjectTokens: Set<String>
        )

        val statements = mutableListOf<StatementInfo>()
        for (sec in comparisonSections) {
            for (para in LanguageStyleReviewEngine.splitParagraphs(sec.content)) {
                val norm = ArabicTextNormalizer.normalize(para.text)
                val isNeg = negativeWords.any { norm.contains(it) }
                val isPos = !isNeg && positiveWords.any { norm.contains(it) }
                if (!isNeg && !isPos) continue
                val tokens = extractSignificantTokens(para.text) - polaritySet
                if (tokens.size >= 2) {
                    statements += StatementInfo(sec, para, isPos, tokens)
                }
            }
        }

        val targetIds = targetSections.map { it.id }.toSet()
        val found = mutableListOf<ReviewSuggestion>()
        for (i in statements.indices) {
            val a = statements[i]
            for (j in (i + 1) until statements.size) {
                val b = statements[j]
                if (a.isPositive == b.isPositive) continue
                if (a.section.id !in targetIds && b.section.id !in targetIds) continue
                val shared = a.subjectTokens.intersect(b.subjectTokens)
                if (shared.size >= 2) {
                    val targetStmt = if (b.section.id in targetIds) b else a
                    val otherStmt = if (targetStmt === b) a else b
                    found += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.SCIENCE,
                        scope = scope,
                        section = targetStmt.section,
                        paragraphIndex = targetStmt.para.paragraphIndex,
                        startOffset = targetStmt.para.startOffset,
                        endOffset = targetStmt.para.endOffset,
                        originalText = targetStmt.para.text.take(220),
                        proposedText = "التوفيق أو التحرير العلمي بين هذا التقرير وما ورد في «${otherStmt.section.title}» (فقرة ${otherStmt.para.paragraphIndex + 1}).",
                        issueType = AcademicIssueType.INTERNAL_CONTRADICTION,
                        explanation = "يظهر تعارض داخلي حول (${shared.take(3).joinToString("، ")}) بين هذا الموضع وما ورد في «${otherStmt.section.title}»: «${otherStmt.para.text.take(100)}».",
                        severity = ReviewSeverity.MAJOR
                    )
                    break
                }
            }
        }
        return found
    }

    // =========================================================================
    // 3. TERMINOLOGY REVIEW (الباب 5، الباب 8)
    // =========================================================================

    fun reviewTerminology(
        project: ResearchProject,
        profile: MethodologyProfile = project.toMethodologyProfile(),
        sections: List<DocumentSection>,
        targetSectionId: String? = null,
        sources: List<SourceRecord> = emptyList(),
        passages: List<SourcePassage> = emptyList(),
        scope: ReviewScope = ReviewScope.SECTION,
        sessionId: String = newSessionId()
    ): LanguageReviewOutput {
        val activeSections = resolveTargetSections(sections, scope, targetSectionId)
        val out = mutableListOf<ReviewSuggestion>()
        val combinedText = sections.joinToString("\n") { it.content }
        val combinedNorm = ArabicTextNormalizer.normalize(combinedText)
        val profileDiscipline = profile.disciplineEnum()

        // 1. Check MethodologyProfile.centralTerms for inconsistent variants (NEVER declare wrong without profile or source!)
        for (termDef in profile.centralTerms) {
            val canonical = termDef.canonicalTerm.trim()
            if (canonical.isEmpty()) continue
            val canonicalNorm = ArabicTextNormalizer.normalize(canonical)
            val variants = termDef.conflictingVariants.map { it.trim() }.filter { it.isNotEmpty() && it != canonical }
            if (variants.isEmpty()) continue

            val canonicalUsed = combinedNorm.contains(canonicalNorm)
            val usedVariants = variants.filter { v -> combinedNorm.contains(ArabicTextNormalizer.normalize(v)) }

            if (usedVariants.isNotEmpty()) {
                val sourceCite = termDef.authoritativeSourceTitle?.takeIf { it.isNotBlank() }
                    ?: "ملف الهوية المنهجية (المصطلحات المركزية)"
                for (sec in activeSections) {
                    val paras = LanguageStyleReviewEngine.splitParagraphs(sec.content)
                    for (v in usedVariants) {
                        val hitPara = paras.firstOrNull {
                            ArabicTextNormalizer.normalize(it.text).contains(ArabicTextNormalizer.normalize(v))
                        } ?: continue
                        val issue = if (canonicalUsed || usedVariants.size > 1) {
                            AcademicIssueType.TERM_INCONSISTENCY
                        } else {
                            AcademicIssueType.TERM_IMPRECISION
                        }
                        val idx = hitPara.text.indexOf(v).let { if (it >= 0) it else 0 }
                        val startOff = hitPara.startOffset + idx
                        val endOff = (startOff + v.length).coerceAtMost(hitPara.endOffset)
                        val slice = sec.content.substring(startOff, endOff).ifBlank { v }

                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.TERMINOLOGY,
                            scope = scope,
                            section = sec,
                            paragraphIndex = hitPara.paragraphIndex,
                            startOffset = startOff,
                            endOffset = endOff,
                            originalText = slice,
                            proposedText = canonical,
                            issueType = issue,
                            explanation = "استناداً إلى «$sourceCite»، المصطلح المعتمد للمفهوم هو «$canonical» بدلاً من الصيغة المتباينة «$v» (توحيد يدوي بقرار الباحث دون تبديل تلقائي).",
                            severity = ReviewSeverity.MODERATE
                        )
                    }
                }
            }
        }

        // 2. Check authoritative source terminology divergence if authoritative sources/passages exist
        if (sources.isNotEmpty() || passages.isNotEmpty()) {
            val verifiedSources = sources.filter {
                it.verificationEnum() == SourceVerificationStatus.VERIFIED
            }.ifEmpty { sources }
            val hasAuthoritativeSource = verifiedSources.isNotEmpty() || passages.isNotEmpty()
            if (hasAuthoritativeSource) {
                val sourceTitleRef = verifiedSources.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                    ?: passages.firstOrNull()?.documentTitle
                    ?: "المصدر المعتمد"
                val allSourceTextNorm = ArabicTextNormalizer.normalize(
                    (passages.map { it.text } + verifiedSources.mapNotNull { it.manualExcerpt }).joinToString(" ")
                )
                // If MethodologyProfile didn't list explicit variants, check common paired legal/fiqh terminology present in authoritative text
                val canonicalPairs = listOf(
                    "البطلان" to listOf("الفساد القانوني المطلق", "البوار"),
                    "الفسخ" to listOf("الإنهاء التعسفي العام"),
                    "مجلة الالتزامات والعقود" to listOf("القانون المدني الفرنسي التونسي"),
                    "الغرر" to listOf("عدم اليقين التعاقدي الصرف")
                )
                for ((canon, vars) in canonicalPairs) {
                    if (allSourceTextNorm.contains(ArabicTextNormalizer.normalize(canon))) {
                        for (sec in activeSections) {
                            val paras = LanguageStyleReviewEngine.splitParagraphs(sec.content)
                            for (v in vars) {
                                val hitPara = paras.firstOrNull {
                                    ArabicTextNormalizer.normalize(it.text).contains(ArabicTextNormalizer.normalize(v))
                                } ?: continue
                                out += buildSuggestion(
                                    project = project,
                                    sessionId = sessionId,
                                    dimension = ReviewDimension.TERMINOLOGY,
                                    scope = scope,
                                    section = sec,
                                    paragraphIndex = hitPara.paragraphIndex,
                                    startOffset = hitPara.startOffset,
                                    endOffset = hitPara.endOffset,
                                    originalText = v,
                                    proposedText = canon,
                                    issueType = AcademicIssueType.TERM_INCONSISTENCY,
                                    explanation = "يرد في المصدر المعتمد «$sourceTitleRef» المصطلح الدقيق «$canon» بدلاً من «$v».",
                                    severity = ReviewSeverity.MODERATE,
                                    linkedPassageId = passages.firstOrNull()?.resolvedPassageId()
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. DISCIPLINE_MISMATCH & TERM_PROJECTION grounded explicitly in MethodologyProfile
        val statutoryTermsInFiqh = listOf(
            "المجلة التجارية", "مجلة الالتزامات والعقود", "التكييف القانوني",
            "بطلان العقد بقوة القانون", "النيابة العمومية", "محكمة التعقيب",
            "النظام العام التشريعي", "الشخصية المعنوية القانونية"
        )
        val fiqhTermsInLaw = listOf(
            "حرام شرعاً", "مكروه تحريماً", "خلاف الأولى", "فاسد عند الأحناف",
            "الواجب الكفائي", "مستحب شرعاً"
        )
        val projectionPatterns = listOf(
            Regex("""أسقط\s+(مفهوم|مصطلح|فكرة)"""),
            Regex("""(العقد\s+الإداري|الشخصية\s+الاعتبارية|الدولة\s+المدنية\s+الحديثة|البرلمان)\s+.*?(في\s+الفقه|عند\s+الفقهاء|في\s+التراث)""")
        )

        for (sec in activeSections) {
            val paras = LanguageStyleReviewEngine.splitParagraphs(sec.content)
            for (para in paras) {
                if (profileDiscipline == DisciplineCategory.ISLAMIC_STUDIES) {
                    val matchedStatTerm = statutoryTermsInFiqh.firstOrNull { term ->
                        ArabicTextNormalizer.normalize(para.text).contains(ArabicTextNormalizer.normalize(term))
                    }
                    if (matchedStatTerm != null) {
                        val idx = para.text.indexOf(matchedStatTerm).let { if (it >= 0) it else 0 }
                        val startOff = para.startOffset + idx
                        val endOff = (startOff + matchedStatTerm.length).coerceAtMost(para.endOffset)
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.TERMINOLOGY,
                            scope = scope,
                            section = sec,
                            paragraphIndex = para.paragraphIndex,
                            startOffset = startOff,
                            endOffset = endOff,
                            originalText = sec.content.substring(startOff, endOff).ifBlank { matchedStatTerm },
                            proposedText = "استبدال المصطلح الشرعي/الفقهي الملائم وفق الهوية المنهجية (${profileDiscipline.labelAr}) أو تبيان المقابلة بوضوح.",
                            issueType = AcademicIssueType.DISCIPLINE_MISMATCH,
                            explanation = "وفق ملف الهوية المنهجية (التخصص: ${profileDiscipline.labelAr})، ينتمي المصطلح «$matchedStatTerm» إلى حقل القانون الوضعي لا إلى السجل الفقهي الخالص.",
                            severity = ReviewSeverity.MAJOR
                        )
                    }
                } else if (profileDiscipline == DisciplineCategory.LAW) {
                    val matchedFiqhTerm = fiqhTermsInLaw.firstOrNull { term ->
                        ArabicTextNormalizer.normalize(para.text).contains(ArabicTextNormalizer.normalize(term))
                    }
                    if (matchedFiqhTerm != null) {
                        val idx = para.text.indexOf(matchedFiqhTerm).let { if (it >= 0) it else 0 }
                        val startOff = para.startOffset + idx
                        val endOff = (startOff + matchedFiqhTerm.length).coerceAtMost(para.endOffset)
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.TERMINOLOGY,
                            scope = scope,
                            section = sec,
                            paragraphIndex = para.paragraphIndex,
                            startOffset = startOff,
                            endOffset = endOff,
                            originalText = sec.content.substring(startOff, endOff).ifBlank { matchedFiqhTerm },
                            proposedText = "توظيف المصطلح القانوني التشريعي أو القضائي المعتمد وفق ملف الهوية المنهجية (${profileDiscipline.labelAr}).",
                            issueType = AcademicIssueType.DISCIPLINE_MISMATCH,
                            explanation = "وفق ملف الهوية المنهجية (التخصص: ${profileDiscipline.labelAr})، المصطلح «$matchedFiqhTerm» اصطلاح فقهي شرعي وليس مصطلحاً قانونياً وضعياً.",
                            severity = ReviewSeverity.MAJOR
                        )
                    }
                }

                // TERM_PROJECTION check
                for (rx in projectionPatterns) {
                    val m = rx.find(para.text)
                    if (m != null) {
                        val startOff = para.startOffset + m.range.first
                        val endOff = para.startOffset + m.range.last + 1
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.TERMINOLOGY,
                            scope = scope,
                            section = sec,
                            paragraphIndex = para.paragraphIndex,
                            startOffset = startOff,
                            endOffset = endOff,
                            originalText = m.value,
                            proposedText = "تحرير المفهوم في إطاره التاريخي والاصطلاحي الخاص قبل إجراء أي مقابلة دون إسقاط معاصر.",
                            issueType = AcademicIssueType.TERM_PROJECTION,
                            explanation = "وفق ملف الهوية المنهجية (${profileDiscipline.labelAr})، يظهر إسقاط اصطلاحي لمفاهيم حديثة على النصوص التراثية دون تحرير الفروق الدلالية.",
                            severity = ReviewSeverity.MAJOR
                        )
                    }
                }
            }
        }

        val targetRef = buildDefaultTargetRef(scope, activeSections)
        return LanguageReviewOutput(
            scope = scope,
            targetRef = targetRef,
            language = LanguageStyleReviewEngine.LANGUAGE_AR,
            suggestions = out.distinctBy {
                "${it.targetRef.sectionId}:${it.targetRef.paragraphIndex}:${it.issueType}:${it.originalText}"
            },
            aiInvoked = false,
            verificationNotice = "مراجعة اصطلاحية استشارية (${scope.labelAr}) مستندة إلى المصطلحات المركزية والمصادر المعتمدة — لا يجري استبدال أي مصطلح تلقائياً.",
            dimension = ReviewDimension.TERMINOLOGY
        )
    }

    // =========================================================================
    // 4. STRUCTURAL REVIEW (الهيكلية — الباب 8)
    // =========================================================================

    fun reviewStructure(
        project: ResearchProject,
        sections: List<DocumentSection>,
        outlineNodes: List<OutlineNode> = emptyList(),
        targetSectionId: String? = null,
        scope: ReviewScope = ReviewScope.FULL_RESEARCH,
        sessionId: String = newSessionId()
    ): LanguageReviewOutput {
        val activeSections = resolveTargetSections(sections, scope, targetSectionId)
        val out = mutableListOf<ReviewSuggestion>()

        // 1. HEADING_CONTENT_MISMATCH
        for (sec in activeSections) {
            if (sec.title.isBlank() || sec.content.isBlank()) continue
            val headingNorm = ArabicTextNormalizer.normalize(sec.title)
            val contentNorm = ArabicTextNormalizer.normalize(sec.content)
            val headingTokens = extractSignificantTokens(sec.title)
            val contentTokens = extractSignificantTokens(sec.content)

            val semanticClashes = listOf(
                Triple("اركان", "شروط", "العنوان يتناول «الأركان» بينما يركز المتن على «الشروط» دون معالجة الأركان."),
                Triple("تعريف", "اثار", "العنوان مخصّص للتعريف بينما يتجه المتن مباشرة إلى الآثار والأحكام."),
                Triple("اسباب", "نتائج", "العنوان يعلن دراسة الأسباب بينما يعالج المتن النتائج فقط.")
            )
            var mismatchReason: String? = null
            for ((expectedConcept, actualConcept, msg) in semanticClashes) {
                if (headingNorm.contains(expectedConcept) &&
                    !contentNorm.contains(expectedConcept) &&
                    contentNorm.contains(actualConcept)
                ) {
                    mismatchReason = msg
                    break
                }
            }
            if (mismatchReason == null && headingTokens.size >= 2 && contentTokens.size >= 6) {
                val overlap = headingTokens.count { it in contentTokens }
                if (overlap == 0) {
                    mismatchReason = "لا تتطابق المفاهيم المحورية في عنوان المبحث «${sec.title}» مع موضوع الفقرات المكتوبة بداخله."
                }
            }

            if (mismatchReason != null) {
                val firstPara = LanguageStyleReviewEngine.splitParagraphs(sec.content).firstOrNull()
                out += buildSuggestion(
                    project = project,
                    sessionId = sessionId,
                    dimension = ReviewDimension.STRUCTURE,
                    scope = scope,
                    section = sec,
                    paragraphIndex = firstPara?.paragraphIndex ?: 0,
                    startOffset = 0,
                    endOffset = sec.content.length.coerceAtMost(240),
                    originalText = sec.title,
                    proposedText = "مواءمة عنوان المبحث «${sec.title}» مع المضمون الفعلي أو استكمال الفقرات الناقصة التي يقتضيها العنوان.",
                    issueType = AcademicIssueType.HEADING_CONTENT_MISMATCH,
                    explanation = mismatchReason,
                    severity = ReviewSeverity.MAJOR,
                    targetOutlineNodeId = sec.outlineNodeId
                )
            }
        }

        // 2. OUTLINE_DRIFT
        if (outlineNodes.isNotEmpty()) {
            val outlineById = outlineNodes.associateBy { it.id }
            val coveredOutlineIds = sections.mapNotNull { it.outlineNodeId }.toSet()

            for (sec in activeSections) {
                val linkedNodeId = sec.outlineNodeId
                if (!linkedNodeId.isNullOrBlank()) {
                    val linkedNode = outlineById[linkedNodeId]
                    if (linkedNode == null) {
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.STRUCTURE,
                            scope = scope,
                            section = sec,
                            paragraphIndex = 0,
                            startOffset = 0,
                            endOffset = sec.content.length.coerceAtMost(200),
                            originalText = sec.title,
                            proposedText = "إعادة ربط المبحث بعنصر قائم ومعتمد في الخطة العلمية.",
                            issueType = AcademicIssueType.OUTLINE_DRIFT,
                            explanation = "يشير المبحث «${sec.title}» إلى عنصر خطة غير موجود ($linkedNodeId)، ما يكشف انحرافاً عن الخطة الحالية.",
                            severity = ReviewSeverity.MODERATE,
                            targetOutlineNodeId = linkedNodeId
                        )
                    } else if (extractSignificantTokens(sec.title).intersect(extractSignificantTokens(linkedNode.title)).isEmpty() &&
                        ArabicTextNormalizer.normalize(sec.title) != ArabicTextNormalizer.normalize(linkedNode.title)
                    ) {
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.STRUCTURE,
                            scope = scope,
                            section = sec,
                            paragraphIndex = 0,
                            startOffset = 0,
                            endOffset = sec.content.length.coerceAtMost(200),
                            originalText = sec.title,
                            proposedText = "مراجعة عنوان المبحث أو تحديث عنصر الخطة «${linkedNode.title}» يدوياً لضمان التطابق.",
                            issueType = AcademicIssueType.OUTLINE_DRIFT,
                            explanation = "يختلف عنوان المبحث «${sec.title}» عن نظيره المعتمد في الخطة العلمية «${linkedNode.title}».",
                            severity = ReviewSeverity.MODERATE,
                            targetOutlineNodeId = linkedNode.id
                        )
                    }
                } else if (sec.content.isNotBlank()) {
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.STRUCTURE,
                        scope = scope,
                        section = sec,
                        paragraphIndex = 0,
                        startOffset = 0,
                        endOffset = sec.content.length.coerceAtMost(200),
                        originalText = sec.title,
                        proposedText = "ربط المبحث «${sec.title}» بعنصره في الخطة العلمية دون تعديل تلقائي.",
                        issueType = AcademicIssueType.OUTLINE_DRIFT,
                        explanation = "المبحث «${sec.title}» غير مربوط بأي عنصر في الخطة العلمية المعتمدة.",
                        severity = ReviewSeverity.MINOR
                    )
                }
            }

            // Missing sections from outline
            val sectionLeaves = outlineNodes.filter {
                it.levelEnum() in setOf(OutlineLevel.SECTION, OutlineLevel.SUBSECTION) &&
                    it.id !in coveredOutlineIds &&
                    sections.none { s ->
                        s.id == it.linkedSectionId ||
                            ArabicTextNormalizer.normalize(s.title) == ArabicTextNormalizer.normalize(it.title)
                    }
            }
            val anchorSec = activeSections.firstOrNull() ?: sections.firstOrNull()
            for (missingNode in sectionLeaves) {
                if (anchorSec != null) {
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.STRUCTURE,
                        scope = scope,
                        section = anchorSec,
                        paragraphIndex = 0,
                        startOffset = 0,
                        endOffset = anchorSec.content.length.coerceAtMost(120),
                        originalText = missingNode.title,
                        proposedText = "إدراج المبحث المخطط «${missingNode.title}» أو مراجعة توزيع الخطة العلمية.",
                        issueType = AcademicIssueType.OUTLINE_DRIFT,
                        explanation = "يتضمن مخطط الخطة العلمية البند «${missingNode.title}» (${missingNode.levelEnum().labelAr}) غير أن المتن يخلو منه حالياً.",
                        severity = ReviewSeverity.MODERATE,
                        targetOutlineNodeId = missingNode.id
                    )
                }
            }
        }

        // 3. UNBALANCED_STRUCTURE (word count balance across sections)
        val nonEmptySections = activeSections.filter { it.content.isNotBlank() }
        if (nonEmptySections.size >= 2) {
            val counts = nonEmptySections.map { sec ->
                sec to countWords(sec.content)
            }
            val maxPair = counts.maxByOrNull { it.second }!!
            val minPair = counts.minByOrNull { it.second }!!
            if (minPair.second > 0 && maxPair.second >= minPair.second * 4 && maxPair.second >= 60) {
                out += buildSuggestion(
                    project = project,
                    sessionId = sessionId,
                    dimension = ReviewDimension.STRUCTURE,
                    scope = scope,
                    section = maxPair.first,
                    paragraphIndex = 0,
                    startOffset = 0,
                    endOffset = maxPair.first.content.length.coerceAtMost(200),
                    originalText = maxPair.first.title,
                    proposedText = "إعادة توزيع الحجم بين «${maxPair.first.title}» (${maxPair.second} كلمة) و«${minPair.first.title}» (${minPair.second} كلمة) لتحقيق التوازن البنائي.",
                    issueType = AcademicIssueType.UNBALANCED_STRUCTURE,
                    explanation = "تفاوت ملحوظ في التوازن الهيكلي: يبلغ حجم «${maxPair.first.title}» ${maxPair.second} كلمة مقابل ${minPair.second} كلمة فقط في «${minPair.first.title}».",
                    severity = ReviewSeverity.MODERATE,
                    targetOutlineNodeId = maxPair.first.outlineNodeId
                )
            }
        }

        // 4. CHAPTER_REDUNDANCY (high phrase overlap between sections)
        if (nonEmptySections.size >= 2) {
            val trigramsBySection = nonEmptySections.associate { sec ->
                val words = extractWordsNorm(sec.content)
                val trigrams = words.windowed(3).map { it.joinToString(" ") }.toSet()
                sec to trigrams
            }
            outer@ for (i in nonEmptySections.indices) {
                for (j in (i + 1) until nonEmptySections.size) {
                    val s1 = nonEmptySections[i]
                    val s2 = nonEmptySections[j]
                    val t1 = trigramsBySection[s1].orEmpty()
                    val t2 = trigramsBySection[s2].orEmpty()
                    if (t1.size < 4 || t2.size < 4) continue
                    val shared = t1.intersect(t2)
                    val ratio = shared.size.toDouble() / minOf(t1.size, t2.size)
                    if (shared.size >= 3 || ratio >= 0.25) {
                        out += buildSuggestion(
                            project = project,
                            sessionId = sessionId,
                            dimension = ReviewDimension.STRUCTURE,
                            scope = scope,
                            section = s2,
                            paragraphIndex = 0,
                            startOffset = 0,
                            endOffset = s2.content.length.coerceAtMost(220),
                            originalText = shared.firstOrNull() ?: s2.title,
                            proposedText = "تفادي تكرار الأفكار نفسها بين «${s1.title}» و«${s2.title}» وتخصيص كل مبحث بزاوية مستقلة.",
                            issueType = AcademicIssueType.CHAPTER_REDUNDANCY,
                            explanation = "يوجد تداخل وتكرار موضوعي بنسبة ${(ratio * 100).toInt()}% بين «${s1.title}» و«${s2.title}».",
                            severity = ReviewSeverity.MODERATE,
                            targetOutlineNodeId = s2.outlineNodeId
                        )
                        break@outer
                    }
                }
            }
        }

        // 5. BROKEN_PROGRESSION (question -> methodology -> findings -> conclusion order)
        if (scope in setOf(ReviewScope.FULL_RESEARCH, ReviewScope.CHAPTER) && nonEmptySections.size >= 2) {
            val titlesJoined = nonEmptySections.joinToString(" | ") { ArabicTextNormalizer.normalize(it.title + " " + it.content.take(150)) }
            val introCues = listOf("مقدمة", "إشكالية", "تمهيد").map { ArabicTextNormalizer.normalize(it) }
            val conclusionCues = listOf("خاتمة", "نتائج", "خلاصة").map { ArabicTextNormalizer.normalize(it) }
            val introIdx = nonEmptySections.indexOfFirst {
                val n = ArabicTextNormalizer.normalize(it.title)
                introCues.any { cue -> n.contains(cue) }
            }
            val conclusionIdx = nonEmptySections.indexOfFirst {
                val n = ArabicTextNormalizer.normalize(it.title)
                conclusionCues.any { cue -> n.contains(cue) }
            }
            if (conclusionIdx in 0 until nonEmptySections.lastIndex && introIdx > conclusionIdx) {
                val targetSec = nonEmptySections[conclusionIdx]
                out += buildSuggestion(
                    project = project,
                    sessionId = sessionId,
                    dimension = ReviewDimension.STRUCTURE,
                    scope = scope,
                    section = targetSec,
                    paragraphIndex = 0,
                    startOffset = 0,
                    endOffset = targetSec.content.length.coerceAtMost(200),
                    originalText = targetSec.title,
                    proposedText = "إعادة ترتيب موضع النتائج/الخاتمة لتأتي بعد الإشكالية والتحليل.",
                    issueType = AcademicIssueType.BROKEN_PROGRESSION,
                    explanation = "تسبق الخاتمة أو النتائج موضع الإشكالية/المقدمة، مما يخلّ بالتسلسل المنطقي (إشكالية -> منهج -> تحليل -> نتائج).",
                    severity = ReviewSeverity.MAJOR,
                    targetOutlineNodeId = targetSec.outlineNodeId
                )
            } else if (!titlesJoined.contains(ArabicTextNormalizer.normalize("إشكالية")) &&
                !titlesJoined.contains(ArabicTextNormalizer.normalize("خاتمة")) &&
                nonEmptySections.size >= 3
            ) {
                val targetSec = nonEmptySections.first()
                out += buildSuggestion(
                    project = project,
                    sessionId = sessionId,
                    dimension = ReviewDimension.STRUCTURE,
                    scope = scope,
                    section = targetSec,
                    paragraphIndex = 0,
                    startOffset = 0,
                    endOffset = targetSec.content.length.coerceAtMost(200),
                    originalText = targetSec.title,
                    proposedText = "توضيح مسار التدرج المنطقي (الإشكالية فالمنهج فالنتائج فالخاتمة) عبر أقسام البحث.",
                    issueType = AcademicIssueType.BROKEN_PROGRESSION,
                    explanation = "يغيب الربط المعلن لمسار التسلسل البحثي الكلي بين طرح الإشكالية واستخلاص النتائج.",
                    severity = ReviewSeverity.MINOR,
                    targetOutlineNodeId = targetSec.outlineNodeId
                )
            }
        }

        // 6. MISSING_TRANSITION (structural bridge between adjacent sections)
        if (nonEmptySections.size >= 2) {
            val bridgeCues = listOf(
                "يمهد", "انتقالاً إلى", "المبحث الموالي", "الفصل التالي", "بعد أن",
                "تأسيساً على المبحث", "وسنتناول في"
            ).map { ArabicTextNormalizer.normalize(it) }
            for (i in 0 until nonEmptySections.lastIndex) {
                val curr = nonEmptySections[i]
                val next = nonEmptySections[i + 1]
                val currTailNorm = ArabicTextNormalizer.normalize(curr.content.takeLast(180))
                val nextHeadNorm = ArabicTextNormalizer.normalize(next.content.take(180))
                val hasBridge = bridgeCues.any { currTailNorm.contains(it) || nextHeadNorm.contains(it) }
                if (!hasBridge && countWords(curr.content) >= 25 && countWords(next.content) >= 25) {
                    out += buildSuggestion(
                        project = project,
                        sessionId = sessionId,
                        dimension = ReviewDimension.STRUCTURE,
                        scope = scope,
                        section = next,
                        paragraphIndex = 0,
                        startOffset = 0,
                        endOffset = next.content.length.coerceAtMost(180),
                        originalText = next.content.take(160),
                        proposedText = "إضافة جملة ربط هيكلية تصل خلاصة «${curr.title}» بمدخل «${next.title}».",
                        issueType = AcademicIssueType.MISSING_TRANSITION,
                        explanation = "ينتقل البحث من «${curr.title}» إلى «${next.title}» دون تمهيد هيكلي يبرر التدرج بين القسمين.",
                        severity = ReviewSeverity.MINOR,
                        targetOutlineNodeId = next.outlineNodeId
                    )
                    break
                }
            }
        }

        val targetRef = buildDefaultTargetRef(scope, activeSections)
        return LanguageReviewOutput(
            scope = scope,
            targetRef = targetRef,
            language = LanguageStyleReviewEngine.LANGUAGE_AR,
            suggestions = out.distinctBy {
                "${it.targetRef.sectionId}:${it.issueType}:${it.originalText}"
            },
            aiInvoked = false,
            verificationNotice = "مراجعة هيكلية إرشادية (${scope.labelAr}) — تقترح تحسينات دون أي تعديل تلقائي على الخطة أو المتن.",
            dimension = ReviewDimension.STRUCTURE
        )
    }

    // =========================================================================
    // 5. UNIVERSITY GUIDE COMPLIANCE REVIEW (مطابقة دليل الجامعة)
    // =========================================================================

    fun reviewGuideCompliance(
        project: ResearchProject,
        sections: List<DocumentSection>,
        outlineNodes: List<OutlineNode> = emptyList(),
        footnotes: List<FootnoteRecord> = emptyList(),
        bibliography: BibliographyResult = BibliographyResult(emptyList(), CitationStyle.FOOTNOTE_CLASSIC),
        extractedRules: List<ExtractedGuideRule> = emptyList(),
        legacyGuideRules: List<UniversityGuideRule> = emptyList(),
        scope: ReviewScope = ReviewScope.FULL_RESEARCH,
        sessionId: String = newSessionId()
    ): LanguageReviewOutput {
        val activeSections = resolveTargetSections(sections, scope, null)
        val anchorSection = activeSections.firstOrNull() ?: sections.firstOrNull()
        val out = mutableListOf<ReviewSuggestion>()

        val allAvailableRules = buildList {
            extractedRules.forEach { add(NormalizedGuideRule.fromExtracted(it)) }
            legacyGuideRules
                .filter { leg -> extractedRules.none { it.id == leg.id } }
                .forEach { add(NormalizedGuideRule.fromLegacy(it)) }
        }

        if (allAvailableRules.isEmpty()) {
            return LanguageReviewOutput(
                scope = scope,
                targetRef = buildDefaultTargetRef(scope, activeSections),
                language = LanguageStyleReviewEngine.LANGUAGE_AR,
                suggestions = emptyList(),
                aiInvoked = false,
                verificationNotice = "لا توجد قواعد معتمدة أو مرفوعة من دليل الجامعة للمراجعة حالياً؛ لم يولّد المحرك أي قواعد مفترضة.",
                dimension = ReviewDimension.GUIDE_COMPLIANCE
            )
        }

        val totalWords = sections.sumOf { countWords(it.content) }
        val estimatedPages = if (totalWords == 0L) 0 else ceil(totalWords / 250.0).toInt()
        val sectionAndOutlineTitlesNorm = (sections.map { it.title } + outlineNodes.map { it.title })
            .map { ArabicTextNormalizer.normalize(it) }

        for (rule in allAvailableRules) {
            if (rule.isRejected) continue

            // STRICT RULE: Unapproved, low-confidence, or ambiguous/conflicting rules are NEVER marked as violations!
            if (!rule.isApproved || rule.isLowConfidence || rule.isAmbiguousOrConflicting) {
                out += buildGuideSuggestion(
                    project = project,
                    sessionId = sessionId,
                    scope = scope,
                    anchorSection = anchorSection,
                    originalText = rule.ruleText.take(200),
                    proposedText = "التحقق اليدوي من هذه القاعدة واعتمادها في وحدة «دليل الباحث» قبل إلزامية تطبيقها (لا تُعدّ مخالفة).",
                    issueType = AcademicIssueType.GUIDE_RULE_UNVERIFIED,
                    explanation = "قاعدة غير مؤكدة أو إرشادية (${rule.unverifiedReasonAr})؛ عرضها تنبيهي فقط ولا يُعدّ مخالفة للدليل: «${rule.ruleText.take(140)}».",
                    severity = ReviewSeverity.MINOR,
                    guideRuleId = rule.id
                )
                continue
            }

            val ruleNorm = ArabicTextNormalizer.normalize(rule.ruleText)
            var checkedDeterministically = false

            when (rule.category) {
                ExtractedRuleCategory.STRUCTURE -> {
                    val requiredKeywords = listOf(
                        "المقدمة" to ArabicTextNormalizer.normalize("مقدمة"),
                        "الخاتمة" to ArabicTextNormalizer.normalize("خاتمة"),
                        "الدراسات السابقة" to ArabicTextNormalizer.normalize("دراسات سابقة"),
                        "قائمة المراجع" to ArabicTextNormalizer.normalize("مراجع"),
                        "الإشكالية" to ArabicTextNormalizer.normalize("إشكالية"),
                        "الملخص" to ArabicTextNormalizer.normalize("ملخص"),
                        "الفهرس" to ArabicTextNormalizer.normalize("فهرس")
                    )
                    val expectedSections = requiredKeywords.filter { (label, normToken) ->
                        ruleNorm.contains(ArabicTextNormalizer.normalize(label)) || ruleNorm.contains(normToken)
                    }
                    if (expectedSections.isNotEmpty()) {
                        checkedDeterministically = true
                        val bibToken = ArabicTextNormalizer.normalize("مراجع")
                        for ((labelAr, token) in expectedSections) {
                            val present = sectionAndOutlineTitlesNorm.any { it.contains(token) } ||
                                (token == bibToken && bibliography.entries.isNotEmpty())
                            if (!present) {
                                out += buildGuideSuggestion(
                                    project = project,
                                    sessionId = sessionId,
                                    scope = scope,
                                    anchorSection = anchorSection,
                                    originalText = "الأقسام الحالية (${sections.size} مبحث)",
                                    proposedText = "إضافة قسم «$labelAr» كما تنص عليه قاعدة الدليل المعتمدة.",
                                    issueType = AcademicIssueType.GUIDE_REQUIRED_SECTION_MISSING,
                                    explanation = "تنص القاعدة المعتمدة في دليل «${rule.guideTitle}» على اشتراط «$labelAr»، ولم يُعثر عليه في الخطة أو المتن.",
                                    severity = ReviewSeverity.MAJOR,
                                    guideRuleId = rule.id
                                )
                            }
                        }
                    }
                }

                ExtractedRuleCategory.PAGE_LIMIT -> {
                    val numbers = NUMBER_REGEX.findAll(rule.ruleText).mapNotNull { it.value.toIntOrNull() }.toList()
                    if (numbers.isNotEmpty()) {
                        checkedDeterministically = true
                        val maxPages = numbers.max()
                        val minPages = if (numbers.size >= 2) numbers.min() else null
                        val maxCues = listOf("لا يتجاوز", "الحد الأقصى", "بحد أقصى", "أقصاها", "بين")
                            .map { ArabicTextNormalizer.normalize(it) }
                        val minCues = listOf("لا يقل", "الحد الأدنى", "أقلها", "بين")
                            .map { ArabicTextNormalizer.normalize(it) }
                        val mentionsMax = maxCues.any { ruleNorm.contains(it) }
                        val mentionsMin = minCues.any { ruleNorm.contains(it) }

                        if (mentionsMax && estimatedPages > maxPages) {
                            out += buildGuideSuggestion(
                                project = project,
                                sessionId = sessionId,
                                scope = scope,
                                anchorSection = anchorSection,
                                originalText = "الحجم التقديري الحالي: $estimatedPages صفحة ($totalWords كلمة)",
                                proposedText = "اختصار المتن ليظل ضمن الحد الأقصى المقرر في الدليل ($maxPages صفحة).",
                                issueType = AcademicIssueType.GUIDE_PAGE_LIMIT_EXCEEDED,
                                explanation = "يتجاوز الحجم التقديري الحالي ($estimatedPages صفحة) الحد الأقصى المنصوص عليه في قاعدة الدليل «${rule.ruleText.take(100)}».",
                                severity = ReviewSeverity.MAJOR,
                                guideRuleId = rule.id
                            )
                        } else if (mentionsMin && minPages != null && estimatedPages > 0 && estimatedPages < minPages) {
                            out += buildGuideSuggestion(
                                project = project,
                                sessionId = sessionId,
                                scope = scope,
                                anchorSection = anchorSection,
                                originalText = "الحجم التقديري الحالي: $estimatedPages صفحة ($totalWords كلمة)",
                                proposedText = "استيفاء الحد الأدنى من الصفحات المنصوص عليه في الدليل ($minPages صفحة).",
                                issueType = AcademicIssueType.GUIDE_PAGE_LIMIT_EXCEEDED,
                                explanation = "يقل الحجم التقديري الحالي ($estimatedPages صفحة) عن الحد الأدنى المقرر في قاعدة الدليل.",
                                severity = ReviewSeverity.MODERATE,
                                guideRuleId = rule.id
                            )
                        }
                    }
                }

                ExtractedRuleCategory.HEADINGS -> {
                    val allHeadings = (sections.map { it.title } + outlineNodes.map { it.title }).distinct().filter { it.isNotBlank() }
                    if (allHeadings.isNotEmpty()) {
                        val prohibitsNumbers = ruleNorm.contains("بدون ترقيم رقمي") || ruleNorm.contains("عدم ترقيم العناوين بالارقام")
                        val requiresWordNumbering = ruleNorm.contains("الاول") || ruleNorm.contains("المبحث") || ruleNorm.contains("الفصل")
                        val maxWords = NUMBER_REGEX.find(rule.ruleText)?.value?.toIntOrNull()
                        if (prohibitsNumbers) {
                            checkedDeterministically = true
                            val badHeading = allHeadings.firstOrNull { Regex("""^\d+[\.\-\s]""").containsMatchIn(it.trim()) }
                            if (badHeading != null) {
                                out += buildGuideSuggestion(
                                    project = project,
                                    sessionId = sessionId,
                                    scope = scope,
                                    anchorSection = anchorSection,
                                    originalText = badHeading,
                                    proposedText = "اعتماد الصياغة اللفظية للعناوين (الفصل الأول / المبحث الأول) بدلاً من الترقيم الرقمي.",
                                    issueType = AcademicIssueType.GUIDE_HEADING_FORMAT,
                                    explanation = "العنوان «$badHeading» يستخدم ترقيماً رقمياً مخالفاً لقاعدة تنسيق العناوين المعتمدة في الدليل.",
                                    severity = ReviewSeverity.MODERATE,
                                    guideRuleId = rule.id
                                )
                            }
                        } else if (ruleNorm.contains(ArabicTextNormalizer.normalize("كلمة")) && maxWords != null && maxWords in 3..30) {
                            checkedDeterministically = true
                            val longHeading = allHeadings.firstOrNull { countWords(it) > maxWords }
                            if (longHeading != null) {
                                out += buildGuideSuggestion(
                                    project = project,
                                    sessionId = sessionId,
                                    scope = scope,
                                    anchorSection = anchorSection,
                                    originalText = longHeading,
                                    proposedText = "تكثيف العنوان ليكون في حدود $maxWords كلمات وفق الدليل.",
                                    issueType = AcademicIssueType.GUIDE_HEADING_FORMAT,
                                    explanation = "يتجاوز طول العنوان «$longHeading» الحد المقرر في قاعدة العناوين ($maxWords كلمات).",
                                    severity = ReviewSeverity.MINOR,
                                    guideRuleId = rule.id
                                )
                            }
                        } else if (requiresWordNumbering && ruleNorm.contains(ArabicTextNormalizer.normalize("فصل"))) {
                            checkedDeterministically = true
                            val chapters = outlineNodes.filter { it.levelEnum() == OutlineLevel.CHAPTER }
                            val missingKeyword = chapters.firstOrNull { !ArabicTextNormalizer.normalize(it.title).contains(ArabicTextNormalizer.normalize("فصل")) }
                            if (missingKeyword != null) {
                                out += buildGuideSuggestion(
                                    project = project,
                                    sessionId = sessionId,
                                    scope = scope,
                                    anchorSection = anchorSection,
                                    originalText = missingKeyword.title,
                                    proposedText = "تصدير عنوان الفصل بكلمة «الفصل» وفق نسق الدليل.",
                                    issueType = AcademicIssueType.GUIDE_HEADING_FORMAT,
                                    explanation = "لا يتبع عنوان الفصل «${missingKeyword.title}» النسق اللفظي المطلوب في دليل العناوين.",
                                    severity = ReviewSeverity.MINOR,
                                    guideRuleId = rule.id
                                )
                            }
                        }
                    }
                }

                ExtractedRuleCategory.FOOTNOTES, ExtractedRuleCategory.CITATIONS -> {
                    checkedDeterministically = true
                    val requiresPageNumber = ruleNorm.contains(ArabicTextNormalizer.normalize("صفحة")) ||
                        ruleNorm.contains(ArabicTextNormalizer.normalize("رقم الصفحه"))
                    val unverifiedFn = footnotes.firstOrNull { it.isManualUnverified }
                    val missingPageFn = if (requiresPageNumber) {
                        footnotes.firstOrNull { (it.citedPage == null || it.citedPage <= 0L) && !it.footnoteText.contains("ص ") && !it.footnoteText.contains("ص.") }
                    } else null

                    if (missingPageFn != null) {
                        out += buildGuideSuggestion(
                            project = project,
                            sessionId = sessionId,
                            scope = scope,
                            anchorSection = anchorSection,
                            originalText = missingPageFn.footnoteText.take(160).ifBlank { missingPageFn.resolvedFootnoteId() },
                            proposedText = "إدراج رقم الصفحة المستشهد بها داخل الهامش وفق قاعدة الدليل.",
                            issueType = AcademicIssueType.GUIDE_FOOTNOTE_FORMAT,
                            explanation = "يغيب رقم الصفحة في الهامش «${missingPageFn.footnoteText.take(80)}» خلافاً لضابط التوثيق المعتمد في الدليل.",
                            severity = ReviewSeverity.MODERATE,
                            guideRuleId = rule.id,
                            linkedFootnoteId = missingPageFn.resolvedFootnoteId()
                        )
                    } else if (unverifiedFn != null && ruleNorm.contains("موثق")) {
                        out += buildGuideSuggestion(
                            project = project,
                            sessionId = sessionId,
                            scope = scope,
                            anchorSection = anchorSection,
                            originalText = unverifiedFn.footnoteText.take(160).ifBlank { unverifiedFn.resolvedFootnoteId() },
                            proposedText = "ربط الهامش بمصدر متحقق منه في مكتبة المشروع.",
                            issueType = AcademicIssueType.GUIDE_FOOTNOTE_FORMAT,
                            explanation = "يحتوي المشروع على هامش يدوي غير موثق بمصدر مكتبي مع اشتراط الدليل اكتمال التوثيق.",
                            severity = ReviewSeverity.MODERATE,
                            guideRuleId = rule.id,
                            linkedFootnoteId = unverifiedFn.resolvedFootnoteId()
                        )
                    }
                }

                ExtractedRuleCategory.BIBLIOGRAPHY -> {
                    checkedDeterministically = true
                    fun missingFieldsFor(entry: BibliographyEntry): List<String> = buildList {
                        if (entry.source.author.isBlank()) add("المؤلف")
                        if (entry.source.publisher.isNullOrBlank()) add("دار النشر")
                        if (entry.source.publicationYear.isNullOrBlank()) add("سنة النشر")
                    }
                    val incompleteEntry = bibliography.entries
                        .map { it to missingFieldsFor(it) }
                        .firstOrNull { (_, missing) -> missing.isNotEmpty() }
                    if (bibliography.entries.isEmpty() && footnotes.isEmpty()) {
                        out += buildGuideSuggestion(
                            project = project,
                            sessionId = sessionId,
                            scope = scope,
                            anchorSection = anchorSection,
                            originalText = "قائمة المراجع الحالية: فارغة",
                            proposedText = "بناء قائمة المصادر والمراجع وتوليد الببليوغرافيا قبل الإيداع.",
                            issueType = AcademicIssueType.GUIDE_BIBLIOGRAPHY_FORMAT,
                            explanation = "يشترط الدليل قائمة مراجع منسقة، ولا توجد مراجع مدخلة في الببليوغرافيا الحالية.",
                            severity = ReviewSeverity.MODERATE,
                            guideRuleId = rule.id
                        )
                    } else if (incompleteEntry != null) {
                        val (entry, missing) = incompleteEntry
                        out += buildGuideSuggestion(
                            project = project,
                            sessionId = sessionId,
                            scope = scope,
                            anchorSection = anchorSection,
                            originalText = entry.formattedEntry.take(180),
                            proposedText = "استكمال البيانات الناقصة (${missing.joinToString("، ")}) في بطاقة المرجع.",
                            issueType = AcademicIssueType.GUIDE_BIBLIOGRAPHY_FORMAT,
                            explanation = "توجد مدخلات مراجع ناقصة البيانات (${missing.joinToString("، ")}) بما لا يطابق شروط قائمة المراجع في الدليل.",
                            severity = ReviewSeverity.MODERATE,
                            guideRuleId = rule.id
                        )
                    }
                }

                ExtractedRuleCategory.FONTS,
                ExtractedRuleCategory.MARGINS,
                ExtractedRuleCategory.TABLES,
                ExtractedRuleCategory.APPENDICES,
                ExtractedRuleCategory.INDEXES,
                ExtractedRuleCategory.SUBMISSION,
                ExtractedRuleCategory.DEFENSE,
                ExtractedRuleCategory.OTHER -> {
                    // Typographic/layout rules (e.g. font size/margins in exported DOCX) cannot be measured purely in plain-text sections
                    checkedDeterministically = false
                }
            }

            if (!checkedDeterministically) {
                out += buildGuideSuggestion(
                    project = project,
                    sessionId = sessionId,
                    scope = scope,
                    anchorSection = anchorSection,
                    originalText = rule.ruleText.take(200),
                    proposedText = "مراجعة هذا الضابط الشكلي/الإجرائي في مرحلة الإخراج النهائي (لا يُعدّ مخالفة برمجية في النص الخام).",
                    issueType = AcademicIssueType.GUIDE_RULE_UNVERIFIED,
                    explanation = "تتطلب هذه القاعدة فحصاً إجرائياً أو مطبعياً لا يتوافر قياسه في النص الخام، لذا يُعرض بصفته تنبيهاً إرشادياً غير متحقق منه وليس مخالفة.",
                    severity = ReviewSeverity.MINOR,
                    guideRuleId = rule.id
                )
            }
        }

        val targetRef = buildDefaultTargetRef(scope, activeSections)
        return LanguageReviewOutput(
            scope = scope,
            targetRef = targetRef,
            language = LanguageStyleReviewEngine.LANGUAGE_AR,
            suggestions = out.distinctBy {
                "${it.issueType}:${it.linkedGuideRuleId.orEmpty()}:${it.originalText}"
            },
            aiInvoked = false,
            verificationNotice = "فحص مطابقة دليل الجامعة (${scope.labelAr}) استناداً حصرياً إلى القواعد المستخرجة/المعتمدة في المشروع.",
            dimension = ReviewDimension.GUIDE_COMPLIANCE
        )
    }

    private data class NormalizedGuideRule(
        val id: String,
        val guideTitle: String,
        val ruleText: String,
        val category: ExtractedRuleCategory,
        val isApproved: Boolean,
        val isRejected: Boolean,
        val isLowConfidence: Boolean,
        val isAmbiguousOrConflicting: Boolean,
        val unverifiedReasonAr: String
    ) {
        companion object {
            fun fromExtracted(r: ExtractedGuideRule): NormalizedGuideRule {
                val approval = r.approvalEnum()
                val conf = r.confidenceEnum()
                val reason = when {
                    approval == RuleApprovalStatus.PENDING -> "قاعدة بانتظار اعتماد الباحث"
                    conf == RuleConfidence.LOW -> "ثقة استخراج منخفضة"
                    else -> "تتطلب تحققاً يدوياً"
                }
                return NormalizedGuideRule(
                    id = r.id,
                    guideTitle = r.guideTitle.ifBlank { "دليل الجامعة" },
                    ruleText = r.ruleText,
                    category = r.categoryEnum(),
                    isApproved = approval == RuleApprovalStatus.APPROVED,
                    isRejected = approval == RuleApprovalStatus.REJECTED,
                    isLowConfidence = conf == RuleConfidence.LOW,
                    isAmbiguousOrConflicting = false,
                    unverifiedReasonAr = reason
                )
            }

            fun fromLegacy(r: UniversityGuideRule): NormalizedGuideRule {
                val clarity = r.clarityEnum()
                val cat = when (r.categoryEnum()) {
                    GuideRuleCategory.STRUCTURE -> ExtractedRuleCategory.STRUCTURE
                    GuideRuleCategory.FORMATTING -> ExtractedRuleCategory.FONTS
                    GuideRuleCategory.CITATIONS -> ExtractedRuleCategory.CITATIONS
                    GuideRuleCategory.BIBLIOGRAPHY -> ExtractedRuleCategory.BIBLIOGRAPHY
                    GuideRuleCategory.PAGES -> ExtractedRuleCategory.PAGE_LIMIT
                    GuideRuleCategory.OTHER -> ExtractedRuleCategory.OTHER
                }
                val reason = when {
                    !r.confirmedByResearcher -> "قاعدة غير مؤكدة من الباحث"
                    clarity != ClarityLevel.CLEAR -> "صياغة غير واضحة (${clarity.labelAr})"
                    else -> "تتطلب تحققاً يدوياً"
                }
                return NormalizedGuideRule(
                    id = r.id,
                    guideTitle = r.guideName.ifBlank { "دليل الجامعة" },
                    ruleText = r.ruleText,
                    category = cat,
                    isApproved = r.confirmedByResearcher,
                    isRejected = false,
                    isLowConfidence = false,
                    isAmbiguousOrConflicting = clarity != ClarityLevel.CLEAR,
                    unverifiedReasonAr = reason
                )
            }
        }
    }

    // =========================================================================
    // AI CANDIDATE SANITIZER FOR ALL PART B DIMENSIONS
    // =========================================================================

    fun sanitizeAiCandidatesForDimension(
        project: ResearchProject,
        dimension: ReviewDimension,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        candidates: List<RawLanguageSuggestionCandidate>,
        passages: List<SourcePassage> = emptyList(),
        footnotes: List<FootnoteRecord> = emptyList(),
        extractedRules: List<ExtractedGuideRule> = emptyList(),
        legacyRules: List<UniversityGuideRule> = emptyList(),
        sessionId: String = newSessionId()
    ): LanguageReviewOutput {
        val sectionsById = sections.associateBy { it.id }
        val passagesById = passages.associateBy { it.resolvedPassageId() }
        val footnotesById = footnotes.associateBy { it.resolvedFootnoteId() }
        val guideRuleIds = (extractedRules.map { it.id } + legacyRules.map { it.id }).toSet()
        val unapprovedGuideRuleIds = (
            extractedRules.filter { it.approvalEnum() != RuleApprovalStatus.APPROVED || it.confidenceEnum() == RuleConfidence.LOW }.map { it.id } +
                legacyRules.filter { !it.confirmedByResearcher || it.clarityEnum() != ClarityLevel.CLEAR }.map { it.id }
            ).toSet()

        val valid = mutableListOf<ReviewSuggestion>()
        for (c in candidates) {
            var issue = AcademicIssueType.fromRaw(c.issueTypeRaw) ?: continue
            if (issue.dimension != dimension) continue

            val orig = c.originalText.trim()
            val prop = c.proposedText.trim()
            if (orig.isEmpty() || prop.isEmpty()) continue

            val targetSec = sectionsById[c.sectionId] ?: sections.firstOrNull { it.content.contains(orig) } ?: sections.firstOrNull()
            val secId = targetSec?.id.orEmpty()
            val paras = targetSec?.let { LanguageStyleReviewEngine.splitParagraphs(it.content) }.orEmpty()
            val exactIdx = targetSec?.content?.indexOf(orig) ?: -1
            val startOff = if (exactIdx >= 0) exactIdx else 0
            val endOff = if (exactIdx >= 0) exactIdx + orig.length else orig.length.coerceAtMost(targetSec?.content?.length ?: 200)
            val paraIdx = if (exactIdx >= 0) {
                paras.firstOrNull { exactIdx >= it.startOffset && exactIdx <= it.endOffset }?.paragraphIndex
                    ?: c.paragraphIndex.coerceAtLeast(0)
            } else {
                c.paragraphIndex.coerceAtLeast(0)
            }

            var linkedFn = c.linkedFootnoteId?.takeIf { it.isNotBlank() }
            var linkedPas = c.linkedPassageId?.takeIf { it.isNotBlank() && passagesById.containsKey(it) }
            val linkedRule = c.linkedGuideRuleId?.takeIf { it.isNotBlank() }

            // Enforce source-evidence guardrail in SCIENCE dimension
            if (dimension == ReviewDimension.SCIENCE && issue == AcademicIssueType.POSSIBLE_MISATTRIBUTION) {
                if (linkedPas == null) {
                    val fnObj = linkedFn?.let { footnotesById[it] }
                    val fallbackPassage = fnObj?.sourceId?.let { sid ->
                        passages.firstOrNull { it.sourceId == sid }
                    }
                    if (fallbackPassage != null) {
                        linkedPas = fallbackPassage.resolvedPassageId()
                    } else {
                        // Downgrade safely: cannot declare misattribution without passage!
                        issue = AcademicIssueType.UNVERIFIED_AGAINST_SOURCE
                    }
                }
            }

            // Enforce guide-rule existence & unverified downgrade in GUIDE_COMPLIANCE
            if (dimension == ReviewDimension.GUIDE_COMPLIANCE) {
                if (guideRuleIds.isNotEmpty() && (linkedRule == null || linkedRule !in guideRuleIds)) {
                    continue // Reject hallucinated rule not present in user's uploaded/approved guide rules
                }
                if (linkedRule != null && linkedRule in unapprovedGuideRuleIds) {
                    issue = AcademicIssueType.GUIDE_RULE_UNVERIFIED
                }
            }

            val severity = ReviewSeverity.entries.firstOrNull {
                it.name == c.severityRaw.trim().uppercase()
            } ?: ReviewSeverity.MODERATE

            val suggId = newSuggestionId()
            valid += ReviewSuggestion(
                id = suggId,
                suggestionId = suggId,
                userId = project.userId,
                projectId = project.id,
                sessionId = sessionId,
                dimension = dimension.name,
                scope = scope.name,
                targetRef = ReviewTargetRef(
                    sectionId = secId,
                    paragraphIndex = paraIdx.toLong(),
                    startOffset = startOff.toLong(),
                    endOffset = endOff.toLong()
                ),
                passageId = LanguageStyleReviewEngine.buildPassageId(secId, paraIdx, startOff, endOff),
                originalText = orig.take(20000),
                proposedText = prop.take(20000),
                issueType = issue.name,
                explanation = LanguageStyleReviewEngine.normalizeSingleSentenceArabic(
                    c.explanation.ifBlank { "ملاحظة استشارية في بُعد ${dimension.labelAr}." }
                ),
                severity = severity.name,
                status = SuggestionStatus.PENDING.name,
                linkedFootnoteId = linkedFn,
                linkedPassageId = linkedPas,
                linkedGuideRuleId = linkedRule,
                targetOutlineNodeId = c.targetOutlineNodeId?.takeIf { it.isNotBlank() }
            )
        }

        return LanguageReviewOutput(
            scope = scope,
            targetRef = buildDefaultTargetRef(scope, sections),
            language = LanguageStyleReviewEngine.LANGUAGE_AR,
            suggestions = valid.distinctBy {
                "${it.targetRef.sectionId}:${it.targetRef.paragraphIndex}:${it.issueType}:${it.originalText}"
            },
            aiInvoked = true,
            verificationNotice = "مراجعة أكاديمية استشارية (${dimension.labelAr} — ${scope.labelAr}) عبر النموذج الذكي — لا تُعدّ بديلاً عن قرار الباحث.",
            dimension = dimension
        )
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun resolveTargetSections(
        sections: List<DocumentSection>,
        scope: ReviewScope,
        targetSectionId: String?
    ): List<DocumentSection> = when (scope) {
        ReviewScope.SENTENCE, ReviewScope.PARAGRAPH, ReviewScope.SECTION -> {
            val chosen = targetSectionId?.let { tid -> sections.firstOrNull { it.id == tid } }
                ?: sections.firstOrNull()
            if (chosen != null) listOf(chosen) else emptyList()
        }
        ReviewScope.CHAPTER, ReviewScope.FULL_RESEARCH -> sections
    }

    private fun buildDefaultTargetRef(
        scope: ReviewScope,
        sections: List<DocumentSection>
    ): ReviewTargetRef {
        val sec = sections.firstOrNull() ?: return ReviewTargetRef()
        return ReviewTargetRef(
            sectionId = sec.id,
            paragraphIndex = 0L,
            startOffset = 0L,
            endOffset = if (scope == ReviewScope.FULL_RESEARCH && sections.size > 1) 0L else sec.content.length.toLong()
        )
    }

    private fun buildSuggestion(
        project: ResearchProject,
        sessionId: String,
        dimension: ReviewDimension,
        scope: ReviewScope,
        section: DocumentSection,
        paragraphIndex: Int,
        startOffset: Int,
        endOffset: Int,
        originalText: String,
        proposedText: String,
        issueType: AcademicIssueType,
        explanation: String,
        severity: ReviewSeverity,
        linkedFootnoteId: String? = null,
        linkedPassageId: String? = null,
        linkedGuideRuleId: String? = null,
        targetOutlineNodeId: String? = null
    ): ReviewSuggestion {
        val cleanStart = startOffset.coerceAtLeast(0)
        val cleanEnd = endOffset.coerceAtLeast(cleanStart)
        val suggId = newSuggestionId()
        return ReviewSuggestion(
            id = suggId,
            suggestionId = suggId,
            userId = project.userId,
            projectId = project.id,
            sessionId = sessionId,
            dimension = dimension.name,
            scope = scope.name,
            targetRef = ReviewTargetRef(
                sectionId = section.id,
                paragraphIndex = paragraphIndex.coerceAtLeast(0).toLong(),
                startOffset = cleanStart.toLong(),
                endOffset = cleanEnd.toLong()
            ),
            passageId = LanguageStyleReviewEngine.buildPassageId(
                section.id.ifBlank { "global" },
                paragraphIndex.coerceAtLeast(0),
                cleanStart,
                cleanEnd
            ),
            originalText = originalText.ifBlank { section.title.ifBlank { "النص" } }.take(20000),
            proposedText = proposedText.take(20000),
            issueType = issueType.name,
            explanation = LanguageStyleReviewEngine.normalizeSingleSentenceArabic(explanation),
            severity = severity.name,
            status = SuggestionStatus.PENDING.name,
            researcherEditedText = null,
            linkedFootnoteId = linkedFootnoteId,
            linkedPassageId = linkedPassageId,
            linkedGuideRuleId = linkedGuideRuleId,
            targetOutlineNodeId = targetOutlineNodeId
        )
    }

    private fun buildGuideSuggestion(
        project: ResearchProject,
        sessionId: String,
        scope: ReviewScope,
        anchorSection: DocumentSection?,
        originalText: String,
        proposedText: String,
        issueType: AcademicIssueType,
        explanation: String,
        severity: ReviewSeverity,
        guideRuleId: String,
        linkedFootnoteId: String? = null
    ): ReviewSuggestion {
        val secId = anchorSection?.id.orEmpty()
        val suggId = newSuggestionId()
        return ReviewSuggestion(
            id = suggId,
            suggestionId = suggId,
            userId = project.userId,
            projectId = project.id,
            sessionId = sessionId,
            dimension = ReviewDimension.GUIDE_COMPLIANCE.name,
            scope = scope.name,
            targetRef = ReviewTargetRef(
                sectionId = secId,
                paragraphIndex = 0L,
                startOffset = 0L,
                endOffset = 0L
            ),
            passageId = "guide_${guideRuleId.replace(NON_ALNUM_REGEX, "_").take(80)}",
            originalText = originalText.ifBlank { "دليل الجامعة" }.take(20000),
            proposedText = proposedText.take(20000),
            issueType = issueType.name,
            explanation = LanguageStyleReviewEngine.normalizeSingleSentenceArabic(explanation),
            severity = severity.name,
            status = SuggestionStatus.PENDING.name,
            linkedFootnoteId = linkedFootnoteId,
            linkedGuideRuleId = guideRuleId
        )
    }

    private fun extractSignificantTokens(text: String): Set<String> =
        AR_TOKEN_REGEX.findAll(text)
            .map { ArabicTextNormalizer.normalize(it.value) }
            .filter { it.length >= 3 && it !in STOPWORDS }
            .toSet()

    private fun extractWordsNorm(text: String): List<String> =
        AR_TOKEN_REGEX.findAll(text)
            .map { ArabicTextNormalizer.normalize(it.value) }
            .filter { it.length >= 2 }
            .toList()

    private fun countOccurrences(haystack: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var idx = 0
        var count = 0
        while (true) {
            val found = haystack.indexOf(needle, startIndex = idx)
            if (found < 0) break
            count++
            idx = found + needle.length
        }
        return count
    }

    private fun countWords(text: String): Long {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0L
        return trimmed.split(Regex("""\s+""")).size.toLong()
    }

    private fun newSessionId(): String =
        "sess_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    private fun newSuggestionId(): String =
        "sug_${UUID.randomUUID().toString().replace("-", "").take(12)}"
}
