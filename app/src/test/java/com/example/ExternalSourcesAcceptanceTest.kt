package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.RasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.ComparativeAnalysisSession
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExportRecord
import com.example.domain.model.ExternalConnectorPolicy
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedSourcePage
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.IntegrityCheckRecord
import com.example.domain.model.IntegrityIssue
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.OutlineNode
import com.example.domain.model.OwnershipTestRecord
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchPassageEngine
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RetrievalSession
import com.example.domain.model.ReviewSession
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SimilarityCandidate
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePage
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SupervisorNote
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.domain.model.filterByEngine
import com.example.ui.screens.ExternalSourcesModule
import com.example.ui.screens.WorkspaceModule
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class ExternalSourcesAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private val testProject = ResearchProject(
        id = "proj_ext_12",
        userId = "user_ext_12",
        title = "أثر الغرر في العقود المعاصرة بين الفقه الإسلامي والقانون المدني",
        degreeLevel = DegreeLevel.DOCTORATE.name,
        discipline = DisciplineCategory.COMPARATIVE.name,
        language = ResearchLanguage.ARABIC_FRENCH.name
    )

    private class FakeExternalRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {
        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val pagesBySource = mutableMapOf<String, MutableStateFlow<List<SourcePage>>>()
        val passagesBySource = mutableMapOf<String, MutableStateFlow<List<SourcePassage>>>()

        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> =
            MutableStateFlow(project)

        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> =
            MutableStateFlow(emptyList())

        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> =
            MutableStateFlow(emptyList())

        override fun observeRevisions(userId: String, projectId: String): Flow<List<RevisionEntry>> =
            MutableStateFlow(emptyList())

        override fun observeSources(userId: String, projectId: String): Flow<List<ResearchSource>> =
            MutableStateFlow(emptyList())

        override fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> =
            sourcesFlow

        override fun observeSourcePages(
            userId: String,
            projectId: String,
            sourceId: String
        ): Flow<List<SourcePage>> =
            pagesBySource.getOrPut(sourceId) { MutableStateFlow(emptyList()) }

        override fun observeSourcePassages(
            userId: String,
            projectId: String,
            sourceId: String
        ): Flow<List<SourcePassage>> =
            passagesBySource.getOrPut(sourceId) { MutableStateFlow(emptyList()) }

        override fun observeRetrievalSessions(userId: String, projectId: String): Flow<List<RetrievalSession>> =
            MutableStateFlow(emptyList())

        override fun observeLegalAnalyses(userId: String, projectId: String): Flow<List<LegalAnalysisSession>> =
            MutableStateFlow(emptyList())

        override fun observeIslamicAnalyses(userId: String, projectId: String): Flow<List<IslamicAnalysisSession>> =
            MutableStateFlow(emptyList())

        override fun observePreviousStudies(userId: String, projectId: String): Flow<List<PreviousStudyRecord>> =
            MutableStateFlow(emptyList())

        override fun observeComparativeAnalyses(userId: String, projectId: String): Flow<List<ComparativeAnalysisSession>> =
            MutableStateFlow(emptyList())

        override fun observeSupervisorNotes(userId: String, projectId: String): Flow<List<SupervisorNote>> =
            MutableStateFlow(emptyList())

        override fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> =
            MutableStateFlow(emptyList())

        override fun observeUniversityGuides(userId: String, projectId: String): Flow<List<UniversityGuideDocument>> =
            MutableStateFlow(emptyList())

        override fun observeExtractedGuideRules(userId: String, projectId: String): Flow<List<ExtractedGuideRule>> =
            MutableStateFlow(emptyList())

        override fun observeAiLogs(userId: String, projectId: String): Flow<List<AiInterventionLog>> =
            MutableStateFlow(emptyList())

        override fun observeFootnotes(userId: String, projectId: String): Flow<List<FootnoteRecord>> =
            MutableStateFlow(emptyList())

        override fun observeReviewSuggestions(userId: String, projectId: String): Flow<List<ReviewSuggestion>> =
            MutableStateFlow(emptyList())

        override fun observeReviewSessions(userId: String, projectId: String): Flow<List<ReviewSession>> =
            MutableStateFlow(emptyList())

        override fun observeIntegrityChecks(userId: String, projectId: String): Flow<List<IntegrityCheckRecord>> =
            MutableStateFlow(emptyList())

        override fun observeIntegrityIssues(userId: String, projectId: String): Flow<List<IntegrityIssue>> =
            MutableStateFlow(emptyList())

        override fun observeSimilarityCandidates(userId: String, projectId: String): Flow<List<SimilarityCandidate>> =
            MutableStateFlow(emptyList())

        override fun observeOwnershipTests(userId: String, projectId: String): Flow<List<OwnershipTestRecord>> =
            MutableStateFlow(emptyList())

        override fun observeExports(userId: String, projectId: String): Flow<List<ExportRecord>> =
            MutableStateFlow(emptyList())

        override suspend fun saveSourceRecord(
            userId: String,
            projectId: String,
            record: SourceRecord
        ): Result<String> {
            val sid = record.resolvedSourceId().ifBlank { "ext_${sourcesFlow.value.size + 1}" }
            val stored = record.copy(id = sid, sourceId = sid, userId = userId, projectId = projectId)
            sourcesFlow.value = listOf(stored) + sourcesFlow.value.filterNot { it.resolvedSourceId() == sid }
            return Result.success(sid)
        }

        override suspend fun saveSourcePages(
            userId: String,
            projectId: String,
            sourceId: String,
            pages: List<ExtractedSourcePage>,
            extractionMethod: String
        ): Result<Int> {
            val domainPages = pages.map { p ->
                SourcePage(
                    id = p.pageNumber.toString(),
                    userId = userId,
                    projectId = projectId,
                    sourceId = sourceId,
                    pageNumber = p.pageNumber.toLong(),
                    text = p.text,
                    isOcr = p.isOcr,
                    extractionMethod = extractionMethod
                )
            }
            pagesBySource.getOrPut(sourceId) { MutableStateFlow(emptyList()) }.value = domainPages
            return Result.success(domainPages.size)
        }

        override suspend fun reindexSourcePassages(
            userId: String,
            projectId: String,
            source: SourceRecord,
            pages: List<SourcePage>,
            projectDiscipline: DisciplineCategory?,
            embeddingGenerator: (suspend (String) -> List<Double>?)?
        ): Result<Int> {
            val sid = source.resolvedSourceId()
            val extracted = ResearchPassageEngine.extractPassagesFromPages(source, pages, projectDiscipline)
            passagesBySource.getOrPut(sid) { MutableStateFlow(emptyList()) }.value = extracted
            return Result.success(extracted.size)
        }
    }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun test1_islamicSearchAppendsShamelaAndDorarDomainsWithoutAutoImport() = runTest {
        val capturedPrompts = mutableListOf<String>()
        val aiService: RasheedAiService = FirebaseRasheedAiService(
            externalSearchInvoker = { prompt ->
                capturedPrompts.add(prompt)
                """
                [
                  {
                    "title": "الموافقات - حكم بيع الغرر",
                    "directUrl": "https://shamela.ws/book/11435/240",
                    "snippet": "بيع الغرر منهي عنه شرعاً لما فيه من الجهالة المفضية للنزاع.",
                    "citation": "الشاطبي، الموافقات، المكتبة الشاملة"
                  },
                  {
                    "title": "الموسوعة الحديثية - حديث النهي عن بيع الغرر",
                    "directUrl": "https://dorar.net/hadith/sharh/12345",
                    "snippet": "نهى رسول الله صلى الله عليه وسلم عن بيع الحصاة وعن بيع الغرر.",
                    "citation": "الدرر السنية - الموسوعة الحديثية"
                  },
                  {
                    "title": "نتيجة متسللة من نطاق غير مسموح",
                    "directUrl": "https://legifrance.gouv.fr/codes/article_lc/LEGIARTI000032007125",
                    "snippet": "Should be filtered out strictly.",
                    "citation": "Legifrance"
                  }
                ]
                """.trimIndent()
            }
        )

        val repo = FakeExternalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = testProject.userId,
            projectId = testProject.id,
            savedStateHandle = SavedStateHandle()
        )

        vm.searchExternalSources(ExternalSearchTab.ISLAMIC, "حكم بيع الغرر")
        advanceUntilIdle()

        assertEquals(1, capturedPrompts.size)
        val prompt = capturedPrompts.single()
        assertTrue(
            "Islamic search prompt must append site:shamela.ws",
            prompt.contains("site:shamela.ws")
        )
        assertTrue(
            "Islamic search prompt must include site:shamela.ws OR site:dorar.net",
            prompt.contains("site:shamela.ws OR site:dorar.net")
        )

        val candidates = vm.islamicExternalCandidates.value
        assertEquals(2, candidates.size)
        assertTrue(candidates.all { it.engineAffiliation == EngineAffiliation.ENGINE_ISLAMIC })
        assertFalse(candidates.any { it.directUrl.contains("legifrance.gouv.fr") })
        assertTrue(
            "Search step must NOT auto-import candidates into library",
            repo.sourcesFlow.value.isEmpty()
        )
    }

    @Test
    fun test2_legalSearchAppendsLegifranceAndJuricafDomainsWithoutAutoImport() = runTest {
        val capturedPrompts = mutableListOf<String>()
        val aiService: RasheedAiService = FirebaseRasheedAiService(
            externalSearchInvoker = { prompt ->
                capturedPrompts.add(prompt)
                """
                [
                  {
                    "title": "Code civil - Article 1101",
                    "directUrl": "https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577",
                    "snippet": "Le contrat est un accord de volontés entre deux ou plusieurs personnes.",
                    "citation": "Code civil, art. 1101 (Légifrance)"
                  },
                  {
                    "title": "Cour de cassation - Arrêt sur le contrat",
                    "directUrl": "https://juricaf.org/arret/FRANCE-COURDECASSATION-2023-001",
                    "snippet": "Attendu que le contrat forme la loi des parties.",
                    "citation": "Juricaf - Cour de cassation"
                  },
                  {
                    "title": "نتيجة شرعية يجب حجبها عن البحث القانوني",
                    "directUrl": "https://shamela.ws/book/999/10",
                    "snippet": "Filtered out.",
                    "citation": "Shamela"
                  }
                ]
                """.trimIndent()
            }
        )

        val repo = FakeExternalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = testProject.userId,
            projectId = testProject.id,
            savedStateHandle = SavedStateHandle()
        )

        vm.searchExternalSources(ExternalSearchTab.LEGAL, "Article 1101 Code civil")
        advanceUntilIdle()

        assertEquals(1, capturedPrompts.size)
        val prompt = capturedPrompts.single()
        assertTrue(
            "Legal search prompt must append site:legifrance.gouv.fr",
            prompt.contains("site:legifrance.gouv.fr")
        )
        assertTrue(
            "Legal search prompt must include site:legifrance.gouv.fr OR site:juricaf.org",
            prompt.contains("site:legifrance.gouv.fr OR site:juricaf.org")
        )

        val candidates = vm.legalExternalCandidates.value
        assertEquals(2, candidates.size)
        assertTrue(candidates.all { it.engineAffiliation == EngineAffiliation.ENGINE_LEGAL })
        assertFalse(candidates.any { it.directUrl.contains("shamela.ws") })
        assertTrue(
            "Legal search step must NOT auto-import candidates into library",
            repo.sourcesFlow.value.isEmpty()
        )
    }

    @Test
    fun test3_importCallsExtractTextFromUrlAndSavesSourceRecordWithEngineAffiliation() = runTest {
        val extractedUrls = mutableListOf<String>()
        val aiService: RasheedAiService = FirebaseRasheedAiService(
            externalSearchInvoker = {
                """
                [
                  {
                    "title": "بداية المجتهد - باب الغرر",
                    "directUrl": "https://shamela.ws/book/21696/512",
                    "snippet": "أجمع العلماء على أن الغرر الكثير يفسد البيع.",
                    "citation": "ابن رشد، بداية المجتهد"
                  }
                ]
                """.trimIndent()
            },
            urlContextInvoker = { url ->
                extractedUrls.add(url)
                """
                {
                  "readable": true,
                  "title": "بداية المجتهد ونهاية المقتصد — كتاب البيوع",
                  "author": "أبو الوليد ابن رشد الحفيد",
                  "citation": "المكتبة الشاملة — ص 512",
                  "extractedText": "واتفقوا على أن الغرر الكثير في المبيعات لا يجوز؛ لنهي النبي صلى الله عليه وسلم عن بيع الغرر، والغرر اليسير معفو عنه للضرورة."
                }
                """.trimIndent()
            }
        )

        val repo = FakeExternalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = testProject.userId,
            projectId = testProject.id,
            savedStateHandle = SavedStateHandle()
        )

        vm.searchExternalSources(ExternalSearchTab.ISLAMIC, "حكم بيع الغرر")
        advanceUntilIdle()
        val candidate = vm.islamicExternalCandidates.value.single()

        vm.importExternalCandidate(candidate, ExternalSearchTab.ISLAMIC)
        advanceUntilIdle()

        assertEquals(listOf("https://shamela.ws/book/21696/512"), extractedUrls)
        assertEquals(1, repo.sourcesFlow.value.size)

        val saved = repo.sourcesFlow.value.single()
        assertEquals(DiscoveryMethod.EXTERNAL_URL, saved.discoveryMethodEnum())
        assertEquals("https://shamela.ws/book/21696/512", saved.sourceUrl)
        assertEquals(ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD, saved.extractionMethod)
        assertEquals(EngineAffiliation.ENGINE_ISLAMIC, saved.engineAffiliationEnum())
        assertTrue(saved.manualExcerpt.orEmpty().contains("الغرر الكثير"))

        val savedPages = repo.pagesBySource[saved.resolvedSourceId()]?.value.orEmpty()
        assertEquals(1, savedPages.size)
        assertEquals(ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD, savedPages.first().extractionMethod)
        assertTrue(repo.passagesBySource[saved.resolvedSourceId()]?.value.orEmpty().isNotEmpty())
    }

    @Test
    fun test4_observeSourcesForIslamicEngineFiltersStrictlyByEngineIslamic() = runTest {
        val repo = FakeExternalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )

        val islamicSource = SourceRecord(
            id = "src_islamic_ext",
            sourceId = "src_islamic_ext",
            userId = testProject.userId,
            projectId = testProject.id,
            discoveryMethod = DiscoveryMethod.EXTERNAL_URL.name,
            title = "بداية المجتهد - المكتبة الشاملة",
            author = "ابن رشد",
            sourceType = SourceCategory.FIQH_USUL.name,
            sourceUrl = "https://shamela.ws/book/21696/512",
            extractionMethod = ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD,
            engineAffiliation = EngineAffiliation.ENGINE_ISLAMIC.name
        )
        val legalSource = SourceRecord(
            id = "src_legal_ext",
            sourceId = "src_legal_ext",
            userId = testProject.userId,
            projectId = testProject.id,
            discoveryMethod = DiscoveryMethod.EXTERNAL_URL.name,
            title = "Code civil - Article 1101",
            author = "Légifrance",
            sourceType = SourceCategory.LEGISLATION.name,
            sourceUrl = "https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577",
            extractionMethod = ExternalConnectorPolicy.GEMINI_URL_CONTEXT_METHOD,
            engineAffiliation = EngineAffiliation.ENGINE_LEGAL.name
        )
        val neutralSource = SourceRecord(
            id = "src_neutral_local",
            sourceId = "src_neutral_local",
            userId = testProject.userId,
            projectId = testProject.id,
            discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
            title = "مرجع منهجي عام",
            author = "باحث",
            sourceType = SourceCategory.OTHER.name,
            engineAffiliation = EngineAffiliation.ENGINE_NEUTRAL.name
        )

        repo.sourcesFlow.value = listOf(islamicSource, legalSource, neutralSource)

        val observedIslamic = repo.observeSources(
            testProject.userId,
            testProject.id,
            EngineAffiliation.ENGINE_ISLAMIC
        ).first()
        assertEquals(listOf("src_islamic_ext"), observedIslamic.map { it.resolvedSourceId() })
        assertTrue(observedIslamic.all { it.engineAffiliationEnum() == EngineAffiliation.ENGINE_ISLAMIC })

        val observedLegal = repo.observeSources(
            testProject.userId,
            testProject.id,
            EngineAffiliation.ENGINE_LEGAL
        ).first()
        assertEquals(listOf("src_legal_ext"), observedLegal.map { it.resolvedSourceId() })
        assertTrue(observedLegal.all { it.engineAffiliationEnum() == EngineAffiliation.ENGINE_LEGAL })

        // Cross-engine classification & filtering guards
        assertTrue(islamicSource.supportsIslamicClassification())
        assertFalse(islamicSource.supportsLegalClassification())
        assertTrue(legalSource.supportsLegalClassification())
        assertFalse(legalSource.supportsIslamicClassification())
        assertEquals(1, listOf(islamicSource, legalSource, neutralSource).filterByEngine(EngineAffiliation.ENGINE_ISLAMIC).size)
    }

    @Test
    fun test5_failedUrlReadReturnsExactArabicErrorMessageAndDoesNotSaveSource() = runTest {
        val aiService: RasheedAiService = FirebaseRasheedAiService(
            externalSearchInvoker = {
                """
                [
                  {
                    "title": "Code civil - Article 1101",
                    "directUrl": "https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577",
                    "snippet": "Le contrat est un accord de volontés.",
                    "citation": "Légifrance"
                  }
                ]
                """.trimIndent()
            },
            urlContextInvoker = {
                """{"readable": false, "extractedText": ""}"""
            }
        )

        val directRes = aiService.extractTextFromUrl(
            directUrl = "https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577",
            engine = EngineAffiliation.ENGINE_LEGAL
        )
        assertTrue(directRes.isFailure)
        assertEquals(
            "تعذر قراءة الصفحة. يرجى فتح الرابط يدوياً ونسخ النص.",
            directRes.exceptionOrNull()?.message
        )

        val repo = FakeExternalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = testProject.userId,
            projectId = testProject.id,
            savedStateHandle = SavedStateHandle()
        )

        vm.searchExternalSources(ExternalSearchTab.LEGAL, "Article 1101 Code civil")
        advanceUntilIdle()
        val candidate = vm.legalExternalCandidates.value.single()

        vm.importExternalCandidate(candidate, ExternalSearchTab.LEGAL)
        advanceUntilIdle()

        assertEquals(
            "تعذر قراءة الصفحة. يرجى فتح الرابط يدوياً ونسخ النص.",
            vm.externalImportError.value
        )
        assertTrue(
            "Failed URL extraction must not create a SourceRecord",
            repo.sourcesFlow.value.isEmpty()
        )
    }

    @Test
    fun test6_externalSourcesUiDisplaysTwoTabsSearchButtonAndManualImportFlow() = runTest {
        assertEquals("المصادر الخارجية", WorkspaceModule.EXTERNAL_SOURCES.labelAr)

        val aiService = FirebaseRasheedAiService(
            externalSearchInvoker = { prompt ->
                if (prompt.contains("site:shamela.ws")) {
                    """
                    [
                      {
                        "title": "المغني لابن قدامة - فصل في الغرر",
                        "directUrl": "https://shamela.ws/book/8463/1500",
                        "snippet": "النهي عن بيع الغرر أصل في المعاملات.",
                        "citation": "ابن قدامة، المغني"
                      }
                    ]
                    """.trimIndent()
                } else {
                    """
                    [
                      {
                        "title": "Code civil - Article 1101",
                        "directUrl": "https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577",
                        "snippet": "Accord de volontés.",
                        "citation": "Légifrance"
                      }
                    ]
                    """.trimIndent()
                }
            },
            urlContextInvoker = { url ->
                if (url.contains("shamela.ws")) {
                    """{"readable": true, "title": "المغني لابن قدامة", "extractedText": "النص الشرعي المستخرج حول بيع الغرر."}"""
                } else {
                    """{"readable": false, "extractedText": ""}"""
                }
            }
        )

        val repo = FakeExternalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = testProject.userId,
            projectId = testProject.id,
            savedStateHandle = SavedStateHandle()
        )

        composeRule.setContent {
            val selectedTab by vm.selectedExternalTab.collectAsState()
            val islamicQuery by vm.islamicExternalQuery.collectAsState()
            val legalQuery by vm.legalExternalQuery.collectAsState()
            val islamicCandidates by vm.islamicExternalCandidates.collectAsState()
            val legalCandidates by vm.legalExternalCandidates.collectAsState()
            val allSources by repo.sourcesFlow.collectAsState()
            val importedUrls by vm.importedCandidateUrls.collectAsState()
            val searchingTab by vm.isSearchingExternalTab.collectAsState()
            val importingCandidateId by vm.importingExternalCandidateId.collectAsState()
            val searchError by vm.externalSearchError.collectAsState()
            val importError by vm.externalImportError.collectAsState()

            RasheedTheme {
                ExternalSourcesModule(
                    project = testProject,
                    selectedTab = selectedTab,
                    islamicQuery = islamicQuery,
                    legalQuery = legalQuery,
                    islamicCandidates = islamicCandidates,
                    legalCandidates = legalCandidates,
                    islamicExternalSources = allSources.filterByEngine(EngineAffiliation.ENGINE_ISLAMIC),
                    legalExternalSources = allSources.filterByEngine(EngineAffiliation.ENGINE_LEGAL),
                    importedUrls = importedUrls,
                    searchingTab = searchingTab,
                    importingCandidateId = importingCandidateId,
                    searchError = searchError,
                    importError = importError,
                    onSelectTab = vm::selectExternalTab,
                    onQueryChange = vm::updateExternalSearchQuery,
                    onSearch = { vm.searchExternalSources(it) },
                    onImportCandidate = vm::importExternalCandidate,
                    onDismissError = vm::clearExternalErrors,
                    onOpenEngineModule = {}
                )
            }
        }

        // Verify both required tabs are visible
        composeRule.onNodeWithTag("external_tab_islamic").assertIsDisplayed()
        composeRule.onNodeWithTag("external_tab_legal").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("البحث الشرعي الخارجي").fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithText("البحث القانوني الخارجي").fetchSemanticsNodes().isNotEmpty()
        )

        // Search Islamic tab via UI
        composeRule.onNodeWithTag("external_query_input").performTextReplacement("حكم بيع الغرر")
        composeRule.onNodeWithTag("external_search_button").performClick()
        advanceUntilIdle()
        composeRule.waitForIdle()

        // Candidate is displayed for review (not auto-imported)
        assertTrue(repo.sourcesFlow.value.isEmpty())
        composeRule.onNodeWithText("المغني لابن قدامة - فصل في الغرر").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("جلب وإضافة للمكتبة").performScrollTo().performClick()
        advanceUntilIdle()
        composeRule.waitForIdle()

        assertEquals(1, repo.sourcesFlow.value.size)
        assertEquals(EngineAffiliation.ENGINE_ISLAMIC, repo.sourcesFlow.value.single().engineAffiliationEnum())

        // Switch to Legal tab and verify exact Arabic error on unreadable URL
        composeRule.onNodeWithTag("external_tab_legal").performClick()
        composeRule.onNodeWithTag("external_query_input").performTextReplacement("Article 1101 Code civil")
        composeRule.onNodeWithTag("external_search_button").performClick()
        advanceUntilIdle()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Code civil - Article 1101").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("جلب وإضافة للمكتبة").performScrollTo().performClick()
        advanceUntilIdle()
        composeRule.waitForIdle()

        assertTrue(
            composeRule.onAllNodesWithText("تعذر قراءة الصفحة. يرجى فتح الرابط يدوياً ونسخ النص.")
                .fetchSemanticsNodes().isNotEmpty()
        )
    }
}
