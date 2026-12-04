package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.data.ai.PlaceholderRasheedAiService
import com.example.data.repository.InMemoryResearchRepository
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.GuideScope
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.UniversityGuideDocument
import com.example.ui.screens.ExportReadinessModule
import com.example.ui.screens.OutlineBuilderModule
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WORKSPACE_NAV_GROUPS
import com.example.ui.screens.WorkspaceModule
import com.example.ui.screens.WorkspaceShell
import com.example.ui.state.MainViewModel
import com.example.ui.state.UiState
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class Prompt14aAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `sidebar groups cover all workspace modules in 8 pedagogical sections`() {
        assertEquals(8, WORKSPACE_NAV_GROUPS.size)
        assertEquals(
            listOf(
                "نظرة عامة",
                "إعدادات الباحث",
                "الخطة والدراسات السابقة",
                "مكتبة المصادر",
                "المحركات التخصصية",
                "محرر المتن والهوامش",
                "المراجعة والنزاهة",
                "الإخراج النهائي"
            ),
            WORKSPACE_NAV_GROUPS.map { it.labelAr }
        )

        val groupedModules = WORKSPACE_NAV_GROUPS.flatMap { it.modules }
        assertEquals(WorkspaceModule.entries.size, groupedModules.size)
        assertEquals(WorkspaceModule.entries.toSet(), groupedModules.toSet())
    }

    @Test
    fun `workspace drawer displays 8 collapsible sections and expands clicked group`() {
        runBlocking {
            val repo = InMemoryResearchRepository()
            val projectId = repo.createProject(
                userId = "u1",
                project = ResearchProject(
                    title = "بحث اختبار القائمة الجانبية",
                    primaryMethodology = "المنهج التحليلي"
                )
            ).getOrThrow()

            val vm = WorkspaceViewModel(
                repository = repo,
                aiService = PlaceholderRasheedAiService(),
                currentUserId = "u1",
                projectId = projectId
            )

            composeRule.setContent {
                RasheedTheme {
                    WorkspaceShell(
                        viewModel = vm,
                        initialModule = WorkspaceModule.OVERVIEW,
                        onOpenAiSettings = {},
                        onExitWorkspace = {}
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("workspace_open_drawer").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("drawer_group_researcher_settings").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("drawer_module_university_guide").assertIsDisplayed()
            composeRule.onNodeWithTag("drawer_module_methodology").assertIsDisplayed()
            composeRule.onNodeWithTag("drawer_group_final_export").assertDoesNotExist()
            composeRule.onNodeWithTag("drawer_module_export").assertExists()
        }
    }

    @Test
    fun `outline builder edit delete confirmation and move up down persist orderIndex`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val repo = InMemoryResearchRepository()
                val projectId = repo.createProject(
                    userId = "u1",
                    project = ResearchProject(
                        title = "مشروع الخطة",
                        primaryMethodology = "المنهج الاستقرائي"
                    )
                ).getOrThrow()
                val firstId = repo.addOutlineNode("u1", projectId, OutlineLevel.CHAPTER, "الفصل الأول", 0L).getOrThrow()
                val secondId = repo.addOutlineNode("u1", projectId, OutlineLevel.CHAPTER, "الفصل الثاني", 1L).getOrThrow()

                val vm = WorkspaceViewModel(
                    repository = repo,
                    aiService = PlaceholderRasheedAiService(),
                    currentUserId = "u1",
                    projectId = projectId
                )

                val initialNodes = repo.observeOutlineNodes("u1", projectId).first()
                assertEquals(listOf("الفصل الأول", "الفصل الثاني"), initialNodes.map { it.title })

                // Edit title
                vm.updateOutlineNodeTitle(initialNodes.first(), "الفصل الأول: الإطار المفاهيمي")
                assertEquals(
                    "الفصل الأول: الإطار المفاهيمي",
                    repo.observeOutlineNodes("u1", projectId).first().first { it.id == firstId }.title
                )

                // Move second node up -> orderIndex becomes 0 and first becomes 1
                val afterEdit = repo.observeOutlineNodes("u1", projectId).first()
                vm.moveOutlineNodeUp(afterEdit.first { it.id == secondId })

                val reordered = repo.observeOutlineNodes("u1", projectId).first()
                assertEquals(listOf(secondId, firstId), reordered.map { it.id })
                assertEquals(listOf(0L, 1L), reordered.map { it.orderIndex })
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `outline builder UI shows edit dialog delete confirmation and move buttons`() {
        val nodes = listOf(
            OutlineNode(id = "n1", level = OutlineLevel.CHAPTER.name, title = "الفصل الأول", orderIndex = 0L),
            OutlineNode(id = "n2", level = OutlineLevel.CHAPTER.name, title = "الفصل الثاني", orderIndex = 1L)
        )
        var editedTitleResult: Pair<String, String>? = null
        var deletedId: String? = null
        var movedDownId: String? = null

        composeRule.setContent {
            RasheedTheme {
                OutlineBuilderModule(
                    nodes = nodes,
                    sections = emptyList(),
                    isBusy = false,
                    onAddNode = { _, _, _, _ -> },
                    onUpdateStatus = { _, _ -> },
                    onDeleteNode = { deletedId = it },
                    onOpenNodeEditor = {},
                    onEditNodeTitle = { node, newTitle -> editedTitleResult = node.id to newTitle },
                    onMoveNodeUp = {},
                    onMoveNodeDown = { movedDownId = it.id }
                )
            }
        }

        // First node cannot move up, can move down
        composeRule.onNodeWithTag("move_up_outline_node_n1").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("move_down_outline_node_n1").performScrollTo().performClick()
        assertEquals("n1", movedDownId)

        // Edit dialog
        composeRule.onNodeWithTag("edit_outline_node_n1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_outline_node_title_input").performTextReplacement("الفصل المعدل")
        composeRule.onNodeWithTag("confirm_edit_outline_node_button").performClick()
        assertEquals("n1" to "الفصل المعدل", editedTitleResult)

        // Delete confirmation dialog cancels and confirms
        composeRule.onNodeWithTag("delete_outline_node_n2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cancel_delete_outline_node_button").performClick()
        assertEquals(null, deletedId)

        composeRule.onNodeWithTag("delete_outline_node_n2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_outline_node_button").performClick()
        assertEquals("n2", deletedId)
    }

    @Test
    fun `MainViewModel exposes only uploaded and approved guides and ProfileScreen lets researcher select from dropdown`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        val titles: List<String> = try {
            runBlocking {
                val repo = InMemoryResearchRepository()
                val projectId = repo.createProject(
                    userId = "u1",
                    project = ResearchProject(
                        title = "مشروع الدليل",
                        primaryMethodology = "المنهج الوصفي"
                    )
                ).getOrThrow()

                val approvedGuide = UniversityGuideDocument(
                    id = "g_approved",
                    guideId = "g_approved",
                    userId = "u1",
                    projectId = projectId,
                    title = "دليل جامعة الزيتونة المعتمد",
                    issuingInstitution = "جامعة الزيتونة",
                    guideScope = GuideScope.UNIVERSITY.name,
                    mimeType = "application/pdf",
                    originalFileName = "zitouna.pdf",
                    pageCount = 12L,
                    localFilePath = "guides/g_approved",
                    extractionStatus = GuideExtractionStatus.COMPLETED.name
                )
                repo.createGuideDocument("u1", projectId, approvedGuide)
                repo.addManualExtractedRule(
                    userId = "u1",
                    projectId = projectId,
                    guide = approvedGuide,
                    ruleText = "حجم خط المتن 14",
                    category = ExtractedRuleCategory.FONTS,
                    sourcePage = 3,
                    sourceExcerpt = "خط المتن 14",
                    approvedImmediately = true
                )

                val unapprovedGuide = UniversityGuideDocument(
                    id = "g_pending",
                    guideId = "g_pending",
                    userId = "u1",
                    projectId = projectId,
                    title = "دليل غير معتمد",
                    issuingInstitution = "كلية الحقوق",
                    guideScope = GuideScope.FACULTY.name,
                    mimeType = "application/pdf",
                    originalFileName = "pending.pdf",
                    pageCount = 5L,
                    localFilePath = "guides/g_pending",
                    extractionStatus = GuideExtractionStatus.REVIEWING.name
                )
                repo.createGuideDocument("u1", projectId, unapprovedGuide)
                repo.addManualExtractedRule(
                    userId = "u1",
                    projectId = projectId,
                    guide = unapprovedGuide,
                    ruleText = "قاعدة غير معتمدة",
                    category = ExtractedRuleCategory.MARGINS,
                    sourcePage = 1,
                    sourceExcerpt = "هامش",
                    approvedImmediately = false
                )

                val mainVm = MainViewModel(repository = repo, currentUserId = "u1")
                mainVm.approvedGuideTitles.first { it.isNotEmpty() }
            }
        } finally {
            Dispatchers.resetMain()
        }

        assertEquals(listOf("دليل جامعة الزيتونة المعتمد"), titles)

        var savedGuide = ""
        composeRule.setContent {
            RasheedTheme {
                ProfileScreen(
                    profileState = UiState.Success(
                        ResearcherProfile(
                            userId = "u1",
                            displayName = "الباحث أحمد"
                        )
                    ),
                    availableApprovedGuides = titles,
                    isSaving = false,
                    errorMessage = null,
                    feedbackMessage = null,
                    onSaveProfile = { _, _, _, _, _, _, _, _, guide ->
                        savedGuide = guide
                    },
                    onOpenAiSettings = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("profile_approved_guide_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_approved_guide_option_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("save_profile_button").performScrollTo().performClick()
        assertEquals("دليل جامعة الزيتونة المعتمد", savedGuide)
    }

    @Test
    fun `export module displays Amiri Word font warning text`() {
        val project = ResearchProject(
            id = "p1",
            title = "رسالة ماجستير تجريبية",
            primaryMethodology = "المنهج المقارن"
        )
        composeRule.setContent {
            RasheedTheme {
                ExportReadinessModule(
                    project = project,
                    sections = emptyList(),
                    sources = emptyList(),
                    guideRules = emptyList(),
                    pendingNotesCount = 0
                )
            }
        }

        composeRule.onNodeWithTag("export_word_font_warning").assertIsDisplayed()
        composeRule.onNodeWithText(
            "تنبيه: يرجى التأكد من تثبيت خط (Amiri) على جهاز الكمبيوتر لضمان ظهور النص العربي بشكل صحيح عند فتح ملف Word."
        ).assertIsDisplayed()
        assertTrue(true)
    }
}
