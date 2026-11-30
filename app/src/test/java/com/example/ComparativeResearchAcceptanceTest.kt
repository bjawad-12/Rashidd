package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.ComparativeAnalysisOutput
import com.example.domain.model.ComparativeAnalysisSession
import com.example.domain.model.ComparativeResearchEngine
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.HeritageNumberingSystem
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.IslamicAppliedSource
import com.example.domain.model.IslamicClaim
import com.example.domain.model.IslamicClaimType
import com.example.domain.model.IslamicDisagreement
import com.example.domain.model.IslamicMadhhab
import com.example.domain.model.IslamicPassageLabel
import com.example.domain.model.IslamicResearchEngine
import com.example.domain.model.IslamicWorkGenre
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalAppliedSource
import com.example.domain.model.LegalClaim
import com.example.domain.model.LegalSourceClass
import com.example.domain.model.LegalStatementKind
import com.example.domain.model.LegalTemporalStatus
import com.example.domain.model.MadhhabPositionEntry
import com.example.domain.model.OutlineNode
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RetrievalSession
import com.example.domain.model.RevisionEntry
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePage
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SupervisorNote
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.ComparativeResearchModule
import com.example.ui.state.AiActionState
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class ComparativeResearchAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context

    private val testProject = ResearchProject(
        id = "proj_comp_test",
        userId = "user_comp_1",
        title = "التعاقد الإلكتروني بين القانون التونسي والفقه الإسلامي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.COMPARATIVE.name,
        researchTopic = "حجية التوقيع الإلكتروني",
        initialProblematic = "ما مدى تقارب شروط التوقيع الإلكتروني في القانون التونسي مع ضوابط الإثبات بالكتابة في الفقه المالكي؟",
        language = ResearchLanguage.ARABIC.name
    )

    private class FakeComparativeRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {
        val legalSessionsFlow = MutableStateFlow<List<LegalAnalysisSession>>(emptyList())
        val islamicSessionsFlow = MutableStateFlow<List<IslamicAnalysisSession>>(emptyList())
        val comparativeSessionsFlow = MutableStateFlow<List<ComparativeAnalysisSession>>(emptyList())
        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())

        val savedLegalSessions = mutableListOf<LegalAnalysisSession>()
        val savedIslamicSessions = mutableListOf<IslamicAnalysisSession>()
        val savedComparativeSessions = mutableListOf<ComparativeAnalysisSession>()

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

        override fun observeSourcePages(userId: String, projectId: String, sourceId: String): Flow<List<SourcePage>> =
            MutableStateFlow(emptyList())

        override fun observeSourcePassages(userId: String, projectId: String, sourceId: String): Flow<List<SourcePassage>> =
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

        override fun observeRetrievalSessions(userId: String, projectId: String): Flow<List<RetrievalSession>> =
            MutableStateFlow(emptyList())

        override fun observeLegalAnalyses(userId: String, projectId: String): Flow<List<LegalAnalysisSession>> =
            legalSessionsFlow

        override fun observeIslamicAnalyses(userId: String, projectId: String): Flow<List<IslamicAnalysisSession>> =
            islamicSessionsFlow

        override fun observePreviousStudies(userId: String, projectId: String): Flow<List<PreviousStudyRecord>> =
            MutableStateFlow(emptyList())

        override fun observeComparativeAnalyses(userId: String, projectId: String): Flow<List<ComparativeAnalysisSession>> =
            comparativeSessionsFlow

        override suspend fun saveLegalAnalysis(
            userId: String,
            projectId: String,
            session: LegalAnalysisSession
        ): Result<String> {
            val id = "leg_${savedLegalSessions.size + 1}"
            val stored = session.copy(id = id, analysisId = id)
            savedLegalSessions.add(stored)
            legalSessionsFlow.value = listOf(stored) + legalSessionsFlow.value
            return Result.success(id)
        }

        override suspend fun saveIslamicAnalysis(
            userId: String,
            projectId: String,
            session: IslamicAnalysisSession
        ): Result<String> {
            val id = "isl_${savedIslamicSessions.size + 1}"
            val stored = session.copy(id = id, analysisId = id)
            savedIslamicSessions.add(stored)
            islamicSessionsFlow.value = listOf(stored) + islamicSessionsFlow.value
            return Result.success(id)
        }

        override suspend fun saveComparativeAnalysis(
            userId: String,
            projectId: String,
            session: ComparativeAnalysisSession
        ): Result<String> {
            val id = "cmp_${savedComparativeSessions.size + 1}"
            val stored = session.copy(id = id, comparisonId = id)
            savedComparativeSessions.add(stored)
            comparativeSessionsFlow.value = listOf(stored) + comparativeSessionsFlow.value
            return Result.success(id)
        }

        override suspend fun updateComparativeConclusion(
            userId: String,
            projectId: String,
            comparisonId: String,
            conclusion: String
        ): Result<Unit> {
            val idx = savedComparativeSessions.indexOfFirst { it.resolvedComparisonId() == comparisonId }
            if (idx >= 0) {
                savedComparativeSessions[idx] = savedComparativeSessions[idx].copy(researcherConclusion = conclusion)
                comparativeSessionsFlow.value = savedComparativeSessions.toList()
            }
            return Result.success(Unit)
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
    fun `1 - comparative synthesis is strictly gated until BOTH Tunisian legal and Islamic engines are independently analyzed`() = runTest {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakeComparativeRepository(db, auth, testProject)
        var comparativeInvokerCalled = false
        val aiService = FirebaseRasheedAiService(
            comparativeAnalysisInvoker = {
                comparativeInvokerCalled = true
                """{"hasSufficientEvidence":true,"terminologyMappings":[],"pointsOfAgreement":[],"pointsOfDifference":[],"comparativeSynthesis":"x","methodologicalWarnings":[]}"""
            }
        )
        val vm = WorkspaceViewModel(repo, aiService, testProject.userId, testProject.id)

        // Only bind Tunisian legal session; Islamic side still missing
        val legalOnly = LegalAnalysisSession(
            id = "leg_1",
            analysisId = "leg_1",
            legalQuestion = "حجية التوقيع الإلكتروني في القانون التونسي"
        )
        vm.bindLegalAnalysisForComparison(legalOnly)
        advanceUntilIdle()

        assertFalse(vm.comparativeReadiness.value.ready)
        assertTrue(vm.comparativeReadiness.value.hasLegalAnalysis)
        assertFalse(vm.comparativeReadiness.value.hasIslamicAnalysis)

        vm.runComparativeAnalysis(testProject, "المقارنة بين النظامين")
        advanceUntilIdle()

        assertFalse(comparativeInvokerCalled)
        assertTrue(vm.comparativeAnalysisState.value is AiActionState.Error)

        // Compose UI verifies blocked banner is displayed and comparative synthesis button is disabled
        composeRule.setContent {
            RasheedTheme {
                ComparativeResearchModule(
                    project = testProject,
                    legalAnalysesHistory = listOf(legalOnly),
                    islamicAnalysesHistory = emptyList(),
                    selectedLegalSession = legalOnly,
                    selectedIslamicSession = null,
                    readiness = ComparativeResearchEngine.checkOrchestrationReadiness(legalOnly, null),
                    legalAnalysisState = AiActionState.Idle,
                    islamicAnalysisState = AiActionState.Idle,
                    comparativeAnalysisState = AiActionState.Idle,
                    comparativeHistory = emptyList(),
                    isBusy = false,
                    onBindLegalSession = {},
                    onBindIslamicSession = {},
                    onRunLegalSubAnalysis = {},
                    onRunIslamicSubAnalysis = {},
                    onRunComparativeAnalysis = {},
                    onUpdateConclusion = { _, _ -> },
                    onDeleteComparativeSession = {},
                    onOpenTunisianLawModule = {},
                    onOpenIslamicModule = {}
                )
            }
        }
        composeRule.onNodeWithTag("comparative_research_screen")
            .performScrollToNode(hasTestTag("comparative_blocked_banner"))
        composeRule.onNodeWithTag("comparative_blocked_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("run_comparative_analysis_button").assertIsNotEnabled()
    }

    @Test
    fun `2 - independent delegation routes legal question to TunisianLegalEngine and islamic question to IslamicResearchEngine without merging models`() = runTest {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakeComparativeRepository(db, auth, testProject)

        val legalSource = SourceRecord(
            id = "src_leg_1",
            sourceId = "src_leg_1",
            title = "القانون عدد 83 لسنة 2000",
            author = "الجمهورية التونسية",
            sourceType = SourceCategory.LEGISLATION.name,
            discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
            legalSourceClass = LegalSourceClass.OFFICIAL_LEGISLATION.name,
            legalSourceClassConfirmed = true,
            temporalStatus = LegalTemporalStatus.UNKNOWN.name,
            temporalStatusConfirmed = false
        )
        val islamicSource = SourceRecord(
            id = "src_isl_1",
            sourceId = "src_isl_1",
            title = "مواهب الجليل في شرح مختصر خليل",
            author = "الحطاب الرعيني",
            sourceType = SourceCategory.FIQH_USUL.name,
            discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
            madhhab = IslamicMadhhab.MALIKI.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
            numberingSystem = HeritageNumberingSystem.UNKNOWN.name
        )

        val legalPassage = SourcePassage(
            id = "p_leg_1",
            passageId = "p_leg_1",
            sourceId = "src_leg_1",
            documentTitle = legalSource.title,
            pageNumber = 12,
            text = "الفصل 453 مكرر: للوثيقة الإلكترونية المحفوظة ما للوثيقة الرسمية من حجية إذا استوفت شروط التوقيع الموثوق."
        )
        val islamicPassage = SourcePassage(
            id = "p_isl_1",
            passageId = "p_isl_1",
            sourceId = "src_isl_1",
            documentTitle = islamicSource.title,
            pageNumber = 90,
            text = "قال المصنف: تنعقد المعاملة بالكتابة المستبينة المرسومة إذا انتفى الغرر والجهالة."
        )

        var capturedLegalPrompt = ""
        var capturedIslamicPrompt = ""
        var capturedCompPrompt = ""

        val aiService = FirebaseRasheedAiService(
            legalAnalysisInvoker = { prompt ->
                capturedLegalPrompt = prompt
                """
                {
                  "hasSufficientEvidence": true,
                  "legalQuestion": "حجية التوقيع الإلكتروني",
                  "appliedSources": [{"passageId":"p_leg_1","sourceClass":"OFFICIAL_LEGISLATION","relevance":"نص تشريعي"}],
                  "analysisNarrative": "تتمتع الوثيقة الإلكترونية بالحجية القانونية عند استيفاء التوقيع الموثوق.",
                  "claims": [{"claimText":"اشتراط التوقيع الموثوق للحجية","statementKind":"LEGAL_TEXT","passageIds":["p_leg_1"],"conflictingPassageIds":[],"confidence":"HIGH"}],
                  "uncertainties": [],
                  "missingEvidence": []
                }
                """.trimIndent()
            },
            islamicAnalysisInvoker = { prompt ->
                capturedIslamicPrompt = prompt
                """
                {
                  "hasSufficientEvidence": true,
                  "researchQuestion": "الكتابة المستبينة في الفقه المالكي",
                  "appliedSources": [{"passageId":"p_isl_1","madhhab":"MALIKI","sourceLabel":"MATN","relevance":"ضابط الكتابة"}],
                  "madhhabPositions": [{"madhhab":"MALIKI","scholarOrSource":"الحطاب","positionText":"الكتابة المستبينة المرسومة معتبرة عند أمن التزوير","isScholarPersonalPosition":false,"supportingPassageIds":["p_isl_1"]}],
                  "disagreements": [],
                  "analysisNarrative": "يعتبر الفقه المالكي الكتابة المستبينة المرسومة وسيلة إثبات وانعقاد مع نفي الغرر.",
                  "claims": [{"claimText":"اعتبار الكتابة المستبينة المرسومة في المذهب المالكي","claimType":"MADHHAB","madhhabAttribution":"MALIKI","passageIds":["p_isl_1"],"conflictingPassageIds":[],"confidence":"HIGH"}],
                  "uncertainties": [],
                  "missingEvidence": []
                }
                """.trimIndent()
            },
            comparativeAnalysisInvoker = { prompt ->
                capturedCompPrompt = prompt
                """
                {
                  "hasSufficientEvidence": true,
                  "terminologyMappings": [
                    {
                      "legalTerm": "التوقيع الإلكتروني الموثوق",
                      "islamicTerm": "الكتابة المستبينة المرسومة",
                      "scopeDifference": "تنظيم تقني تشريعي معاصر مقابل ضابط فقهي للاستيثاق ومنع الجهالة.",
                      "projectionWarning": "لا يُحمل التوقيع الإلكتروني التقني على قواعد الإشهاد الفقهية حرفياً دون بيان علة الاستيثاق."
                    }
                  ],
                  "pointsOfAgreement": [
                    {
                      "title": "تحقق الحجية عند أمن التزوير والتثبت",
                      "legalPositionSummary": "إقرار حجية الوثيقة الإلكترونية عند تحقق موثوقية التوقيع.",
                      "islamicPositionSummary": "إعمال الكتابة المستبينة المرسومة في المذهب المالكي عند انتفاء الغرر.",
                      "legalPassageIds": ["p_leg_1", "fabricated_leg_99"],
                      "islamicPassageIds": ["p_isl_1", "fabricated_isl_99"]
                    }
                  ],
                  "pointsOfDifference": [
                    {
                      "title": "مرجعية التوثيق والشكلية",
                      "legalPositionSummary": "اعتماد معايير تقنية ومزودي خدمات مصادقة بمقتضى قانون 2000.",
                      "islamicPositionSummary": "الاعتماد على القرائن العرفية والكتابة المستبينة دون إلزام بهيئة تقنية.",
                      "divergenceCause": "اختلاف السياق التشريعي المعاصر عن البناء الفقهي التقليدي.",
                      "legalPassageIds": ["p_leg_1"],
                      "islamicPassageIds": ["p_isl_1"]
                    }
                  ],
                  "comparativeSynthesis": "تتلاقى المنظومتان في مقصد حفظ الحقوق وتوثيق الإرادة مع تمايز المسالك الإجرائية.",
                  "methodologicalWarnings": []
                }
                """.trimIndent()
            }
        )

        val vm = WorkspaceViewModel(repo, aiService, testProject.userId, testProject.id)

        // Step 1: Delegate Tunisian Legal sub-question
        vm.runLegalSubAnalysisForComparison(
            project = testProject,
            legalSubQuestion = "التوقيع الموثوق",
            overridePassages = listOf(legalPassage, islamicPassage),
            overrideSources = listOf(legalSource, islamicSource)
        )
        advanceUntilIdle()

        assertTrue(capturedLegalPrompt.contains("p_leg_1"))
        assertFalse("Legal engine must NOT receive Islamic passage", capturedLegalPrompt.contains("p_isl_1"))
        assertEquals(1, repo.savedLegalSessions.size)
        val savedLegal = vm.selectedLegalSessionForComparison.value!!

        // Step 2: Delegate Islamic sub-question
        vm.runIslamicSubAnalysisForComparison(
            project = testProject,
            islamicSubQuestion = "الكتابة المستبينة الغرر",
            overridePassages = listOf(legalPassage, islamicPassage),
            overrideSources = listOf(legalSource, islamicSource)
        )
        advanceUntilIdle()

        assertTrue(capturedIslamicPrompt.contains("p_isl_1"))
        assertFalse("Islamic engine must NOT receive Legal passage", capturedIslamicPrompt.contains("p_leg_1"))
        assertEquals(1, repo.savedIslamicSessions.size)
        val savedIslamic = vm.selectedIslamicSessionForComparison.value!!

        // Step 3: Run third-layer Comparative Orchestration
        vm.runComparativeAnalysis(
            project = testProject,
            comparativeQuestion = "حجية التوقيع الإلكتروني بين القانون التونسي والفقه المالكي"
        )
        advanceUntilIdle()

        assertTrue(capturedCompPrompt.contains("المحور 1: مخرجات محرك القانون التونسي"))
        assertTrue(capturedCompPrompt.contains("المحور 2: مخرجات محرك العلوم الإسلامية"))
        assertTrue(vm.comparativeAnalysisState.value is AiActionState.Success)

        val output = (vm.comparativeAnalysisState.value as AiActionState.Success<ComparativeAnalysisOutput>).data
        assertEquals(savedLegal.resolvedAnalysisId(), output.legalAnalysisId)
        assertEquals(savedIslamic.resolvedAnalysisId(), output.islamicAnalysisId)

        // Fabricated passage IDs stripped cleanly on each side
        val agreement = output.pointsOfAgreement.single()
        assertEquals(listOf("p_leg_1"), agreement.legalPassageIds)
        assertEquals(listOf("p_isl_1"), agreement.islamicPassageIds)

        // Methodological warnings propagate temporal UNKNOWN + heritage PAGE_VERIFICATION_FLAG + anti-projection
        assertTrue(output.methodologicalWarnings.any { it.contains("عدم الإسقاط الاصطلاحي") })
        assertTrue(output.methodologicalWarnings.any { it.contains("UNKNOWN") })
        assertTrue(output.methodologicalWarnings.any { it.contains(IslamicResearchEngine.PAGE_VERIFICATION_FLAG) })

        // Saved comparative session can store researcher conclusion
        assertEquals(1, repo.savedComparativeSessions.size)
        val cmpId = repo.savedComparativeSessions.single().resolvedComparisonId()
        vm.updateComparativeResearcherConclusion(cmpId, "يرجّح الباحث التكامل الوظيفي مع استقلالية المصطلحات.")
        advanceUntilIdle()
        assertEquals(
            "يرجّح الباحث التكامل الوظيفي مع استقلالية المصطلحات.",
            repo.savedComparativeSessions.single().researcherConclusion
        )

        // Step 4: Verify Compose renders comparative cards and history
        composeRule.setContent {
            RasheedTheme {
                ComparativeResearchModule(
                    project = testProject,
                    legalAnalysesHistory = repo.savedLegalSessions,
                    islamicAnalysesHistory = repo.savedIslamicSessions,
                    selectedLegalSession = savedLegal,
                    selectedIslamicSession = savedIslamic,
                    readiness = ComparativeResearchEngine.checkOrchestrationReadiness(savedLegal, savedIslamic),
                    legalAnalysisState = AiActionState.Idle,
                    islamicAnalysisState = AiActionState.Idle,
                    comparativeAnalysisState = AiActionState.Success(output, logId = cmpId),
                    comparativeHistory = repo.savedComparativeSessions,
                    isBusy = false,
                    onBindLegalSession = {},
                    onBindIslamicSession = {},
                    onRunLegalSubAnalysis = {},
                    onRunIslamicSubAnalysis = {},
                    onRunComparativeAnalysis = {},
                    onUpdateConclusion = { _, _ -> },
                    onDeleteComparativeSession = {},
                    onOpenTunisianLawModule = {},
                    onOpenIslamicModule = {}
                )
            }
        }
        composeRule.onNodeWithTag("comparative_research_screen")
            .performScrollToNode(hasTestTag("run_comparative_analysis_button"))
        composeRule.onNodeWithTag("run_comparative_analysis_button").assertIsEnabled()

        composeRule.onNodeWithTag("comparative_research_screen")
            .performScrollToNode(hasTestTag("comparative_terminology_card"))
        composeRule.onNodeWithTag("comparative_terminology_card").assertIsDisplayed()

        composeRule.onNodeWithTag("comparative_research_screen")
            .performScrollToNode(hasTestTag("comparative_differences_card"))
        composeRule.onNodeWithTag("comparative_differences_card").assertIsDisplayed()

        composeRule.onNodeWithTag("comparative_research_screen")
            .performScrollToNode(hasTestTag("comparative_history_item_$cmpId"))
        composeRule.onNodeWithTag("comparative_history_item_$cmpId").assertIsDisplayed()
    }

    @Ignore("requires real Firebase config")
    @Test
    fun `live gemini comparative orchestration produces structured comparison`() = runTest {
        val ai = FirebaseRasheedAiService()
        val legal = LegalAnalysisSession(
            id = "leg_live_1",
            analysisId = "leg_live_1",
            legalQuestion = "حجية التوقيع الإلكتروني في القانون التونسي",
            appliedSources = listOf(
                LegalAppliedSource(
                    passageId = "p1",
                    sourceId = "s1",
                    documentTitle = "القانون عدد 83 لسنة 2000",
                    pageNumber = 1,
                    sourceClass = LegalSourceClass.OFFICIAL_LEGISLATION.name,
                    temporalStatus = LegalTemporalStatus.IN_FORCE.name,
                    relevance = "الفصل 453 مكرر"
                )
            ),
            analysisNarrative = "التوقيع الإلكتروني الموثوق حجة في الإثبات.",
            claims = listOf(
                LegalClaim(
                    claimText = "ثبوت الحجية للتوقيع الموثوق",
                    statementKind = LegalStatementKind.LEGAL_TEXT.name,
                    passageIds = listOf("p1"),
                    supportingPassageIds = listOf("p1")
                )
            ),
            hasSufficientEvidence = true
        )
        val islamic = IslamicAnalysisSession(
            id = "isl_live_1",
            analysisId = "isl_live_1",
            researchQuestion = "حجية الكتابة في الفقه المالكي",
            appliedSources = listOf(
                IslamicAppliedSource(
                    passageId = "i1",
                    sourceId = "s2",
                    documentTitle = "مواهب الجليل",
                    pageNumber = 50,
                    pageDisplayLabel = "ص 50",
                    madhhab = IslamicMadhhab.MALIKI.name,
                    workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
                    sourceLabel = IslamicPassageLabel.MATN.name,
                    relevance = "الكتابة المستبينة"
                )
            ),
            madhhabPositions = listOf(
                MadhhabPositionEntry(
                    madhhab = IslamicMadhhab.MALIKI.name,
                    scholarOrSource = "الحطاب",
                    positionText = "الكتابة المستبينة المرسومة معتبرة",
                    supportingPassageIds = listOf("i1")
                )
            ),
            disagreements = emptyList(),
            analysisNarrative = "الكتابة المستبينة معتبرة مع أمن اللبس.",
            claims = listOf(
                IslamicClaim(
                    claimText = "اعتبار الكتابة المستبينة",
                    claimType = IslamicClaimType.MADHHAB.name,
                    madhhabAttribution = IslamicMadhhab.MALIKI.name,
                    passageIds = listOf("i1"),
                    supportingPassageIds = listOf("i1"),
                    confidence = RuleConfidence.HIGH.name
                )
            ),
            hasSufficientEvidence = true
        )
        val res = ai.analyzeComparativeQuestion(
            project = testProject,
            comparativeQuestion = "مقارنة الإثبات الإلكتروني بالكتابة الفقهية",
            legalSession = legal,
            islamicSession = islamic
        )
        assertTrue(res.isSuccess)
    }
}
