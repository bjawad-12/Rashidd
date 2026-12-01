package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.PlaceholderRasheedAiService
import com.example.data.export.PdfDocumentExporter
import com.example.data.repository.ResearchRepository
import com.example.domain.model.CitationStyle
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExportAppendix
import com.example.domain.model.ExportDocumentPayload
import com.example.domain.model.ExportFormat
import com.example.domain.model.ExportGuideFormattingResolver
import com.example.domain.model.ExportRecord
import com.example.domain.model.ExportStatus
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FootnoteAnchorPosition
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.UniversityGuideRule
import com.example.ui.screens.ExportReadinessModule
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class PdfExportAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakePdfExportRepository(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ) : ResearchRepository(db, auth) {
        val profileFlow = MutableStateFlow<ResearcherProfile?>(null)
        val projectFlow = MutableStateFlow<ResearchProject?>(null)
        val outlineFlow = MutableStateFlow<List<OutlineNode>>(emptyList())
        val sectionsFlow = MutableStateFlow<List<DocumentSection>>(emptyList())
        val footnotesFlow = MutableStateFlow<List<FootnoteRecord>>(emptyList())
        val sourceRecordsFlow = MutableStateFlow<List<SourceRecord>>(emptyList())
        val legacySourcesFlow = MutableStateFlow<List<ResearchSource>>(emptyList())
        val extractedRulesFlow = MutableStateFlow<List<ExtractedGuideRule>>(emptyList())
        val legacyGuideRulesFlow = MutableStateFlow<List<UniversityGuideRule>>(emptyList())
        val exportsFlow = MutableStateFlow<List<ExportRecord>>(emptyList())

        val savedExports = mutableListOf<ExportRecord>()

        override fun observeProfile(userId: String): Flow<ResearcherProfile?> = profileFlow
        override fun observeProject(userId: String, projectId: String): Flow<ResearchProject?> = projectFlow
        override fun observeOutlineNodes(userId: String, projectId: String): Flow<List<OutlineNode>> = outlineFlow
        override fun observeSections(userId: String, projectId: String): Flow<List<DocumentSection>> = sectionsFlow
        override fun observeFootnotes(userId: String, projectId: String): Flow<List<FootnoteRecord>> = footnotesFlow
        override fun observeSourceRecords(userId: String, projectId: String): Flow<List<SourceRecord>> = sourceRecordsFlow
        override fun observeSources(userId: String, projectId: String): Flow<List<ResearchSource>> = legacySourcesFlow
        override fun observeExtractedGuideRules(userId: String, projectId: String): Flow<List<ExtractedGuideRule>> = extractedRulesFlow
        override fun observeGuideRules(userId: String, projectId: String): Flow<List<UniversityGuideRule>> = legacyGuideRulesFlow
        override fun observeExports(userId: String, projectId: String): Flow<List<ExportRecord>> = exportsFlow

        override suspend fun saveExportRecord(
            userId: String,
            projectId: String,
            record: ExportRecord
        ): Result<String> {
            val id = record.resolvedExportId().ifBlank { "exp_pdf_${savedExports.size + 1}" }
            val stored = record.copy(id = id, exportId = id)
            savedExports.add(stored)
            exportsFlow.value = listOf(stored) + exportsFlow.value
            return Result.success(id)
        }
    }

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        tempDir = Files.createTempDirectory("rasheed_pdf_export_test").toFile()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        Dispatchers.resetMain()
    }

    private fun sampleProject(): ResearchProject = ResearchProject(
        id = "proj_pdf_1",
        userId = "user_1",
        title = "النظام القانوني للعقود الذكية في القانون التونسي والفقه المالكي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.COMPARATIVE.name,
        subDiscipline = "القانون الخاص والفقه المالكي",
        university = "جامعة الزيتونة",
        language = ResearchLanguage.ARABIC_FRENCH.name
    )

    private fun sampleOutline(): List<OutlineNode> = listOf(
        OutlineNode(id = "n1", userId = "user_1", projectId = "proj_pdf_1", level = OutlineLevel.CHAPTER.name, title = "الفصل الأول: ماهية العقود الذكية", orderIndex = 1, linkedSectionId = "sec_1"),
        OutlineNode(id = "n2", userId = "user_1", projectId = "proj_pdf_1", level = OutlineLevel.SECTION.name, parentId = "n1", title = "المبحث الأول: التراضي الإلكتروني", orderIndex = 2, linkedSectionId = "sec_2"),
        OutlineNode(id = "n3", userId = "user_1", projectId = "proj_pdf_1", level = OutlineLevel.SUBSECTION.name, parentId = "n2", title = "المطلب الأول: الضمانات", orderIndex = 3, linkedSectionId = "sec_3")
    )

    private fun sampleSections(): List<DocumentSection> = listOf(
        DocumentSection(id = "sec_1", userId = "user_1", projectId = "proj_pdf_1", outlineNodeId = "n1", title = "الفصل الأول: ماهية العقود الذكية", content = "يمثّل العقد الذكي Smart Contract آلية برمجية ذاتية التنفيذ.[[fn:fn_1]]\n> «العقد شريعة المتعاقدين.»", wordCount = 16),
        DocumentSection(id = "sec_2", userId = "user_1", projectId = "proj_pdf_1", outlineNodeId = "n2", title = "المبحث الأول: التراضي الإلكتروني", content = "يقوم التراضي في مجلة الالتزامات والعقود على توافق الإرادتين.[[fn:fn_2]]\n| العنصر | القانون التونسي |\n|---|---|\n| الصيغة | الإيجاب والقبول |", wordCount = 20),
        DocumentSection(id = "sec_3", userId = "user_1", projectId = "proj_pdf_1", outlineNodeId = "n3", title = "المطلب الأول: الضمانات", content = "تؤكد المقاصد الشرعية حماية المتعاقدين من الغرر.\nويتحقق القاضي من سلامة الرضا.", wordCount = 14)
    )

    private fun sampleFootnotes(): List<FootnoteRecord> = listOf(
        FootnoteRecord(id = "fn_1", footnoteId = "fn_1", userId = "user_1", projectId = "proj_pdf_1", sectionId = "sec_1", anchorPosition = FootnoteAnchorPosition(orderIndex = 0), footnoteText = "الفصل 2 م.ا.ع", sourceId = "src_1", citedPage = 45L),
        FootnoteRecord(id = "fn_2", footnoteId = "fn_2", userId = "user_1", projectId = "proj_pdf_1", sectionId = "sec_2", anchorPosition = FootnoteAnchorPosition(orderIndex = 1), footnoteText = "حكم الغرر في البيوع", sourceId = "src_2", citedPage = 118L)
    )

    private fun sampleSources(): List<SourceRecord> = listOf(
        SourceRecord(id = "src_1", sourceId = "src_1", userId = "user_1", projectId = "proj_pdf_1", title = "شرح مجلة الالتزامات والعقود", author = "محمد الزين", publisher = "دار الميزان", publicationPlace = "تونس", publicationYear = "2020", sourceType = SourceCategory.LEGAL_BOOK.name, sourceRole = SourceRole.PRIMARY_SOURCE.name, verificationStatus = SourceVerificationStatus.VERIFIED.wireValue),
        SourceRecord(id = "src_2", sourceId = "src_2", userId = "user_1", projectId = "proj_pdf_1", title = "بداية المجتهد", author = "ابن رشد", publisher = "دار المعرفة", publicationPlace = "بيروت", publicationYear = "2018", sourceType = SourceCategory.ISLAMIC_HERITAGE.name, sourceRole = SourceRole.PRIMARY_SOURCE.name, verificationStatus = SourceVerificationStatus.VERIFIED.wireValue)
    )

    private fun samplePayload(): ExportDocumentPayload = ExportDocumentPayload(
        project = sampleProject(),
        researcherName = "يوسف بن علي",
        exportDateLabel = "2026-12-01",
        outlineNodes = sampleOutline(),
        sections = sampleSections(),
        footnotes = sampleFootnotes(),
        sources = sampleSources(),
        citationStyle = CitationStyle.FOOTNOTE_CLASSIC,
        formattingConfig = ExportGuideFormattingResolver.resolve(),
        appendices = listOf(ExportAppendix("ملحق رقم 1", "نص الفصل 242 من م.ا.ع."))
    )

    @Test
    fun test10_pdfStartsWithStandardHeaderAndPassesValidation() {
        val outFile = File(tempDir, "thesis_output.pdf")
        val report = PdfDocumentExporter.exportToFile(samplePayload(), outFile, context)
        assertTrue(outFile.exists())
        val bytes = outFile.readBytes()
        assertTrue(bytes.size >= 5)
        assertEquals("%PDF-", String(bytes, 0, 5, Charsets.US_ASCII))
        assertTrue("Expected valid PDF report, checks=${report.checks}, err=${report.errorMessage}", report.isValid)
        assertEquals(ExportStatus.SUCCESS, report.status)
    }

    @Test
    fun test11_pdfPageCountPositiveAndSizeAndHonestChecksRecorded() {
        val outFile = File(tempDir, "thesis_pages.pdf")
        val report = PdfDocumentExporter.exportToFile(samplePayload(), outFile, context)
        assertTrue(report.isValid)
        val pages = report.details["pages"] ?: 0
        assertTrue("Expected positive page count, got $pages", pages > 0)
        assertTrue((report.details["sizeBytes"] ?: 0) >= 200)
        assertTrue(report.checks.any { it.contains("%PDF-") })
        assertTrue(report.checks.any { it.contains("PdfRenderer") })
    }

    @Test
    fun test12_pdfDocumentsEndnotesLimitationAndRejectsInvalidPdfFile() {
        val outFile = File(tempDir, "thesis_notes.pdf")
        val report = PdfDocumentExporter.exportToFile(samplePayload(), outFile, context)
        assertTrue(report.checks.any { it.contains("ملاحظات") })

        val badFile = File(tempDir, "invalid.pdf")
        badFile.writeText("NOT_A_PDF_FILE")
        val badReport = PdfDocumentExporter.validatePdf(badFile)
        assertFalse(badReport.isValid)
        assertEquals(ExportStatus.FAILED, badReport.status)
        assertNotNull(badReport.errorMessage)
        assertTrue(badReport.errorMessage!!.contains("%PDF-"))
    }

    @Test
    fun test13_viewModelAndUiExportPdfRecordsHistoryWithoutMutatingManuscript() = runTest(testDispatcher) {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakePdfExportRepository(db, auth)
        val project = sampleProject()
        repo.projectFlow.value = project
        repo.outlineFlow.value = sampleOutline()
        repo.sectionsFlow.value = sampleSections()
        repo.footnotesFlow.value = sampleFootnotes()
        repo.sourceRecordsFlow.value = sampleSources()
        repo.profileFlow.value = ResearcherProfile(userId = "user_1", displayName = "د. يوسف بن علي")

        val vm = WorkspaceViewModel(
            repository = repo,
            aiService = PlaceholderRasheedAiService(),
            currentUserId = "user_1",
            projectId = "proj_pdf_1",
            savedStateHandle = SavedStateHandle()
        )
        val warmJobs = listOf(
            backgroundScope.launch { vm.projectState.collect {} },
            backgroundScope.launch { vm.outlineState.collect {} },
            backgroundScope.launch { vm.sectionsState.collect {} },
            backgroundScope.launch { vm.footnotesState.collect {} },
            backgroundScope.launch { vm.sourceRecordsState.collect {} }
        )
        advanceUntilIdle()

        val initialContents = repo.sectionsFlow.value.map { it.id to it.content }

        composeRule.setContent {
            RasheedTheme {
                val exports = vm.activeExports.collectAsStateWithLifecycle().value
                val cfg = vm.activeExportFormattingConfig.collectAsStateWithLifecycle().value
                val latest = vm.latestExportResult.collectAsStateWithLifecycle().value
                val isExporting = vm.isExporting.collectAsStateWithLifecycle().value

                ExportReadinessModule(
                    project = project,
                    sections = sampleSections(),
                    sources = sampleSources().map { it.toLegacyResearchSource() },
                    footnotes = sampleFootnotes(),
                    guideRules = emptyList(),
                    pendingNotesCount = 0,
                    formattingConfig = cfg,
                    exportHistory = exports,
                    latestExportResult = latest,
                    isExporting = isExporting,
                    onExportWord = { vm.exportProjectToWord(tempDir) },
                    onExportPdf = { vm.exportProjectToPdf(tempDir, context) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_pdf_button").assertIsDisplayed().performClick()

        val deadline = System.currentTimeMillis() + 5000L
        while (repo.savedExports.isEmpty() && System.currentTimeMillis() < deadline) {
            testDispatcher.scheduler.advanceUntilIdle()
            Thread.sleep(25L)
        }
        advanceUntilIdle()
        composeRule.waitForIdle()

        assertEquals(1, repo.savedExports.size)
        val saved = repo.savedExports.first()
        assertEquals(ExportFormat.PDF.name, saved.format)
        assertEquals(ExportStatus.SUCCESS.name, saved.status)
        assertTrue(File(saved.filePath).exists())
        assertEquals(initialContents, repo.sectionsFlow.value.map { it.id to it.content })

        composeRule.onNodeWithTag("export_module_list")
            .performScrollToNode(hasTestTag("latest_export_result_card"))
        composeRule.onNodeWithTag("latest_export_result_card").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText(saved.fileName, substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        )
        warmJobs.forEach { it.cancel() }
    }
}
