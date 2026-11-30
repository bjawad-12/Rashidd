package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseRasheedAiService
import com.example.data.ai.IslamicAnalysisResult
import com.example.data.repository.ResearchRepository
import com.example.domain.model.AiInterventionLog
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
import com.example.domain.model.IslamicRetrievedHit
import com.example.domain.model.IslamicUncertainty
import com.example.domain.model.IslamicWorkGenre
import com.example.domain.model.MadhhabPositionEntry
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
import com.example.domain.model.UniversityGuideDocument
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.IslamicStudiesModule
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
class IslamicResearchEngineAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context

    private val testProject = ResearchProject(
        id = "proj_islamic_fiqh",
        userId = "user_islamic_1",
        title = "أثر الغرر في عقود المعاوضات بين الفقه المالكي والشافعي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.ISLAMIC_STUDIES.name,
        legalSystemOrMadhhab = "فقه مقارن",
        language = ResearchLanguage.ARABIC.name
    )

    private class FakeIslamicRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        private val project: ResearchProject
    ) : ResearchRepository(db, auth) {
        val sourcesFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val islamicAnalysesFlow = MutableStateFlow<List<IslamicAnalysisSession>>(emptyList())
        val savedIslamicAnalyses = mutableListOf<IslamicAnalysisSession>()
        var metadataAssignmentsCount = 0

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

        override fun observeIslamicAnalyses(userId: String, projectId: String): Flow<List<IslamicAnalysisSession>> =
            islamicAnalysesFlow

        override suspend fun assignIslamicSourceMetadata(
            userId: String,
            projectId: String,
            sourceId: String,
            madhhab: IslamicMadhhab?,
            madhhabConfirmed: Boolean,
            authorSchool: IslamicMadhhab?,
            workGenre: IslamicWorkGenre?,
            editionName: String?,
            editionYear: String?,
            editorName: String?,
            publisherName: String?,
            volumeCount: String?,
            numberingSystem: HeritageNumberingSystem?
        ): Result<Unit> {
            metadataAssignmentsCount++
            return Result.success(Unit)
        }

        override suspend fun saveIslamicAnalysis(
            userId: String,
            projectId: String,
            session: IslamicAnalysisSession
        ): Result<String> {
            val id = session.resolvedAnalysisId().ifBlank { "ia_${savedIslamicAnalyses.size + 1}" }
            val stored = session.copy(id = id, analysisId = id)
            savedIslamicAnalyses.add(stored)
            islamicAnalysesFlow.value = listOf(stored) + islamicAnalysesFlow.value
            return Result.success(id)
        }
    }

    private fun createViewModel(
        aiService: FirebaseRasheedAiService = FirebaseRasheedAiService()
    ): Pair<WorkspaceViewModel, FakeIslamicRepository> {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakeIslamicRepository(db, auth, testProject)
        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = aiService,
            currentUserId = "user_islamic_1",
            projectId = "proj_islamic_fiqh"
        )
        return vm to repo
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
    fun acceptance1_madhhabFilteringAndFidelityNeverMisattributesMaliki() {
        val malikiSource = SourceRecord(
            id = "src_maliki",
            sourceId = "src_maliki",
            sourceType = SourceCategory.FIQH_USUL.name,
            title = "المدونة الكبرى",
            author = "الإمام سحنون",
            madhhab = IslamicMadhhab.MALIKI.name,
            madhhabConfirmed = false,
            workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
            numberingSystem = HeritageNumberingSystem.PAGE.name
        )
        val hanafiSource = SourceRecord(
            id = "src_hanafi",
            sourceId = "src_hanafi",
            sourceType = SourceCategory.FIQH_USUL.name,
            title = "بدائع الصنائع",
            author = "الكاساني",
            madhhab = IslamicMadhhab.HANAFI.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
            numberingSystem = HeritageNumberingSystem.PAGE.name
        )
        val pMaliki = SourcePassage(
            passageId = "psg_m1",
            sourceId = "src_maliki",
            documentTitle = "المدونة الكبرى",
            pageNumber = 42,
            text = "لا يجوز بيع الغرر في المعاوضات عند المالكية."
        )
        val pHanafi = SourcePassage(
            passageId = "psg_h1",
            sourceId = "src_hanafi",
            documentTitle = "بدائع الصنائع",
            pageNumber = 18,
            text = "يشترط معلومية المبيع وانتفاء الغرر الفاحش."
        )
        val rawHits = listOf(
            PassageSearchHit(passage = pMaliki, backend = SearchBackend.KEYWORD, score = 0.9),
            PassageSearchHit(passage = pHanafi, backend = SearchBackend.KEYWORD, score = 0.8)
        )
        val filtered = IslamicResearchEngine.filterAndInspectIslamicHits(
            hits = rawHits,
            sourcesById = mapOf("src_maliki" to malikiSource, "src_hanafi" to hanafiSource),
            madhhabFilters = setOf(IslamicMadhhab.MALIKI)
        )

        assertEquals(1, filtered.size)
        assertEquals(IslamicMadhhab.MALIKI, filtered.first().madhhab)

        // Even if model JSON mistakenly tries to attribute Maliki passage to HANAFI, verification enforces MALIKI
        val forgedJson = """
            {
              "hasSufficientEvidence": true,
              "appliedSources": [{"passageId": "psg_m1", "madhhab": "HANAFI", "sourceLabel": "MATN", "relevance": "دليل"}],
              "madhhabPositions": [{"madhhab": "HANAFI", "scholarOrSource": "سحنون", "positionText": "يمنع بيع الغرر.", "isScholarPersonalPosition": false, "supportingPassageIds": ["psg_m1"]}],
              "disagreements": [],
              "analysisNarrative": "تقرير القول في بيع الغرر.",
              "claims": [{"claimText": "المذهب المالكي يمنع بيع الغرر.", "claimType": "MADHHAB", "madhhabAttribution": "HANAFI", "passageIds": ["psg_m1"], "conflictingPassageIds": [], "confidence": "HIGH"}],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()

        val ai = FirebaseRasheedAiService()
        val result = ai.parseAndVerifyIslamicResult(forgedJson, "حكم بيع الغرر", filtered)
        assertTrue(result.hasSufficientEvidence)
        assertEquals(IslamicMadhhab.MALIKI.name, result.claims.first().madhhabAttribution)
        assertEquals(IslamicMadhhab.MALIKI.name, result.madhhabPositions.first().madhhab)
        // Because madhhabConfirmed == false, an explicit confirmation warning must appear in uncertainties
        assertTrue(result.uncertainties.any { it.issue.contains("تأكيد المذهب مطلوب") })
    }

    @Test
    fun acceptance2_sourceLayerDistinctionSeparatesMatnFromSharhHashiyaTahqiqTakhrij() {
        val shafiiBook = SourceRecord(
            id = "src_shafii",
            sourceId = "src_shafii",
            sourceType = SourceCategory.ISLAMIC_HERITAGE.name,
            title = "المجموع شرح المهذب",
            author = "الشيرازي / النووي",
            madhhab = IslamicMadhhab.SHAFI_I.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
            numberingSystem = HeritageNumberingSystem.PAGE.name
        )
        val pMatn = SourcePassage(
            passageId = "p_matn",
            sourceId = "src_shafii",
            pageNumber = 10,
            text = "قال المصنف: لا يصح بيع المعدوم."
        )
        val pSharh = SourcePassage(
            passageId = "p_sharh",
            sourceId = "src_shafii",
            pageNumber = 11,
            text = "الشرح: قوله لا يصح أي لا ينعقد إلا في السلم بشروطه."
        )
        val pHashiya = SourcePassage(
            passageId = "p_hashiya",
            sourceId = "src_shafii",
            pageNumber = 12,
            text = "حاشية: قوله في الشرح محمول على الغرر الفاحش."
        )
        val pTahqiq = SourcePassage(
            passageId = "p_tahqiq",
            sourceId = "src_shafii",
            pageNumber = 12,
            text = "تعليق المحقق: سقطت هذه اللفظة من نسخة دار الكتب."
        )
        val pTakhrij = SourcePassage(
            passageId = "p_takhrij",
            sourceId = "src_shafii",
            pageNumber = 13,
            text = "تخريج: أخرجه مسلم في صحيحه كتاب البيوع."
        )

        assertEquals(IslamicPassageLabel.MATN, IslamicResearchEngine.classifyPassageLabel(pMatn, shafiiBook))
        assertEquals(IslamicPassageLabel.SHARH, IslamicResearchEngine.classifyPassageLabel(pSharh, shafiiBook))
        assertEquals(IslamicPassageLabel.HASHIYA, IslamicResearchEngine.classifyPassageLabel(pHashiya, shafiiBook))
        assertEquals(IslamicPassageLabel.TAHQIQ_NOTE, IslamicResearchEngine.classifyPassageLabel(pTahqiq, shafiiBook))
        assertEquals(IslamicPassageLabel.TAKHRIJ, IslamicResearchEngine.classifyPassageLabel(pTakhrij, shafiiBook))

        // Filtering out TAHQIQ_NOTE hides editor note while keeping SHARH
        val visibleHits = IslamicResearchEngine.filterAndInspectIslamicHits(
            hits = listOf(pMatn, pSharh, pTahqiq).map { PassageSearchHit(it, SearchBackend.KEYWORD, 1.0) },
            sourcesById = mapOf("src_shafii" to shafiiBook),
            visibleLabels = setOf(IslamicPassageLabel.MATN, IslamicPassageLabel.SHARH)
        )
        assertEquals(2, visibleHits.size)
        assertTrue(visibleHits.none { it.passageLabel == IslamicPassageLabel.TAHQIQ_NOTE })

        // SHARH passage must produce POSITION (not AI_SYNTHESIS) and explicit attributionNote separating from MATN
        val ai = FirebaseRasheedAiService()
        val sharhJson = """
            {
              "hasSufficientEvidence": true,
              "appliedSources": [{"passageId": "p_sharh", "madhhab": "SHAFI_I", "sourceLabel": "SHARH", "relevance": "شرح"}],
              "madhhabPositions": [],
              "disagreements": [],
              "analysisNarrative": "تقييد الشارح لقول المصنف.",
              "claims": [{"claimText": "الشارح يقيد البطلان بغير السلم.", "claimType": "AI_SYNTHESIS", "madhhabAttribution": "SHAFI_I", "passageIds": ["p_sharh"], "conflictingPassageIds": [], "confidence": "HIGH"}],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()
        val result = ai.parseAndVerifyIslamicResult(sharhJson, "حكم بيع المعدوم", visibleHits)
        val sharhClaim = result.claims.first()
        assertEquals(IslamicClaimType.POSITION.name, sharhClaim.claimType)
        assertTrue(sharhClaim.attributionNote.contains("يُفصل عن متن المؤلف الأصلي"))
    }

    @Test
    fun acceptance3_heritageUnknownNumberingNeverClaimsSpecificPageAndFlagsVerification() {
        val unknownEditionSource = SourceRecord(
            id = "src_heritage_unknown",
            sourceId = "src_heritage_unknown",
            sourceType = SourceCategory.ISLAMIC_HERITAGE.name,
            title = "الأم للشافعي (نسخة غير موثقة)",
            author = "الإمام الشافعي",
            madhhab = IslamicMadhhab.SHAFI_I.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
            numberingSystem = HeritageNumberingSystem.UNKNOWN.name
        )
        val assessment = IslamicResearchEngine.assessHeritageCitation(unknownEditionSource)
        assertTrue(assessment.requiresPageVerification)
        assertFalse(assessment.isEditionComplete)
        assertEquals(IslamicResearchEngine.PAGE_VERIFICATION_FLAG, assessment.pageVerificationNotice)

        val passage = SourcePassage(
            passageId = "psg_u1",
            sourceId = "src_heritage_unknown",
            pageNumber = 99,
            text = "لا يجوز بيع ما ليس عند الإنسان."
        )
        val hits = IslamicResearchEngine.filterAndInspectIslamicHits(
            hits = listOf(PassageSearchHit(passage, SearchBackend.KEYWORD, 0.9)),
            sourcesById = mapOf("src_heritage_unknown" to unknownEditionSource)
        )
        assertEquals(1, hits.size)
        assertNull(hits.first().displayPageNumber)
        assertEquals(IslamicResearchEngine.PAGE_VERIFICATION_FLAG, hits.first().pageDisplayLabel)

        val ai = FirebaseRasheedAiService()
        val json = """
            {
              "hasSufficientEvidence": true,
              "appliedSources": [{"passageId": "psg_u1", "madhhab": "SHAFI_I", "sourceLabel": "MATN", "relevance": "نص"}],
              "madhhabPositions": [],
              "disagreements": [],
              "analysisNarrative": "حكم بيع ما ليس عندك.",
              "claims": [{"claimText": "يمتنع بيع ما ليس مملوكاً.", "claimType": "QUOTE", "madhhabAttribution": "SHAFI_I", "passageIds": ["psg_u1"], "conflictingPassageIds": [], "confidence": "HIGH"}],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()
        val res = ai.parseAndVerifyIslamicResult(json, "بيع ما ليس عندك", hits)
        assertNull(res.appliedSources.first().pageNumber)
        assertTrue(res.appliedSources.first().pageVerificationRequired)
        assertTrue(res.uncertainties.any { it.reason == IslamicResearchEngine.PAGE_VERIFICATION_FLAG })
    }

    @Test
    fun acceptance4_hadithPreservesIsnadNarrationsAndBlocksUngradedAssertions() {
        val hadithSource = SourceRecord(
            id = "src_hadith",
            sourceId = "src_hadith",
            sourceType = SourceCategory.HADITH_TAFSIR.name,
            title = "سنن الترمذي",
            author = "الإمام الترمذي",
            madhhab = IslamicMadhhab.UNSPECIFIED.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.HADITH_COLLECTION.name,
            numberingSystem = HeritageNumberingSystem.HADITH_NUMBER.name
        )
        val gradedPassage = SourcePassage(
            passageId = "psg_h_graded",
            sourceId = "src_hadith",
            pageNumber = 123,
            text = "حدثنا أبو كريب حدثنا وكيع عن سفيان عن أبي الزناد عن الأعرج عن أبي هريرة قال رسول الله صلى الله عليه وسلم: نهى النبي عن بيع الحصاة وعن بيع الغرر. قال الترمذي: حسن صحيح.\nوفي رواية حدثنا قتيبة عن مالك بلفظ مقارب."
        )
        val ungradedPassage = SourcePassage(
            passageId = "psg_h_ungraded",
            sourceId = "src_hadith",
            pageNumber = 124,
            text = "حدثنا فلان عن أبيه عن النبي صلى الله عليه وسلم: لا تبع ما ليس عندك."
        )

        val assessment = IslamicResearchEngine.assessHeritageCitation(hadithSource)
        val gradedExtract = IslamicResearchEngine.extractHadithDetails(gradedPassage, hadithSource, assessment)
        assertNotNull(gradedExtract)
        assertTrue(gradedExtract!!.isnadText!!.contains("حدثنا أبو كريب"))
        assertTrue(gradedExtract.isnadText.orEmpty().contains("أبي هريرة"))
        assertEquals(2, gradedExtract.narrations.size)
        assertEquals("حسن صحيح", gradedExtract.grading)
        assertEquals("الترمذي", gradedExtract.gradedByMuhaddith)

        val ungradedExtract = IslamicResearchEngine.extractHadithDetails(ungradedPassage, hadithSource, assessment)
        assertNotNull(ungradedExtract)
        assertNull(ungradedExtract!!.grading)
        assertNull(ungradedExtract.gradedByMuhaddith)

        // Ensure parseAndVerifyIslamicResult rejects model hallucinating "حديث صحيح" on ungraded passage
        val ungradedHits = IslamicResearchEngine.filterAndInspectIslamicHits(
            hits = listOf(PassageSearchHit(ungradedPassage, SearchBackend.KEYWORD, 0.9)),
            sourcesById = mapOf("src_hadith" to hadithSource)
        )
        val ai = FirebaseRasheedAiService()
        val hallucinatedGradeJson = """
            {
              "hasSufficientEvidence": true,
              "appliedSources": [{"passageId": "psg_h_ungraded", "madhhab": "UNSPECIFIED", "sourceLabel": "MATN", "relevance": "حديث"}],
              "madhhabPositions": [],
              "disagreements": [],
              "analysisNarrative": "الحديث وارد في النهي.",
              "claims": [{"claimText": "الحديث صحيح السند بلفظ لا تبع ما ليس عندك.", "claimType": "QUOTE", "madhhabAttribution": "UNSPECIFIED", "passageIds": ["psg_h_ungraded"], "conflictingPassageIds": [], "confidence": "HIGH"}],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()
        val res = ai.parseAndVerifyIslamicResult(hallucinatedGradeJson, "بيع ما ليس عندك", ungradedHits)
        // Ungrounded grading claim must be dropped & uncertainty added
        assertFalse(res.hasSufficientEvidence)
        assertEquals(FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE, res.analysisNarrative)
        assertTrue(res.uncertainties.any { it.issue.contains("حكم على الحديث دون محدّث مسمّى") })
    }

    @Test
    fun acceptance5_usulAndQawaidPreservePrincipleDalilExceptionsAndScopeWarning() {
        val usulSource = SourceRecord(
            id = "src_usul",
            sourceId = "src_usul",
            sourceType = SourceCategory.FIQH_USUL.name,
            title = "الأشباه والنظائر",
            author = "السيوطي",
            madhhab = IslamicMadhhab.SHAFI_I.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.QAWAID.name,
            numberingSystem = HeritageNumberingSystem.PAGE.name
        )
        val usulPassage = SourcePassage(
            passageId = "psg_q1",
            sourceId = "src_usul",
            pageNumber = 88,
            text = "القاعدة: المشقة تجلب التيسير.\nالدليل: قوله تعالى يريد الله بكم اليسر.\nويستثنى من ذلك المشقة المعتادة في التكاليف."
        )
        val extract = IslamicResearchEngine.extractUsulQawaidDetails(usulPassage, usulSource)
        assertNotNull(extract)
        assertTrue(extract!!.principleText!!.contains("المشقة تجلب التيسير"))
        assertTrue(extract.citedDalil!!.contains("يريد الله بكم اليسر"))
        assertEquals(1, extract.exceptions.size)
        assertTrue(extract.exceptions.first().contains("المشقة المعتادة"))
        assertTrue(extract.scopeWarning.contains("نطاقها واستثناءاتها"))
    }

    @Test
    fun acceptance6_disagreementsPreservedAndUngroundedIjmaBlocked() {
        val hanbaliSource = SourceRecord(
            id = "src_hanbali",
            sourceId = "src_hanbali",
            sourceType = SourceCategory.FIQH_USUL.name,
            title = "المغني",
            author = "ابن قدامة",
            madhhab = IslamicMadhhab.HANBALI.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.KHILAF.name,
            numberingSystem = HeritageNumberingSystem.PAGE.name
        )
        val malikiSource = SourceRecord(
            id = "src_maliki_2",
            sourceId = "src_maliki_2",
            sourceType = SourceCategory.FIQH_USUL.name,
            title = "حاشية الدسوقي",
            author = "الدسوقي",
            madhhab = IslamicMadhhab.MALIKI.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
            numberingSystem = HeritageNumberingSystem.PAGE.name
        )
        val p1 = SourcePassage(
            passageId = "psg_hb",
            sourceId = "src_hanbali",
            pageNumber = 50,
            text = "يجوز بيع المعاطاة في المحقرات عند الحنابلة."
        )
        val p2 = SourcePassage(
            passageId = "psg_ml",
            sourceId = "src_maliki_2",
            pageNumber = 60,
            text = "لا يجوز البيع مع الجهالة الفاحشة بالثمن."
        )
        val hits = IslamicResearchEngine.filterAndInspectIslamicHits(
            hits = listOf(
                PassageSearchHit(p1, SearchBackend.KEYWORD, 0.9),
                PassageSearchHit(p2, SearchBackend.KEYWORD, 0.8)
            ),
            sourcesById = mapOf("src_hanbali" to hanbaliSource, "src_maliki_2" to malikiSource)
        )

        val ai = FirebaseRasheedAiService()
        val ungroundedIjmaJson = """
            {
              "hasSufficientEvidence": true,
              "appliedSources": [
                {"passageId": "psg_hb", "madhhab": "HANBALI", "sourceLabel": "MATN", "relevance": "جواز"},
                {"passageId": "psg_ml", "madhhab": "MALIKI", "sourceLabel": "MATN", "relevance": "منع"}
              ],
              "madhhabPositions": [],
              "disagreements": [],
              "analysisNarrative": "دراسة المسألة بين المذهبين.",
              "claims": [
                {"claimText": "أجمع العلماء على جواز المعاطاة مطلقاً.", "claimType": "MADHHAB", "madhhabAttribution": "COMPARATIVE", "passageIds": ["psg_hb"], "conflictingPassageIds": [], "confidence": "HIGH"},
                {"claimText": "يجوز بيع المعاطاة في المحقرات عند الحنابلة.", "claimType": "MADHHAB", "madhhabAttribution": "HANBALI", "passageIds": ["psg_hb"], "conflictingPassageIds": ["psg_ml"], "confidence": "HIGH"}
              ],
              "uncertainties": [],
              "missingEvidence": []
            }
        """.trimIndent()
        val result = ai.parseAndVerifyIslamicResult(ungroundedIjmaJson, "بيع المعاطاة", hits)

        // Ungrounded ijma' claim is stripped; Hanbali claim & cross-madhhab disagreement are preserved
        assertEquals(1, result.claims.size)
        assertTrue(result.claims.first().claimText.contains("الحنابلة"))
        assertTrue(result.disagreements.any { it.scope == "CROSS_MADHHAB" })
        assertTrue(result.uncertainties.any { it.issue.contains("دعوى إجماع غير مسندة") })

        // Insufficient evidence when hits list is empty returns exact insufficient evidence string
        runTest {
            val emptyRes = ai.analyzeIslamicResearchQuestion(testProject, "مسألة بلا مصادر", emptyList())
            assertTrue(emptyRes.isSuccess)
            val data = emptyRes.getOrThrow()
            assertFalse(data.hasSufficientEvidence)
            assertEquals(FirebaseRasheedAiService.INSUFFICIENT_EVIDENCE_MESSAGE, data.analysisNarrative)
        }
    }

    @Test
    fun acceptance7_viewModelEnforcesCrossEngineIsolationAndSeparatesResearcherNotes() = runTest {
        val invoker: suspend (String) -> String? = {
            """
            {
              "hasSufficientEvidence": true,
              "appliedSources": [{"passageId": "psg_fiqh_1", "madhhab": "MALIKI", "sourceLabel": "MATN", "relevance": "سند فقهي"}],
              "madhhabPositions": [{"madhhab": "MALIKI", "scholarOrSource": "ابن رشد", "positionText": "شروط السلم المعلومة.", "isScholarPersonalPosition": false, "supportingPassageIds": ["psg_fiqh_1"]}],
              "disagreements": [],
              "analysisNarrative": "يتضح من النص المالكي اشتراط الأجل المعلوم في السلم.",
              "claims": [{"claimText": "يشترط المالكية أجلاً معلوماً في السلم.", "claimType": "MADHHAB", "madhhabAttribution": "MALIKI", "passageIds": ["psg_fiqh_1"], "conflictingPassageIds": [], "confidence": "HIGH"}],
              "uncertainties": [],
              "missingEvidence": []
            }
            """.trimIndent()
        }
        val (vm, repo) = createViewModel(FirebaseRasheedAiService(islamicAnalysisInvoker = invoker))

        val legalSource = SourceRecord(
            id = "src_legal_only",
            sourceId = "src_legal_only",
            sourceType = SourceCategory.LEGISLATION.name,
            title = "مجلة الالتزامات والعقود",
            author = "الجمهورية التونسية"
        )
        val islamicSource = SourceRecord(
            id = "src_fiqh_1",
            sourceId = "src_fiqh_1",
            sourceType = SourceCategory.FIQH_USUL.name,
            title = "بداية المجتهد",
            author = "ابن رشد",
            madhhab = IslamicMadhhab.MALIKI.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.KHILAF.name,
            numberingSystem = HeritageNumberingSystem.PAGE.name,
            readingNotes = "ملاحظة الباحث حول السلم والأجل في الفقه المالكي."
        )

        // Assigning Islamic metadata to a LEGAL source must fail and NOT hit repository
        vm.assignIslamicSourceMetadata(legalSource, IslamicMadhhab.MALIKI, true)
        advanceUntilIdle()
        assertEquals(0, repo.metadataAssignmentsCount)
        assertNotNull(vm.error.value)
        vm.clearFeedback()

        // Mixed search pool must exclude LEGISLATION passages completely
        val legalPassage = SourcePassage(
            passageId = "psg_legal_1",
            sourceId = "src_legal_only",
            documentTitle = "مجلة الالتزامات والعقود",
            pageNumber = 1,
            text = "السلم والأجل في القانون المدني التونسي.",
            keywords = listOf("السلم", "الاجل")
        )
        val fiqhPassage = SourcePassage(
            passageId = "psg_fiqh_1",
            sourceId = "src_fiqh_1",
            documentTitle = "بداية المجتهد",
            pageNumber = 75,
            text = "اتفقوا في السلم على اشتراط الأجل المعلوم في المذهب المالكي.",
            keywords = listOf("السلم", "الاجل", "المالكي")
        )

        vm.searchIslamicSources(
            query = "السلم الأجل",
            backend = SearchBackend.KEYWORD,
            overridePassages = listOf(legalPassage, fiqhPassage),
            overrideSources = listOf(legalSource, islamicSource)
        )
        advanceUntilIdle()
        val hits = vm.islamicRetrievedHits.value
        assertEquals(1, hits.size)
        assertEquals("psg_fiqh_1", hits.first().hit.passage.passageId)

        vm.runIslamicAnalysis(
            project = testProject,
            question = "ما حكم الأجل في السلم؟",
            overrideHits = hits,
            overrideSources = listOf(legalSource, islamicSource)
        )
        advanceUntilIdle()

        val state = vm.islamicAnalysisState.value
        assertTrue(state is AiActionState.Success)
        val result = (state as AiActionState.Success).data
        assertTrue(result.claims.any { it.claimType == IslamicClaimType.MADHHAB.name })
        assertTrue(result.claims.any { it.claimType == IslamicClaimType.RESEARCHER_NOTE.name })
        assertEquals(1, repo.savedIslamicAnalyses.size)
    }

    @Test
    fun acceptance8_uiRendersClaimTypesHeritageFlagAndMadhhabBadges() {
        val sampleSource = SourceRecord(
            id = "src_ui_1",
            sourceId = "src_ui_1",
            sourceType = SourceCategory.ISLAMIC_HERITAGE.name,
            title = "الذخيرة للقرافي",
            author = "شهاب الدين القرافي",
            madhhab = IslamicMadhhab.MALIKI.name,
            madhhabConfirmed = true,
            workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
            numberingSystem = HeritageNumberingSystem.UNKNOWN.name
        )
        val hit = IslamicRetrievedHit(
            hit = PassageSearchHit(
                passage = SourcePassage(
                    passageId = "psg_ui_1",
                    sourceId = "src_ui_1",
                    documentTitle = "الذخيرة للقرافي",
                    pageNumber = 40,
                    text = "الشرح: الغرر ما تردد بين السلامة والعطب."
                ),
                backend = SearchBackend.KEYWORD,
                score = 1.0
            ),
            source = sampleSource,
            madhhab = IslamicMadhhab.MALIKI,
            authorSchool = IslamicMadhhab.MALIKI,
            workGenre = IslamicWorkGenre.FIQH_MANUAL,
            passageLabel = IslamicPassageLabel.SHARH,
            heritageAssessment = IslamicResearchEngine.assessHeritageCitation(sampleSource),
            displayPageNumber = null,
            pageDisplayLabel = IslamicResearchEngine.PAGE_VERIFICATION_FLAG
        )
        val analysisResult = IslamicAnalysisResult(
            researchQuestion = "حقيقة الغرر عند المالكية",
            appliedSources = listOf(
                IslamicAppliedSource(
                    passageId = "psg_ui_1",
                    sourceId = "src_ui_1",
                    documentTitle = "الذخيرة للقرافي",
                    pageNumber = null,
                    pageDisplayLabel = IslamicResearchEngine.PAGE_VERIFICATION_FLAG,
                    pageVerificationRequired = true,
                    madhhab = IslamicMadhhab.MALIKI.name,
                    workGenre = IslamicWorkGenre.FIQH_MANUAL.name,
                    sourceLabel = IslamicPassageLabel.SHARH.name
                )
            ),
            madhhabPositions = listOf(
                MadhhabPositionEntry(
                    madhhab = IslamicMadhhab.MALIKI.name,
                    scholarOrSource = "القرافي",
                    positionText = "الغرر ما تردد بين السلامة والعطب.",
                    isScholarPersonalPosition = true,
                    supportingPassageIds = listOf("psg_ui_1")
                )
            ),
            disagreements = listOf(
                IslamicDisagreement(
                    issue = "تباين الضابط في الغرر اليسير",
                    scope = "CROSS_MADHHAB",
                    positions = listOf("المالكية: يغتفر اليسير في التابع"),
                    passageIds = listOf("psg_ui_1")
                )
            ),
            analysisNarrative = "تركيب تحليلي لضابط الغرر عند القرافي.",
            claims = listOf(
                IslamicClaim(claimText = "نص القرافي الحرفي", claimType = IslamicClaimType.QUOTE.name, madhhabAttribution = IslamicMadhhab.MALIKI.name),
                IslamicClaim(claimText = "اختيار القرافي", claimType = IslamicClaimType.POSITION.name, madhhabAttribution = IslamicMadhhab.MALIKI.name),
                IslamicClaim(claimText = "المعتمد في المذهب المالكي", claimType = IslamicClaimType.MADHHAB.name, madhhabAttribution = IslamicMadhhab.MALIKI.name),
                IslamicClaim(claimText = "خلاف في اليسير", claimType = IslamicClaimType.DISAGREEMENT.name, madhhabAttribution = IslamicMadhhab.COMPARATIVE.name),
                IslamicClaim(claimText = "ملاحظة الباحث", claimType = IslamicClaimType.RESEARCHER_NOTE.name, madhhabAttribution = IslamicMadhhab.MALIKI.name),
                IslamicClaim(claimText = "خلاصة تحليلية", claimType = IslamicClaimType.AI_SYNTHESIS.name, madhhabAttribution = IslamicMadhhab.MALIKI.name)
            ),
            uncertainties = listOf(
                IslamicUncertainty(
                    issue = "تحفظ توثيقي",
                    reason = IslamicResearchEngine.PAGE_VERIFICATION_FLAG
                )
            ),
            hasSufficientEvidence = true,
            heritageDisclaimer = IslamicResearchEngine.PAGE_VERIFICATION_FLAG
        )

        composeRule.setContent {
            RasheedTheme {
                IslamicStudiesModule(
                    project = testProject,
                    sources = listOf(sampleSource),
                    indexedPassages = listOf(hit.hit.passage),
                    selectedMadhhabs = emptySet(),
                    selectedWorkGenre = null,
                    visibleLabels = IslamicPassageLabel.entries.toSet(),
                    retrievedHits = listOf(hit),
                    acceptedPassageIds = emptySet(),
                    rejectedPassageIds = emptySet(),
                    islamicAnalysisState = AiActionState.Success(analysisResult),
                    islamicAnalysesHistory = emptyList(),
                    isSearchingIslamic = false,
                    isBusy = false,
                    onAssignIslamicMetadata = { _, _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleMadhhabFilter = {},
                    onClearMadhhabFilters = {},
                    onSelectWorkGenreFilter = {},
                    onTogglePassageLabel = {},
                    onRunIslamicSearch = { _, _ -> },
                    onAcceptPassage = {},
                    onRejectPassage = {},
                    onClearPassageDecision = {},
                    onRunIslamicAnalysis = {}
                )
            }
        }

        composeRule.onNodeWithTag("islamic_studies_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("islamic_hit_madhhab_psg_ui_1").assertExists()
        composeRule.onNodeWithTag("islamic_hit_label_psg_ui_1").assertExists()
        composeRule.onNodeWithTag("islamic_heritage_disclaimer").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("islamic_madhhab_positions").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("islamic_disagreements").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("islamic_claims_section").performScrollTo().assertIsDisplayed()
        for (idx in 0..5) {
            composeRule.onNodeWithTag("islamic_claim_type_$idx").performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithTag("islamic_narrative_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(IslamicClaimType.QUOTE.labelAr).assertExists()
        assertTrue(
            composeRule.onAllNodesWithText(IslamicClaimType.AI_SYNTHESIS.labelAr)
                .fetchSemanticsNodes().size >= 2
        )
    }

    @Ignore("requires real Firebase config")
    @Test
    fun acceptance12_liveGeminiIslamicAnalysisSmokeTest() = runTest {
        val ai = FirebaseRasheedAiService()
        val malikiSource = SourceRecord(
            id = "src_live_maliki",
            sourceId = "src_live_maliki",
            sourceType = SourceCategory.FIQH_USUL.name,
            title = "المدونة الكبرى",
            author = "سحنون",
            madhhab = IslamicMadhhab.MALIKI.name,
            madhhabConfirmed = true
        )
        val hit = IslamicRetrievedHit(
            hit = PassageSearchHit(
                passage = SourcePassage(
                    passageId = "psg_live_1",
                    sourceId = "src_live_maliki",
                    documentTitle = "المدونة الكبرى",
                    pageNumber = 12,
                    text = "نهى النبي صلى الله عليه وسلم عن بيع الغرر."
                ),
                backend = SearchBackend.KEYWORD,
                score = 1.0
            ),
            source = malikiSource,
            madhhab = IslamicMadhhab.MALIKI,
            authorSchool = IslamicMadhhab.MALIKI,
            workGenre = IslamicWorkGenre.FIQH_MANUAL,
            passageLabel = IslamicPassageLabel.MATN,
            heritageAssessment = IslamicResearchEngine.assessHeritageCitation(malikiSource),
            displayPageNumber = 12L,
            pageDisplayLabel = "ص 12"
        )
        val result = ai.analyzeIslamicResearchQuestion(
            project = testProject,
            researchQuestion = "ما حكم بيع الغرر؟",
            islamicHits = listOf(hit)
        )
        assertTrue(result.isSuccess)
    }
}
