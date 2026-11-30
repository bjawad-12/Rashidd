package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.LegalAnalysisResult
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalAppliedSource
import com.example.domain.model.LegalClaim
import com.example.domain.model.LegalRetrievedHit
import com.example.domain.model.LegalSourceClass
import com.example.domain.model.LegalStatementKind
import com.example.domain.model.LegalTemporalStatus
import com.example.domain.model.LegalUncertainty
import com.example.domain.model.LegalVerificationLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.PassageSearchHit
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RetrievalSession
import com.example.domain.model.RevisionEntry
import com.example.domain.model.RuleConfidence
import com.example.domain.model.SearchBackend
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePage
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.SupervisorNote
import com.example.domain.model.TunisianLegalEngine
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.TunisianLawModule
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
class TunisianLegalEngineAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context

    private val testProject = ResearchProject(
        id = "proj_tunisian_law",
        userId = "user_law_1",
        title = "الإثبات الإلكتروني في القانون التونسي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.LAW.name,
        legalSystemOrMadhhab = "القانون التونسي",
        language = ResearchLanguage.ARABIC_FRENCH.name
    )

    private class FakeTunisianLawRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {
        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val legalAnalysesFlow = MutableStateFlow<List<LegalAnalysisSession>>(emptyList())
        val savedAnalyses = mutableListOf<LegalAnalysisSession>()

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

        override fun observeRetrievalSessions(userId: String, projectId: String): Flow<List<RetrievalSession>> =
            MutableStateFlow(emptyList())

        override fun observeFootnotes(userId: String, projectId: String): Flow<List<FootnoteRecord>> =
            MutableStateFlow(emptyList())

        override fun observeSupervisorNotes(userId: String, projectId: String): Flow<List<SupervisorNote>> =
            MutableStateFlow(emptyList())

        override fun observeUniversityGuides(userId: String, projectId: String): Flow<List<UniversityGuideDocument>> =
            MutableStateFlow(emptyList())

        override fun observeExtractedGuideRules(userId: String, projectId: String): Flow<List<ExtractedGuideRule>> =
            MutableStateFlow(emptyList())

        override fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> =
            MutableStateFlow(emptyList())

        override fun observeAiLogs(userId: String, projectId: String): Flow<List<AiInterventionLog>> =
            MutableStateFlow(emptyList())

        override fun observeLegalAnalyses(userId: String, projectId: String): Flow<List<LegalAnalysisSession>> =
            legalAnalysesFlow

        override suspend fun assignLegalSourceClassification(
            userId: String,
            projectId: String,
            sourceId: String,
            legalSourceClass: LegalSourceClass?,
            confirmedByResearcher: Boolean
        ): Result<Unit> {
            sourcesFlow.value = sourcesFlow.value.map { src ->
                if (src.resolvedSourceId() == sourceId) {
                    src.copy(
                        legalSourceClass = legalSourceClass?.name,
                        legalSourceClassConfirmed = legalSourceClass != null && confirmedByResearcher
                    )
                } else src
            }
            return Result.success(Unit)
        }

        override suspend fun saveLegalAnalysis(
            userId: String,
            projectId: String,
            session: LegalAnalysisSession
        ): Result<String> {
            val id = "la_${savedAnalyses.size + 1}"
            val stored = session.copy(id = id, analysisId = id)
            savedAnalyses.add(stored)
            legalAnalysesFlow.value = listOf(stored) + legalAnalysesFlow.value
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

    private fun legalSource(
        id: String,
        title: String,
        category: SourceCategory,
        legalClass: LegalSourceClass?,
        temporalStatus: LegalTemporalStatus = LegalTemporalStatus.IN_FORCE,
        temporalConfirmed: Boolean = true,
        notes: String? = null
    ) = SourceRecord(
        id = id,
        sourceId = id,
        userId = testProject.userId,
        projectId = testProject.id,
        discoveryMethod = DiscoveryMethod.UPLOADED_FILE.name,
        sourceRole = SourceRole.PRIMARY_SOURCE.name,
        title = title,
        author = "مؤلف/جهة $id",
        sourceType = category.name,
        verificationStatus = SourceVerificationStatus.VERIFIED.wireValue,
        legalSourceClass = legalClass?.name,
        legalSourceClassConfirmed = legalClass != null,
        temporalStatus = temporalStatus.name,
        temporalStatusSource = "manual",
        temporalStatusConfirmed = temporalConfirmed,
        readingNotes = notes
    )

    private fun passage(
        id: String,
        sourceId: String,
        title: String,
        page: Long,
        text: String
    ) = SourcePassage(
        id = id,
        passageId = id,
        userId = testProject.userId,
        projectId = testProject.id,
        sourceId = sourceId,
        documentTitle = title,
        pageNumber = page,
        startOffset = 0,
        endOffset = text.length.toLong(),
        text = text
    )

    // Test 1: Priority Ordering & Exclusion of Non-Legal / Unclassified Sources
    @Test
    fun test1_priorityOrderingAndEligibleClassFiltering() {
        val sResearcher = legalSource("src_res", "مذكرة الباحث", SourceCategory.ARTICLE, LegalSourceClass.RESEARCHER_ANALYSIS)
        val sLecture = legalSource("src_lec", "محاضرة الالتزامات", SourceCategory.ARTICLE, LegalSourceClass.UNIVERSITY_LECTURE)
        val sDoctrine = legalSource("src_doc", "شرح المجلة", SourceCategory.LEGAL_BOOK, LegalSourceClass.DOCTRINAL_COMMENTARY)
        val sAppeal = legalSource("src_app", "قرار استئناف", SourceCategory.JUDICIAL_DECISION, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_APPEAL)
        val sCassation = legalSource("src_cas", "قرار تعقيب", SourceCategory.JUDICIAL_DECISION, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_CASSATION)
        val sJort = legalSource("src_jort", "الرائد الرسمي", SourceCategory.LEGISLATION, LegalSourceClass.OFFICIAL_JOURNAL_PUBLICATION)
        val sOfficial = legalSource("src_leg", "مجلة الالتزامات والعقود", SourceCategory.LEGISLATION, LegalSourceClass.OFFICIAL_LEGISLATION)
        val sUnclassified = legalSource("src_uncls", "كتاب غير مصنف", SourceCategory.LEGAL_BOOK, null)
        val sIslamic = legalSource("src_fiqh", "المغني", SourceCategory.FIQH_USUL, LegalSourceClass.OFFICIAL_LEGISLATION)

        val sourcesById = listOf(
            sResearcher, sLecture, sDoctrine, sAppeal, sCassation,
            sJort, sOfficial, sUnclassified, sIslamic
        ).associateBy { it.resolvedSourceId() }

        // Give lower-tier hits artificially higher raw scores to prove priorityTier overrides raw score
        val hits = listOf(
            PassageSearchHit(passage("p_res", "src_res", sResearcher.title, 1, "تحليل الباحث حول الإثبات الإلكتروني"), SearchBackend.KEYWORD, 99.0),
            PassageSearchHit(passage("p_lec", "src_lec", sLecture.title, 1, "محاضرة حول الإثبات الإلكتروني"), SearchBackend.KEYWORD, 95.0),
            PassageSearchHit(passage("p_doc", "src_doc", sDoctrine.title, 2, "رأي فقهي حول الإثبات الإلكتروني"), SearchBackend.KEYWORD, 90.0),
            PassageSearchHit(passage("p_app", "src_app", sAppeal.title, 1, "قرار استئنافي حول الإثبات الإلكتروني"), SearchBackend.KEYWORD, 85.0),
            PassageSearchHit(passage("p_cas", "src_cas", sCassation.title, 1, "قرار تعقيبي حول الإثبات الإلكتروني"), SearchBackend.KEYWORD, 80.0),
            PassageSearchHit(passage("p_jort", "src_jort", sJort.title, 1, "نشر بالرائد الرسمي حول الإثبات الإلكتروني"), SearchBackend.KEYWORD, 70.0),
            PassageSearchHit(passage("p_leg", "src_leg", sOfficial.title, 3, "الفصل 453 مكرر حول الإثبات الإلكتروني"), SearchBackend.KEYWORD, 20.0),
            PassageSearchHit(passage("p_uncls", "src_uncls", sUnclassified.title, 1, "كتاب غير مصنف"), SearchBackend.KEYWORD, 100.0),
            PassageSearchHit(passage("p_fiqh", "src_fiqh", sIslamic.title, 1, "مصدر فقهي"), SearchBackend.KEYWORD, 100.0)
        )

        val ordered = TunisianLegalEngine.filterAndPrioritizeLegalHits(hits, sourcesById)
        assertEquals(
            listOf("p_leg", "p_jort", "p_cas", "p_app", "p_doc", "p_lec", "p_res"),
            ordered.map { it.hit.passage.resolvedPassageId() }
        )
    }

    // Test 2: Legal Provision Extraction Never Invents Missing Article Numbers
    @Test
    fun test2_provisionExtractionNeverInventsArticleNumber() {
        val withArticle = passage(
            id = "p_art_1",
            sourceId = "src_coc",
            title = "مجلة الالتزامات والعقود",
            page = 112,
            text = "الباب الثاني في البينة بالكتابة\nالفصل 453 مكرر: الوثيقة الإلكترونية هي الوثيقة المتكونة من مجموعة أحرف وأرقام..."
        )
        val extract1 = TunisianLegalEngine.extractLegalProvision(withArticle)
        assertEquals("453 مكرر", extract1.articleNumber)
        assertEquals("الثاني", extract1.chapterNumber)
        assertEquals(withArticle.text, extract1.provisionText)
        assertEquals(112L, extract1.sourcePage)

        val withoutArticle = passage(
            id = "p_art_none",
            sourceId = "src_coc",
            title = "مجلة الالتزامات والعقود",
            page = 113,
            text = "تخضع الوثيقة الإلكترونية في حفظها إلى شروط تضمن تماميتها واستمرار الاطلاع عليها."
        )
        val extract2 = TunisianLegalEngine.extractLegalProvision(withoutArticle)
        assertNull(extract2.articleNumber)
        assertEquals(withoutArticle.text, extract2.provisionText)
        assertEquals(113L, extract2.sourcePage)
    }

    // Test 3: Judicial Decision Extraction Uses "not found in source" for Absent Fields
    @Test
    fun test3_judicialDecisionExtractionUsesNotFoundInSourceForAbsentFields() {
        val partialDecision = passage(
            id = "p_jud_partial",
            sourceId = "src_jud",
            title = "مجموعة قرارات تعقيبية",
            page = 48,
            text = "أصدرت محكمة التعقيب الدائرة المدنية قرار تعقيبي عدد 14520 بتاريخ 15 مارس 2022 وحيث أن التوقيع الإلكتروني متى توفرت شروط المصادقة عليه يساوي الكتب الخطي في الحجية."
        )
        val extracted = TunisianLegalEngine.extractJudicialDecision(partialDecision)
        assertEquals("محكمة التعقيب", extracted.court)
        assertEquals("الدائرة المدنية", extracted.chamber)
        assertEquals("14520", extracted.caseNumber)
        assertEquals("15 مارس 2022", extracted.decisionDate)
        assertNotNull(extracted.reasoningExcerpt)
        // Missing fields MUST be null and explicitly tagged "not found in source"
        assertNull(extracted.legalIssue)
        assertNull(extracted.outcome)
        assertEquals(TunisianLegalEngine.NOT_FOUND_IN_SOURCE, extracted.missingFieldNotes["legalIssue"])
        assertEquals(TunisianLegalEngine.NOT_FOUND_IN_SOURCE, extracted.missingFieldNotes["outcome"])
    }

    // Test 4: Strict Distinction Enforcement (Judicial != LEGAL_TEXT, Doctrinal != LEGAL_TEXT, Researcher -> RESEARCHER_REASONING)
    @Test
    fun test4_distinctionEnforcementOverridesMisclassifiedAiClaims() = runTest {
        val legSrc = legalSource("s_leg", "مجلة الالتزامات والعقود", SourceCategory.LEGISLATION, LegalSourceClass.OFFICIAL_LEGISLATION)
        val judSrc = legalSource("s_jud", "قرار محكمة التعقيب", SourceCategory.JUDICIAL_DECISION, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_CASSATION)
        val docSrc = legalSource("s_doc", "الوسيط في الالتزامات", SourceCategory.LEGAL_BOOK, LegalSourceClass.DOCTRINAL_COMMENTARY)
        val resSrc = legalSource("s_res", "بطاقة قراءة الباحث", SourceCategory.ARTICLE, LegalSourceClass.RESEARCHER_ANALYSIS, notes = "أرى أن الفصل 453 مكرر يحتاج توسيعاً في عقود المستهلك.")

        val legPsg = passage("psg_leg", "s_leg", legSrc.title, 10, "الفصل 453 مكرر: يصح الإثبات بالوثيقة الإلكترونية.")
        val judPsg = passage("psg_jud", "s_jud", judSrc.title, 22, "وحيث اعتبرت محكمة التعقيب أن الوثيقة الإلكترونية حجة كاملة متى صودق عليها.")
        val docPsg = passage("psg_doc", "s_doc", docSrc.title, 85, "يرى الشراح أن الإثبات الإلكتروني يقوم على الموثوقية التقنية.")

        val legHit = LegalRetrievedHit(PassageSearchHit(legPsg, SearchBackend.KEYWORD, 10.0), legSrc, LegalSourceClass.OFFICIAL_LEGISLATION, LegalTemporalStatus.IN_FORCE, true, null, 1, 1)
        val judHit = LegalRetrievedHit(PassageSearchHit(judPsg, SearchBackend.KEYWORD, 9.0), judSrc, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_CASSATION, LegalTemporalStatus.IN_FORCE, true, null, 3, 6)
        val docHit = LegalRetrievedHit(PassageSearchHit(docPsg, SearchBackend.KEYWORD, 8.0), docSrc, LegalSourceClass.DOCTRINAL_COMMENTARY, LegalTemporalStatus.IN_FORCE, true, null, 4, 9)

        // Direct unit assertion on engine enforcement
        assertEquals(LegalStatementKind.JUDICIAL_INTERPRETATION, TunisianLegalEngine.enforceStatementKind(LegalStatementKind.LEGAL_TEXT, listOf(judHit)))
        assertEquals(LegalStatementKind.DOCTRINAL_OPINION, TunisianLegalEngine.enforceStatementKind(LegalStatementKind.LEGAL_TEXT, listOf(docHit)))
        assertEquals(LegalStatementKind.LEGAL_TEXT, TunisianLegalEngine.enforceStatementKind(LegalStatementKind.LEGAL_TEXT, listOf(legHit)))

        // Mock Gemini intentionally attempting to classify judicial & doctrinal claims as LEGAL_TEXT
        val mockGeminiJson = """
            {
              "hasSufficientEvidence": true,
              "legalQuestion": "ما حجية الوثيقة الإلكترونية؟",
              "appliedSources": [
                {"passageId": "psg_leg", "sourceClass": "OFFICIAL_LEGISLATION", "relevance": "أساس تشريعي"},
                {"passageId": "psg_jud", "sourceClass": "JUDICIAL_DECISION_COURT_OF_CASSATION", "relevance": "تطبيق قضائي"},
                {"passageId": "psg_doc", "sourceClass": "DOCTRINAL_COMMENTARY", "relevance": "رأي فقهي"}
              ],
              "analysisNarrative": "يعترف المشرع وفقه القضاء التونسيان بحجية الوثيقة الإلكترونية.",
              "claims": [
                {"claimText": "الوثيقة الإلكترونية معتمدة بنص الفصل 453 مكرر.", "statementKind": "LEGAL_TEXT", "passageIds": ["psg_leg"], "conflictingPassageIds": [], "confidence": "HIGH"},
                {"claimText": "تُعد الوثيقة الإلكترونية حجة كاملة عند المصادقة.", "statementKind": "LEGAL_TEXT", "passageIds": ["psg_jud"], "conflictingPassageIds": [], "confidence": "HIGH"},
                {"claimText": "يقوم الإثبات الإلكتروني على الموثوقية التقنية.", "statementKind": "LEGAL_TEXT", "passageIds": ["psg_doc"], "conflictingPassageIds": [], "confidence": "MEDIUM"}
              ],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()

        val aiService = FirebaseRasheedAiService(legalAnalysisInvoker = { mockGeminiJson })
        val researcherNotes = TunisianLegalEngine.buildResearcherReasoningClaims(listOf(resSrc), "الإثبات الإلكتروني")
        val result = aiService.analyzeTunisianLegalQuestion(
            project = testProject,
            legalQuestion = "ما حجية الوثيقة الإلكترونية؟",
            legalHits = listOf(legHit, judHit, docHit),
            researcherNotes = researcherNotes
        ).getOrThrow()

        assertTrue(result.hasSufficientEvidence)
        val legClaim = result.claims.first { it.supportingPassageIds == listOf("psg_leg") }
        val judClaim = result.claims.first { it.supportingPassageIds == listOf("psg_jud") }
        val docClaim = result.claims.first { it.supportingPassageIds == listOf("psg_doc") }
        val resClaim = result.claims.first { it.claimText.contains("بطاقة قراءة الباحث") }

        assertEquals(LegalStatementKind.LEGAL_TEXT.name, legClaim.statementKind)
        assertEquals(LegalStatementKind.JUDICIAL_INTERPRETATION.name, judClaim.statementKind)
        assertEquals(LegalStatementKind.DOCTRINAL_OPINION.name, docClaim.statementKind)
        assertEquals(LegalStatementKind.RESEARCHER_REASONING.name, resClaim.statementKind)
    }

    // Test 5: Temporal Verification Prevents Asserting In-Force When UNKNOWN or Unconfirmed
    @Test
    fun test5_temporalVerificationBlocksInForceAssertionWhenUnknownOrUnconfirmed() = runTest {
        val unknownSource = legalSource(
            id = "s_unk",
            title = "قانون قديم غير محين",
            category = SourceCategory.LEGISLATION,
            legalClass = LegalSourceClass.OFFICIAL_LEGISLATION,
            temporalStatus = LegalTemporalStatus.UNKNOWN,
            temporalConfirmed = false
        )
        val unconfirmedSource = legalSource(
            id = "s_unconf",
            title = "مشروع تنقيح",
            category = SourceCategory.LEGISLATION,
            legalClass = LegalSourceClass.AMENDMENT_TEXT,
            temporalStatus = LegalTemporalStatus.IN_FORCE,
            temporalConfirmed = false
        )
        val verifiedSource = legalSource(
            id = "s_ver",
            title = "مجلة الالتزامات والعقود",
            category = SourceCategory.LEGISLATION,
            legalClass = LegalSourceClass.OFFICIAL_LEGISLATION,
            temporalStatus = LegalTemporalStatus.IN_FORCE,
            temporalConfirmed = true
        )

        assertFalse(TunisianLegalEngine.canAssertTextInForce(unknownSource))
        assertFalse(TunisianLegalEngine.canAssertTextInForce(unconfirmedSource))
        assertTrue(TunisianLegalEngine.canAssertTextInForce(verifiedSource))
        assertNotNull(TunisianLegalEngine.temporalWarningFor(unknownSource))
        assertNotNull(TunisianLegalEngine.temporalWarningFor(unconfirmedSource))
        assertNull(TunisianLegalEngine.temporalWarningFor(verifiedSource))

        val unkHit = LegalRetrievedHit(
            hit = PassageSearchHit(passage("p_unk", "s_unk", unknownSource.title, 1, "الفصل 12: نص غير محقق زمنياً"), SearchBackend.KEYWORD, 10.0),
            source = unknownSource,
            legalSourceClass = LegalSourceClass.OFFICIAL_LEGISLATION,
            temporalStatus = LegalTemporalStatus.UNKNOWN,
            temporalConfirmed = false,
            temporalWarning = TunisianLegalEngine.temporalWarningFor(unknownSource),
            priorityTier = 1,
            priorityRank = 1
        )
        val mockJson = """
            {
              "hasSufficientEvidence": true,
              "legalQuestion": "هل الفصل 12 نافذ؟",
              "appliedSources": [{"passageId": "p_unk", "sourceClass": "OFFICIAL_LEGISLATION", "relevance": "نص تشريعي"}],
              "analysisNarrative": "النص وارد في القانون رقم 12 وتحتاج حالته الزمنية لتأكيد.",
              "claims": [
                {"claimText": "ورد الفصل 12 في الوثيقة.", "statementKind": "LEGAL_TEXT", "passageIds": ["p_unk"], "conflictingPassageIds": [], "confidence": "HIGH"}
              ],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()
        val aiService = FirebaseRasheedAiService(legalAnalysisInvoker = { mockJson })
        val res = aiService.analyzeTunisianLegalQuestion(testProject, "هل الفصل 12 نافذ؟", listOf(unkHit)).getOrThrow()

        assertTrue(res.temporalDisclaimer.contains("UNKNOWN") || res.temporalDisclaimer.contains("غير مؤكدة"))
        assertTrue(res.uncertainties.any { it.issue.contains("تحفظ زمني") })
        assertEquals(LegalVerificationLevel.PARTIALLY_VERIFIED.name, res.claims.first().verificationStatus)
    }

    // Test 6: Conflicting Sources Are Retained With conflictingPassageIds Without Auto-Resolution
    @Test
    fun test6_conflictingSourcesRetainedWithoutAutoResolution() = runTest {
        val srcA = legalSource("s_a", "حكم استئنافي أول", SourceCategory.JUDICIAL_DECISION, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_APPEAL)
        val srcB = legalSource("s_b", "حكم استئنافي ثانٍ", SourceCategory.JUDICIAL_DECISION, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_APPEAL)

        val psgA = passage("p_a", "s_a", srcA.title, 3, "يجوز إثبات العقد التجاري بالبريد الإلكتروني دون توقيع مصادق عليه.")
        val psgB = passage("p_b", "s_b", srcB.title, 7, "لا يجوز إثبات العقد بالبريد الإلكتروني العادي لعدم استيفاء التوقيع المصادق عليه.")

        val hitA = LegalRetrievedHit(PassageSearchHit(psgA, SearchBackend.KEYWORD, 10.0), srcA, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_APPEAL, LegalTemporalStatus.IN_FORCE, true, null, 3, 7)
        val hitB = LegalRetrievedHit(PassageSearchHit(psgB, SearchBackend.KEYWORD, 10.0), srcB, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_APPEAL, LegalTemporalStatus.IN_FORCE, true, null, 3, 7)

        val detected = TunisianLegalEngine.detectConflictingPassages(listOf(hitA, hitB))
        assertTrue(detected["p_a"].orEmpty().contains("p_b"))
        assertTrue(detected["p_b"].orEmpty().contains("p_a"))

        val mockJson = """
            {
              "hasSufficientEvidence": true,
              "legalQuestion": "هل يجوز الإثبات بالبريد الإلكتروني؟",
              "appliedSources": [
                {"passageId": "p_a", "sourceClass": "JUDICIAL_DECISION_COURT_OF_APPEAL", "relevance": "اتجاه مجيز"},
                {"passageId": "p_b", "sourceClass": "JUDICIAL_DECISION_COURT_OF_APPEAL", "relevance": "اتجاه مانع"}
              ],
              "analysisNarrative": "يوجد اتجاهان قضائيان متعارضان حول حجية البريد الإلكتروني العادي.",
              "claims": [
                {"claimText": "الاتجاه الأول يجيز إثبات العقد التجاري بالبريد الإلكتروني.", "statementKind": "JUDICIAL_INTERPRETATION", "passageIds": ["p_a"], "conflictingPassageIds": [], "confidence": "MEDIUM"},
                {"claimText": "الاتجاه الثاني يمنع الإثبات بالبريد الإلكتروني العادي.", "statementKind": "JUDICIAL_INTERPRETATION", "passageIds": ["p_b"], "conflictingPassageIds": [], "confidence": "MEDIUM"}
              ],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()
        val aiService = FirebaseRasheedAiService(legalAnalysisInvoker = { mockJson })
        val result = aiService.analyzeTunisianLegalQuestion(
            project = testProject,
            legalQuestion = "هل يجوز الإثبات بالبريد الإلكتروني؟",
            legalHits = listOf(hitA, hitB)
        ).getOrThrow()

        assertEquals(2, result.claims.size)
        assertTrue(result.claims[0].conflictingPassageIds.contains("p_b"))
        assertTrue(result.claims[1].conflictingPassageIds.contains("p_a"))
        assertTrue(result.uncertainties.any { it.issue.contains("تعارض") })
    }

    // Test 7: Insufficient Evidence Returns Explicit Arabic Fallback Message
    @Test
    fun test7_insufficientEvidenceReturnsExactFallbackMessage() = runTest {
        val aiService = FirebaseRasheedAiService(
            legalAnalysisInvoker = {
                // Simulate ungrounded claim pointing to nonexistent passageId -> must be dropped
                """
                {
                  "hasSufficientEvidence": true,
                  "legalQuestion": "سؤال بلا دليل",
                  "appliedSources": [],
                  "analysisNarrative": "اختلاق غير مسند",
                  "claims": [
                    {"claimText": "ادعاء مختلق", "statementKind": "AI_ANALYSIS", "passageIds": ["nonexistent_id"], "conflictingPassageIds": [], "confidence": "LOW"}
                  ],
                  "uncertainties": [],
                  "missingEvidence": []
                }
                """.trimIndent()
            }
        )

        // Case A: empty hits
        val emptyRes = aiService.analyzeTunisianLegalQuestion(testProject, "ما حكم العملات الرقمية؟", emptyList()).getOrThrow()
        assertFalse(emptyRes.hasSufficientEvidence)
        assertEquals(FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE, emptyRes.analysisNarrative)

        // Case B: hits present, but Gemini produces zero grounded claims
        val src = legalSource("s_1", "مجلة الالتزامات", SourceCategory.LEGISLATION, LegalSourceClass.OFFICIAL_LEGISLATION)
        val hit = LegalRetrievedHit(
            hit = PassageSearchHit(passage("p_real", "s_1", src.title, 1, "الفصل 1"), SearchBackend.KEYWORD, 1.0),
            source = src,
            legalSourceClass = LegalSourceClass.OFFICIAL_LEGISLATION,
            temporalStatus = LegalTemporalStatus.IN_FORCE,
            temporalConfirmed = true,
            temporalWarning = null,
            priorityTier = 1,
            priorityRank = 1
        )
        val ungroundedRes = aiService.analyzeTunisianLegalQuestion(testProject, "ما حكم العملات الرقمية؟", listOf(hit)).getOrThrow()
        assertFalse(ungroundedRes.hasSufficientEvidence)
        assertEquals(FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE, ungroundedRes.analysisNarrative)
        assertTrue(ungroundedRes.claims.isEmpty())
    }

    // Test 8: ViewModel Legal Search + Session Save + Compose UI Renders 5 Labeled Sections
    @Test
    fun test8_viewModelLegalSearchAndUiDisplaysFiveSectionsAndMissingNotes() = runTest {
        val fakeRepo = FakeTunisianLawRepository(
            FirebaseFirestore.getInstance(),
            FirebaseAuth.getInstance(),
            testProject
        )
        val legSrc = legalSource("s_leg_ui", "مجلة الالتزامات والعقود", SourceCategory.LEGISLATION, LegalSourceClass.OFFICIAL_LEGISLATION)
        val judSrc = legalSource("s_jud_ui", "قرار تعقيبي", SourceCategory.JUDICIAL_DECISION, LegalSourceClass.JUDICIAL_DECISION_COURT_OF_CASSATION)
        val docSrc = legalSource("s_doc_ui", "شرح القانون المدني", SourceCategory.LEGAL_BOOK, LegalSourceClass.DOCTRINAL_COMMENTARY)
        val resSrc = legalSource("s_res_ui", "ملاحظات الباحث", SourceCategory.ARTICLE, LegalSourceClass.RESEARCHER_ANALYSIS, notes = "ملاحظة الباحث حول التوازن العقدي.")
        val sources = listOf(legSrc, judSrc, docSrc, resSrc)
        fakeRepo.sourcesFlow.value = sources

        val passages = listOf(
            passage("p_leg_ui", "s_leg_ui", legSrc.title, 12, "الفصل 453 مكرر: يصح التوقيع الإلكتروني في العقود."),
            passage("p_jud_ui", "s_jud_ui", judSrc.title, 4, "أصدرت محكمة التعقيب قراراً في التوقيع الإلكتروني وحيث أن المصادقة شرط للحجية."),
            passage("p_doc_ui", "s_doc_ui", docSrc.title, 33, "يرى الفقه أن التوقيع الإلكتروني يقتضي شهادة مصادقة إلكترونية.")
        )

        val mockJson = """
            {
              "hasSufficientEvidence": true,
              "legalQuestion": "التوقيع الإلكتروني",
              "appliedSources": [
                {"passageId": "p_leg_ui", "sourceClass": "OFFICIAL_LEGISLATION", "relevance": "نص تشريعي"},
                {"passageId": "p_jud_ui", "sourceClass": "JUDICIAL_DECISION_COURT_OF_CASSATION", "relevance": "تأويل قضائي"},
                {"passageId": "p_doc_ui", "sourceClass": "DOCTRINAL_COMMENTARY", "relevance": "رأي فقهي"}
              ],
              "analysisNarrative": "يستند النظام التونسي إلى الفصل 453 مكرر وموقف محكمة التعقيب.",
              "claims": [
                {"claimText": "ينص الفصل 453 مكرر على حجية التوقيع الإلكتروني.", "statementKind": "LEGAL_TEXT", "passageIds": ["p_leg_ui"], "conflictingPassageIds": [], "confidence": "HIGH"},
                {"claimText": "اشترطت محكمة التعقيب المصادقة للحجية.", "statementKind": "JUDICIAL_INTERPRETATION", "passageIds": ["p_jud_ui"], "conflictingPassageIds": [], "confidence": "HIGH"},
                {"claimText": "يربط الفقه الحجية بشهادة المصادقة.", "statementKind": "DOCTRINAL_OPINION", "passageIds": ["p_doc_ui"], "conflictingPassageIds": [], "confidence": "MEDIUM"},
                {"claimText": "يوصى بالمواءمة التقنية مع القانون المقارن.", "statementKind": "AI_ANALYSIS", "passageIds": ["p_leg_ui", "p_jud_ui"], "conflictingPassageIds": [], "confidence": "MEDIUM"}
              ],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()

        val vm = WorkspaceViewModel(
            repository = fakeRepo,
            aiService = FirebaseRasheedAiService(legalAnalysisInvoker = { mockJson }),
            currentUserId = testProject.userId,
            projectId = testProject.id
        )

        vm.searchTunisianLegalSources(
            query = "التوقيع الإلكتروني",
            backend = SearchBackend.KEYWORD,
            overridePassages = passages,
            overrideSources = sources
        )
        advanceUntilIdle()

        val hits = vm.legalRetrievedHits.value
        assertEquals(3, hits.size)
        assertEquals("p_leg_ui", hits[0].hit.passage.resolvedPassageId())
        assertEquals("p_jud_ui", hits[1].hit.passage.resolvedPassageId())
        assertEquals("p_doc_ui", hits[2].hit.passage.resolvedPassageId())
        // Absent judicial outcome must be marked "not found in source"
        assertEquals(
            TunisianLegalEngine.NOT_FOUND_IN_SOURCE,
            hits[1].judicialExtract?.missingFieldNotes?.get("outcome")
        )

        vm.runTunisianLegalAnalysis(testProject, "التوقيع الإلكتروني", overrideHits = hits, overrideSources = sources)
        advanceUntilIdle()

        val analysisState = vm.legalAnalysisState.value as AiActionState.Success
        assertEquals(1, fakeRepo.savedAnalyses.size)

        composeRule.setContent {
            RasheedTheme {
                TunisianLawModule(
                    project = testProject,
                    sources = sources,
                    indexedPassages = passages,
                    selectedClassFilter = null,
                    selectedTemporalFilter = null,
                    retrievedHits = hits,
                    acceptedPassageIds = emptySet(),
                    rejectedPassageIds = emptySet(),
                    legalAnalysisState = analysisState,
                    legalAnalysesHistory = fakeRepo.savedAnalyses,
                    isSearchingLegal = false,
                    isBusy = false,
                    onAssignLegalClass = { _, _, _ -> },
                    onUpdateTemporalStatus = { _, _, _, _, _, _, _, _ -> },
                    onSelectClassFilter = {},
                    onSelectTemporalFilter = {},
                    onRunLegalSearch = { _, _ -> },
                    onAcceptPassage = {},
                    onRejectPassage = {},
                    onClearPassageDecision = {},
                    onRunLegalAnalysis = {}
                )
            }
        }

        composeRule.onNodeWithTag("legal_analysis_panel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("section_legal_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("section_judicial_interpretation").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("section_doctrinal_opinion").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("section_researcher_reasoning").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("section_ai_analysis").performScrollTo().assertIsDisplayed()
    }

    // Test 11: Live Gemini Tunisian Legal Analysis (requires real Firebase config)
    @Ignore("requires real Firebase config")
    @Test
    fun test11_liveGeminiTunisianLegalAnalysis() = runTest {
        val liveService = FirebaseRasheedAiService()
        val legSrc = legalSource("s_live", "مجلة الالتزامات والعقود", SourceCategory.LEGISLATION, LegalSourceClass.OFFICIAL_LEGISLATION)
        val psg = passage("p_live", "s_live", legSrc.title, 10, "الفصل 453 مكرر: للوثيقة الإلكترونية نفس القوة الثبوتية للكتب غير الرسمي.")
        val hit = LegalRetrievedHit(
            hit = PassageSearchHit(psg, SearchBackend.KEYWORD, 10.0),
            source = legSrc,
            legalSourceClass = LegalSourceClass.OFFICIAL_LEGISLATION,
            temporalStatus = LegalTemporalStatus.IN_FORCE,
            temporalConfirmed = true,
            temporalWarning = null,
            priorityTier = 1,
            priorityRank = 1
        )
        val result = liveService.analyzeTunisianLegalQuestion(
            project = testProject,
            legalQuestion = "ما القوة الثبوتية للوثيقة الإلكترونية؟",
            legalHits = listOf(hit)
        )
        assertTrue(result.isSuccess)
    }
}
