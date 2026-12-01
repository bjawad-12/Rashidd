package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearcherProfile
import com.example.ui.state.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    profileState: UiState<ResearcherProfile?>,
    projectsState: UiState<List<ResearchProject>>,
    onOpenProfile: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onCreateProject: () -> Unit,
    onOpenProject: (projectId: String, initialModule: WorkspaceModule) -> Unit,
    onDeleteProject: (projectId: String) -> Unit
) {
    var projectPendingDelete by remember { mutableStateOf<ResearchProject?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Column {
                            Text(
                                text = "رَشيد",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "البيئة البحثية للرسائل والأطروحات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenAiSettings,
                        modifier = Modifier.testTag("open_ai_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VpnKey,
                            contentDescription = "إعدادات الذكاء الاصطناعي",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("open_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "ملف الباحث الأكاديمي",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateProject,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("مشروع بحثي جديد") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_project_fab")
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWide = maxWidth >= 720.dp
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Researcher Academic Banner
                item {
                    ResearcherHeaderCard(
                        profile = profile,
                        projectCount = projects.size,
                        onOpenProfile = onOpenProfile
                    )
                }

                // 2. Quick Academic Modules Bar (Recent Work, Tasks, Supervisor Notes, Compliance, Guide)
                item {
                    val activeProject = projects.firstOrNull()
                    DashboardQuickOverviewGrid(
                        activeProject = activeProject,
                        isWide = isWide,
                        onCreateProject = onCreateProject,
                        onOpenModule = { module ->
                            if (activeProject != null) {
                                onOpenProject(activeProject.id, module)
                            }
                        }
                    )
                }

                // 3. My Research Projects Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "مشاريعي البحثية",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "لكل رسالة خطتها ومصادرها ودليلها وسجلها المستقل",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (projects.isNotEmpty()) {
                            Text(
                                text = "${projects.size} مشاريع",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                when (projectsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = projectsState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (projects.isEmpty()) {
                            item {
                                EmptyProjectsCard(
                                    onCreateProject = onCreateProject,
                                    onOpenProfile = onOpenProfile,
                                    hasProfile = profile != null
                                )
                            }
                        } else {
                            items(projects, key = { it.id }) { project ->
                                ResearchProjectCard(
                                    project = project,
                                    onOpen = {
                                        onOpenProject(project.id, WorkspaceModule.OVERVIEW)
                                    },
                                    onOpenEditor = {
                                        onOpenProject(project.id, WorkspaceModule.EDITOR)
                                    },
                                    onDelete = { projectPendingDelete = project }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    projectPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { projectPendingDelete = null },
            title = { Text("تأكيد حذف المشروع") },
            text = {
                Text(
                    "هل تريد حذف مشروع «${target.title}»؟ يُرجى التأكد من عدم حاجتك إلى نصوصه أو مراجعه قبل الحذف."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(target.id)
                        projectPendingDelete = null
                    }
                ) {
                    Text("حذف نهائي")
                }
            },
            dismissButton = {
                TextButton(onClick = { projectPendingDelete = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun ResearcherHeaderCard(
    profile: ResearcherProfile?,
    projectCount: Int,
    onOpenProfile: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (profile != null) "مرحباً، ${profile.displayName}" else "مرحباً بك في رَشيد",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = profile?.let {
                                listOfNotNull(
                                    it.university?.takeIf { u -> u.isNotBlank() },
                                    it.college?.takeIf { c -> c.isNotBlank() },
                                    it.degreeEnum().labelAr
                                ).joinToString(" • ")
                            } ?: "أكمل ملفك الأكاديمي لربط أبحاثك بمؤسستك الجامعية ودليلها المعتمد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenProfile,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("dashboard_edit_profile_button")
                    ) {
                        Text(
                            text = if (profile == null) "إعداد الملف" else "الملف الأكاديمي",
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "حساب باحث مستقل (خاص)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "المشاريع النشطة: $projectCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardQuickOverviewGrid(
    activeProject: ResearchProject?,
    isWide: Boolean,
    onCreateProject: () -> Unit,
    onOpenModule: (WorkspaceModule) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "الوصول السريع إلى بيئة العمل",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        val cards = listOf(
            QuickTileData(
                title = "آخر الأعمال",
                subtitle = activeProject?.lastOpenedSectionTitle
                    ?: activeProject?.title
                    ?: "ابدأ بإنشاء مشروعك الأول",
                icon = Icons.Default.History,
                enabled = activeProject != null,
                onClick = { onOpenModule(WorkspaceModule.EDITOR) }
            ),
            QuickTileData(
                title = "دليل الباحث",
                subtitle = "قواعد الجامعة وشروط التنسيق والتوثيق",
                icon = Icons.Default.School,
                enabled = activeProject != null,
                onClick = { onOpenModule(WorkspaceModule.UNIVERSITY_GUIDE) }
            ),
            QuickTileData(
                title = "ملاحظات المشرف",
                subtitle = "إدخال ومتابعة توجيهات المشرف",
                icon = Icons.Default.EditNote,
                enabled = activeProject != null,
                onClick = { onOpenModule(WorkspaceModule.SUPERVISOR_NOTES) }
            ),
            QuickTileData(
                title = "النزاهة العلمية",
                subtitle = "فحص التوثيق والتقارب وسجل الذكاء الاصطناعي",
                icon = Icons.Default.Checklist,
                enabled = activeProject != null,
                onClick = { onOpenModule(WorkspaceModule.INTEGRITY) }
            )
        )

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                cards.forEach { data ->
                    QuickModuleTile(data = data, modifier = Modifier.weight(1f), onFallback = onCreateProject)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickModuleTile(cards[0], Modifier.weight(1f), onCreateProject)
                    QuickModuleTile(cards[1], Modifier.weight(1f), onCreateProject)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickModuleTile(cards[2], Modifier.weight(1f), onCreateProject)
                    QuickModuleTile(cards[3], Modifier.weight(1f), onCreateProject)
                }
            }
        }
    }
}

private data class QuickTileData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun QuickModuleTile(
    data: QuickTileData,
    modifier: Modifier = Modifier,
    onFallback: () -> Unit
) {
    Card(
        modifier = modifier.clickable { if (data.enabled) data.onClick() else onFallback() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = data.icon,
                contentDescription = data.title,
                tint = if (data.enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = data.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = data.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyProjectsCard(
    onCreateProject: () -> Unit,
    onOpenProfile: () -> Unit,
    hasProfile: Boolean
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Assignment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "لا توجد مشاريع بحثية بعد",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "ابدأ بإنشاء مشروع رسالتك أو أطروحتك العلمية وتحديد التخصص (قانون، شريعة، أو دراسات مقارنة) والمنهج المعتمد.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onCreateProject,
                    modifier = Modifier.testTag("empty_create_project_button")
                ) {
                    Text("إنشاء مشروع بحثي")
                }
                if (!hasProfile) {
                    OutlinedButton(onClick = onOpenProfile) {
                        Text("إعداد ملف الباحث")
                    }
                }
            }
        }
    }
}

@Composable
private fun ResearchProjectCard(
    project: ResearchProject,
    onOpen: () -> Unit,
    onOpenEditor: () -> Unit,
    onDelete: () -> Unit
) {
    val disciplineIcon = when (project.disciplineEnum()) {
        DisciplineCategory.LAW -> Icons.Default.Gavel
        DisciplineCategory.ISLAMIC_STUDIES -> Icons.Default.Balance
        DisciplineCategory.COMPARATIVE -> Icons.AutoMirrored.Filled.CompareArrows
    }
    val dateText = remember(project.updatedAt, project.createdAt) {
        val ts = project.updatedAt ?: project.createdAt
        if (ts != null) {
            SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(ts.toDate())
        } else "حديث"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = disciplineIcon,
                            contentDescription = project.disciplineEnum().labelAr,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Column {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${project.titleStatusEnum().labelAr} • ${project.degreeEnum().labelAr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "حذف المشروع",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (project.initialProblematic.isNotBlank()) {
                Text(
                    text = project.initialProblematic,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = onOpen,
                    label = { Text(project.disciplineEnum().labelAr) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
                AssistChip(
                    onClick = onOpen,
                    label = { Text(project.primaryMethodology) }
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("فتح مساحة البحث")
                }
                OutlinedButton(
                    onClick = onOpenEditor,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("محرر المتن")
                }
            }
        }
    }
}
