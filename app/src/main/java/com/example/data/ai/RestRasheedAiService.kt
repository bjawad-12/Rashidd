package com.example.data.ai

import android.util.Log
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExternalConnectorPolicy
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExternalSourceCandidate
import com.example.domain.model.ExternalUrlExtractionResult
import com.example.domain.model.ResearchProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private const val TAG = "RestRasheedAiService"

class RestRasheedAiService(
    private val configManager: AIConfigManager,
    private val client: OkHttpClient = defaultOkHttpClient()
) : RasheedAiService {

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    private class QuotaExhaustedHttpException : IOException("HTTP 429 Resource Exhausted")
    private class RestHttpException(val statusCode: Int) : IOException("Gemini REST API HTTP $statusCode")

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
                val category = if (e.statusCode in listOf(429)) {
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

    private suspend fun callGeminiApi(prompt: String, apiKey: String): String = withContext(Dispatchers.IO) {
        val model = configManager.model.trim().ifBlank { AIConfigManager.DEFAULT_MODEL }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val jsonBody = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", prompt))
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.3)
                put("responseMimeType", "application/json")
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
            val candidates = root.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val candidate = candidates.getJSONObject(0)
                val content = candidate.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                if (parts != null && parts.length() > 0) {
                    return@withContext parts.getJSONObject(0).optString("text", "")
                }
            }
            return@withContext "{}"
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

    override suspend fun searchExternalSources(
        query: String,
        tab: ExternalSearchTab
    ): Result<List<ExternalSourceCandidate>> {
        return try {
            val prompt = "ابحث عن مصادر أكاديمية لـ: $query. أجب بصيغة JSON كقائمة عناصر تحتوي على title, directUrl, snippet, citation."
            val jsonText = executeWithAutoRotation { apiKey -> callGeminiApi(prompt, apiKey) }
            val clean = cleanJson(jsonText)
            val arr = if (clean.startsWith("[")) JSONArray(clean) else JSONObject(clean).optJSONArray("sources") ?: JSONArray()
            val list = mutableListOf<ExternalSourceCandidate>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val url = obj.optString("directUrl", "https://example.com")
                val domain = ExternalConnectorPolicy.extractDomainHost(url)
                list.add(
                    ExternalSourceCandidate(
                        candidateId = "cand_${System.currentTimeMillis()}_$i",
                        title = obj.optString("title", "مرجع أكاديمي"),
                        directUrl = url,
                        snippet = obj.optString("snippet", query),
                        citation = obj.optString("citation", "مرجع موثق"),
                        domain = domain,
                        engineAffiliation = if (tab == ExternalSearchTab.ISLAMIC) EngineAffiliation.ENGINE_ISLAMIC else EngineAffiliation.ENGINE_LEGAL
                    )
                )
            }
            Result.success(list)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(wrapException(e))
        }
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

    private fun cleanJson(raw: String): String {
        return raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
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
        const val MAX_TIMEOUT_RETRIES = 1
        const val MAX_429_SAME_KEY_RETRIES = 0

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
