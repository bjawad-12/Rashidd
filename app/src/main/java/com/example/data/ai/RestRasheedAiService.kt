package com.example.data.ai

import android.util.Log
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExternalConnectorPolicy
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExternalSourceCandidate
import com.example.domain.model.ExternalUrlExtractionResult
import com.example.domain.model.ExtractedGuidePage
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.ResearchProject
import com.example.domain.model.RuleConfidence
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private const val TAG = "RestRasheedAiService"

class RestRasheedAiService internal constructor(
    private val configManager: AIConfigManager,
    private val client: OkHttpClient = defaultOkHttpClient(),
    private val externalSearchBackoffMs: List<Long> = EXTERNAL_SEARCH_RETRY_BACKOFF_MS,
    private val delayFn: suspend (Long) -> Unit = { delay(it) }
) : RasheedAiService {

    override val supportsTextEmbeddings: Boolean = true

    override val activeModelName: String
        get() = configManager.model.trim().ifBlank { AIConfigManager.DEFAULT_MODEL }

    override val semanticFallbackMessage: String
        get() = SEMANTIC_REST_FALLBACK_MESSAGE

    constructor(
        configManager: AIConfigManager,
        client: OkHttpClient = defaultOkHttpClient()
    ) : this(
        configManager = configManager,
        client = client,
        externalSearchBackoffMs = EXTERNAL_SEARCH_RETRY_BACKOFF_MS,
        delayFn = { delay(it) }
    )

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    private class QuotaExhaustedHttpException : IOException("HTTP 429 Resource Exhausted")
    private class RestHttpException(val statusCode: Int) : IOException("Gemini REST API HTTP $statusCode")

    private data class GeminiRestResponse(
        val text: String,
        val root: JSONObject
    )

    private suspend fun <T> executeWithAutoRotation(
        block: suspend (apiKey: String) -> T
    ): T = withContext(Dispatchers.IO) {
        val keys = configManager.getApiKeys()
        if (keys.isEmpty()) {
            throw RasheedAiException(
                AiErrorCategory.QUOTA_EXCEEDED,
                QUOTA_EXHAUSTED_MESSAGE
            )
        }

        var keysTriedInThisRequest = 0
        val totalKeys = keys.size
        val autoRotate = configManager.autoRotate

        while (keysTriedInThisRequest < totalKeys) {
            val currentIndex = ((configManager.currentKeyIndex % totalKeys) + totalKeys) % totalKeys
            val apiKey = keys[currentIndex]

            try {
                return@withContext executeWithSingleTimeoutRetry {
                    block(apiKey)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: QuotaExhaustedHttpException) {
                // 0 retries for HTTP 429 on the same key — only rotate to next key if enabled.
                keysTriedInThisRequest++
                if (autoRotate && keysTriedInThisRequest < totalKeys) {
                    configManager.currentKeyIndex = (currentIndex + 1) % totalKeys
                    Log.w(TAG, "HTTP 429 quota exceeded on key index $currentIndex. Rotating to next key.")
                    continue
                }
                throw RasheedAiException(
                    AiErrorCategory.QUOTA_EXCEEDED,
                    QUOTA_EXHAUSTED_MESSAGE,
                    e
                )
            } catch (e: RasheedAiException) {
                throw e
            } catch (e: RestHttpException) {
                val category = if (e.statusCode == 429) {
                    AiErrorCategory.QUOTA_EXCEEDED
                } else if (e.statusCode in 500..599) {
                    AiErrorCategory.TRANSIENT_OVERLOAD
                } else {
                    AiErrorCategory.OTHER
                }
                val msg = when (category) {
                    AiErrorCategory.TRANSIENT_OVERLOAD -> "الخدمة مشغولة مؤقتاً، جرّب بعد قليل"
                    AiErrorCategory.QUOTA_EXCEEDED -> QUOTA_EXHAUSTED_MESSAGE
                    else -> "تعذّر إتمام الطلب عبر REST API (HTTP ${e.statusCode})."
                }
                throw RasheedAiException(category, msg, e)
            } catch (e: Exception) {
                if (isNetworkFailure(e)) {
                    throw RasheedAiException(AiErrorCategory.NETWORK_FAILURE, "تعذّر الاتصال", e)
                }
                if (isTimeoutFailure(e)) {
                    throw RasheedAiException(
                        AiErrorCategory.TRANSIENT_OVERLOAD,
                        "انتهت مهلة الاتصال بالخدمة، جرّب بعد قليل",
                        e
                    )
                }
                throw RasheedAiException(
                    AiErrorCategory.OTHER,
                    "تعذّر إتمام الطلب عبر REST API.",
                    e
                )
            }
        }

        throw RasheedAiException(
            AiErrorCategory.QUOTA_EXCEEDED,
            QUOTA_EXHAUSTED_MESSAGE
        )
    }

    /**
     * Retries AT MOST 1 time and ONLY on network timeouts.
     * HTTP 429 (QuotaExhaustedHttpException) and other HTTP errors are NEVER retried here.
     */
    private suspend fun <T> executeWithSingleTimeoutRetry(block: suspend () -> T): T {
        var timeoutRetries = 0
        while (true) {
            try {
                return block()
            } catch (ce: CancellationException) {
                throw ce
            } catch (q: QuotaExhaustedHttpException) {
                throw q
            } catch (h: RestHttpException) {
                throw h
            } catch (e: Exception) {
                if (isTimeoutFailure(e) && timeoutRetries < MAX_TIMEOUT_RETRIES) {
                    timeoutRetries++
                    Log.w(TAG, "Network timeout encountered. Retrying once ($timeoutRetries/$MAX_TIMEOUT_RETRIES).")
                    continue
                }
                throw e
            }
        }
    }

    private fun isTimeoutFailure(t: Throwable): Boolean {
        var current: Throwable? = t
        while (current != null) {
            if (current is SocketTimeoutException ||
                current is TimeoutException ||
                current is InterruptedIOException
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private fun isNetworkFailure(t: Throwable): Boolean {
        var current: Throwable? = t
        while (current != null) {
            if (current is UnknownHostException ||
                current is ConnectException ||
                current is NoRouteToHostException
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private suspend fun callGeminiApi(prompt: String, apiKey: String): String {
        val parts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
        }
        return callGeminiApiWithConfig(parts = parts, apiKey = apiKey).text
    }

    private suspend fun callGeminiApiWithConfig(
        parts: JSONArray,
        apiKey: String,
        temperature: Double = 0.3,
        responseMimeType: String? = "application/json",
        responseSchema: JSONObject? = null,
        systemInstruction: String? = null,
        tools: JSONArray? = null
    ): GeminiRestResponse = withContext(Dispatchers.IO) {
        val model = configManager.model.trim().ifBlank { AIConfigManager.DEFAULT_MODEL }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val jsonBody = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", parts)
                })
            })
            if (!systemInstruction.isNullOrBlank()) {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", systemInstruction))
                    })
                })
            }
            if (tools != null && tools.length() > 0) {
                put("tools", tools)
            }
            put("generationConfig", JSONObject().apply {
                put("temperature", temperature)
                if (!responseMimeType.isNullOrBlank()) {
                    put("responseMimeType", responseMimeType)
                }
                if (responseSchema != null) {
                    put("responseSchema", responseSchema)
                }
            })
        }

        val request = Request.Builder()
            .url(url)
            .post(jsonBody.toString().toRequestBody(mediaType))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                if (response.code == 429) {
                    throw QuotaExhaustedHttpException()
                }
                throw RestHttpException(response.code)
            }

            val root = if (responseBody.isBlank()) JSONObject() else JSONObject(responseBody)
            val candidates = root.optJSONArray("candidates")
            val extractedText = buildString {
                if (candidates != null && candidates.length() > 0) {
                    val candidate = candidates.getJSONObject(0)
                    val content = candidate.optJSONObject("content")
                    val respParts = content?.optJSONArray("parts")
                    if (respParts != null) {
                        for (i in 0 until respParts.length()) {
                            val t = respParts.optJSONObject(i)?.optString("text", "").orEmpty()
                            if (t.isNotEmpty()) {
                                if (isNotEmpty()) append('\n')
                                append(t)
                            }
                        }
                    }
                }
            }
            return@withContext GeminiRestResponse(
                text = extractedText.ifBlank { if (responseMimeType == "application/json") "{}" else "" },
                root = root
            )
        }
    }

    private suspend fun callGeminiEmbeddingApi(
        text: String,
        modelName: String,
        apiKey: String
    ): List<Double> = withContext(Dispatchers.IO) {
        val effectiveModel = if (
            modelName.isBlank() ||
            modelName == FirebaseRasheedAiService.EMBEDDING_MODEL_NAME
        ) {
            REST_EMBEDDING_MODEL_NAME
        } else {
            modelName.trim()
        }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$effectiveModel:embedContent?key=$apiKey"

        val jsonBody = JSONObject().apply {
            put("model", "models/$effectiveModel")
            put("content", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().put("text", text))
                })
            })
        }

        val request = Request.Builder()
            .url(url)
            .post(jsonBody.toString().toRequestBody(mediaType))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                if (response.code == 429) {
                    throw QuotaExhaustedHttpException()
                }
                throw RestHttpException(response.code)
            }

            val root = JSONObject(responseBody)
            val values = root.optJSONObject("embedding")?.optJSONArray("values")
                ?: throw IllegalStateException("لم يُعد مخدم التضمين أي متجه.")
            val vector = buildList {
                for (i in 0 until values.length()) {
                    add(values.getDouble(i))
                }
            }
            if (vector.isEmpty()) {
                throw IllegalStateException("لم يُعد مخدم التضمين أي متجه.")
            }
            return@withContext vector
        }
    }

    override suspend fun reviewProblematic(project: ResearchProject): Result<ProblematicReviewResult> {
        return try {
            val prompt = "راجع الإشكالية البحثية التالية للرسالة الأكاديمية: ${project.initialProblematic} بعنوان: ${project.title}. أجب بصيغة JSON يحتوي على alignmentAssessment, methodologyFit, keyRisksOrGaps (array), suggestedRefinements, verificationNotice."
            val jsonText = executeWithAutoRotation { apiKey -> callGeminiApi(prompt, apiKey) }
            val json = JSONObject(cleanJson(jsonText))
            val gapsArr = json.optJSONArray("keyRisksOrGaps")
            val gaps = mutableListOf<String>()
            if (gapsArr != null) {
                for (i in 0 until gapsArr.length()) {
                    gaps.add(gapsArr.getString(i))
                }
            }
            Result.success(
                ProblematicReviewResult(
                    alignmentAssessment = json.optString("alignmentAssessment", "تقييم جيد للإشكالية"),
                    methodologyFit = json.optString("methodologyFit", "الملاءمة المنهجية مقبولة"),
                    keyRisksOrGaps = gaps.ifEmpty { listOf("التأكد من شمولية المراجع الأساسية") },
                    suggestedRefinements = json.optString("suggestedRefinements", "ضبط صياغة التساؤلات الفرعية"),
                    verificationNotice = json.optString("verificationNotice", "يتحمل الباحث المسؤولية العلمية النهائية")
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(wrapException(e))
        }
    }

    override suspend fun reviewParagraph(
        project: ResearchProject,
        sectionTitle: String,
        originalParagraph: String,
        mode: AiAssistanceMode
    ): Result<ParagraphSuggestionResult> {
        return try {
            val prompt = "راجع هذه الفقرة من قسم ($sectionTitle): '$originalParagraph'. أجب بصيغة JSON يحتوي على suggestedText, rationale, verificationNotice."
            val jsonText = executeWithAutoRotation { apiKey -> callGeminiApi(prompt, apiKey) }
            val json = JSONObject(cleanJson(jsonText))
            Result.success(
                ParagraphSuggestionResult(
                    originalText = originalParagraph,
                    suggestedText = json.optString("suggestedText", originalParagraph),
                    rationale = json.optString("rationale", "تحسين الصياغة الأكاديمية"),
                    verificationNotice = json.optString("verificationNotice", "تنبيه: راجع المراجع الأصلية")
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(wrapException(e))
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
        if (imageBytes.size > MAX_REST_INLINE_BYTES) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = FILE_TOO_LARGE_REST_MESSAGE
                )
            )
        }

        return try {
            val encoded = encodeBase64(imageBytes)
            val prompt = """
                استخرج جميع النصوص المكتوبة في هذه الصورة (صفحة رقم $pageNumber) بدقة تامة كما وردت، بالعربية وأي عبارات فرنسية أو إنجليزية مرفقة.
                لا تلخّص ولا تضف أي تعليقات أو مقدمات، وأعد النص المستخرج فقط مع الحفاظ على ترتيب الفقرات والأرقام.
                إذا كانت الصورة خالية من النص أو غير مقروءة تماماً، أعد نصاً فارغاً.
            """.trimIndent()

            val parts = JSONArray().apply {
                put(JSONObject().put("inlineData", JSONObject().apply {
                    put("mimeType", mimeType)
                    put("data", encoded)
                }))
                put(JSONObject().put("text", prompt))
            }

            val resp = executeWithAutoRotation { apiKey ->
                callGeminiApiWithConfig(
                    parts = parts,
                    apiKey = apiKey,
                    temperature = 0.1,
                    responseMimeType = null,
                    responseSchema = null
                )
            }
            Result.success(resp.text.trim())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(wrapException(e))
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
        if (pdfBytes.size > MAX_REST_INLINE_BYTES) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = FILE_TOO_LARGE_REST_MESSAGE
                )
            )
        }

        return try {
            val encoded = encodeBase64(pdfBytes)
            val prompt = """
                استخرج النص الكامل من كل صفحة في ملف PDF المرفق بدقة تامة كما ورد (بالعربية وبأي مصطلحات أجنبية).
                حافظ على أرقام الصفحات الفعلية من 1 إلى آخر صفحة، ولا تختلق أي فقرة غير ظاهرة في المستند.
            """.trimIndent()

            val parts = JSONArray().apply {
                put(JSONObject().put("inlineData", JSONObject().apply {
                    put("mimeType", "application/pdf")
                    put("data", encoded)
                }))
                put(JSONObject().put("text", prompt))
            }

            val resp = executeWithAutoRotation { apiKey ->
                callGeminiApiWithConfig(
                    parts = parts,
                    apiKey = apiKey,
                    temperature = 0.1,
                    responseMimeType = "application/json",
                    responseSchema = buildPdfOcrRestSchema()
                )
            }

            val json = JSONObject(cleanJson(resp.text))
            val pagesArr = json.optJSONArray("pages")
            val parsedPages = buildList {
                if (pagesArr != null) {
                    for (i in 0 until pagesArr.length()) {
                        val obj = pagesArr.optJSONObject(i) ?: continue
                        val pageNum = obj.optInt("pageNumber", i + 1).coerceAtLeast(1)
                        val pageText = obj.optString("text").trim()
                        add(ExtractedGuidePage(pageNumber = pageNum, text = pageText))
                    }
                }
            }
            Result.success(parsedPages)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(wrapException(e))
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

        val totalTextBytes = nonBlankPages.sumOf { it.text.toByteArray(Charsets.UTF_8).size }
        if (totalTextBytes > MAX_REST_INLINE_BYTES) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = FILE_TOO_LARGE_REST_MESSAGE
                )
            )
        }

        val maxPage = nonBlankPages.maxOf { it.pageNumber }.coerceAtLeast(1)
        val pageChunks = chunkGuidePages(nonBlankPages, maxChunkChars = 8_000)
        val collectedRules = mutableListOf<ExtractedRuleCandidate>()
        var lastStatusMessage: String? = null
        var lastChunkError: Throwable? = null
        var succeededChunks = 0
        val schema = buildGuideRulesRestSchema()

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

            try {
                val parts = JSONArray().apply {
                    put(JSONObject().put("text", prompt))
                }
                val resp = executeWithAutoRotation { apiKey ->
                    callGeminiApiWithConfig(
                        parts = parts,
                        apiKey = apiKey,
                        temperature = 0.15,
                        responseMimeType = "application/json",
                        responseSchema = schema,
                        systemInstruction = RASHEED_REST_SYSTEM_INSTRUCTION
                    )
                }
                val parsed = parseGuideRulesJson(cleanJson(resp.text), maxPage)
                succeededChunks++
                collectedRules.addAll(parsed.rules)
                if (!parsed.statusMessage.isNullOrBlank()) {
                    lastStatusMessage = parsed.statusMessage
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastChunkError = wrapException(e)
            }
        }

        if (succeededChunks == 0) {
            val err = lastChunkError ?: IllegalStateException("تعذّر استخراج القواعد من الدليل.")
            return Result.failure(
                if (err is RasheedAiException) err else wrapException(err as Exception)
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
        return try {
            val vec = executeWithAutoRotation { apiKey ->
                callGeminiEmbeddingApi(cleanText, modelName, apiKey)
            }
            Result.success(vec)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(wrapException(e))
        }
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

        val tools = JSONArray().apply {
            put(JSONObject().put("google_search", JSONObject()))
        }
        val parts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
        }

        val maxAttempts = externalSearchBackoffMs.size + 1
        var lastBusyError: RasheedAiException? = null

        for (attempt in 0 until maxAttempts) {
            try {
                val resp = executeWithAutoRotation { apiKey ->
                    callGeminiApiWithConfig(
                        parts = parts,
                        apiKey = apiKey,
                        temperature = 0.1,
                        responseMimeType = null,
                        responseSchema = null,
                        systemInstruction = RASHEED_REST_SYSTEM_INSTRUCTION,
                        tools = tools
                    )
                }
                val parsed = parseExternalSearchResponse(resp, tab)
                return Result.success(parsed)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val wrapped = wrapException(e)
                val isRetryableBusy = wrapped.category == AiErrorCategory.TRANSIENT_OVERLOAD ||
                    wrapped.category == AiErrorCategory.QUOTA_EXCEEDED
                if (!isRetryableBusy) {
                    return Result.failure(wrapped)
                }
                lastBusyError = wrapped
                Log.w(TAG, "External search hit ${wrapped.category} (attempt ${attempt + 1}/$maxAttempts)", wrapped)
                if (attempt < externalSearchBackoffMs.size) {
                    delayFn(externalSearchBackoffMs[attempt])
                }
            }
        }

        val finalCause = lastBusyError ?: RasheedAiException(
            AiErrorCategory.TRANSIENT_OVERLOAD,
            GOOGLE_SEARCH_BUSY_MESSAGE
        )
        return Result.failure(
            RasheedAiException(
                category = finalCause.category,
                userMessage = GOOGLE_SEARCH_BUSY_MESSAGE,
                cause = finalCause
            )
        )
    }

    override suspend fun extractTextFromUrl(
        directUrl: String,
        engine: EngineAffiliation
    ): Result<ExternalUrlExtractionResult> {
        return try {
            val prompt = "استخرج النص والبيانات من الرابط: $directUrl. أجب بصيغة JSON يحتوي على readable (boolean), title, author, citation, extractedText."
            val jsonText = executeWithAutoRotation { apiKey -> callGeminiApi(prompt, apiKey) }
            val json = JSONObject(cleanJson(jsonText))
            val readable = json.optBoolean("readable", true)
            if (!readable) {
                return Result.failure(Exception(ExternalConnectorPolicy.URL_READ_ERROR_AR))
            }
            Result.success(
                ExternalUrlExtractionResult(
                    directUrl = directUrl,
                    title = json.optString("title", "عنوان مستخرج"),
                    extractedText = json.optString("extractedText", "النص المستخرج بنجاح"),
                    author = json.optString("author", "مؤلف"),
                    citation = json.optString("citation", "إحالة"),
                    extractionMethod = ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(wrapException(e))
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

        val prompt = FirebaseRasheedAiService.buildExploratoryDraftPrompt(
            project = project,
            sectionTitle = sectionTitle,
            promptOrKeywords = cleanKeywords
        )
        val tools = JSONArray().apply {
            put(JSONObject().put("google_search", JSONObject()))
        }
        val parts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
        }

        val maxAttempts = externalSearchBackoffMs.size + 1
        var lastBusyError: RasheedAiException? = null

        for (attempt in 0 until maxAttempts) {
            try {
                val resp = executeWithAutoRotation { apiKey ->
                    callGeminiApiWithConfig(
                        parts = parts,
                        apiKey = apiKey,
                        temperature = 0.25,
                        responseMimeType = null,
                        responseSchema = null,
                        systemInstruction = RASHEED_REST_SYSTEM_INSTRUCTION,
                        tools = tools
                    )
                }
                val rawText = resp.text.trim()
                if (rawText.isBlank()) {
                    return Result.failure(
                        RasheedAiException(
                            category = AiErrorCategory.OTHER,
                            userMessage = "أعاد المساعد مسودة استكشافية فارغة."
                        )
                    )
                }
                val chunks = resp.root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("groundingMetadata")
                    ?.optJSONArray("groundingChunks")
                val groundingCitations = buildList {
                    if (chunks != null) {
                        for (i in 0 until chunks.length()) {
                            val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                            val uri = web.optString("uri").trim()
                            if (uri.isBlank()) continue
                            val title = web.optString("title").trim().ifBlank { uri }
                            add(ExploratoryDraftCitation(title = title, url = uri))
                        }
                    }
                }.distinctBy { it.url }

                return Result.success(
                    FirebaseRasheedAiService.buildExploratoryDraftResult(
                        sectionTitle = sectionTitle,
                        userPrompt = cleanKeywords,
                        rawText = rawText,
                        groundingCitations = groundingCitations
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val wrapped = wrapException(e)
                val isRetryableBusy = wrapped.category == AiErrorCategory.TRANSIENT_OVERLOAD ||
                    wrapped.category == AiErrorCategory.QUOTA_EXCEEDED
                if (!isRetryableBusy) {
                    return Result.failure(wrapped)
                }
                lastBusyError = wrapped
                Log.w(TAG, "Exploratory draft grounding hit ${wrapped.category} (attempt ${attempt + 1}/$maxAttempts)", wrapped)
                if (attempt < externalSearchBackoffMs.size) {
                    delayFn(externalSearchBackoffMs[attempt])
                }
            }
        }

        val finalCause = lastBusyError ?: RasheedAiException(
            AiErrorCategory.TRANSIENT_OVERLOAD,
            GOOGLE_SEARCH_BUSY_MESSAGE
        )
        return Result.failure(
            RasheedAiException(
                category = finalCause.category,
                userMessage = GOOGLE_SEARCH_BUSY_MESSAGE,
                cause = finalCause
            )
        )
    }

    private fun parseExternalSearchResponse(
        resp: GeminiRestResponse,
        tab: ExternalSearchTab
    ): List<ExternalSourceCandidate> {
        val clean = cleanJson(resp.text)
        val parsed = mutableListOf<ExternalSourceCandidate>()
        val seenUrls = linkedSetOf<String>()

        val array: JSONArray? = when {
            clean.startsWith("[") -> runCatching { JSONArray(clean) }.getOrNull()
            clean.startsWith("{") -> {
                val obj = runCatching { JSONObject(clean) }.getOrNull()
                obj?.optJSONArray("sources")
                    ?: obj?.optJSONArray("candidates")
                    ?: obj?.optJSONArray("results")
            }
            else -> {
                val startIdx = clean.indexOf('[')
                val endIdx = clean.lastIndexOf(']')
                if (startIdx >= 0 && endIdx > startIdx) {
                    runCatching { JSONArray(clean.substring(startIdx, endIdx + 1)) }.getOrNull()
                } else {
                    null
                }
            }
        }

        if (array != null) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val url = obj.optString("directUrl")
                    .ifBlank { obj.optString("url") }
                    .trim()
                if (url.isBlank()) continue
                if (!ExternalConnectorPolicy.isUrlAllowedForEngine(url, tab.engineAffiliation)) continue
                if (!seenUrls.add(url)) continue
                val domain = ExternalConnectorPolicy.extractDomainHost(url)
                parsed.add(
                    ExternalSourceCandidate(
                        candidateId = "cand_${url.hashCode().toUInt()}_$i",
                        title = obj.optString("title").trim().ifBlank { url },
                        directUrl = url,
                        snippet = obj.optString("snippet").trim(),
                        citation = obj.optString("citation").trim().ifBlank { domain },
                        domain = domain,
                        engineAffiliation = tab.engineAffiliation
                    )
                )
            }
        }

        if (parsed.isNotEmpty()) {
            return parsed
        }

        // Fallback to groundingMetadata.groundingChunks when model omits inline JSON array
        val chunks = resp.root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("groundingMetadata")
            ?.optJSONArray("groundingChunks")
            ?: return emptyList()

        for (i in 0 until chunks.length()) {
            val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
            val uri = web.optString("uri").trim()
            if (uri.isBlank()) continue
            if (!ExternalConnectorPolicy.isUrlAllowedForEngine(uri, tab.engineAffiliation)) continue
            if (!seenUrls.add(uri)) continue
            val domain = ExternalConnectorPolicy.extractDomainHost(uri)
            parsed.add(
                ExternalSourceCandidate(
                    candidateId = "ext_${uri.hashCode().toUInt()}_$i",
                    title = web.optString("title").trim().ifBlank { uri },
                    directUrl = uri,
                    snippet = "",
                    citation = domain,
                    domain = domain,
                    engineAffiliation = tab.engineAffiliation
                )
            )
        }
        return parsed
    }

    private fun parseGuideRulesJson(rawJson: String, maxPage: Int): GuideRuleExtractionResult {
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

    private fun buildPdfOcrRestSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put("properties", JSONObject().apply {
            put("pages", JSONObject().apply {
                put("type", "ARRAY")
                put("description", "قائمة الصفحات والنص المستخرج من كل صفحة")
                put("items", JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", JSONObject().apply {
                        put("pageNumber", JSONObject().apply {
                            put("type", "INTEGER")
                            put("description", "رقم الصفحة بدءاً من 1")
                        })
                        put("text", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "النص المستخرج من الصفحة كما ورد بدقة")
                        })
                    })
                    put("required", JSONArray(listOf("pageNumber", "text")))
                })
            })
        })
        put("required", JSONArray(listOf("pages")))
    }

    private fun buildGuideRulesRestSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put("properties", JSONObject().apply {
            put("statusMessage", JSONObject().apply {
                put("type", "STRING")
                put("description", "رسالة توضيحية عند عدم العثور على قواعد واضحة أو وجود ملاحظة عن جودة النص")
            })
            put("rules", JSONObject().apply {
                put("type", "ARRAY")
                put("description", "القواعد المستخرجة من الدليل الجامعي")
                put("items", JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", JSONObject().apply {
                        put("ruleText", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "نص القاعدة الأكاديمية أو الشكلية باللغة العربية بدقة دون اختلاق")
                        })
                        put("category", JSONObject().apply {
                            put("type", "STRING")
                            put("enum", JSONArray(ExtractedRuleCategory.entries.map { it.wireValue }))
                            put("description", "تصنيف القاعدة")
                        })
                        put("sourcePage", JSONObject().apply {
                            put("type", "INTEGER")
                            put("description", "رقم الصفحة التي وردت فيها القاعدة في الوثيقة الأصلية")
                        })
                        put("sourceExcerpt", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "المقطع أو الفقرة الحرفية التي استُند إليها عند استخراج القاعدة")
                        })
                        put("confidence", JSONObject().apply {
                            put("type", "STRING")
                            put("enum", JSONArray(RuleConfidence.entries.map { it.wireValue }))
                            put("description", "مستوى الثقة في دقة الاستخراج")
                        })
                    })
                    put("required", JSONArray(listOf("ruleText", "category", "sourcePage", "sourceExcerpt", "confidence")))
                })
            })
        })
        put("required", JSONArray(listOf("rules")))
    }

    private fun encodeBase64(bytes: ByteArray): String =
        runCatching { android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP) }
            .getOrElse { Base64.getEncoder().encodeToString(bytes) }

    private fun cleanJson(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewLine = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewLine >= 0) trimmed.substring(firstNewLine + 1) else trimmed.removePrefix("```")
        val lastFence = withoutOpen.lastIndexOf("```")
        return (if (lastFence >= 0) withoutOpen.substring(0, lastFence) else withoutOpen).trim()
    }

    private fun wrapException(e: Exception): RasheedAiException {
        return if (e is RasheedAiException) {
            e
        } else {
            RasheedAiException(
                AiErrorCategory.OTHER,
                e.message ?: "تعذّر معالجة استجابة Gemini REST API.",
                e
            )
        }
    }

    companion object {
        const val QUOTA_EXHAUSTED_MESSAGE =
            "تم استهلاك حصة جميع مفاتيح API. يرجى إضافة مفتاح جديد أو الانتظار."
        const val FILE_TOO_LARGE_REST_MESSAGE =
            "حجم الملف كبير جداً على واجهة REST. يرجى استخدام محرك Firebase للملفات الكبيرة."
        const val GOOGLE_SEARCH_BUSY_MESSAGE =
            "خوادم البحث في جوجل مشغولة حالياً. يرجى المحاولة بعد بضع دقائق."
        const val SEMANTIC_REST_FALLBACK_MESSAGE =
            "البحث الدلالي غير متاح في وضع REST حالياً، تم التحويل للبحث بالكلمات المفتاحية."
        const val REST_EMBEDDING_MODEL_NAME = "text-embedding-004"
        const val MAX_REST_INLINE_BYTES = 20 * 1024 * 1024
        val EXTERNAL_SEARCH_RETRY_BACKOFF_MS = listOf(3_000L, 7_000L)
        const val MAX_TIMEOUT_RETRIES = 1
        const val MAX_429_SAME_KEY_RETRIES = 0

        private val RASHEED_REST_SYSTEM_INSTRUCTION = """
            أنت المساعد البحثي الأكاديمي «رَشيد» المخصص لمساعدة الباحث الفرد في إعداد الرسائل والأطروحات العلمية.
            المبادئ الملزمة:
            1. الباحث هو صاحب المشروع العلمي والمسؤول عن اختياراته ونتائجه؛ دورك استشاري تحليلي وتحريري فقط.
            2. يُمنع منعاً باتاً اختلاق أي نص قانوني أو فصل تشريعي أو قرار قضائي أو مرجع علمي أو اقتباس أو رقم صفحة.
            3. عند غياب السند الكافي في المصادر المتاحة، صرّح بوضوح: «لم أعثر على دليل كافٍ في المصادر المتاحة للتحقق من هذه المعلومة».
            4. التزم بالفصحى الأكاديمية الرصينة وتجنب العبارات الآلية النمطية والحشو والتكرار.
            5. احترم الفروق الجوهرية بين البحث القانوني، والبحث الشرعي، والبحث المقارن.
        """.trimIndent()

        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        }
    }
}
