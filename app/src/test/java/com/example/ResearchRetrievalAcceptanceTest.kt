package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.RagAnalysisResult
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.ArabicTextNormalizer
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.OutlineNode
import com.example.domain.model.PassageHistoryEntry
import com.example.domain.model.PassageSearchHit
import com.example.domain.model.ResearchDomain
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchPassageEngine
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RetrievalClaim
import com.example.domain.model.RetrievalFilter
import com.example.domain.model.RetrievalQuotation
import com.example.domain.model.RetrievalSession
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SearchBackend
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePage
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.SupervisorNote
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.ResearchRetrievalModule
import com.example.ui.state.AiActionState
import com.example.ui.state.UiState
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class ResearchRetrievalAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context

    private val testProject = ResearchProject(
        id = "proj_rag_test",
        userId = "user_rag_test",
        title = "حماية البيانات الشخصية في العقود الذكية",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.COMPARATIVE.name,
        language = ResearchLanguage.ARABIC_FRENCH.name
    )

    private class FakeRetrievalRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {

        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val sectionsFlow = MutableStateFlow<List<DocumentSection>>(emptyList())
        val passagesBySource = mutableMapOf<String, MutableStateFlow<List<SourcePassage>>>()
        val historyBySource = mutableMapOf<String, MutableList<PassageHistoryEntry>>()
        val pagesBySource = mutableMapOf<String, List<SourcePage>>()
        val sessionsFlow = MutableStateFlow<List<RetrievalSession>>(emptyList())

        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> =
            MutableStateFlow(project)

        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> =
            MutableStateFlow(emptyList())

        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> =
            sectionsFlow

        override fun observeRevisions(userId: String, projectId: String): Flow<List<RevisionEntry>> =
            MutableStateFlow(emptyList())

        override fun observeSources(userId: String, projectId: String): Flow<List<ResearchSource>> =
            MutableStateFlow(emptyList())

        override fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> =
            sourcesFlow

        override fun observeSourcePages(userId: String, projectId: String, sourceId: String): Flow<List<SourcePage>> =
            MutableStateFlow(pagesBySource[sourceId].orEmpty())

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

        override fun observeSourcePassages(userId: String, projectId: String, sourceId: String): Flow<List<SourcePassage>> =
            passagesBySource.getOrPut(sourceId) { MutableStateFlow(emptyList()) }

        override suspend fun reindexSourcePassages(
            userId: String,
            projectId: String,
            source: SourceRecord,
            pages: List<SourcePage>,
            projectDiscipline: DisciplineCategory?,
            embeddingGenerator: (suspend (String) -> List<Double>?)?
        ): Result<Int> {
            if (source.discoveryMethodEnum() != DiscoveryMethod.UPLOADED_FILE) {
                return Result.success(0)
            }
            val sid = source.resolvedSourceId()
            val flow = passagesBySource.getOrPut(sid) { MutableStateFlow(emptyList()) }
            val existing = flow.value
            if (existing.isNotEmpty()) {
                val list = historyBySource.getOrPut(sid) { mutableListOf() }
                existing.forEach { old ->
                    list.add(
                        PassageHistoryEntry(
                            id = "hist_${old.resolvedPassageId()}_v${old.versionNumber}",
                            historyId = "hist_${old.resolvedPassageId()}_v${old.versionNumber}",
                            userId = userId,
                            projectId = projectId,
                            sourceId = sid,
                            passageId = old.resolvedPassageId(),
                            versionNumber = old.versionNumber,
                            documentTitle = old.documentTitle,
                            pageNumber = old.pageNumber,
                            startOffset = old.startOffset,
                            endOffset = old.endOffset,
                            sectionHeading = old.sectionHeading,
                            text = old.text,
                            keywords = old.keywords
                        )
                    )
                }
            }
            val nextVersion = (existing.maxOfOrNull { it.versionNumber } ?: 0L) + 1L
            val extracted = ResearchPassageEngine.extractPassagesFromPages(source, pages, projectDiscipline)
                .map { it.copy(versionNumber = nextVersion) }
            flow.value = extracted
            return Result.success(extracted.size)
        }

        override fun observeRetrievalSessions(userId: String, projectId: String): Flow<List<RetrievalSession>> =
            sessionsFlow

        override suspend fun saveRetrievalSession(
            userId: String,
            projectId: String,
            session: RetrievalSession
        ): Result<String> {
            val id = session.resolvedSessionId().ifBlank { "sess_${sessionsFlow.value.size + 1}" }
            val saved = session.copy(id = id, sessionId = id)
            sessionsFlow.value = listOf(saved) + sessionsFlow.value
            return Result.success(id)
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun test1_passageExtractionFromPathASourcePreservesPagesAndExcludesPathB() {
        val uploadedSource = SourceRecord(
            id = "src_path_a",
            sourceId = "src_path_a",
            userId = testProject.userId,
            projectId = testProject.id,
            discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
            sourceRole = SourceRole.PRIMARY_SOURCE.name,
            author = "د. محمد الزين",
            title = "النظرية العامة للالتزامات",
            publicationYear = "2020",
            sourceType = SourceCategory.LEGAL_BOOK.name,
            language = "العربية",
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
        )
        val pages = listOf(
            SourcePage(
                id = "1",
                sourceId = "src_path_a",
                pageNumber = 1L,
                text = "الفصل الأول: تكوين العقد\nيقوم العقد على الرضا والأهلية والمحل والسبب وفق أحكام مجلة الالتزامات."
            ),
            SourcePage(
                id = "2",
                sourceId = "src_path_a",
                pageNumber = 2L,
                text = "المبحث الثاني: الآثار القانونية\nالعقد شريعة المتعاقدين ولا يجوز نقضه إلا بتراضيهما."
            ),
            SourcePage(
                id = "3",
                sourceId = "src_path_a",
                pageNumber = 3L,
                text = "تنفذ الالتزامات التعاقدية بحسن نية مع مراعاة قواعد النظام العام."
            )
        )

        val passages = ResearchPassageEngine.extractPassagesFromPages(
            source = uploadedSource,
            pages = pages,
            projectDiscipline = DisciplineCategory.LAW
        )

        assertTrue("Expected at least 3 passages from 3 pages", passages.size >= 3)
        assertEquals(setOf(1L, 2L, 3L), passages.map { it.pageNumber }.toSet())
        assertTrue(passages.all { it.sourceId == "src_path_a" && it.documentTitle == "النظرية العامة للالتزامات" })
        assertTrue(passages.all { it.documentType == SourceCategory.LEGAL_BOOK.name })
        assertTrue(passages.all { it.researchDomain == ResearchDomain.LEGAL.name })
        assertTrue(passages.all { it.verificationStatus == SourceVerificationStatus.VERIFIED.wireValue })
        assertEquals("الفصل الأول: تكوين العقد", passages.first { it.pageNumber == 1L }.sectionHeading)

        // Path B (MANUAL_ENTRY) must produce 0 indexed passages
        val manualSource = uploadedSource.copy(
            id = "src_path_b",
            sourceId = "src_path_b",
            discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name
        )
        val manualPassages = ResearchPassageEngine.extractPassagesFromPages(manualSource, pages)
        assertTrue("Path B source should yield zero passages", manualPassages.isEmpty())
    }

    @Test
    fun test2_passageIdDeterminismAndScopedReindexingPreservesHistory() = runTest {
        val source1 = SourceRecord(
            id = "src_1",
            sourceId = "src_1",
            userId = testProject.userId,
            projectId = testProject.id,
            discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
            title = "القانون الأساسي للمعطيات الشخصية",
            author = "الرائد الرسمي",
            sourceType = SourceCategory.LEGISLATION.name,
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
        )
        val source2 = source1.copy(id = "src_2", sourceId = "src_2", title = "مرجع آخر")
        val pages1 = listOf(
            SourcePage(id = "1", sourceId = "src_1", pageNumber = 1L, text = "الفصل 1: لكل شخص الحق في حماية معطياته الشخصية."),
            SourcePage(id = "2", sourceId = "src_1", pageNumber = 2L, text = "الفصل 2: يخضع معالجة المعطيات للموافقة المسبقة.")
        )
        val pages2 = listOf(
            SourcePage(id = "1", sourceId = "src_2", pageNumber = 1L, text = "نص مصدر ثانٍ لا يجب المساس به.")
        )

        val firstRun = ResearchPassageEngine.extractPassagesFromPages(source1, pages1)
        val secondRun = ResearchPassageEngine.extractPassagesFromPages(source1, pages1)
        assertEquals(firstRun.map { it.passageId }, secondRun.map { it.passageId })

        val repo = FakeRetrievalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        repo.reindexSourcePassages(testProject.userId, testProject.id, source1, pages1, DisciplineCategory.LAW)
        repo.reindexSourcePassages(testProject.userId, testProject.id, source2, pages2, DisciplineCategory.LAW)

        val src2Before = repo.passagesBySource["src_2"]!!.value
        // Re-index ONLY source1 with updated text on page 2
        val updatedPages1 = listOf(
            pages1[0],
            SourcePage(id = "2", sourceId = "src_1", pageNumber = 2L, text = "الفصل 2 (محيّن): تخضع المعالجة لموافقة صريحة ومكتوبة.")
        )
        repo.reindexSourcePassages(testProject.userId, testProject.id, source1, updatedPages1, DisciplineCategory.LAW)

        assertEquals(src2Before, repo.passagesBySource["src_2"]!!.value)
        assertEquals(2, repo.historyBySource["src_1"]?.size)
        assertEquals(1L, repo.historyBySource["src_1"]?.first()?.versionNumber)
        assertEquals(2L, repo.passagesBySource["src_1"]!!.value.first().versionNumber)
    }

    @Test
    fun test3_exactTextSearchMatchesSubstringAndReturnsSourceAndPage() = runTest {
        val repo = FakeRetrievalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        val p1 = SourcePassage(
            id = "psg_exact_1",
            passageId = "psg_exact_1",
            projectId = testProject.id,
            sourceId = "src_1",
            documentTitle = "شرح مجلة الالتزامات",
            pageNumber = 14L,
            text = "يُشترط لانعقاد البيع الإلكتروني تطابق الإيجاب والقبول عبر الوسيط الرقمي.",
            keywords = ArabicTextNormalizer.tokenize("يشترط لانعقاد البيع الالكتروني تطابق الايجاب والقبول عبر الوسيط الرقمي")
        )
        val p2 = SourcePassage(
            id = "psg_exact_2",
            passageId = "psg_exact_2",
            projectId = testProject.id,
            sourceId = "src_2",
            documentTitle = "رسالة جامعية",
            pageNumber = 42L,
            text = "مسألة الاختصاص القضائي في منازعات التجارة الدولية.",
            keywords = ArabicTextNormalizer.tokenize("مساله الاختصاص القضائي في منازعات التجاره الدوليه")
        )

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = FirebaseRasheedAiService(),
            currentUserId = testProject.userId,
            projectId = testProject.id
        )
        vm.searchPassages(
            query = "تطابق الإيجاب والقبول",
            backend = SearchBackend.EXACT_TEXT,
            overridePassages = listOf(p1, p2)
        )
        advanceUntilIdle()

        val hits = vm.searchHits.value
        assertEquals(1, hits.size)
        assertEquals("psg_exact_1", hits.first().passage.resolvedPassageId())
        assertEquals("src_1", hits.first().passage.sourceId)
        assertEquals(14L, hits.first().passage.pageNumber)
        assertEquals("شرح مجلة الالتزامات", hits.first().passage.documentTitle)
    }

    @Test
    fun test4_keywordSearchArabicNormalizationMatchesAlifYaTaMarbutaAndDiacritics() {
        val p1 = SourcePassage(
            id = "psg_kw_1",
            passageId = "psg_kw_1",
            projectId = testProject.id,
            sourceId = "src_fiqh",
            documentTitle = "المعاملات المالية المعاصرة",
            pageNumber = 9L,
            text = "تَقومُ المَسْؤُولِيَّةُ العَقْدِيَّةُ عَلَى الإِخْلالِ بِالِالْتِزَامِ وَالإِضْرَارِ بِالمُتَعَاقِدِ.",
            keywords = ArabicTextNormalizer.tokenize("تَقومُ المَسْؤُولِيَّةُ العَقْدِيَّةُ عَلَى الإِخْلالِ بِالِالْتِزَامِ وَالإِضْرَارِ بِالمُتَعَاقِدِ")
        )
        val p2 = SourcePassage(
            id = "psg_kw_2",
            passageId = "psg_kw_2",
            projectId = testProject.id,
            sourceId = "src_other",
            documentTitle = "تاريخ التشريع",
            pageNumber = 3L,
            text = "تطور النظام القضائي في القرن العشرين.",
            keywords = ArabicTextNormalizer.tokenize("تطور النظام القضائي في القرن العشرين")
        )

        // Normalized forms: ta-marbuta -> ه, hamzated alef -> ا, waw-hamza -> و, alif-maqsura -> ي
        val hits = ResearchPassageEngine.searchByKeywords(
            query = "مسؤوليه عقديه اخلال",
            passages = listOf(p1, p2)
        )
        assertEquals(1, hits.size)
        assertEquals("psg_kw_1", hits.first().passage.resolvedPassageId())
        assertEquals(SearchBackend.KEYWORD, hits.first().backend)
    }

    @Test
    fun test5_filtersCombineCategoryAndVerificationStatusAndApplyAcrossBackends() {
        val pMatch = SourcePassage(
            id = "psg_f1",
            passageId = "psg_f1",
            projectId = "proj_A",
            sourceId = "src_law",
            documentTitle = "مجلة العقود",
            pageNumber = 5L,
            text = "العقد الإلكتروني يخضع للقانون التونسي وتثبت حجيته بالتوقيع.",
            keywords = ArabicTextNormalizer.tokenize("العقد الالكتروني يخضع للقانون التونسي وتثبت حجيته بالتوقيع"),
            documentType = SourceCategory.LEGISLATION.name,
            sourceRole = SourceRole.PRIMARY_SOURCE.name,
            author = "المشرع التونسي",
            publicationYear = "2022",
            language = "العربية",
            researchDomain = ResearchDomain.LEGAL.name,
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue,
            embeddingVector = listOf(1.0, 0.0)
        )
        val pWrongVerif = pMatch.copy(
            id = "psg_f2",
            passageId = "psg_f2",
            verificationStatus = SourceVerificationStatus.UNVERIFIED.wireValue
        )
        val pWrongCat = pMatch.copy(
            id = "psg_f3",
            passageId = "psg_f3",
            documentType = SourceCategory.ARTICLE.name,
            researchDomain = ResearchDomain.COMPARATIVE.name
        )
        val all = listOf(pMatch, pWrongVerif, pWrongCat)

        val filter = RetrievalFilter(
            projectId = "proj_A",
            sourceCategory = SourceCategory.LEGISLATION,
            sourceRole = SourceRole.PRIMARY_SOURCE,
            verificationStatus = SourceVerificationStatus.VERIFIED,
            researchDomain = ResearchDomain.LEGAL,
            language = "العربية",
            author = "المشرع",
            publicationYearFrom = 2020,
            publicationYearTo = 2025
        )

        val exactHits = ResearchPassageEngine.searchExactText("التوقيع", all, filter)
        val keywordHits = ResearchPassageEngine.searchByKeywords("العقد التوقيع", all, filter)
        val semanticFiltered = ResearchPassageEngine.searchSemanticWithVector(listOf(1.0, 0.0), all, filter)

        assertEquals(listOf("psg_f1"), exactHits.map { it.passage.passageId })
        assertEquals(listOf("psg_f1"), keywordHits.map { it.passage.passageId })
        assertEquals(listOf("psg_f1"), semanticFiltered.map { it.passage.passageId })
    }

    @Test
    fun test6_passageRejectionExcludesRejectedPassageFromGeminiContextAndSession() = runTest {
        val repo = FakeRetrievalRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        val pAccepted = SourcePassage(
            id = "psg_keep",
            passageId = "psg_keep",
            projectId = testProject.id,
            sourceId = "src_keep",
            documentTitle = "القانون المدني التونسي",
            pageNumber = 18L,
            text = "المادة 242: الاتفاقات المتكونة على وجه صحيح تقوم مقام القانون بين طرفيها.",
            keywords = ArabicTextNormalizer.tokenize("الاتفاقات المتكونة تقوم مقام القانون"),
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
        )
        val pRejected = SourcePassage(
            id = "psg_drop",
            passageId = "psg_drop",
            projectId = testProject.id,
            sourceId = "src_drop",
            documentTitle = "مقال غير محكم",
            pageNumber = 99L,
            text = "TEXT_THAT_MUST_NEVER_REACH_GEMINI_CONTEXT",
            keywords = ArabicTextNormalizer.tokenize("الاتفاقات غير محكم"),
            verificationStatus = SourceVerificationStatus.UNVERIFIED.wireValue
        )

        val capturedPrompts = mutableListOf<String>()
        val aiService = FirebaseRasheedAiService(
            ragInvoker = { prompt ->
                capturedPrompts.add(prompt)
                """
                {
                  "analysisSummary": "تقرر المادة 242 أن الاتفاقات الصحيحة تلزم طرفيها.",
                  "hasSufficientEvidence": true,
                  "quotations": [
                    {"passageId": "psg_keep", "excerpt": "الاتفاقات المتكونة على وجه صحيح تقوم مقام القانون"}
                  ],
                  "claims": [
                    {"claimText": "العقد الصحيح ملزم لعاقديه بموجب المادة 242.", "passageIds": ["psg_keep"], "confidence": "HIGH"}
                  ],
                  "verificationNotice": "تحليل مقيد بالمقاطع المعتمدة فقط."
                }
                """.trimIndent()
            }
        )

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = testProject.userId,
            projectId = testProject.id
        )
        backgroundScope.launch { vm.retrievalSessionsState.collect {} }

        val hits = listOf(
            PassageSearchHit(pAccepted, SearchBackend.EXACT_TEXT, 10.0),
            PassageSearchHit(pRejected, SearchBackend.EXACT_TEXT, 9.0)
        )
        vm.acceptPassageForEvidence("psg_keep")
        vm.rejectPassageForEvidence("psg_drop")
        vm.runEvidenceGroundedAnalysis(
            project = testProject,
            researchQuestion = "ما القوة الملزمة للاتفاقات؟",
            overrideHits = hits
        )
        advanceUntilIdle()

        assertEquals(1, capturedPrompts.size)
        assertTrue(capturedPrompts.single().contains("psg_keep"))
        assertFalse(capturedPrompts.single().contains("psg_drop"))
        assertFalse(capturedPrompts.single().contains("TEXT_THAT_MUST_NEVER_REACH_GEMINI_CONTEXT"))

        val session = repo.sessionsFlow.value.firstOrNull()
        assertNotNull(session)
        assertEquals(listOf("psg_keep"), session!!.acceptedPassageIds)
        assertEquals(listOf("psg_drop"), session.rejectedPassageIds)
        assertTrue(session.retrievedPassageIds.containsAll(listOf("psg_keep", "psg_drop")))
    }

    @Test
    fun test7_traceabilityDropsUngroundedClaimsHandlesInsufficientEvidenceAndRendersUi() = runTest {
        val p1 = SourcePassage(
            id = "psg_trace_1",
            passageId = "psg_trace_1",
            projectId = testProject.id,
            sourceId = "src_t1",
            documentTitle = "بداية المجتهد",
            pageNumber = 212L,
            sectionHeading = "كتاب البيوع",
            text = "أجمع الفقهاء على اشتراط الرضا في صحة عقود المعاوضات.",
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
        )

        // 1) Verify ungrounded or fabricated passageIds are stripped out
        val aiWithMixedClaims = FirebaseRasheedAiService(
            ragInvoker = {
                """
                {
                  "analysisSummary": "يشترط الرضا لصحة عقود المعاوضات.",
                  "hasSufficientEvidence": true,
                  "quotations": [
                    {"passageId": "psg_trace_1", "excerpt": "أجمع الفقهاء على اشتراط الرضا في صحة عقود المعاوضات."},
                    {"passageId": "psg_fabricated", "excerpt": "اقتباس مختلق"}
                  ],
                  "claims": [
                    {"claimText": "الرضا شرط انعقاد في المعاوضات.", "passageIds": ["psg_trace_1", "psg_fabricated"], "confidence": "HIGH"},
                    {"claimText": "ادعاء بلا سند.", "passageIds": [], "confidence": "LOW"},
                    {"claimText": "ادعاء بسند مختلق.", "passageIds": ["psg_nonexistent"], "confidence": "LOW"}
                  ]
                }
                """.trimIndent()
            }
        )
        val grounded = aiWithMixedClaims.analyzeResearchEvidence(
            testProject,
            "ما حكم اشتراط الرضا في المعاوضات؟",
            listOf(p1)
        ).getOrThrow()

        assertEquals(1, grounded.claims.size)
        assertTrue(grounded.claims.all { it.passageIds.isNotEmpty() })
        assertEquals(listOf("psg_trace_1"), grounded.claims.single().passageIds)
        assertEquals(1, grounded.quotations.size)
        assertEquals("psg_trace_1", grounded.quotations.single().passageId)

        // 2) Verify insufficient evidence returns explicit Arabic refusal message
        val emptyEvidenceResult = aiWithMixedClaims.analyzeResearchEvidence(
            testProject,
            "سؤال بلا أدلة",
            emptyList()
        ).getOrThrow()
        assertFalse(emptyEvidenceResult.hasSufficientEvidence)
        assertEquals("لم أعثر على دليل كافٍ في المصادر المتاحة.", emptyEvidenceResult.analysisSummary)

        // 3) UI test verifying inspection buttons ("استخدم" / "ارفض"), separate analysis & quotations, and citations
        var acceptedClicks = 0
        var rejectedClicks = 0
        val sampleHit = PassageSearchHit(p1, SearchBackend.KEYWORD, 15.0)
        val sampleResult = RagAnalysisResult(
            analysisSummary = "تحليل أكاديمي مستقل: يثبت اشتراط التراضي.",
            quotations = listOf(
                RetrievalQuotation(
                    passageId = "psg_trace_1",
                    sourceId = "src_t1",
                    documentTitle = "بداية المجتهد",
                    pageNumber = 212L,
                    excerpt = p1.text
                )
            ),
            claims = listOf(
                RetrievalClaim(
                    claimText = "الرضا ركن أساسي في المعاوضات.",
                    passageIds = listOf("psg_trace_1"),
                    confidence = "HIGH"
                )
            ),
            hasSufficientEvidence = true
        )
        val pastSession = RetrievalSession(
            id = "sess_hist_1",
            sessionId = "sess_hist_1",
            researchQuestion = "حكم الغرر في العقود",
            searchBackend = SearchBackend.EXACT_TEXT.name,
            retrievedPassageIds = listOf("psg_trace_1"),
            acceptedPassageIds = listOf("psg_trace_1"),
            geminiResponse = "ملخص الجلسة السابقة",
            geminiClaims = sampleResult.claims
        )

        composeRule.setContent {
            RasheedTheme {
                ResearchRetrievalModule(
                    project = testProject,
                    sources = emptyList(),
                    indexedPassages = listOf(p1),
                    selectedBackend = SearchBackend.KEYWORD,
                    activeFilter = RetrievalFilter(),
                    searchHits = listOf(sampleHit),
                    acceptedPassageIds = emptySet(),
                    rejectedPassageIds = emptySet(),
                    ragAnalysisState = AiActionState.Success(sampleResult),
                    retrievalSessions = listOf(pastSession),
                    isIndexingPassages = false,
                    isSearchingPassages = false,
                    onReindexAllPathA = {},
                    onSelectBackend = {},
                    onUpdateFilter = {},
                    onClearFilter = {},
                    onRunSearch = {},
                    onAcceptPassage = { acceptedClicks++ },
                    onRejectPassage = { rejectedClicks++ },
                    onClearPassageDecision = {},
                    onRunGroundedAnalysis = {}
                )
            }
        }

        composeRule.onNodeWithTag("passage_result_psg_trace_1").assertExists()
        composeRule.onNodeWithTag("accept_passage_psg_trace_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("reject_passage_psg_trace_1").performScrollTo().performClick()
        assertEquals(1, acceptedClicks)
        assertEquals(1, rejectedClicks)

        composeRule.onNodeWithTag("rag_analysis_panel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("التحليل الأكاديمي:", substring = true).assertExists()
        composeRule.onNodeWithText("الاقتباسات الحرفية المعزولة (1):", substring = true).assertExists()
        composeRule.onNodeWithTag("claim_citation_psg_trace_1").assertExists()
        composeRule.onNodeWithTag("retrieval_history_panel").performScrollTo().assertIsDisplayed()
    }

    @Ignore("requires real Firebase config")
    @Test
    fun test10_semanticSearchWithEmbeddings() = runTest {
        val aiService = FirebaseRasheedAiService()
        val vec = aiService.generateTextEmbedding("التزامات المتعاقد في العقد الذكي").getOrThrow()
        assertTrue(vec.isNotEmpty())
    }
}
