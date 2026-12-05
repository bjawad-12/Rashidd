package com.example.data.ai

import android.util.Log
import com.example.domain.model.AcademicIssueType
import com.example.domain.model.AcademicReviewEngine
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.ArabicTextNormalizer
import com.example.domain.model.BibliographyResult
import com.example.domain.model.CitationStyle
import com.example.domain.model.ComparativeAnalysisOutput
import com.example.domain.model.ComparativePoint
import com.example.domain.model.ComparativeResearchEngine
import com.example.domain.model.ComparativeTermMapping
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExternalConnectorPolicy
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExternalSourceCandidate
import com.example.domain.model.ExternalUrlExtractionResult
import com.example.domain.model.ExtractedGuidePage
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.GapAnalysisResult
import com.example.domain.model.HeritageNumberingSystem
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.IslamicAppliedSource
import com.example.domain.model.IslamicClaim
import com.example.domain.model.IslamicClaimType
import com.example.domain.model.IslamicDisagreement
import com.example.domain.model.IslamicMadhhab
import com.example.domain.model.IslamicMissingEvidence
import com.example.domain.model.IslamicPassageLabel
import com.example.domain.model.IslamicResearchEngine
import com.example.domain.model.IslamicRetrievedHit
import com.example.domain.model.IslamicUncertainty
import com.example.domain.model.IslamicWorkGenre
import com.example.domain.model.LanguageIssueType
import com.example.domain.model.LanguageReviewOutput
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalAppliedSource
import com.example.domain.model.LegalClaim
import com.example.domain.model.LegalMissingEvidence
import com.example.domain.model.LegalRetrievedHit
import com.example.domain.model.LegalSourceClass
import com.example.domain.model.LegalStatementKind
import com.example.domain.model.LegalTemporalStatus
import com.example.domain.model.LegalUncertainty
import com.example.domain.model.LegalVerificationLevel
import com.example.domain.model.MadhhabPositionEntry
import com.example.domain.model.MethodologyProfile
import com.example.domain.model.OutlineNode
import com.example.domain.model.PreviousStudiesEngine
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.RawLanguageSuggestionCandidate
import com.example.domain.model.ResearchGapHypothesis
import com.example.domain.model.ResearchProject
import com.example.domain.model.RetrievalClaim
import com.example.domain.model.RetrievalQuotation
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSeverity
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.TunisianLegalEngine
import com.example.domain.model.UniversityGuideRule
import com.example.domain.model.toMethodologyProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.UrlRetrievalStatus
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import java.util.concurrent.TimeoutException

data class ProblematicReviewResult(
    val alignmentAssessment: String,
    val methodologyFit: String,
    val keyRisksOrGaps: List<String>,
    val suggestedRefinements: String,
    val verificationNotice: String
)

data class ParagraphSuggestionResult(
    val originalText: String,
    val suggestedText: String,
    val rationale: String,
    val verificationNotice: String
)

enum class AiErrorCategory {
    TRANSIENT_OVERLOAD,
    NETWORK_FAILURE,
    QUOTA_EXCEEDED,
    OTHER
}

class RasheedAiException(
    val category: AiErrorCategory,
    val userMessage: String,
    cause: Throwable? = null
) : Exception(userMessage, cause)

data class ExtractedRuleCandidate(
    val ruleText: String,
    val category: ExtractedRuleCategory,
    val sourcePage: Int,
    val sourceExcerpt: String,
    val confidence: RuleConfidence
)

data class GuideRuleExtractionResult(
    val rules: List<ExtractedRuleCandidate>,
    val statusMessage: String? = null,
    val partialFailure: Boolean = false
)

data class ExtractedSourceMetadata(
    val title: String? = null,
    val author: String? = null,
    val publisher: String? = null,
    val publicationPlace: String? = null,
    val publicationYear: String? = null,
    val edition: String? = null,
    val volume: String? = null,
    val sourceCategory: SourceCategory? = null,
    val language: String? = null,
    val subject: String? = null
)

data class RagAnalysisResult(
    val analysisSummary: String,
    val quotations: List<RetrievalQuotation> = emptyList(),
    val claims: List<RetrievalClaim> = emptyList(),
    val hasSufficientEvidence: Boolean = false,
    val verificationNotice: String = ""
)

data class LegalAnalysisResult(
    val legalQuestion: String,
    val appliedSources: List<LegalAppliedSource> = emptyList(),
    val analysisNarrative: String,
    val claims: List<LegalClaim> = emptyList(),
    val uncertainties: List<LegalUncertainty> = emptyList(),
    val missingEvidence: List<LegalMissingEvidence> = emptyList(),
    val hasSufficientEvidence: Boolean = false,
    val temporalDisclaimer: String = ""
)

data class IslamicAnalysisResult(
    val researchQuestion: String,
    val appliedSources: List<IslamicAppliedSource> = emptyList(),
    val madhhabPositions: List<MadhhabPositionEntry> = emptyList(),
    val disagreements: List<IslamicDisagreement> = emptyList(),
    val analysisNarrative: String,
    val claims: List<IslamicClaim> = emptyList(),
    val uncertainties: List<IslamicUncertainty> = emptyList(),
    val missingEvidence: List<IslamicMissingEvidence> = emptyList(),
    val hasSufficientEvidence: Boolean = false,
    val heritageDisclaimer: String = ""
)

data class ExploratoryDraftCitation(
    val title: String,
    val url: String
)

data class ExploratoryDraftResult(
    val sectionTitle: String,
    val userPrompt: String,
    val draftText: String,
    val citations: List<ExploratoryDraftCitation> = emptyList()
)

interface RasheedAiService {
    val supportsTextEmbeddings: Boolean
        get() = false

    val activeModelName: String
        get() = "unknown"

    val semanticFallbackMessage: String
        get() = DEFAULT_SEMANTIC_FALLBACK_MESSAGE

    suspend fun reviewProblematic(project: ResearchProject): Result<ProblematicReviewResult>
    suspend fun reviewParagraph(
        project: ResearchProject,
        sectionTitle: String,
        originalParagraph: String,
        mode: AiAssistanceMode
    ): Result<ParagraphSuggestionResult>

    suspend fun extractTextFromImage(
        imageBytes: ByteArray,
        mimeType: String,
        pageNumber: Int = 1
    ): Result<String> = Result.failure(UnsupportedOperationException("Multimodal OCR is not configured."))

    suspend fun extractTextFromPdfDocument(
        pdfBytes: ByteArray
    ): Result<List<ExtractedGuidePage>> = Result.failure(UnsupportedOperationException("PDF multimodal OCR is not configured."))

    suspend fun extractGuideRules(
        project: ResearchProject,
        guideTitle: String,
        issuingInstitution: String,
        pages: List<ExtractedGuidePage>
    ): Result<GuideRuleExtractionResult> = Result.failure(UnsupportedOperationException("Guide rule extraction is not configured."))

    suspend fun extractSourceMetadata(
        project: ResearchProject,
        fileName: String,
        firstPagesText: String
    ): Result<ExtractedSourceMetadata> = Result.failure(UnsupportedOperationException("Source metadata extraction is not configured."))

    suspend fun analyzeResearchEvidence(
        project: ResearchProject,
        researchQuestion: String,
        evidencePassages: List<SourcePassage>
    ): Result<RagAnalysisResult> = Result.failure(UnsupportedOperationException("RAG analysis is not configured."))

    suspend fun analyzeTunisianLegalQuestion(
        project: ResearchProject,
        legalQuestion: String,
        legalHits: List<LegalRetrievedHit>,
        researcherNotes: List<LegalClaim> = emptyList()
    ): Result<LegalAnalysisResult> = Result.failure(UnsupportedOperationException("Tunisian legal analysis is not configured."))

    suspend fun analyzeIslamicResearchQuestion(
        project: ResearchProject,
        researchQuestion: String,
        islamicHits: List<IslamicRetrievedHit>,
        researcherNotes: List<IslamicClaim> = emptyList()
    ): Result<IslamicAnalysisResult> = Result.failure(UnsupportedOperationException("Islamic research analysis is not configured."))

    suspend fun analyzeResearchGaps(
        project: ResearchProject,
        query: String,
        analyzedStudies: List<PreviousStudyRecord>,
        analyzedPassages: List<SourcePassage>,
        minRequiredStudies: Int = PreviousStudiesEngine.DEFAULT_MIN_FULLTEXT_STUDIES
    ): Result<GapAnalysisResult> = Result.failure(UnsupportedOperationException("Research gap analysis is not configured."))

    suspend fun analyzeComparativeQuestion(
        project: ResearchProject,
        comparativeQuestion: String,
        legalSession: LegalAnalysisSession?,
        islamicSession: IslamicAnalysisSession?
    ): Result<ComparativeAnalysisOutput> = Result.failure(UnsupportedOperationException("Comparative analysis is not configured."))

    suspend fun generateTextEmbedding(
        text: String,
        modelName: String = FirebaseRasheedAiService.EMBEDDING_MODEL_NAME
    ): Result<List<Double>> = Result.failure(UnsupportedOperationException("Text embeddings require real Firebase AI runtime."))

    suspend fun reviewLanguageAndStyle(
        project: ResearchProject,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        targetSectionId: String? = null,
        targetParagraphIndex: Int = 0,
        targetSentenceIndex: Int = 0,
        requestedInstruction: String? = null
    ): Result<LanguageReviewOutput> = Result.failure(UnsupportedOperationException("Language and style review is not configured."))

    suspend fun reviewAcademicDimension(
        project: ResearchProject,
        dimension: ReviewDimension,
        scope: ReviewScope,
        sections: List<DocumentSection>,
        targetSectionId: String? = null,
        profile: MethodologyProfile = project.toMethodologyProfile(),
        outlineNodes: List<OutlineNode> = emptyList(),
        footnotes: List<FootnoteRecord> = emptyList(),
        passages: List<SourcePassage> = emptyList(),
        sources: List<SourceRecord> = emptyList(),
        bibliography: BibliographyResult = BibliographyResult(emptyList(), CitationStyle.FOOTNOTE_CLASSIC),
        extractedRules: List<ExtractedGuideRule> = emptyList(),
        legacyGuideRules: List<UniversityGuideRule> = emptyList()
    ): Result<LanguageReviewOutput> = Result.failure(UnsupportedOperationException("Academic review Part B is not configured."))

    suspend fun searchExternalSources(
        query: String,
        tab: ExternalSearchTab
    ): Result<List<ExternalSourceCandidate>> = Result.failure(UnsupportedOperationException("External source search is not configured."))

    suspend fun extractTextFromUrl(
        directUrl: String,
        engine: EngineAffiliation = EngineAffiliation.ENGINE_NEUTRAL
    ): Result<ExternalUrlExtractionResult> = Result.failure(UnsupportedOperationException("External URL extraction is not configured."))

    suspend fun generateExploratoryAcademicDraft(
        project: ResearchProject,
        sectionTitle: String,
        promptOrKeywords: String
    ): Result<ExploratoryDraftResult> = Result.failure(UnsupportedOperationException("Exploratory academic draft is not configured."))

    companion object {
        const val DEFAULT_SEMANTIC_FALLBACK_MESSAGE =
            "البحث الدلالي غير متاح حالياً، تم التحويل للبحث بالكلمات المفتاحية."
    }
}

