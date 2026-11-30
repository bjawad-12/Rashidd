package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class ComparativeTermMapping(
    val legalTerm: String = "",
    val islamicTerm: String = "",
    val scopeDifference: String = "",
    val projectionWarning: String = ""
)

@Keep
@IgnoreExtraProperties
data class ComparativePoint(
    val title: String = "",
    val legalPositionSummary: String = "",
    val islamicPositionSummary: String = "",
    val divergenceCause: String? = null,
    val legalPassageIds: List<String> = emptyList(),
    val islamicPassageIds: List<String> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class ComparativeAnalysisSession(
    @DocumentId val id: String = "",
    val comparisonId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val comparativeQuestion: String = "",
    val legalSubQuestion: String = "",
    val islamicSubQuestion: String = "",
    val legalAnalysisId: String = "",
    val islamicAnalysisId: String = "",
    val legalSourceSummary: String = "",
    val islamicSourceSummary: String = "",
    val terminologyMappings: List<ComparativeTermMapping> = emptyList(),
    val pointsOfAgreement: List<ComparativePoint> = emptyList(),
    val pointsOfDifference: List<ComparativePoint> = emptyList(),
    val comparativeSynthesis: String = "",
    val methodologicalWarnings: List<String> = emptyList(),
    val hasSufficientEvidence: Boolean = false,
    val researcherConclusion: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedComparisonId(): String = comparisonId.ifBlank { id }
}

data class ComparativeOrchestrationReadiness(
    val ready: Boolean,
    val hasLegalAnalysis: Boolean,
    val hasIslamicAnalysis: Boolean,
    val reasonAr: String? = null
)

data class ComparativeAnalysisOutput(
    val comparativeQuestion: String,
    val legalAnalysisId: String,
    val islamicAnalysisId: String,
    val legalSourceSummary: String,
    val islamicSourceSummary: String,
    val terminologyMappings: List<ComparativeTermMapping>,
    val pointsOfAgreement: List<ComparativePoint>,
    val pointsOfDifference: List<ComparativePoint>,
    val comparativeSynthesis: String,
    val methodologicalWarnings: List<String>,
    val hasSufficientEvidence: Boolean
)

/**
 * Third-layer orchestration & validation engine for Comparative Research (الباب السادس عشر).
 *
 * Strictly delegates Tunisian Law analysis to TunisianLegalEngine outputs and Islamic Sciences
 * analysis to IslamicResearchEngine outputs without merging their domain models.
 */
object ComparativeResearchEngine {

    const val ANTI_PROJECTION_NOTICE =
        "ضابط عدم الإسقاط الاصطلاحي: لا يُحمل المصطلح التشريعي التونسي المعاصر على المصطلح الفقهي التراثي أو العكس إلا ببيان الفروق المفهومية ونطاق الإعمال في كل منظومة."

    const val BOTH_SIDES_REQUIRED_MESSAGE =
        "لا يمكن إجراء التركيب المقارن قبل تحليل الشق القانوني التونسي والشق الشرعي الإسلامي كلٍّ على حدة أولاً."

    fun checkOrchestrationReadiness(
        legalSession: LegalAnalysisSession?,
        islamicSession: IslamicAnalysisSession?
    ): ComparativeOrchestrationReadiness {
        val hasLegal = legalSession != null &&
            legalSession.resolvedAnalysisId().isNotBlank() &&
            legalSession.legalQuestion.isNotBlank()
        val hasIslamic = islamicSession != null &&
            islamicSession.resolvedAnalysisId().isNotBlank() &&
            islamicSession.researchQuestion.isNotBlank()

        val reason = when {
            !hasLegal && !hasIslamic ->
                "يُشترط تنفيذ وحفظ التحليل القانوني التونسي والتحليل الشرعي كلٍّ على حدة قبل المقارنة."
            !hasLegal ->
                "الشق القانوني التونسي غير محلل بعد: يرجى تشغيل محرك القانون التونسي أو اختيار جلسة تحليل قانوني محفوظة أولاً."
            !hasIslamic ->
                "الشق الشرعي الإسلامي غير محلل بعد: يرجى تشغيل محرك العلوم الإسلامية أو اختيار جلسة تحليل شرعي محفوظة أولاً."
            else -> null
        }

        return ComparativeOrchestrationReadiness(
            ready = hasLegal && hasIslamic,
            hasLegalAnalysis = hasLegal,
            hasIslamicAnalysis = hasIslamic,
            reasonAr = reason
        )
    }

    fun collectGroundedLegalPassageIds(legalSession: LegalAnalysisSession): Set<String> {
        return buildSet {
            legalSession.appliedSources.forEach { src ->
                if (src.passageId.isNotBlank()) add(src.passageId.trim())
            }
            legalSession.claims.forEach { claim ->
                claim.passageIds.forEach { if (it.isNotBlank()) add(it.trim()) }
                claim.supportingPassageIds.forEach { if (it.isNotBlank()) add(it.trim()) }
            }
            legalSession.acceptedPassageIds.forEach { if (it.isNotBlank()) add(it.trim()) }
        }
    }

    fun collectGroundedIslamicPassageIds(islamicSession: IslamicAnalysisSession): Set<String> {
        return buildSet {
            islamicSession.appliedSources.forEach { src ->
                if (src.passageId.isNotBlank()) add(src.passageId.trim())
            }
            islamicSession.madhhabPositions.forEach { pos ->
                pos.supportingPassageIds.forEach { if (it.isNotBlank()) add(it.trim()) }
            }
            islamicSession.disagreements.forEach { dis ->
                dis.passageIds.forEach { if (it.isNotBlank()) add(it.trim()) }
            }
            islamicSession.claims.forEach { claim ->
                claim.passageIds.forEach { if (it.isNotBlank()) add(it.trim()) }
                claim.supportingPassageIds.forEach { if (it.isNotBlank()) add(it.trim()) }
            }
            islamicSession.acceptedPassageIds.forEach { if (it.isNotBlank()) add(it.trim()) }
        }
    }

    fun buildLegalSourceSummary(legalSession: LegalAnalysisSession): String {
        if (legalSession.appliedSources.isEmpty()) {
            return "تحليل قانوني تونسي (${legalSession.legalQuestion.take(120)}) — لا توجد مقاطع مطبقة محفوظة."
        }
        val grouped = legalSession.appliedSources
            .distinctBy { it.passageId.ifBlank { "${it.sourceId}_${it.pageNumber}" } }
            .sortedBy { it.sourceClassEnum()?.priorityTier ?: Int.MAX_VALUE }
        val preview = grouped.take(4).joinToString("؛ ") { src ->
            val clsLabel = src.sourceClassEnum()?.labelAr ?: src.sourceClass
            val statusLabel = src.temporalStatusEnum().labelAr
            "${src.documentTitle} ($clsLabel - $statusLabel، ص ${src.pageNumber})"
        }
        val extra = if (grouped.size > 4) " (+${grouped.size - 4} مصادر أخرى)" else ""
        return "مصادر المحور القانوني التونسي: $preview$extra"
    }

    fun buildIslamicSourceSummary(islamicSession: IslamicAnalysisSession): String {
        if (islamicSession.appliedSources.isEmpty()) {
            return "تحليل شرعي (${islamicSession.researchQuestion.take(120)}) — لا توجد مقاطع مطبقة محفوظة."
        }
        val grouped = islamicSession.appliedSources
            .distinctBy { it.passageId.ifBlank { "${it.sourceId}_${it.pageDisplayLabel}" } }
        val preview = grouped.take(4).joinToString("؛ ") { src ->
            val madhhabLabel = IslamicMadhhab.fromRaw(src.madhhab)?.labelAr ?: src.madhhab
            val layerLabel = IslamicPassageLabel.fromRaw(src.sourceLabel).labelAr
            val pageStr = src.pageNumber?.let { "ص $it" } ?: "ترقيم يحتاج تحقق طبعة"
            "${src.documentTitle} ($madhhabLabel - $layerLabel، $pageStr)"
        }
        val extra = if (grouped.size > 4) " (+${grouped.size - 4} مصادر أخرى)" else ""
        return "مصادر المحور الشرعي: $preview$extra"
    }

    fun collectMethodologicalWarnings(
        legalSession: LegalAnalysisSession,
        islamicSession: IslamicAnalysisSession,
        modelWarnings: List<String> = emptyList()
    ): List<String> {
        val warnings = linkedSetOf<String>()
        warnings.add(ANTI_PROJECTION_NOTICE)

        val unconfirmedLegalCount = legalSession.appliedSources.count {
            it.temporalStatusEnum() == LegalTemporalStatus.UNKNOWN ||
                it.temporalStatusEnum() == LegalTemporalStatus.REPEALED ||
                it.temporalStatusEnum() == LegalTemporalStatus.AMENDED
        }
        if (unconfirmedLegalCount > 0) {
            warnings.add(
                "تحفظ زمني من المحور القانوني: توجد $unconfirmedLegalCount إحالة(إحالات) بحالة زمنية UNKNOWN أو معدلة أو ملغاة — يُراعى أثر ذلك قبل المقارنة المعيارية."
            )
        }
        legalSession.uncertainties.forEach { u ->
            if (u.issue.isNotBlank() || u.reason.isNotBlank()) {
                warnings.add("تنبيه المحور القانوني — ${u.issue}: ${u.reason}".trim(' ', '—', ':'))
            }
        }

        val pageVerifCount = islamicSession.appliedSources.count { it.pageVerificationRequired }
        if (pageVerifCount > 0) {
            warnings.add(
                "تحفظ توثيقي من المحور الشرعي: توجد $pageVerifCount إحالة(إحالات) بنظام ترقيم غير محدد (${IslamicResearchEngine.PAGE_VERIFICATION_FLAG})."
            )
        }
        if (islamicSession.disagreements.isNotEmpty()) {
            warnings.add(
                "تنوع المذاهب والأقوال: رصد المحور الشرعي ${islamicSession.disagreements.size} موضع(مواضع) خلاف فقهي؛ تجنّب اختزال الفقه الإسلامي في قول واحد عند المقارنة بالقانون التونسي."
            )
        }
        islamicSession.uncertainties.forEach { u ->
            if (u.issue.contains("تأكيد المذهب") || u.issue.contains("رقم الصفحة") || u.issue.contains("تحفظ")) {
                warnings.add("تنبيه المحور الشرعي — ${u.issue}: ${u.reason}".trim(' ', '—', ':'))
            }
        }

        if (!legalSession.hasSufficientEvidence || !islamicSession.hasSufficientEvidence) {
            warnings.add(
                "نقص الأدلة في أحد المحورين: أحد التحليلين المستقلين لم يبلغ كفاية الأدلة، لذا تبقى نتائج المقارنة أولية وقابلة للمراجعة."
            )
        }

        modelWarnings.forEach { w ->
            val clean = w.trim()
            if (clean.isNotEmpty()) warnings.add(clean.take(600))
        }
        return warnings.take(25).toList()
    }

    fun sanitizeComparativeResult(
        comparativeQuestion: String,
        legalSession: LegalAnalysisSession,
        islamicSession: IslamicAnalysisSession,
        rawMappings: List<ComparativeTermMapping>,
        rawAgreements: List<ComparativePoint>,
        rawDifferences: List<ComparativePoint>,
        rawSynthesis: String,
        rawWarnings: List<String>,
        hasSufficientEvidenceFlag: Boolean
    ): ComparativeAnalysisOutput {
        val validLegalIds = collectGroundedLegalPassageIds(legalSession)
        val validIslamicIds = collectGroundedIslamicPassageIds(islamicSession)

        val cleanMappings = rawMappings.mapNotNull { m ->
            val legalTerm = m.legalTerm.trim().take(200)
            val islamicTerm = m.islamicTerm.trim().take(200)
            if (legalTerm.isEmpty() && islamicTerm.isEmpty()) return@mapNotNull null
            val scopeDiff = m.scopeDifference.trim().take(1000)
                .ifEmpty { "يُبحث مدى التطابق الوظيفي مع مراعاة اختلاف البناء المفاهيمي بين المنظومتين." }
            val warn = m.projectionWarning.trim().take(600)
                .ifEmpty { "تحذير منهجي: لا يُسقط المفهوم القانوني الوضعي على المصطلح الفقهي دون تمحيص." }
            ComparativeTermMapping(
                legalTerm = legalTerm,
                islamicTerm = islamicTerm,
                scopeDifference = scopeDiff,
                projectionWarning = warn
            )
        }.take(20)

        fun sanitizePoints(points: List<ComparativePoint>): List<ComparativePoint> =
            points.mapNotNull { pt ->
                val title = pt.title.trim().take(300)
                val legSummary = pt.legalPositionSummary.trim().take(1200)
                val islSummary = pt.islamicPositionSummary.trim().take(1200)
                if (title.isEmpty() && legSummary.isEmpty() && islSummary.isEmpty()) return@mapNotNull null
                val groundedLegal = pt.legalPassageIds.map { it.trim() }.filter { it in validLegalIds }.distinct()
                val groundedIslamic = pt.islamicPassageIds.map { it.trim() }.filter { it in validIslamicIds }.distinct()
                ComparativePoint(
                    title = title.ifEmpty { "نقطة مقارنة" },
                    legalPositionSummary = legSummary,
                    islamicPositionSummary = islSummary,
                    divergenceCause = pt.divergenceCause?.trim()?.takeIf { it.isNotEmpty() }?.take(800),
                    legalPassageIds = groundedLegal,
                    islamicPassageIds = groundedIslamic
                )
            }.take(20)

        val cleanAgreements = sanitizePoints(rawAgreements)
        val cleanDifferences = sanitizePoints(rawDifferences)

        val warnings = collectMethodologicalWarnings(
            legalSession = legalSession,
            islamicSession = islamicSession,
            modelWarnings = rawWarnings
        )

        val bothHaveEvidence = legalSession.hasSufficientEvidence && islamicSession.hasSufficientEvidence
        val anyGroundedPoint = (cleanAgreements + cleanDifferences).any {
            it.legalPassageIds.isNotEmpty() || it.islamicPassageIds.isNotEmpty()
        }
        val sufficient = hasSufficientEvidenceFlag &&
            (bothHaveEvidence || anyGroundedPoint || (legalSession.appliedSources.isNotEmpty() && islamicSession.appliedSources.isNotEmpty()))

        val synthesisText = rawSynthesis.trim().take(12000).ifBlank {
            "تعذّر صياغة تركيب مقارن مكتمل؛ يرجى مراجعة نتائج المحور القانوني التونسي والمحور الشرعي المستقلين."
        }

        return ComparativeAnalysisOutput(
            comparativeQuestion = comparativeQuestion.trim(),
            legalAnalysisId = legalSession.resolvedAnalysisId(),
            islamicAnalysisId = islamicSession.resolvedAnalysisId(),
            legalSourceSummary = buildLegalSourceSummary(legalSession),
            islamicSourceSummary = buildIslamicSourceSummary(islamicSession),
            terminologyMappings = cleanMappings,
            pointsOfAgreement = cleanAgreements,
            pointsOfDifference = cleanDifferences,
            comparativeSynthesis = synthesisText,
            methodologicalWarnings = warnings,
            hasSufficientEvidence = sufficient
        )
    }
}
