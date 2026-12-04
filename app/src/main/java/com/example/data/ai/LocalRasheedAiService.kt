package com.example.data.ai

import android.content.Context
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.BibliographyResult
import com.example.domain.model.ComparativeAnalysisOutput
import com.example.domain.model.DocumentSection
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExternalSourceCandidate
import com.example.domain.model.ExternalUrlExtractionResult
import com.example.domain.model.ExtractedGuidePage
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.GapAnalysisResult
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.IslamicClaim
import com.example.domain.model.IslamicRetrievedHit
import com.example.domain.model.LanguageReviewOutput
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalClaim
import com.example.domain.model.LegalRetrievedHit
import com.example.domain.model.MethodologyProfile
import com.example.domain.model.OutlineNode
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.ResearchProject
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.UniversityGuideRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Local on-device AI engine stub backed by the bundled GGUF asset path (`models/model.gguf`).
 * Checks asset availability safely without crashing and reports a clear Arabic error message
 * because native `llama.cpp` JNI binaries are not linked in this build.
 */
class LocalRasheedAiService(context: Context) : RasheedAiService {

    private val appContext: Context = context.applicationContext ?: context

    private suspend fun <T> executeLocalInference(): Result<T> = withContext(Dispatchers.IO) {
        try {
            appContext.assets.open(BUNDLED_MODEL_ASSET_PATH).use {
                // Bundled GGUF model asset is readable; native llama.cpp inference is stubbed.
            }
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = STUB_LLAMA_REQUIRED_MESSAGE
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FileNotFoundException) {
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = MISSING_MODEL_MESSAGE,
                    cause = e
                )
            )
        } catch (e: IOException) {
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = MISSING_MODEL_MESSAGE,
                    cause = e
                )
            )
        } catch (e: Exception) {
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = STUB_LLAMA_REQUIRED_MESSAGE,
                    cause = e
                )
            )
        }
    }

    override suspend fun reviewProblematic(project: ResearchProject): Result<ProblematicReviewResult> =
        executeLocalInference()

    override suspend fun reviewParagraph(
        project: ResearchProject,
        sectionTitle: String,
        originalParagraph: String,
        mode: AiAssistanceMode
    ): Result<ParagraphSuggestionResult> = executeLocalInference()

    override suspend fun extractTextFromImage(
        imageBytes: ByteArray,
        mimeType: String,
        pageNumber: Int
    ): Result<String> = executeLocalInference()

    override suspend fun extractTextFromPdfDocument(
        pdfBytes: ByteArray
    ): Result<List<ExtractedGuidePage>> = executeLocalInference()

    override suspend fun extractGuideRules(
        project: ResearchProject,
        guideTitle: String,
        issuingInstitution: String,
        pages: List<ExtractedGuidePage>
    ): Result<GuideRuleExtractionResult> = executeLocalInference()

    override suspend fun extractSourceMetadata(
        project: ResearchProject,
        fileName: String,
        firstPagesText: String
    ): Result<ExtractedSourceMetadata> = executeLocalInference()

    override suspend fun analyzeResearchEvidence(
        project: ResearchProject,
        researchQuestion: String,
        evidencePassages: List<SourcePassage>
    ): Result<RagAnalysisResult> = executeLocalInference()

    override suspend fun analyzeTunisianLegalQuestion(
        project: ResearchProject,
        legalQuestion: String,
        legalHits: List<LegalRetrievedHit>,
        researcherNotes: List<LegalClaim>
    ): Result<LegalAnalysisResult> = executeLocalInference()

    override suspend fun analyzeIslamicResearchQuestion(
        project: ResearchProject,
        researchQuestion: String,
        islamicHits: List<IslamicRetrievedHit>,
        researcherNotes: List<IslamicClaim>
    ): Result<IslamicAnalysisResult> = executeLocalInference()

    override suspend fun analyzeResearchGaps(
        project: ResearchProject,
        query: String,
        analyzedStudies: List<PreviousStudyRecord>,
        analyzedPassages: List<SourcePassage>,
        minRequiredStudies: Int
    ): Result<GapAnalysisResult> = executeLocalInference()

    override suspend fun analyzeComparativeQuestion(
        project: ResearchProject,
        comparativeQuestion: String,
        legalSession: LegalAnalysisSession?,
        islamicSession: IslamicAnalysisSession?
    ): Result<ComparativeAnalysisOutput> = executeLocalInference()

    override suspend fun generateTextEmbedding(
        text: String,
        modelName: String
    ): Result<List<Double>> = executeLocalInference()

    override suspend fun reviewLanguageAndStyle(
        project: ResearchProject,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        targetSectionId: String?,
        targetParagraphIndex: Int,
        targetSentenceIndex: Int,
        requestedInstruction: String?
    ): Result<LanguageReviewOutput> = executeLocalInference()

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
    ): Result<LanguageReviewOutput> = executeLocalInference()

    override suspend fun searchExternalSources(
        query: String,
        tab: ExternalSearchTab
    ): Result<List<ExternalSourceCandidate>> = executeLocalInference()

    override suspend fun extractTextFromUrl(
        directUrl: String,
        engine: EngineAffiliation
    ): Result<ExternalUrlExtractionResult> = executeLocalInference()

    override suspend fun generateExploratoryAcademicDraft(
        project: ResearchProject,
        sectionTitle: String,
        promptOrKeywords: String
    ): Result<ExploratoryDraftResult> = executeLocalInference()

    companion object {
        const val BUNDLED_MODEL_ASSET_PATH = AIConfigManager.LOCAL_MODEL_ASSET_PATH
        const val STUB_LLAMA_REQUIRED_MESSAGE =
            "محرك النموذج المحلي يتطلب تفعيل مكتبة Llama.cpp الأصلية. يرجى مراجعة إعدادات البناء."
        const val MISSING_MODEL_MESSAGE =
            "تعذّر العثور على ملف النموذج المحلي المضمن (assets/models/model.gguf). محرك النموذج المحلي يتطلب تفعيل مكتبة Llama.cpp الأصلية. يرجى مراجعة إعدادات البناء."
    }
}