class FirebaseRasheedAiService internal constructor(
    private val problematicInvoker: (suspend (String) -> String?)? = null,
    private val paragraphInvoker: (suspend (String) -> String?)? = null,
    private val imageOcrInvoker: (suspend (ByteArray, String, Int) -> String?)? = null,
    private val pdfOcrInvoker: (suspend (ByteArray) -> String?)? = null,
    private val guideRulesInvoker: (suspend (String) -> String?)? = null,
    private val sourceMetadataInvoker: (suspend (String) -> String?)? = null,
    private val ragInvoker: (suspend (String) -> String?)? = null,
    private val embeddingInvoker: (suspend (String, String) -> List<Double>?)? = null,
    private val legalAnalysisInvoker: (suspend (String) -> String?)? = null,
    private val islamicAnalysisInvoker: (suspend (String) -> String?)? = null,
    private val gapAnalysisInvoker: (suspend (String) -> String?)? = null,
    private val comparativeAnalysisInvoker: (suspend (String) -> String?)? = null,
    private val languageReviewInvoker: (suspend (String) -> String?)? = null,
    private val academicReviewInvoker: (suspend (String) -> String?)? = null,
    private val externalSearchInvoker: (suspend (String) -> String?)? = null,
    private val urlContextInvoker: (suspend (String) -> String?)? = null,
    private val exploratoryDraftInvoker: (suspend (String) -> String?)? = null,
    private val requestTimeoutMs: Long = REQUEST_TIMEOUT_MS,
    private val retryBackoffMs: List<Long> = RETRY_BACKOFF_MS,
    private val externalSearchRetryBackoffMs: List<Long> = EXTERNAL_SEARCH_RETRY_BACKOFF_MS,
    private val delayFn: suspend (Long) -> Unit = { delay(it) }
) : RasheedAiService {

    override val supportsTextEmbeddings: Boolean
        get() = embeddingInvoker != null

    override val activeModelName: String
        get() = MODEL_NAME

    constructor() : this(
        problematicInvoker = null,
        paragraphInvoker = null,
        imageOcrInvoker = null,
        pdfOcrInvoker = null,
        guideRulesInvoker = null,
        sourceMetadataInvoker = null,
        ragInvoker = null,
        embeddingInvoker = null,
        legalAnalysisInvoker = null,
        islamicAnalysisInvoker = null,
        gapAnalysisInvoker = null,
        comparativeAnalysisInvoker = null,
        languageReviewInvoker = null,
        academicReviewInvoker = null,
        externalSearchInvoker = null,
        urlContextInvoker = null,
        exploratoryDraftInvoker = null,
        requestTimeoutMs = REQUEST_TIMEOUT_MS,
        retryBackoffMs = RETRY_BACKOFF_MS,
        externalSearchRetryBackoffMs = EXTERNAL_SEARCH_RETRY_BACKOFF_MS,
        delayFn = { delay(it) }
    )

    private val problematicSchema = Schema.obj(
        properties = mapOf(
            "alignmentAssessment" to Schema.string(
                description = "تقييم أولي لوضوح الإشكالية وصلتها بعنوان البحث والدرجة العلمية"
            ),
            "methodologyFit" to Schema.string(
                description = "تقييم ملاءمة المنهج المختار للتخصص (القانون / الشريعة / الدراسات المقارنة)"
            ),
            "keyRisksOrGaps" to Schema.array(
                items = Schema.string(),
                description = "أبرز الملاحظات المنهجية أو المخاطر البحثية المحتملة"
            ),
            "suggestedRefinements" to Schema.string(
                description = "صياغة أو توجيهات مقترحة لتحسين الإشكالية مع ترك القرار للباحث"
            ),
            "verificationNotice" to Schema.string(
                description = "بيان حدود التحقق وأن الذكاء الاصطناعي لا يصدر حكماً قطعياً بجدة الموضوع أو صحة المراجع غير المتاحة"
            )
        )
    )

    private val paragraphSchema = Schema.obj(
        properties = mapOf(
            "suggestedText" to Schema.string(
                description = "النص المقترح بعد المراجعة العلمية واللغوية دون اختلاق أي نصوص قانونية أو أحكام قضائية أو مراجع"
            ),
            "rationale" to Schema.string(
                description = "بيان سبب التعديل المقترح من حيث التركيب اللغوي أو التسلسل المنطقي أو الانضباط الاصطلاحي"
            ),
            "verificationNotice" to Schema.string(
                description = "تنبيه حول أي ادعاءات أو إحالات تحتاج تحقق الباحث من المصادر المعتمدة"
            )
        )
    )

    private val pdfOcrSchema = Schema.obj(
        properties = mapOf(
            "pages" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "pageNumber" to Schema.integer(description = "رقم الصفحة بدءاً من 1"),
                        "text" to Schema.string(description = "النص المستخرج من الصفحة كما ورد بدقة")
                    )
                ),
                description = "قائمة الصفحات والنص المستخرج من كل صفحة"
            )
        )
    )

    private val guideRulesSchema = Schema.obj(
        properties = mapOf(
            "statusMessage" to Schema.string(
                description = "رسالة توضيحية عند عدم العثور على قواعد واضحة أو وجود ملاحظة عن جودة النص"
            ),
            "rules" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "ruleText" to Schema.string(
                            description = "نص القاعدة الأكاديمية أو الشكلية باللغة العربية بدقة دون اختلاق"
                        ),
                        "category" to Schema.enumeration(
                            values = ExtractedRuleCategory.entries.map { it.wireValue },
                            description = "تصنيف القاعدة"
                        ),
                        "sourcePage" to Schema.integer(
                            description = "رقم الصفحة التي وردت فيها القاعدة في الوثيقة الأصلية"
                        ),
                        "sourceExcerpt" to Schema.string(
                            description = "المقطع أو الفقرة الحرفية التي استُند إليها عند استخراج القاعدة"
                        ),
                        "confidence" to Schema.enumeration(
                            values = RuleConfidence.entries.map { it.wireValue },
                            description = "مستوى الثقة في دقة الاستخراج"
                        )
                    )
                ),
                description = "القواعد المستخرجة من الدليل الجامعي"
            )
        ),
        optionalProperties = listOf("statusMessage")
    )

    private val problematicModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = problematicSchema
                temperature = 0.3f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val paragraphModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = paragraphSchema
                temperature = 0.25f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val ocrTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.1f
            }
        )
    }

    private val pdfOcrModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = pdfOcrSchema
                temperature = 0.1f
            }
        )
    }

    private val sourceMetadataSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "عنوان الكتاب أو المقال أو النص كما ورد صراحة دون اختلاق"),
            "author" to Schema.string(description = "اسم المؤلف أو الجهة الرسمية أو المحكمة كما ورد صراحة"),
            "publisher" to Schema.string(description = "اسم الناشر أو الدار أو المجلة أو الجامعة إن ورد"),
            "publicationPlace" to Schema.string(description = "مكان النشر إن ورد صراحة"),
            "publicationYear" to Schema.string(description = "سنة النشر أو الإصدار كما وردت"),
            "edition" to Schema.string(description = "الطبعة إن وردت صراحة"),
            "volume" to Schema.string(description = "المجلد أو الجزء إن ورد صراحة"),
            "sourceCategory" to Schema.enumeration(
                values = SourceCategory.entries.map { it.wireValue },
                description = "تصنيف المصدر الأقرب"
            ),
            "language" to Schema.string(description = "لغة المصدر الرئيسية"),
            "subject" to Schema.string(description = "الموضوع أو المجال العلمي المستفاد من الصفحات الأولى")
        ),
        optionalProperties = listOf(
            "title", "author", "publisher", "publicationPlace",
            "publicationYear", "edition", "volume", "sourceCategory",
            "language", "subject"
        )
    )

    private val guideRulesModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = guideRulesSchema
                temperature = 0.15f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val ragEvidenceSchema = Schema.obj(
        properties = mapOf(
            "hasSufficientEvidence" to Schema.boolean(description = "هل تكفي المقاطع المرفقة للإجابة الموثقة؟"),
            "analysisSummary" to Schema.string(
                description = "التحليل الأكاديمي المستند حصراً إلى المقاطع المرفقة، أو عبارة: لم أعثر على دليل كافٍ في المصادر المتاحة."
            ),
            "quotations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "passageId" to Schema.string(description = "معرف المقطع المصدر كما ورد في السياق"),
                        "excerpt" to Schema.string(description = "الاقتباس الحرفي المستند إليه دون تحريف")
                    )
                ),
                description = "الاقتباسات الحرفية المعزولة عن التحليل"
            ),
            "claims" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "claimText" to Schema.string(description = "ادعاء أو نتيجة علمية محددة"),
                        "passageIds" to Schema.array(
                            items = Schema.string(),
                            description = "معرفات المقاطع المساندة لهذا الادعاء حصراً"
                        ),
                        "confidence" to Schema.enumeration(
                            values = RuleConfidence.entries.map { it.name },
                            description = "درجة قوة السند: HIGH أو MEDIUM أو LOW"
                        )
                    )
                ),
                description = "الادعاءات التحليلية مربوطة بمعرفات المقاطع الداعمة"
            ),
            "verificationNotice" to Schema.string(description = "تنبيه حول حدود السند المسترجع")
        )
    )

    private val sourceMetadataModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = sourceMetadataSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val ragAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ragEvidenceSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val tunisianLegalSchema = Schema.obj(
        properties = mapOf(
            "hasSufficientEvidence" to Schema.boolean(description = "هل تكفي النصوص القانونية أو القضائية المرفقة للإجابة الموثقة؟"),
            "legalQuestion" to Schema.string(description = "السؤال القانوني محل التحليل"),
            "appliedSources" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "passageId" to Schema.string(description = "معرّف المقطع PASSAGE_ID كما ورد"),
                        "sourceClass" to Schema.enumeration(
                            values = LegalSourceClass.entries.map { it.name },
                            description = "تصنيف المصدر القانوني"
                        ),
                        "relevance" to Schema.string(description = "وجه الصلة بالسؤال القانوني")
                    )
                ),
                description = "المصادر المعتمدة مرتبة وفق هرمية الأولوية القانونية"
            ),
            "analysisNarrative" to Schema.string(
                description = "التحليل القانوني التونسي الرصين أو عبارة: لم أعثر على دليل كافٍ في المصادر المتاحة."
            ),
            "claims" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "claimText" to Schema.string(description = "التقرير أو النتيجة القانونية المحددة"),
                        "statementKind" to Schema.enumeration(
                            values = LegalStatementKind.entries.map { it.name },
                            description = "طبيعة التقرير: LEGAL_TEXT أو JUDICIAL_INTERPRETATION أو DOCTRINAL_OPINION أو RESEARCHER_REASONING أو AI_ANALYSIS"
                        ),
                        "passageIds" to Schema.array(
                            items = Schema.string(),
                            description = "معرّفات المقاطع الداعمة"
                        ),
                        "conflictingPassageIds" to Schema.array(
                            items = Schema.string(),
                            description = "معرّفات المقاطع المتعارضة إن وجدت"
                        ),
                        "confidence" to Schema.enumeration(
                            values = RuleConfidence.entries.map { it.name },
                            description = "درجة الثقة: HIGH أو MEDIUM أو LOW"
                        )
                    )
                ),
                description = "النتائج القانونية المصنفة والمربوطة بمعرفات المقاطع"
            ),
            "uncertainties" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "issue" to Schema.string(description = "موضع عدم اليقين أو التحفظ الزمني أو التعارض"),
                        "reason" to Schema.string(description = "سبب عدم اليقين")
                    )
                ),
                description = "نقاط الغموض أو التعارض أو عدم التحقق الزمني"
            ),
            "missingEvidence" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "issue" to Schema.string(description = "النقطة الناقصة في الملف"),
                        "suggestion" to Schema.string(description = "المصدر أو الفصل التشريعي المقترح إضافته من الباحث")
                    )
                ),
                description = "الأدلة الناقصة التي يُنصح الباحث بالتحقق منها"
            )
        )
    )

    private val legalAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = tunisianLegalSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val islamicResearchSchema = Schema.obj(
        properties = mapOf(
            "hasSufficientEvidence" to Schema.boolean(description = "هل تكفي النصوص الفقهية أو التراثية أو الحديثية المرفقة للإجابة الموثقة؟"),
            "researchQuestion" to Schema.string(description = "المسألة الشرعية أو الفقهية محل البحث"),
            "appliedSources" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "passageId" to Schema.string(description = "معرّف المقطع PASSAGE_ID كما ورد"),
                        "madhhab" to Schema.enumeration(
                            values = IslamicMadhhab.entries.map { it.name },
                            description = "المذهب الفقهي للمصدر"
                        ),
                        "sourceLabel" to Schema.enumeration(
                            values = IslamicPassageLabel.entries.map { it.name },
                            description = "طبقة النص: MATN أو SHARH أو HASHIYA أو TAHQIQ_NOTE أو TAKHRIJ أو TRANSLATION"
                        ),
                        "relevance" to Schema.string(description = "وجه الاستدلال بالمسألة")
                    )
                ),
                description = "المصادر الشرعية المطبقة"
            ),
            "madhhabPositions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "madhhab" to Schema.enumeration(
                            values = IslamicMadhhab.entries.map { it.name },
                            description = "المذهب الفقهي"
                        ),
                        "scholarOrSource" to Schema.string(description = "العالم أو الشارح أو المصنف"),
                        "positionText" to Schema.string(description = "تقرير القول الفقهي كما ورد في المصدر"),
                        "isScholarPersonalPosition" to Schema.boolean(description = "هل هو قول/اختيار لعالم أم المعتمد في المذهب؟"),
                        "supportingPassageIds" to Schema.array(items = Schema.string())
                    )
                ),
                description = "جدول أقوال المذاهب والعلماء مع الفصل بين المعتمد في المذهب واختيار العالم"
            ),
            "disagreements" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "issue" to Schema.string(description = "موضع الخلاف"),
                        "scope" to Schema.enumeration(
                            values = listOf("CROSS_MADHHAB", "SAME_MADHHAB"),
                            description = "نطاق الخلاف: بين المذاهب أو داخل المذهب"
                        ),
                        "positions" to Schema.array(items = Schema.string()),
                        "passageIds" to Schema.array(items = Schema.string())
                    )
                ),
                description = "مواضع الخلاف الفقهي المحفوظة دون تغليب آلي"
            ),
            "analysisNarrative" to Schema.string(
                description = "التحرير العلمي الرصين للمسألة الشرعية أو عبارة: لم أعثر على دليل كافٍ في المصادر المتاحة."
            ),
            "claims" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "claimText" to Schema.string(description = "التقرير أو النقل العلمي المحدد"),
                        "claimType" to Schema.enumeration(
                            values = IslamicClaimType.entries.map { it.name },
                            description = "نوع الادعاء: QUOTE أو POSITION أو MADHHAB أو DISAGREEMENT أو RESEARCHER_NOTE أو AI_SYNTHESIS"
                        ),
                        "madhhabAttribution" to Schema.enumeration(
                            values = IslamicMadhhab.entries.map { it.name },
                            description = "نسبة القول إلى المذهب"
                        ),
                        "passageIds" to Schema.array(
                            items = Schema.string(),
                            description = "معرّفات المقاطع الداعمة"
                        ),
                        "conflictingPassageIds" to Schema.array(
                            items = Schema.string(),
                            description = "معرّفات المقاطع المخالفة إن وجدت"
                        ),
                        "confidence" to Schema.enumeration(
                            values = RuleConfidence.entries.map { it.name },
                            description = "درجة الثقة"
                        )
                    )
                ),
                description = "النتائج والنقول الموسومة بوضوح"
            ),
            "uncertainties" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "issue" to Schema.string(),
                        "reason" to Schema.string()
                    )
                ),
                description = "نقاط التحفظ (مثل طبعة غير محددة، أو إسناد غير مخرج، أو عدم ثبوت إجماع)"
            ),
            "missingEvidence" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "issue" to Schema.string(),
                        "suggestion" to Schema.string()
                    )
                ),
                description = "الأدلة أو المذاهب الناقصة المطلوب مراجعتها"
            )
        )
    )

    private val islamicAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = islamicResearchSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val gapAnalysisSchema = Schema.obj(
        properties = mapOf(
            "possibleGaps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "gapTitle" to Schema.string(description = "عنوان مختصر للفجوة المحتملة بصيغة فرضية"),
                        "gapDescription" to Schema.string(
                            description = "وصف الفجوة المحتملة بناء على نصوص الدراسات المحللة فقط دون ادعاء الجدة المطلقة"
                        ),
                        "supportingStudyIds" to Schema.array(
                            items = Schema.string(),
                            description = "معرفات الدراسات التي استُنتجت منها الفرضية"
                        )
                    )
                ),
                description = "قائمة الفجوات البحثية المحتملة كفرضيات (HYPOTHESIS)"
            )
        )
    )

    private val gapAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = gapAnalysisSchema
                temperature = 0.15f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val comparativeAnalysisSchema = Schema.obj(
        properties = mapOf(
            "hasSufficientEvidence" to Schema.boolean(description = "هل تكفي مخرجات المحورين القانوني والشرعي لصياغة مقارنة موثقة؟"),
            "terminologyMappings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "legalTerm" to Schema.string(description = "المصطلح في القانون التونسي"),
                        "islamicTerm" to Schema.string(description = "المصطلح المقابل في الفقه والعلوم الإسلامية"),
                        "scopeDifference" to Schema.string(description = "بيان الفروق المفهومية ونطاق الإعمال بين المنظومتين"),
                        "projectionWarning" to Schema.string(description = "تحذير لمنع الإسقاط الاصطلاحي غير الدقيق")
                    )
                ),
                description = "مقابلة المصطلحات بين المنظومتين دون خلط أو إسقاط"
            ),
            "pointsOfAgreement" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "عنوان وجه الاتفاق"),
                        "legalPositionSummary" to Schema.string(description = "موقف القانون التونسي كما ورد في تحليله المستقل"),
                        "islamicPositionSummary" to Schema.string(description = "موقف الفقه الإسلامي مع بيان المذهب كما ورد في تحليله المستقل"),
                        "legalPassageIds" to Schema.array(items = Schema.string()),
                        "islamicPassageIds" to Schema.array(items = Schema.string())
                    )
                ),
                description = "أوجه الاتفاق والتقارب المسندة لمعرفات مقاطع كل محور على حدة"
            ),
            "pointsOfDifference" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "عنوان وجه الاختلاف"),
                        "legalPositionSummary" to Schema.string(description = "موقف القانون التونسي"),
                        "islamicPositionSummary" to Schema.string(description = "موقف الفقه الإسلامي والمذاهب"),
                        "divergenceCause" to Schema.string(description = "سبب الاختلاف (تاريخي، تشريعي، أصولي، مقاصدي، أو مذهبي)"),
                        "legalPassageIds" to Schema.array(items = Schema.string()),
                        "islamicPassageIds" to Schema.array(items = Schema.string())
                    ),
                    optionalProperties = listOf("divergenceCause")
                ),
                description = "أوجه الاختلاف مع بيان علل التباين دون تغليب آلي"
            ),
            "comparativeSynthesis" to Schema.string(
                description = "التركيب المقارن الموضوعي الذي يربط بين مخرجات المحورين مع بقاء الحكم النهائي للباحث"
            ),
            "methodologicalWarnings" to Schema.array(
                items = Schema.string(),
                description = "تحفظات منهجية أو زمنية أو توثيقية إضافية"
            )
        )
    )

    private val comparativeAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = comparativeAnalysisSchema
                temperature = 0.15f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val languageReviewSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sectionId" to Schema.string(description = "معرف المقطع الدقيق الذي ورد فيه النص"),
                        "paragraphIndex" to Schema.integer(description = "رقم الفقرة الصفري داخل المقطع"),
                        "originalText" to Schema.string(description = "العبارة الأصلية حرفياً كما وردت في المتن دون تغيير"),
                        "proposedText" to Schema.string(description = "الصياغة المقترحة بالعربية الأكاديمية الرصينة مع حفظ المعنى"),
                        "issueType" to Schema.enumeration(
                            values = LanguageIssueType.entries.map { it.name },
                            description = "تصنيف الخلل اللغوي أو الأسلوبي فقط (Part A)"
                        ),
                        "explanation" to Schema.string(description = "تعليل عربي موجز من جملة واحدة فقط"),
                        "severity" to Schema.enumeration(
                            values = ReviewSeverity.entries.map { it.name },
                            description = "درجة الأهمية: MINOR أو MODERATE أو MAJOR"
                        )
                    )
                ),
                description = "قائمة المقترحات اللغوية والأسلوبية غير المدمّرة (الجزء أ فقط)"
            )
        )
    )

    private val languageReviewModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = languageReviewSchema
                temperature = 0.15f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val academicReviewSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sectionId" to Schema.string(description = "معرف المقطع الذي وردت فيه الملاحظة"),
                        "paragraphIndex" to Schema.integer(description = "رقم الفقرة الصفري داخل المقطع"),
                        "originalText" to Schema.string(description = "النص أو الموضع الأصلي المستهدف بالمراجعة"),
                        "proposedText" to Schema.string(description = "التوجيه العلمي أو الصياغة البديلة المقترحة"),
                        "issueType" to Schema.enumeration(
                            values = AcademicIssueType.entries.map { it.name },
                            description = "تصنيف الملاحظة ضمن الجزء ب فقط"
                        ),
                        "explanation" to Schema.string(description = "تعليل عربي موجز ومسنود بالأدلة أو الملف المنهجي"),
                        "severity" to Schema.enumeration(
                            values = ReviewSeverity.entries.map { it.name },
                            description = "درجة الأهمية: MINOR أو MODERATE أو MAJOR"
                        ),
                        "linkedFootnoteId" to Schema.string(description = "معرف الهامش المرتبط عند الفحص العلمي أو الدليل"),
                        "linkedPassageId" to Schema.string(description = "معرف المقطع المصدري الذي يثبت الملاحظة"),
                        "linkedGuideRuleId" to Schema.string(description = "معرف قاعدة الدليل الجامعي عند فحص المطابقة"),
                        "targetOutlineNodeId" to Schema.string(description = "معرف عنصر الخطة عند الفحص الهيكلي")
                    ),
                    optionalProperties = listOf(
                        "linkedFootnoteId", "linkedPassageId", "linkedGuideRuleId", "targetOutlineNodeId"
                    )
                ),
                description = "قائمة ملاحظات المراجعة الأكاديمية المتخصصة (الجزء ب)"
            )
        )
    )

    private val academicReviewModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = academicReviewSchema
                temperature = 0.2f
            },
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    override suspend fun reviewProblematic(project: ResearchProject): Result<ProblematicReviewResult> {
        val disciplineGuidance = disciplineContext(project)
        val prompt = """
            قم بتقييم أولي منهجي لمشروع الرسالة التالي وفق هوية الباحث واختياراته:
            - العنوان (${project.titleStatusEnum().labelAr}): ${project.title}
            - الدرجة العلمية: ${project.degreeEnum().labelAr} (${project.degreeEnum().guidanceSummaryAr})
            - التخصص: ${project.disciplineEnum().labelAr}
            - النظام القانوني / المذهب المعتمد: ${project.legalSystemOrMadhhab.orEmpty().ifBlank { "غير محدد بعد" }}
            - المنهج الرئيسي: ${project.primaryMethodology}
            - المناهج المساعدة: ${project.secondaryMethodologies.joinToString("، ").ifBlank { "لا توجد" }}
            - موضوع البحث: ${project.researchTopic.ifBlank { "غير مدخل بعد" }}
            - الإشكالية الأولية: ${project.initialProblematic.ifBlank { "غير مدخلة بعد" }}
            - المجال الزمني والمكاني: ${project.temporalScope.orEmpty()} | ${project.spatialScope.orEmpty()}
            $disciplineGuidance
            
            التعليمات الصارمة:
            - التزم باللغة العربية الأكاديمية الرصينة دون عبارات آلية متكررة.
            - لا تقرر أن الموضوع جديد أو لم يُبحث سابقاً؛ بل أشر فقط إلى مواضع التحقق المطلوبة.
            - لا تختلق أي نصوص تشريعية أو أحكام قضائية أو مراجع أو أرقام صفحات.
        """.trimIndent()

        return executeWithResilience(tag = "Problematic review") {
            val rawJson = if (problematicInvoker != null) {
                problematicInvoker.invoke(prompt)
            } else {
                problematicModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            val json = JSONObject(rawJson)
            val risksArray = json.optJSONArray("keyRisksOrGaps")
            val risks = buildList {
                if (risksArray != null) {
                    for (i in 0 until risksArray.length()) {
                        add(risksArray.optString(i))
                    }
                }
            }.filter { it.isNotBlank() }

            ProblematicReviewResult(
                alignmentAssessment = json.optString("alignmentAssessment"),
                methodologyFit = json.optString("methodologyFit"),
                keyRisksOrGaps = risks,
                suggestedRefinements = json.optString("suggestedRefinements"),
                verificationNotice = json.optString(
                    "verificationNotice",
                    "هذا التقييم استرشادي فقط ولا يغني عن مراجعة المصادر الأولية وتوجيهات المشرف."
                )
            )
        }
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

        val disciplineGuidance = disciplineContext(project)
        val modeDesc = when (mode) {
            AiAssistanceMode.RESEARCHER_ASSIST -> "نمط مساعدة الباحث: تصحيح لغوي وأسلوبي وتنظيمي مع الحفاظ التام على أفكار الباحث."
            AiAssistanceMode.EDITORIAL_ASSIST -> "نمط المساعدة التحريرية: تحسين سبك الفقرة والربط المنطقي دون تغيير الدلالة أو اختلاق معلومات."
            AiAssistanceMode.ANALYTICAL_ASSIST -> "نمط المساعدة التحليلية: اختبار قوة الحجة وتحديد مواضع الاستدلال التي تحتاج سنداً أو مناقشة."
        }
        val prompt = """
            المشروع: ${project.title}
            الدرجة العلمية: ${project.degreeEnum().labelAr}
            التخصص: ${project.disciplineEnum().labelAr}
            المنهج الرئيسي: ${project.primaryMethodology}
            عنوان المبحث/المطلب: $sectionTitle
            $disciplineGuidance
            $modeDesc
            
            النص الأصلي للباحث:
            \"\"\"
            $originalParagraph
            \"\"\"
            
            التعليمات الصارمة:
            - حافظ على النص العربي الأكاديمي الأصيل وتجنب الترجمة الحرفية أو الحشو.
            - حافظ على أي عبارات فرنسية أو إنجليزية واردة في المتن إذا كانت مصطلحات علمية أو إحالات مقصودة.
            - يُمنع منعاً باتاً اختلاق أرقام فصول قانونية أو قرارات قضائية أو مراجع أو أرقام صفحات غير موجودة في النص.
            - إذا تضمن النص معلومة غير مسندة، نبه الباحث في verificationNotice بعبارة واضحة مثل: «لم أعثر على دليل كافٍ في المصادر المتاحة للتحقق من هذه المعلومة».
        """.trimIndent()

        return executeWithResilience(tag = "Paragraph review") {
            val rawJson = if (paragraphInvoker != null) {
                paragraphInvoker.invoke(prompt)
            } else {
                paragraphModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            val json = JSONObject(rawJson)
            ParagraphSuggestionResult(
                originalText = originalParagraph,
                suggestedText = json.optString("suggestedText", originalParagraph),
                rationale = json.optString("rationale"),
                verificationNotice = json.optString(
                    "verificationNotice",
                    "يبقى قرار اعتماد التعديل أو رفضه بيد الباحث."
                )
            )
        }
    }

    override suspend fun extractTextFromImage(
        imageBytes: ByteArray,
        mimeType: String,
        pageNumber: Int
    ): Result<String> {
        if (imageBytes.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "ملف الصورة فارغ ولا يمكن استخراج النص منه."
                )
            )
        }
        val prompt = """
            استخرج جميع النصوص المكتوبة في هذه الصورة (صفحة رقم $pageNumber) بدقة تامة كما وردت، بالعربية وأي عبارات فرنسية أو إنجليزية مرفقة.
            لا تلخّص ولا تضف أي تعليقات أو مقدمات، وأعد النص المستخرج فقط مع الحفاظ على ترتيب الفقرات والأرقام.
            إذا كانت الصورة خالية من النص أو غير مقروءة تماماً، أعد نصاً فارغاً.
        """.trimIndent()

        return executeWithResilience(tag = "Image OCR (page $pageNumber)") {
            val text = if (imageOcrInvoker != null) {
                imageOcrInvoker.invoke(imageBytes, mimeType, pageNumber)
            } else {
                ocrTextModel.generateContent(
                    content {
                        inlineData(imageBytes, mimeType)
                        text(prompt)
                    }
                ).text
            }
            text?.trim().orEmpty()
        }
    }

    override suspend fun extractTextFromPdfDocument(
        pdfBytes: ByteArray
    ): Result<List<ExtractedGuidePage>> {
        if (pdfBytes.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "ملف PDF فارغ ولا يمكن قراءته."
                )
            )
        }
        val prompt = """
            استخرج النص الكامل من كل صفحة في ملف PDF المرفق بدقة تامة كما ورد (بالعربية وبأي مصطلحات أجنبية).
            حافظ على أرقام الصفحات الفعلية من 1 إلى آخر صفحة، ولا تختلق أي فقرة غير ظاهرة في المستند.
        """.trimIndent()

        return executeWithResilience(tag = "PDF Multimodal OCR") {
            val rawJson = if (pdfOcrInvoker != null) {
                pdfOcrInvoker.invoke(pdfBytes)
            } else {
                pdfOcrModel.generateContent(
                    content {
                        inlineData(pdfBytes, "application/pdf")
                        text(prompt)
                    }
                ).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            val json = JSONObject(rawJson)
            val pagesArr = json.optJSONArray("pages")
            buildList {
                if (pagesArr != null) {
                    for (i in 0 until pagesArr.length()) {
                        val obj = pagesArr.optJSONObject(i) ?: continue
                        val pageNum = obj.optInt("pageNumber", i + 1).coerceAtLeast(1)
                        val pageText = obj.optString("text").trim()
                        add(ExtractedGuidePage(pageNumber = pageNum, text = pageText))
                    }
                }
            }
        }
    }

    override suspend fun extractGuideRules(
        project: ResearchProject,
        guideTitle: String,
        issuingInstitution: String,
        pages: List<ExtractedGuidePage>
    ): Result<GuideRuleExtractionResult> {
        val nonBlankPages = pages.filter { it.text.isNotBlank() }
        if (nonBlankPages.isEmpty()) {
            return Result.success(
                GuideRuleExtractionResult(
                    rules = emptyList(),
                    statusMessage = "لم يُعثر على نص قابل للتحليل لاستخراج قواعد منه."
                )
            )
        }

        val maxPage = nonBlankPages.maxOf { it.pageNumber }.coerceAtLeast(1)
        val pageChunks = chunkGuidePages(nonBlankPages, maxChunkChars = 8_000)
        val collectedRules = mutableListOf<ExtractedRuleCandidate>()
        var lastStatusMessage: String? = null
        var lastChunkError: Throwable? = null
        var succeededChunks = 0

        for (chunk in pageChunks) {
            val formattedPages = chunk.joinToString("\n\n") { page ->
                "[صفحة ${page.pageNumber}]\n${page.text.trim()}"
            }
            val prompt = """
                حلّل المقتطف التالي من دليل الباحث الجامعي لاستخراج القواعد الأكاديمية والشكلية والمنهجية المحددة فقط:
                - عنوان الدليل: $guideTitle
                - الجهة المصدرة: ${issuingInstitution.ifBlank { "غير محددة" }}
                - سياق المشروع البحثي: ${project.degreeEnum().labelAr} في ${project.disciplineEnum().labelAr}

                النص المرقم بالصفحات:
                $formattedPages

                تعليمات صارمة:
                1. استخرج فقط القواعد الصريحة الواردة في النص أعلاه؛ يُمنع منعاً باتاً اختلاق أي قاعدة أو رقم صفحة أو اقتباس غير موجود.
                2. اكتب ruleText بلغة عربية أكاديمية دقيقة وواضحة.
                3. انسخ في sourceExcerpt الفقرة أو الجملة الحرفية من النص أعلاه كما وردت.
                4. ضع في sourcePage رقم الصفحة الصحيح من علامة [صفحة X].
                5. صمّم category حصراً من القيم المعتمدة: structure, page-limit, fonts, margins, headings, footnotes, citations, bibliography, tables, appendices, indexes, submission, defense, other.
                6. إذا لم يتضمن المقتطف أي قواعد توجيهية، أعد قائمة rules فارغة مع رسالة توضيحية في statusMessage.
            """.trimIndent()

            val chunkResult = executeWithResilience(tag = "Guide rule extraction") {
                val rawJson = if (guideRulesInvoker != null) {
                    guideRulesInvoker.invoke(prompt)
                } else {
                    guideRulesModel.generateContent(prompt).text
                } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

                parseGuideRulesJson(rawJson, maxPage)
            }

            chunkResult.onSuccess { parsed ->
                succeededChunks++
                collectedRules.addAll(parsed.rules)
                if (!parsed.statusMessage.isNullOrBlank()) {
                    lastStatusMessage = parsed.statusMessage
                }
            }.onFailure { err ->
                lastChunkError = err
            }
        }

        if (succeededChunks == 0) {
            val errorToThrow = lastChunkError ?: IllegalStateException("تعذّر استخراج القواعد من الدليل.")
            return Result.failure(
                if (errorToThrow is RasheedAiException) errorToThrow
                else toRasheedAiException(errorToThrow)
            )
        }

        val deduplicated = collectedRules
            .distinctBy { "${it.sourcePage}|${it.ruleText.trim()}" }

        val partialFailure = succeededChunks < pageChunks.size
        val statusMsg = when {
            partialFailure -> "تم استخراج قواعد من $succeededChunks من أصل ${pageChunks.size} أجزاء من الدليل؛ تعذّر تحليل الأجزاء المتبقية."
            deduplicated.isEmpty() -> lastStatusMessage ?: "لم يعثر المساعد على قواعد أكاديمية صريحة في النص المستخرج."
            else -> lastStatusMessage
        }

        return Result.success(
            GuideRuleExtractionResult(
                rules = deduplicated,
                statusMessage = statusMsg,
                partialFailure = partialFailure
            )
        )
    }

    internal fun parseGuideRulesJson(rawJson: String, maxPage: Int): GuideRuleExtractionResult {
        val json = JSONObject(rawJson)
        val statusMsg = json.optString("statusMessage").trim().ifEmpty { null }
        val rulesArr = json.optJSONArray("rules")
        val parsedRules = buildList {
            if (rulesArr != null) {
                for (i in 0 until rulesArr.length()) {
                    val item = rulesArr.optJSONObject(i) ?: continue
                    val ruleText = item.optString("ruleText").trim()
                    if (ruleText.isBlank()) continue
                    val rawPage = item.optInt("sourcePage", 1)
                    val page = rawPage.coerceIn(1, maxPage.coerceAtLeast(1))
                    val excerpt = item.optString("sourceExcerpt").trim()
                    val category = ExtractedRuleCategory.fromWireValue(item.optString("category"))
                    val confidence = RuleConfidence.fromWireValue(item.optString("confidence"))
                    add(
                        ExtractedRuleCandidate(
                            ruleText = ruleText.take(2000),
                            category = category,
                            sourcePage = page,
                            sourceExcerpt = excerpt.take(4000),
                            confidence = confidence
                        )
                    )
                }
            }
        }
        return GuideRuleExtractionResult(rules = parsedRules, statusMessage = statusMsg)
    }

    override suspend fun extractSourceMetadata(
        project: ResearchProject,
        fileName: String,
        firstPagesText: String
    ): Result<ExtractedSourceMetadata> {
        if (firstPagesText.isBlank()) {
            return Result.success(ExtractedSourceMetadata())
        }
        val prompt = """
            استخرج البيانات الببليوغرافية الظاهرة صراحة فقط من الصفحات الأولى للمصدر التالي (سياق البحث: ${project.disciplineEnum().labelAr}):
            - اسم الملف: $fileName
            - مقتطف الصفحات الأولى:
            \"\"\"
            ${firstPagesText.take(6000)}
            \"\"\"

            التعليمات الصارمة:
            1. استخرج فقط المعلومات الموجودة صراحة في النص أعلاه (العنوان، المؤلف، الناشر، مكان النشر، سنة النشر، الطبعة، المجلد، اللغة، الموضوع، التصنيف).
            2. يُمنع منعاً باتاً اختلاق أو استنتاج أو تخمين أي بيانات غير مذكورة صراحة؛ إذا غاب أي حقل فأعده فارغاً أو null.
            3. صمّم sourceCategory حصراً من: LEGISLATION, JUDICIAL_DECISION, LEGAL_BOOK, ISLAMIC_HERITAGE, FIQH_USUL, HADITH_TAFSIR, THESIS, ARTICLE, LECTURE, OTHER.
        """.trimIndent()

        return executeWithResilience(tag = "Source metadata extraction") {
            val rawJson = if (sourceMetadataInvoker != null) {
                sourceMetadataInvoker.invoke(prompt)
            } else {
                sourceMetadataModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            parseSourceMetadataJson(rawJson)
        }
    }

    internal fun parseSourceMetadataJson(rawJson: String): ExtractedSourceMetadata {
        val json = JSONObject(rawJson)
        fun optClean(key: String): String? =
            json.optString(key).trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

        val rawCat = optClean("sourceCategory")
        return ExtractedSourceMetadata(
            title = optClean("title")?.take(300),
            author = optClean("author")?.take(200),
            publisher = optClean("publisher")?.take(200),
            publicationPlace = optClean("publicationPlace")?.take(120),
            publicationYear = optClean("publicationYear")?.take(40),
            edition = optClean("edition")?.take(80),
            volume = optClean("volume")?.take(80),
            sourceCategory = rawCat?.let { SourceCategory.fromRaw(it) },
            language = optClean("language")?.take(80),
            subject = optClean("subject")?.take(200)
        )
    }

    override suspend fun analyzeResearchEvidence(
        project: ResearchProject,
        researchQuestion: String,
        evidencePassages: List<SourcePassage>
    ): Result<RagAnalysisResult> {
        val cleanQuestion = researchQuestion.trim()
        if (cleanQuestion.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "يرجى كتابة السؤال البحثي قبل التحليل."
                )
            )
        }
        if (evidencePassages.isEmpty()) {
            return Result.success(
                RagAnalysisResult(
                    analysisSummary = INSUFFICIENT_EVIDENCE_MESSAGE,
                    quotations = emptyList(),
                    claims = emptyList(),
                    hasSufficientEvidence = false,
                    verificationNotice = "لا توجد مقاطع معتمدة أو مسترجعة لإسناد الإجابة."
                )
            )
        }

        val passagesContext = evidencePassages.joinToString("\n\n") { passage ->
            val pid = passage.resolvedPassageId()
            val headingPart = passage.sectionHeading?.takeIf { it.isNotBlank() }?.let { " | العنوان: $it" }.orEmpty()
            """
            [PASSAGE_ID: $pid | المصدر: ${passage.documentTitle} | ص ${passage.pageNumber}$headingPart]
            ${passage.text.trim()}
            """.trimIndent()
        }

        val prompt = """
            السؤال البحثي للباحث (${project.disciplineEnum().labelAr}):
            $cleanQuestion

            المقاطع الموثقة المتاحة حصراً للتحليل (يُمنع الاستناد إلى أي مصدر خارجها):
            $passagesContext

            التعليمات الصارمة:
            1. اعتمد حصراً على المقاطع المرفقة أعلاه. يُمنع منعاً باتاً اختلاق أي مرجع أو صفحة أو نص خارج هذه المقاطع.
            2. افصل بين التحليل الأكاديمي (analysisSummary) وبين الاقتباسات الحرفية (quotations).
            3. اربط كل ادعاء علمي في (claims) بمعرّف واحد أو أكثر من معرفات PASSAGE_ID الفعلية أعلاه.
            4. إذا كانت المقاطع المرفقة لا تكفي للإجابة عن السؤال، اجعل hasSufficientEvidence=false واضبط analysisSummary إلى: "$INSUFFICIENT_EVIDENCE_MESSAGE".
        """.trimIndent()

        return executeWithResilience(tag = "Evidence-grounded RAG analysis") {
            val rawJson = if (ragInvoker != null) {
                ragInvoker.invoke(prompt)
            } else {
                ragAnalysisModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            parseAndVerifyRagResult(rawJson, evidencePassages)
        }
    }

    internal fun parseAndVerifyRagResult(
        rawJson: String,
        evidencePassages: List<SourcePassage>
    ): RagAnalysisResult {
        val passageById = evidencePassages.associateBy { it.resolvedPassageId() }
        val json = JSONObject(rawJson)
        val hasEvidenceFlag = json.optBoolean("hasSufficientEvidence", false)

        val quotesArr = json.optJSONArray("quotations")
        val verifiedQuotations = buildList {
            if (quotesArr != null) {
                for (i in 0 until quotesArr.length()) {
                    val obj = quotesArr.optJSONObject(i) ?: continue
                    val pid = obj.optString("passageId").trim()
                    val matched = passageById[pid] ?: continue
                    val excerpt = obj.optString("excerpt").trim().ifBlank { matched.text.take(350) }
                    add(
                        RetrievalQuotation(
                            passageId = pid,
                            sourceId = matched.sourceId,
                            documentTitle = matched.documentTitle,
                            pageNumber = matched.pageNumber,
                            excerpt = excerpt.take(1000)
                        )
                    )
                }
            }
        }

        val claimsArr = json.optJSONArray("claims")
        val verifiedClaims = buildList {
            if (claimsArr != null) {
                for (i in 0 until claimsArr.length()) {
                    val obj = claimsArr.optJSONObject(i) ?: continue
                    val claimText = obj.optString("claimText").trim()
                    if (claimText.isBlank()) continue
                    val pidArr = obj.optJSONArray("passageIds")
                    val validIds = buildList {
                        if (pidArr != null) {
                            for (j in 0 until pidArr.length()) {
                                val candidateId = pidArr.optString(j).trim()
                                if (candidateId in passageById) add(candidateId)
                            }
                        }
                    }.distinct()
                    // Enforce strict traceability: drop any claim without a valid retrieved passageId
                    if (validIds.isEmpty()) continue
                    val conf = RuleConfidence.fromWireValue(obj.optString("confidence")).name
                    add(
                        RetrievalClaim(
                            claimText = claimText.take(1000),
                            passageIds = validIds,
                            confidence = conf
                        )
                    )
                }
            }
        }

        val rawSummary = json.optString("analysisSummary").trim()
        val sufficient = hasEvidenceFlag && (verifiedClaims.isNotEmpty() || verifiedQuotations.isNotEmpty())
        val finalSummary = if (!sufficient) {
            INSUFFICIENT_EVIDENCE_MESSAGE
        } else {
            rawSummary.ifBlank { INSUFFICIENT_EVIDENCE_MESSAGE }
        }

        return RagAnalysisResult(
            analysisSummary = finalSummary,
            quotations = verifiedQuotations,
            claims = verifiedClaims,
            hasSufficientEvidence = sufficient,
            verificationNotice = json.optString("verificationNotice").trim()
                .ifBlank { "تم حصر التحليل في المقاطع المعتمدة من الباحث فقط؛ القرار النهائي للإدراج بيد الباحث." }
        )
    }

    override suspend fun analyzeTunisianLegalQuestion(
        project: ResearchProject,
        legalQuestion: String,
        legalHits: List<LegalRetrievedHit>,
        researcherNotes: List<LegalClaim>
    ): Result<LegalAnalysisResult> {
        val cleanQuestion = legalQuestion.trim()
        if (cleanQuestion.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "يرجى كتابة السؤال القانوني قبل طلب التحليل."
                )
            )
        }
        if (legalHits.isEmpty()) {
            return Result.success(
                LegalAnalysisResult(
                    legalQuestion = cleanQuestion,
                    appliedSources = emptyList(),
                    analysisNarrative = INSUFFICIENT_EVIDENCE_MESSAGE,
                    claims = researcherNotes,
                    uncertainties = listOf(
                        LegalUncertainty(
                            issue = "عدم توفر مقاطع قانونية مصنفة",
                            reason = "لم يتم العثور على مقاطع في مصادر ذات تصنيف قانوني مؤهل (legalSourceClass) تطابق السؤال أو الفلاتر."
                        )
                    ),
                    missingEvidence = listOf(
                        LegalMissingEvidence(
                            issue = "غياب النصوص التشريعية أو القضائية المفهرسة",
                            suggestion = "صنّف المصادر القانونية في مكتبة المصادر وفهرسها ثم أعد البحث."
                        )
                    ),
                    hasSufficientEvidence = false,
                    temporalDisclaimer = "لا توجد مصادر قانونية مرفقة لإجراء التحليل الزمني أو الموضوعي."
                )
            )
        }

        val prioritizedHits = legalHits.sortedWith(
            compareBy<LegalRetrievedHit>(
                { it.priorityTier },
                { it.priorityRank },
                { -it.hit.score }
            )
        )
        val contextBlocks = prioritizedHits.joinToString("\n\n") { lh ->
            val p = lh.hit.passage
            val pid = p.resolvedPassageId()
            val temporalLine = "${lh.temporalStatus.name} (مؤكد=${lh.temporalConfirmed})"
            val articleLine = lh.provisionExtract?.articleNumber?.let { " | الفصل/المادة: $it" }.orEmpty()
            val judicialLine = lh.judicialExtract?.let { j ->
                listOfNotNull(
                    j.court?.let { "المحكمة: $it" },
                    j.caseNumber?.let { "العدد: $it" },
                    j.decisionDate?.let { "التاريخ: $it" }
                ).joinToString("، ").takeIf { it.isNotBlank() }?.let { " | $it" }.orEmpty()
            }.orEmpty()
            """
            [PASSAGE_ID: $pid | المرتبة: ${lh.priorityTier} (${lh.legalSourceClass.name}) | الحالة الزمنية: $temporalLine | المصدر: ${lh.source.title} | ص ${p.pageNumber}$articleLine$judicialLine]
            ${p.text.trim()}
            """.trimIndent()
        }

        val notesBlock = if (researcherNotes.isNotEmpty()) {
            "\nملاحظات الباحث المسجلة (اجتهاد الباحث الشخصي فقط):\n" +
                researcherNotes.joinToString("\n") { "- ${it.claimText}" }
        } else {
            ""
        }

        val prompt = """
            التحليل القانوني التونسي الموثق (${project.title}):
            السؤال القانوني:
            $cleanQuestion

            المقاطع القانونية المسترجعة مرتبة وجوباً وفق هرمية الأولوية (المرتبة 1 التشريع ثم الرائد الرسمي ثم فقه القضاء ثم الفقه ثم المحاضرات):
            $contextBlocks
            $notesBlock

            التعليمات الملزمة:
            1. التزم بترتيب الأولوية: لا تقدّم الفقه أو التعليق أو القرار القضائي على النص التشريعي الرسمي، ولا تصف أي موقع أو مصدر بأنه رسمي دون تأكيد صريح في بيانات المصدر.
            2. التزم بالتحقق الزمني: أي مصدر حالته الزمنية UNKNOWN أو غير مؤكدة (مؤكد=false) يُمنع منعاً باتاً الجزم بنفاذه؛ أدرج تحفظاً بشأنه في uncertainties.
            3. التزم بالتمييز المنهجي الصارم في statementKind:
               - النصوص التشريعية الرسمية -> LEGAL_TEXT
               - القرارات القضائية -> JUDICIAL_INTERPRETATION (يُمنع منعاً باتاً وسمها بـ LEGAL_TEXT)
               - الشروح الفقهية والدراسات والمحاضرات -> DOCTRINAL_OPINION (يُمنع وسمها بـ LEGAL_TEXT)
               - ملاحظات الباحث -> RESEARCHER_REASONING
               - الاستنتاج التحليلي الجامع -> AI_ANALYSIS
            4. يُمنع منعاً باتاً اختلاق رقم فصل أو رقم قضية أو تاريخ أو محكمة أو منطوق حكم غير وارد صراحة في المقاطع أعلاه.
            5. عند وجود تعارض بين مصدرين، أبقِ الموقفين المتعارضين في claims واملأ conflictingPassageIds دون حسم آلي.
            6. إذا كانت الأدلة غير كافية، اجعل hasSufficientEvidence=false واضبط analysisNarrative إلى: "$INSUFFICIENT_EVIDENCE_MESSAGE".
        """.trimIndent()

        return executeWithResilience(tag = "Tunisian legal analysis") {
            val rawJson = if (legalAnalysisInvoker != null) {
                legalAnalysisInvoker.invoke(prompt)
            } else {
                legalAnalysisModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            parseAndVerifyLegalAnalysisResult(
                rawJson = rawJson,
                legalQuestion = cleanQuestion,
                legalHits = prioritizedHits,
                researcherNotes = researcherNotes
            )
        }
    }

    internal fun parseAndVerifyLegalAnalysisResult(
        rawJson: String,
        legalQuestion: String,
        legalHits: List<LegalRetrievedHit>,
        researcherNotes: List<LegalClaim> = emptyList()
    ): LegalAnalysisResult {
        val hitByPassageId = legalHits.associateBy { it.hit.passage.resolvedPassageId() }
        val autoConflicts = TunisianLegalEngine.detectConflictingPassages(legalHits)
        val json = JSONObject(rawJson)
        val hasEvidenceFlag = json.optBoolean("hasSufficientEvidence", false)

        val appliedArr = json.optJSONArray("appliedSources")
        val parsedApplied = buildList {
            if (appliedArr != null) {
                for (i in 0 until appliedArr.length()) {
                    val obj = appliedArr.optJSONObject(i) ?: continue
                    val pid = obj.optString("passageId").trim()
                    val matched = hitByPassageId[pid] ?: continue
                    add(
                        LegalAppliedSource(
                            passageId = pid,
                            sourceId = matched.source.resolvedSourceId(),
                            documentTitle = matched.source.title,
                            pageNumber = matched.hit.passage.pageNumber,
                            sourceClass = matched.legalSourceClass.name,
                            temporalStatus = matched.temporalStatus.name,
                            relevance = obj.optString("relevance").trim().take(400)
                        )
                    )
                }
            }
        }.ifEmpty {
            legalHits.map { lh ->
                LegalAppliedSource(
                    passageId = lh.hit.passage.resolvedPassageId(),
                    sourceId = lh.source.resolvedSourceId(),
                    documentTitle = lh.source.title,
                    pageNumber = lh.hit.passage.pageNumber,
                    sourceClass = lh.legalSourceClass.name,
                    temporalStatus = lh.temporalStatus.name,
                    relevance = "مقطع مسترجع ضمن التصنيف ${lh.legalSourceClass.labelAr}"
                )
            }
        }.sortedWith(
            compareBy<LegalAppliedSource> {
                LegalSourceClass.fromRaw(it.sourceClass)?.priorityTier ?: Int.MAX_VALUE
            }.thenBy {
                LegalSourceClass.fromRaw(it.sourceClass)?.priorityRank ?: Int.MAX_VALUE
            }
        )

        val claimsArr = json.optJSONArray("claims")
        val verifiedClaims = buildList {
            if (claimsArr != null) {
                for (i in 0 until claimsArr.length()) {
                    val obj = claimsArr.optJSONObject(i) ?: continue
                    val claimText = obj.optString("claimText").trim()
                    if (claimText.isBlank()) continue

                    val rawPids = obj.optJSONArray("passageIds")
                    val validSupporting = buildList {
                        if (rawPids != null) {
                            for (j in 0 until rawPids.length()) {
                                val pid = rawPids.optString(j).trim()
                                if (pid in hitByPassageId) add(pid)
                            }
                        }
                    }.distinct()
                    if (validSupporting.isEmpty()) continue

                    val supportingHits = validSupporting.mapNotNull { hitByPassageId[it] }
                    val requestedKind = obj.optString("statementKind").trim()
                        .takeIf { it.isNotEmpty() }
                        ?.let { LegalStatementKind.fromRaw(it) }
                    val enforcedKind = TunisianLegalEngine.enforceStatementKind(requestedKind, supportingHits)

                    val rawConflicts = obj.optJSONArray("conflictingPassageIds")
                    val modelConflictIds = buildSet {
                        if (rawConflicts != null) {
                            for (j in 0 until rawConflicts.length()) {
                                val pid = rawConflicts.optString(j).trim()
                                if (pid in hitByPassageId && pid !in validSupporting) add(pid)
                            }
                        }
                        for (supId in validSupporting) {
                            autoConflicts[supId].orEmpty().forEach { conflictId ->
                                if (conflictId !in validSupporting) add(conflictId)
                            }
                        }
                    }.toList()

                    val conf = RuleConfidence.fromWireValue(obj.optString("confidence"))
                    val anyUnknownOrUnconfirmed = supportingHits.any {
                        it.temporalStatus == LegalTemporalStatus.UNKNOWN || !it.temporalConfirmed
                    }
                    val verifLevel = when {
                        modelConflictIds.isNotEmpty() -> LegalVerificationLevel.PARTIALLY_VERIFIED
                        anyUnknownOrUnconfirmed -> LegalVerificationLevel.PARTIALLY_VERIFIED
                        conf == RuleConfidence.HIGH -> LegalVerificationLevel.VERIFIED
                        conf == RuleConfidence.MEDIUM -> LegalVerificationLevel.PARTIALLY_VERIFIED
                        else -> LegalVerificationLevel.UNVERIFIED
                    }

                    add(
                        LegalClaim(
                            claimText = claimText.take(1200),
                            statementKind = enforcedKind.name,
                            passageIds = validSupporting,
                            supportingPassageIds = validSupporting,
                            conflictingPassageIds = modelConflictIds,
                            confidence = conf.name,
                            verificationStatus = verifLevel.name
                        )
                    )
                }
            }
            addAll(researcherNotes.map { note ->
                note.copy(statementKind = LegalStatementKind.RESEARCHER_REASONING.name)
            })
        }

        val uncertainties = buildList {
            val uncArr = json.optJSONArray("uncertainties")
            if (uncArr != null) {
                for (i in 0 until uncArr.length()) {
                    val obj = uncArr.optJSONObject(i) ?: continue
                    val issue = obj.optString("issue").trim()
                    val reason = obj.optString("reason").trim()
                    if (issue.isNotBlank() || reason.isNotBlank()) {
                        add(LegalUncertainty(issue = issue.take(400), reason = reason.take(800)))
                    }
                }
            }
            // Enforce temporal verification warnings when applied sources have UNKNOWN or unconfirmed status
            legalHits.distinctBy { it.source.resolvedSourceId() }.forEach { lh ->
                if (lh.temporalStatus == LegalTemporalStatus.UNKNOWN || !lh.temporalConfirmed) {
                    add(
                        LegalUncertainty(
                            issue = "تحفظ زمني: ${lh.source.title}",
                            reason = lh.temporalWarning
                                ?: "الحالة الزمنية غير مؤكدة — لا يُجزم بنفاذ النص التشريعي أو سريانه."
                        )
                    )
                }
            }
            if (autoConflicts.isNotEmpty()) {
                add(
                    LegalUncertainty(
                        issue = "تعارض بين مقاطع المصادر المسترجعة",
                        reason = "تم رصد اتجاهين متعارضين بين بعض المقاطع؛ احتُفظ بالرأيين في سجل الادعاءات دون حسم آلي."
                    )
                )
            }
        }.distinctBy { "${it.issue}|${it.reason}" }

        val missingArr = json.optJSONArray("missingEvidence")
        val missingList = buildList {
            if (missingArr != null) {
                for (i in 0 until missingArr.length()) {
                    val obj = missingArr.optJSONObject(i) ?: continue
                    val issue = obj.optString("issue").trim()
                    val suggestion = obj.optString("suggestion").trim()
                    if (issue.isNotBlank() || suggestion.isNotBlank()) {
                        add(LegalMissingEvidence(issue = issue.take(400), suggestion = suggestion.take(800)))
                    }
                }
            }
        }

        val groundedClaimsCount = verifiedClaims.count { it.supportingPassageIds.isNotEmpty() }
        val sufficient = hasEvidenceFlag && groundedClaimsCount > 0
        val rawNarrative = json.optString("analysisNarrative").trim()
        val finalNarrative = if (!sufficient) {
            INSUFFICIENT_EVIDENCE_MESSAGE
        } else {
            rawNarrative.ifBlank { INSUFFICIENT_EVIDENCE_MESSAGE }
        }

        val unconfirmedCount = legalHits.distinctBy { it.source.resolvedSourceId() }
            .count { it.temporalStatus == LegalTemporalStatus.UNKNOWN || !it.temporalConfirmed }
        val disclaimer = if (unconfirmedCount > 0) {
            "تنبيه التحقق الزمني: يوجد $unconfirmedCount مصدر(مصادر) بحالة زمنية غير مؤكدة أو UNKNOWN، ولا يجوز الجزم بنفاذها قبل التثبت اليدوي من الباحث."
        } else {
            "جميع المصادر المطبقة محققة زمنياً ومفصولة بحسب مراتب المصادر التونسية؛ قرار الإدراج النهائي بيد الباحث."
        }

        return LegalAnalysisResult(
            legalQuestion = legalQuestion,
            appliedSources = parsedApplied,
            analysisNarrative = finalNarrative,
            claims = verifiedClaims,
            uncertainties = uncertainties,
            missingEvidence = missingList,
            hasSufficientEvidence = sufficient,
            temporalDisclaimer = disclaimer
        )
    }

    override suspend fun analyzeIslamicResearchQuestion(
        project: ResearchProject,
        researchQuestion: String,
        islamicHits: List<IslamicRetrievedHit>,
        researcherNotes: List<IslamicClaim>
    ): Result<IslamicAnalysisResult> {
        val cleanQuestion = researchQuestion.trim()
        if (cleanQuestion.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "يرجى كتابة المسألة الشرعية أو الفقهية قبل طلب التحليل."
                )
            )
        }
        // Strict isolation: only accept verified Islamic sources (never legal sources)
        val scopedHits = islamicHits.filter { IslamicResearchEngine.isIslamicSource(it.source) }
        if (scopedHits.isEmpty()) {
            return Result.success(
                IslamicAnalysisResult(
                    researchQuestion = cleanQuestion,
                    appliedSources = emptyList(),
                    madhhabPositions = emptyList(),
                    disagreements = emptyList(),
                    analysisNarrative = INSUFFICIENT_EVIDENCE_MESSAGE,
                    claims = researcherNotes,
                    uncertainties = listOf(
                        IslamicUncertainty(
                            issue = "عدم توفر مقاطع شرعية أو تراثية",
                            reason = "لم يتم العثور على مقاطع في مصادر شرعية (فقه وأصول / تراث إسلامي / حديث وتفسير) تطابق السؤال أو الفلاتر."
                        )
                    ),
                    missingEvidence = listOf(
                        IslamicMissingEvidence(
                            issue = "غياب النصوص الفقهية أو الحديثية المفهرسة",
                            suggestion = "أضف المصادر التراثية أو الفقهية وحدد المذهب ونوع المصنف وفهرسها ثم أعد البحث."
                        )
                    ),
                    hasSufficientEvidence = false,
                    heritageDisclaimer = "لا توجد مصادر شرعية مرفقة لإجراء التحليل الفقهي أو التراثي."
                )
            )
        }

        val contextBlocks = scopedHits.joinToString("\n\n") { ih ->
            val p = ih.hit.passage
            val pid = p.resolvedPassageId()
            val editionInfo = IslamicResearchEngine.formatEditionSummary(ih.source)
            val pageText = if (ih.heritageAssessment.requiresPageVerification) {
                "الترقيم غير محدد بطبعة (يُمنع الجزم برقم الصفحة)"
            } else {
                "ص ${p.pageNumber} (نظام الترقيم: ${ih.heritageAssessment.numberingSystem.labelAr})"
            }
            val hadithInfo = ih.hadithExtract?.let { h ->
                val gradePart = h.grading?.let { g -> " | الحكم الحديثي المنسوب: $g (${h.gradedByMuhaddith ?: ""})" }
                    ?: " | لا يوجد حكم حديثي منسوب لمحدّث مسمّى"
                " | [حديث: عدد الروايات=${h.narrations.size}$gradePart]"
            }.orEmpty()
            """
            [PASSAGE_ID: $pid | المذهب: ${ih.madhhab.name} (${ih.madhhab.labelAr}) | التصنيف: ${ih.workGenre.labelAr} | الطبقة: ${ih.passageLabel.name} (${ih.passageLabel.labelAr}) | المصدر: ${ih.source.title} | المؤلف: ${ih.source.author} | $pageText | الطبعة: $editionInfo$hadithInfo]
            ${p.text.trim()}
            """.trimIndent()
        }

        val notesBlock = if (researcherNotes.isNotEmpty()) {
            "\nملاحظات الباحث المسجلة (تُصنّف RESEARCHER_NOTE فقط ولا تُنسب للمذاهب):\n" +
                researcherNotes.joinToString("\n") { "- ${it.claimText}" }
        } else {
            ""
        }

        val prompt = """
            التحرير العلمي للمسألة الشرعية والتراثية (${project.title}):
            المسألة:
            $cleanQuestion

            المقاطع الشرعية والتراثية المسترجعة (مقتصرة على المصادر الإسلامية فقط):
            $contextBlocks
            $notesBlock

            القواعد المنهجية الملزمة:
            1. التزم بأمانة النسبة المذهبية: لا تنسب قول مذهب (مثل المالكي) إلى مذهب آخر، ولا تنسب اختيار عالم شخصي أو تعليق الشارح/المحشي/المحقق (SHARH/HASHIYA/TAHQIQ_NOTE) إلى مؤلف المتن الأصلي (MATN).
            2. افصل بصرامة في claimType:
               - النقل الحرفي -> QUOTE
               - قول العالم/الشارح -> POSITION
               - المعتمد في المذهب -> MADHHAB
               - الخلاف الفقهي -> DISAGREEMENT
               - ملاحظة الباحث -> RESEARCHER_NOTE
               - التركيب التحليلي الجامع -> AI_SYNTHESIS
            3. يُمنع دعوى الإجماع إلا إذا ورد نص صريح بالإجماع في المقاطع أعلاه.
            4. في الحديث النبوي: لا تختصر الإسناد بصمت، ولا تدمج الروايات المتعددة، ولا تنسب حكماً بالصحة أو الحسن أو الضعف ما لم يُنسب صراحة لمحدّث مسمّى في المقطع.
            5. في التوثيق التراثي: إذا كان نظام الترقيم UNKNOWN فلا تذكر رقم صفحة مجزوماً به.
            6. في القواعد الأصولية والفقهية: انقل نص القاعدة والدليل والاستثناءات بدقة دون تعميمها خارج نطاقها.
            7. إذا كانت الأدلة غير كافية، اجعل hasSufficientEvidence=false واضبط analysisNarrative إلى: "$INSUFFICIENT_EVIDENCE_MESSAGE".
        """.trimIndent()

        return executeWithResilience(tag = "Islamic research analysis") {
            val rawJson = if (islamicAnalysisInvoker != null) {
                islamicAnalysisInvoker.invoke(prompt)
            } else {
                islamicAnalysisModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            parseAndVerifyIslamicResult(
                rawJson = rawJson,
                researchQuestion = cleanQuestion,
                islamicHits = scopedHits,
                researcherNotes = researcherNotes
            )
        }
    }

    internal fun parseAndVerifyIslamicResult(
        rawJson: String,
        researchQuestion: String,
        islamicHits: List<IslamicRetrievedHit>,
        researcherNotes: List<IslamicClaim> = emptyList()
    ): IslamicAnalysisResult {
        val scopedHits = islamicHits.filter { IslamicResearchEngine.isIslamicSource(it.source) }
        val hitByPassageId = scopedHits.associateBy { it.hit.passage.resolvedPassageId() }
        val autoConflicts = IslamicResearchEngine.detectConflictingPassagePairs(scopedHits)
        val autoDisagreements = IslamicResearchEngine.detectMadhhabDisagreements(scopedHits)
        val json = JSONObject(rawJson)
        val hasEvidenceFlag = json.optBoolean("hasSufficientEvidence", false)

        val appliedArr = json.optJSONArray("appliedSources")
        val parsedApplied = buildList {
            if (appliedArr != null) {
                for (i in 0 until appliedArr.length()) {
                    val obj = appliedArr.optJSONObject(i) ?: continue
                    val pid = obj.optString("passageId").trim()
                    val matched = hitByPassageId[pid] ?: continue
                    add(
                        IslamicAppliedSource(
                            passageId = pid,
                            sourceId = matched.source.resolvedSourceId(),
                            documentTitle = matched.source.title,
                            pageNumber = matched.displayPageNumber,
                            pageDisplayLabel = matched.pageDisplayLabel,
                            pageVerificationRequired = matched.heritageAssessment.requiresPageVerification,
                            madhhab = matched.madhhab.name,
                            authorSchool = matched.authorSchool?.name,
                            workGenre = matched.workGenre.name,
                            sourceLabel = matched.passageLabel.name,
                            editionSummary = IslamicResearchEngine.formatEditionSummary(matched.source),
                            relevance = obj.optString("relevance").trim().take(400)
                        )
                    )
                }
            }
        }.ifEmpty {
            scopedHits.map { ih ->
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
        }

        val posArr = json.optJSONArray("madhhabPositions")
        val parsedPositions = buildList {
            if (posArr != null) {
                for (i in 0 until posArr.length()) {
                    val obj = posArr.optJSONObject(i) ?: continue
                    val posText = obj.optString("positionText").trim()
                    if (posText.isBlank()) continue
                    val rawPids = obj.optJSONArray("supportingPassageIds")
                    val validIds = buildList {
                        if (rawPids != null) {
                            for (j in 0 until rawPids.length()) {
                                val pid = rawPids.optString(j).trim()
                                if (pid in hitByPassageId) add(pid)
                            }
                        }
                    }.distinct()
                    if (validIds.isEmpty()) continue
                    val supHits = validIds.mapNotNull { hitByPassageId[it] }
                    val hitMadhhabs = supHits.map { it.madhhab }.filter { it != IslamicMadhhab.UNSPECIFIED }.distinct()
                    val reqMadhhab = IslamicMadhhab.fromRaw(obj.optString("madhhab"))
                    val resolvedMadhhab = when {
                        hitMadhhabs.size == 1 -> hitMadhhabs.first()
                        reqMadhhab != null && reqMadhhab in hitMadhhabs -> reqMadhhab
                        hitMadhhabs.size > 1 -> IslamicMadhhab.COMPARATIVE
                        else -> reqMadhhab ?: IslamicMadhhab.UNSPECIFIED
                    }
                    val hasCommentary = supHits.any {
                        it.passageLabel in setOf(
                            IslamicPassageLabel.SHARH,
                            IslamicPassageLabel.HASHIYA,
                            IslamicPassageLabel.TAHQIQ_NOTE
                        )
                    }
                    add(
                        MadhhabPositionEntry(
                            madhhab = resolvedMadhhab.name,
                            scholarOrSource = obj.optString("scholarOrSource").trim()
                                .ifBlank { supHits.first().source.author.ifBlank { supHits.first().source.title } }
                                .take(200),
                            positionText = posText.take(1000),
                            isScholarPersonalPosition = obj.optBoolean("isScholarPersonalPosition", hasCommentary) || hasCommentary,
                            supportingPassageIds = validIds
                        )
                    )
                }
            }
        }

        val disArr = json.optJSONArray("disagreements")
        val modelDisagreements = buildList {
            if (disArr != null) {
                for (i in 0 until disArr.length()) {
                    val obj = disArr.optJSONObject(i) ?: continue
                    val issue = obj.optString("issue").trim()
                    if (issue.isBlank()) continue
                    val rawPids = obj.optJSONArray("passageIds")
                    val validIds = buildList {
                        if (rawPids != null) {
                            for (j in 0 until rawPids.length()) {
                                val pid = rawPids.optString(j).trim()
                                if (pid in hitByPassageId) add(pid)
                            }
                        }
                    }.distinct()
                    if (validIds.isEmpty()) continue
                    val rawPositions = obj.optJSONArray("positions")
                    val posList = buildList {
                        if (rawPositions != null) {
                            for (j in 0 until rawPositions.length()) {
                                val pt = rawPositions.optString(j).trim()
                                if (pt.isNotBlank()) add(pt.take(500))
                            }
                        }
                    }
                    val scopeRaw = obj.optString("scope").trim().uppercase()
                    val scope = if (scopeRaw == "SAME_MADHHAB") "SAME_MADHHAB" else "CROSS_MADHHAB"
                    add(
                        IslamicDisagreement(
                            issue = issue.take(400),
                            scope = scope,
                            positions = posList,
                            passageIds = validIds
                        )
                    )
                }
            }
        }
        val mergedDisagreements = (modelDisagreements + autoDisagreements)
            .distinctBy { "${it.scope}|${it.passageIds.sorted().joinToString(",")}" }

        val safeguardUncertainties = mutableListOf<IslamicUncertainty>()
        val claimsArr = json.optJSONArray("claims")
        val verifiedClaims = buildList {
            if (claimsArr != null) {
                for (i in 0 until claimsArr.length()) {
                    val obj = claimsArr.optJSONObject(i) ?: continue
                    val claimText = obj.optString("claimText").trim()
                    if (claimText.isBlank()) continue

                    val rawPids = obj.optJSONArray("passageIds")
                    val validSupporting = buildList {
                        if (rawPids != null) {
                            for (j in 0 until rawPids.length()) {
                                val pid = rawPids.optString(j).trim()
                                if (pid in hitByPassageId) add(pid)
                            }
                        }
                    }.distinct()
                    if (validSupporting.isEmpty()) continue

                    val supportingHits = validSupporting.mapNotNull { hitByPassageId[it] }

                    // Safeguard: block ungrounded ijma' claim unless explicit ijma' passage retrieved
                    if (IslamicResearchEngine.claimsUngroundedIjma(claimText, scopedHits)) {
                        safeguardUncertainties.add(
                            IslamicUncertainty(
                                issue = "تحفظ منهجي: دعوى إجماع غير مسندة",
                                reason = "تم استبعاد ادعاء يقرر الإجماع لعدم ورود نص إجماع صريح في المقاطع المسترجعة."
                            )
                        )
                        continue
                    }

                    // Safeguard: block ungrounded hadith grading without a named muhaddith
                    if (IslamicResearchEngine.claimsUngroundedHadithGrade(claimText, supportingHits)) {
                        safeguardUncertainties.add(
                            IslamicUncertainty(
                                issue = "تحفظ حديثي: حكم على الحديث دون محدّث مسمّى",
                                reason = "يُمنع الجزم بدرجة الحديث (صحيح/حسن/ضعيف) ما لم يُنسب لمحدّث مسمّى في المصدر المعتمد."
                            )
                        )
                        continue
                    }

                    val requestedType = obj.optString("claimType").trim()
                        .takeIf { it.isNotEmpty() }
                        ?.let { IslamicClaimType.fromRaw(it) }
                    val enforcedType = IslamicResearchEngine.enforceClaimType(requestedType, supportingHits)

                    // Enforce faithful madhhab attribution (never attribute e.g. MALIKI to HANAFI)
                    val supportingMadhhabs = supportingHits
                        .map { it.madhhab }
                        .filter { it != IslamicMadhhab.UNSPECIFIED }
                        .distinct()
                    val requestedMadhhab = IslamicMadhhab.fromRaw(obj.optString("madhhabAttribution"))
                    val resolvedAttribution = when {
                        supportingMadhhabs.size == 1 -> supportingMadhhabs.first().name
                        supportingMadhhabs.size > 1 && requestedMadhhab != null && requestedMadhhab in supportingMadhhabs -> requestedMadhhab.name
                        else -> IslamicResearchEngine.resolveMadhhabAttribution(supportingHits)
                    }

                    val rawConflicts = obj.optJSONArray("conflictingPassageIds")
                    val modelConflictIds = buildSet {
                        if (rawConflicts != null) {
                            for (j in 0 until rawConflicts.length()) {
                                val pid = rawConflicts.optString(j).trim()
                                if (pid in hitByPassageId && pid !in validSupporting) add(pid)
                            }
                        }
                        for (supId in validSupporting) {
                            autoConflicts[supId].orEmpty().forEach { conflictId ->
                                if (conflictId !in validSupporting) add(conflictId)
                            }
                        }
                    }.toList()

                    val commentaryHits = supportingHits.filter {
                        it.passageLabel in setOf(
                            IslamicPassageLabel.SHARH,
                            IslamicPassageLabel.HASHIYA,
                            IslamicPassageLabel.TAHQIQ_NOTE,
                            IslamicPassageLabel.TAKHRIJ
                        )
                    }
                    val attributionNote = if (commentaryHits.isNotEmpty()) {
                        val labelsDesc = commentaryHits.map { it.passageLabel.labelAr }.distinct().joinToString(" / ")
                        "مأخوذ من طبقة ($labelsDesc) — يُفصل عن متن المؤلف الأصلي."
                    } else {
                        ""
                    }

                    val conf = RuleConfidence.fromWireValue(obj.optString("confidence"))
                    add(
                        IslamicClaim(
                            claimText = claimText.take(1200),
                            claimType = enforcedType.name,
                            madhhabAttribution = resolvedAttribution,
                            passageIds = validSupporting,
                            supportingPassageIds = validSupporting,
                            conflictingPassageIds = modelConflictIds,
                            confidence = conf.name,
                            attributionNote = attributionNote
                        )
                    )
                }
            }
            addAll(researcherNotes.map { note ->
                note.copy(claimType = IslamicClaimType.RESEARCHER_NOTE.name)
            })
        }

        val uncertainties = buildList {
            val uncArr = json.optJSONArray("uncertainties")
            if (uncArr != null) {
                for (i in 0 until uncArr.length()) {
                    val obj = uncArr.optJSONObject(i) ?: continue
                    val issue = obj.optString("issue").trim()
                    val reason = obj.optString("reason").trim()
                    if (issue.isNotBlank() || reason.isNotBlank()) {
                        add(IslamicUncertainty(issue = issue.take(400), reason = reason.take(800)))
                    }
                }
            }
            addAll(safeguardUncertainties)

            scopedHits.distinctBy { it.source.resolvedSourceId() }.forEach { ih ->
                if (!ih.source.madhhabConfirmed) {
                    add(
                        IslamicUncertainty(
                            issue = "تأكيد المذهب مطلوب: ${ih.source.title}",
                            reason = "لم يؤكّد الباحث الانتماء المذهبي للمصدر يدوياً بعد؛ لا يُستنتج المذهب تلقائياً من اسم المؤلف فقط."
                        )
                    )
                }
                if (ih.heritageAssessment.requiresPageVerification) {
                    add(
                        IslamicUncertainty(
                            issue = "تحفظ توثيقي (رقم الصفحة): ${ih.source.title}",
                            reason = IslamicResearchEngine.PAGE_VERIFICATION_FLAG
                        )
                    )
                }
            }
            if (mergedDisagreements.isNotEmpty()) {
                add(
                    IslamicUncertainty(
                        issue = "تعدد أقوال وخلاف فقهي مرصود",
                        reason = "تم حفظ الأقوال المختلفة ومواضع الخلاف دون ترجيح آلي؛ القرار الفقهي والعلمي للباحث."
                    )
                )
            }
        }.distinctBy { "${it.issue}|${it.reason}" }

        val missingArr = json.optJSONArray("missingEvidence")
        val missingList = buildList {
            if (missingArr != null) {
                for (i in 0 until missingArr.length()) {
                    val obj = missingArr.optJSONObject(i) ?: continue
                    val issue = obj.optString("issue").trim()
                    val suggestion = obj.optString("suggestion").trim()
                    if (issue.isNotBlank() || suggestion.isNotBlank()) {
                        add(IslamicMissingEvidence(issue = issue.take(400), suggestion = suggestion.take(800)))
                    }
                }
            }
        }

        val groundedClaimsCount = verifiedClaims.count { it.supportingPassageIds.isNotEmpty() }
        val sufficient = hasEvidenceFlag && groundedClaimsCount > 0
        val rawNarrative = json.optString("analysisNarrative").trim()
        val finalNarrative = if (!sufficient) {
            INSUFFICIENT_EVIDENCE_MESSAGE
        } else {
            rawNarrative.ifBlank { INSUFFICIENT_EVIDENCE_MESSAGE }
        }

        val unknownNumberingCount = scopedHits.distinctBy { it.source.resolvedSourceId() }
            .count { it.heritageAssessment.requiresPageVerification }
        val disclaimer = if (unknownNumberingCount > 0) {
            "تنبيه التوثيق التراثي: يوجد $unknownNumberingCount مصدر(مصادر) بنظام ترقيم غير محدد (UNKNOWN)؛ ${IslamicResearchEngine.PAGE_VERIFICATION_FLAG}."
        } else {
            "تم فصل النصوص المذهبية وطبقات المتن والشرح والتحقيق، والاحتفاظ بالخلافات الفقهية؛ قرار الإدراج النهائي بيد الباحث."
        }

        return IslamicAnalysisResult(
            researchQuestion = researchQuestion,
            appliedSources = parsedApplied,
            madhhabPositions = parsedPositions,
            disagreements = mergedDisagreements,
            analysisNarrative = finalNarrative,
            claims = verifiedClaims,
            uncertainties = uncertainties,
            missingEvidence = missingList,
            hasSufficientEvidence = sufficient,
            heritageDisclaimer = disclaimer
        )
    }

    override suspend fun analyzeResearchGaps(
        project: ResearchProject,
        query: String,
        analyzedStudies: List<PreviousStudyRecord>,
        analyzedPassages: List<SourcePassage>,
        minRequiredStudies: Int
    ): Result<GapAnalysisResult> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "يرجى تحديد موضوع البحث أو الكلمات المفتاحية لتحليل الفجوة البحثية."
                )
            )
        }

        val eligibility = PreviousStudiesEngine.checkGapAnalysisEligibility(
            studies = analyzedStudies,
            minStudies = minRequiredStudies
        )
        if (!eligibility.eligible) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = eligibility.reasonAr
                        ?: "عدد الدراسات المحللة بالكامل غير كافٍ لتحليل الفجوة."
                )
            )
        }

        val fullTextStudies = eligibility.analyzedStudies
        val scopedPassages = PreviousStudiesEngine.filterPassagesForGapAnalysis(
            analyzedStudies = fullTextStudies,
            allPassages = analyzedPassages
        )
        if (scopedPassages.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "لا توجد مقاطع نصية مفهرسة للدراسات المحللة بالكامل؛ يُرجى فهرسة نصوص الدراسات أولاً."
                )
            )
        }

        val keywords = ArabicTextNormalizer.tokenize(cleanQuery, maxTokens = 25)
            .ifEmpty { listOf(cleanQuery) }
        val studyBySourceId = fullTextStudies.associateBy { it.sourceId }

        val passagesBlock = scopedPassages.take(40).joinToString("\n\n") { passage ->
            val st = studyBySourceId[passage.sourceId]
            val studyId = st?.resolvedStudyId().orEmpty()
            "[STUDY_ID: $studyId | SOURCE_ID: ${passage.sourceId} | PASSAGE_ID: ${passage.resolvedPassageId()} | الدراسة: ${st?.title ?: passage.documentTitle} | المؤلف: ${st?.author ?: passage.author} | ص ${passage.pageNumber}]\n${passage.text.trim()}"
        }

        val prompt = """
            تحليل فرضيات الفجوة البحثية المحتملة لمشروع (${project.title}):
            استعلام الباحث والكلمات المفتاحية:
            $cleanQuery

            الدراسات المحللة بالكامل (FULLTEXT_ANALYZED) المشمولة حصراً في هذا الفحص:
            ${fullTextStudies.joinToString("\n") { "- [STUDY_ID: ${it.resolvedStudyId()}] ${it.title} (${it.author}, ${it.year}) | المنهج: ${it.methodology.orEmpty()}" }}

            مقاطع هذه الدراسات فقط:
            $passagesBlock

            الضوابط المنهجية الصارمة:
            1. هذا التطبيق لا يبحث في قواعد البيانات الخارجية (databasesUsed = NONE)، ويعتمد حصراً على مكتبة الباحث المرفقة أعلاه.
            2. كل فجوة تذكرها هي فرضية احتمالية (HYPOTHESIS) وليست حقيقة قطعية.
            3. يُمنع منعاً باتاً ادعاء أن الموضوع لم يُدرس من قبل أو أنه جديد تماماً؛ بل يُصاغ بحدود المكتبة المتاحة مع التوصية بالتحقق الخارجي.
        """.trimIndent()

        return executeWithResilience(tag = "Previous studies gap analysis") {
            val rawJson = if (gapAnalysisInvoker != null) {
                gapAnalysisInvoker.invoke(prompt)
            } else {
                gapAnalysisModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            parseAndVerifyGapAnalysis(
                rawJson = rawJson,
                analyzedStudies = fullTextStudies,
                keywordsUsed = keywords
            )
        }
    }

    internal fun parseAndVerifyGapAnalysis(
        rawJson: String,
        analyzedStudies: List<PreviousStudyRecord>,
        keywordsUsed: List<String>
    ): GapAnalysisResult {
        val json = JSONObject(rawJson)
        val gapsArr = json.optJSONArray("possibleGaps")
        val rawGaps = buildList {
            if (gapsArr != null) {
                for (i in 0 until gapsArr.length()) {
                    val obj = gapsArr.optJSONObject(i) ?: continue
                    val title = obj.optString("gapTitle").trim()
                    val desc = obj.optString("gapDescription").trim()
                    val idsArr = obj.optJSONArray("supportingStudyIds")
                    val ids = buildList {
                        if (idsArr != null) {
                            for (j in 0 until idsArr.length()) {
                                val sid = idsArr.optString(j).trim()
                                if (sid.isNotBlank()) add(sid)
                            }
                        }
                    }
                    if (title.isNotBlank() || desc.isNotBlank()) {
                        add(
                            ResearchGapHypothesis(
                                gapTitle = title,
                                gapDescription = desc,
                                supportingStudyIds = ids
                            )
                        )
                    }
                }
            }
        }
        return PreviousStudiesEngine.sanitizeGapAnalysisResult(
            analyzedStudies = analyzedStudies,
            keywordsUsed = keywordsUsed,
            rawGaps = rawGaps
        )
    }

    override suspend fun analyzeComparativeQuestion(
        project: ResearchProject,
        comparativeQuestion: String,
        legalSession: LegalAnalysisSession?,
        islamicSession: IslamicAnalysisSession?
    ): Result<ComparativeAnalysisOutput> {
        val cleanQuestion = comparativeQuestion.trim()
        if (cleanQuestion.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "يرجى كتابة الإشكالية أو المسألة المقارنة أولاً."
                )
            )
        }

        val readiness = ComparativeResearchEngine.checkOrchestrationReadiness(
            legalSession = legalSession,
            islamicSession = islamicSession
        )
        if (!readiness.ready || legalSession == null || islamicSession == null) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = readiness.reasonAr ?: ComparativeResearchEngine.BOTH_SIDES_REQUIRED_MESSAGE
                )
            )
        }

        val legalSourcesBlock = legalSession.appliedSources.joinToString("\n") { src ->
            "- [LEGAL_PASSAGE_ID: ${src.passageId}] ${src.documentTitle} | التصنيف: ${src.sourceClassEnum()?.labelAr ?: src.sourceClass} (مرتبة ${src.sourceClassEnum()?.priorityTier ?: "?"}) | الحالة الزمنية: ${src.temporalStatusEnum().labelAr} | ص ${src.pageNumber} | الصلة: ${src.relevance}"
        }.ifBlank { "- لا توجد مقاطع قانونية مسجلة" }

        val legalClaimsBlock = legalSession.claims.joinToString("\n") { c ->
            "- [${c.statementKind}] ${c.claimText} | مقاطع: ${c.supportingPassageIds.ifEmpty { c.passageIds }.joinToString(",")}"
        }.ifBlank { "- لا توجد تقارير قانونية مفصلة" }

        val islamicSourcesBlock = islamicSession.appliedSources.joinToString("\n") { src ->
            val madhhabLabel = IslamicMadhhab.fromRaw(src.madhhab)?.labelAr ?: src.madhhab
            val layerLabel = IslamicPassageLabel.fromRaw(src.sourceLabel).labelAr
            "- [ISLAMIC_PASSAGE_ID: ${src.passageId}] ${src.documentTitle} | المذهب: $madhhabLabel | الطبقة: $layerLabel | ${src.pageDisplayLabel} | الصلة: ${src.relevance}"
        }.ifBlank { "- لا توجد مقاطع شرعية مسجلة" }

        val madhhabPositionsBlock = islamicSession.madhhabPositions.joinToString("\n") { p ->
            val madhhabLabel = IslamicMadhhab.fromRaw(p.madhhab)?.labelAr ?: p.madhhab
            "- [$madhhabLabel / ${p.scholarOrSource}] ${p.positionText} | مقاطع: ${p.supportingPassageIds.joinToString(",")}"
        }.ifBlank { "- لا توجد أقوال مذهبية مجدولة" }

        val disagreementsBlock = islamicSession.disagreements.joinToString("\n") { d ->
            "- [${d.scope}] ${d.issue}: ${d.positions.joinToString(" | ")} (مقاطع: ${d.passageIds.joinToString(",")})"
        }.ifBlank { "- لا يوجد خلاف فقهي مرصود" }

        val prompt = """
            البحث المقارن المنسّق بين القانون التونسي والعلوم الإسلامية (الباب 16) — مشروع: ${project.title}
            الإشكالية المقارنة الجامعة:
            $cleanQuestion

            === المحور 1: مخرجات محرك القانون التونسي المستقل (ID: ${legalSession.resolvedAnalysisId()}) ===
            السؤال القانوني التونسي: ${legalSession.legalQuestion}
            الخلاصة القانونية: ${legalSession.analysisNarrative}
            المصادر القانونية المطبقة:
            $legalSourcesBlock
            النتائج القانونية المصنفة:
            $legalClaimsBlock

            === المحور 2: مخرجات محرك العلوم الإسلامية المستقل (ID: ${islamicSession.resolvedAnalysisId()}) ===
            المسألة الشرعية: ${islamicSession.researchQuestion}
            الخلاصة الشرعية: ${islamicSession.analysisNarrative}
            المصادر الشرعية والتراثية المطبقة:
            $islamicSourcesBlock
            أقوال المذاهب والعلماء:
            $madhhabPositionsBlock
            مواضع الخلاف الفقهي المحفوظة:
            $disagreementsBlock

            القواعد الصارمة للتركيب المقارن:
            1. تمنع المقارنة من دمج المحورين أو تجاوز مخرجات كل محرك؛ انطلق فقط مما ثبت في المحور 1 والمحور 2 أعلاه.
            2. التزم بضابط عدم الإسقاط الاصطلاحي: بيّن في terminologyMappings الفروق المفهومية بين المصطلح التشريعي التونسي والمصطلح الفقهي التراثي وحذّر من الإسقاط.
            3. افصل في pointsOfAgreement و pointsOfDifference بين ما يرجع إلى legalPassageIds (من المحور 1 فقط) وما يرجع إلى islamicPassageIds (من المحور 2 فقط).
            4. لا ترجّح آلياً بين المذاهب ولا تغفل التحفظات الزمنية في القانون التونسي ولا تحفظات الترقيم التراثي في المصادر الشرعية.
            5. اذكر أسباب التباين (تشريعية، أصولية، مقاصدية، تاريخية، مذهبية) بموضوعية مع إبقاء الترجيح والخاتمة بيد الباحث.
        """.trimIndent()

        return executeWithResilience(tag = "Comparative orchestration analysis") {
            val rawJson = if (comparativeAnalysisInvoker != null) {
                comparativeAnalysisInvoker.invoke(prompt)
            } else {
                comparativeAnalysisModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            parseAndVerifyComparativeResult(
                rawJson = rawJson,
                comparativeQuestion = cleanQuestion,
                legalSession = legalSession,
                islamicSession = islamicSession
            )
        }
    }

    internal fun parseAndVerifyComparativeResult(
        rawJson: String,
        comparativeQuestion: String,
        legalSession: LegalAnalysisSession,
        islamicSession: IslamicAnalysisSession
    ): ComparativeAnalysisOutput {
        val json = JSONObject(rawJson)
        val hasEvidenceFlag = json.optBoolean("hasSufficientEvidence", true)

        val mapArr = json.optJSONArray("terminologyMappings")
        val rawMappings = buildList {
            if (mapArr != null) {
                for (i in 0 until mapArr.length()) {
                    val obj = mapArr.optJSONObject(i) ?: continue
                    add(
                        ComparativeTermMapping(
                            legalTerm = obj.optString("legalTerm").trim(),
                            islamicTerm = obj.optString("islamicTerm").trim(),
                            scopeDifference = obj.optString("scopeDifference").trim(),
                            projectionWarning = obj.optString("projectionWarning").trim()
                        )
                    )
                }
            }
        }

        fun parsePointsArray(key: String): List<ComparativePoint> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val lIdsArr = obj.optJSONArray("legalPassageIds")
                    val lIds = buildList {
                        if (lIdsArr != null) {
                            for (j in 0 until lIdsArr.length()) {
                                val s = lIdsArr.optString(j).trim()
                                if (s.isNotBlank()) add(s)
                            }
                        }
                    }
                    val iIdsArr = obj.optJSONArray("islamicPassageIds")
                    val iIds = buildList {
                        if (iIdsArr != null) {
                            for (j in 0 until iIdsArr.length()) {
                                val s = iIdsArr.optString(j).trim()
                                if (s.isNotBlank()) add(s)
                            }
                        }
                    }
                    val cause = obj.optString("divergenceCause").trim()
                        .takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                    add(
                        ComparativePoint(
                            title = obj.optString("title").trim(),
                            legalPositionSummary = obj.optString("legalPositionSummary").trim(),
                            islamicPositionSummary = obj.optString("islamicPositionSummary").trim(),
                            divergenceCause = cause,
                            legalPassageIds = lIds,
                            islamicPassageIds = iIds
                        )
                    )
                }
            }
        }

        val rawAgreements = parsePointsArray("pointsOfAgreement")
        val rawDifferences = parsePointsArray("pointsOfDifference")
        val rawSynthesis = json.optString("comparativeSynthesis").trim()

        val warnArr = json.optJSONArray("methodologicalWarnings")
        val rawWarnings = buildList {
            if (warnArr != null) {
                for (i in 0 until warnArr.length()) {
                    val s = warnArr.optString(i).trim()
                    if (s.isNotBlank()) add(s)
                }
            }
        }

        return ComparativeResearchEngine.sanitizeComparativeResult(
            comparativeQuestion = comparativeQuestion,
            legalSession = legalSession,
            islamicSession = islamicSession,
            rawMappings = rawMappings,
            rawAgreements = rawAgreements,
            rawDifferences = rawDifferences,
            rawSynthesis = rawSynthesis,
            rawWarnings = rawWarnings,
            hasSufficientEvidenceFlag = hasEvidenceFlag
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
    ): Result<LanguageReviewOutput> {
        val partBNotices = if (!requestedInstruction.isNullOrBlank()) {
            LanguageStyleReviewEngine.detectOutOfScopePartB("", requestedInstruction)
        } else {
            emptyList()
        }
        if (partBNotices.isNotEmpty()) {
            val baseRef = LanguageStyleReviewEngine.analyzeOffline(
                project = project,
                scope = scope,
                sections = sections,
                targetSectionId = targetSectionId,
                targetParagraphIndex = targetParagraphIndex,
                targetSentenceIndex = targetSentenceIndex,
                requestedInstruction = requestedInstruction
            )
            return Result.success(baseRef)
        }

        val activeSections = when (scope) {
            ReviewScope.SENTENCE, ReviewScope.PARAGRAPH, ReviewScope.SECTION -> {
                val chosen = sections.firstOrNull { it.id == targetSectionId } ?: sections.firstOrNull()
                if (chosen != null) listOf(chosen) else emptyList()
            }
            ReviewScope.CHAPTER, ReviewScope.FULL_RESEARCH -> sections.filter { it.content.isNotBlank() }
        }

        if (activeSections.isEmpty() || activeSections.all { it.content.isBlank() }) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "لا يوجد نص عربي مكتوب في النطاق المحدد للمراجعة اللغوية والأسلوبية."
                )
            )
        }

        val registerGuidance = LanguageStyleReviewEngine.disciplineRegisterGuidance(project.disciplineEnum())
        val contentPayload = buildString {
            for (sec in activeSections) {
                appendLine("=== [SECTION_ID: ${sec.id}] ${sec.title} ===")
                val paras = LanguageStyleReviewEngine.splitParagraphs(sec.content)
                when (scope) {
                    ReviewScope.SENTENCE -> {
                        val p = paras.firstOrNull { it.paragraphIndex == targetParagraphIndex } ?: paras.firstOrNull()
                        val s = p?.let { LanguageStyleReviewEngine.splitSentences(it).getOrNull(targetSentenceIndex) ?: LanguageStyleReviewEngine.splitSentences(it).firstOrNull() }
                        if (p != null && s != null) {
                            appendLine("[P${p.paragraphIndex}] ${s.text}")
                        }
                    }
                    ReviewScope.PARAGRAPH -> {
                        val p = paras.firstOrNull { it.paragraphIndex == targetParagraphIndex } ?: paras.firstOrNull()
                        if (p != null) {
                            appendLine("[P${p.paragraphIndex}] ${p.text}")
                        }
                    }
                    ReviewScope.SECTION, ReviewScope.CHAPTER, ReviewScope.FULL_RESEARCH -> {
                        paras.forEach { p ->
                            appendLine("[P${p.paragraphIndex}] ${p.text}")
                        }
                    }
                }
            }
        }.trim()

        val prompt = """
            المراجعة الأكاديمية للغة والأسلوب فقط (الباب الثامن — الجزء أ فقط) — مشروع: ${project.title}
            التخصص العلمي: ${project.disciplineEnum().labelAr}
            $registerGuidance
            مستوى المراجعة: ${scope.labelAr} (${scope.name})

            النص المطلوب فحصه:
            $contentPayload

            القواعد الصارمة:
            1. اقتصر حصراً على المراجعة اللغوية والأسلوبية وفق الفئات الـ13:
               GRAMMAR (نحو)، MORPHOLOGY (صرف)، SPELLING (إملاء)، PUNCTUATION (ترقيم)، SENTENCE_STRUCTURE (بناء الجملة)، CLARITY (وضوح)، WORDINESS (حشو)، REPETITION (تكرار)، TRANSITION (انتقال)، COHESION (تماسك الفقرة)، LITERAL_TRANSLATION (ترجمة حرفية)، ARTIFICIAL_CONSTRUCTION (تركيب اصطناعي)، GENERIC_AI_STYLE (أسلوب آلي نمطي).
            2. يُمنع منعاً باتاً تقديم أي ملاحظات منهجية أو علمية أو اصطلاحية أو هيكلية أو متعلقة بدليل الجامعة (تلك تابعة للجزء ب وتُرفض).
            3. التزم بالفصحى الأكاديمية الطبيعية الملائمة لتخصص البحث مع حفظ المعنى الأصلي للباحث تماماً.
            4. اجعل explanation جملة عربية واحدة واضحة لكل مقترح، وأدرج originalText حرفياً كما ورد في المتن.
        """.trimIndent()

        return executeWithResilience(tag = "Language and style review (${scope.name})") {
            val rawJson = if (languageReviewInvoker != null) {
                languageReviewInvoker.invoke(prompt)
            } else {
                languageReviewModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            val json = JSONObject(rawJson)
            val arr = json.optJSONArray("suggestions")
            val rawCandidates = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            RawLanguageSuggestionCandidate(
                                sectionId = obj.optString("sectionId").trim(),
                                paragraphIndex = obj.optInt("paragraphIndex", 0),
                                originalText = obj.optString("originalText"),
                                proposedText = obj.optString("proposedText"),
                                issueTypeRaw = obj.optString("issueType"),
                                explanation = obj.optString("explanation"),
                                severityRaw = obj.optString("severity")
                            )
                        )
                    }
                }
            }
            LanguageStyleReviewEngine.sanitizeAiCandidates(
                project = project,
                scope = scope,
                sections = activeSections,
                candidates = rawCandidates,
                requestedInstruction = requestedInstruction
            )
        }
    }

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
    ): Result<LanguageReviewOutput> {
        if (!dimension.isPartB) {
            return reviewLanguageAndStyle(
                project = project,
                scope = scope,
                sections = sections,
                targetSectionId = targetSectionId
            )
        }

        val allowedIssues = AcademicIssueType.forDimension(dimension).joinToString("، ") { it.name }
        val sectionsText = sections.joinToString("\n\n") { sec ->
            "=== [SECTION_ID: ${sec.id}] ${sec.title} (outlineNodeId=${sec.outlineNodeId.orEmpty()}) ===\n${sec.content.take(4000)}"
        }
        val extraContext = when (dimension) {
            ReviewDimension.METHODOLOGY -> """
                المنهج الرئيسي المعلن: ${profile.primaryMethodology}
                المناهج المساعدة: ${profile.secondaryMethodologies.joinToString("، ")}
                التخصص: ${profile.disciplineEnum().labelAr} | النظام/المذهب: ${profile.legalSystemOrMadhhab.orEmpty()}
            """.trimIndent()
            ReviewDimension.SCIENCE -> """
                الهوامش المسجلة (${footnotes.size}): ${footnotes.take(15).joinToString(" | ") { "${it.resolvedFootnoteId()}->src=${it.sourceId.orEmpty()}(ص${it.citedPage ?: 0})" }}
                المقاطع المصدرية المتاحة (${passages.size}): ${passages.take(12).joinToString(" | ") { "${it.resolvedPassageId()}[${it.documentTitle}]: ${it.text.take(120)}" }}
                قاعدة صارمة: يُمنع إعلان خطأ العزو دون تحديد linkedPassageId متاح، وإذا غاب النص استخدم UNVERIFIED_AGAINST_SOURCE.
            """.trimIndent()
            ReviewDimension.TERMINOLOGY -> """
                التخصص المنهجي: ${profile.disciplineEnum().labelAr}
                المصطلحات المركزية المعتمدة: ${profile.centralTerms.joinToString(" | ") { "${it.canonicalTerm} (متباينات: ${it.conflictingVariants.joinToString("،")})" }}
                المصادر المعتمدة: ${sources.take(10).joinToString("، ") { it.title }}
                قاعدة صارمة: لا تخطّئ أي مصطلح إلا بالإحالة إلى المصطلحات المركزية أو مصدر معتمد.
            """.trimIndent()
            ReviewDimension.STRUCTURE -> """
                عناصر الخطة العلمية (${outlineNodes.size}): ${outlineNodes.joinToString(" | ") { "${it.id}:${it.levelEnum().labelAr}:${it.title}" }}
                قاعدة صارمة: المراجعة استشارية فقط ولا تعدّل الخطة أو المتن.
            """.trimIndent()
            ReviewDimension.GUIDE_COMPLIANCE -> """
                قواعد الدليل المستخرجة (${extractedRules.size}): ${extractedRules.joinToString(" | ") { "${it.id}[${it.researcherApproval}/${it.confidence}/${it.category}]: ${it.ruleText.take(120)}" }}
                قاعدة صارمة: أي قاعدة غير معتمدة أو منخفضة الثقة تُوسَم بـ GUIDE_RULE_UNVERIFIED ولا تُعدّ مخالفة.
            """.trimIndent()
            else -> ""
        }

        val prompt = """
            المراجعة الأكاديمية المتخصصة — الجزء ب (البُعد: ${dimension.labelAr})
            المشروع: ${project.title} | النطاق: ${scope.labelAr}
            $extraContext

            المقاطع المستهدفة:
            $sectionsText

            الفئات المسموح بها لهذا البُعد فقط:
            $allowedIssues
        """.trimIndent()

        return executeWithResilience(tag = "Academic review (${dimension.name}/${scope.name})") {
            val rawJson = if (academicReviewInvoker != null) {
                academicReviewInvoker.invoke(prompt)
            } else {
                academicReviewModel.generateContent(prompt).text
            } ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")

            val json = JSONObject(rawJson)
            val arr = json.optJSONArray("suggestions")
            val rawCandidates = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            RawLanguageSuggestionCandidate(
                                sectionId = obj.optString("sectionId").trim(),
                                paragraphIndex = obj.optInt("paragraphIndex", 0),
                                originalText = obj.optString("originalText"),
                                proposedText = obj.optString("proposedText"),
                                issueTypeRaw = obj.optString("issueType"),
                                explanation = obj.optString("explanation"),
                                severityRaw = obj.optString("severity"),
                                linkedFootnoteId = obj.optString("linkedFootnoteId").takeIf { it.isNotBlank() },
                                linkedPassageId = obj.optString("linkedPassageId").takeIf { it.isNotBlank() },
                                linkedGuideRuleId = obj.optString("linkedGuideRuleId").takeIf { it.isNotBlank() },
                                targetOutlineNodeId = obj.optString("targetOutlineNodeId").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
            AcademicReviewEngine.sanitizeAiCandidatesForDimension(
                project = project,
                dimension = dimension,
                scope = scope,
                sections = sections,
                candidates = rawCandidates,
                passages = passages,
                footnotes = footnotes,
                extractedRules = extractedRules,
                legacyRules = legacyGuideRules
            )
        }
    }

    override suspend fun generateTextEmbedding(
        text: String,
        modelName: String
    ): Result<List<Double>> {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "النص فارغ ولا يمكن توليد تضمين دلالي له."
                )
            )
        }
        if (embeddingInvoker != null) {
            return executeWithResilience(tag = "Text embedding ($modelName)") {
                embeddingInvoker.invoke(cleanText, modelName)
                    ?: throw IllegalStateException("لم يُعد مخدم التضمين أي متجه.")
            }
        }
        // Real Firebase AI Logic / Vertex AI embedding runtime is not available with placeholder google-services.json
        return Result.failure(
            RasheedAiException(
                category = AiErrorCategory.OTHER,
                userMessage = "البحث الدلالي بالتضمينات ($modelName) مهيأ معمارياً ولكنه يتطلب تفعيل إعدادات Firebase الحقيقية."
            )
        )
    }

    private val externalSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.1f
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val exploratoryDraftModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.25f
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val urlContextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.1f
            },
            tools = listOf(Tool.urlContext()),
            systemInstruction = content {
                text(RASHEED_SYSTEM_INSTRUCTION)
            }
        )
    }

    override suspend fun searchExternalSources(
        query: String,
        tab: ExternalSearchTab
    ): Result<List<ExternalSourceCandidate>> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "يرجى إدخال عبارة البحث العلمي أولاً."
                )
            )
        }

        val restrictedQuery = ExternalConnectorPolicy.buildDomainRestrictedSearchQuery(cleanQuery, tab)
        val allowedDomainsText = tab.allowedDomains.joinToString(", ")
        val prompt = """
            استخدم أداة البحث (Google Search Grounding) للبحث الحصري ضمن النطاقات التالية فقط: $allowedDomainsText.
            استعلام البحث المقيّد:
            $restrictedQuery

            التعليمات الإلزامية:
            1. التزم حصراً بنتائج من النطاقات المسموح بها: $allowedDomainsText. لا تُدرج أي رابط من خارجها.
            2. أرجع قائمة JSON صالحة فقط بدون أي نص إضافي، بالصيغة التالية:
            [
              {
                "title": "عنوان الصفحة أو الباب أو الفصل",
                "directUrl": "الرابط المباشر الكامل للصفحة",
                "snippet": "مقتطف نصي موجز من النتيجة",
                "citation": "توثيق ببليوغرافي أولي (الموقع / الكتاب / المجلة / رقم الفصل أو الجزء)"
              }
            ]
            3. لا تخترع روابط غير موجودة في نتائج البحث. إذا لم تجد نتائج ضمن النطاقات المسموحة أرجع [].
        """.trimIndent()

        val searchResult = executeWithResilience(
            tag = "External search (${tab.name})",
            backoffSchedule = externalSearchRetryBackoffMs
        ) {
            if (externalSearchInvoker != null) {
                val raw = externalSearchInvoker.invoke(prompt)
                    ?: throw IllegalStateException("أعاد محرك البحث الخارجي استجابة فارغة.")
                parseExternalSearchCandidates(raw, tab)
            } else {
                val response = externalSearchModel.generateContent(prompt)
                val parsed = parseExternalSearchCandidates(response.text.orEmpty(), tab)
                if (parsed.isNotEmpty()) {
                    parsed
                } else {
                    val chunks = response.candidates.firstOrNull()
                        ?.groundingMetadata
                        ?.groundingChunks
                        .orEmpty()
                    chunks.mapNotNull { chunk ->
                        val web = chunk.web ?: return@mapNotNull null
                        val uri = web.uri?.trim().orEmpty()
                        if (!ExternalConnectorPolicy.isUrlAllowedForEngine(uri, tab.engineAffiliation)) {
                            return@mapNotNull null
                        }
                        val domain = ExternalConnectorPolicy.extractDomainHost(uri)
                        ExternalSourceCandidate(
                            candidateId = "ext_${uri.hashCode().toUInt()}",
                            title = web.title?.trim().orEmpty().ifBlank { uri },
                            directUrl = uri,
                            snippet = "",
                            citation = domain,
                            domain = domain,
                            engineAffiliation = tab.engineAffiliation
                        )
                    }.distinctBy { it.directUrl }
                }
            }
        }
        return searchResult.recoverCatching { err ->
            val aiEx = err as? RasheedAiException
            if (aiEx != null && (aiEx.category == AiErrorCategory.TRANSIENT_OVERLOAD || aiEx.category == AiErrorCategory.QUOTA_EXCEEDED)) {
                throw RasheedAiException(
                    category = aiEx.category,
                    userMessage = MSG_GOOGLE_SEARCH_BUSY,
                    cause = aiEx
                )
            }
            throw err
        }
    }

    override suspend fun generateExploratoryAcademicDraft(
        project: ResearchProject,
        sectionTitle: String,
        promptOrKeywords: String
    ): Result<ExploratoryDraftResult> {
        val cleanKeywords = promptOrKeywords.trim()
        if (cleanKeywords.isEmpty()) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "يرجى إدخال موضوع الفقرة أو الكلمات المفتاحية أولاً."
                )
            )
        }

        val prompt = buildExploratoryDraftPrompt(project, sectionTitle, cleanKeywords)
        val draftResult = executeWithResilience(
            tag = "Exploratory academic draft ($sectionTitle)",
            backoffSchedule = externalSearchRetryBackoffMs
        ) {
            if (exploratoryDraftInvoker != null) {
                val raw = exploratoryDraftInvoker.invoke(prompt)?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: throw IllegalStateException("أعاد المساعد مسودة استكشافية فارغة.")
                buildExploratoryDraftResult(
                    sectionTitle = sectionTitle,
                    userPrompt = cleanKeywords,
                    rawText = raw,
                    groundingCitations = emptyList()
                )
            } else {
                val response = exploratoryDraftModel.generateContent(prompt)
                val rawText = response.text.orEmpty().trim()
                if (rawText.isBlank()) {
                    throw IllegalStateException("أعاد المساعد مسودة استكشافية فارغة.")
                }
                val chunks = response.candidates.firstOrNull()
                    ?.groundingMetadata
                    ?.groundingChunks
                    .orEmpty()
                val groundingCitations = chunks.mapNotNull { chunk ->
                    val web = chunk.web ?: return@mapNotNull null
                    val uri = web.uri?.trim().orEmpty()
                    if (uri.isBlank()) return@mapNotNull null
                    val title = web.title?.trim().orEmpty().ifBlank { uri }
                    ExploratoryDraftCitation(title = title, url = uri)
                }.distinctBy { it.url }
                buildExploratoryDraftResult(
                    sectionTitle = sectionTitle,
                    userPrompt = cleanKeywords,
                    rawText = rawText,
                    groundingCitations = groundingCitations
                )
            }
        }
        return draftResult.recoverCatching { err ->
            val aiEx = err as? RasheedAiException
            if (aiEx != null && (aiEx.category == AiErrorCategory.TRANSIENT_OVERLOAD || aiEx.category == AiErrorCategory.QUOTA_EXCEEDED)) {
                throw RasheedAiException(
                    category = aiEx.category,
                    userMessage = MSG_GOOGLE_SEARCH_BUSY,
                    cause = aiEx
                )
            }
            throw err
        }
    }

    override suspend fun extractTextFromUrl(
        directUrl: String,
        engine: EngineAffiliation
    ): Result<ExternalUrlExtractionResult> {
        val cleanUrl = directUrl.trim()
        if (cleanUrl.isEmpty() ||
            (engine != EngineAffiliation.ENGINE_NEUTRAL &&
                !ExternalConnectorPolicy.isUrlAllowedForEngine(cleanUrl, engine))
        ) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = ExternalConnectorPolicy.URL_READ_ERROR_AR
                )
            )
        }

        val prompt = """
            اقرأ المحتوى الكامل للصفحة المحددة بالرابط التالي باستخدام أداة URL Context:
            $cleanUrl

            التعليمات الإلزامية:
            1. اقرأ النص الموجود فعلياً في الرابط دون زيادة أو تلفيق.
            2. أرجع كائن JSON صالحاً فقط بالصيغة التالية:
            {
              "readable": true,
              "title": "عنوان الصفحة أو الفصل",
              "author": "المؤلف أو الجهة الرسمية إن وجد",
              "citation": "بيانات الإحالة الظاهرة في الصفحة",
              "extractedText": "النص الكامل المستخرج من الصفحة كما ورد"
            }
            3. إذا تعذر فتح الصفحة أو قراءتها أو كانت فارغة/محجوبة، أرجع:
            {"readable": false, "extractedText": ""}
        """.trimIndent()

        val result = executeWithResilience(tag = "External URL context ($engine)") {
            if (urlContextInvoker != null) {
                val raw = urlContextInvoker.invoke(cleanUrl)
                    ?: throw IllegalStateException(ExternalConnectorPolicy.URL_READ_ERROR_AR)
                parseUrlExtractionResult(cleanUrl, raw)
            } else {
                val response = urlContextModel.generateContent(prompt)
                val urlMeta = response.candidates.firstOrNull()
                    ?.urlContextMetadata
                    ?.urlMetadata
                    .orEmpty()
                val failedRetrieval = urlMeta.isNotEmpty() && urlMeta.none { meta ->
                    meta.urlRetrievalStatus == UrlRetrievalStatus.SUCCESS
                }
                if (failedRetrieval) {
                    throw IllegalStateException(ExternalConnectorPolicy.URL_READ_ERROR_AR)
                }
                parseUrlExtractionResult(cleanUrl, response.text.orEmpty())
            }
        }

        return result.fold(
            onSuccess = { extracted ->
                if (extracted.extractedText.isBlank()) {
                    Result.failure(
                        RasheedAiException(
                            category = AiErrorCategory.OTHER,
                            userMessage = ExternalConnectorPolicy.URL_READ_ERROR_AR
                        )
                    )
                } else {
                    Result.success(extracted)
                }
            },
            onFailure = { err ->
                Result.failure(
                    RasheedAiException(
                        category = AiErrorCategory.OTHER,
                        userMessage = ExternalConnectorPolicy.URL_READ_ERROR_AR,
                        cause = err
                    )
                )
            }
        )
    }

    private fun parseExternalSearchCandidates(
        rawText: String,
        tab: ExternalSearchTab
    ): List<ExternalSourceCandidate> {
        val cleaned = stripMarkdownJsonFence(rawText)
        if (cleaned.isBlank()) return emptyList()
        val array: JSONArray = when {
            cleaned.startsWith("[") -> runCatching { JSONArray(cleaned) }.getOrNull() ?: return emptyList()
            cleaned.startsWith("{") -> {
                val obj = runCatching { JSONObject(cleaned) }.getOrNull() ?: return emptyList()
                obj.optJSONArray("candidates")
                    ?: obj.optJSONArray("results")
                    ?: return emptyList()
            }
            else -> {
                val startIdx = cleaned.indexOf('[')
                val endIdx = cleaned.lastIndexOf(']')
                if (startIdx >= 0 && endIdx > startIdx) {
                    runCatching { JSONArray(cleaned.substring(startIdx, endIdx + 1)) }.getOrNull()
                        ?: return emptyList()
                } else {
                    return emptyList()
                }
            }
        }

        val seenUrls = linkedSetOf<String>()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val directUrl = obj.optString("directUrl")
                    .ifBlank { obj.optString("url") }
                    .trim()
                if (directUrl.isBlank()) continue
                if (!ExternalConnectorPolicy.isUrlAllowedForEngine(directUrl, tab.engineAffiliation)) {
                    continue
                }
                if (!seenUrls.add(directUrl)) continue
                val domain = ExternalConnectorPolicy.extractDomainHost(directUrl)
                val title = obj.optString("title").trim().ifBlank { directUrl }
                val snippet = obj.optString("snippet").trim()
                val citation = obj.optString("citation").trim().ifBlank { domain }
                add(
                    ExternalSourceCandidate(
                        candidateId = "cand_${directUrl.hashCode().toUInt()}_$i",
                        title = title,
                        directUrl = directUrl,
                        snippet = snippet,
                        citation = citation,
                        domain = domain,
                        engineAffiliation = tab.engineAffiliation
                    )
                )
            }
        }
    }

    private fun parseUrlExtractionResult(
        directUrl: String,
        rawText: String
    ): ExternalUrlExtractionResult {
        val cleaned = stripMarkdownJsonFence(rawText)
        if (cleaned.isBlank() ||
            cleaned.equals("UNREADABLE", ignoreCase = true) ||
            cleaned.equals("ERROR", ignoreCase = true) ||
            cleaned.contains(ExternalConnectorPolicy.URL_READ_ERROR_AR)
        ) {
            throw IllegalStateException(ExternalConnectorPolicy.URL_READ_ERROR_AR)
        }

        val json = if (cleaned.startsWith("{")) {
            runCatching { JSONObject(cleaned) }.getOrNull()
        } else {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) {
                runCatching { JSONObject(cleaned.substring(start, end + 1)) }.getOrNull()
            } else {
                null
            }
        }

        if (json != null) {
            val readable = json.optBoolean("readable", true)
            val text = json.optString("extractedText")
                .ifBlank { json.optString("text") }
                .trim()
            if (!readable || text.isBlank()) {
                throw IllegalStateException(ExternalConnectorPolicy.URL_READ_ERROR_AR)
            }
            return ExternalUrlExtractionResult(
                directUrl = directUrl,
                title = json.optString("title").trim(),
                extractedText = text,
                author = json.optString("author").trim().ifBlank { null },
                citation = json.optString("citation").trim().ifBlank { null },
                extractionMethod = ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD
            )
        }

        return ExternalUrlExtractionResult(
            directUrl = directUrl,
            title = "",
            extractedText = cleaned,
            extractionMethod = ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD
        )
    }

    private fun stripMarkdownJsonFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewLine = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewLine >= 0) trimmed.substring(firstNewLine + 1) else trimmed.removePrefix("```")
        val lastFence = withoutOpen.lastIndexOf("```")
        return (if (lastFence >= 0) withoutOpen.substring(0, lastFence) else withoutOpen).trim()
    }

    private fun chunkGuidePages(
        pages: List<ExtractedGuidePage>,
        maxChunkChars: Int
    ): List<List<ExtractedGuidePage>> {
        val chunks = mutableListOf<List<ExtractedGuidePage>>()
        var currentChunk = mutableListOf<ExtractedGuidePage>()
        var currentSize = 0
        for (page in pages) {
            val pageSize = page.text.length + 24
            if (currentChunk.isNotEmpty() && currentSize + pageSize > maxChunkChars) {
                chunks.add(currentChunk)
                currentChunk = mutableListOf()
                currentSize = 0
            }
            currentChunk.add(page)
            currentSize += pageSize
        }
        if (currentChunk.isNotEmpty()) {
            chunks.add(currentChunk)
        }
        return chunks
    }

    private suspend fun <T> executeWithResilience(
        tag: String,
        backoffSchedule: List<Long> = retryBackoffMs,
        block: suspend () -> T
    ): Result<T> {
        var lastError: Throwable? = null
        val maxAttempts = backoffSchedule.size + 1

        for (attempt in 0 until maxAttempts) {
            try {
                val value = withTimeout(requestTimeoutMs) {
                    block()
                }
                return Result.success(value)
            } catch (e: TimeoutCancellationException) {
                lastError = e
                Log.w(TAG, "$tag timed out after ${requestTimeoutMs}ms (attempt ${attempt + 1}/$maxAttempts)", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                lastError = e
                val category = classifyAiError(e)
                if (category != AiErrorCategory.TRANSIENT_OVERLOAD) {
                    Log.e(TAG, "$tag failed with $category", e)
                    return Result.failure(toRasheedAiException(e, category))
                }
                Log.w(TAG, "$tag hit transient overload (attempt ${attempt + 1}/$maxAttempts)", e)
            }

            if (attempt < backoffSchedule.size) {
                delayFn(backoffSchedule[attempt])
            }
        }

        val finalCause = lastError ?: IllegalStateException("فشل تنفيذ طلب الذكاء الاصطناعي.")
        val finalCategory = classifyAiError(finalCause)
        Log.e(TAG, "$tag exhausted retries ($finalCategory)", finalCause)
        return Result.failure(toRasheedAiException(finalCause, finalCategory))
    }

    private fun disciplineContext(project: ResearchProject): String = when (project.disciplineEnum()) {
        DisciplineCategory.LAW ->
            "ضابط التخصص القانوني: ميّز بدقة بين النص التشريعي النافذ والملغى والمحين، والأحكام القضائية، والفقه القانوني. عند اختيار القانون التونسي، تُعطى الأولوية للنصوص الرسمية والرائد الرسمي والأحكام الموثقة."
        DisciplineCategory.ISLAMIC_STUDIES ->
            "ضابط التخصص الشرعي: حرّر محل النزاع، وانسب الأقوال إلى مذاهبها وأصحابها بدقة، وفرّق بين المتن والشرح والتحقيق، وتجنب خلط المذاهب."
        DisciplineCategory.COMPARATIVE ->
            "ضابط الدراسات المقارنة: عالج كل نظام قانوني أو مذهب فقهي في إطاره ومصادره أولاً، ثم بيّن أوجه الاتفاق والاختلاف وأسبابها دون إسقاط اصطلاحي."
    }

    companion object {
        private const val TAG = "RasheedAiService"
        const val MODEL_NAME = "gemini-3.8-flash"
        const val EMBEDDING_MODEL_NAME = "gemini-embedding-2"
        const val INSUFFICIENT_EVIDENCE_MESSAGE = "لم أعثر على دليل كافٍ في المصادر المتاحة."
        const val REQUEST_TIMEOUT_MS = 20_000L
        val RETRY_BACKOFF_MS = listOf(2_000L, 5_000L)
        val EXTERNAL_SEARCH_RETRY_BACKOFF_MS = listOf(3_000L, 7_000L)
        const val MSG_TRANSIENT_OVERLOAD = "الخدمة مشغولة مؤقتاً، جرّب بعد قليل"
        const val MSG_GOOGLE_SEARCH_BUSY = "خوادم البحث في جوجل مشغولة حالياً. يرجى المحاولة بعد بضع دقائق."
        const val MSG_NETWORK_FAILURE = "تعذّر الاتصال"

        private val HTTP_5XX_REGEX = Regex("""\b5\d{2}\b""")

        internal fun classifyAiError(error: Throwable): AiErrorCategory {
            val chain = generateSequence(error) { it.cause }.toList()

            if (chain.any {
                    it is TimeoutCancellationException ||
                        it is TimeoutException ||
                        it is SocketTimeoutException
                }
            ) {
                return AiErrorCategory.TRANSIENT_OVERLOAD
            }

            val messages = chain.mapNotNull { it.message?.lowercase() }
            val isTransientMessage = messages.any { msg ->
                msg.contains("deadline expired") ||
                    msg.contains("high demand") ||
                    msg.contains("overloaded") ||
                    msg.contains("resource exhausted") ||
                    msg.contains("too many requests") ||
                    msg.contains("429") ||
                    msg.contains("service unavailable") ||
                    msg.contains("internal server error") ||
                    msg.contains("bad gateway") ||
                    msg.contains("gateway timeout") ||
                    HTTP_5XX_REGEX.containsMatchIn(msg)
            }
            if (isTransientMessage) {
                return AiErrorCategory.TRANSIENT_OVERLOAD
            }

            val isNetworkCause = chain.any {
                it is UnknownHostException ||
                    it is ConnectException ||
                    it is NoRouteToHostException ||
                    it is UnresolvedAddressException ||
                    it is IOException
            } || messages.any { msg ->
                msg.contains("unable to resolve host") ||
                    msg.contains("failed to connect") ||
                    msg.contains("network is unreachable") ||
                    msg.contains("connection reset") ||
                    msg.contains("broken pipe") ||
                    msg.contains("network error")
            }
            if (isNetworkCause) {
                return AiErrorCategory.NETWORK_FAILURE
            }

            return AiErrorCategory.OTHER
        }

        internal fun toRasheedAiException(
            error: Throwable,
            category: AiErrorCategory = classifyAiError(error)
        ): RasheedAiException {
            val message = when (category) {
                AiErrorCategory.TRANSIENT_OVERLOAD -> MSG_TRANSIENT_OVERLOAD
                AiErrorCategory.NETWORK_FAILURE -> MSG_NETWORK_FAILURE
                AiErrorCategory.QUOTA_EXCEEDED -> "تم استهلاك حصة جميع مفاتيح API. يرجى إضافة مفتاح جديد أو الانتظار."
                AiErrorCategory.OTHER -> error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "تعذّر إتمام الطلب عبر خدمة الذكاء الاصطناعي."
            }
            return RasheedAiException(
                category = category,
                userMessage = message,
                cause = error
            )
        }

        private val RASHEED_SYSTEM_INSTRUCTION = """
            أنت المساعد البحثي الأكاديمي «رَشيد» المخصص لمساعدة الباحث الفرد في إعداد الرسائل والأطروحات العلمية.
            المبادئ الملزمة:
            1. الباحث هو صاحب المشروع العلمي والمسؤول عن اختياراته ونتائجه؛ دورك استشاري تحليلي وتحريري فقط.
            2. يُمنع منعاً باتاً اختلاق أي نص قانوني أو فصل تشريعي أو قرار قضائي أو مرجع علمي أو اقتباس أو رقم صفحة.
            3. عند غياب السند الكافي في المصادر المتاحة، صرّح بوضوح: «لم أعثر على دليل كافٍ في المصادر المتاحة للتحقق من هذه المعلومة».
            4. التزم بالفصحى الأكاديمية الرصينة وتجنب العبارات الآلية النمطية والحشو والتكرار.
            5. احترم الفروق الجوهرية بين البحث القانوني، والبحث الشرعي، والبحث المقارن.
        """.trimIndent()

        private val EXPLORATORY_URL_REGEX = Regex("""https?://[^\s\]\)>"'»«،؛]+""")

        internal fun buildExploratoryDraftPrompt(
            project: ResearchProject,
            sectionTitle: String,
            promptOrKeywords: String
        ): String {
            return """
                استخدم أداة البحث (Google Search Grounding) لكتابة مسودة أكاديمية استكشافية متماسكة دون الاعتماد على ملفات PDF محلية، مع الإلزام بالاستناد إلى مصادر علمية وأكاديمية وقانونية/شرعية موثوقة من الويب.
                - عنوان المشروع البحثي: ${project.title}
                - التخصص: ${project.disciplineEnum().labelAr}
                - الدرجة العلمية: ${project.degreeEnum().labelAr}
                - المقطع المستهدف في المتن: $sectionTitle
                - موضوع المسودة أو الكلمات المفتاحية من الباحث: $promptOrKeywords

                التعليمات الإلزامية:
                1. اكتب فقرات أكاديمية رصينة باللغة العربية تلائم مستوى ${project.degreeEnum().labelAr} في ${project.disciplineEnum().labelAr}.
                2. يُفرض تضمين إحالات مضمّنة (Inline Citations) وروابط URL مباشرة في صلب النص بعد كل فكرة أو استشهاد (مثل: (المؤلف/المؤسسة، https://...)).
                3. اعتمد حصراً على نتائج البحث العلمي الأكاديمي والقوانين والموسوعات والمجلات المحكمة التي يعيدها محرك البحث، ولا تختلق أي مرجع أو رابط غير حقيقي.
                4. أعد نص المسودة الاستكشافية متضمناً الإحالات والروابط المضمنة مباشرة دون مقدمات أو حوار جانبي.
            """.trimIndent()
        }

        internal fun buildExploratoryDraftResult(
            sectionTitle: String,
            userPrompt: String,
            rawText: String,
            groundingCitations: List<ExploratoryDraftCitation>
        ): ExploratoryDraftResult {
            val cleanedBody = rawText.trim()
            val inlineUrls = EXPLORATORY_URL_REGEX.findAll(cleanedBody)
                .map { it.value.trimEnd('.', ',', '،', ';', '؛', ')') }
                .filter { it.isNotBlank() }
                .distinct()
                .toList()

            val mergedByUrl = linkedMapOf<String, ExploratoryDraftCitation>()
            groundingCitations.forEach { citation ->
                val cleanUrl = citation.url.trim()
                if (cleanUrl.isNotBlank()) {
                    mergedByUrl[cleanUrl] = ExploratoryDraftCitation(
                        title = citation.title.trim().ifBlank { cleanUrl },
                        url = cleanUrl
                    )
                }
            }
            inlineUrls.forEach { url ->
                if (!mergedByUrl.containsKey(url)) {
                    mergedByUrl[url] = ExploratoryDraftCitation(title = url, url = url)
                }
            }
            val citations = mergedByUrl.values.toList()

            val missingUrls = citations.filter { c -> !cleanedBody.contains(c.url) }
            val finalDraftText = if (missingUrls.isNotEmpty()) {
                buildString {
                    append(cleanedBody)
                    append("\n\nالمصادر والإحالات المستند إليها:")
                    missingUrls.forEachIndexed { idx, c ->
                        append("\n[${idx + 1}] ${c.title} (${c.url})")
                    }
                }.trim()
            } else {
                cleanedBody
            }

            return ExploratoryDraftResult(
                sectionTitle = sectionTitle,
                userPrompt = userPrompt,
                draftText = finalDraftText,
                citations = citations
            )
        }
    }
}
