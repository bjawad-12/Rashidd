package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AIConfigManager
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.RasheedAiException
import com.example.data.ai.RestRasheedAiService
import com.example.data.repository.InMemoryResearchRepository
import com.example.domain.model.ArabicTextNormalizer
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.FootnoteAnchorEngine
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.SearchBackend
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceVerificationStatus
import com.example.ui.screens.WorkspaceModule
import com.example.ui.screens.WorkspaceShell
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Prompt14cAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context

    private val sampleProject = ResearchProject(
        id = "proj_14c",
        userId = "user_14c",
        title = "أثر القوة الملزمة للعقد في القانون التونسي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.LAW.name,
        researchTopic = "القوة الملزمة للعقد",
        initialProblematic = "ما حدود القوة الملزمة للعقد أمام الظروف الطارئة؟",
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

    private fun configuredRestManager(): AIConfigManager {
        return AIConfigManager(context).apply {
            provider = AIConfigManager.PROVIDER_REST
            model = "gemini-3.8-flash-lite"
            autoRotate = false
            setApiKeys(listOf("AIzaSyTestKeyPrompt14c"))
            currentKeyIndex = 0
        }
    }

    @Test
    fun `rest generateExploratoryAcademicDraft enables google_search grounding tool and includes inline citations and URLs`() = runBlocking {
        var capturedRequest: JSONObject? = null
        val mockClient = buildMockClient { request ->
            capturedRequest = readRequestJson(request)
            val body = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "يقوم مبدأ القوة الملزمة للعقد على الفصل 242 من مجلة الالتزامات والعقود التونسية (الموسوعة القانونية، https://legislation.tn/ar/coc-242)."
                          }
                        ]
                      },
                      "groundingMetadata": {
                        "groundingChunks": [
                          {
                            "web": {
                              "uri": "https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577",
                              "title": "Code civil - Article 1103"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            buildJsonResponse(request, 200, body)
        }

        val service = RestRasheedAiService(configuredRestManager(), mockClient)
        val result = service.generateExploratoryAcademicDraft(
            project = sampleProject,
            sectionTitle = "المبحث الأول: الأساس التشريعي",
            promptOrKeywords = "الفصل 242 مجلة الالتزامات والعقود"
        )

        assertTrue(result.isSuccess)
        val draft = result.getOrThrow()
        assertTrue(draft.draftText.contains("https://legislation.tn/ar/coc-242"))
        assertTrue(draft.draftText.contains("https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577"))
        assertEquals(2, draft.citations.size)

        val toolsArr = capturedRequest!!.getJSONArray("tools")
        assertTrue(toolsArr.getJSONObject(0).has("google_search"))
        assertFalse(capturedRequest.getJSONObject("generationConfig").has("responseMimeType"))
    }

    @Test
    fun `firebase generateExploratoryAcademicDraft requires grounding citations and retries transient 503 errors`() = runBlocking {
        val delays = mutableListOf<Long>()
        var attempts = 0
        val service = FirebaseRasheedAiService(
            exploratoryDraftInvoker = { prompt ->
                attempts++
                assertTrue(prompt.contains("Google Search Grounding"))
                if (attempts == 1) {
                    throw RuntimeException("HTTP 503 Service Unavailable")
                }
                "تُعدّ القاعدة العقدية أساس الاستقرار المعاملاتي (المجلة القانونية، https://shamela.ws/book/8463/10)."
            },
            delayFn = { ms -> delays.add(ms) }
        )

        val res = service.generateExploratoryAcademicDraft(
            project = sampleProject,
            sectionTitle = "المقدمة",
            promptOrKeywords = "استقرار المعاملات"
        )

        assertTrue(res.isSuccess)
        assertEquals(2, attempts)
        assertEquals(listOf(3_000L), delays)
        val draft = res.getOrThrow()
        assertTrue(draft.draftText.contains("https://shamela.ws/book/8463/10"))
        assertEquals(1, draft.citations.size)
    }

    @Test
    fun `exploratory draft UI shows dialog, red warning banner, citations, and inserts into editor without auto-saving`() = runBlocking {
        val repo = InMemoryResearchRepository()
        val pid = repo.createProject("user_14c", sampleProject).getOrThrow()
        val secId = repo.createSection("user_14c", pid, "المبحث الأول", "نص أولي للباحث.").getOrThrow()

        val aiService = FirebaseRasheedAiService(
            exploratoryDraftInvoker = { _ ->
                "مسودة بحثية موثقة بالرابط المرجعي (مجلة الحقوق، https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577)."
            }
        )

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = "user_14c",
            projectId = pid,
            savedStateHandle = SavedStateHandle()
        )
        vm.selectSection(secId)

        composeRule.setContent {
            RasheedTheme {
                WorkspaceShell(
                    viewModel = vm,
                    initialModule = WorkspaceModule.EDITOR,
                    onOpenAiSettings = {},
                    onExitWorkspace = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("generate_exploratory_draft_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("exploratory_draft_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("exploratory_draft_prompt_input")
            .performTextInput("القوة الملزمة للعقد")
        composeRule.onNodeWithTag("confirm_exploratory_draft_button").performClick()

        withTimeout(5_000L) {
            vm.exploratoryDraftState.first { it is com.example.ui.state.AiActionState.Success }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("exploratory_draft_warning_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("هذه مسودة استكشافية من الذكاء الاصطناعي. يجب عليك مراجعتها وتوثيقها يدوياً.")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("exploratory_draft_generated_text")
            .assertTextContains("https://www.legifrance.gouv.fr", substring = true)

        composeRule.onNodeWithTag("insert_exploratory_draft_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        val unsaved = vm.unsavedSectionDrafts.value[secId].orEmpty()
        assertTrue(unsaved.contains("نص أولي للباحث."))
        assertTrue(unsaved.contains("https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577"))

        // Strict rule: Do NOT auto-save the manuscript without user confirmation
        val savedSection = repo.observeSections("user_14c", pid).first().first { it.id == secId }
        assertEquals("نص أولي للباحث.", savedSection.content)
        val revisions = repo.observeRevisions("user_14c", pid).first()
        assertTrue("Exploratory draft insert must not create auto-saved revision", revisions.isEmpty())
    }

    @Test
    fun `insert into manuscript from ResearchRetrievalModule navigates to editor, inserts quote + footnote at cursor, and does not auto-save`() = runBlocking {
        val repo = InMemoryResearchRepository()
        val pid = repo.createProject("user_14c", sampleProject).getOrThrow()
        val initialText = "بداية الفقرة. نهاية الفقرة."
        val cursorAfterIntro = "بداية الفقرة.".length
        val secId = repo.createSection("user_14c", pid, "المطلب الأول", initialText).getOrThrow()

        val sourceId = "src_ret_1"
        repo.saveSourceRecord(
            userId = "user_14c",
            projectId = pid,
            record = SourceRecord(
                id = sourceId,
                sourceId = sourceId,
                userId = "user_14c",
                projectId = pid,
                discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
                title = "شرح مجلة الالتزامات والعقود",
                author = "أستاذ القانون المدني",
                publicationYear = "2022",
                verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
            )
        )

        val passage = SourcePassage(
            id = "p_ret_1",
            passageId = "p_ret_1",
            projectId = pid,
            sourceId = sourceId,
            documentTitle = "شرح مجلة الالتزامات والعقود",
            author = "أستاذ القانون المدني",
            pageNumber = 42L,
            sectionHeading = "أركان العقد",
            text = "العقد شريعة المتعاقدين ولا ينقض إلا بالتراضي.",
            keywords = ArabicTextNormalizer.tokenize("العقد شريعة المتعاقدين ولا ينقض الا بالتراضي"),
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
        )

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = FirebaseRasheedAiService(),
            currentUserId = "user_14c",
            projectId = pid,
            savedStateHandle = SavedStateHandle()
        )
        vm.selectSection(secId)
        vm.updateSectionCursorOffset(secId, cursorAfterIntro)

        vm.searchPassages(
            query = "العقد شريعة",
            backend = SearchBackend.KEYWORD,
            overridePassages = listOf(passage)
        )
        withTimeout(5_000L) {
            vm.searchHits.first { it.isNotEmpty() }
        }

        composeRule.setContent {
            RasheedTheme {
                WorkspaceShell(
                    viewModel = vm,
                    initialModule = WorkspaceModule.RETRIEVAL,
                    onOpenAiSettings = {},
                    onExitWorkspace = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("research_retrieval_screen")
            .performScrollToNode(hasTestTag("insert_passage_to_manuscript_p_ret_1"))
        composeRule.onNodeWithTag("insert_passage_to_manuscript_p_ret_1")
            .assertIsDisplayed()
            .performClick()

        val savedFootnotes = withTimeout(5_000L) {
            repo.observeFootnotes("user_14c", pid).first { it.isNotEmpty() }
        }
        composeRule.waitForIdle()

        // Navigated to ManuscriptEditorModule & Snackbar shown
        composeRule.onNodeWithText("تم الإدراج في المتن بنجاح").assertIsDisplayed()
        composeRule.onNodeWithTag("manuscript_editor_screen")
            .performScrollToNode(hasTestTag("manuscript_editor_input"))
        composeRule.onNodeWithTag("manuscript_editor_input").assertIsDisplayed()

        val createdFootnote = savedFootnotes.single()
        assertEquals(sourceId, createdFootnote.sourceId)
        assertEquals(42L, createdFootnote.citedPage)
        assertEquals(secId, createdFootnote.sectionId)
        assertFalse(createdFootnote.isManualUnverified)

        val marker = FootnoteAnchorEngine.buildMarker(createdFootnote.resolvedFootnoteId())
        val updatedDraft = vm.unsavedSectionDrafts.value[secId].orEmpty()
        assertTrue(updatedDraft.startsWith("بداية الفقرة. العقد شريعة المتعاقدين ولا ينقض إلا بالتراضي.$marker"))
        assertTrue(updatedDraft.endsWith("نهاية الفقرة."))

        // Strict rule: Do NOT auto-save manuscript without user confirmation
        val savedSection = repo.observeSections("user_14c", pid).first().first { it.id == secId }
        assertEquals(initialText, savedSection.content)
        val revisions = repo.observeRevisions("user_14c", pid).first()
        assertTrue("Inserting quote must not auto-save manuscript", revisions.isEmpty())
    }

    @Test
    fun `insert into manuscript from ExternalSourcesModule navigates to editor, creates linked footnote at cursor, and does not auto-save`() = runBlocking {
        val repo = InMemoryResearchRepository()
        val pid = repo.createProject("user_14c", sampleProject).getOrThrow()
        val initialText = "الفقرة الأولى. الفقرة الثانية."
        val cursorOffset = "الفقرة الأولى.".length
        val secId = repo.createSection("user_14c", pid, "المبحث الثاني", initialText).getOrThrow()

        val importedUrl = "https://shamela.ws/book/8463/1500"
        val importedSourceId = "ext_shamela_1"
        repo.saveSourceRecord(
            userId = "user_14c",
            projectId = pid,
            record = SourceRecord(
                id = importedSourceId,
                sourceId = importedSourceId,
                userId = "user_14c",
                projectId = pid,
                discoveryMethod = DiscoveryMethod.EXTERNAL_URL.name,
                title = "المغني لابن قدامة",
                author = "ابن قدامة",
                sourceType = SourceCategory.FIQH_USUL.name,
                sourceUrl = importedUrl,
                manualExcerptPage = 15L,
                engineAffiliation = EngineAffiliation.ENGINE_ISLAMIC.name,
                verificationStatus = SourceVerificationStatus.PARTIALLY_VERIFIED.wireValue
            )
        )

        val aiService = FirebaseRasheedAiService(
            externalSearchInvoker = { _ ->
                """
                [
                  {
                    "title": "المغني لابن قدامة - فصل في الغرر",
                    "directUrl": "$importedUrl",
                    "snippet": "النهي عن بيع الغرر أصل في المعاملات.",
                    "citation": "ابن قدامة، المغني"
                  }
                ]
                """.trimIndent()
            }
        )

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = "user_14c",
            projectId = pid,
            savedStateHandle = SavedStateHandle()
        )
        vm.selectSection(secId)
        vm.updateSectionCursorOffset(secId, cursorOffset)
        vm.searchExternalSources(ExternalSearchTab.ISLAMIC, "بيع الغرر")
        val candidate = withTimeout(5_000L) {
            vm.islamicExternalCandidates.first { it.isNotEmpty() }.single()
        }

        composeRule.setContent {
            RasheedTheme {
                WorkspaceShell(
                    viewModel = vm,
                    initialModule = WorkspaceModule.EXTERNAL_SOURCES,
                    onOpenAiSettings = {},
                    onExitWorkspace = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("external_sources_list")
            .performScrollToNode(hasTestTag("insert_external_candidate_to_manuscript_${candidate.candidateId}"))
        composeRule.onNodeWithTag("insert_external_candidate_to_manuscript_${candidate.candidateId}")
            .assertIsDisplayed()
            .performClick()

        val savedFootnotes = withTimeout(5_000L) {
            repo.observeFootnotes("user_14c", pid).first { it.isNotEmpty() }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("تم الإدراج في المتن بنجاح").assertIsDisplayed()
        composeRule.onNodeWithTag("manuscript_editor_screen")
            .performScrollToNode(hasTestTag("manuscript_editor_input"))
        composeRule.onNodeWithTag("manuscript_editor_input").assertIsDisplayed()

        val fn = savedFootnotes.single()
        assertEquals(importedSourceId, fn.sourceId)
        assertEquals(15L, fn.citedPage)

        val marker = FootnoteAnchorEngine.buildMarker(fn.resolvedFootnoteId())
        val updatedDraft = vm.unsavedSectionDrafts.value[secId].orEmpty()
        assertTrue(updatedDraft.startsWith("الفقرة الأولى. النهي عن بيع الغرر أصل في المعاملات.$marker"))
        assertTrue(updatedDraft.endsWith("الفقرة الثانية."))

        val savedSection = repo.observeSections("user_14c", pid).first().first { it.id == secId }
        assertEquals(initialText, savedSection.content)
        assertTrue(repo.observeRevisions("user_14c", pid).first().isEmpty())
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
                Security.addProvider(Prompt14cRobolectricKeyStoreProvider())
            }
        }
    }
}

private class Prompt14cRobolectricKeyStoreProvider : Provider(
    "AndroidKeyStore",
    1.0,
    "In-memory AndroidKeyStore test provider for Prompt 14c Robolectric tests"
) {
    init {
        put("KeyStore.AndroidKeyStore", Prompt14cInMemoryKeyStoreSpi::class.java.name)
        put("KeyGenerator.AES", Prompt14cInMemoryAesKeyGeneratorSpi::class.java.name)
    }
}

class Prompt14cInMemoryKeyStoreSpi : KeyStoreSpi() {
    companion object {
        private val entries = ConcurrentHashMap<String, Key>()
    }

    override fun engineGetKey(alias: String?, password: CharArray?): Key? = alias?.let { entries[it] }
    override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null
    override fun engineGetCertificate(alias: String?): Certificate? = null
    override fun engineGetCreationDate(alias: String?): Date? = Date()
    override fun engineSetKeyEntry(alias: String?, key: Key?, password: CharArray?, chain: Array<out Certificate>?) {
        if (alias != null && key != null) entries[alias] = key
    }
    override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<out Certificate>?) {}
    override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) {}
    override fun engineDeleteEntry(alias: String?) { if (alias != null) entries.remove(alias) }
    override fun engineAliases(): Enumeration<String> = Collections.enumeration(entries.keys.toList())
    override fun engineContainsAlias(alias: String?): Boolean = alias != null && entries.containsKey(alias)
    override fun engineSize(): Int = entries.size
    override fun engineIsKeyEntry(alias: String?): Boolean = alias != null && entries.containsKey(alias)
    override fun engineIsCertificateEntry(alias: String?): Boolean = false
    override fun engineGetCertificateAlias(cert: Certificate?): String? = null
    override fun engineStore(stream: OutputStream?, password: CharArray?) {}
    override fun engineLoad(stream: InputStream?, password: CharArray?) {}
}

class Prompt14cInMemoryAesKeyGeneratorSpi : KeyGeneratorSpi() {
    private var alias = "Prompt14cKey"
    private var keySizeBits = 256

    override fun engineInit(random: SecureRandom?) {}
    override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) {
        params?.let {
            runCatching { it.javaClass.getMethod("getKeystoreAlias").invoke(it) as? String }
                .getOrNull()?.let { alias = it }
            runCatching { it.javaClass.getMethod("getKeySize").invoke(it) as? Int }
                .getOrNull()?.takeIf { size -> size > 0 }?.let { keySizeBits = it }
        }
    }
    override fun engineInit(keysize: Int, random: SecureRandom?) { keySizeBits = keysize }
    override fun engineGenerateKey(): SecretKey {
        val rawGen = KeyGenerator.getInstance("AES")
        rawGen.init(keySizeBits)
        val generated = rawGen.generateKey()
        val store = java.security.KeyStore.getInstance("AndroidKeyStore")
        store.load(null)
        store.setKeyEntry(alias, generated, null, null)
        return generated
    }
}
