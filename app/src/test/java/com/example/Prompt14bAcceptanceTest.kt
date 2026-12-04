package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AIConfigManager
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.RasheedAiException
import com.example.data.ai.RestRasheedAiService
import com.example.data.repository.InMemoryResearchRepository
import com.example.domain.model.ArabicTextNormalizer
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExtractedGuidePage
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SearchBackend
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePage
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceVerificationStatus
import com.example.ui.state.WorkspaceViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Base64
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.KeyGenerator
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Prompt14bAcceptanceTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context

    private val sampleProject = ResearchProject(
        id = "proj_14b",
        userId = "user_14b",
        title = "ضوابط الصياغة القانونية في الأبحاث الأكاديمية",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.LAW.name,
        researchTopic = "دليل المنهجية الجامعي",
        initialProblematic = "ما أثر الأدلة الجامعية في توحيد التوثيق؟",
        primaryMethodology = "المنهج التحليلي",
        language = ResearchLanguage.ARABIC.name
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val prefsFile = File(context.applicationInfo.dataDir, "shared_prefs/${AIConfigManager.PREFS_FILE_NAME}.xml")
        if (prefsFile.exists()) {
            prefsFile.delete()
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun configuredRestManager(autoRotate: Boolean = true): AIConfigManager {
        return AIConfigManager(context).apply {
            provider = AIConfigManager.PROVIDER_REST
            model = "gemini-3.8-flash-lite"
            this.autoRotate = autoRotate
            setApiKeys(listOf("AIzaSyTestKeyPrompt14bAlpha"))
            currentKeyIndex = 0
        }
    }

    @Test
    fun `rest extractTextFromImage sends inlineData base64 and rejects over 20MB`() = runBlocking {
        val rawImage = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05)
        var capturedRequestJson: JSONObject? = null

        val mockClient = buildMockClient { request ->
            capturedRequestJson = readRequestJson(request)
            buildGeminiTextResponse(request, "تنص المادة الأولى على توثيق الهوامش أسفل كل صفحة.")
        }

        val service = RestRasheedAiService(configuredRestManager(), mockClient)
        val okRes = service.extractTextFromImage(rawImage, "image/png", pageNumber = 3)

        assertTrue(okRes.isSuccess)
        assertEquals("تنص المادة الأولى على توثيق الهوامش أسفل كل صفحة.", okRes.getOrThrow())

        val parts = capturedRequestJson!!
            .getJSONArray("contents")
            .getJSONObject(0)
            .getJSONArray("parts")
        val inlineData = parts.getJSONObject(0).getJSONObject("inlineData")
        assertEquals("image/png", inlineData.getString("mimeType"))
        assertEquals(Base64.getEncoder().encodeToString(rawImage), inlineData.getString("data"))

        val oversized = ByteArray(RestRasheedAiService.MAX_REST_INLINE_BYTES + 1)
        val tooBigRes = service.extractTextFromImage(oversized, "image/png", pageNumber = 1)
        assertTrue(tooBigRes.isFailure)
        val ex = tooBigRes.exceptionOrNull() as RasheedAiException
        assertEquals(
            "حجم الملف كبير جداً على واجهة REST. يرجى استخدام محرك Firebase للملفات الكبيرة.",
            ex.userMessage
        )
    }

    @Test
    fun `rest extractTextFromPdfDocument sends inlineData application pdf with json schema and enforces 20MB limit`() = runBlocking {
        val pdfBytes = "%PDF-1.4\n%Mock".toByteArray(Charsets.UTF_8)
        var capturedRequestJson: JSONObject? = null

        val mockClient = buildMockClient { request ->
            capturedRequestJson = readRequestJson(request)
            buildGeminiTextResponse(
                request,
                """
                {
                  "pages": [
                    {"pageNumber": 1, "text": "يُعتمد خط Amiri بحجم 14 في المتن."},
                    {"pageNumber": 2, "text": "تُضبط الهوامش بمقدار 2.5 سم من كل جهة."}
                  ]
                }
                """.trimIndent()
            )
        }

        val service = RestRasheedAiService(configuredRestManager(), mockClient)
        val res = service.extractTextFromPdfDocument(pdfBytes)

        assertTrue(res.isSuccess)
        val pages = res.getOrThrow()
        assertEquals(2, pages.size)
        assertEquals(1, pages[0].pageNumber)
        assertTrue(pages[0].text.contains("Amiri"))

        val parts = capturedRequestJson!!.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        val inlineData = parts.getJSONObject(0).getJSONObject("inlineData")
        assertEquals("application/pdf", inlineData.getString("mimeType"))
        assertEquals(Base64.getEncoder().encodeToString(pdfBytes), inlineData.getString("data"))

        val genConfig = capturedRequestJson.getJSONObject("generationConfig")
        assertEquals("application/json", genConfig.getString("responseMimeType"))
        assertTrue(genConfig.has("responseSchema"))

        val oversized = ByteArray(RestRasheedAiService.MAX_REST_INLINE_BYTES + 10)
        val overRes = service.extractTextFromPdfDocument(oversized)
        assertTrue(overRes.isFailure)
        assertEquals(
            RestRasheedAiService.FILE_TOO_LARGE_REST_MESSAGE,
            (overRes.exceptionOrNull() as RasheedAiException).userMessage
        )
    }

    @Test
    fun `rest extractGuideRules passes responseSchema and parses structured rules`() = runBlocking {
        var capturedRequestJson: JSONObject? = null
        val mockClient = buildMockClient { request ->
            capturedRequestJson = readRequestJson(request)
            buildGeminiTextResponse(
                request,
                """
                {
                  "statusMessage": "تم استخراج القواعد بنجاح",
                  "rules": [
                    {
                      "ruleText": "يجب أن لا تقل هوامش الصفحة عن 2.5 سم.",
                      "category": "margins",
                      "sourcePage": 4,
                      "sourceExcerpt": "تُحدد هوامش الورقة بمقدار 2.5 سم.",
                      "confidence": "HIGH"
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val service = RestRasheedAiService(configuredRestManager(), mockClient)
        val result = service.extractGuideRules(
            project = sampleProject,
            guideTitle = "دليل الأطروحات الجامعية",
            issuingInstitution = "كلية الحقوق والعلوم السياسية",
            pages = listOf(
                ExtractedGuidePage(pageNumber = 4, text = "تُحدد هوامش الورقة بمقدار 2.5 سم.")
            )
        )

        assertTrue(result.isSuccess)
        val extracted = result.getOrThrow()
        assertEquals(1, extracted.rules.size)
        assertEquals(ExtractedRuleCategory.MARGINS, extracted.rules[0].category)
        assertEquals(RuleConfidence.HIGH, extracted.rules[0].confidence)
        assertEquals(4, extracted.rules[0].sourcePage)

        val genConfig = capturedRequestJson!!.getJSONObject("generationConfig")
        assertEquals("application/json", genConfig.getString("responseMimeType"))
        val schemaProps = genConfig.getJSONObject("responseSchema").getJSONObject("properties")
        assertTrue(schemaProps.has("rules"))
    }

    @Test
    fun `rest searchExternalSources retries max 2 times with 3s and 7s backoff on 503 and returns friendly Arabic busy message`() = runBlocking {
        val recordedDelays = mutableListOf<Long>()
        var attempts = 0
        val mockClient = buildMockClient { request ->
            attempts++
            buildJsonResponse(request, 503, """{"error":{"code":503,"status":"UNAVAILABLE"}}""")
        }

        val service = RestRasheedAiService(
            configManager = configuredRestManager(),
            client = mockClient,
            externalSearchBackoffMs = RestRasheedAiService.EXTERNAL_SEARCH_RETRY_BACKOFF_MS,
            delayFn = { ms -> recordedDelays.add(ms) }
        )

        val failResult = service.searchExternalSources("حكم بيع الغرر", ExternalSearchTab.ISLAMIC)
        assertTrue(failResult.isFailure)
        assertEquals(3, attempts)
        assertEquals(listOf(3_000L, 7_000L), recordedDelays)
        val ex = failResult.exceptionOrNull() as RasheedAiException
        assertEquals(
            "خوادم البحث في جوجل مشغولة حالياً. يرجى المحاولة بعد بضع دقائق.",
            ex.userMessage
        )

        // Verify recovery on attempt 3 after two 429s + grounding tool configuration
        val recoveryDelays = mutableListOf<Long>()
        var recoverAttempts = 0
        var lastPayload: JSONObject? = null
        val recoverClient = buildMockClient { request ->
            recoverAttempts++
            lastPayload = readRequestJson(request)
            if (recoverAttempts < 3) {
                buildJsonResponse(request, 429, """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED"}}""")
            } else {
                buildGeminiTextResponse(
                    request,
                    """[{"title":"بداية المجتهد","directUrl":"https://shamela.ws/book/21696/10","snippet":"بيع الغرر","citation":"ابن رشد"}]"""
                )
            }
        }
        val recoverService = RestRasheedAiService(
            configManager = configuredRestManager(autoRotate = false),
            client = recoverClient,
            externalSearchBackoffMs = listOf(3_000L, 7_000L),
            delayFn = { ms -> recoveryDelays.add(ms) }
        )
        val okRes = recoverService.searchExternalSources("بيع الغرر", ExternalSearchTab.ISLAMIC)
        assertTrue(okRes.isSuccess)
        assertEquals(3, recoverAttempts)
        assertEquals(listOf(3_000L, 7_000L), recoveryDelays)
        assertEquals(1, okRes.getOrThrow().size)
        assertTrue(lastPayload!!.has("tools"))
        assertFalse(lastPayload.getJSONObject("generationConfig").has("responseMimeType"))
    }

    @Test
    fun `firebase searchExternalSources retries max 2 times with 3s and 7s delays and returns friendly Arabic busy message`() = runBlocking {
        val recordedDelays = mutableListOf<Long>()
        var attempts = 0
        val service = FirebaseRasheedAiService(
            externalSearchInvoker = {
                attempts++
                throw RuntimeException("HTTP 503 Service Unavailable")
            },
            delayFn = { ms -> recordedDelays.add(ms) }
        )

        val result = service.searchExternalSources("Article 1101 Code civil", ExternalSearchTab.LEGAL)
        assertTrue(result.isFailure)
        assertEquals(3, attempts)
        assertEquals(listOf(3_000L, 7_000L), recordedDelays)
        val ex = result.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.TRANSIENT_OVERLOAD, ex.category)
        assertEquals(
            "خوادم البحث في جوجل مشغولة حالياً. يرجى المحاولة بعد بضع دقائق.",
            ex.userMessage
        )
    }

    @Test
    fun `rest generateTextEmbedding uses text-embedding-004 and semantic search works with cached vectors or falls back to keyword`() = runBlocking {
        var requestedUrl = ""
        val mockClient = buildMockClient { request ->
            requestedUrl = request.url.toString()
            buildJsonResponse(request, 200, """{"embedding":{"values":[1.0, 0.0, 0.0]}}""")
        }

        val restService = RestRasheedAiService(configuredRestManager(), mockClient)
        val vecRes = restService.generateTextEmbedding("المسؤولية التقصيرية")
        assertTrue(vecRes.isSuccess)
        assertTrue(requestedUrl.contains("models/text-embedding-004:embedContent"))
        assertEquals(listOf(1.0, 0.0, 0.0), vecRes.getOrThrow())

        val repo = InMemoryResearchRepository()
        val pid = repo.createProject("user_14b", sampleProject).getOrThrow()

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = restService,
            currentUserId = "user_14b",
            projectId = pid
        )

        val cachedPassage = SourcePassage(
            id = "p_sem_1",
            passageId = "p_sem_1",
            projectId = pid,
            sourceId = "src_1",
            documentTitle = "مجلة الالتزامات والعقود",
            pageNumber = 12L,
            text = "كل فعل أياً كان يرتكبه الشخص يحدث ضرراً للغير يلزم بالتعويض.",
            keywords = ArabicTextNormalizer.tokenize("كل فعل ايا كان يرتكبه الشخص يحدث ضررا للغير يلزم بالتعويض"),
            embeddingVector = listOf(0.95, 0.05, 0.0),
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
        )

        vm.searchPassages(
            query = "التعويض عن الضرر",
            backend = SearchBackend.SEMANTIC,
            overridePassages = listOf(cachedPassage)
        )
        val firstHits = withTimeout(5_000L) {
            vm.searchHits.first { it.isNotEmpty() }
        }

        assertEquals(1, firstHits.size)
        assertEquals(SearchBackend.SEMANTIC, firstHits.first().backend)
        assertNull(vm.message.value)

        // Now verify graceful fallback to Keyword Search when passage lacks cached embedding vector
        val uncachedPassage = cachedPassage.copy(
            id = "p_kw_only",
            passageId = "p_kw_only",
            embeddingVector = emptyList()
        )
        vm.searchPassages(
            query = "يرتكبه الشخص",
            backend = SearchBackend.SEMANTIC,
            overridePassages = listOf(uncachedPassage)
        )
        val fallbackMsg1 = withTimeout(5_000L) {
            vm.message.first { it != null }
        }
        val fallbackHits1 = withTimeout(5_000L) {
            vm.searchHits.first { hits ->
                hits.any { it.passage.passageId == "p_kw_only" }
            }
        }

        assertEquals(1, fallbackHits1.size)
        assertEquals(SearchBackend.KEYWORD, fallbackHits1.first().backend)
        assertEquals(
            "البحث الدلالي غير متاح في وضع REST حالياً، تم التحويل للبحث بالكلمات المفتاحية.",
            fallbackMsg1
        )

        // Also verify graceful fallback when REST embedding endpoint fails (e.g., 503)
        val failingClient = buildMockClient { request ->
            buildJsonResponse(request, 503, """{"error":{"code":503,"status":"UNAVAILABLE"}}""")
        }
        val failingRestService = RestRasheedAiService(configuredRestManager(), failingClient)
        val vmFallback = WorkspaceViewModel(
            repository = repo,
            aiService = failingRestService,
            currentUserId = "user_14b",
            projectId = pid
        )
        vmFallback.searchPassages(
            query = "يرتكبه الشخص",
            backend = SearchBackend.SEMANTIC,
            overridePassages = listOf(cachedPassage)
        )
        val fallbackMsg2 = withTimeout(5_000L) {
            vmFallback.message.first { it != null }
        }
        val fallbackHits2 = withTimeout(5_000L) {
            vmFallback.searchHits.first { it.isNotEmpty() }
        }

        assertEquals(1, fallbackHits2.size)
        assertEquals(SearchBackend.KEYWORD, fallbackHits2.first().backend)
        assertEquals(
            "البحث الدلالي غير متاح في وضع REST حالياً، تم التحويل للبحث بالكلمات المفتاحية.",
            fallbackMsg2
        )
        assertNull(vmFallback.error.value)
    }

    private fun readRequestJson(request: Request): JSONObject {
        val buffer = Buffer()
        request.body?.writeTo(buffer)
        return JSONObject(buffer.readUtf8())
    }

    private fun buildMockClient(handler: (Request) -> Response): OkHttpClient {
        return OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()
    }

    private fun buildGeminiTextResponse(request: Request, text: String): Response {
        val quoted = JSONObject.quote(text)
        val payload = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": $quoted }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        return buildJsonResponse(request, 200, payload)
    }

    private fun buildJsonResponse(request: Request, code: Int, body: String): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Error")
            .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
            .build()
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun registerTestAndroidKeyStore() {
            if (Security.getProvider("AndroidKeyStore") == null) {
                Security.addProvider(Prompt14bRobolectricKeyStoreProvider())
            }
        }
    }
}

