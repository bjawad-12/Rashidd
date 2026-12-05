package com.example.data.ai

import com.example.domain.model.AcademicReviewEngine
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.BibliographyResult
import com.example.domain.model.DocumentSection
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExternalConnectorPolicy
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExternalSourceCandidate
import com.example.domain.model.ExternalUrlExtractionResult
import com.example.domain.model.ExtractedGuidePage
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.IslamicAppliedSource
import com.example.domain.model.IslamicClaim
import com.example.domain.model.IslamicClaimType
import com.example.domain.model.IslamicMissingEvidence
import com.example.domain.model.IslamicResearchEngine
import com.example.domain.model.IslamicRetrievedHit
import com.example.domain.model.IslamicUncertainty
import com.example.domain.model.LanguageReviewOutput
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.LegalAppliedSource
import com.example.domain.model.LegalClaim
import com.example.domain.model.LegalMissingEvidence
import com.example.domain.model.LegalRetrievedHit
import com.example.domain.model.LegalStatementKind
import com.example.domain.model.LegalUncertainty
import com.example.domain.model.LegalVerificationLevel
import com.example.domain.model.MadhhabPositionEntry
import com.example.domain.model.MethodologyProfile
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchProject
import com.example.domain.model.RetrievalClaim
import com.example.domain.model.RetrievalQuotation
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.UniversityGuideRule

class PlaceholderRasheedAiService : RasheedAiService {

    override val supportsTextEmbeddings: Boolean = false

    override val activeModelName: String = "placeholder"

    override suspend fun reviewProblematic(project: ResearchProject): Result<ProblematicReviewResult> {
        val titleText = project.title.ifBlank { "المشروع البحثي" }
        return Result.success(
            ProblematicReviewResult(
                alignmentAssessment = "[استجابة تجريبية] يتسق عنوان «$titleText» مبدئياً مع تخصص ${project.disciplineEnum().labelAr} ومستوى ${project.degreeEnum().labelAr}.",
                methodologyFit = "[استجابة تجريبية] المنهج الرئيسي المختار (${project.primaryMethodology}) ملائم للإطار العام، ويُوصى ببيان أدواته في المقدمة المنهجية.",
                keyRisksOrGaps = listOf(
                    "تحديد الإشكالية المركزية بصياغة استفهامية دقيقة قابلة للاختبار المنهجي.",
                    "حصر الإطارين الزمني والمكاني ومقارنة المصادر الأولية المعتمدة."
                ),
                suggestedRefinements = "[نموذج استرشادي تجريبي] حاول صياغة الإشكالية في سؤال رئيسي واحد تتفرع عنه أسئلة فرعية مرتبطة بمحاور الخطة.",
                verificationNotice = FIREBASE_REQUIRED_NOTICE
            )
        )
    }

