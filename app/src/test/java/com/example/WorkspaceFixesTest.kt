package com.example

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.ParagraphSuggestionResult
import com.example.data.ai.ProblematicReviewResult
import com.example.data.ai.RasheedAiException
import com.example.data.ai.RasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiDecision
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RevisionActionType
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SupervisorNote
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.state.AiActionState
import com.example.ui.state.WorkspaceViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkspaceFixesTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeResearchRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ) : ResearchRepository(db, auth) {
        var logAiResult: Result<String> = Result.success("log_1")
        var updateDecisionResult: Result<Unit> = Result.success(Unit)
        var saveSectionResult: Result<Unit> = Result.success(Unit)

        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> =
            MutableStateFlow(ResearchProject(id = projectId, userId = userId, title = "بحث"))

        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> =
            MutableStateFlow(emptyList())

        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> =
            MutableStateFlow(emptyList())

        override fun observeRevisions(userId: String, projectId: String): Flow<List<RevisionEntry>> =
            MutableStateFlow(emptyList())

        override fun observeSources(userId: String, projectId: String): Flow<List<ResearchSource>> =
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

        override suspend fun saveSectionWithRevision(
            userId: String,
            projectId: String,
            section: DocumentSection,
            newContent: String,
            actionType: RevisionActionType,
            changeReason: String
        ): Result<Unit> = saveSectionResult

        override suspend fun logAiIntervention(
            userId: String,
            projectId: String,
            sectionId: String?,
            mode: AiAssistanceMode,
            taskLabel: String,
            originalText: String,
            suggestedText: String,
            rationale: String?,
            decision: AiDecision
        ): Result<String> = logAiResult

        override suspend fun updateAiDecision(
            userId: String,
            projectId: String,
            logId: String,
            decision: AiDecision
        ): Result<Unit> = updateDecisionResult
    }

    private class StubAiService : RasheedAiService {
        var problematicResult: Result<ProblematicReviewResult> = Result.success(
            ProblematicReviewResult(
                alignmentAssessment = "تقييم الاتساق",
                methodologyFit = "المنهج مناسب",
                keyRisksOrGaps = emptyList(),
                suggestedRefinements = "تعديل الإشكالية",
                verificationNotice = "ملاحظة تحقق"
            )
        )
        var paragraphResult: Result<ParagraphSuggestionResult> = Result.success(
            ParagraphSuggestionResult(
                originalText = "نص أصلي",
                suggestedText = "نص مقترح",
                rationale = "تحسين الصياغة",
                verificationNotice = "تنبيه"
            )
        )

        override suspend fun reviewProblematic(project: ResearchProject): Result<ProblematicReviewResult> =
            problematicResult

        override suspend fun reviewParagraph(
            project: ResearchProject,
            sectionTitle: String,
            originalParagraph: String,
            mode: AiAssistanceMode
        ): Result<ParagraphSuggestionResult> = paragraphResult
    }

    private lateinit var fakeRepo: FakeResearchRepository
    private lateinit var stubAi: StubAiService

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        fakeRepo = FakeResearchRepository(db, auth)
        stubAi = StubAiService()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `Fix 2 - unsaved drafts survive section switching, SavedStateHandle recreation, and clear on manual save`() =
        runTest(testDispatcher) {
            val savedState = SavedStateHandle()
            val vm1 = WorkspaceViewModel(fakeRepo, stubAi, "u1", "p1", savedState)

            vm1.selectSection("sec_1")
            vm1.updateSectionDraft("sec_1", "مسودة غير محفوظة للمبحث الأول")

            // Switch to another section and edit it too
            vm1.selectSection("sec_2")
            vm1.updateSectionDraft("sec_2", "مسودة المبحث الثاني")

            // Switch back to sec_1 -> draft is still preserved
            vm1.selectSection("sec_1")
            assertEquals("مسودة غير محفوظة للمبحث الأول", vm1.unsavedSectionDrafts.value["sec_1"])
            assertEquals("مسودة المبحث الثاني", vm1.unsavedSectionDrafts.value["sec_2"])

            // Recreate ViewModel with same SavedStateHandle (simulating recreation)
            val vm2 = WorkspaceViewModel(fakeRepo, stubAi, "u1", "p1", savedState)
            assertEquals("مسودة غير محفوظة للمبحث الأول", vm2.unsavedSectionDrafts.value["sec_1"])
            assertEquals("مسودة المبحث الثاني", vm2.unsavedSectionDrafts.value["sec_2"])

            // Manual save clears only the saved section's draft
            val sec1 = DocumentSection(id = "sec_1", title = "المبحث الأول", content = "قديم")
            vm2.saveSectionDraft(sec1, "مسودة غير محفوظة للمبحث الأول")
            advanceUntilIdle()

            assertNull(vm2.unsavedSectionDrafts.value["sec_1"])
            assertEquals("مسودة المبحث الثاني", vm2.unsavedSectionDrafts.value["sec_2"])
        }

    @Test
    fun `Fix 3 - logAiIntervention failure surfaces non-blocking warning while preserving AI suggestion`() =
        runTest(testDispatcher) {
            fakeRepo.logAiResult = Result.failure(IllegalStateException("Firestore write denied"))
            val vm = WorkspaceViewModel(fakeRepo, stubAi, "u1", "p1")
            val project = ResearchProject(id = "p1", userId = "u1", title = "عنوان", initialProblematic = "إشكالية")

            vm.requestProblematicReview(project)
            advanceUntilIdle()

            val probState = vm.problematicReviewState.value as AiActionState.Success
            assertEquals("تعديل الإشكالية", probState.data.suggestedRefinements)
            assertNull(probState.logId)
            assertTrue(probState.logWarning!!.contains("سجل التدخل غير مكتمل"))
            assertTrue(vm.error.value!!.contains("سجل التدخل غير مكتمل"))

            vm.clearFeedback()
            val sec = DocumentSection(id = "sec_1", title = "المبحث الأول", content = "نص أصلي")
            vm.requestParagraphReview(project, sec, "نص أصلي", AiAssistanceMode.RESEARCHER_ASSIST)
            advanceUntilIdle()

            val paraState = vm.paragraphReviewState.value as AiActionState.Success
            assertEquals("نص مقترح", paraState.data.suggestedText)
            assertNull(paraState.logId)
            assertTrue(paraState.logWarning!!.contains("سجل التدخل غير مكتمل"))
            assertTrue(vm.error.value!!.contains("سجل التدخل غير مكتمل"))
        }

    @Test
    fun `Fix 3 - updateAiDecision failure or missing logId surfaces warning on accept and reject`() =
        runTest(testDispatcher) {
            fakeRepo.updateDecisionResult = Result.failure(IllegalStateException("Network unavailable"))
            val vm = WorkspaceViewModel(fakeRepo, stubAi, "u1", "p1")
            val sec = DocumentSection(id = "sec_1", title = "المبحث الأول", content = "نص أصلي")
            val suggestion = ParagraphSuggestionResult("نص أصلي", "نص مقترح", "تحسين", "تنبيه")

            vm.decideOnParagraphSuggestion(sec, suggestion, "log_1", accept = true) {}
            advanceUntilIdle()
            assertTrue(vm.error.value!!.contains("سجل التدخل غير مكتمل"))

            vm.clearFeedback()
            vm.decideOnParagraphSuggestion(sec, suggestion, null, accept = false) {}
            advanceUntilIdle()
            assertTrue(vm.error.value!!.contains("سجل تدخل الذكاء الاصطناعي غير مكتمل"))
        }

    @Test
    fun `Fix 5 - WorkspaceViewModel exposes RasheedAiException category and Arabic message in AiActionState Error`() =
        runTest(testDispatcher) {
            stubAi.problematicResult = Result.failure(
                RasheedAiException(AiErrorCategory.TRANSIENT_OVERLOAD, "الخدمة مشغولة مؤقتاً، جرّب بعد قليل")
            )
            stubAi.paragraphResult = Result.failure(
                RasheedAiException(AiErrorCategory.NETWORK_FAILURE, "تعذّر الاتصال")
            )
            val vm = WorkspaceViewModel(fakeRepo, stubAi, "u1", "p1")
            val project = ResearchProject(id = "p1", userId = "u1", title = "عنوان")
            val sec = DocumentSection(id = "sec_1", title = "المبحث الأول", content = "محتوى")

            vm.requestProblematicReview(project)
            advanceUntilIdle()
            val probErr = vm.problematicReviewState.value as AiActionState.Error
            assertEquals(AiErrorCategory.TRANSIENT_OVERLOAD, probErr.category)
            assertEquals("الخدمة مشغولة مؤقتاً، جرّب بعد قليل", probErr.message)

            vm.requestParagraphReview(project, sec, "محتوى", AiAssistanceMode.RESEARCHER_ASSIST)
            advanceUntilIdle()
            val paraErr = vm.paragraphReviewState.value as AiActionState.Error
            assertEquals(AiErrorCategory.NETWORK_FAILURE, paraErr.category)
            assertEquals("تعذّر الاتصال", paraErr.message)
        }
}
