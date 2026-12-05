package com.example.data.ai

import android.content.Context
import android.util.Log
import com.example.domain.model.AcademicIssueType
import com.example.domain.model.AcademicReviewEngine
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.ArabicTextNormalizer
import com.example.domain.model.BibliographyResult
import com.example.domain.model.ComparativeAnalysisOutput
import com.example.domain.model.ComparativeResearchEngine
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
import com.example.domain.model.IslamicMadhhab
import com.example.domain.model.IslamicMissingEvidence
import com.example.domain.model.IslamicPassageLabel
import com.example.domain.model.IslamicResearchEngine
import com.example.domain.model.IslamicRetrievedHit
import com.example.domain.model.IslamicUncertainty
import com.example.domain.model.LanguageIssueType
import com.example.domain.model.LanguageReviewOutput
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalClaim
import com.example.domain.model.LegalMissingEvidence
import com.example.domain.model.LegalRetrievedHit
import com.example.domain.model.LegalUncertainty
import com.example.domain.model.MethodologyProfile
import com.example.domain.model.OutlineNode
import com.example.domain.model.PreviousStudiesEngine
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.RawLanguageSuggestionCandidate
import com.example.domain.model.ResearchProject
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.UniversityGuideRule
import io.github.fadizg.kmpai.catalog.Qwen
import io.github.fadizg.kmpai.llm.ChatMessage
import io.github.fadizg.kmpai.llm.EngineConfig
import io.github.fadizg.kmpai.llm.LlmEngine
import io.github.fadizg.kmpai.llm.LlmEnvironment
import io.github.fadizg.kmpai.llm.LlmException
import io.github.fadizg.kmpai.llm.ModelLoadException
import io.github.fadizg.kmpai.llm.ModelSource
import io.github.fadizg.kmpai.llm.SamplingParams
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException

/**
 * On-device local Qwen inference engine backed by `io.github.fadizg.kmpai:llm:0.2.8`
 * and `io.github.fadizg.kmpai:llm-catalog-qwen:0.2.8` (ChatML template).
 *
 * Extracts the bundled `assets/models/model.gguf` file once into `context.filesDir`
 * and reuses the extracted path across calls and sessions.
 */
