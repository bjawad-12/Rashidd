package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.PlaceholderRasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AcademicIntegrityEngine
import com.example.domain.model.AcademicIssueType
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiDecision
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.AiInterventionType
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DocumentSection
import com.example.domain.model.FootnoteAnchorPosition
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.IntegrityCheckRecord
import com.example.domain.model.IntegrityIssue
import com.example.domain.model.IntegrityIssueType
import com.example.domain.model.IssueResolutionStatus
import com.example.domain.model.LanguageIssueType
import com.example.domain.model.OutlineNode
import com.example.domain.model.OwnershipQuestionAnswer
import com.example.domain.model.OwnershipTestRecord
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.ReviewTargetRef
import com.example.domain.model.RevisionActionType
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SimilarityCandidate
import com.example.domain.model.SimilarityClassification
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.SuggestionStatus
import com.example.ui.screens.AcademicIntegrityModule
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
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
class AcademicIntegrityAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakeIntegrityRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ) : ResearchRepository(db, auth) {
        val projectFlow = MutableStateFlow<ResearchProject?>(null)
        val outlineFlow = MutableStateFlow<List<OutlineNode>>(emptyList())
        val sectionsFlow = MutableStateFlow<List<DocumentSection>>(emptyList())
        val footnotesFlow = MutableStateFlow<List<FootnoteRecord>>(emptyList())
        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val passagesFlow = MutableStateFlow<List<SourcePassage>>(emptyList())
        val revisionsFlow = MutableStateFlow<List<RevisionEntry>>(emptyList())
        val aiLogsFlow = MutableStateFlow<List<AiInterventionLog>>(emptyList())
        val integrityChecksFlow = MutableStateFlow<List<IntegrityCheckRecord>>(emptyList())
        val integrityIssuesFlow = MutableStateFlow<List<IntegrityIssue>>(emptyList())
        val similarityCandidatesFlow = MutableStateFlow<List<SimilarityCandidate>>(emptyList())
        val ownershipTestsFlow = MutableStateFlow<List<OwnershipTestRecord>>(emptyList())

        val recordedDetailedAiLogs = mutableListOf<AiInterventionLog>()
        var updatedConfig: Triple<Double, List<String>, List<String>>? = null
        val savedOwnershipTests = mutableListOf<OwnershipTestRecord>()

        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> = projectFlow
        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> = outlineFlow
        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> = sectionsFlow
        override fun observeFootnotes(userId: String, projectId: String): Flow<List<FootnoteRecord>> = footnotesFlow
        override fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> = sourcesFlow
        override fun observeSourcePassages(
            userId: String,
            projectId: String,
            sourceId: String
        ): Flow<List<SourcePassage>> = passagesFlow
        override fun observeRevisions(userId: String, projectId: String): Flow<List<RevisionEntry>> = revisionsFlow
        override fun observeAiLogs(userId: String, projectId: String): Flow<List<AiInterventionLog>> = aiLogsFlow
        override fun observeIntegrityChecks(userId: String, projectId: String): Flow<List<IntegrityCheckRecord>> = integrityChecksFlow
        override fun observeIntegrityIssues(userId: String, projectId: String): Flow<List<IntegrityIssue>> = integrityIssuesFlow
        override fun observeSimilarityCandidates(userId: String, projectId: String): Flow<List<SimilarityCandidate>> = similarityCandidatesFlow
        override fun observeOwnershipTests(userId: String, projectId: String): Flow<List<OwnershipTestRecord>> = ownershipTestsFlow

        override suspend fun updateProjectSimilarityConfig(
            userId: String,
            projectId: String,
            similarityThreshold: Double,
            commonPhrases: List<String>,
            excludedSources: List<String>
        ): Result<Unit> {
            updatedConfig = Triple(similarityThreshold, commonPhrases, excludedSources)
            projectFlow.value = projectFlow.value?.copy(
                similarityThreshold = similarityThreshold,
                commonPhrases = commonPhrases,
                excludedSources = excludedSources
            )
            return Result.success(Unit)
        }

        override suspend fun saveIntegrityCheckResults(
            userId: String,
            projectId: String,
            check: IntegrityCheckRecord,
            issues: List<IntegrityIssue>,
            candidates: List<SimilarityCandidate>
        ): Result<String> {
            integrityChecksFlow.value = listOf(check) + integrityChecksFlow.value
            integrityIssuesFlow.value = issues
            similarityCandidatesFlow.value = candidates
            return Result.success(check.resolvedCheckId())
        }

        override suspend fun updateIntegrityIssueStatus(
            userId: String,
            projectId: String,
            issueId: String,
            status: IssueResolutionStatus
        ): Result<Unit> {
            integrityIssuesFlow.value = integrityIssuesFlow.value.map {
                if (it.resolvedIssueId() == issueId) it.copy(status = status.name) else it
            }
            return Result.success(Unit)
        }

        override suspend fun saveOwnershipTest(
            userId: String,
            projectId: String,
            record: OwnershipTestRecord
        ): Result<String> {
            val id = record.resolvedTestId().ifBlank { "own_${savedOwnershipTests.size + 1}" }
            val stored = record.copy(id = id, testId = id)
            savedOwnershipTests.add(stored)
            ownershipTestsFlow.value = listOf(stored) + ownershipTestsFlow.value.filterNot { it.resolvedTestId() == id }
            return Result.success(id)
        }

        override suspend fun deleteOwnershipTest(
            userId: String,
            projectId: String,
            testId: String
        ): Result<Unit> {
            ownershipTestsFlow.value = ownershipTestsFlow.value.filterNot { it.resolvedTestId() == testId }
            return Result.success(Unit)
        }

        override suspend fun logDetailedAiIntervention(
            userId: String,
            projectId: String,
            targetSectionId: String?,
            mode: AiAssistanceMode,
            interventionType: AiInterventionType,
            taskLabel: String,
            researcherInstruction: String,
            originalText: String,
            aiSuggestion: String,
            researcherEdit: String?,
            acceptedText: String?,
            rationale: String?,
            decision: AiDecision,
            modelName: String,
            logged: Boolean
        ): Result<String> {
            val logId = "log_det_${recordedDetailedAiLogs.size + 1}"
            val entry = AiInterventionLog(
                id = logId,
                interventionId = logId,
                userId = userId,
                projectId = projectId,
                sectionId = targetSectionId,
                targetSectionId = targetSectionId,
                assistanceMode = mode.name,
                interventionType = interventionType.name,
                taskLabel = taskLabel,
                researcherInstruction = researcherInstruction,
                originalText = originalText,
                suggestedText = acceptedText ?: aiSuggestion,
                aiSuggestion = aiSuggestion,
                researcherEdit = researcherEdit,
                acceptedText = acceptedText,
                rationale = rationale,
                decision = decision.name,
                modelName = modelName,
                logged = logged,
                timestamp = Timestamp.now()
            )
            recordedDetailedAiLogs.add(entry)
            aiLogsFlow.value = listOf(entry) + aiLogsFlow.value
            return Result.success(logId)
        }