    override suspend fun reviewParagraph(
        project: ResearchProject,
        sectionTitle: String,
        originalParagraph: String,
        mode: AiAssistanceMode
    ): Result<ParagraphSuggestionResult> {
        if (originalParagraph.isBlank()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "يرجى كتابة نص في المقطع قبل طلب المراجعة."
                )
            )
        }
        return Result.success(
            ParagraphSuggestionResult(
                originalText = originalParagraph,
                suggestedText = originalParagraph.trim(),
                rationale = "[استجابة تجريبية - ${mode.labelAr}] تم الحفاظ على النص الأصلي كما هو في وضع المعاينة المحلي لمبحث «$sectionTitle».",
                verificationNotice = FIREBASE_REQUIRED_NOTICE
            )
        )
    }

    override suspend fun extractTextFromImage(
        imageBytes: ByteArray,
        mimeType: String,
        pageNumber: Int
    ): Result<String> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "استخراج النص من الصور بالذكاء الاصطناعي يتطلب تفعيل Firebase (Firebase AI Logic)."
        )
    )

    override suspend fun extractTextFromPdfDocument(
        pdfBytes: ByteArray
    ): Result<List<ExtractedGuidePage>> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "قراءة ملفات PDF المصوّرة بالذكاء الاصطناعي تتطلب تفعيل Firebase (Firebase AI Logic)."
        )
    )

    override suspend fun extractGuideRules(
        project: ResearchProject,
        guideTitle: String,
        issuingInstitution: String,
        pages: List<ExtractedGuidePage>
    ): Result<GuideRuleExtractionResult> = Result.success(
        GuideRuleExtractionResult(
            rules = emptyList(),
            statusMessage = "تنبيه: استخراج القواعد تلقائياً بالذكاء الاصطناعي يتطلب تفعيل Firebase. يمكنك إضافة قواعد الدليل ومراجعتها يدوياً.",
            partialFailure = false
        )
    )

    override suspend fun extractSourceMetadata(
        project: ResearchProject,
        fileName: String,
        firstPagesText: String
    ): Result<ExtractedSourceMetadata> = Result.success(ExtractedSourceMetadata())

    override suspend fun analyzeResearchEvidence(
        project: ResearchProject,
        researchQuestion: String,
        evidencePassages: List<SourcePassage>
    ): Result<RagAnalysisResult> {
        if (evidencePassages.isEmpty()) {
            return Result.success(
                RagAnalysisResult(
                    analysisSummary = "${FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE}\n\n$FIREBASE_REQUIRED_NOTICE",
                    quotations = emptyList(),
                    claims = emptyList(),
                    hasSufficientEvidence = false,
                    verificationNotice = FIREBASE_REQUIRED_NOTICE
                )
            )
        }

        val quotations = evidencePassages.take(3).map { p ->
            RetrievalQuotation(
                passageId = p.resolvedPassageId(),
                sourceId = p.sourceId,
                documentTitle = p.documentTitle,
                pageNumber = p.pageNumber,
                excerpt = p.text.take(260)
            )
        }
        val first = evidencePassages.first()
        val claims = listOf(
            RetrievalClaim(
                claimText = "[نتيجة تجريبية] استناداً إلى المقطع المسترجع من «${first.documentTitle}» (ص ${first.pageNumber})، يرتبط السند المرفق مباشرة بالسؤال البحثي.",
                passageIds = listOf(first.resolvedPassageId()),
                confidence = RuleConfidence.MEDIUM.name
            )
        )
        return Result.success(
            RagAnalysisResult(
                analysisSummary = "[استجابة تجريبية للمعاينة] تم ربط ${evidencePassages.size} مقطع/مقاطع مسترجعة بسؤالك «$researchQuestion». يتطلب التحليل التفصيلي الفعلي تفعيل Firebase AI Logic.",
                quotations = quotations,
                claims = claims,
                hasSufficientEvidence = true,
                verificationNotice = FIREBASE_REQUIRED_NOTICE
            )
        )
    }

    override suspend fun analyzeTunisianLegalQuestion(
        project: ResearchProject,
        legalQuestion: String,
        legalHits: List<LegalRetrievedHit>,
        researcherNotes: List<LegalClaim>
    ): Result<LegalAnalysisResult> {
        if (legalHits.isEmpty()) {
            return Result.success(
                LegalAnalysisResult(
                    legalQuestion = legalQuestion,
                    appliedSources = emptyList(),
                    analysisNarrative = "${FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE}\n\n$FIREBASE_REQUIRED_NOTICE",
                    claims = researcherNotes,
                    uncertainties = listOf(
                        LegalUncertainty(
                            issue = "تفعيل Firebase مطلوب للتحليل الآلي",
                            reason = FIREBASE_REQUIRED_NOTICE
                        )
                    ),
                    missingEvidence = listOf(
                        LegalMissingEvidence(
                            issue = "لا توجد مقاطع قانونية مقبولة للمعاينة",
                            suggestion = "أضف أو اقبل مقاطع من المصادر القانونية في مكتبة المشروع."
                        )
                    ),
                    hasSufficientEvidence = false,
                    temporalDisclaimer = FIREBASE_REQUIRED_NOTICE
                )
            )
        }

        val applied = legalHits.take(5).map { lh ->
            LegalAppliedSource(
                passageId = lh.hit.passage.resolvedPassageId(),
                sourceId = lh.source.resolvedSourceId(),
                documentTitle = lh.source.title,
                pageNumber = lh.hit.passage.pageNumber,
                sourceClass = lh.legalSourceClass.name,
                temporalStatus = lh.temporalStatus.name,
                relevance = "مقطع مسترجع (${lh.legalSourceClass.labelAr})"
            )
        }
        val first = legalHits.first()
        val sampleClaim = LegalClaim(
            claimText = "[تحليل تجريبي] يشير المقطع المسترجع من «${first.source.title}» (${first.legalSourceClass.labelAr} - ${first.temporalStatus.labelAr}) إلى السند الأولي للسؤال المطروح.",
            statementKind = LegalStatementKind.AI_ANALYSIS.name,
            passageIds = listOf(first.hit.passage.resolvedPassageId()),
            supportingPassageIds = listOf(first.hit.passage.resolvedPassageId()),
            confidence = RuleConfidence.MEDIUM.name,
            verificationStatus = LegalVerificationLevel.PARTIALLY_VERIFIED.name
        )
        return Result.success(
            LegalAnalysisResult(
                legalQuestion = legalQuestion,
                appliedSources = applied,
                analysisNarrative = "[استجابة تجريبية للمعاينة] تم ترتيب ${legalHits.size} مقطعاً وفق هرمية المصادر القانونية التونسية. التحليل القانوني العميق عبر Gemini يتطلب تفعيل Firebase.",
                claims = listOf(sampleClaim) + researcherNotes,
                uncertainties = listOf(
                    LegalUncertainty(
                        issue = "وضع المعاينة المحلي",
                        reason = FIREBASE_REQUIRED_NOTICE
                    )
                ),
                missingEvidence = emptyList(),
                hasSufficientEvidence = true,
                temporalDisclaimer = FIREBASE_REQUIRED_NOTICE
            )
        )
    }

    override suspend fun analyzeIslamicResearchQuestion(
        project: ResearchProject,
        researchQuestion: String,
        islamicHits: List<IslamicRetrievedHit>,
        researcherNotes: List<IslamicClaim>
    ): Result<IslamicAnalysisResult> {
        if (islamicHits.isEmpty()) {
            return Result.success(
                IslamicAnalysisResult(
                    researchQuestion = researchQuestion,
                    appliedSources = emptyList(),
                    madhhabPositions = emptyList(),
                    disagreements = emptyList(),
                    analysisNarrative = "${FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE}\n\n$FIREBASE_REQUIRED_NOTICE",
                    claims = researcherNotes,
                    uncertainties = listOf(
                        IslamicUncertainty(
                            issue = "تفعيل Firebase مطلوب للتحليل الآلي",
                            reason = FIREBASE_REQUIRED_NOTICE
                        )
                    ),
                    missingEvidence = listOf(
                        IslamicMissingEvidence(
                            issue = "لا توجد نصوص شرعية مقبولة للمعاينة",
                            suggestion = "ارفع مصدراً شرعياً أو فهرس مقاطعه في مكتبة المشروع."
                        )
                    ),
                    hasSufficientEvidence = false,
                    heritageDisclaimer = FIREBASE_REQUIRED_NOTICE
                )
            )
        }

        val applied = islamicHits.take(5).map { ih ->
            IslamicAppliedSource(
                passageId = ih.hit.passage.resolvedPassageId(),
                sourceId = ih.source.resolvedSourceId(),
                documentTitle = ih.source.title,
                pageNumber = ih.displayPageNumber,
                pageDisplayLabel = ih.pageDisplayLabel,
                pageVerificationRequired = ih.heritageAssessment.requiresPageVerification,
                madhhab = ih.madhhab.name,
                authorSchool = ih.authorSchool?.name,
                workGenre = ih.workGenre.name,
                sourceLabel = ih.passageLabel.name,
                editionSummary = IslamicResearchEngine.formatEditionSummary(ih.source),
                relevance = "مقطع مسترجع (${ih.passageLabel.labelAr})"
            )
        }
        val first = islamicHits.first()
        val positions = listOf(
            MadhhabPositionEntry(
                madhhab = first.madhhab.name,
                scholarOrSource = first.source.author.ifBlank { first.source.title },
                positionText = "[عرض تجريبي] ${first.hit.passage.text.take(240)}",
                isScholarPersonalPosition = false,
                supportingPassageIds = listOf(first.hit.passage.resolvedPassageId())
            )
        )
        val sampleClaim = IslamicClaim(
            claimText = "[نتيجة تجريبية] نص مستخرج من «${first.source.title}» (${first.madhhab.labelAr} - ${first.passageLabel.labelAr}).",
            claimType = IslamicClaimType.AI_SYNTHESIS.name,
            madhhabAttribution = first.madhhab.name,
            passageIds = listOf(first.hit.passage.resolvedPassageId()),
            supportingPassageIds = listOf(first.hit.passage.resolvedPassageId()),
            confidence = RuleConfidence.MEDIUM.name
        )
        return Result.success(
            IslamicAnalysisResult(
                researchQuestion = researchQuestion,
                appliedSources = applied,
                madhhabPositions = positions,
                disagreements = emptyList(),
                analysisNarrative = "[استجابة تجريبية للمعاينة] تم جمع ${islamicHits.size} نصاً شرعياً للمسألة «$researchQuestion». التحرير التحليلي عبر Gemini يتطلب تفعيل Firebase.",
                claims = listOf(sampleClaim) + researcherNotes,
                uncertainties = listOf(
                    IslamicUncertainty(
                        issue = "وضع المعاينة المحلي",
                        reason = FIREBASE_REQUIRED_NOTICE
                    )
                ),
                missingEvidence = emptyList(),
                hasSufficientEvidence = true,
                heritageDisclaimer = FIREBASE_REQUIRED_NOTICE
            )
        )
    }

    override suspend fun reviewLanguageAndStyle(
        project: ResearchProject,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        targetSectionId: String?,
        targetParagraphIndex: Int,
        targetSentenceIndex: Int,
        requestedInstruction: String?
    ): Result<LanguageReviewOutput> = Result.success(
        LanguageStyleReviewEngine.analyzeOffline(
            project = project,
            scope = scope,
            sections = sections,
            targetSectionId = targetSectionId,
            targetParagraphIndex = targetParagraphIndex,
            targetSentenceIndex = targetSentenceIndex,
            requestedInstruction = requestedInstruction
        )
    )

    override suspend fun reviewAcademicDimension(
        project: ResearchProject,
        dimension: ReviewDimension,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        targetSectionId: String?,
        profile: MethodologyProfile,
        outlineNodes: List<OutlineNode>,
        footnotes: List<FootnoteRecord>,
        passages: List<SourcePassage>,
        sources: List<SourceRecord>,
        bibliography: BibliographyResult,
        extractedRules: List<ExtractedGuideRule>,
        legacyGuideRules: List<UniversityGuideRule>
    ): Result<LanguageReviewOutput> = Result.success(
        when (dimension) {
            ReviewDimension.LANGUAGE, ReviewDimension.STYLE -> LanguageStyleReviewEngine.analyzeOffline(
                project = project,
                scope = scope,
                sections = sections,
                targetSectionId = targetSectionId
            )
            ReviewDimension.METHODOLOGY -> AcademicReviewEngine.reviewMethodology(
                project = project,
                profile = profile,
                sections = sections,
                targetSectionId = targetSectionId,
                scope = scope
            )
            ReviewDimension.SCIENCE -> AcademicReviewEngine.reviewScience(
                project = project,
                sections = sections,
                targetSectionId = targetSectionId,
                footnotes = footnotes,
                passages = passages,
                sources = sources,
                scope = scope
            )
            ReviewDimension.TERMINOLOGY -> AcademicReviewEngine.reviewTerminology(
                project = project,
                profile = profile,
                sections = sections,
                targetSectionId = targetSectionId,
                sources = sources,
                passages = passages,
                scope = scope
            )
            ReviewDimension.STRUCTURE -> AcademicReviewEngine.reviewStructure(
                project = project,
                sections = sections,
                outlineNodes = outlineNodes,
                targetSectionId = targetSectionId,
                scope = scope
            )
            ReviewDimension.GUIDE_COMPLIANCE -> AcademicReviewEngine.reviewGuideCompliance(
                project = project,
                sections = sections,
                outlineNodes = outlineNodes,
                footnotes = footnotes,
                bibliography = bibliography,
                extractedRules = extractedRules,
                legacyGuideRules = legacyGuideRules,
                scope = scope
            )
        }
    )

    override suspend fun generateTextEmbedding(
        text: String,
        modelName: String
    ): Result<List<Double>> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "البحث الدلالي بالتضمينات يتطلب تفعيل Firebase (Firebase AI Logic). استخدم البحث النصي أو الكلمات المفتاحية."
        )
    )

    override suspend fun searchExternalSources(
        query: String,
        tab: ExternalSearchTab
    ): Result<List<ExternalSourceCandidate>> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "البحث في المصادر الخارجية المقيّد بالنطاق (${tab.siteOperatorClause}) يتطلب تفعيل Firebase (Firebase AI Logic)."
        )
    )

    override suspend fun extractTextFromUrl(
        directUrl: String,
        engine: EngineAffiliation
    ): Result<ExternalUrlExtractionResult> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = ExternalConnectorPolicy.URL_READ_ERROR_AR
        )
    )

    override suspend fun generateExploratoryAcademicDraft(
        project: ResearchProject,
        sectionTitle: String,
        promptOrKeywords: String
    ): Result<ExploratoryDraftResult> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "توليد المسودة الاستكشافية بالبحث الأكاديمي (Google Search Grounding) يتطلب تفعيل Firebase أو مفتاح Gemini REST في الإعدادات."
        )
    )

    companion object {
        const val FIREBASE_REQUIRED_NOTICE =
            "تنبيه: ميزات الذكاء الاصطناعي (Gemini) تتطلب تفعيل Firebase. الرد المعروض هنا استرشادي تجريبي."
    }
}
