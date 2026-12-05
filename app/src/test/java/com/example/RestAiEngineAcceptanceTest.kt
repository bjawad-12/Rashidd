package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.firebase.isFirebaseConfigured
import com.example.data.ai.AIConfigManager
import com.example.data.ai.AIEngineFactory
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.LocalRasheedAiService
import com.example.data.ai.RasheedAiException
import com.example.data.ai.RestRasheedAiService
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.ui.screens.AISettingsModule
import com.example.ui.screens.WorkspaceOverviewModule
import com.example.ui.state.AiActionState
import com.example.ui.theme.RasheedTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.SocketTimeoutException
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.KeyGenerator
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class RestAiEngineAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    private val sampleProject = ResearchProject(
        id = "proj_rest_13",
        userId = "user_rest_13",
        title = "توظيف الذكاء الاصطناعي في البحث القانوني",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.LAW.name,
        researchTopic = "المسؤولية المدنية",
        initialProblematic = "ما حدود المسؤولية القانونية عن أخطاء الأنظمة الذكية؟",
        primaryMethodology = "المنهج التحليلي",
        language = ResearchLanguage.ARABIC.name,
        status = ProjectStatus.WRITING.name
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val prefsFile = File(context.applicationInfo.dataDir, "shared_prefs/${AIConfigManager.PREFS_FILE_NAME}.xml")
        if (prefsFile.exists()) {
            prefsFile.delete()
        }
    }

    @Test
    fun `test 1 and 2 - AIConfigManager saves and retrieves 3 keys without storing plaintext in XML`() {
        val mockKeys = listOf(
            "AIzaSyMockSecretKeyAlpha1111",
            "AIzaSyMockSecretKeyBeta2222",
            "AIzaSyMockSecretKeyGamma3333"
        )

        val configManager = AIConfigManager(context)
        configManager.provider = AIConfigManager.PROVIDER_REST
        configManager.model = "gemini-4-hydrogen"
        configManager.autoRotate = true
        configManager.setApiKeys(mockKeys)
        configManager.currentKeyIndex = 1

        // Re-instantiate to prove persistence across reads
        val reloaded = AIConfigManager(context)
        assertEquals(AIConfigManager.PROVIDER_REST, reloaded.provider)
        assertEquals("gemini-4-hydrogen", reloaded.model)
        assertTrue(reloaded.autoRotate)
        assertEquals(1, reloaded.currentKeyIndex)
        assertEquals(mockKeys, reloaded.getApiKeys())

        // Verify raw shared_prefs XML file does NOT contain any key in plain text
        val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        val xmlFile = File(prefsDir, "${AIConfigManager.PREFS_FILE_NAME}.xml")
        assertTrue("EncryptedSharedPreferences file should exist", xmlFile.exists())
        val rawXml = xmlFile.readText()
        mockKeys.forEach { secretKey ->
            assertFalse(
                "API key must NOT appear in plain text in SharedPreferences XML",
                rawXml.contains(secretKey)
            )
        }
    }

    @Test
    fun `test 3 - AIEngineFactory switches between Firebase, Local safety net, and RestRasheedAiService`() {
        val configManager = AIConfigManager(context)

        // Default is FIREBASE; when Firebase is unconfigured, safety net falls back to LocalRasheedAiService
        configManager.provider = AIConfigManager.PROVIDER_FIREBASE
        assertFalse(isFirebaseConfigured(context))
        assertTrue(
            AIEngineFactory.createService(context, configManager) is LocalRasheedAiService
        )

        // REST without keys falls back safely to FirebaseRasheedAiService
        configManager.provider = AIConfigManager.PROVIDER_REST
        configManager.setApiKeys(emptyList())
        assertTrue(
            AIEngineFactory.createService(context, configManager) is FirebaseRasheedAiService
        )

        // REST with keys returns RestRasheedAiService
        configManager.setApiKeys(listOf("AIzaSyFactoryTestKey001"))
        assertTrue(
            AIEngineFactory.createService(context, configManager) is RestRasheedAiService
        )

        // When Firebase is configured and provider is FIREBASE, returns FirebaseRasheedAiService
        try {
            FirebaseApp.clearInstancesForTest()
            val configuredOptions = FirebaseOptions.Builder()
                .setProjectId("rasheed-configured-test")
                .setApplicationId("1:1234567890:android:abcdef123456")
                .setApiKey("AIzaSyConfiguredFirebaseTestKey")
                .build()
            FirebaseApp.initializeApp(context, configuredOptions)
            assertTrue(isFirebaseConfigured(context))

            configManager.provider = AIConfigManager.PROVIDER_FIREBASE
            assertTrue(
                AIEngineFactory.createService(context, configManager) is FirebaseRasheedAiService
            )
        } finally {
            FirebaseApp.clearInstancesForTest()
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun `test 4 - auto-rotation succeeds when key 1 returns 429 and key 2 returns 200`() = runBlocking {
        val configManager = AIConfigManager(context).apply {
            provider = AIConfigManager.PROVIDER_REST
            model = "gemini-3.8-flash-lite"
            autoRotate = true
            setApiKeys(listOf("KEY_ALPHA_1", "KEY_BETA_2", "KEY_GAMMA_3"))
            currentKeyIndex = 0
        }

        val usedKeys = mutableListOf<String>()
        val mockClient = buildMockClient { request ->
            val keyUsed = request.url.queryParameter("key").orEmpty()
            usedKeys.add(keyUsed)
            if (keyUsed == "KEY_ALPHA_1") {
                buildJsonResponse(request, 429, """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED"}}""")
            } else {
                buildGeminiSuccessResponse(
                    request,
                    """
                    {
                      "alignmentAssessment": "اتساق ممتاز",
                      "methodologyFit": "ملائم تماماً",
                      "keyRisksOrGaps": ["ضبط الإطار الزمني"],
                      "suggestedRefinements": "صياغة سؤال فرعي إضافي",
                      "verificationNotice": "مسؤولية الباحث"
                    }
                    """.trimIndent()
                )
            }
        }

        val service = RestRasheedAiService(configManager, mockClient)
        val result = service.reviewProblematic(sampleProject)

        assertTrue("Expected success after rotating to key 2", result.isSuccess)
        assertEquals(listOf("KEY_ALPHA_1", "KEY_BETA_2"), usedKeys)
        assertEquals(1, configManager.currentKeyIndex)
        assertEquals("اتساق ممتاز", result.getOrThrow().alignmentAssessment)
    }

    @Test
    fun `test 5 - auto-rotation failure stops after trying all 3 keys and throws QUOTA_EXCEEDED`() = runBlocking {
        val keys = listOf("KEY_1", "KEY_2", "KEY_3")
        val configManager = AIConfigManager(context).apply {
            provider = AIConfigManager.PROVIDER_REST
            model = "gemini-3.8-flash-lite"
            autoRotate = true
            setApiKeys(keys)
            currentKeyIndex = 0
        }

        val usedKeys = mutableListOf<String>()
        val mockClient = buildMockClient { request ->
            usedKeys.add(request.url.queryParameter("key").orEmpty())
            buildJsonResponse(request, 429, """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED"}}""")
        }

        val service = RestRasheedAiService(configManager, mockClient)
        val result = service.reviewProblematic(sampleProject)

        assertTrue(result.isFailure)
        assertEquals(3, usedKeys.size)
        assertEquals(keys, usedKeys)
        val ex = result.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.QUOTA_EXCEEDED, ex.category)
        assertEquals(RestRasheedAiService.QUOTA_EXHAUSTED_MESSAGE, ex.userMessage)
    }

    @Test
    fun `test 6 - zero 429 retries when autoRotate is false`() = runBlocking {
        val configManager = AIConfigManager(context).apply {
            provider = AIConfigManager.PROVIDER_REST
            model = "gemini-3.8-flash-lite"
            autoRotate = false
            setApiKeys(listOf("KEY_SINGLE_1", "KEY_UNUSED_2"))
            currentKeyIndex = 0
        }

        var attemptCount = 0
        val mockClient = buildMockClient { request ->
            attemptCount++
            buildJsonResponse(request, 429, """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED"}}""")
        }

        val service = RestRasheedAiService(configManager, mockClient)
        val result = service.reviewProblematic(sampleProject)

        assertTrue(result.isFailure)
        assertEquals("Must NOT retry HTTP 429 when autoRotate is false", 1, attemptCount)
        val ex = result.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.QUOTA_EXCEEDED, ex.category)
    }

    @Test
    fun `network timeout retries at most once before returning TRANSIENT_OVERLOAD`() = runBlocking {
        val configManager = AIConfigManager(context).apply {
            provider = AIConfigManager.PROVIDER_REST
            model = "gemini-3.8-flash-lite"
            autoRotate = true
            setApiKeys(listOf("KEY_TIMEOUT_1", "KEY_TIMEOUT_2"))
            currentKeyIndex = 0
        }

        var attemptCount = 0
        val mockClient = buildMockClient {
            attemptCount++
            throw SocketTimeoutException("Simulated read timeout")
        }

        val service = RestRasheedAiService(configManager, mockClient)
        val result = service.reviewProblematic(sampleProject)

        assertTrue(result.isFailure)
        assertEquals("Timeout should allow 1 initial attempt + max 1 retry = 2 calls", 2, attemptCount)
        val ex = result.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.TRANSIENT_OVERLOAD, ex.category)
    }

    @Test
    fun `quota exceeded error in UI displays Manage API Keys button and routes to settings`() {
        var openedSettings = false
        composeRule.setContent {
            RasheedTheme {
                WorkspaceOverviewModule(
                    project = sampleProject,
                    outlineCount = 2,
                    sectionsCount = 1,
                    sourcesCount = 1,
                    pendingNotesCount = 0,
                    confirmedGuideRulesCount = 1,
                    problematicReviewState = AiActionState.Error(
                        message = RestRasheedAiService.QUOTA_EXHAUSTED_MESSAGE,
                        category = AiErrorCategory.QUOTA_EXCEEDED
                    ),
                    onUpdateStatus = {},
                    onRequestProblematicReview = {},
                    onNavigateModule = {},
                    onOpenAiSettings = { openedSettings = true }
                )
            }
        }

        composeRule.onNodeWithTag("problematic_ai_error_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(RestRasheedAiService.QUOTA_EXHAUSTED_MESSAGE).assertIsDisplayed()
        composeRule.onNodeWithTag("problematic_manage_api_keys_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertTrue(openedSettings)
    }

    @Test
    fun `AISettingsModule configures REST provider, model, autoRotate, and saves keys locally`() {
        composeRule.setContent {
            RasheedTheme {
                AISettingsModule(onBack = {})
            }
        }

        // Open provider dropdown and choose REST
        composeRule.onNodeWithTag("dropdown_ai_provider").performClick()
        composeRule.onNodeWithTag("option_provider_rest").performClick()

        // Open model dropdown and choose gemini-4-hydrogen
        composeRule.onNodeWithTag("dropdown_ai_model").performClick()
        composeRule.onNodeWithTag("option_model_gemini-4-hydrogen").performClick()

        // Add two API keys
        composeRule.onNodeWithTag("input_api_key").performScrollTo().performTextInput("AIzaSyUiTestKeyOne1111")
        composeRule.onNodeWithTag("button_add_api_key").performClick()
        composeRule.onNodeWithTag("input_api_key").performTextInput("AIzaSyUiTestKeyTwo2222")
        composeRule.onNodeWithTag("button_add_api_key").performClick()

        // Save settings
        composeRule.onNodeWithTag("button_save_ai_settings").performScrollTo().performClick()
        composeRule.waitForIdle()

        val saved = AIConfigManager(context)
        assertEquals(AIConfigManager.PROVIDER_REST, saved.provider)
        assertEquals("gemini-4-hydrogen", saved.model)
        assertTrue(saved.autoRotate)
        assertEquals(listOf("AIzaSyUiTestKeyOne1111", "AIzaSyUiTestKeyTwo2222"), saved.getApiKeys())
    }

    private fun buildMockClient(handler: (Request) -> Response): OkHttpClient {
        return OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()
    }

    private fun buildGeminiSuccessResponse(request: Request, innerJsonText: String): Response {
        val escaped = org.json.JSONObject.quote(innerJsonText)
        val payload = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": $escaped }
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
                Security.addProvider(RobolectricAndroidKeyStoreProvider())
            }
        }
    }
}

private class RobolectricAndroidKeyStoreProvider : Provider(
    "AndroidKeyStore",
    1.0,
    "In-memory AndroidKeyStore test provider for Robolectric Tink/EncryptedSharedPreferences"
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
