package com.example

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.PlaceholderRasheedAiService
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AcademicIssueType
import com.example.domain.model.AcademicReviewEngine
import com.example.domain.model.BibliographyEntry
import com.example.domain.model.BibliographyResult
import com.example.domain.model.CentralTermDefinition
import com.example.domain.model.CitationStyle
import com.example.domain.model.ClarityLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.FootnoteAnchorPosition
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.GuideRuleCategory
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.MethodologyProfile
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.RawLanguageSuggestionCandidate
import com.example.domain.model.ResearchProject
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSession
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.ReviewTargetRef
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.SuggestionStatus
import com.example.domain.model.UniversityGuideRule
import com.example.domain.model.toMethodologyProfile
import com.example.ui.state.WorkspaceViewModel
import com.google.firebase.FirebaseApp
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcademicReviewPartBAcceptanceTest {

    private val testDispatcher = StandardTestDispatcher()

    private data class RecordedDecisionLog(
        val logId: String,
        val suggestionId: String,
        val status: SuggestionStatus,
        val editedText: String?
    )

    private class FakeAcademicReviewRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ) : ResearchRepository(db, auth) {
        val projectFlow = MutableStateFlow<ResearchProject?>(null)
        val outlineFlow = MutableStateFlow<List<OutlineNode>>(emptyList())
        val sectionsFlow = MutableStateFlow<List<DocumentSection>>(emptyList())
        val footnotesFlow = MutableStateFlow<List<FootnoteRecord>>(emptyList())
        val passagesFlow = MutableStateFlow<List<SourcePassage>>(emptyList())
        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val extractedRulesFlow = MutableStateFlow<List<ExtractedGuideRule>>(emptyList())
        val legacyGuideRulesFlow = MutableStateFlow<List<UniversityGuideRule>>(emptyList())
        val suggestionsFlow = MutableStateFlow<List<ReviewSuggestion>>(emptyList())
        val sessionsFlow = MutableStateFlow<List<ReviewSession>>(emptyList())

        val savedAcademicSessions = mutableListOf<Triple<String, ReviewDimension, List<ReviewSuggestion>>>()
        val recordedDecisionLogs = mutableListOf<RecordedDecisionLog>()
        val rejectedSuggestionIds = mutableListOf<String>()

        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> = projectFlow
        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> = outlineFlow
        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> = sectionsFlow
        override fun observeFootnotes(userId: String, projectId: String): Flow<List<FootnoteRecord>> = footnotesFlow
        override fun observeSourcePassages(userId: String, projectId: String, sourceId: String): Flow<List<SourcePassage>> = passagesFlow
        override fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> = sourcesFlow
        override fun observeExtractedGuideRules(userId: String, projectId: String): Flow<List<ExtractedGuideRule>> = extractedRulesFlow
        override fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> = legacyGuideRulesFlow
        override fun observeReviewSuggestions(userId: String, projectId: String): Flow<List<ReviewSuggestion>> = suggestionsFlow
        override fun observeReviewSessions(userId: String, projectId: String): Flow<List<ReviewSession>> = sessionsFlow

        override suspend fun saveAcademicReviewSessionAndSuggestions(
            userId: String,
            projectId: String,
            dimension: ReviewDimension,
            scope: ReviewScope,
            targetRef: ReviewTargetRef,
            suggestions: List<ReviewSuggestion>,
            aiInvoked: Boolean,
            markCompletedOnCreate: Boolean
        ): Result<String> {
            val sessionId = "sess_b_${savedAcademicSessions.size + 1}"
            savedAcademicSessions.add(Triple(sessionId, dimension, suggestions))
            return Result.success(sessionId)
        }

        override suspend fun acceptAdvisorySuggestionWithDecisionLog(
            userId: String,
            projectId: String,
            suggestion: ReviewSuggestion,
            editedText: String?
        ): Result<String> {
            val logId = "log_b_${recordedDecisionLogs.size + 1}"
            val isEdited = !editedText.isNullOrBlank() && editedText != suggestion.proposedText
            recordedDecisionLogs.add(
                RecordedDecisionLog(
                    logId = logId,
                    suggestionId = suggestion.resolvedSuggestionId(),
                    status = if (isEdited) SuggestionStatus.EDITED else SuggestionStatus.ACCEPTED,
                    editedText = editedText
                )
            )
            return Result.success(logId)
        }

        override suspend fun updateReviewSuggestionDecision(
            userId: String,
            projectId: String,
            suggestionId: String,
            status: SuggestionStatus,
            researcherEditedText: String?
        ): Result<Unit> {
            if (status == SuggestionStatus.REJECTED) {
                rejectedSuggestionIds.add(suggestionId)
            }
            return Result.success(Unit)
        }
    }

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
    // Test 1: Methodological Review (الباب 8 §5، الباب 20 §4)
    // -------------------------------------------------------------------------
    @Test
    fun test1_methodologicalReviewDetectsMissingContradictionUnderusedAndOverapplied() {
        val project = ResearchProject(
            id = "proj_meth",
            userId = "user_1",
            discipline = DisciplineCategory.COMPARATIVE.name,
            primaryMethodology = "المنهج المقارن",
            secondaryMethodologies = listOf("المنهج التاريخي")
        )
        val profile = project.toMethodologyProfile()

        // 1A: Comparative declared, no comparison cues -> METHOD_MISSING
        //     Explicit rejection -> METHOD_CONTRADICTION
        //     Excessive historical narration -> METHOD_OVERAPPLIED
        val missingAndOverappliedSec = DocumentSection(
            id = "sec_m1",
            projectId = project.id,
            title = "المبحث الأول: التطور التشريعي",
            content = """
                نرفض المنهج المقارن في هذا الموضع لأن تاريخ التشريع يكفي وحده.
                شهد هذا التطور التاريخي منذ القرن التاسع عشر ثم في سنة 1906 نشأة التنظيمات الأولى، وتوالت مراحل التطور عبر تاريخ القوانين القديمة قبل قرن من الزمن قديماً، وفي تشريع سابق تكرر مسار التاريخ نفسه.
            """.trimIndent()
        )
        val outMissing = AcademicReviewEngine.reviewMethodology(
            project = project,
            profile = profile,
            sections = listOf(missingAndOverappliedSec),
            targetSectionId = missingAndOverappliedSec.id
        )
        assertEquals(ReviewDimension.METHODOLOGY, outMissing.dimension)
        assertTrue(outMissing.suggestions.any { it.issueType == AcademicIssueType.METHOD_MISSING.name })
        assertTrue(outMissing.suggestions.any { it.issueType == AcademicIssueType.METHOD_CONTRADICTION.name })
        assertTrue(outMissing.suggestions.any { it.issueType == AcademicIssueType.METHOD_OVERAPPLIED.name })
        assertTrue(outMissing.suggestions.all { it.status == SuggestionStatus.PENDING.name })

        // 1B: Secondary methodology declared ("المنهج التاريخي") absent in 2+ paragraphs + single pole in comparative -> METHOD_UNDERUSED
        val underusedSec = DocumentSection(
            id = "sec_m2",
            projectId = project.id,
            title = "المبحث الثاني: التراضي القانوني",
            content = """
                يتفق هذا التوجه مع الفصل 2 من مجلة الالتزامات والعقود في حين تختلف الصياغة القانونية في بعض الجزئيات.
                كما يركز التشريع القانوني على حماية المتعاقد دون إشارة إلى الجانب الآخر أو التمهيد المطلوب.
            """.trimIndent()
        )
        val outUnderused = AcademicReviewEngine.reviewMethodology(
            project = project,
            profile = profile,
            sections = listOf(underusedSec),
            targetSectionId = underusedSec.id
        )
        assertTrue(outUnderused.suggestions.any { it.issueType == AcademicIssueType.METHOD_UNDERUSED.name })
    }

    // -------------------------------------------------------------------------
    // Test 2: Scientific Review — Unsupported Claim, Contradiction, Circular Reasoning, Overgeneralization
    // -------------------------------------------------------------------------
    @Test
    fun test2_scientificReviewDetectsUnsupportedClaimInternalContradictionCircularAndOvergeneralization() {
        val project = ResearchProject(
            id = "proj_sci",
            userId = "user_1",
            discipline = DisciplineCategory.LAW.name
        )
        val sec1 = DocumentSection(
            id = "sec_s1",
            projectId = project.id,
            title = "المبحث الأول: التوقيع الإلكتروني",
            content = """
                ينص القانون التونسي على إلزامية الإمضاء الإلكتروني في جميع المعاملات المدنية دون استثناء.
                في كل الأحوال يجوز إثبات العقد الإلكتروني بالبريد العادي في القانون التونسي.
                العقد صحيح لأنه صحيح في ذاته ولأن صحته تقتضي صحته.
            """.trimIndent()
        )
        val sec2 = DocumentSection(
            id = "sec_s2",
            projectId = project.id,
            title = "المبحث الثاني: ضوابط الإثبات",
            content = "لا يجوز إثبات العقد الإلكتروني بالبريد العادي في القانون التونسي إلا بحجة رسمية موثقة[[fn:fn_verified]]."
        )
        val fn = FootnoteRecord(
            id = "fn_verified",
            footnoteId = "fn_verified",
            projectId = project.id,
            sectionId = "sec_s2",
            sourceId = "src_law",
            citedPage = 10,
            footnoteText = "القانون عدد 83 لسنة 2000 ص 10"
        )
        val psg = SourcePassage(
            id = "psg_law_10",
            passageId = "psg_law_10",
            projectId = project.id,
            sourceId = "src_law",
            documentTitle = "القانون عدد 83 لسنة 2000",
            pageNumber = 10,
            text = "لا يجوز إثبات العقد الإلكتروني بالبريد العادي دون شهادة مصادقة موثقة."
        )

        val out = AcademicReviewEngine.reviewScience(
            project = project,
            sections = listOf(sec1),
            targetSectionId = sec1.id,
            footnotes = listOf(fn),
            passages = listOf(psg),
            allSections = listOf(sec1, sec2)
        )

        assertEquals(ReviewDimension.SCIENCE, out.dimension)
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.UNSUPPORTED_CLAIM.name })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.OVERGENERALIZATION.name })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.CIRCULAR_REASONING.name })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.INTERNAL_CONTRADICTION.name })
    }

    // -------------------------------------------------------------------------
    // Test 3: Scientific Review — Source Passage Gating (CRITICAL INVARIANT)
    // -------------------------------------------------------------------------
    @Test
    fun test3_scientificReviewRequiresSourcePassageForMisattributionAndFallsBackToUnverifiedOtherwise() {
        val project = ResearchProject(
            id = "proj_sci_gate",
            userId = "user_1",
            discipline = DisciplineCategory.ISLAMIC_STUDIES.name
        )

        // Paragraph 0 cites fn_indexed whose SourcePassage contradicts the claim -> POSSIBLE_MISATTRIBUTION with linkedPassageId!
        // Paragraph 1 cites fn_unindexed whose source has NO indexed passage -> UNVERIFIED_AGAINST_SOURCE ONLY (never POSSIBLE_MISATTRIBUTION!)
        val sec = DocumentSection(
            id = "sec_cite",
            projectId = project.id,
            title = "المبحث الثالث: أحكام الغرر",
            content = """
                ذهب ابن رشد إلى أنه يجوز بيع المجهول مطلقاً في الفقه المالكي[[fn:fn_indexed]].
                كما استشهد الباحث برأي شاذ في المخطوط المفقود لتأكيد المسألة[[fn:fn_unindexed]].
            """.trimIndent()
        )
        val fnIndexed = FootnoteRecord(
            id = "fn_indexed",
            footnoteId = "fn_indexed",
            projectId = project.id,
            sectionId = sec.id,
            anchorPosition = FootnoteAnchorPosition(paragraphIndex = 0, charOffset = 40, orderIndex = 0),
            footnoteText = "بداية المجتهد ص 210",
            sourceId = "src_bidaya",
            citedPage = 210
        )
        val fnUnindexed = FootnoteRecord(
            id = "fn_unindexed",
            footnoteId = "fn_unindexed",
            projectId = project.id,
            sectionId = sec.id,
            anchorPosition = FootnoteAnchorPosition(paragraphIndex = 1, charOffset = 30, orderIndex = 1),
            footnoteText = "مخطوط لم يُفهرس بعد",
            sourceId = "src_missing_passages",
            citedPage = 12
        )
        val passageBidaya = SourcePassage(
            id = "psg_bidaya_210",
            passageId = "psg_bidaya_210",
            projectId = project.id,
            sourceId = "src_bidaya",
            documentTitle = "بداية المجتهد",
            pageNumber = 210,
            text = "لا يجوز بيع المجهول والغرر الفاحش في المذهب المالكي بإجماع."
        )

        val out = AcademicReviewEngine.reviewScience(
            project = project,
            sections = listOf(sec),
            targetSectionId = sec.id,
            footnotes = listOf(fnIndexed, fnUnindexed),
            passages = listOf(passageBidaya)
        )

        val misattribution = out.suggestions.filter { it.issueType == AcademicIssueType.POSSIBLE_MISATTRIBUTION.name }
        assertEquals(1, misattribution.size)
        assertEquals("fn_indexed", misattribution.first().linkedFootnoteId)
        assertEquals("psg_bidaya_210", misattribution.first().linkedPassageId)

        val unverified = out.suggestions.filter { it.issueType == AcademicIssueType.UNVERIFIED_AGAINST_SOURCE.name }
        assertEquals(1, unverified.size)
        assertEquals("fn_unindexed", unverified.first().linkedFootnoteId)
        assertNull(unverified.first().linkedPassageId)
        assertTrue(unverified.first().isUnverifiedSourceNotice())
    }

    // -------------------------------------------------------------------------
    // Test 4: Terminological Review — CentralTerms + Discipline Mismatch + No Silent Replacement
    // -------------------------------------------------------------------------
    @Test
    fun test4_terminologyReviewChecksCentralTermsAndDisciplineMismatchWithoutSilentMutation() {
        val originalLawContent = """
            يُبرم التعاقد الرقمي استناداً إلى التوثيق عبر الإمضاء الإلكتروني مع أن التصديق الإلكتروني يختلف أحياناً.
            وهذا الشرط حرام شرعاً في نظام المعاملات التجارية المدنية.
        """.trimIndent()

        val lawProject = ResearchProject(
            id = "proj_term_law",
            userId = "user_1",
            discipline = DisciplineCategory.LAW.name,
            primaryMethodology = "المنهج التحليلي القانوني"
        )
        val profile = lawProject.toMethodologyProfile(
            extraCentralTerms = listOf(
                CentralTermDefinition(
                    canonicalTerm = "التوقيع الإلكتروني الموثوق",
                    definition = "المصطلح التشريعي المعتمد في القانون التونسي",
                    discipline = DisciplineCategory.LAW.name,
                    conflictingVariants = listOf("الإمضاء الإلكتروني", "التصديق الإلكتروني"),
                    authoritativeSourceTitle = "القانون عدد 83 لسنة 2000"
                )
            )
        )
        val secLaw = DocumentSection(
            id = "sec_t1",
            projectId = lawProject.id,
            title = "المبحث الأول: المصطلح التعاقدي",
            content = originalLawContent
        )

        val outLaw = AcademicReviewEngine.reviewTerminology(
            project = lawProject,
            profile = profile,
            sections = listOf(secLaw),
            targetSectionId = secLaw.id
        )

        assertEquals(ReviewDimension.TERMINOLOGY, outLaw.dimension)
        val inconsistencies = outLaw.suggestions.filter { it.issueType == AcademicIssueType.TERM_INCONSISTENCY.name }
        assertTrue(inconsistencies.isNotEmpty())
        assertTrue(inconsistencies.all { it.explanation.contains("القانون عدد 83 لسنة 2000") })

        val mismatches = outLaw.suggestions.filter { it.issueType == AcademicIssueType.DISCIPLINE_MISMATCH.name }
        assertEquals(1, mismatches.size)
        assertTrue(mismatches.first().originalText.contains("حرام شرعاً"))
        // Strict: manuscript never mutated and no auto-accepted replacements
        assertEquals(originalLawContent, secLaw.content)
        assertTrue(outLaw.suggestions.all { it.status == SuggestionStatus.PENDING.name })

        // Islamic studies project receiving statutory legal term + anachronistic projection
        val islamicProject = ResearchProject(
            id = "proj_term_fiqh",
            userId = "user_1",
            discipline = DisciplineCategory.ISLAMIC_STUDIES.name
        )
        val secFiqh = DocumentSection(
            id = "sec_t2",
            projectId = islamicProject.id,
            title = "المبحث الثاني: الفقه المالكي",
            content = "خضعت هذه المسألة لقواعد مجلة الالتزامات والعقود كما أسقط مفهوم الدولة الحديثة عند الفقهاء."
        )
        val outFiqh = AcademicReviewEngine.reviewTerminology(
            project = islamicProject,
            profile = islamicProject.toMethodologyProfile(),
            sections = listOf(secFiqh),
            targetSectionId = secFiqh.id
        )
        assertTrue(outFiqh.suggestions.any { it.issueType == AcademicIssueType.DISCIPLINE_MISMATCH.name })
        assertTrue(outFiqh.suggestions.any { it.issueType == AcademicIssueType.TERM_PROJECTION.name })
    }

    // -------------------------------------------------------------------------
    // Test 5: Structural Review — Heading/Content Mismatch, Outline Drift, Balance, Progression, Transition
    // -------------------------------------------------------------------------
    @Test
    fun test5_structuralReviewDetectsMismatchDriftBalanceProgressionAndNeverModifiesOutlineOrManuscript() {
        val project = ResearchProject(id = "proj_struct", userId = "user_1")
        val outline = listOf(
            OutlineNode(id = "node_1", projectId = project.id, level = OutlineLevel.SECTION.name, title = "المبحث الأول: أركان العقد", orderIndex = 0),
            OutlineNode(id = "node_2", projectId = project.id, level = OutlineLevel.SECTION.name, title = "المبحث الثاني: التزامات البائع", orderIndex = 1),
            OutlineNode(id = "node_missing", projectId = project.id, level = OutlineLevel.SECTION.name, title = "المبحث الثالث: الجزاءات القانونية", orderIndex = 2)
        )
        val longContent = List(70) { "تحليل التراضي وشروط الصحة في العقود المدنية" }.joinToString(" ")
        val secConclusionEarly = DocumentSection(
            id = "sec_conc",
            projectId = project.id,
            outlineNodeId = "node_1",
            title = "الخاتمة والنتائج: أركان العقد",
            content = "تتناول هذه الفقرة شروط الصحة والأهلية وخلو الإرادة من العيوب في العقود المدنية وفي الأحكام العامة دون التعرض للأركان التأسيسية أو الضوابط التفصيلية المقررة قانوناً في إبرام الالتزامات التعاقدية الصحيحة."
        )
        val secIntroLate = DocumentSection(
            id = "sec_intro",
            projectId = project.id,
            outlineNodeId = "node_2",
            title = "المقدمة والإشكالية: التزامات البائع",
            content = longContent
        )
        val initialOutlineSnapshot = outline.map { it.copy() }
        val initialSectionContents = listOf(secConclusionEarly.content, secIntroLate.content)

        val out = AcademicReviewEngine.reviewStructure(
            project = project,
            sections = listOf(secConclusionEarly, secIntroLate),
            outlineNodes = outline,
            scope = ReviewScope.FULL_RESEARCH
        )

        assertEquals(ReviewDimension.STRUCTURE, out.dimension)
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.HEADING_CONTENT_MISMATCH.name })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.OUTLINE_DRIFT.name && it.targetOutlineNodeId == "node_missing" })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.UNBALANCED_STRUCTURE.name })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.BROKEN_PROGRESSION.name })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.MISSING_TRANSITION.name })

        // Outline & manuscript remain strictly untouched
        assertEquals(initialOutlineSnapshot, outline)
        assertEquals(initialSectionContents, listOf(secConclusionEarly.content, secIntroLate.content))
    }

    // -------------------------------------------------------------------------
    // Test 6: University Guide Compliance — Approved Rules Checked Deterministically
    // -------------------------------------------------------------------------
    @Test
    fun test6_guideComplianceChecksApprovedRulesForMissingSectionsPageLimitsAndFormatting() {
        val project = ResearchProject(id = "proj_guide_ok", userId = "user_1")
        val bigText = List(700) { "كلمة" }.joinToString(" ") // ~3 pages (> max 2 pages)
        val sections = listOf(
            DocumentSection(
                id = "sec_g1",
                projectId = project.id,
                title = "1. العنوان الرقمي المخالف",
                content = bigText
            )
        )
        val footnotes = listOf(
            FootnoteRecord(
                id = "fn_nopage",
                footnoteId = "fn_nopage",
                projectId = project.id,
                sectionId = "sec_g1",
                footnoteText = "مرجع دون رقم صفحة",
                citedPage = null
            )
        )
        val approvedRules = listOf(
            ExtractedGuideRule(
                id = "rule_req_sec",
                guideTitle = "دليل الأطروحات 2025",
                ruleText = "يجب أن تشتمل الرسالة على المقدمة والخاتمة",
                category = ExtractedRuleCategory.STRUCTURE.name,
                confidence = RuleConfidence.HIGH.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            ),
            ExtractedGuideRule(
                id = "rule_page_limit",
                guideTitle = "دليل الأطروحات 2025",
                ruleText = "الحد الأقصى للبحث لا يتجاوز 2 صفحة",
                category = ExtractedRuleCategory.PAGE_LIMIT.name,
                confidence = RuleConfidence.HIGH.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            ),
            ExtractedGuideRule(
                id = "rule_heading_fmt",
                guideTitle = "دليل الأطروحات 2025",
                ruleText = "تُكتب العناوين بدون ترقيم رقمي",
                category = ExtractedRuleCategory.HEADINGS.name,
                confidence = RuleConfidence.HIGH.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            ),
            ExtractedGuideRule(
                id = "rule_footnote_fmt",
                guideTitle = "دليل الأطروحات 2025",
                ruleText = "يجب ذكر رقم الصفحة في كل هامش",
                category = ExtractedRuleCategory.FOOTNOTES.name,
                confidence = RuleConfidence.HIGH.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            ),
            ExtractedGuideRule(
                id = "rule_bib_fmt",
                guideTitle = "دليل الأطروحات 2025",
                ruleText = "تشترط قائمة المراجع اكتمال بيانات النشر",
                category = ExtractedRuleCategory.BIBLIOGRAPHY.name,
                confidence = RuleConfidence.HIGH.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            )
        )
        val incompleteBib = BibliographyResult(
            entries = listOf(
                BibliographyEntry(
                    sourceId = "s1",
                    source = SourceRecord(
                        id = "s1",
                        sourceId = "s1",
                        title = "النظرية العامة",
                        author = "محمد الزين",
                        publisher = "",
                        publicationYear = ""
                    ),
                    formattedEntry = "الزين، محمد. النظرية العامة.",
                    citationCount = 1
                )
            ),
            style = CitationStyle.FOOTNOTE_CLASSIC
        )

        val out = AcademicReviewEngine.reviewGuideCompliance(
            project = project,
            sections = sections,
            footnotes = footnotes,
            bibliography = incompleteBib,
            extractedRules = approvedRules,
            scope = ReviewScope.FULL_RESEARCH
        )

        assertEquals(ReviewDimension.GUIDE_COMPLIANCE, out.dimension)
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.GUIDE_REQUIRED_SECTION_MISSING.name && it.linkedGuideRuleId == "rule_req_sec" })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.GUIDE_PAGE_LIMIT_EXCEEDED.name && it.linkedGuideRuleId == "rule_page_limit" })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.GUIDE_HEADING_FORMAT.name && it.linkedGuideRuleId == "rule_heading_fmt" })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.GUIDE_FOOTNOTE_FORMAT.name && it.linkedGuideRuleId == "rule_footnote_fmt" })
        assertTrue(out.suggestions.any { it.issueType == AcademicIssueType.GUIDE_BIBLIOGRAPHY_FORMAT.name && it.linkedGuideRuleId == "rule_bib_fmt" })
    }

    // -------------------------------------------------------------------------
    // Test 7: University Guide Unapproved / Low-Confidence / Ambiguous Rules -> GUIDE_RULE_UNVERIFIED ONLY
    // -------------------------------------------------------------------------
    @Test
    fun test7_guideComplianceNeverMarksUnapprovedOrLowConfidenceOrUnclearRulesAsViolations() {
        val project = ResearchProject(id = "proj_guide_unverified", userId = "user_1")
        val sections = listOf(DocumentSection(id = "s1", projectId = project.id, title = "بحث", content = "نص قصير."))
        val extracted = listOf(
            ExtractedGuideRule(
                id = "rule_pending",
                guideTitle = "دليل",
                ruleText = "يجب أن تشتمل الرسالة على المقدمة والخاتمة",
                category = ExtractedRuleCategory.STRUCTURE.name,
                confidence = RuleConfidence.HIGH.name,
                researcherApproval = RuleApprovalStatus.PENDING.name
            ),
            ExtractedGuideRule(
                id = "rule_low_conf",
                guideTitle = "دليل",
                ruleText = "الحد الأقصى للبحث لا يتجاوز 1 صفحة",
                category = ExtractedRuleCategory.PAGE_LIMIT.name,
                confidence = RuleConfidence.LOW.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            )
        )
        val legacyUnclear = listOf(
            UniversityGuideRule(
                id = "rule_ambiguous",
                guideName = "دليل قديم",
                ruleCategory = GuideRuleCategory.STRUCTURE.name,
                ruleText = "قاعدة غامضة حول الملاحق",
                clarityLevel = ClarityLevel.AMBIGUOUS.name,
                confirmedByResearcher = true
            )
        )

        val out = AcademicReviewEngine.reviewGuideCompliance(
            project = project,
            sections = sections,
            extractedRules = extracted,
            legacyGuideRules = legacyUnclear
        )

        assertEquals(3, out.suggestions.size)
        assertTrue(out.suggestions.all { it.issueType == AcademicIssueType.GUIDE_RULE_UNVERIFIED.name })
        assertTrue(out.suggestions.all { it.isGuideRuleUnverifiedNotice() })
        assertFalse(out.suggestions.any { it.issueType == AcademicIssueType.GUIDE_REQUIRED_SECTION_MISSING.name })
    }

    // -------------------------------------------------------------------------
    // Test 8: Missing University Guide -> Zero Invented Violations
    // -------------------------------------------------------------------------
    @Test
    fun test8_guideComplianceWithNoGuideRulesEmitsZeroSuggestions() {
        val project = ResearchProject(id = "proj_no_guide", userId = "user_1")
        val sections = listOf(DocumentSection(id = "s1", projectId = project.id, title = "بحث", content = "متن دون دليل مرفوع."))

        val out = AcademicReviewEngine.reviewGuideCompliance(
            project = project,
            sections = sections,
            extractedRules = emptyList(),
            legacyGuideRules = emptyList()
        )

        assertTrue(out.suggestions.isEmpty())
        assertTrue(out.verificationNotice.contains("لا توجد قواعد"))
    }

    // -------------------------------------------------------------------------
    // Test 9: WorkspaceViewModel 5 Public Part B APIs + Dimension Isolation
    // -------------------------------------------------------------------------
    @Test
    fun test9_viewModelExposesAllFivePartBApisWithStrictDimensionIsolation() = runTest(testDispatcher) {
        val fakeRepo = FakeAcademicReviewRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance()
        )
        val project = ResearchProject(
            id = "proj_vm_8b",
            userId = "user_1",
            discipline = DisciplineCategory.COMPARATIVE.name,
            primaryMethodology = "المنهج المقارن",
            methodologyNotes = "مصطلح: التوقيع الإلكتروني | الإمضاء الرقمي | تعريف تشريعي"
        )
        val sec = DocumentSection(
            id = "sec_vm_1",
            projectId = project.id,
            title = "المبحث الأول: أركان العقد",
            content = """
                يتحدث النص عن شروط الصحة القانونية باستخدام الإمضاء الرقمي دائماً بصيغة سردية مجرّدة دون إحالة هامشية.
            """.trimIndent()
        )
        fakeRepo.projectFlow.value = project
        fakeRepo.sectionsFlow.value = listOf(sec)
        fakeRepo.outlineFlow.value = listOf(
            OutlineNode(id = "n_miss", projectId = project.id, level = OutlineLevel.SECTION.name, title = "مبحث مفقود")
        )
        fakeRepo.extractedRulesFlow.value = listOf(
            ExtractedGuideRule(
                id = "r_approved",
                guideTitle = "دليل",
                ruleText = "يجب وجود الخاتمة",
                category = ExtractedRuleCategory.STRUCTURE.name,
                confidence = RuleConfidence.HIGH.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            )
        )

        val vm = WorkspaceViewModel(
            repository = fakeRepo,
            aiService = PlaceholderRasheedAiService(),
            currentUserId = "user_1",
            projectId = project.id,
            savedStateHandle = SavedStateHandle()
        )
        backgroundScope.launch { vm.projectState.collect() }
        backgroundScope.launch { vm.sectionsState.collect() }
        backgroundScope.launch { vm.outlineState.collect() }
        backgroundScope.launch { vm.extractedRulesState.collect() }
        backgroundScope.launch { vm.guideRulesState.collect() }
        backgroundScope.launch { vm.footnotesState.collect() }
        backgroundScope.launch { vm.activeLanguageSuggestions.collect() }
        advanceUntilIdle()

        vm.runMethodologyReview(sectionId = sec.id)
        advanceUntilIdle()
        assertEquals(ReviewDimension.METHODOLOGY, vm.selectedReviewDimension.value)

        vm.runScientificReview(sectionId = sec.id)
        advanceUntilIdle()
        assertEquals(ReviewDimension.SCIENCE, vm.selectedReviewDimension.value)

        vm.runTerminologyReview(sectionId = sec.id)
        advanceUntilIdle()
        assertEquals(ReviewDimension.TERMINOLOGY, vm.selectedReviewDimension.value)

        vm.runStructuralReview(scope = ReviewScope.FULL_RESEARCH)
        advanceUntilIdle()
        assertEquals(ReviewDimension.STRUCTURE, vm.selectedReviewDimension.value)

        vm.runGuideComplianceReview(scope = ReviewScope.FULL_RESEARCH)
        advanceUntilIdle()
        assertEquals(ReviewDimension.GUIDE_COMPLIANCE, vm.selectedReviewDimension.value)

        assertEquals(5, fakeRepo.savedAcademicSessions.size)
        val expectedDims = listOf(
            ReviewDimension.METHODOLOGY,
            ReviewDimension.SCIENCE,
            ReviewDimension.TERMINOLOGY,
            ReviewDimension.STRUCTURE,
            ReviewDimension.GUIDE_COMPLIANCE
        )
        assertEquals(expectedDims, fakeRepo.savedAcademicSessions.map { it.second })

        // Verify strict dimension match per saved session
        for ((_, dim, sugs) in fakeRepo.savedAcademicSessions) {
            assertTrue("Expected at least 1 suggestion in $dim", sugs.isNotEmpty())
            assertTrue(sugs.all { it.dimensionEnum() == dim && it.status == SuggestionStatus.PENDING.name })
        }

        // Verify manuscript text & outline remain completely untouched
        assertEquals(sec.content, fakeRepo.sectionsFlow.value.first().content)
        assertEquals(1, fakeRepo.outlineFlow.value.size)
    }

    // -------------------------------------------------------------------------
    // Test 10: Non-Destructive Advisory Decision Logging & Reject Behavior
    // -------------------------------------------------------------------------
    @Test
    fun test10_advisoryAcceptLogsDecisionWithoutMutatingManuscriptAndRejectLeavesPendingClean() = runTest(testDispatcher) {
        val fakeRepo = FakeAcademicReviewRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance()
        )
        val project = ResearchProject(
            id = "proj_dec_8b",
            userId = "user_1",
            discipline = DisciplineCategory.COMPARATIVE.name,
            primaryMethodology = "المنهج المقارن"
        )
        val sec = DocumentSection(
            id = "sec_dec_1",
            projectId = project.id,
            title = "المبحث الأول",
            content = "نص وصفي مجرد عن العقد يغيب عنه التحليل المتوازن."
        )
        fakeRepo.projectFlow.value = project
        fakeRepo.sectionsFlow.value = listOf(sec)

        val vm = WorkspaceViewModel(
            repository = fakeRepo,
            aiService = PlaceholderRasheedAiService(),
            currentUserId = "user_1",
            projectId = project.id,
            savedStateHandle = SavedStateHandle()
        )
        backgroundScope.launch { vm.projectState.collect() }
        backgroundScope.launch { vm.sectionsState.collect() }
        backgroundScope.launch { vm.activeLanguageSuggestions.collect() }
        advanceUntilIdle()

        vm.runMethodologyReview(sectionId = sec.id)
        advanceUntilIdle()

        val generated = vm.activeLanguageSuggestions.value
            .filter { it.dimensionEnum() == ReviewDimension.METHODOLOGY }
        assertTrue(generated.isNotEmpty())
        val firstSug = generated.first()

        // Accept advisory suggestion with researcher edit -> logs in ai_logs, NEVER alters section content
        vm.acceptAcademicAdvisorySuggestion(firstSug, "سأضيف فقرة مقارنة يدوياً بين الفقه والقانون.")
        advanceUntilIdle()

        assertEquals(1, fakeRepo.recordedDecisionLogs.size)
        val recordedLog = fakeRepo.recordedDecisionLogs.first()
        assertEquals(firstSug.resolvedSuggestionId(), recordedLog.suggestionId)
        assertEquals(SuggestionStatus.EDITED, recordedLog.status)

        val updatedInFlow = vm.activeLanguageSuggestions.value
            .first { it.resolvedSuggestionId() == firstSug.resolvedSuggestionId() }
        assertEquals(SuggestionStatus.EDITED.name, updatedInFlow.status)
        assertEquals(recordedLog.logId, updatedInFlow.appliedDecisionLogId)
        assertEquals(sec.content, fakeRepo.sectionsFlow.value.first().content)

        // Reject leaves suggestion REJECTED and text untouched
        vm.rejectLanguageSuggestion(firstSug)
        advanceUntilIdle()
        assertTrue(firstSug.resolvedSuggestionId() in fakeRepo.rejectedSuggestionIds)
    }

    // -------------------------------------------------------------------------
    // Test 11: AI Sanitization Guardrails & Placeholder Service Delegation
    // -------------------------------------------------------------------------
    @Test
    fun test11_aiSanitizerDowngradesUngroundedMisattributionAndDropsHallucinatedGuideRules() = runTest {
        val project = ResearchProject(id = "proj_ai_san", userId = "user_1")
        val sec = DocumentSection(id = "sec_ai", projectId = project.id, title = "مبحث", content = "متن اختباري.")
        val approvedRule = ExtractedGuideRule(
            id = "real_rule_1",
            guideTitle = "دليل",
            ruleText = "قاعدة حقيقية",
            category = ExtractedRuleCategory.STRUCTURE.name,
            confidence = RuleConfidence.HIGH.name,
            researcherApproval = RuleApprovalStatus.APPROVED.name
        )

        val scienceService = FirebaseRasheedAiService(
            academicReviewInvoker = { _ ->
                """
                {
                  "suggestions": [
                    {
                      "sectionId": "${sec.id}",
                      "paragraphIndex": 0,
                      "originalText": "متن اختباري",
                      "proposedText": "تحقق من المصدر",
                      "issueType": "${AcademicIssueType.POSSIBLE_MISATTRIBUTION.name}",
                      "explanation": "نسبة تحتاج مراجعة.",
                      "severity": "MAJOR",
                      "linkedFootnoteId": "fn_missing",
                      "linkedPassageId": ""
                    }
                  ]
                }
                """.trimIndent()
            }
        )
        val sciResult = scienceService.reviewAcademicDimension(
            project = project,
            dimension = ReviewDimension.SCIENCE,
            scope = ReviewScope.SECTION,
            sections = listOf(sec)
        ).getOrThrow()
        assertEquals(1, sciResult.suggestions.size)
        assertEquals(AcademicIssueType.UNVERIFIED_AGAINST_SOURCE.name, sciResult.suggestions.first().issueType)

        val guideService = FirebaseRasheedAiService(
            academicReviewInvoker = { _ ->
                """
                {
                  "suggestions": [
                    {
                      "sectionId": "${sec.id}",
                      "paragraphIndex": 0,
                      "originalText": "المتن",
                      "proposedText": "تنفيذ قاعدة حقيقية",
                      "issueType": "${AcademicIssueType.GUIDE_REQUIRED_SECTION_MISSING.name}",
                      "explanation": "قاعدة قائمة.",
                      "severity": "MAJOR",
                      "linkedGuideRuleId": "real_rule_1"
                    },
                    {
                      "sectionId": "${sec.id}",
                      "paragraphIndex": 0,
                      "originalText": "المتن",
                      "proposedText": "تنفيذ قاعدة مختلقة",
                      "issueType": "${AcademicIssueType.GUIDE_PAGE_LIMIT_EXCEEDED.name}",
                      "explanation": "قاعدة غير موجودة.",
                      "severity": "MAJOR",
                      "linkedGuideRuleId": "hallucinated_rule_999"
                    }
                  ]
                }
                """.trimIndent()
            }
        )
        val guideResult = guideService.reviewAcademicDimension(
            project = project,
            dimension = ReviewDimension.GUIDE_COMPLIANCE,
            scope = ReviewScope.FULL_RESEARCH,
            sections = listOf(sec),
            extractedRules = listOf(approvedRule)
        ).getOrThrow()
        assertEquals(1, guideResult.suggestions.size)
        assertEquals("real_rule_1", guideResult.suggestions.first().linkedGuideRuleId)

        // Placeholder service delegates cleanly offline
        val placeholderRes = PlaceholderRasheedAiService().reviewAcademicDimension(
            project = project.copy(primaryMethodology = "المنهج المقارن", discipline = DisciplineCategory.COMPARATIVE.name),
            dimension = ReviewDimension.METHODOLOGY,
            scope = ReviewScope.SECTION,
            sections = listOf(sec)
        ).getOrThrow()
        assertEquals(ReviewDimension.METHODOLOGY, placeholderRes.dimension)
        assertFalse(placeholderRes.aiInvoked)
    }

    // -------------------------------------------------------------------------
    // Test 12: Prompt 8a No-Regression Guardrail
    // -------------------------------------------------------------------------
    @Test
    fun test12_prompt8aLanguageStyleEngineRemainsIntactAndScoped() {
        val project = ResearchProject(id = "proj_8a_check", userId = "user_1", discipline = DisciplineCategory.LAW.name)
        val sec = DocumentSection(
            id = "sec_8a",
            projectId = project.id,
            title = "فحص 8أ",
            content = "تعتمد هذه الدراسة على الباحثون في تقييم المنهج وصحة الفرضية."
        )
        val out = LanguageStyleReviewEngine.analyzeOffline(
            project = project,
            scope = ReviewScope.SECTION,
            sections = listOf(sec),
            targetSectionId = sec.id
        )
        assertTrue(out.suggestions.any { it.dimensionEnum() == ReviewDimension.LANGUAGE })
        assertTrue(out.outOfScopeNotices.isNotEmpty())
        assertTrue(out.outOfScopeNotices.all { it.flag == LanguageStyleReviewEngine.OUT_OF_SCOPE_FOR_8A })
    }

    // -------------------------------------------------------------------------
    // Test 16: Gemini Live Runtime Verification (@Ignore offline)
    // -------------------------------------------------------------------------
    @Ignore("requires real Firebase config")
    @Test
    fun test16_realGeminiAcademicPartBReviewInvokesFirebaseAi() = runTest {
        val service = FirebaseRasheedAiService()
        val project = ResearchProject(
            id = "proj_live_8b",
            userId = "user_live",
            discipline = DisciplineCategory.LAW.name,
            primaryMethodology = "المنهج التحليلي"
        )
        val sec = DocumentSection(
            id = "sec_live",
            projectId = project.id,
            title = "المبحث الأول",
            content = "تتناول هذه الفقرة التزامات البائع بصيغة وصفية عامة دون تحليل."
        )
        val result = service.reviewAcademicDimension(
            project = project,
            dimension = ReviewDimension.METHODOLOGY,
            scope = ReviewScope.SECTION,
            sections = listOf(sec)
        )
        assertTrue(result.isSuccess)
    }
}
