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
import com.example.data.export.WordDocxExporter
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
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.FootnoteAnchorPosition
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.PageNumberPosition
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.RuleApprovalStatus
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
import kotlinx.coroutines.runBlocking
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1600dp")
class WordExportAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakeExportRepository(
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
            val id = record.resolvedExportId().ifBlank { "exp_saved_${savedExports.size + 1}" }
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
        tempDir = Files.createTempDirectory("rasheed_word_export_test").toFile()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        Dispatchers.resetMain()
    }

    private fun sampleProject(): ResearchProject = ResearchProject(
        id = "proj_exp_1",
        userId = "user_1",
        title = "النظام القانوني للعقود الذكية في القانون التونسي والفقه المالكي",
        degreeLevel = DegreeLevel.MASTER.name,
        discipline = DisciplineCategory.COMPARATIVE.name,
        subDiscipline = "القانون الخاص والفقه المالكي",
        university = "جامعة الزيتونة",
        college = "المعهد العالي لأصول الدين",
        department = "قسم الفقه المقارن",
        language = ResearchLanguage.ARABIC_FRENCH.name
    )

    private fun sampleOutline(): List<OutlineNode> = listOf(
        OutlineNode(
            id = "node_1",
            userId = "user_1",
            projectId = "proj_exp_1",
            level = OutlineLevel.CHAPTER.name,
            title = "الفصل الأول: ماهية العقود الذكية",
            orderIndex = 1,
            linkedSectionId = "sec_1"
        ),
        OutlineNode(
            id = "node_2",
            userId = "user_1",
            projectId = "proj_exp_1",
            level = OutlineLevel.SECTION.name,
            parentId = "node_1",
            title = "المبحث الأول: التراضي الإلكتروني",
            orderIndex = 2,
            linkedSectionId = "sec_2"
        ),
        OutlineNode(
            id = "node_3",
            userId = "user_1",
            projectId = "proj_exp_1",
            level = OutlineLevel.SUBSECTION.name,
            parentId = "node_2",
            title = "المطلب الأول: الضمانات الفقهية والقانونية",
            orderIndex = 3,
            linkedSectionId = "sec_3"
        )
    )

    private fun sampleSections(): List<DocumentSection> = listOf(
        DocumentSection(
            id = "sec_1",
            userId = "user_1",
            projectId = "proj_exp_1",
            outlineNodeId = "node_1",
            title = "الفصل الأول: ماهية العقود الذكية",
            content = "يمثّل العقد الذكي Smart Contract آلية برمجية ذاتية التنفيذ فوق سجل موزع Blockchain.[[fn:fn_1]]\n" +
                "> «العقد شريعة المتعاقدين متى استوفى أركان التراضي والمحل والسبب.»",
            wordCount = 24
        ),
        DocumentSection(
            id = "sec_2",
            userId = "user_1",
            projectId = "proj_exp_1",
            outlineNodeId = "node_2",
            title = "المبحث الأول: التراضي الإلكتروني",
            content = "يقوم التراضي في مجلة الالتزامات والعقود التونسية على توافق الإيجاب والقبول دون غرر.[[fn:fn_2]]\n" +
                "| العنصر | القانون التونسي | الفقه المالكي |\n" +
                "|---|---|---|\n" +
                "| الصيغة | الإيجاب والقبول | ما يدل على الرضا |",
            wordCount = 30
        ),
        DocumentSection(
            id = "sec_3",
            userId = "user_1",
            projectId = "proj_exp_1",
            outlineNodeId = "node_3",
            title = "المطلب الأول: الضمانات الفقهية والقانونية",
            content = "تؤكد المقاصد الشرعية حماية المتعاقدين من الجهالة الفاحشة.\n" +
                "كما يُلزم القاضي بالتحقق من خلوّ العقد البرمجي من الشروط التعسفية.",
            wordCount = 22
        )
    )

    private fun sampleFootnotes(): List<FootnoteRecord> = listOf(
        FootnoteRecord(
            id = "fn_1",
            footnoteId = "fn_1",
            userId = "user_1",
            projectId = "proj_exp_1",
            sectionId = "sec_1",
            anchorPosition = FootnoteAnchorPosition(charOffset = 75, paragraphIndex = 0, orderIndex = 0),
            footnoteText = "الفصل 2 من مجلة الالتزامات والعقود التونسية",
            sourceId = "src_1",
            citedPage = 45L
        ),
        FootnoteRecord(
            id = "fn_2",
            footnoteId = "fn_2",
            userId = "user_1",
            projectId = "proj_exp_1",
            sectionId = "sec_2",
            anchorPosition = FootnoteAnchorPosition(charOffset = 70, paragraphIndex = 0, orderIndex = 1),
            footnoteText = "مقارنة الغرر في البيوع الإلكترونية",
            sourceId = "src_2",
            citedPage = 118L
        )
    )

    private fun sampleSources(): List<SourceRecord> = listOf(
        SourceRecord(
            id = "src_1",
            sourceId = "src_1",
            userId = "user_1",
            projectId = "proj_exp_1",
            title = "شرح مجلة الالتزامات والعقود التونسية",
            author = "محمد الزين",
            publisher = "دار الميزان للنشر",
            publicationPlace = "تونس",
            publicationYear = "2020",
            sourceType = SourceCategory.LEGAL_BOOK.name,
            sourceRole = SourceRole.PRIMARY_SOURCE.name,
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
        ),
        SourceRecord(
            id = "src_2",
            sourceId = "src_2",
            userId = "user_1",
            projectId = "proj_exp_1",
            title = "بداية المجتهد ونهاية المقتصد",
            author = "ابن رشد الحفيد",
            publisher = "دار المعرفة",
            publicationPlace = "بيروت",
            publicationYear = "2018",
            sourceType = SourceCategory.ISLAMIC_HERITAGE.name,
            sourceRole = SourceRole.PRIMARY_SOURCE.name,
            verificationStatus = SourceVerificationStatus.VERIFIED.wireValue
        )
    )

    private fun samplePayload(
        formattingConfig: com.example.domain.model.ExportFormattingConfig = ExportGuideFormattingResolver.resolve()
    ): ExportDocumentPayload = ExportDocumentPayload(
        project = sampleProject(),
        researcherName = "يوسف بن علي",
        exportDateLabel = "2026-12-01",
        outlineNodes = sampleOutline(),
        sections = sampleSections(),
        footnotes = sampleFootnotes(),
        sources = sampleSources(),
        citationStyle = CitationStyle.FOOTNOTE_CLASSIC,
        formattingConfig = formattingConfig,
        appendices = listOf(ExportAppendix("ملحق رقم 1: نصوص مقارنة", "نص الفصل 242 من م.ا.ع."))
    )

    private fun readZipEntries(bytes: ByteArray): Map<String, ByteArray> {
        val map = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    map[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    @Test
    fun test1_docxContainsAllNineRequiredOoxmlParts() {
        val outFile = File(tempDir, "thesis_parts.docx")
        val report = WordDocxExporter.exportToFile(samplePayload(), outFile)
        assertTrue(outFile.exists())
        assertEquals(ExportStatus.SUCCESS, report.status)

        val entries = readZipEntries(outFile.readBytes())
        WordDocxExporter.REQUIRED_OOXML_PARTS.forEach { required ->
            assertTrue("Missing OOXML part: $required", entries.containsKey(required))
        }
        assertTrue(entries.containsKey("word/footer1.xml"))
    }

    @Test
    fun test2_genuineWordFootnotesMatchOneToOneBetweenDocumentAndFootnotesXml() {
        val outFile = File(tempDir, "thesis_footnotes.docx")
        val report = WordDocxExporter.exportToFile(samplePayload(), outFile)
        assertEquals(ExportStatus.SUCCESS, report.status)

        val entries = readZipEntries(outFile.readBytes())
        val docXmlStr = entries.getValue("word/document.xml").toString(Charsets.UTF_8)
        val footnotesXmlStr = entries.getValue("word/footnotes.xml").toString(Charsets.UTF_8)
        val settingsXmlStr = entries.getValue("word/settings.xml").toString(Charsets.UTF_8)

        assertTrue(settingsXmlStr.contains("<w:footnotePr>"))
        assertTrue(settingsXmlStr.contains("""<w:numFmt w:val="decimal"/>"""))
        assertFalse(docXmlStr.contains("[[fn:"))
        assertFalse(docXmlStr.contains("ملاحظات (نهاية المستند)"))

        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val builder = factory.newDocumentBuilder()
        val docXml = builder.parse(ByteArrayInputStream(entries.getValue("word/document.xml")))
        val fnXml = builder.parse(ByteArrayInputStream(entries.getValue("word/footnotes.xml")))

        val refNodes = docXml.getElementsByTagNameNS("*", "footnoteReference")
        assertEquals(2, refNodes.length)

        val fnNodes = fnXml.getElementsByTagNameNS("*", "footnote")
        val realFnIds = mutableListOf<String>()
        for (i in 0 until fnNodes.length) {
            val el = fnNodes.item(i) as org.w3c.dom.Element
            val type = el.getAttributeNS("*", "type").ifBlank { el.getAttribute("w:type") }
            if (type != "separator" && type != "continuationSeparator") {
                realFnIds += el.getAttributeNS("*", "id").ifBlank { el.getAttribute("w:id") }
            }
        }
        assertEquals(listOf("1", "2"), realFnIds)
        assertTrue(footnotesXmlStr.contains("محمد الزين"))
        assertTrue(footnotesXmlStr.contains("ابن رشد الحفيد"))
    }

    @Test
    fun test3_titlePageAndMetadataAppearInDocumentXml() {
        val outFile = File(tempDir, "thesis_title.docx")
        WordDocxExporter.exportToFile(samplePayload(), outFile)
        val docXml = readZipEntries(outFile.readBytes()).getValue("word/document.xml").toString(Charsets.UTF_8)

        assertTrue(docXml.contains("النظام القانوني للعقود الذكية في القانون التونسي والفقه المالكي"))
        assertTrue(docXml.contains("يوسف بن علي"))
        assertTrue(docXml.contains("جامعة الزيتونة"))
        assertTrue(docXml.contains("2026-12-01"))
        assertTrue(docXml.contains("""<w:br w:type="page"/>"""))
    }

    @Test
    fun test4_tocFieldAndHeadingStylesAndOrderedOutlinePresent() {
        val outFile = File(tempDir, "thesis_toc_headings.docx")
        WordDocxExporter.exportToFile(samplePayload(), outFile)
        val entries = readZipEntries(outFile.readBytes())
        val docXml = entries.getValue("word/document.xml").toString(Charsets.UTF_8)
        val stylesXml = entries.getValue("word/styles.xml").toString(Charsets.UTF_8)

        assertTrue(docXml.contains("""<w:fldSimple w:instr="TOC"""))
        assertTrue(docXml.contains("""<w:pStyle w:val="Heading1"/>"""))
        assertTrue(docXml.contains("""<w:pStyle w:val="Heading2"/>"""))
        assertTrue(docXml.contains("""<w:pStyle w:val="Heading3"/>"""))
        assertTrue(stylesXml.contains("""w:styleId="Heading1""""))
        assertTrue(stylesXml.contains("""w:styleId="Heading2""""))
        assertTrue(stylesXml.contains("""w:styleId="Heading3""""))

        val idx1 = docXml.indexOf("الفصل الأول: ماهية العقود الذكية")
        val idx2 = docXml.indexOf("المبحث الأول: التراضي الإلكتروني")
        val idx3 = docXml.indexOf("المطلب الأول: الضمانات الفقهية والقانونية")
        assertTrue(idx1 in 0 until idx2)
        assertTrue(idx2 in 0 until idx3)
    }

    @Test
    fun test5_arabicRtlMixedLatinTableQuoteBibliographyAndFooterPresent() {
        val outFile = File(tempDir, "thesis_rtl_content.docx")
        WordDocxExporter.exportToFile(samplePayload(), outFile)
        val entries = readZipEntries(outFile.readBytes())
        val docXml = entries.getValue("word/document.xml").toString(Charsets.UTF_8)
        val fontTableXml = entries.getValue("word/fontTable.xml").toString(Charsets.UTF_8)
        val footerXml = entries.getValue("word/footer1.xml").toString(Charsets.UTF_8)

        assertTrue(docXml.contains("<w:bidi/>"))
        assertTrue(docXml.contains("<w:rtl/>"))
        assertTrue(docXml.contains("Smart Contract"))
        assertTrue(docXml.contains("""<w:pStyle w:val="Quote"/>"""))
        assertTrue(docXml.contains("<w:tbl>"))
        assertTrue(docXml.contains("<w:bidiVisual/>"))
        assertTrue(docXml.contains("قائمة المصادر والمراجع"))
        assertTrue(docXml.contains("ملحق رقم 1: نصوص مقارنة"))
        assertTrue(fontTableXml.contains("""w:name="Amiri""""))
        assertTrue(footerXml.contains("""<w:fldSimple w:instr="PAGE">"""))
    }

    @Test
    fun test6_universityGuideRulesAppliedAndDefaultsRecordedWhenAbsent() {
        val defaultCfg = ExportGuideFormattingResolver.resolve()
        assertTrue(defaultCfg.usedDefaults)
        assertEquals("Amiri", defaultCfg.bodyFontFamily)
        assertEquals(14, defaultCfg.bodyFontSizePt)
        assertEquals(1.5, defaultCfg.lineSpacingMultiplier, 0.01)
        assertTrue(defaultCfg.appliedRulesLog.isNotEmpty())

        val approvedRules = listOf(
            ExtractedGuideRule(
                id = "r_font",
                ruleText = "يُعتمد خط Traditional Arabic بحجم 16 نقطة للمتن و11 نقطة للحواشي",
                category = ExtractedRuleCategory.FONTS.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            ),
            ExtractedGuideRule(
                id = "r_margin",
                ruleText = "الهوامش 3.0 سم من كل جهة مع تباعد الأسطر 2.0",
                category = ExtractedRuleCategory.MARGINS.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            ),
            ExtractedGuideRule(
                id = "r_page",
                ruleText = "يكون ترقيم الصفحة في أعلى الصفحة",
                category = ExtractedRuleCategory.PAGE_LIMIT.name,
                researcherApproval = RuleApprovalStatus.APPROVED.name
            )
        )
        val customCfg = ExportGuideFormattingResolver.resolve(extractedRules = approvedRules)
        assertFalse(customCfg.usedDefaults)
        assertEquals("Traditional Arabic", customCfg.bodyFontFamily)
        assertEquals(16, customCfg.bodyFontSizePt)
        assertEquals(3.0, customCfg.marginTopCm, 0.01)
        assertEquals(2.0, customCfg.lineSpacingMultiplier, 0.01)
        assertEquals(PageNumberPosition.TOP_CENTER, customCfg.pageNumberPosition)

        val outFile = File(tempDir, "thesis_custom_guide.docx")
        WordDocxExporter.exportToFile(samplePayload(customCfg), outFile)
        val entries = readZipEntries(outFile.readBytes())
        assertTrue(entries.containsKey("word/header1.xml"))
        assertTrue(entries.getValue("word/fontTable.xml").toString(Charsets.UTF_8).contains("Traditional Arabic"))
        assertTrue(entries.getValue("word/document.xml").toString(Charsets.UTF_8).contains("1701")) // 3.0 * 567 twips
    }

    @Test
    fun test7_postExportValidationPassesAndCountsParagraphsAndFootnotes() {
        val outFile = File(tempDir, "thesis_valid.docx")
        val report = WordDocxExporter.exportToFile(samplePayload(), outFile)
        assertTrue(report.isValid)
        assertEquals(ExportStatus.SUCCESS, report.status)
        assertTrue((report.details["paragraphs"] ?: 0) >= 10)
        assertEquals(2, report.details["footnoteRefs"])
        assertEquals(2, report.details["footnoteEntries"])
    }

    @Test
    fun test8_negativeValidationDetectsMissingPartAndCorruptedZip() {
        val validOut = File(tempDir, "valid_source.docx")
        WordDocxExporter.exportToFile(samplePayload(), validOut)
        val entries = readZipEntries(validOut.readBytes())

        // Rebuild ZIP without word/footnotes.xml
        val missingPartBaos = ByteArrayOutputStream()
        ZipOutputStream(missingPartBaos).use { zos ->
            entries.filterKeys { it != "word/footnotes.xml" }.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        val missingReport = WordDocxExporter.validateDocxBytes(missingPartBaos.toByteArray())
        assertFalse(missingReport.isValid)
        assertEquals(ExportStatus.FAILED, missingReport.status)
        assertNotNull(missingReport.errorMessage)
        assertTrue(missingReport.errorMessage!!.contains("word/footnotes.xml"))

        // Corrupted ZIP bytes
        val corruptReport = WordDocxExporter.validateDocxBytes("not-a-zip".toByteArray())
        assertFalse(corruptReport.isValid)
        assertEquals(ExportStatus.FAILED, corruptReport.status)
    }

    @Test
    fun test9_viewModelAndUiExportWordRecordsHistoryWithoutMutatingManuscript() = runTest(testDispatcher) {
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()
        val repo = FakeExportRepository(db, auth)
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
            projectId = "proj_exp_1",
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
                    onExportWord = {
                        vm.exportProjectToWord(tempDir)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_word_button").assertIsDisplayed().performClick()

        val deadline = System.currentTimeMillis() + 5000L
        while (repo.savedExports.isEmpty() && System.currentTimeMillis() < deadline) {
            testDispatcher.scheduler.advanceUntilIdle()
            Thread.sleep(25L)
        }
        advanceUntilIdle()
        composeRule.waitForIdle()

        assertEquals(1, repo.savedExports.size)
        val saved = repo.savedExports.first()
        assertEquals(ExportFormat.DOCX.name, saved.format)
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
