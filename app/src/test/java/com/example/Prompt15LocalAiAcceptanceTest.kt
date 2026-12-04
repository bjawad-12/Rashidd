package com.example

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AIConfigManager
import com.example.data.ai.AIEngineFactory
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.AiProvider
import com.example.data.ai.LocalRasheedAiService
import com.example.data.ai.RasheedAiException
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.ui.screens.AISettingsModule
import com.example.ui.theme.RasheedTheme
import io.github.fadizg.kmpai.catalog.Qwen
import io.github.fadizg.kmpai.llm.Backend
import io.github.fadizg.kmpai.llm.LlmEngine
import io.github.fadizg.kmpai.llm.ModelInfo
import io.github.fadizg.kmpai.llm.SamplingParams
import io.github.fadizg.kmpai.llm.Token
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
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
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.KeyGenerator
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class Prompt15LocalAiAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    private val sampleProject = ResearchProject(
        id = "proj_local_15",
        userId = "user_local_15",
        title = "منهجية البحث الفقهي المعاصر",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.ISLAMIC_STUDIES.name,
        researchTopic = "مقاصد الشريعة",
        initialProblematic = "كيف تُفعّل المقاصد في النوازل المعاصرة؟",
        primaryMethodology = "المنهج الاستقرائي",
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
        val modelFile = File(context.filesDir, "models/model.gguf")
        if (modelFile.exists()) {
            modelFile.delete()
        }
        LocalRasheedAiService.closeCachedEngine()
    }

    @After
    fun tearDown() {
        val modelFile = File(context.filesDir, "models/model.gguf")
        if (modelFile.exists()) {
            modelFile.delete()
        }
        LocalRasheedAiService.closeCachedEngine()
    }

    @Test
    fun `AIConfigManager supports LOCAL provider and hardcoded bundled asset path`() {
        val configManager = AIConfigManager(context)
        configManager.provider = AIConfigManager.PROVIDER_LOCAL

        val reloaded = AIConfigManager(context)
        assertEquals(AIConfigManager.PROVIDER_LOCAL, reloaded.provider)
        assertEquals(AiProvider.LOCAL, reloaded.providerEnum)
        assertEquals("models/model.gguf", reloaded.bundledLocalModelAssetPath)
        assertEquals("models/model.gguf", AIConfigManager.LOCAL_MODEL_ASSET_PATH)
    }

    @Test
    fun `AIEngineFactory injects LocalRasheedAiService when provider is LOCAL`() {
        val configManager = AIConfigManager(context).apply {
            provider = AIConfigManager.PROVIDER_LOCAL
        }
        val wrappedContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = context
        }

        val service = AIEngineFactory.createService(wrappedContext, configManager)
        assertTrue(service is LocalRasheedAiService)
    }

    @Test
    fun `LocalRasheedAiService handles missing bundled model gracefully without crashing`() = runBlocking {
        val service = LocalRasheedAiService(context)

        val problematicResult = service.reviewProblematic(sampleProject)
        assertTrue(problematicResult.isFailure)
        val problematicEx = problematicResult.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.OTHER, problematicEx.category)
        assertEquals(LocalRasheedAiService.MISSING_MODEL_MESSAGE, problematicEx.userMessage)

        val paragraphResult = service.reviewParagraph(
            project = sampleProject,
            sectionTitle = "المبحث الأول",
            originalParagraph = "فقرة بحثية للمراجعة.",
            mode = AiAssistanceMode.EDITORIAL_ASSIST
        )
        assertTrue(paragraphResult.isFailure)
        val paragraphEx = paragraphResult.exceptionOrNull() as RasheedAiException
        assertEquals(AiErrorCategory.OTHER, paragraphEx.category)
        assertEquals(LocalRasheedAiService.MISSING_MODEL_MESSAGE, paragraphEx.userMessage)
    }

    @Test
    fun `LocalRasheedAiService reuses copied filesDir model, formats Qwen ChatML prompt, and parses inference output`() =
        runBlocking {
            val copiedModelFile = File(context.filesDir, "models/model.gguf").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0x47, 0x47, 0x55, 0x46)) // "GGUF" header bytes
            }

            var capturedModelPath: String? = null
            val capturedPrompts = mutableListOf<String>()
            var capturedParams: SamplingParams? = null

            val fakeEngine = object : LlmEngine {
                override val info: ModelInfo = ModelInfo(
                    name = "Qwen2.5-3B-Instruct",
                    contextSize = 2048,
                    backend = Backend.CPU
                )

                override fun generate(prompt: String, params: SamplingParams): Flow<Token> =
                    flowOf(Token(""))

                override suspend fun complete(prompt: String, params: SamplingParams): String {
                    capturedPrompts.add(prompt)
                    capturedParams = params
                    return if (prompt.contains("راجع الفقرة")) {
                        """
                        ```json
                        {
                          "suggestedText": "صياغة محلية منقحة للمبحث.",
                          "rationale": "تعزيز التماسك اللغوي.",
                          "verificationNotice": "قرار الباحث أولاً."
                        }
                        ```
                        """.trimIndent()
                    } else {
                        """
                        {
                          "alignmentAssessment": "اتساق محلي ممتاز",
                          "methodologyFit": "المنهج الاستقرائي مناسب",
                          "keyRisksOrGaps": ["تحديد النطاق المذهبي"],
                          "suggestedRefinements": "تفريع الإشكالية",
                          "verificationNotice": "يتحمل الباحث المسؤولية"
                        }
                        """.trimIndent()
                    }
                }

                override fun tokenize(text: String): IntArray = intArrayOf(1, 2, 3)

                override fun embed(text: String): FloatArray = floatArrayOf(0.25f, -0.5f, 0.75f)

                override fun close() = Unit
            }

            val service = LocalRasheedAiService(
                context = context,
                engineLoader = { file ->
                    capturedModelPath = file.absolutePath
                    fakeEngine
                }
            )

            val resolvedFile = service.ensureModelFileCopied()
            assertEquals(copiedModelFile.absolutePath, resolvedFile.absolutePath)

            val problematic = service.reviewProblematic(sampleProject)
            assertTrue("Expected success with injected fake LlmEngine", problematic.isSuccess)
            assertEquals(copiedModelFile.absolutePath, capturedModelPath)
            assertEquals("اتساق محلي ممتاز", problematic.getOrThrow().alignmentAssessment)

            val paragraph = service.reviewParagraph(
                project = sampleProject,
                sectionTitle = "المبحث الأول",
                originalParagraph = "فقرة أولية",
                mode = AiAssistanceMode.EDITORIAL_ASSIST
            )
            assertTrue(paragraph.isSuccess)
            assertEquals("صياغة محلية منقحة للمبحث.", paragraph.getOrThrow().suggestedText)

            assertEquals(2, capturedPrompts.size)
            assertTrue(capturedPrompts.first().contains("<|im_start|>system"))
            assertTrue(capturedPrompts.first().contains("<|im_start|>user"))
            assertTrue(capturedPrompts.first().contains("<|im_start|>assistant"))
            assertEquals(Qwen.template.stopSequences(), capturedParams?.stop)

            val emb = service.generateTextEmbedding("نص للبحث الدلالي")
            assertTrue(emb.isSuccess)
            assertEquals(listOf(0.25, -0.5, 0.75), emb.getOrThrow())
        }

    @Test
    fun `AISettingsModule shows Local Model option, asset info, warning, and hides REST key inputs`() {
        composeRule.setContent {
            RasheedTheme {
                AISettingsModule(onBack = {})
            }
        }

        composeRule.onNodeWithTag("dropdown_ai_provider").performClick()
        composeRule.onNodeWithTag("option_provider_local").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("local_model_info_card").assertIsDisplayed()
        composeRule.onNodeWithText("سيتم استخدام النموذج المحلي المضمن في مجلد الأصول (assets/models/model.gguf).")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("local_model_warning_box").assertIsDisplayed()
        composeRule.onNodeWithText("تنبيه: تشغيل النماذج المحلية يتطلب ذاكرة عالية وقد يكون أبطأ.")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("input_api_key").assertDoesNotExist()
        composeRule.onNodeWithTag("dropdown_ai_model").assertDoesNotExist()

        composeRule.onNodeWithTag("button_save_ai_settings").performScrollTo().performClick()
        composeRule.waitForIdle()

        val saved = AIConfigManager(context)
        assertEquals(AIConfigManager.PROVIDER_LOCAL, saved.provider)
        assertEquals(AiProvider.LOCAL, saved.providerEnum)
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun registerTestAndroidKeyStore() {
            if (Security.getProvider("AndroidKeyStore") == null) {
                Security.addProvider(Prompt15AndroidKeyStoreProvider())
            }
        }
    }
}

private class Prompt15AndroidKeyStoreProvider : Provider(
    "AndroidKeyStore",
    1.0,
    "In-memory AndroidKeyStore test provider for Robolectric EncryptedSharedPreferences"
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
