package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.ProblematicReviewResult
import com.example.domain.model.ClarityLevel
import com.example.domain.model.DocumentSection
import com.example.domain.model.GuideRuleCategory
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.OutlineNodeStatus
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ResearchProject
import com.example.domain.model.UniversityGuideRule
import com.example.ui.state.AiActionState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceOverviewModule(
    project: ResearchProject,
    outlineCount: Int,
    sectionsCount: Int,
    sourcesCount: Int,
    pendingNotesCount: Int,
    confirmedGuideRulesCount: Int,
    problematicReviewState: AiActionState<ProblematicReviewResult>,
    onUpdateStatus: (ProjectStatus) -> Unit,
    onRequestProblematicReview: () -> Unit,
    onNavigateModule: (WorkspaceModule) -> Unit,
    onOpenAiSettings: () -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${project.degreeEnum().labelAr} • ${project.disciplineEnum().labelAr} • ${project.languageEnum().labelAr}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!project.legalSystemOrMadhhab.isNullOrBlank()) {
                        Text(
                            text = "المرجعية القانونية / الفقهية: ${project.legalSystemOrMadhhab}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (project.initialProblematic.isNotBlank()) {
                        HorizontalDivider()
                        Text("الإشكالية الأولية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(project.initialProblematic, style = MaterialTheme.typography.bodyMedium)
                    }

                    Text("حالة المشروع", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProjectStatus.entries.forEach { st ->
                            FilterChip(
                                selected = project.statusEnum() == st,
                                onClick = { onUpdateStatus(st) },
                                label = { Text(st.labelAr) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("مؤشرات المشروع البحثي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricPill("عناصر الخطة: $outlineCount") { onNavigateModule(WorkspaceModule.OUTLINE) }
                        MetricPill("مقاطع المتن: $sectionsCount") { onNavigateModule(WorkspaceModule.EDITOR) }
                        MetricPill("المصادر: $sourcesCount") { onNavigateModule(WorkspaceModule.SOURCES) }
                        MetricPill("قواعد الدليل المعتمدة: $confirmedGuideRulesCount") { onNavigateModule(WorkspaceModule.UNIVERSITY_GUIDE) }
                        MetricPill("ملاحظات المشرف المفتوحة: $pendingNotesCount") { onNavigateModule(WorkspaceModule.SUPERVISOR_NOTES) }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "التقييم المنهجي الأولي عبر Gemini",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "يفحص المساعد اتساق العنوان والإشكالية والمنهج وفق تخصصك ودرجتك العلمية دون اختلاق مراجع أو إصدار أحكام قطعية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onRequestProblematicReview,
                        enabled = problematicReviewState !is AiActionState.Loading,
                        modifier = Modifier.testTag("gemini_review_problematic_button")
                    ) {
                        if (problematicReviewState is AiActionState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جارٍ التحليل المنهجي...")
                        } else {
                            Text("طلب تقييم أولي للإشكالية والمنهج")
                        }
                    }

                    when (problematicReviewState) {
                        is AiActionState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("problematic_ai_error_box")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    problematicReviewState.category?.let { cat ->
                                        val catLabel = when (cat) {
                                            AiErrorCategory.TRANSIENT_OVERLOAD -> "ضغط مؤقت على الخدمة"
                                            AiErrorCategory.NETWORK_FAILURE -> "انقطاع الاتصال"
                                            AiErrorCategory.QUOTA_EXCEEDED -> "نفاذ حصة مفاتيح API"
                                            AiErrorCategory.OTHER -> "تعذّر التنفيذ"
                                        }
                                        Text(
                                            text = catLabel,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = problematicReviewState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (problematicReviewState.category == AiErrorCategory.QUOTA_EXCEEDED) {
                                        OutlinedButton(
                                            onClick = onOpenAiSettings,
                                            modifier = Modifier.testTag("problematic_manage_api_keys_button")
                                        ) {
                                            Text("إدارة مفاتيح API")
                                        }
                                    }
                                }
                            }
                        }

                        is AiActionState.Success -> {
                            val res = problematicReviewState.data
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    problematicReviewState.logWarning?.let { warning ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("problematic_log_warning_banner")
                                        ) {
                                            Text(
                                                text = warning,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                    Text("تقييم الاتساق:", style = MaterialTheme.typography.labelLarge)
                                    Text(res.alignmentAssessment, style = MaterialTheme.typography.bodyMedium)
                                    Text("ملاءمة المنهج:", style = MaterialTheme.typography.labelLarge)
                                    Text(res.methodologyFit, style = MaterialTheme.typography.bodyMedium)
                                    if (res.keyRisksOrGaps.isNotEmpty()) {
                                        Text("نقاط تحتاج تدقيق الباحث:", style = MaterialTheme.typography.labelLarge)
                                        res.keyRisksOrGaps.forEach { gap ->
                                            Text("• $gap", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    Text("مقترح التطوير:", style = MaterialTheme.typography.labelLarge)
                                    Text(res.suggestedRefinements, style = MaterialTheme.typography.bodyMedium)
                                    HorizontalDivider()
                                    Text(
                                        text = res.verificationNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun MethodologyModule(
    project: ResearchProject,
    isBusy: Boolean,
    onSaveMethodology: (
        primaryMethodology: String,
        secondaryRaw: String,
        legalSystemOrMadhhab: String,
        methodologyNotes: String
    ) -> Unit
) {
    var primary by remember(project.id) { mutableStateOf(project.primaryMethodology) }
    var secondary by remember(project.id) { mutableStateOf(project.secondaryMethodologies.joinToString("، ")) }
    var systemOrMadhhab by remember(project.id) { mutableStateOf(project.legalSystemOrMadhhab.orEmpty()) }
    var notes by remember(project.id) { mutableStateOf(project.methodologyNotes.orEmpty()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "بطاقة الهوية المنهجية والعلمية",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${project.disciplineEnum().labelAr}: ${project.disciplineEnum().focusSummaryAr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    OutlinedTextField(
                        value = primary,
                        onValueChange = { primary = it },
                        label = { Text("المنهج الرئيسي *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = secondary,
                        onValueChange = { secondary = it },
                        label = { Text("المناهج المساعدة (مفصولة بفاصلة)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = systemOrMadhhab,
                        onValueChange = { systemOrMadhhab = it },
                        label = { Text("النظام القانوني أو المذهب الفقهي المعتمد") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("وظيفة كل منهج، مواضع توظيفه، والمصطلحات المركزية") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveMethodology(primary, secondary, systemOrMadhhab, notes) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("حفظ بطاقة الهوية المنهجية")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OutlineBuilderModule(
    nodes: List<OutlineNode>,
    sections: List<DocumentSection>,
    isBusy: Boolean,
    onAddNode: (OutlineLevel, String, Long, String) -> Unit,
    onUpdateStatus: (OutlineNode, OutlineNodeStatus) -> Unit,
    onDeleteNode: (String) -> Unit,
    onOpenNodeEditor: (OutlineNode) -> Unit,
    onEditNodeTitle: (OutlineNode, String) -> Unit = { _, _ -> },
    onMoveNodeUp: (OutlineNode) -> Unit = {},
    onMoveNodeDown: (OutlineNode) -> Unit = {}
) {
    var level by remember { mutableStateOf(OutlineLevel.CHAPTER) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var editingNode by remember { mutableStateOf<OutlineNode?>(null) }
    var editedTitle by remember { mutableStateOf("") }
    var pendingDeleteNode by remember { mutableStateOf<OutlineNode?>(null) }

    editingNode?.let { target ->
        AlertDialog(
            onDismissRequest = { editingNode = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.widthIn(max = 420.dp).padding(horizontal = 24.dp),
            title = { Text("تعديل عنوان عنصر الخطة") },
            text = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    label = { Text("العنوان الجديد (${target.levelEnum().labelAr})") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_outline_node_title_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditNodeTitle(target, editedTitle)
                        editingNode = null
                    },
                    enabled = editedTitle.trim().isNotEmpty(),
                    modifier = Modifier.testTag("confirm_edit_outline_node_button")
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingNode = null },
                    modifier = Modifier.testTag("cancel_edit_outline_node_button")
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

    pendingDeleteNode?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteNode = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.widthIn(max = 420.dp).padding(horizontal = 24.dp),
            title = { Text("حذف عنصر الخطة") },
            text = {
                Text("هل تريد حذف «${target.levelEnum().labelAr}: ${target.title}» من الخطة العلمية؟ لن يتم حذف مقاطع المتن المرتبطة.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteNode(target.id)
                        pendingDeleteNode = null
                    },
                    modifier = Modifier.testTag("confirm_delete_outline_node_button")
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteNode = null },
                    modifier = Modifier.testTag("cancel_delete_outline_node_button")
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "بناء الخطة العلمية والهيكل",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlineLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = level == lvl,
                                onClick = { level = lvl },
                                label = { Text(lvl.labelAr) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان ${level.labelAr} *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("outline_node_title_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات على هذا التقسيم") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onAddNode(level, title, nodes.size.toLong(), notes)
                            title = ""
                            notes = ""
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_outline_node_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة إلى الخطة")
                    }
                }
            }
        }

        if (nodes.isEmpty()) {
            item {
                Text(
                    text = "لم تُضف عناصر إلى الخطة بعد. ابدأ بإضافة باب أو فصل أو مبحث.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            itemsIndexed(nodes, key = { _, node -> node.id }) { index, node ->
                val indentPadding = when (node.levelEnum()) {
                    OutlineLevel.PART -> 0.dp
                    OutlineLevel.CHAPTER -> 10.dp
                    OutlineLevel.SECTION -> 20.dp
                    OutlineLevel.SUBSECTION -> 30.dp
                    OutlineLevel.BRANCH -> 40.dp
                }
                val hasLinkedSection = sections.any { it.outlineNodeId == node.id }
                val canMoveUp = !isBusy && index > 0
                val canMoveDown = !isBusy && index < nodes.lastIndex
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .padding(start = indentPadding)
                        .testTag("outline_node_card_${node.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${node.levelEnum().labelAr}: ${node.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (!node.notes.isNullOrBlank()) {
                                    Text(
                                        text = node.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onMoveNodeUp(node) },
                                    enabled = canMoveUp,
                                    modifier = Modifier.testTag("move_up_outline_node_${node.id}")
                                ) {
                                    Icon(
                                        Icons.Default.ArrowUpward,
                                        contentDescription = "تحريك عنصر الخطة لأعلى"
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveNodeDown(node) },
                                    enabled = canMoveDown,
                                    modifier = Modifier.testTag("move_down_outline_node_${node.id}")
                                ) {
                                    Icon(
                                        Icons.Default.ArrowDownward,
                                        contentDescription = "تحريك عنصر الخطة لأسفل"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingNode = node
                                        editedTitle = node.title
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("edit_outline_node_${node.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "تعديل عنوان عنصر الخطة"
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDeleteNode = node },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("delete_outline_node_${node.id}")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "حذف عنصر الخطة"
                                    )
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlineNodeStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = node.statusEnum() == st,
                                    onClick = { onUpdateStatus(node, st) },
                                    label = { Text(st.labelAr) }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onOpenNodeEditor(node) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (hasLinkedSection) "تحرير المتن المرتبط" else "إنشاء مقطع متن لهذا العنصر")
                        }
                    }
                }
            }
        }
    }
}
