package com.example

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.PlaceholderRasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DocumentSection
import com.example.domain.model.LanguageIssueType
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchProject
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSession
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.ReviewTargetRef
import com.example.domain.model.RevisionActionType
import com.example.domain.model.SuggestionStatus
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LanguageStyleReviewAcceptanceTest {

    private val testDispatcher = StandardTestDispatcher()

    private data class RecordedRevisionCall(
        val sectionId: String,
        val previousContent: String,
        val newContent: String,
        val actionType: RevisionActionType,
        val changeReason: String
    )

    private data class RecordedDecisionCall(
        val suggestionId: String,
        val status: SuggestionStatus,
        val researcherEditedText: String?
    )

    private class FakeLanguageReviewRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ) : ResearchRepository(db, auth) {
        val savedRevisions = mutableListOf<RecordedRevisionCall>()
        val decisionUpdates = mutableListOf<RecordedDecisionCall>()
        val savedSessions = mutableListOf<Pair<String, List<ReviewSuggestion>>>()
        val completedSessions = mutableListOf<Triple<String, Long, Long>>()

        val sectionsFlow = MutableStateFlow<List<DocumentSection>>(emptyList())
        val suggestionsFlow = MutableStateFlow<List<ReviewSuggestion>>(emptyList())
        val sessionsFlow = MutableStateFlow<List<ReviewSession>>(emptyList())

        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> =
            MutableStateFlow(ResearchProject(id = projectId, userId = userId, title = "أطروحة القانون الرقمي"))

        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> =
            MutableStateFlow(emptyList())

        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> =
            sectionsFlow

        override fun observeReviewSuggestions(userId: String, projectId: String): Flow<List<ReviewSuggestion>> =
            suggestionsFlow

        override fun observeReviewSessions(userId: String, projectId: String): Flow<List<ReviewSession>> =
            sessionsFlow

        override suspend fun saveLanguageReviewSessionAndSuggestions(
            userId: String,
            projectId: String,
            scope: ReviewScope,
            targetRef: ReviewTargetRef,
            suggestions: List<ReviewSuggestion>,
            aiInvoked: Boolean,
            markCompletedOnCreate: Boolean
        ): Result<String> {
            val sessionId = "sess_${savedSessions.size + 1}"
            savedSessions.add(sessionId to suggestions)
            return Result.success(sessionId)
        }

        override suspend fun saveSectionWithRevision(
            userId: String,
            projectId: String,
            section: DocumentSection,
            newContent: String,
            actionType: RevisionActionType,
            changeReason: String
        ): Result<Unit> {
            savedRevisions.add(
                RecordedRevisionCall(
                    sectionId = section.id,
                    previousContent = section.content,
                    newContent = newContent,
                    actionType = actionType,
                    changeReason = changeReason
                )
            )
            sectionsFlow.value = sectionsFlow.value.map {
                if (it.id == section.id) it.copy(content = newContent) else it
            }
            return Result.success(Unit)
        }

        override suspend fun updateReviewSuggestionDecision(
            userId: String,
            projectId: String,
            suggestionId: String,
            status: SuggestionStatus,
            researcherEditedText: String?
        ): Result<Unit> {
            decisionUpdates.add(RecordedDecisionCall(suggestionId, status, researcherEditedText))
            return Result.success(Unit)
        }

        override suspend fun completeReviewSession(
            userId: String,
            projectId: String,
            sessionId: String,
            acceptedCount: Long,
            rejectedCount: Long
        ): Result<Unit> {
            completedSessions.add(Triple(sessionId, acceptedCount, rejectedCount))
            return Result.success(Unit)
        }
    }

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var fakeRepo: FakeLanguageReviewRepository

    private val legalProject = ResearchProject(
        id = "proj_8a",
        userId = "u_alice",
        title = "حجية المحررات الإلكترونية",
        discipline = DisciplineCategory.LAW.name,
        primaryMethodology = "التحليلي"
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        fakeRepo = FakeLanguageReviewRepository(db, auth)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `1 - Supports all 5 review scopes (SENTENCE, PARAGRAPH, SECTION, CHAPTER, FULL_RESEARCH)`() {
        val sec1 = DocumentSection(
            id = "sec_1",
            userId = "u_alice",
            projectId = "proj_8a",
            outlineNodeId = "node_sec_1",
            title = "المبحث الأول",
            content = "في عالم اليوم سريع التغير، يعتمد الباحثون هذا المنهج . وعلى الباحثون مراعاة الدقة القانونيه.\n\nتختلف الآراء في هذه المسألة القانونية الدقيقة جداً في المبحث الأول."
        )
        val sec2 = DocumentSection(
            id = "sec_2",
            userId = "u_alice",
            projectId = "proj_8a",
            outlineNodeId = "node_sec_2",
            title = "المبحث الثاني",
            content = "تختلف الآراء في هذه المسألة القانونية الدقيقة جداً حين يقوم الباحث بدراسة النص التشريعي."
        )
        val outline = listOf(
            OutlineNode(id = "ch_1", level = OutlineLevel.CHAPTER.name, title = "الفصل الأول", orderIndex = 0),
            OutlineNode(id = "node_sec_1", parentId = "ch_1", level = OutlineLevel.SECTION.name, title = "المبحث الأول", linkedSectionId = "sec_1", orderIndex = 1),
            OutlineNode(id = "node_sec_2", parentId = "ch_1", level = OutlineLevel.SECTION.name, title = "المبحث الثاني", linkedSectionId = "sec_2", orderIndex = 2)
        )

        val sentenceOut = LanguageStyleReviewEngine.analyzeOffline(
            project = legalProject,
            scope = ReviewScope.SENTENCE,
            sections = listOf(sec1, sec2),
            targetSectionId = "sec_1",
            targetParagraphIndex = 0,
            targetSentenceIndex = 0
        )
        assertEquals(ReviewScope.SENTENCE, sentenceOut.scope)
        assertTrue(sentenceOut.suggestions.any { it.issueType == LanguageIssueType.GENERIC_AI_STYLE.name })

        val paraOut = LanguageStyleReviewEngine.analyzeOffline(
            project = legalProject,
            scope = ReviewScope.PARAGRAPH,
            sections = listOf(sec1, sec2),
            targetSectionId = "sec_1",
            targetParagraphIndex = 0
        )
        assertEquals(ReviewScope.PARAGRAPH, paraOut.scope)
        assertTrue(paraOut.suggestions.size >= sentenceOut.suggestions.size)

        val sectionOut = LanguageStyleReviewEngine.analyzeOffline(
            project = legalProject,
            scope = ReviewScope.SECTION,
            sections = listOf(sec1, sec2),
            targetSectionId = "sec_1"
        )
        assertEquals(ReviewScope.SECTION, sectionOut.scope)
        assertTrue(sectionOut.suggestions.all { it.targetRef.sectionId == "sec_1" })

        val chapterSections = LanguageStyleReviewEngine.resolveChapterSections(outline.first(), outline, listOf(sec1, sec2))
        assertEquals(2, chapterSections.size)
        val chapterOut = LanguageStyleReviewEngine.analyzeOffline(
            project = legalProject,
            scope = ReviewScope.CHAPTER,
            sections = chapterSections
        )
        assertEquals(ReviewScope.CHAPTER, chapterOut.scope)
        assertTrue(chapterOut.suggestions.any { it.targetRef.sectionId == "sec_1" })
        assertTrue(chapterOut.suggestions.any { it.targetRef.sectionId == "sec_2" })

        val fullOut = LanguageStyleReviewEngine.analyzeOffline(
            project = legalProject,
            scope = ReviewScope.FULL_RESEARCH,
            sections = listOf(sec1, sec2)
        )
        assertEquals(ReviewScope.FULL_RESEARCH, fullOut.scope)
        assertEquals("AR", fullOut.language)
        assertFalse(fullOut.aiInvoked)
        assertTrue(fullOut.suggestions.isNotEmpty())
        assertTrue(fullOut.suggestions.all { it.passageId.isNotBlank() && it.explanation.isNotBlank() })
    }

    @Test
    fun `2 - Detects all 13 Arabic language and style dimensions distinctly`() {
        val sampleText = buildString {
            // 1. GRAMMAR, 2. MORPHOLOGY, 3. SPELLING, 4. PUNCTUATION
            append("اعتمد على الباحثون في إجراء استبيانات ميدانية لدراسة المساله القانونيه . ")
            // 5. CLARITY, 6. WORDINESS, 7. LITERAL_TRANSLATION, 8. ARTIFICIAL_CONSTRUCTION, 9. GENERIC_AI_STYLE
            append("في عالم اليوم سريع التغير، يوضّح هذا الشيء المذكور أعلاه في حقيقة الأمر والواقع أن النص يلعب دوراً هاماً حين يقوم الباحث بدراسة الوثيقة. ")
            // 10. SENTENCE_STRUCTURE (> 42 words without break)
            append(
                "وقد تناول الفقهاء المعاصرون مسألة التوقيع الإلكتروني في العقود التجارية الدولية والمحلية " +
                    "ومدى حجيته الإثباتية أمام المحاكم المدنية والتجارية والإدارية ومقارنة ذلك بالقواعد العامة " +
                    "في قانون الالتزامات والعقود ومدى استيعابها للوسائط الرقمية المستحدثة وشروط المصادقة الرقمية " +
                    "والمسؤولية المدنية لمزود خدمات المصادقة في حالة التقصير أو الإخلال الجسيم بالالتزام التعاقدي."
            )
            // 11. REPETITION (>= 3 occurrences of same word in paragraph)
            append("\n\nالوثيقة المحررة إلكترونياً تثبت أن الوثيقة تحفظ الحقوق وأن الوثيقة المعتمدة تمنع النزاع.")
            // 12. TRANSITION (abrupt paragraph start "تختلف ...") + 13. COHESION (fragmented micro-sentences)
            append("\n\nتختلف القواعد. يظهر الأثر. يثبت الحكم.")
        }
        val section = DocumentSection(id = "sec_all", userId = "u_alice", projectId = "proj_8a", title = "شامل", content = sampleText)

        val output = LanguageStyleReviewEngine.analyzeOffline(
            project = legalProject,
            scope = ReviewScope.SECTION,
            sections = listOf(section),
            targetSectionId = "sec_all"
        )
        val detectedTypes = output.suggestions.map { it.issueTypeEnum() }.toSet()

        assertEquals(LanguageIssueType.entries.toSet(), detectedTypes)
    }

    @Test
    fun `3 - Natural Arabic voice eliminates literal calques and generic AI style while preserving meaning`() {
        val section = DocumentSection(
            id = "sec_voice",
            userId = "u_alice",
            projectId = "proj_8a",
            title = "الأسلوب",
            content = "في عالم اليوم سريع التغير، يلعب دوراً هاماً في حماية المعطيات في نهاية المطاف."
        )
        val out = LanguageStyleReviewEngine.analyzeOffline(
            project = legalProject,
            scope = ReviewScope.PARAGRAPH,
            sections = listOf(section),
            targetSectionId = "sec_voice"
        )
        val calque = out.suggestions.first { it.issueTypeEnum() == LanguageIssueType.LITERAL_TRANSLATION }
        assertTrue(calque.proposedText.contains("يؤدي دوراً") || calque.proposedText.contains("المحصلة"))
        val aiStyle = out.suggestions.first { it.issueTypeEnum() == LanguageIssueType.GENERIC_AI_STYLE }
        assertFalse(aiStyle.proposedText.contains("عالم اليوم سريع التغير"))
    }

    @Test
    fun `4 - Register guidance adapts to discipline (LAW, ISLAMIC_STUDIES, COMPARATIVE) without terminology review`() {
        val islamicProj = legalProject.copy(discipline = DisciplineCategory.ISLAMIC_STUDIES.name)
        val compProj = legalProject.copy(discipline = DisciplineCategory.COMPARATIVE.name)

        val lawReg = LanguageStyleReviewEngine.disciplineRegisterGuidance(legalProject.disciplineEnum())
        val islReg = LanguageStyleReviewEngine.disciplineRegisterGuidance(islamicProj.disciplineEnum())
        val cmpReg = LanguageStyleReviewEngine.disciplineRegisterGuidance(compProj.disciplineEnum())

        assertTrue(lawReg.contains("قانونية"))
        assertTrue(lawReg.contains("دون المساس بالتكييف أو المصطلح"))
        assertTrue(islReg.contains("تراثية"))
        assertTrue(islReg.contains("دون المساس بتحرير الأقوال"))
        assertTrue(cmpReg.contains("مقارنة"))
        assertTrue(cmpReg.contains("دون إسقاط أو تعديل اصطلاحي"))
    }

    @Test
    fun `5 - Non-destructive generation never auto-overwrites manuscript and respects aiInvoked flag`() = runTest(testDispatcher) {
        val original = "اعتمد على الباحثون في هذه الدراسة القانونيه ."
        val sec = DocumentSection(id = "sec_1", userId = "u_alice", projectId = "proj_8a", title = "مبحث", content = original)
        fakeRepo.sectionsFlow.value = listOf(sec)

        val vm = WorkspaceViewModel(fakeRepo, PlaceholderRasheedAiService(), "u_alice", "proj_8a", SavedStateHandle())
        vm.runLanguageStyleReview(
            project = legalProject,
            scope = ReviewScope.PARAGRAPH,
            sections = listOf(sec),
            targetSectionId = "sec_1",
            useAiModel = false
        )
        advanceUntilIdle()

        assertTrue(vm.activeLanguageSuggestions.value.isNotEmpty())
        assertTrue(vm.activeLanguageSuggestions.value.all { it.statusEnum() == SuggestionStatus.PENDING })
        // Manuscript content and revisions MUST remain completely unchanged
        assertEquals(original, fakeRepo.sectionsFlow.value.first().content)
        assertTrue(fakeRepo.savedRevisions.isEmpty())
        assertEquals(1, fakeRepo.savedSessions.size)
        assertFalse(vm.activeReviewSessions.value.first().aiInvoked)
    }

    @Test
    fun `6 - Accepting suggestion modifies only target span and creates RevisionEntry with AI_ACCEPTED`() = runTest(testDispatcher) {
        val original = "اعتمد على الباحثون في صياغة القانون."
        val sec = DocumentSection(id = "sec_1", userId = "u_alice", projectId = "proj_8a", title = "مبحث", content = original)
        fakeRepo.sectionsFlow.value = listOf(sec)

        val vm = WorkspaceViewModel(fakeRepo, PlaceholderRasheedAiService(), "u_alice", "proj_8a", SavedStateHandle())
        vm.runLanguageStyleReview(legalProject, ReviewScope.SENTENCE, listOf(sec), targetSectionId = "sec_1")
        advanceUntilIdle()

        val grammarSug = vm.activeLanguageSuggestions.value.first { it.issueTypeEnum() == LanguageIssueType.GRAMMAR }
        vm.applyLanguageSuggestion(grammarSug, sec, editedText = null)
        advanceUntilIdle()

        assertEquals("اعتمد على الباحثين في صياغة القانون.", fakeRepo.sectionsFlow.value.first().content)
        assertEquals(1, fakeRepo.savedRevisions.size)
        val rev = fakeRepo.savedRevisions.first()
        assertEquals(original, rev.previousContent)
        assertEquals("اعتمد على الباحثين في صياغة القانون.", rev.newContent)
        assertEquals(RevisionActionType.AI_ACCEPTED, rev.actionType)

        val decision = fakeRepo.decisionUpdates.first()
        assertEquals(SuggestionStatus.ACCEPTED, decision.status)
        assertNull(decision.researcherEditedText)
        assertEquals(SuggestionStatus.ACCEPTED, vm.activeLanguageSuggestions.value.first { it.resolvedSuggestionId() == grammarSug.resolvedSuggestionId() }.statusEnum())
    }

    @Test
    fun `7 - Editing suggestion sets EDITED, researcherEditedText, and creates RevisionEntry with AI_MODIFIED`() = runTest(testDispatcher) {
        val original = "يلعب دوراً هاماً في التوثيق الرقمي."
        val sec = DocumentSection(id = "sec_1", userId = "u_alice", projectId = "proj_8a", title = "مبحث", content = original)
        fakeRepo.sectionsFlow.value = listOf(sec)

        val vm = WorkspaceViewModel(fakeRepo, PlaceholderRasheedAiService(), "u_alice", "proj_8a", SavedStateHandle())
        vm.runLanguageStyleReview(legalProject, ReviewScope.SENTENCE, listOf(sec), targetSectionId = "sec_1")
        advanceUntilIdle()

        val calqueSug = vm.activeLanguageSuggestions.value.first { it.issueTypeEnum() == LanguageIssueType.LITERAL_TRANSLATION }
        val customEdit = "يسهم إسهاماً فاعلاً"
        assertNotEquals(calqueSug.proposedText, customEdit)

        vm.applyLanguageSuggestion(calqueSug, sec, editedText = customEdit)
        advanceUntilIdle()

        assertEquals("يسهم إسهاماً فاعلاً في التوثيق الرقمي.", fakeRepo.sectionsFlow.value.first().content)
        assertEquals(1, fakeRepo.savedRevisions.size)
        assertEquals(RevisionActionType.AI_MODIFIED, fakeRepo.savedRevisions.first().actionType)

        val decision = fakeRepo.decisionUpdates.first()
        assertEquals(SuggestionStatus.EDITED, decision.status)
        assertEquals(customEdit, decision.researcherEditedText)
    }

    @Test
    fun `8 - Rejecting suggestion keeps manuscript unchanged and records REJECTED status`() = runTest(testDispatcher) {
        val original = "يلقي الضوء على أهمية المسألة."
        val sec = DocumentSection(id = "sec_1", userId = "u_alice", projectId = "proj_8a", title = "مبحث", content = original)
        fakeRepo.sectionsFlow.value = listOf(sec)

        val vm = WorkspaceViewModel(fakeRepo, PlaceholderRasheedAiService(), "u_alice", "proj_8a", SavedStateHandle())
        vm.runLanguageStyleReview(legalProject, ReviewScope.SENTENCE, listOf(sec), targetSectionId = "sec_1")
        advanceUntilIdle()

        val sug = vm.activeLanguageSuggestions.value.first()
        vm.rejectLanguageSuggestion(sug)
        advanceUntilIdle()

        assertEquals(original, fakeRepo.sectionsFlow.value.first().content)
        assertTrue(fakeRepo.savedRevisions.isEmpty())
        assertEquals(SuggestionStatus.REJECTED, fakeRepo.decisionUpdates.first().status)
    }

    @Test
    fun `9 - Strictly excludes Part B scope items and flags OUT_OF_SCOPE_FOR_8A without emitting suggestions`() = runTest(testDispatcher) {
        val sec = DocumentSection(
            id = "sec_1",
            userId = "u_alice",
            projectId = "proj_8a",
            title = "المبحث الأول",
            content = "نص أكاديمي يعرض الإطار النظري للمسألة."
        )

        // 9a: Direct Part B directive
        val directiveOut = LanguageStyleReviewEngine.analyzeOffline(
            project = legalProject,
            scope = ReviewScope.SECTION,
            sections = listOf(sec),
            targetSectionId = "sec_1",
            requestedInstruction = "قم بإجراء المراجعة المنهجية وتقييم ضبط المصطلح وإعادة هيكلة الفصول ومخالفة دليل الجامعة"
        )
        assertTrue(directiveOut.suggestions.isEmpty())
        assertTrue(directiveOut.outOfScopeNotices.isNotEmpty())
        assertTrue(directiveOut.outOfScopeNotices.all { it.flag == LanguageStyleReviewEngine.OUT_OF_SCOPE_FOR_8A })

        // 9b: Mock Gemini returning Part B issue types (METHODOLOGY, TERMINOLOGY, STRUCTURE) alongside a valid CLARITY item
        val mockGeminiJson = """
            {
              "suggestions": [
                {
                  "sectionId": "sec_1",
                  "paragraphIndex": 0,
                  "originalText": "الإطار النظري للمسألة",
                  "proposedText": "الإطار النظري للفرضية والمنهج الاستقرائي",
                  "issueType": "METHODOLOGY",
                  "explanation": "تعديل منهجي للفرضية.",
                  "severity": "MAJOR"
                },
                {
                  "sectionId": "sec_1",
                  "paragraphIndex": 0,
                  "originalText": "المسألة",
                  "proposedText": "المصطلح الفقهي",
                  "issueType": "TERMINOLOGY",
                  "explanation": "تعديل اصطلاحي.",
                  "severity": "MODERATE"
                },
                {
                  "sectionId": "sec_1",
                  "paragraphIndex": 0,
                  "originalText": "يعرض الإطار",
                  "proposedText": "يبسط الإطار",
                  "issueType": "CLARITY",
                  "explanation": "فعل «يبسط» أوضح دلالةً في السياق العلمي من «يعرض».",
                  "severity": "MINOR"
                }
              ]
            }
        """.trimIndent()
        val aiService = FirebaseRasheedAiService(languageReviewInvoker = { mockGeminiJson })
        val aiRes = aiService.reviewLanguageAndStyle(
            project = legalProject,
            scope = ReviewScope.SECTION,
            sections = listOf(sec),
            targetSectionId = "sec_1"
        )
        assertTrue(aiRes.isSuccess)
        val out = aiRes.getOrThrow()
        assertTrue(out.aiInvoked)
        assertEquals(1, out.suggestions.size)
        assertEquals(LanguageIssueType.CLARITY.name, out.suggestions.first().issueType)
        assertEquals(2, out.outOfScopeNotices.size)
        assertTrue(out.outOfScopeNotices.all { it.flag == LanguageStyleReviewEngine.OUT_OF_SCOPE_FOR_8A })
    }

    @Ignore("requires real Firebase config")
    @Test
    fun `13 - Live Gemini reviewLanguageAndStyle invocation`() = runTest {
        val sec = DocumentSection(
            id = "sec_live",
            userId = "u_alice",
            projectId = "proj_8a",
            title = "المبحث الأول",
            content = "في عالم اليوم سريع التغير، اعتمد على الباحثون في كتابة الرسالة."
        )
        val service = FirebaseRasheedAiService()
        val result = service.reviewLanguageAndStyle(
            project = legalProject,
            scope = ReviewScope.PARAGRAPH,
            sections = listOf(sec),
            targetSectionId = "sec_live"
        )
        assertTrue(result.isSuccess)
    }
}