class LocalRasheedAiService internal constructor(
    context: Context,
    private val engineLoader: (suspend (File) -> LlmEngine)? = null
) : RasheedAiService {

    constructor(context: Context) : this(context = context, engineLoader = null)

    override val supportsTextEmbeddings: Boolean = true

    override val activeModelName: String
        get() = MODEL_FILE_NAME

    override val semanticFallbackMessage: String
        get() = SEMANTIC_LOCAL_FALLBACK_MESSAGE

    private val appContext: Context = context.applicationContext ?: context
    private val parserDelegate by lazy { FirebaseRasheedAiService() }

    internal suspend fun ensureModelFileCopied(): File = withContext(Dispatchers.IO) {
        copyMutex.withLock {
            val modelsDir = File(appContext.filesDir, MODELS_DIR_NAME)
            val targetFile = File(modelsDir, MODEL_FILE_NAME)
            if (targetFile.exists() && targetFile.length() > 0L) {
                return@withLock targetFile
            }
            if (!modelsDir.exists() && !modelsDir.mkdirs() && !modelsDir.exists()) {
                throw IOException("تعذّر إنشاء مجلد النموذج المحلي داخل مساحة التطبيق.")
            }

            val tempFile = File(modelsDir, "$MODEL_FILE_NAME.tmp")
            try {
                appContext.assets.open(BUNDLED_MODEL_ASSET_PATH).use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(COPY_BUFFER_BYTES)
                        while (true) {
                            val bytesRead = input.read(buffer)
                            if (bytesRead <= 0) break
                            output.write(buffer, 0, bytesRead)
                        }
                        output.flush()
                    }
                }
                if (tempFile.length() <= 0L) {
                    throw IOException("ملف النموذج المحلي المضمن فارغ.")
                }
                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                targetFile
            } catch (e: Exception) {
                runCatching { tempFile.delete() }
                throw e
            }
        }
    }

    private suspend fun getOrLoadEngine(): LlmEngine = withContext(Dispatchers.IO) {
        val modelFile = ensureModelFileCopied()
        val path = modelFile.absolutePath

        if (engineLoader != null) {
            return@withContext engineLoader.invoke(modelFile)
        }

        engineMutex.withLock {
            val existing = cachedEngine
            if (existing != null && cachedModelPath == path) {
                return@withLock existing
            }
            runCatching { existing?.close() }
            val env = LlmEnvironment(appContext)
            val loaded = env.load(
                source = ModelSource.LocalFile(path),
                config = DEFAULT_ENGINE_CONFIG
            )
            cachedEngine = loaded
            cachedModelPath = path
            loaded
        }
    }

    private suspend fun completeWithQwen(
        userPrompt: String,
        systemPrompt: String = LOCAL_SYSTEM_INSTRUCTION,
        maxTokens: Int = DEFAULT_MAX_TOKENS,
        temperature: Float = 0.2f
    ): String = withContext(Dispatchers.IO) {
        val engine = getOrLoadEngine()
        val formattedPrompt = Qwen.template.format(
            listOf(
                ChatMessage(ChatMessage.Role.SYSTEM, systemPrompt),
                ChatMessage(ChatMessage.Role.USER, userPrompt)
            )
        )
        val params = SamplingParams(
            maxTokens = maxTokens,
            temperature = temperature,
            stop = Qwen.template.stopSequences()
        )
        val raw = engine.complete(formattedPrompt, params).trim()
        if (raw.isBlank()) {
            throw IllegalStateException("أعاد النموذج المحلي استجابة فارغة.")
        }
        raw
    }

    private suspend fun <T> runLocalInference(
        tag: String,
        block: suspend () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: RasheedAiException) {
            Result.failure(e)
        } catch (e: FileNotFoundException) {
            Log.w(TAG, "$tag failed: bundled asset missing", e)
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = MISSING_MODEL_MESSAGE,
                    cause = e
                )
            )
        } catch (e: IOException) {
            Log.w(TAG, "$tag failed with IO error", e)
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = MISSING_MODEL_MESSAGE,
                    cause = e
                )
            )
        } catch (e: ModelLoadException) {
            Log.e(TAG, "$tag failed to load local GGUF model", e)
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "تعذّر تحميل النموذج المحلي (Qwen). تأكد من سلامة ملف النموذج وتوفر ذاكرة كافية.",
                    cause = e
                )
            )
        } catch (e: LlmException) {
            Log.e(TAG, "$tag failed in kmp-ai inference", e)
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "تعذّر تنفيذ الاستدلال عبر النموذج المحلي.",
                    cause = e
                )
            )
        } catch (t: Throwable) {
            Log.e(TAG, "$tag failed unexpectedly", t)
            val msg = if (t is UnsatisfiedLinkError) {
                "تعذّر تحميل مكتبة التشغيل الأصلية للنموذج المحلي على هذا المعالج."
            } else {
                t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "تعذّر إتمام المعالجة عبر النموذج المحلي."
            }
            Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = msg,
                    cause = t
                )
            )
        }
    }

    override suspend fun reviewProblematic(project: ResearchProject): Result<ProblematicReviewResult> {
        val prompt = """
            راجع الإشكالية البحثية التالية للرسالة الأكاديمية:
            - العنوان: ${project.title}
            - الدرجة العلمية: ${project.degreeEnum().labelAr}
            - التخصص: ${project.disciplineEnum().labelAr}
            - المنهج الأساسي: ${project.primaryMethodology}
            - الإشكالية: ${project.initialProblematic}

            أعد كائن JSON صالحاً فقط (دون أي نص خارج JSON) بالمفاتيح التالية:
            {
              "alignmentAssessment": "تقييم اتساق الإشكالية مع العنوان والتخصص",
              "methodologyFit": "تقييم ملاءمة المنهج المختار",
              "keyRisksOrGaps": ["ملاحظة 1", "ملاحظة 2"],
              "suggestedRefinements": "صياغة وتوجيهات مقترحة للباحث",
              "verificationNotice": "تنبيه بأن القرار العلمي بيد الباحث"
            }
        """.trimIndent()

        return runLocalInference("reviewProblematic") {
            val raw = completeWithQwen(prompt, maxTokens = 768, temperature = 0.25f)
            val json = JSONObject(extractJsonObject(raw))
            val gapsArr = json.optJSONArray("keyRisksOrGaps")
            val gaps = buildList {
                if (gapsArr != null) {
                    for (i in 0 until gapsArr.length()) {
                        val item = gapsArr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }
            ProblematicReviewResult(
                alignmentAssessment = json.optString("alignmentAssessment").trim()
                    .ifBlank { "تقييم أولي لاتساق الإشكالية البحثية مع عنوان المشروع." },
                methodologyFit = json.optString("methodologyFit").trim()
                    .ifBlank { "المنهج المعتمد (${project.primaryMethodology}) ملائم للإطار البحثي العام." },
                keyRisksOrGaps = gaps.ifEmpty { listOf("التحقق من حدود الموضوع والمصادر الأولية المعتمدة.") },
                suggestedRefinements = json.optString("suggestedRefinements").trim()
                    .ifBlank { "صياغة سؤال مركزي واضح تتفرع عنه أسئلة فرعية منضبطة." },
                verificationNotice = json.optString("verificationNotice").trim()
                    .ifBlank { LOCAL_VERIFICATION_NOTICE }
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

        val prompt = """
            راجع الفقرة التالية من قسم "$sectionTitle" (${project.disciplineEnum().labelAr}) بنمط (${mode.labelAr}):
            "$originalParagraph"

            أعد كائن JSON صالحاً فقط بالمفاتيح التالية:
            {
              "suggestedText": "النص المقترح بالعربية الأكاديمية الرصينة دون اختلاق مراجع",
              "rationale": "تعليل التعديل المقترح",
              "verificationNotice": "تنبيه مراجعة الباحث"
            }
        """.trimIndent()

        return runLocalInference("reviewParagraph") {
            val raw = completeWithQwen(prompt, maxTokens = 768, temperature = 0.2f)
            val json = JSONObject(extractJsonObject(raw))
            ParagraphSuggestionResult(
                originalText = originalParagraph,
                suggestedText = json.optString("suggestedText").trim().ifBlank { originalParagraph.trim() },
                rationale = json.optString("rationale").trim().ifBlank { "تحسين الصياغة الأكاديمية والربط المنطقي." },
                verificationNotice = json.optString("verificationNotice").trim().ifBlank { LOCAL_VERIFICATION_NOTICE }
            )
        }
    }

    override suspend fun extractTextFromImage(
        imageBytes: ByteArray,
        mimeType: String,
        pageNumber: Int
    ): Result<String> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "النموذج المحلي النصي (Qwen) لا يدعم استخراج النصوص من الصور (OCR). يُرجى استخدام محرك Firebase أو REST لهذا الغرض."
        )
    )

    override suspend fun extractTextFromPdfDocument(
        pdfBytes: ByteArray
    ): Result<List<ExtractedGuidePage>> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "النموذج المحلي النصي (Qwen) لا يدعم قراءة ملفات PDF المصوّرة مباشرة. يُرجى استخدام الاستخراج النصي أو محرك Firebase/REST."
        )
    )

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
        val chunks = chunkGuidePages(nonBlankPages, maxChunkChars = 3_000)
        val collectedRules = mutableListOf<ExtractedRuleCandidate>()
        var lastStatusMessage: String? = null
        var lastError: RasheedAiException? = null
        var succeededChunks = 0

        for (chunk in chunks) {
            val formattedPages = chunk.joinToString("\n\n") { page ->
                "[صفحة ${page.pageNumber}]\n${page.text.trim()}"
            }
            val prompt = """
                استخرج القواعد الأكاديمية والشكلية الصريحة فقط من مقتطف دليل "$guideTitle" (${issuingInstitution.ifBlank { "غير محددة" }}):
                $formattedPages

                أعد JSON فقط:
                {
                  "statusMessage": "",
                  "rules": [
                    {
                      "ruleText": "نص القاعدة بالعربية بدقة",
                      "category": "structure|page-limit|fonts|margins|headings|footnotes|citations|bibliography|tables|appendices|indexes|submission|defense|other",
                      "sourcePage": 1,
                      "sourceExcerpt": "النص الحرفي من المقتطف",
                      "confidence": "HIGH|MEDIUM|LOW"
                    }
                  ]
                }
            """.trimIndent()

            val chunkRes = runLocalInference("extractGuideRules") {
                val raw = completeWithQwen(prompt, maxTokens = 768, temperature = 0.1f)
                parserDelegate.parseGuideRulesJson(extractJsonObject(raw), maxPage)
            }
            chunkRes.onSuccess { parsed ->
                succeededChunks++
                collectedRules.addAll(parsed.rules)
                if (!parsed.statusMessage.isNullOrBlank()) {
                    lastStatusMessage = parsed.statusMessage
                }
            }.onFailure { err ->
                lastError = (err as? RasheedAiException)
                    ?: RasheedAiException(AiErrorCategory.OTHER, err.localizedMessage ?: "تعذّر تحليل الدليل.", err)
            }
        }

        if (succeededChunks == 0) {
            return Result.failure(
                lastError ?: RasheedAiException(AiErrorCategory.OTHER, "تعذّر استخراج القواعد عبر النموذج المحلي.")
            )
        }

        val deduplicated = collectedRules.distinctBy { "${it.sourcePage}|${it.ruleText.trim()}" }
        val partialFailure = succeededChunks < chunks.size
        val statusMsg = when {
            partialFailure -> "تم استخراج قواعد من $succeededChunks من أصل ${chunks.size} أجزاء عبر النموذج المحلي."
            deduplicated.isEmpty() -> lastStatusMessage ?: "لم يعثر النموذج المحلي على قواعد صريحة في النص."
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

    override suspend fun extractSourceMetadata(
        project: ResearchProject,
        fileName: String,
        firstPagesText: String
    ): Result<ExtractedSourceMetadata> {
        if (firstPagesText.isBlank()) {
            return Result.success(ExtractedSourceMetadata())
        }
        val prompt = """
            استخرج البيانات الببليوغرافية الظاهرة صراحة فقط من الصفحات الأولى لملف "$fileName":
            ${firstPagesText.take(3_000)}

            أعد كائن JSON فقط بالحقول (استخدم null إذا غابت المعلومة):
            {"title":null,"author":null,"publisher":null,"publicationPlace":null,"publicationYear":null,"edition":null,"volume":null,"sourceCategory":"OTHER","language":null,"subject":null}
        """.trimIndent()

        return runLocalInference("extractSourceMetadata") {
            val raw = completeWithQwen(prompt, maxTokens = 512, temperature = 0.1f)
            parserDelegate.parseSourceMetadataJson(extractJsonObject(raw))
        }
    }

    override suspend fun analyzeResearchEvidence(
        project: ResearchProject,
        researchQuestion: String,
        evidencePassages: List<SourcePassage>
    ): Result<RagAnalysisResult> {
        val cleanQuestion = researchQuestion.trim()
        if (cleanQuestion.isEmpty()) {
            return Result.failure(
                RasheedAiException(AiErrorCategory.OTHER, "يرجى كتابة السؤال البحثي قبل التحليل.")
            )
        }
        if (evidencePassages.isEmpty()) {
            return Result.success(
                RagAnalysisResult(
                    analysisSummary = FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE,
                    quotations = emptyList(),
                    claims = emptyList(),
                    hasSufficientEvidence = false,
                    verificationNotice = "لا توجد مقاطع معتمدة أو مسترجعة لإسناد الإجابة."
                )
            )
        }

        val scopedPassages = evidencePassages.take(6)
        val passagesContext = scopedPassages.joinToString("\n\n") { passage ->
            "[PASSAGE_ID: ${passage.resolvedPassageId()} | المصدر: ${passage.documentTitle} | ص ${passage.pageNumber}]\n${passage.text.trim().take(600)}"
        }
        val prompt = """
            السؤال البحثي (${project.disciplineEnum().labelAr}): $cleanQuestion

            المقاطع الموثقة المتاحة حصراً:
            $passagesContext

            أجب بكائن JSON صالح فقط:
            {
              "hasSufficientEvidence": true,
              "analysisSummary": "التحليل المستند حصراً إلى المقاطع أو عبارة: ${FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE}",
              "quotations": [{"passageId": "...", "excerpt": "..."}],
              "claims": [{"claimText": "...", "passageIds": ["..."], "confidence": "HIGH|MEDIUM|LOW"}],
              "verificationNotice": "ملاحظة التوثيق"
            }
        """.trimIndent()

        return runLocalInference("analyzeResearchEvidence") {
            val raw = completeWithQwen(prompt, maxTokens = 896, temperature = 0.1f)
            parserDelegate.parseAndVerifyRagResult(extractJsonObject(raw), scopedPassages)
        }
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
                RasheedAiException(AiErrorCategory.OTHER, "يرجى كتابة السؤال القانوني قبل طلب التحليل.")
            )
        }
        if (legalHits.isEmpty()) {
            return Result.success(
                LegalAnalysisResult(
                    legalQuestion = cleanQuestion,
                    appliedSources = emptyList(),
                    analysisNarrative = FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE,
                    claims = researcherNotes,
                    uncertainties = listOf(
                        LegalUncertainty("عدم توفر مقاطع قانونية مصنفة", "لم يتم العثور على مقاطع قانونية مطابقة.")
                    ),
                    missingEvidence = listOf(
                        LegalMissingEvidence("غياب النصوص المفهرسة", "صنّف المصادر القانونية وفهرسها ثم أعد البحث.")
                    ),
                    hasSufficientEvidence = false,
                    temporalDisclaimer = "لا توجد مصادر قانونية مرفقة لإجراء التحليل الزمني."
                )
            )
        }

        val prioritizedHits = legalHits.sortedWith(
            compareBy<LegalRetrievedHit>({ it.priorityTier }, { it.priorityRank }, { -it.hit.score })
        ).take(6)

        val contextBlocks = prioritizedHits.joinToString("\n\n") { lh ->
            val p = lh.hit.passage
            "[PASSAGE_ID: ${p.resolvedPassageId()} | المرتبة: ${lh.priorityTier} (${lh.legalSourceClass.name}) | الحالة الزمنية: ${lh.temporalStatus.name} | المصدر: ${lh.source.title} | ص ${p.pageNumber}]\n${p.text.trim().take(550)}"
        }
        val prompt = """
            التحليل القانوني التونسي (${project.title}):
            السؤال: $cleanQuestion

            المقاطع المرتبة وفق هرمية المصادر:
            $contextBlocks

            أعد JSON فقط:
            {
              "hasSufficientEvidence": true,
              "legalQuestion": "$cleanQuestion",
              "appliedSources": [{"passageId": "...", "sourceClass": "OFFICIAL_LEGISLATION", "relevance": "..."}],
              "analysisNarrative": "...",
              "claims": [{"claimText": "...", "statementKind": "LEGAL_TEXT|JUDICIAL_INTERPRETATION|DOCTRINAL_OPINION|AI_ANALYSIS", "passageIds": ["..."], "conflictingPassageIds": [], "confidence": "HIGH|MEDIUM|LOW"}],
              "uncertainties": [{"issue": "...", "reason": "..."}],
              "missingEvidence": [{"issue": "...", "suggestion": "..."}]
            }
        """.trimIndent()

        return runLocalInference("analyzeTunisianLegalQuestion") {
            val raw = completeWithQwen(prompt, maxTokens = 896, temperature = 0.1f)
            parserDelegate.parseAndVerifyLegalAnalysisResult(
                rawJson = extractJsonObject(raw),
                legalQuestion = cleanQuestion,
                legalHits = prioritizedHits,
                researcherNotes = researcherNotes
            )
        }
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
                RasheedAiException(AiErrorCategory.OTHER, "يرجى كتابة المسألة الشرعية أو الفقهية قبل طلب التحليل.")
            )
        }
        val scopedHits = islamicHits.filter { IslamicResearchEngine.isIslamicSource(it.source) }.take(6)
        if (scopedHits.isEmpty()) {
            return Result.success(
                IslamicAnalysisResult(
                    researchQuestion = cleanQuestion,
                    appliedSources = emptyList(),
                    madhhabPositions = emptyList(),
                    disagreements = emptyList(),
                    analysisNarrative = FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE,
                    claims = researcherNotes,
                    uncertainties = listOf(
                        IslamicUncertainty("عدم توفر مقاطع شرعية أو تراثية", "لم يتم العثور على مقاطع شرعية مطابقة.")
                    ),
                    missingEvidence = listOf(
                        IslamicMissingEvidence("غياب النصوص الفقهية أو الحديثية", "أضف المصادر التراثية وفهرسها ثم أعد البحث.")
                    ),
                    hasSufficientEvidence = false,
                    heritageDisclaimer = "لا توجد مصادر شرعية مرفقة لإجراء التحليل."
                )
            )
        }

        val contextBlocks = scopedHits.joinToString("\n\n") { ih ->
            val p = ih.hit.passage
            "[PASSAGE_ID: ${p.resolvedPassageId()} | المذهب: ${ih.madhhab.name} | الطبقة: ${ih.passageLabel.name} | المصدر: ${ih.source.title}]\n${p.text.trim().take(550)}"
        }
        val prompt = """
            التحرير العلمي للمسألة الشرعية (${project.title}):
            المسألة: $cleanQuestion

            المقاطع الشرعية والتراثية:
            $contextBlocks

            أعد JSON فقط مع الالتزام بنسبة المذاهب والفصل بين المتن والشرح:
            {
              "hasSufficientEvidence": true,
              "researchQuestion": "$cleanQuestion",
              "appliedSources": [{"passageId": "...", "madhhab": "MALIKI", "sourceLabel": "MATN", "relevance": "..."}],
              "madhhabPositions": [{"madhhab": "MALIKI", "scholarOrSource": "...", "positionText": "...", "isScholarPersonalPosition": false, "supportingPassageIds": ["..."]}],
              "disagreements": [{"issue": "...", "scope": "CROSS_MADHHAB", "positions": ["..."], "passageIds": ["..."]}],
              "analysisNarrative": "...",
              "claims": [{"claimText": "...", "claimType": "QUOTE|POSITION|MADHHAB|DISAGREEMENT|AI_SYNTHESIS", "madhhabAttribution": "MALIKI", "passageIds": ["..."], "conflictingPassageIds": [], "confidence": "HIGH|MEDIUM|LOW"}],
              "uncertainties": [{"issue": "...", "reason": "..."}],
              "missingEvidence": [{"issue": "...", "suggestion": "..."}]
            }
        """.trimIndent()

        return runLocalInference("analyzeIslamicResearchQuestion") {
            val raw = completeWithQwen(prompt, maxTokens = 896, temperature = 0.1f)
            parserDelegate.parseAndVerifyIslamicResult(
                rawJson = extractJsonObject(raw),
                researchQuestion = cleanQuestion,
                islamicHits = scopedHits,
                researcherNotes = researcherNotes
            )
        }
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
                RasheedAiException(AiErrorCategory.OTHER, "يرجى تحديد موضوع البحث لتحليل الفجوة البحثية.")
            )
        }
        val eligibility = PreviousStudiesEngine.checkGapAnalysisEligibility(analyzedStudies, minRequiredStudies)
        if (!eligibility.eligible) {
            return Result.failure(
                RasheedAiException(
                    AiErrorCategory.OTHER,
                    eligibility.reasonAr ?: "عدد الدراسات المحللة بالكامل غير كافٍ لتحليل الفجوة."
                )
            )
        }
        val fullTextStudies = eligibility.analyzedStudies
        val scopedPassages = PreviousStudiesEngine.filterPassagesForGapAnalysis(fullTextStudies, analyzedPassages)
        if (scopedPassages.isEmpty()) {
            return Result.failure(
                RasheedAiException(AiErrorCategory.OTHER, "لا توجد مقاطع نصية مفهرسة للدراسات المحللة بالكامل.")
            )
        }

        val keywords = ArabicTextNormalizer.tokenize(cleanQuery, maxTokens = 20).ifEmpty { listOf(cleanQuery) }
        val studyBySourceId = fullTextStudies.associateBy { it.sourceId }
        val passagesBlock = scopedPassages.take(8).joinToString("\n\n") { p ->
            val st = studyBySourceId[p.sourceId]
            "[STUDY_ID: ${st?.resolvedStudyId().orEmpty()} | ${st?.title ?: p.documentTitle} | ص ${p.pageNumber}]\n${p.text.trim().take(400)}"
        }
        val prompt = """
            حلّل فرضيات الفجوة البحثية لموضوع "$cleanQuery" استناداً إلى هذه الدراسات فقط (بدون قواعد بيانات خارجية):
            $passagesBlock

            أعد JSON فقط:
            {"possibleGaps":[{"gapTitle":"...","gapDescription":"...","supportingStudyIds":["..."]}]}
        """.trimIndent()

        return runLocalInference("analyzeResearchGaps") {
            val raw = completeWithQwen(prompt, maxTokens = 768, temperature = 0.15f)
            parserDelegate.parseAndVerifyGapAnalysis(
                rawJson = extractJsonObject(raw),
                analyzedStudies = fullTextStudies,
                keywordsUsed = keywords
            )
        }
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
                RasheedAiException(AiErrorCategory.OTHER, "يرجى كتابة الإشكالية أو المسألة المقارنة أولاً.")
            )
        }
        val readiness = ComparativeResearchEngine.checkOrchestrationReadiness(legalSession, islamicSession)
        if (!readiness.ready || legalSession == null || islamicSession == null) {
            return Result.failure(
                RasheedAiException(
                    AiErrorCategory.OTHER,
                    readiness.reasonAr ?: ComparativeResearchEngine.BOTH_SIDES_REQUIRED_MESSAGE
                )
            )
        }

        val legalIds = legalSession.appliedSources.joinToString(", ") { it.passageId }
        val islamicIds = islamicSession.appliedSources.joinToString(", ") { it.passageId }
        val prompt = """
            البحث المقارن بين القانون التونسي والعلوم الإسلامية:
            الإشكالية: $cleanQuestion
            الخلاصة القانونية (مقاطع: $legalIds): ${legalSession.analysisNarrative.take(700)}
            الخلاصة الشرعية (مقاطع: $islamicIds): ${islamicSession.analysisNarrative.take(700)}

            أعد JSON فقط:
            {
              "hasSufficientEvidence": true,
              "terminologyMappings": [{"legalTerm":"...","islamicTerm":"...","scopeDifference":"...","projectionWarning":"..."}],
              "pointsOfAgreement": [{"title":"...","legalPositionSummary":"...","islamicPositionSummary":"...","legalPassageIds":["..."],"islamicPassageIds":["..."]}],
              "pointsOfDifference": [{"title":"...","legalPositionSummary":"...","islamicPositionSummary":"...","divergenceCause":"...","legalPassageIds":["..."],"islamicPassageIds":["..."]}],
              "comparativeSynthesis": "...",
              "methodologicalWarnings": ["..."]
            }
        """.trimIndent()

        return runLocalInference("analyzeComparativeQuestion") {
            val raw = completeWithQwen(prompt, maxTokens = 896, temperature = 0.15f)
            parserDelegate.parseAndVerifyComparativeResult(
                rawJson = extractJsonObject(raw),
                comparativeQuestion = cleanQuestion,
                legalSession = legalSession,
                islamicSession = islamicSession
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
                RasheedAiException(AiErrorCategory.OTHER, "النص فارغ ولا يمكن توليد تضمين دلالي له.")
            )
        }
        return runLocalInference("generateTextEmbedding") {
            val engine = getOrLoadEngine()
            val floats = withContext(Dispatchers.IO) { engine.embed(cleanText) }
            if (floats.isEmpty()) {
                throw IllegalStateException("لم يُنتج النموذج المحلي متجه تضمين.")
            }
            floats.map { it.toDouble() }
        }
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
        val activeSections = when (scope) {
            ReviewScope.SENTENCE, ReviewScope.PARAGRAPH, ReviewScope.SECTION -> {
                val chosen = sections.firstOrNull { it.id == targetSectionId } ?: sections.firstOrNull()
                if (chosen != null) listOf(chosen) else emptyList()
            }
            ReviewScope.CHAPTER, ReviewScope.FULL_RESEARCH -> sections.filter { it.content.isNotBlank() }
        }
        if (activeSections.isEmpty() || activeSections.all { it.content.isBlank() }) {
            return Result.failure(
                RasheedAiException(AiErrorCategory.OTHER, "لا يوجد نص عربي مكتوب في النطاق المحدد للمراجعة.")
            )
        }

        val contentPayload = activeSections.take(3).joinToString("\n\n") { sec ->
            "[SECTION_ID: ${sec.id}] ${sec.title}\n${sec.content.take(1500)}"
        }
        val prompt = """
            المراجعة اللغوية والأسلوبية فقط للنص التالي (فئات: GRAMMAR, MORPHOLOGY, SPELLING, PUNCTUATION, SENTENCE_STRUCTURE, CLARITY, WORDINESS, REPETITION, TRANSITION, COHESION, LITERAL_TRANSLATION, ARTIFICIAL_CONSTRUCTION, GENERIC_AI_STYLE):
            $contentPayload

            أعد JSON فقط:
            {"suggestions":[{"sectionId":"...","paragraphIndex":0,"originalText":"...","proposedText":"...","issueType":"GRAMMAR","explanation":"...","severity":"MINOR|MODERATE|MAJOR"}]}
        """.trimIndent()

        return runLocalInference("reviewLanguageAndStyle") {
            val raw = completeWithQwen(prompt, maxTokens = 896, temperature = 0.15f)
            val json = JSONObject(extractJsonObject(raw))
            val arr = json.optJSONArray("suggestions")
            val candidates = buildList {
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
                candidates = candidates,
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
            return reviewLanguageAndStyle(project, scope, sections, targetSectionId)
        }
        val activeSections = sections.filter { it.content.isNotBlank() }.take(3)
        if (activeSections.isEmpty()) {
            return Result.failure(
                RasheedAiException(AiErrorCategory.OTHER, "لا يوجد نص مكتوب في المقاطع المستهدفة للمراجعة.")
            )
        }
        val allowedIssues = AcademicIssueType.forDimension(dimension).joinToString(", ") { it.name }
        val sectionsText = activeSections.joinToString("\n\n") { sec ->
            "[SECTION_ID: ${sec.id}] ${sec.title}\n${sec.content.take(1500)}"
        }
        val prompt = """
            المراجعة الأكاديمية لبُعد ${dimension.labelAr} (الفئات المسموحة: $allowedIssues):
            $sectionsText

            أعد JSON فقط:
            {"suggestions":[{"sectionId":"...","paragraphIndex":0,"originalText":"...","proposedText":"...","issueType":"...","explanation":"...","severity":"MINOR|MODERATE|MAJOR"}]}
        """.trimIndent()

        return runLocalInference("reviewAcademicDimension(${dimension.name})") {
            val raw = completeWithQwen(prompt, maxTokens = 896, temperature = 0.15f)
            val json = JSONObject(extractJsonObject(raw))
            val arr = json.optJSONArray("suggestions")
            val candidates = buildList {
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
                sections = activeSections,
                candidates = candidates,
                passages = passages,
                footnotes = footnotes,
                extractedRules = extractedRules,
                legacyRules = legacyGuideRules
            )
        }
    }

    override suspend fun searchExternalSources(
        query: String,
        tab: ExternalSearchTab
    ): Result<List<ExternalSourceCandidate>> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "البحث في المصادر الخارجية عبر الإنترنت غير متاح في وضع النموذج المحلي غير المتصل. يُرجى استخدام محرك Firebase أو REST."
        )
    )

    override suspend fun extractTextFromUrl(
        directUrl: String,
        engine: EngineAffiliation
    ): Result<ExternalUrlExtractionResult> = Result.failure(
        RasheedAiException(
            category = AiErrorCategory.OTHER,
            userMessage = "قراءة الروابط الخارجية غير متاحة في وضع النموذج المحلي غير المتصل. يُرجى استخدام محرك Firebase أو REST."
        )
    )

    override suspend fun generateExploratoryAcademicDraft(
        project: ResearchProject,
        sectionTitle: String,
        promptOrKeywords: String
    ): Result<ExploratoryDraftResult> {
        val cleanKeywords = promptOrKeywords.trim()
        if (cleanKeywords.isEmpty()) {
            return Result.failure(
                RasheedAiException(AiErrorCategory.OTHER, "يرجى إدخال موضوع الفقرة أو الكلمات المفتاحية أولاً.")
            )
        }
        val prompt = """
            اكتب مسودة أكاديمية أولية باللغة العربية لقسم "$sectionTitle" في مشروع "${project.title}" (${project.disciplineEnum().labelAr}):
            الموضوع / الكلمات المفتاحية: $cleanKeywords
            تنبيه ملزم: هذا وضع محلي غير متصل بالإنترنت؛ لا تختلق أي رابط URL أو رقم فصل أو مرجع غير متحقق منه.
        """.trimIndent()

        return runLocalInference("generateExploratoryAcademicDraft") {
            val raw = completeWithQwen(prompt, maxTokens = 896, temperature = 0.25f)
            ExploratoryDraftResult(
                sectionTitle = sectionTitle,
                userPrompt = cleanKeywords,
                draftText = raw,
                citations = emptyList()
            )
        }
    }

    private fun chunkGuidePages(
        pages: List<ExtractedGuidePage>,
        maxChunkChars: Int
    ): List<List<ExtractedGuidePage>> {
        val chunks = mutableListOf<List<ExtractedGuidePage>>()
        var current = mutableListOf<ExtractedGuidePage>()
        var size = 0
        for (page in pages) {
            val pSize = page.text.length + 24
            if (current.isNotEmpty() && size + pSize > maxChunkChars) {
                chunks.add(current)
                current = mutableListOf()
                size = 0
            }
            current.add(page)
            size += pSize
        }
        if (current.isNotEmpty()) chunks.add(current)
        return chunks
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val stripped = if (trimmed.startsWith("```")) {
            val nl = trimmed.indexOf('\n')
            val withoutOpen = if (nl >= 0) trimmed.substring(nl + 1) else trimmed.removePrefix("```")
            val lastFence = withoutOpen.lastIndexOf("```")
            (if (lastFence >= 0) withoutOpen.substring(0, lastFence) else withoutOpen).trim()
        } else {
            trimmed
        }
        val start = stripped.indexOf('{')
        val end = stripped.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            stripped.substring(start, end + 1)
        } else {
            stripped
        }
    }

    companion object {
        private const val TAG = "LocalRasheedAiService"
        const val BUNDLED_MODEL_ASSET_PATH = AIConfigManager.LOCAL_MODEL_ASSET_PATH
        private const val MODELS_DIR_NAME = "models"
        private const val MODEL_FILE_NAME = "model.gguf"
        private const val COPY_BUFFER_BYTES = 64 * 1024
        private const val DEFAULT_MAX_TOKENS = 768

        val DEFAULT_ENGINE_CONFIG = EngineConfig(
            contextSize = 2048,
            gpuLayers = 0,
            threads = null,
            mmap = true
        )

        const val MISSING_MODEL_MESSAGE =
            "ملف النموذج المحلي غير موجود في مجلد الأصول (assets/models/model.gguf). يُرجى وضع ملف نموذج GGUF في المسار المطلوب ثم إعادة المحاولة."

        const val SEMANTIC_LOCAL_FALLBACK_MESSAGE =
            "تعذّر استخدام البحث الدلالي عبر النموذج المحلي لعدم إنتاج متجه تضمين صالح، تم التحويل للبحث بالكلمات المفتاحية."

        private const val LOCAL_VERIFICATION_NOTICE =
            "تم توليد المقترح محلياً عبر نموذج Qwen دون اتصال؛ المسؤولية العلمية والتحقق من المصادر بيد الباحث."

        private val LOCAL_SYSTEM_INSTRUCTION = """
            أنت المساعد البحثي الأكاديمي «رَشيد» تعمل محلياً على جهاز الباحث دون اتصال بالإنترنت.
            التزم بالفصحى الأكاديمية الرصينة، ولا تختلق أي نص قانوني أو حكم قضائي أو حديث أو مرجع علمي.
            عند طلب صيغة JSON التزم بإرجاع كائن JSON صالح فقط بدون شروحات خارجه.
        """.trimIndent()

        private val copyMutex = Mutex()
        private val engineMutex = Mutex()

        @Volatile
        private var cachedEngine: LlmEngine? = null

        @Volatile
        private var cachedModelPath: String? = null

        internal fun closeCachedEngine() {
            runCatching { cachedEngine?.close() }
            cachedEngine = null
            cachedModelPath = null
        }
    }
}
