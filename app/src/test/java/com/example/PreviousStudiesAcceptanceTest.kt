package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FindingsAlignment
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.GapAnalysisResult
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.OutlineNode
import com.example.domain.model.PreviousStudiesEngine
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RetrievalSession
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePage
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.StudyAnalysisStatus
import com.example.domain.model.StudyFinding
import com.example.domain.model.SupervisorNote
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.PreviousStudiesModule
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
import org.junit.Assert.assertNull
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
class PreviousStudiesAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context

    private val testProject = ResearchProject(
        id = "proj_prev_studies",
        userId = "user_prev_1",
        title = "ضمانات التعاقد الإلكتروني في الفقه الإسلامي والقانون التونسي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.COMPARATIVE.name,
        researchTopic = "التعاقد الإلكتروني وحماية المستهلك",
        language = ResearchLanguage.ARABIC.name
    )

    private class FakePreviousStudiesRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {
        val studiesFlow = MutableStateFlow<List<PreviousStudyRecord>>(emptyList())
        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val savedStudies = mutableListOf<PreviousStudyRecord>()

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
            MutableStateFlow(emptyList())

        override fun observeIslamicAnalyses(userId: String, projectId: String): Flow<List<IslamicAnalysisSession>> =
            MutableStateFlow(emptyList())

        override fun observePreviousStudies(userId: String, projectId: String): Flow<List<PreviousStudyRecord>> =
            studiesFlow

        override suspend fun savePreviousStudy(
            userId: String,
            projectId: String,
            record: PreviousStudyRecord
        ): Result<String> {
            val id = record.resolvedStudyId().ifBlank { "ps_${savedStudies.size + 1}" }
            val stored = PreviousStudiesEngine.sanitizeStudyRecord(record.copy(id = id, studyId = id))
            savedStudies.add(stored)
            studiesFlow.value = listOf(stored) + studiesFlow.value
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

    private fun studyRecord(
        id: String,
        sourceId: String,
        title: String,
        year: String,
        fullText: Boolean,
        status: StudyAnalysisStatus,
        methodology: String? = "منهج وصفي تحليلي مقارن",
        findingText: String? = "خلصت الدراسة إلى أثر التوقيع الإلكتروني في حجية العقد."
    ): PreviousStudyRecord = PreviousStudyRecord(
        id = id,
        studyId = id,
        userId = testProject.userId,
        projectId = testProject.id,
        sourceId = sourceId,
        author = "د. باحث $id",
        title = title,
        institution = "كلية العلوم القانونية بتونس",
        year = year,
        researchTopic = "التعاقد الإلكتروني",
        researchQuestion = "ما أثر الرقمنة على تكوين العقد الإلكتروني؟",
        methodology = methodology,
        mainFindings = if (findingText != null) {
            listOf(StudyFinding(findingText = findingText, passageId = "psg_$sourceId", pageNumber = 14L))
        } else null,
        sourcesUsed = listOf("مجلة الالتزامات والعقود"),
        fullTextAvailable = fullText,
        analysisStatus = status.name,
        findingsAlignment = FindingsAlignment.PARTIAL.name,
        identifiedGaps = listOf("غياب دراسة تطبيقية لأحكام محكمة التعقيب الحديثة")
    )

    private fun passageForSource(sourceId: String, text: String): SourcePassage = SourcePassage(
        id = "psg_$sourceId",
        passageId = "psg_$sourceId",
        userId = testProject.userId,
        projectId = testProject.id,
        sourceId = sourceId,
        documentTitle = "دراسة $sourceId",
        pageNumber = 12L,
        startOffset = 0L,
        endOffset = text.length.toLong(),
        text = text,
        documentType = SourceCategory.THESIS.name,
        sourceRole = SourceRole.PREVIOUS_STUDY.name,
        author = "باحث"
    )

    // =========================================================================
    // Test 1: Metadata-only study forbids methodology & findings fabrication
    // =========================================================================

    @Test
    fun `test 1 - metadata-only study forces methodology and mainFindings to null, sets METADATA_ONLY, and displays warning`() =
        runTest(testDispatcher) {
            val db = FirebaseFirestore.getInstance()
            val auth = FirebaseAuth.getInstance()
            val repo = FakePreviousStudiesRepository(db, auth, testProject)
            val vm = WorkspaceViewModel(repo, FirebaseRasheedAiService(), testProject.userId, testProject.id)

            // Attempt to save a study with fullTextAvailable = false even when methodology/findings were provided
            val incoming = PreviousStudyRecord(
                sourceId = "src_meta_only",
                author = "د. كريم المنصوري",
                title = "حماية المستهلك في المعاملات الرقمية",
                institution = "جامعة منوبة",
                year = "2022",
                researchTopic = "المعاملات الرقمية",
                researchQuestion = "كيف يحمي القانون التونسي المستهلك الرقمي؟",
                methodology = "منهج مقارن مزعوم من العنوان",
                mainFindings = listOf(StudyFinding("نتيجة مفترضة من العنوان", "psg_fake", 1L)),
                fullTextAvailable = false,
                analysisStatus = StudyAnalysisStatus.FULLTEXT_ANALYZED.name
            )

            vm.saveOrUpdatePreviousStudy(incoming)
            advanceUntilIdle()

            assertEquals(1, repo.savedStudies.size)
            val saved = repo.savedStudies.first()
            assertFalse(saved.fullTextAvailable)
            assertNull("methodology MUST remain null when fullTextAvailable=false", saved.methodology)
            assertNull("mainFindings MUST remain null when fullTextAvailable=false", saved.mainFindings)
            assertEquals(StudyAnalysisStatus.METADATA_ONLY.name, saved.analysisStatus)

            // UI verification: warning flag rendered
            composeRule.setContent {
                RasheedTheme {
                    PreviousStudiesModule(
                        project = testProject,
                        studies = listOf(saved),
                        sourceRecords = emptyList(),
                        indexedPassages = emptyList(),
                        comparisonTable = PreviousStudiesEngine.buildComparisonTable(listOf(saved)),
                        minGapStudies = 3,
                        gapAnalysisState = AiActionState.Idle,
                        isBusy = false,
                        onSaveStudy = {},
                        onDeleteStudy = {},
                        onUpdateComparisonConclusion = {},
                        onSetMinGapStudies = {},
                        onRunGapAnalysis = {},
                        onGoToSources = {}
                    )
                }
            }

            composeRule.onNodeWithTag("metadata_only_warning_${saved.resolvedStudyId()}")
                .performScrollTo()
                .assertIsDisplayed()
        }

    // =========================================================================
    // Test 2: Gap analysis blocked when < N full-text analyzed studies
    // =========================================================================

    @Test
    fun `test 2 - gap analysis refuses to run when fewer than N FULLTEXT_ANALYZED studies exist`() =
        runTest(testDispatcher) {
            var aiWasCalled = false
            val aiService = FirebaseRasheedAiService(
                gapAnalysisInvoker = {
                    aiWasCalled = true
                    """{"possibleGaps":[]}"""
                }
            )
            val db = FirebaseFirestore.getInstance()
            val auth = FirebaseAuth.getInstance()
            val repo = FakePreviousStudiesRepository(db, auth, testProject)
            val vm = WorkspaceViewModel(repo, aiService, testProject.userId, testProject.id)

            // Only 2 FULLTEXT_ANALYZED + 1 ABSTRACT_ANALYZED + 1 METADATA_ONLY (default N = 3)
            val studies = listOf(
                studyRecord("s1", "src1", "دراسة أولى", "2020", true, StudyAnalysisStatus.FULLTEXT_ANALYZED),
                studyRecord("s2", "src2", "دراسة ثانية", "2021", true, StudyAnalysisStatus.FULLTEXT_ANALYZED),
                studyRecord("s3", "src3", "دراسة ثالثة ملخص", "2022", true, StudyAnalysisStatus.ABSTRACT_ANALYZED),
                PreviousStudiesEngine.sanitizeStudyRecord(
                    studyRecord("s4", "src4", "دراسة رابعة وصفية", "2023", false, StudyAnalysisStatus.METADATA_ONLY)
                )
            )
            val passages = listOf(
                passageForSource("src1", "نص الدراسة الأولى حول التعاقد الإلكتروني"),
                passageForSource("src2", "نص الدراسة الثانية حول التوقيع الإلكتروني"),
                passageForSource("src3", "ملخص الدراسة الثالثة")
            )

            vm.requestResearchGapAnalysis(
                project = testProject,
                query = "التعاقد الإلكتروني وحماية المستهلك",
                overrideStudies = studies,
                overridePassages = passages
            )
            advanceUntilIdle()

            assertFalse("AI must NOT be called when fulltext analyzed count < N", aiWasCalled)
            val state = vm.gapAnalysisState.value
            assertTrue(state is AiActionState.Error)
            assertTrue((state as AiActionState.Error).message.contains("FULLTEXT_ANALYZED"))

            // UI also blocks button and displays gate banner
            composeRule.setContent {
                RasheedTheme {
                    PreviousStudiesModule(
                        project = testProject,
                        studies = studies,
                        sourceRecords = emptyList(),
                        indexedPassages = passages,
                        comparisonTable = PreviousStudiesEngine.buildComparisonTable(studies),
                        minGapStudies = 3,
                        gapAnalysisState = state,
                        isBusy = false,
                        onSaveStudy = {},
                        onDeleteStudy = {},
                        onUpdateComparisonConclusion = {},
                        onSetMinGapStudies = {},
                        onRunGapAnalysis = {},
                        onGoToSources = {}
                    )
                }
            }
            composeRule.onNodeWithTag("previous_studies_screen")
                .performScrollToNode(hasTestTag("gap_analysis_blocked_banner"))
            composeRule.onNodeWithTag("gap_analysis_blocked_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("previous_studies_screen")
                .performScrollToNode(hasTestTag("run_gap_analysis_button"))
            composeRule.onNodeWithTag("run_gap_analysis_button").assertIsNotEnabled()
        }

    // =========================================================================
    // Test 3: Gap analysis >= N FULLTEXT_ANALYZED enforces scope, NONE, HYPOTHESIS & scrubs absolute novelty
    // =========================================================================

    @Test
    fun `test 3 - gap analysis passes only FULLTEXT_ANALYZED passages, enforces databasesUsed NONE, HYPOTHESIS labels, and scrubs absolute novelty`() =
        runTest(testDispatcher) {
            var capturedPrompt = ""
            val aiService = FirebaseRasheedAiService(
                gapAnalysisInvoker = { prompt ->
                    capturedPrompt = prompt
                    """
                    {
                      "possibleGaps": [
                        {
                          "gapTitle": "أثر الذكاء الاصطناعي في إثبات التعاقد الإلكتروني",
                          "gapDescription": "This topic has never been studied and لم يسبق بحث هذا الموضوع في أطر العقود الذكية.",
                          "supportingStudyIds": ["s1", "s2", "s3"]
                        }
                      ]
                    }
                    """.trimIndent()
                }
            )
            val db = FirebaseFirestore.getInstance()
            val auth = FirebaseAuth.getInstance()
            val repo = FakePreviousStudiesRepository(db, auth, testProject)
            val vm = WorkspaceViewModel(repo, aiService, testProject.userId, testProject.id)

            val studies = listOf(
                studyRecord("s1", "src1", "التعاقد عن بعد", "2019", true, StudyAnalysisStatus.FULLTEXT_ANALYZED),
                studyRecord("s2", "src2", "التوقيع الإلكتروني في تونس", "2021", true, StudyAnalysisStatus.FULLTEXT_ANALYZED),
                studyRecord("s3", "src3", "حجية المراسلات الرقمية", "2023", true, StudyAnalysisStatus.FULLTEXT_ANALYZED),
                PreviousStudiesEngine.sanitizeStudyRecord(
                    studyRecord("s4_meta", "src4", "دراسة وصفية مستبعدة", "2024", false, StudyAnalysisStatus.METADATA_ONLY)
                ),
                studyRecord("s5_abs", "src5", "دراسة ملخص فقط مستبعدة", "2024", true, StudyAnalysisStatus.ABSTRACT_ANALYZED)
            )
            val passages = listOf(
                passageForSource("src1", "نص الدراسة المحللة بالكامل الأولى عن التعاقد عن بعد."),
                passageForSource("src2", "نص الدراسة المحللة بالكامل الثانية عن التوقيع الإلكتروني."),
                passageForSource("src3", "نص الدراسة المحللة بالكامل الثالثة عن المراسلات الرقمية."),
                passageForSource("src4", "SECRET_META_PASSAGE_MUST_NOT_LEAK"),
                passageForSource("src5", "SECRET_ABSTRACT_PASSAGE_MUST_NOT_LEAK")
            )

            vm.requestResearchGapAnalysis(
                project = testProject,
                query = "العقود الذكية والتوقيع الإلكتروني",
                overrideStudies = studies,
                overridePassages = passages
            )
            advanceUntilIdle()

            // Verify strict prompt isolation: only FULLTEXT_ANALYZED passages reached Gemini
            assertTrue(capturedPrompt.contains("src1"))
            assertTrue(capturedPrompt.contains("src2"))
            assertTrue(capturedPrompt.contains("src3"))
            assertFalse(capturedPrompt.contains("SECRET_META_PASSAGE_MUST_NOT_LEAK"))
            assertFalse(capturedPrompt.contains("SECRET_ABSTRACT_PASSAGE_MUST_NOT_LEAK"))

            val state = vm.gapAnalysisState.value
            assertTrue("Expected Success but got $state", state is AiActionState.Success)
            val result = (state as AiActionState.Success<GapAnalysisResult>).data

            assertEquals("NONE", result.databasesUsed)
            assertEquals(3, result.searchScope.size)
            assertTrue(result.keywordsUsed.isNotEmpty())
            assertTrue(
                result.limitations.contains("based only on the researcher's own source library, not a comprehensive external search")
            )
            assertEquals(1, result.possibleGaps.size)
            val gap = result.possibleGaps.first()
            assertEquals("HYPOTHESIS", gap.label)
            assertFalse(gap.gapDescription.contains("never been studied", ignoreCase = true))
            assertFalse(gap.gapDescription.contains("لم يسبق بحث هذا الموضوع"))
            assertTrue(gap.verificationAdvice.contains("verify against external databases"))

            // Also verify comparative table projection for researcher reading
            val table = PreviousStudiesEngine.buildComparisonTable(studies, "خلاصة الباحث المقارنة")
            assertEquals("2019 – 2024", table.yearRangeLabel)
            assertEquals(5, table.totalStudies)
            assertEquals(3, table.fullTextCount)
            assertEquals("خلاصة الباحث المقارنة", table.researcherConclusion)
            val metaRow = table.rows.first { it.studyId == "s4_meta" }
            assertFalse(metaRow.fullTextAvailable)
            assertTrue(metaRow.methodologyDisplay.contains("بيانات وصفية فقط"))
        }

    @Test
    @Ignore("requires real Firebase config")
    fun `live gemini gap analysis smoke test`() = runTest {
        val service = FirebaseRasheedAiService()
        val studies = listOf(
            studyRecord("s1", "src1", "دراسة 1", "2020", true, StudyAnalysisStatus.FULLTEXT_ANALYZED),
            studyRecord("s2", "src2", "دراسة 2", "2021", true, StudyAnalysisStatus.FULLTEXT_ANALYZED),
            studyRecord("s3", "src3", "دراسة 3", "2022", true, StudyAnalysisStatus.FULLTEXT_ANALYZED)
        )
        val passages = listOf(
            passageForSource("src1", "التعاقد الإلكتروني"),
            passageForSource("src2", "التوقيع الإلكتروني"),
            passageForSource("src3", "حماية المستهلك")
        )
        val res = service.analyzeResearchGaps(testProject, "التعاقد الإلكتروني", studies, passages)
        assertTrue(res.isSuccess)
    }
}