private class Prompt14bRobolectricKeyStoreProvider : Provider(
    "AndroidKeyStore",
    1.0,
    "In-memory AndroidKeyStore test provider for Prompt 14b Robolectric tests"
) {
    init {
        put("KeyStore.AndroidKeyStore", InMemoryKeyStoreSpi::class.java.name)
        put("KeyGenerator.AES", InMemoryAesKeyGeneratorSpi::class.java.name)
    }

    class InMemoryKeyStoreSpi : KeyStoreSpi() {
        companion object {
            val entries = ConcurrentHashMap<String, Key>()
        }

        override fun engineGetKey(alias: String?, password: CharArray?): Key? =
            alias?.let { entries[it] }

        override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null
        override fun engineGetCertificate(alias: String?): Certificate? = null
        override fun engineGetCreationDate(alias: String?): Date? = Date(0L)

        override fun engineSetKeyEntry(
            alias: String?,
            key: Key?,
            password: CharArray?,
            chain: Array<out Certificate>?
        ) {
            if (alias != null && key != null) entries[alias] = key
        }

        override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<out Certificate>?) = Unit
        override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) = Unit
        override fun engineDeleteEntry(alias: String?) {
            if (alias != null) entries.remove(alias)
        }

        override fun engineAliases(): Enumeration<String> = Collections.enumeration(entries.keys)
        override fun engineContainsAlias(alias: String?): Boolean = alias != null && entries.containsKey(alias)
        override fun engineSize(): Int = entries.size
        override fun engineIsKeyEntry(alias: String?): Boolean = engineContainsAlias(alias)
        override fun engineIsCertificateEntry(alias: String?): Boolean = false
        override fun engineGetCertificateAlias(cert: Certificate?): String? = null
        override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit
        override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
    }

    class InMemoryAesKeyGeneratorSpi : KeyGeneratorSpi() {
        private var currentAlias: String? = null
        private var keySize: Int = 256
        private val delegate = KeyGenerator.getInstance("AES")

        override fun engineInit(random: SecureRandom?) {
            delegate.init(keySize, random ?: SecureRandom())
        }

        override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) {
            if (params is android.security.keystore.KeyGenParameterSpec) {
                currentAlias = params.keystoreAlias
                keySize = if (params.keySize > 0) params.keySize else 256
            }
            delegate.init(keySize, random ?: SecureRandom())
        }

        override fun engineInit(keysize: Int, random: SecureRandom?) {
            this.keySize = keysize
            delegate.init(keysize, random ?: SecureRandom())
        }

        override fun engineGenerateKey(): SecretKey {
            val secret = delegate.generateKey()
            currentAlias?.let { alias ->
                InMemoryKeyStoreSpi.entries[alias] = secret
            }
            return secret
        }
    }
}