        override suspend fun saveSectionWithRevision(
            userId: String,
            projectId: String,
            section: DocumentSection,
            newContent: String,
            actionType: RevisionActionType,
            changeReason: String
        ): Result<Unit> {
            val updated = section.copy(content = newContent)
            sectionsFlow.value = sectionsFlow.value.map { if (it.id == section.id) updated else it }
            revisionsFlow.value = listOf(
                RevisionEntry(
                    id = "rev_${revisionsFlow.value.size + 1}",
                    userId = userId,
                    projectId = projectId,
                    sectionId = section.id,
                    previousContent = section.content,
                    newContent = newContent,
                    actionType = actionType.name,
                    changeReason = changeReason,
                    createdAt = Timestamp.now()
                )
            ) + revisionsFlow.value
            return Result.success(Unit)
        }

        override suspend fun updateReviewSuggestionDecision(
            userId: String,
            projectId: String,
            suggestionId: String,
            status: SuggestionStatus,
            researcherEditedText: String?
        ): Result<Unit> {
            return Result.success(Unit)
        }

        override suspend fun acceptAdvisorySuggestionWithDecisionLog(
            userId: String,
            projectId: String,
            suggestion: ReviewSuggestion,
            editedText: String?
        ): Result<String> {
            val logId = "log_adv_${recordedDetailedAiLogs.size + 1}"
            val isEdited = !editedText.isNullOrBlank() && editedText != suggestion.proposedText
            val entry = AiInterventionLog(
                id = logId,
                interventionId = logId,
                userId = userId,
                projectId = projectId,
                sectionId = suggestion.targetRef.sectionId.takeIf { it.isNotBlank() },
                targetSectionId = suggestion.targetRef.sectionId.takeIf { it.isNotBlank() },
                assistanceMode = AiAssistanceMode.ANALYTICAL_ASSIST.name,
                interventionType = AiInterventionType.METHODOLOGY_REVIEW.name,
                taskLabel = "اعتماد توصية ${suggestion.dimensionEnum().labelAr}",
                researcherInstruction = suggestion.resolvedIssueLabelAr(),
                originalText = suggestion.originalText,
                suggestedText = editedText ?: suggestion.proposedText,
                aiSuggestion = suggestion.proposedText,
                researcherEdit = if (isEdited) editedText else null,
                acceptedText = editedText ?: suggestion.proposedText,
                rationale = suggestion.explanation,
                decision = if (isEdited) AiDecision.EDITED_ACCEPTED.name else AiDecision.ACCEPTED.name,
                modelName = "gemini-3.8-flash",
                logged = true,
                timestamp = Timestamp.now()
            )
            recordedDetailedAiLogs.add(entry)
            aiLogsFlow.value = listOf(entry) + aiLogsFlow.value
            return Result.success(logId)
        }
    }

    private val baseProject = ResearchProject(
        id = "proj_integrity_1",
        userId = "user_integrity_1",
        title = "الحماية القانونية للمعطيات الشخصية في الفضاء الرقمي التونسي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.LAW.name,
        language = ResearchLanguage.ARABIC.name,
        similarityThreshold = 0.65
    )

    private val completeSourceA = SourceRecord(
        id = "src_a",
        sourceId = "src_a",
        userId = "user_integrity_1",
        projectId = "proj_integrity_1",
        author = "محمد رضا جنيح",
        title = "القانون الدستوري والمؤسسات السياسية",
        publisher = "مركز النشر الجامعي",
        publicationYear = "2019",
        sourceType = SourceCategory.LEGAL_BOOK.name,
        verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
    )

    private val completeSourceB = SourceRecord(
        id = "src_b",
        sourceId = "src_b",
        userId = "user_integrity_1",
        projectId = "proj_integrity_1",
        author = "سليم اللغماني",
        title = "مدخل إلى دراسة القانون",
        publisher = "دار المتوسط",
        publicationYear = "2020",
        sourceType = SourceCategory.LEGAL_BOOK.name,
        verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
    )

    private val incompleteSourceC = SourceRecord(
        id = "src_incomplete",
        sourceId = "src_incomplete",
        userId = "user_integrity_1",
        projectId = "proj_integrity_1",
        author = "",
        title = "التعليق على مجلة الالتزامات والعقود",
        publicationYear = null,
        sourceType = SourceCategory.LEGAL_BOOK.name,
        verificationStatus = SourceVerificationStatus.PARTIALLY_VERIFIED.wireValue
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // -------------------------------------------------------------------------
    // Test 1: Citation inspection detects all 7 issue types as warnings only
    // -------------------------------------------------------------------------
    @Test
    fun `test1 - citation inspection detects all 7 issue types as warnings only`() {
        val passageForQuoteAndParaphrase = SourcePassage(
            id = "pas_1",
            passageId = "pas_1",
            sourceId = "src_a",
            documentTitle = completeSourceA.title,
            pageNumber = 112L,
            text = "إن حماية المعطيات الشخصية تقتضي الحصول على الموافقة الصريحة والمسبقة من صاحب المعطى قبل كل معالجة إلكترونية."
        )

        val sec1 = DocumentSection(
            id = "sec_1",
            projectId = baseProject.id,
            title = "المبحث الأول: الإطار المفاهيمي",
            content = buildString {
                // Para 0: Direct quotation matching passage WITHOUT footnote -> QUOTATION_WITHOUT_CITATION
                append("«إن حماية المعطيات الشخصية تقتضي الحصول على الموافقة الصريحة والمسبقة من صاحب المعطى» دون توثيق.\n")
                // Para 1: Paraphrase too close WITHOUT quotation marks or footnote -> PARAPHRASE_TOO_CLOSE
                append("إن حماية المعطيات الشخصية تقتضي الحصول على الموافقة الصريحة والمسبقة من صاحب المعطى قبل أي معالجة إلكترونية حديثة.\n")
                // Para 2: Factual claim with year/percentage and NO footnote or researcher analysis marker -> CLAIM_WITHOUT_EVIDENCE
                append("بلغت نسبة المعالجات الرقمية المخالفة لقواعد الشفافية 45% خلال سنة 2022 في القطاع الخاص.\n")
                // Para 3: Researcher explicit analysis claim -> should NOT trigger CLAIM_WITHOUT_EVIDENCE
                append("يرى الباحث أن تطور التشريع التونسي في سنة 2023 يعزز الضمانات الدستورية.\n")
                // Para 4: Claim attributed to src_a -> paired with sec2 Para 0 attributed to src_b -> INCONSISTENT_ATTRIBUTION
                append("يقوم مبدأ تناسب العقوبة مع خطورة الجريمة المعلوماتية على التوازن بين ردع الجاني وضمان حرية التعبير الرقمية [[fn:fn_attr_a]].\n")
                // Para 5: Footnotes with missing source, missing page, incomplete bibliography
                append("تستند الدراسة في هذه الجزئية إلى مراجع أولية[[fn:fn_deleted_src]] وأخرى إجرائية[[fn:fn_no_page]] ومكملة[[fn:fn_incomplete_src]].")
            }
        )

        val sec2 = DocumentSection(
            id = "sec_2",
            projectId = baseProject.id,
            title = "المبحث الثاني: التطبيقات القضائية",
            content = "يرتكز مبدأ تناسب العقوبة مع خطورة الجريمة المعلوماتية على التوازن بين ردع الجاني وضمان حرية التعبير الرقمية [[fn:fn_attr_b]]."
        )

        val footnotes = listOf(
            FootnoteRecord(
                id = "fn_attr_a",
                footnoteId = "fn_attr_a",
                sectionId = "sec_1",
                anchorPosition = FootnoteAnchorPosition(4, 90, 0),
                sourceId = completeSourceA.id,
                citedPage = 44L,
                footnoteText = "جنيح، القانون الدستوري، ص 44."
            ),
            FootnoteRecord(
                id = "fn_deleted_src",
                footnoteId = "fn_deleted_src",
                sectionId = "sec_1",
                anchorPosition = FootnoteAnchorPosition(5, 30, 1),
                sourceId = "src_does_not_exist",
                citedPage = 15L,
                footnoteText = "مرجع محذوف، ص 15."
            ),
            FootnoteRecord(
                id = "fn_no_page",
                footnoteId = "fn_no_page",
                sectionId = "sec_1",
                anchorPosition = FootnoteAnchorPosition(5, 65, 2),
                sourceId = completeSourceA.id,
                citedPage = null,
                footnoteText = "جنيح، القانون الدستوري."
            ),
            FootnoteRecord(
                id = "fn_incomplete_src",
                footnoteId = "fn_incomplete_src",
                sectionId = "sec_1",
                anchorPosition = FootnoteAnchorPosition(5, 95, 3),
                sourceId = incompleteSourceC.id,
                citedPage = 78L,
                footnoteText = "التعليق على مجلة الالتزامات، ص 78."
            ),
            FootnoteRecord(
                id = "fn_attr_b",
                footnoteId = "fn_attr_b",
                sectionId = "sec_2",
                anchorPosition = FootnoteAnchorPosition(0, 90, 0),
                sourceId = completeSourceB.id,
                citedPage = 89L,
                footnoteText = "اللغماني، مدخل إلى دراسة القانون، ص 89."
            )
        )

        val issues = AcademicIntegrityEngine.inspectCitations(
            project = baseProject,
            sections = listOf(sec1, sec2),
            footnotes = footnotes,
            sources = listOf(completeSourceA, completeSourceB, incompleteSourceC),
            passages = listOf(passageForQuoteAndParaphrase)
        )

        val detectedTypes = issues.map { it.issueTypeEnum() }.toSet()
        assertEquals(
            "All 7 citation integrity warning types must be detected",
            IntegrityIssueType.entries.toSet(),
            detectedTypes
        )
        assertTrue(
            "All citation inspection issues must be warningOnly = true",
            issues.all { it.warningOnly }
        )
        // Researcher's own explicitly labeled analysis should NOT be flagged as CLAIM_WITHOUT_EVIDENCE
        assertFalse(
            issues.any {
                it.issueTypeEnum() == IntegrityIssueType.CLAIM_WITHOUT_EVIDENCE &&
                    (it.excerpt?.contains("يرى الباحث") == true)
            }
        )
    }

    // -------------------------------------------------------------------------
    // Test 2: Citation inspection never modifies manuscript text
    // -------------------------------------------------------------------------
    @Test
    fun `test2 - citation inspection does not modify manuscript text`() = runTest {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakeIntegrityRepository(db, auth)

        val originalContent = "«نص مقتبس حرفياً من المرجع القانوني دون هامش» وقد بلغت النسبة 72% في سنة 2021."
        val sec = DocumentSection(
            id = "sec_immutable",
            userId = baseProject.userId,
            projectId = baseProject.id,
            title = "المبحث الثابت",
            content = originalContent
        )
        repo.projectFlow.value = baseProject
        repo.sectionsFlow.value = listOf(sec)
        repo.sourcesFlow.value = listOf(completeSourceA)

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = PlaceholderRasheedAiService(),
            currentUserId = baseProject.userId,
            projectId = baseProject.id,
            savedStateHandle = SavedStateHandle()
        )
        val collectJob = launch {
            launch { vm.sectionsState.collect() }
            launch { vm.activeIntegrityIssues.collect() }
        }
        advanceUntilIdle()

        vm.updateSectionDraft(sec.id, originalContent)
        vm.runCitationInspection(
            sectionsOverride = listOf(sec),
            footnotesOverride = emptyList(),
            sourcesOverride = listOf(completeSourceA),
            passagesOverride = emptyList()
        )
        advanceUntilIdle()

        assertTrue("Issues should be surfaced", vm.activeIntegrityIssues.value.isNotEmpty())
        assertEquals("Section content in repo must remain untouched", originalContent, repo.sectionsFlow.value.first().content)
        assertEquals("Unsaved section draft must remain untouched", originalContent, vm.unsavedSectionDrafts.value[sec.id])
        collectJob.cancel()
    }

    // -------------------------------------------------------------------------
    // Test 3: Similarity detection scores normalized Arabic overlap accurately
    // -------------------------------------------------------------------------
    @Test
    fun `test3 - similarity detection scores normalized Arabic overlap accurately`() {
        val passage = SourcePassage(
            id = "pas_norm",
            passageId = "pas_norm",
            sourceId = completeSourceA.id,
            documentTitle = completeSourceA.title,
            pageNumber = 55L,
            text = "إنّ المسؤولية المدنية تترتب على الإخلال بالتزام تعاقدي أو واجب قانوني عام في الإدارة العمومية."
        )
        // Manuscript has different tashkeel + hamza variations (أ/إ -> ا, ة -> ه)
        val section = DocumentSection(
            id = "sec_norm",
            projectId = baseProject.id,
            title = "المسؤولية المدنية",
            content = "ان المسووليه المدنيه تترتب على الاخلال بالتزام تعاقدى او واجب قانونى عام في الاداره العموميه."
        )

        val candidates = AcademicIntegrityEngine.detectSimilarity(
            project = baseProject.copy(similarityThreshold = 0.65),
            sections = listOf(section),
            footnotes = emptyList(),
            passages = listOf(passage)
        )

        assertEquals(1, candidates.size)
        val candidate = candidates.first()
        assertEquals("pas_norm", candidate.sourcePassageId)
        assertTrue("Normalized Arabic match should score >= 0.85, got ${candidate.similarityScore}", candidate.similarityScore >= 0.85)
        assertTrue("Overlap length must be positive", candidate.overlapLength > 20L)
        assertEquals("sec_norm", candidate.manuscriptParagraphRef.sectionId)
        assertEquals(0L, candidate.manuscriptParagraphRef.paragraphIndex)
        assertTrue(candidate.manuscriptParagraphRef.charEnd > candidate.manuscriptParagraphRef.charStart)
    }

    // -------------------------------------------------------------------------
    // Test 4: Threshold configuration (0.85 excludes ~0.70 match; 0.65 includes)
    // -------------------------------------------------------------------------
    @Test
    fun `test4 - similarity threshold configuration excludes 0_70 match at 0_85 and includes at 0_65`() = runTest {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakeIntegrityRepository(db, auth)

        // 10 distinct primary tokens in passage, 7 shared (~0.70 overlap)
        val passage = SourcePassage(
            id = "pas_thresh",
            passageId = "pas_thresh",
            sourceId = completeSourceA.id,
            documentTitle = completeSourceA.title,
            pageNumber = 22L,
            text = "الرقابة القضائية على أعمال الإدارة العمومية تضمن حماية الحقوق والحريات الدستورية الأساسية للمواطن."
        )
        val section = DocumentSection(
            id = "sec_thresh",
            projectId = baseProject.id,
            title = "الرقابة القضائية",
            content = "الرقابة القضائية على أعمال الإدارة العمومية تضمن حماية الحقوق الفردية داخل النظام التشريعي المعاصر وتحد من التعسف الإداري."
        )

        val atDefault = AcademicIntegrityEngine.detectSimilarity(
            project = baseProject.copy(similarityThreshold = 0.65),
            sections = listOf(section),
            footnotes = emptyList(),
            passages = listOf(passage)
        )
        assertEquals(1, atDefault.size)
        val score = atDefault.first().similarityScore
        assertTrue("Expected moderate similarity ~0.65..0.82, was $score", score in 0.65..0.84)

        val atStrict = AcademicIntegrityEngine.detectSimilarity(
            project = baseProject.copy(similarityThreshold = 0.85),
            sections = listOf(section),
            footnotes = emptyList(),
            passages = listOf(passage)
        )
        assertTrue("Threshold 0.85 must exclude ~$score match", atStrict.isEmpty())

        // Verify WorkspaceViewModel wiring persists config and applies threshold dynamically
        repo.projectFlow.value = baseProject
        repo.sectionsFlow.value = listOf(section)
        repo.passagesFlow.value = listOf(passage)

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = PlaceholderRasheedAiService(),
            currentUserId = baseProject.userId,
            projectId = baseProject.id,
            savedStateHandle = SavedStateHandle()
        )
        val job = launch { vm.activeSimilarityCandidates.collect() }
        advanceUntilIdle()

        vm.updateSimilarityConfiguration(0.85, emptyList(), emptyList())
        advanceUntilIdle()
        vm.runSimilarityDetection(sectionsOverride = listOf(section), passagesOverride = listOf(passage))
        advanceUntilIdle()
        assertTrue(vm.activeSimilarityCandidates.value.isEmpty())
        assertEquals(0.85, repo.updatedConfig?.first ?: 0.0, 0.001)

        vm.updateSimilarityConfiguration(0.65, emptyList(), emptyList())
        advanceUntilIdle()
        vm.runSimilarityDetection(sectionsOverride = listOf(section), passagesOverride = listOf(passage))
        advanceUntilIdle()
        assertEquals(1, vm.activeSimilarityCandidates.value.size)
        job.cancel()
    }

    // -------------------------------------------------------------------------
    // Test 5: Similarity classification distinguishes all 5 types
    // -------------------------------------------------------------------------
    @Test
    fun `test5 - similarity classification distinguishes all 5 types`() {
        val pQuote = SourcePassage(
            id = "pas_quote",
            passageId = "pas_quote",
            sourceId = "src_a",
            documentTitle = "مصدر الاقتباس",
            pageNumber = 10L,
            text = "حرية التعاقد تقوم على سلطان الإرادة واحترام الشروط المتفق عليها قانوناً."
        )
        val pProper = SourcePassage(
            id = "pas_proper",
            passageId = "pas_proper",
            sourceId = "src_a",
            documentTitle = "مصدر الإحالة",
            pageNumber = 20L,
            text = "الالتزام التعاقدي يستوجب تنفيذ العقود بحسن نية وفق المقاصد التشريعية والأعراف الجارية."
        )
        val pSuspicious = SourcePassage(
            id = "pas_susp",
            passageId = "pas_susp",
            sourceId = "src_a",
            documentTitle = "مصدر التقارب",
            pageNumber = 30L,
            text = "السلطة التقديرية للقاضي الإداري تخضع لرقابة المشروعية والتناسب في القرارات الفردية."
        )
        val pVerbatim = SourcePassage(
            id = "pas_verb",
            passageId = "pas_verb",
            sourceId = "src_b",
            documentTitle = "مصدر التطابق",
            pageNumber = 40L,
            text = "تنشأ المسؤولية التقصيرية كلما تسبب الفعل الضار في إلحاق أذى مادي أو معنوي بالغير."
        )
        val pCommon = SourcePassage(
            id = "pas_common",
            passageId = "pas_common",
            sourceId = "src_b",
            documentTitle = "مصدر اصطلاحي",
            pageNumber = 50L,
            text = "العقد شريعة المتعاقدين ولا يجوز نقضه."
        )

        val sec = DocumentSection(
            id = "sec_class",
            projectId = baseProject.id,
            title = "تصنيف التقارب",
            content = buildString {
                // Para 0: Explicit quotation marks -> LEGITIMATE_QUOTE
                append("«حرية التعاقد تقوم على سلطان الإرادة واحترام الشروط المتفق عليها قانوناً»[[fn:fn_q]].\n")
                // Para 1: Paraphrase with footnote to exact source (no quotes) -> PROPER_PARAPHRASE
                append("يفرض الالتزام التعاقدي على الأطراف حسن تنفيذ العقود والوفاء وفق المقاصد التشريعية والأعراف المعمول بها[[fn:fn_p]].\n")
                // Para 2: Moderate overlap (0.65..0.84, <5 consecutive words) without footnote -> SUSPICIOUS_PARAPHRASE
                append("السلطة التقديرية داخل القضاء الإداري تخضع دائماً لرقابة المشروعية عند فحص القرارات الفردية المختصة.\n")
                // Para 3: Verbatim 5+ consecutive words without footnote or quotes -> VERBATIM_UNCITED
                append("تنشأ المسؤولية التقصيرية كلما تسبب الفعل الضار في إلحاق أذى مادي بالمتضرر.\n")
                // Para 4: Known common legal maxim -> COMMON_PHRASE
                append("العقد شريعة المتعاقدين ولا يجوز نقضه إلا باتفاق الطرفين.")
            }
        )

        val footnotes = listOf(
            FootnoteRecord(
                id = "fn_q",
                footnoteId = "fn_q",
                sectionId = sec.id,
                anchorPosition = FootnoteAnchorPosition(0, 40, 0),
                sourceId = "src_a",
                citedPage = 10L
            ),
            FootnoteRecord(
                id = "fn_p",
                footnoteId = "fn_p",
                sectionId = sec.id,
                anchorPosition = FootnoteAnchorPosition(1, 50, 1),
                sourceId = "src_a",
                citedPage = 20L
            )
        )

        val candidates = AcademicIntegrityEngine.detectSimilarity(
            project = baseProject.copy(similarityThreshold = 0.65),
            sections = listOf(sec),
            footnotes = footnotes,
            passages = listOf(pQuote, pProper, pSuspicious, pVerbatim, pCommon)
        )

        val byPassage = candidates.associateBy { it.sourcePassageId }
        assertEquals(SimilarityClassification.LEGITIMATE_QUOTE, byPassage["pas_quote"]?.classificationEnum())
        assertEquals(SimilarityClassification.PROPER_PARAPHRASE, byPassage["pas_proper"]?.classificationEnum())
        assertEquals(SimilarityClassification.SUSPICIOUS_PARAPHRASE, byPassage["pas_susp"]?.classificationEnum())
        assertEquals(SimilarityClassification.VERBATIM_UNCITED, byPassage["pas_verb"]?.classificationEnum())
        assertEquals(SimilarityClassification.COMMON_PHRASE, byPassage["pas_common"]?.classificationEnum())
    }

    // -------------------------------------------------------------------------
    // Test 6: Common phrases & excluded sources work as expected
    // -------------------------------------------------------------------------
    @Test
    fun `test6 - custom commonPhrases and excludedSources filter candidates properly`() {
        val customIdiom = "مبدأ استمرارية المرفق العام بانتظام واضطراد"
        val passageCommon = SourcePassage(
            id = "pas_custom_idiom",
            passageId = "pas_custom_idiom",
            sourceId = "src_a",
            documentTitle = completeSourceA.title,
            pageNumber = 33L,
            text = "$customIdiom في القانون الإداري التونسي."
        )
        val passageExcluded = SourcePassage(
            id = "pas_excluded",
            passageId = "pas_excluded",
            sourceId = "src_excluded",
            documentTitle = "كتاب مستبعد مؤقتاً",
            pageNumber = 99L,
            text = "التحكيم التجاري الدولي يمثل آلية مرنة لفض نزاعات الاستثمار الأجنبي المباشر."
        )

        val section = DocumentSection(
            id = "sec_filters",
            projectId = baseProject.id,
            title = "اختبار الاستثناءات",
            content = buildString {
                append("$customIdiom يقتضي عدم توقف الخدمات الأساسية.\n")
                append("التحكيم التجاري الدولي يمثل آلية مرنة لفض نزاعات الاستثمار الأجنبي المباشر.")
            }
        )

        val configuredProject = baseProject.copy(
            commonPhrases = listOf(customIdiom),
            excludedSources = listOf("src_excluded")
        )

        val candidates = AcademicIntegrityEngine.detectSimilarity(
            project = configuredProject,
            sections = listOf(section),
            footnotes = emptyList(),
            passages = listOf(passageCommon, passageExcluded)
        )

        assertFalse(
            "Excluded source passages must not appear in candidates",
            candidates.any { it.sourceId == "src_excluded" }
        )
        val idiomCandidate = candidates.firstOrNull { it.sourcePassageId == "pas_custom_idiom" }
        assertNotNull(idiomCandidate)
        assertEquals(SimilarityClassification.COMMON_PHRASE, idiomCandidate?.classificationEnum())

        // Citation inspection should NOT emit PARAPHRASE_TOO_CLOSE for COMMON_PHRASE
        val issues = AcademicIntegrityEngine.inspectCitations(
            project = configuredProject,
            sections = listOf(section),
            footnotes = emptyList(),
            sources = listOf(completeSourceA),
            passages = listOf(passageCommon, passageExcluded)
        )
        assertFalse(
            issues.any {
                it.issueTypeEnum() == IntegrityIssueType.PARAPHRASE_TOO_CLOSE &&
                    it.passageId == "pas_custom_idiom"
            }
        )
    }

    // -------------------------------------------------------------------------
    // Test 7: Side-by-side comparison ("تحقق") displays manuscript & source
    // -------------------------------------------------------------------------
    @Test
    fun `test7 - side by side comparison opens dialog with manuscript and source excerpts`() {
        val candidate = SimilarityCandidate(
            id = "cand_ui_1",
            candidateId = "cand_ui_1",
            userId = baseProject.userId,
            projectId = baseProject.id,
            manuscriptParagraphRef = com.example.domain.model.ManuscriptParagraphRef(
                sectionId = "sec_ui",
                sectionTitle = "المبحث المقارن",
                paragraphIndex = 0L,
                charStart = 0L,
                charEnd = 82L
            ),
            manuscriptExcerpt = "النص البحثي: يجب احترام مبدأ الشرعية الجزائية في التجريم والعقاب.",
            sourcePassageId = "pas_ui_1",
            sourceId = completeSourceA.id,
            sourceTitle = completeSourceA.title,
            sourcePageNumber = 145L,
            sourceExcerpt = "النص المصدري الأصلي: يفرض مبدأ الشرعية الجزائية أن لا جريمة إلا بنص تشريعي صريح.",
            similarityScore = 0.78,
            overlapLength = 54L,
            classification = SimilarityClassification.SUSPICIOUS_PARAPHRASE.name
        )

        composeRule.setContent {
            RasheedTheme {
                var selected by remember { mutableStateOf<SimilarityCandidate?>(null) }
                AcademicIntegrityModule(
                    project = baseProject,
                    sections = emptyList(),
                    sources = listOf(completeSourceA),
                    checks = emptyList(),
                    issues = emptyList(),
                    similarityCandidates = listOf(candidate),
                    aiLogs = emptyList(),
                    revisions = emptyList(),
                    ownershipTests = emptyList(),
                    integrityReport = null,
                    selectedCandidateForComparison = selected,
                    isRunningCheck = false,
                    isBusy = false,
                    onRunCitationInspection = {},
                    onRunSimilarityDetection = {},
                    onRunFullAudit = {},
                    onUpdateSimilarityConfig = { _, _, _ -> },
                    onUpdateIssueStatus = { _, _ -> },
                    onSelectCandidateForCompare = { selected = it },
                    onSaveOwnershipTest = { _, _, _, _ -> },
                    onDeleteOwnershipTest = {},
                    onGenerateReport = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("integrity_tab_similarity").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("similarity_verify_btn_cand_ui_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("similarity_compare_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("compare_manuscript_box").assertIsDisplayed()
        composeRule.onNodeWithTag("compare_source_box").assertIsDisplayed()
        composeRule.onNode(
            hasParent(hasTestTag("compare_manuscript_box")) and hasText(candidate.manuscriptExcerpt, substring = true)
        ).assertIsDisplayed()
        composeRule.onNode(
            hasParent(hasTestTag("compare_source_box")) and hasText(candidate.sourceExcerpt, substring = true)
        ).assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // Test 8: Ownership test stores Q&A with NO grading and exact disclaimer
    // -------------------------------------------------------------------------
    @Test
    fun `test8 - ownership test stores all 6 QAs without grade and preserves disclaimer`() = runTest {
        assertEquals(6, AcademicIntegrityEngine.OWNERSHIP_QUESTIONS.size)

        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakeIntegrityRepository(db, auth)
        repo.projectFlow.value = baseProject

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = PlaceholderRasheedAiService(),
            currentUserId = baseProject.userId,
            projectId = baseProject.id,
            savedStateHandle = SavedStateHandle()
        )
        val job = launch { vm.activeOwnershipTests.collect() }
        advanceUntilIdle()

        val answers = AcademicIntegrityEngine.OWNERSHIP_QUESTIONS.mapIndexed { idx, q ->
            OwnershipQuestionAnswer(
                questionIndex = idx,
                questionAr = q,
                answer = "إجابة علمية رصينة رقم ${idx + 1} تشرح منهجية البحث ومصادره."
            )
        }
        vm.saveOwnershipTestAnswers(
            sectionId = "sec_1",
            sectionTitle = "المبحث الأول",
            answers = answers
        )
        advanceUntilIdle()

        val saved = vm.activeOwnershipTests.value.firstOrNull()
        assertNotNull(saved)
        assertEquals(6, saved?.questionsAndAnswers?.size)
        assertEquals(6, saved?.answeredCount())
        assertEquals(
            AcademicIntegrityEngine.OWNERSHIP_TEST_DISCLAIMER,
            saved?.disclaimerAr
        )
        // Verify model has no grade/score/passFail fields
        val fieldNames = OwnershipTestRecord::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(fieldNames.any { it.contains("grade") || it.contains("score") || it.contains("pass") || it.contains("authorship") })
        job.cancel()

        // Also check UI tab renders exact Arabic disclaimer
        composeRule.setContent {
            RasheedTheme {
                AcademicIntegrityModule(
                    project = baseProject,
                    sections = listOf(DocumentSection(id = "sec_1", title = "المبحث الأول")),
                    sources = emptyList(),
                    checks = emptyList(),
                    issues = emptyList(),
                    similarityCandidates = emptyList(),
                    aiLogs = emptyList(),
                    revisions = emptyList(),
                    ownershipTests = listOfNotNull(saved),
                    integrityReport = null,
                    selectedCandidateForComparison = null,
                    isRunningCheck = false,
                    isBusy = false,
                    onRunCitationInspection = {},
                    onRunSimilarityDetection = {},
                    onRunFullAudit = {},
                    onUpdateSimilarityConfig = { _, _, _ -> },
                    onUpdateIssueStatus = { _, _ -> },
                    onSelectCandidateForCompare = {},
                    onSaveOwnershipTest = { _, _, _, _ -> },
                    onDeleteOwnershipTest = {},
                    onGenerateReport = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("integrity_tab_ownership_test").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ownership_test_disclaimer").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText(AcademicIntegrityEngine.OWNERSHIP_TEST_DISCLAIMER, substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        )
    }

    // -------------------------------------------------------------------------
    // Test 9: AI intervention history records all fields & displays read-only
    // -------------------------------------------------------------------------
    @Test
    fun `test9 - AI intervention log captures all fields and UI displays read-only cards`() {
        val ts = Timestamp.now()
        val fullLog = AiInterventionLog(
            id = "log_full_1",
            interventionId = "log_full_1",
            userId = baseProject.userId,
            projectId = baseProject.id,
            sectionId = "sec_1",
            targetSectionId = "sec_1",
            assistanceMode = AiAssistanceMode.EDITORIAL_ASSIST.name,
            interventionType = AiInterventionType.LANGUAGE_REVIEW.name,
            taskLabel = "مراجعة لغوية للفقرة الأولى",
            researcherInstruction = "تصحيح علامات الترقيم وتقويم السبك",
            originalText = "إن القانون يحمى الحقوق الأساسية",
            suggestedText = "إن القانون يحمي الحقوق الأساسية للباحث",
            aiSuggestion = "إن القانون يحمي الحقوق الأساسية.",
            researcherEdit = "إن القانون يحمي الحقوق الأساسية للباحث",
            acceptedText = "إن القانون يحمي الحقوق الأساسية للباحث",
            decision = AiDecision.EDITED_ACCEPTED.name,
            modelName = "gemini-3.8-flash",
            logged = true,
            timestamp = ts
        )

        assertEquals("log_full_1", fullLog.resolvedInterventionId())
        assertEquals("sec_1", fullLog.resolvedTargetSectionId())
        assertEquals(AiInterventionType.LANGUAGE_REVIEW, fullLog.interventionTypeEnum())
        assertEquals("تصحيح علامات الترقيم وتقويم السبك", fullLog.resolvedInstruction())
        assertEquals("إن القانون يحمي الحقوق الأساسية.", fullLog.resolvedAiSuggestion())
        assertEquals("إن القانون يحمي الحقوق الأساسية للباحث", fullLog.researcherEdit)
        assertEquals("إن القانون يحمي الحقوق الأساسية للباحث", fullLog.acceptedText)
        assertEquals(AiDecision.EDITED_ACCEPTED, fullLog.decisionEnum())
        assertEquals("gemini-3.8-flash", fullLog.modelName)
        assertTrue(fullLog.logged)
        assertNotNull(fullLog.resolvedTimestamp())

        composeRule.setContent {
            RasheedTheme {
                AcademicIntegrityModule(
                    project = baseProject,
                    sections = emptyList(),
                    sources = emptyList(),
                    checks = emptyList(),
                    issues = emptyList(),
                    similarityCandidates = emptyList(),
                    aiLogs = listOf(fullLog),
                    revisions = emptyList(),
                    ownershipTests = emptyList(),
                    integrityReport = null,
                    selectedCandidateForComparison = null,
                    isRunningCheck = false,
                    isBusy = false,
                    onRunCitationInspection = {},
                    onRunSimilarityDetection = {},
                    onRunFullAudit = {},
                    onUpdateSimilarityConfig = { _, _, _ -> },
                    onUpdateIssueStatus = { _, _ -> },
                    onSelectCandidateForCompare = {},
                    onSaveOwnershipTest = { _, _, _, _ -> },
                    onDeleteOwnershipTest = {},
                    onGenerateReport = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("integrity_tab_ai_logs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("integrity_ai_logs_readonly_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_log_readonly_card_log_full_1").assertIsDisplayed()
        composeRule.onNodeWithText("مراجعة لغوية للفقرة الأولى", substring = true).assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText(AiDecision.EDITED_ACCEPTED.labelAr, substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        )
        composeRule.onNodeWithText("حذف").assertDoesNotExist()
        composeRule.onNodeWithText("تعديل السجل").assertDoesNotExist()
    }

    // -------------------------------------------------------------------------
    // Test 10: Prompt 8 suggestions & Prompt 4 analysis log automatically to ai_logs
    // -------------------------------------------------------------------------
    @Test
    fun `test10 - accepting Prompt 8 suggestion logs entry in activeAiLogs`() = runTest {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakeIntegrityRepository(db, auth)

        val section = DocumentSection(
            id = "sec_p8",
            userId = baseProject.userId,
            projectId = baseProject.id,
            title = "مبحث المنهجية",
            content = "سوف نقوم بتحليل النصوص القانونية في هذا الفصل."
        )
        repo.projectFlow.value = baseProject
        repo.sectionsFlow.value = listOf(section)

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = PlaceholderRasheedAiService(),
            currentUserId = baseProject.userId,
            projectId = baseProject.id,
            savedStateHandle = SavedStateHandle()
        )
        val job = launch { vm.activeAiLogs.collect() }
        advanceUntilIdle()

        val advisorySuggestion = ReviewSuggestion(
            id = "sug_adv_1",
            suggestionId = "sug_adv_1",
            sessionId = "sess_adv_1",
            userId = baseProject.userId,
            projectId = baseProject.id,
            dimension = ReviewDimension.METHODOLOGY.name,
            issueType = AcademicIssueType.METHOD_MISSING.name,
            targetRef = ReviewTargetRef(sectionId = section.id, paragraphIndex = 0L),
            originalText = "سوف نقوم بتحليل النصوص",
            proposedText = "يعتمد الباحث المنهج التحليلي الاستقرائي في دراسة النصوص",
            explanation = "ينبغي تعليل اختيار المنهج",
            status = SuggestionStatus.PENDING.name
        )

        vm.acceptAcademicAdvisorySuggestion(
            suggestion = advisorySuggestion,
            editedText = "يعتمد الباحث المنهج التحليلي النقدي في دراسة النصوص"
        )
        advanceUntilIdle()

        val langSuggestion = ReviewSuggestion(
            id = "sug_lang_1",
            suggestionId = "sug_lang_1",
            sessionId = "sess_lang_1",
            userId = baseProject.userId,
            projectId = baseProject.id,
            dimension = ReviewDimension.LANGUAGE.name,
            issueType = LanguageIssueType.GRAMMAR.name,
            targetRef = ReviewTargetRef(sectionId = section.id, paragraphIndex = 0L, startOffset = 0L, endOffset = 24L),
            originalText = "سوف نقوم بتحليل النصوص",
            proposedText = "نتناول تحليل النصوص",
            explanation = "أسلوب أكاديمي مباشر",
            status = SuggestionStatus.PENDING.name
        )
        vm.applyLanguageSuggestion(suggestion = langSuggestion, section = section)
        advanceUntilIdle()

        val logs = vm.activeAiLogs.value
        assertTrue("Expected at least 2 logged AI interventions, got ${logs.size}", logs.size >= 2)
        val advLog = logs.firstOrNull { it.interventionTypeEnum() == AiInterventionType.METHODOLOGY_REVIEW }
        assertNotNull(advLog)
        assertTrue(advLog?.logged == true)
        assertEquals(AiDecision.EDITED_ACCEPTED, advLog?.decisionEnum())
        assertEquals("يعتمد الباحث المنهج التحليلي النقدي في دراسة النصوص", advLog?.acceptedText)

        val langLog = logs.firstOrNull { it.interventionTypeEnum() == AiInterventionType.LANGUAGE_REVIEW }
        assertNotNull(langLog)
        assertTrue(langLog?.logged == true)
        assertEquals(AiDecision.ACCEPTED, langLog?.decisionEnum())
        assertEquals("نتناول تحليل النصوص", langLog?.acceptedText)

        job.cancel()
    }

    // -------------------------------------------------------------------------
    // Test 11: Integrity report compiles all 5 sections + mandatory disclaimer
    // -------------------------------------------------------------------------
    @Test
    fun `test11 - integrity report contains all 5 sections and exact mandatory disclaimer`() {
        val passage = SourcePassage(
            id = "pas_rpt",
            passageId = "pas_rpt",
            sourceId = completeSourceA.id,
            documentTitle = completeSourceA.title,
            pageNumber = 61L,
            text = "تلتزم الدولة بحماية الحياة الخاصة والمعطيات الشخصية للأفراد وفق القانون الأساسي."
        )
        val section = DocumentSection(
            id = "sec_rpt",
            projectId = baseProject.id,
            title = "مبحث التقرير",
            content = "تلتزم الدولة بحماية الحياة الخاصة والمعطيات الشخصية للأفراد وفق القانون الأساسي سنة 2018."
        )
        val aiLog = AiInterventionLog(
            id = "log_rpt_1",
            interventionId = "log_rpt_1",
            interventionType = AiInterventionType.STYLE_REVIEW.name,
            decision = AiDecision.ACCEPTED.name,
            aiSuggestion = "صياغة محسنة",
            acceptedText = "صياغة محسنة",
            logged = true
        )
        val revision = RevisionEntry(
            id = "rev_rpt_1",
            sectionId = section.id,
            actionType = RevisionActionType.MANUAL.name,
            changeReason = "تعديل الباحث"
        )
        val ownership = OwnershipTestRecord(
            id = "own_rpt_1",
            testId = "own_rpt_1",
            sectionId = section.id,
            sectionTitle = section.title,
            questionsAndAnswers = AcademicIntegrityEngine.buildDefaultOwnershipQuestions()
        )

        val report = AcademicIntegrityEngine.generateIntegrityReport(
            project = baseProject,
            sections = listOf(section),
            footnotes = emptyList(),
            sources = listOf(completeSourceA),
            passages = listOf(passage),
            aiLogs = listOf(aiLog),
            revisions = listOf(revision),
            ownershipTests = listOf(ownership)
        )

        assertTrue("Report must contain citationIssues", report.citationIssues.isNotEmpty())
        assertTrue("Report must contain similarityCandidates", report.similarityCandidates.isNotEmpty())
        assertEquals(1, report.aiInterventionSummary.totalInterventions)
        assertEquals(1, report.aiInterventionSummary.loggedCount)
        assertEquals(1, report.revisionHistorySummary.totalRevisions)
        assertEquals(1, report.ownershipTests.size)
        assertEquals(
            "This report covers only the researcher's own source library and available materials. " +
                "It does not access external plagiarism databases and cannot guarantee detection of all forms of academic integrity concerns.",
            report.disclaimer
        )

        composeRule.setContent {
            RasheedTheme {
                AcademicIntegrityModule(
                    project = baseProject,
                    sections = listOf(section),
                    sources = listOf(completeSourceA),
                    checks = emptyList(),
                    issues = report.citationIssues,
                    similarityCandidates = report.similarityCandidates,
                    aiLogs = listOf(aiLog),
                    revisions = listOf(revision),
                    ownershipTests = listOf(ownership),
                    integrityReport = report,
                    selectedCandidateForComparison = null,
                    isRunningCheck = false,
                    isBusy = false,
                    onRunCitationInspection = {},
                    onRunSimilarityDetection = {},
                    onRunFullAudit = {},
                    onUpdateSimilarityConfig = { _, _, _ -> },
                    onUpdateIssueStatus = { _, _ -> },
                    onSelectCandidateForCompare = {},
                    onSaveOwnershipTest = { _, _, _, _ -> },
                    onDeleteOwnershipTest = {},
                    onGenerateReport = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("integrity_tab_report").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("integrity_report_viewer").assertIsDisplayed()
        composeRule.onNodeWithTag("integrity_report_mandatory_disclaimer").assertIsDisplayed()
        composeRule.onNodeWithText(AcademicIntegrityEngine.INTEGRITY_REPORT_DISCLAIMER).assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // Test 12: No AI-detection scoring, external DB, or "plagiarism" labels
    // -------------------------------------------------------------------------
    @Test
    fun `test12 - engine has no AI detection scoring, external search, or plagiarism labels`() {
        val classificationLabels = SimilarityClassification.entries.flatMap { listOf(it.name, it.labelAr) }
        assertFalse(
            classificationLabels.any {
                it.contains("PLAGIARISM", ignoreCase = true) ||
                    it.contains("انتحال") ||
                    it.contains("سرقة")
            }
        )

        val engineMethods = AcademicIntegrityEngine::class.java.declaredMethods.map { it.name.lowercase() }
        assertFalse(
            engineMethods.any {
                it.contains("aidetect") ||
                    it.contains("ai_detect") ||
                    it.contains("plagiarism") ||
                    it.contains("external") ||
                    it.contains("websearch")
            }
        )

        val reportFields = com.example.domain.model.IntegrityReport::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(reportFields.any { it.contains("aiscore") || it.contains("plagiarism") || it.contains("detection") })
    }

    // -------------------------------------------------------------------------
    // Test 18: Real Gemini AI call & automatic ai_logs verification (runtime only)
    // -------------------------------------------------------------------------
    @Ignore("requires real Firebase config")
    @Test
    fun `test18 - live Gemini call logs intervention automatically in Firestore`() = runTest {
        // Requires live Firebase + Gemini backend configuration
        assertNull(null)
    }
}
