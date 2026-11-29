package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.guides.ArabicOcrCapability
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.ExtractedRuleCategory
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.GuideScope
import com.example.domain.model.ResearchProject
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.RuleConfidence
import com.example.domain.model.RuleConflict
import com.example.domain.model.UniversityGuideDocument

private enum class RuleApprovalFilter(val labelAr: String, val status: RuleApprovalStatus?) {
    ALL("الكل", null),
    PENDING("بانتظار المراجعة", RuleApprovalStatus.PENDING),
    APPROVED("معتمدة (ملزمة)", RuleApprovalStatus.APPROVED),
    REJECTED("مرفوضة", RuleApprovalStatus.REJECTED)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversityGuideModule(
    project: ResearchProject,
    guides: List<UniversityGuideDocument>,
    rules: List<ExtractedGuideRule>,
    conflicts: List<RuleConflict>,
    isBusy: Boolean,
    isProcessingGuide: Boolean,
    onUploadGuide: (
        uri: Uri,
        title: String,
        issuingInstitution: String,
        scope: GuideScope,
        versionOrDate: String
    ) -> Unit,
    onRetryExtraction: (UniversityGuideDocument) -> Unit,
    onDeleteGuide: (UniversityGuideDocument) -> Unit,
    onApproveRule: (ExtractedGuideRule) -> Unit,
    onRejectRule: (ExtractedGuideRule) -> Unit,
    onEditRule: (
        rule: ExtractedGuideRule,
        newRuleText: String,
        newCategory: ExtractedRuleCategory,
        sourcePage: Int,
        sourceExcerpt: String
    ) -> Unit,
    onAddManualRule: (
        targetGuide: UniversityGuideDocument?,
        manualGuideTitle: String,
        manualIssuingInstitution: String,
        guideScope: GuideScope,
        ruleText: String,
        category: ExtractedRuleCategory,
        sourcePage: Int,
        sourceExcerpt: String,
        approvedImmediately: Boolean
    ) -> Unit
) {
    val context = LocalContext.current

    var guideTitle by remember(project.id) {
        mutableStateOf(
            project.university?.takeIf { it.isNotBlank() }?.let { "دليل $it" }
                ?: "دليل إعداد الرسائل العلمية"
        )
    }
    var issuingInstitution by remember(project.id) {
        mutableStateOf(
            listOfNotNull(project.university, project.college, project.department)
                .filter { it.isNotBlank() }
                .joinToString(" - ")
        )
    }
    var versionOrDate by remember { mutableStateOf("") }
    var selectedScope by remember { mutableStateOf(GuideScope.UNIVERSITY) }

    var approvalFilter by remember { mutableStateOf(RuleApprovalFilter.ALL) }
    var selectedGuideFilterId by remember { mutableStateOf<String?>(null) }

    var showManualRuleForm by remember { mutableStateOf(false) }
    var manualRuleText by remember { mutableStateOf("") }
    var manualCategory by remember { mutableStateOf(ExtractedRuleCategory.FONTS) }
    var manualPageText by remember { mutableStateOf("1") }
    var manualExcerpt by remember { mutableStateOf("") }
    var manualTargetGuideId by remember { mutableStateOf<String?>(null) }
    var manualApprovedImmediately by remember { mutableStateOf(false) }

    var editingRuleId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteGuide by remember { mutableStateOf<UniversityGuideDocument?>(null) }
    var expandedExtractedGuideIds by remember { mutableStateOf(setOf<String>()) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadGuide(
                uri,
                guideTitle.trim().ifEmpty { "دليل جامعي" },
                issuingInstitution.trim(),
                selectedScope,
                versionOrDate.trim()
            )
        }
    }

    val filteredRules = remember(rules, approvalFilter, selectedGuideFilterId) {
        rules.filter { rule ->
            val matchesApproval = approvalFilter.status == null || rule.approvalEnum() == approvalFilter.status
            val matchesGuide = selectedGuideFilterId == null || rule.guideId == selectedGuideFilterId
            matchesApproval && matchesGuide
        }
    }

    val approvedCount = remember(rules) { rules.count { it.approvalEnum() == RuleApprovalStatus.APPROVED } }
    val pendingCount = remember(rules) { rules.count { it.approvalEnum() == RuleApprovalStatus.PENDING } }
    val rejectedCount = remember(rules) { rules.count { it.approvalEnum() == RuleApprovalStatus.REJECTED } }

    if (pendingDeleteGuide != null) {
        val target = pendingDeleteGuide!!
        AlertDialog(
            onDismissRequest = { pendingDeleteGuide = null },
            title = { Text("حذف الدليل وقواعده") },
            text = {
                Text("هل تريد حذف الدليل «${target.title}» وجميع القواعد المستخرجة منه؟ سيتم حذف الملف المحلي أيضاً.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGuide(target)
                        if (selectedGuideFilterId == target.resolvedGuideId()) {
                            selectedGuideFilterId = null
                        }
                        pendingDeleteGuide = null
                    },
                    modifier = Modifier.testTag("confirm_delete_guide_button")
                ) {
                    Text("حذف نهائي", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGuide = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Upload & Guide Metadata Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "وحدة أدلة الجامعة واستخراج الضوابط الأكاديمية",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ارفع دليل الجامعة أو الكلية أو القسم بصيغة PDF أو DOCX أو صورة. تُستخرج الضوابط بوضع قيد المراجعة أولاً، ولا تصبح أي قاعدة ملزمة للمشروع إلا بعد اعتماد الباحث لها.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "تُحفظ ملفات الأدلة محلياً على جهازك داخل مساحة التطبيق الخاصة دون طلب أذونات تخزين، وتُحفظ النصوص والقواعد في سجل مشروعك السحابي. (${ArabicOcrCapability.UNAVAILABLE_REASON_AR})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = guideTitle,
                            onValueChange = { guideTitle = it },
                            label = { Text("عنوان الدليل *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("guide_title_input")
                        )
                        OutlinedTextField(
                            value = issuingInstitution,
                            onValueChange = { issuingInstitution = it },
                            label = { Text("الجهة المصدرة") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("guide_institution_input")
                        )
                    }

                    OutlinedTextField(
                        value = versionOrDate,
                        onValueChange = { versionOrDate = it },
                        label = { Text("الإصدار أو سنة الصدور (اختياري)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guide_version_input")
                    )

                    Text(
                        text = "نطاق الدليل",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GuideScope.entries.forEach { scope ->
                            FilterChip(
                                selected = selectedScope == scope,
                                onClick = { selectedScope = scope },
                                label = { Text(scope.labelAr) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("guide_scope_${scope.name.lowercase()}")
                            )
                        }
                    }

                    if (isProcessingGuide) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Button(
                        onClick = {
                            openDocumentLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "image/*"
                                )
                            )
                        },
                        enabled = !isProcessingGuide && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("guide_upload_button")
                    ) {
                        if (isProcessingGuide) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جارٍ قراءة الملف واستخراج الضوابط...")
                        } else {
                            Icon(Icons.Default.UploadFile, contentDescription = "رفع ملف دليل")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("اختيار ملف دليل (PDF / DOCX / صورة)")
                        }
                    }
                }
            }
        }

        // 2. Conflict Detection Banner (Never auto-resolves)
        if (conflicts.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
                        .testTag("guide_conflicts_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "تنبيه تعارض قواعد",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "تعارضات مرصودة بين القواعد المعتمدة (${conflicts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Text(
                            text = "يعرض رشيد القاعدتين المتعارضتين مع مصدريهما دون حسم تلقائي؛ يرجى رفض إحداهما أو تعديلها للحسم وفق المرجع المعتمد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        conflicts.forEach { conflict ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${conflict.category.labelAr} • ${conflict.reasonAr}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "١) ${conflict.firstRule.ruleText} — [${conflict.firstRule.guideTitle}، ص ${conflict.firstRule.sourcePage}]",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "٢) ${conflict.secondRule.ruleText} — [${conflict.secondRule.guideTitle}، ص ${conflict.secondRule.sourcePage}]",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Uploaded Guides List
        if (guides.isNotEmpty()) {
            item {
                Text(
                    text = "الأدلة المرفوعة للمشروع (${guides.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
                )
            }

            items(guides, key = { it.resolvedGuideId() }) { guide ->
                val gId = guide.resolvedGuideId()
                val status = guide.statusEnum()
                val guideRulesCount = rules.count { it.guideId == gId }
                val guideApprovedCount = rules.count {
                    it.guideId == gId && it.approvalEnum() == RuleApprovalStatus.APPROVED
                }
                val isPreviewExpanded = gId in expandedExtractedGuideIds

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
                        .testTag("guide_doc_card_$gId")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = guide.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val metaParts = buildList {
                                        add(guide.scopeEnum().labelAr)
                                        if (guide.issuingInstitution.isNotBlank()) add(guide.issuingInstitution)
                                        if (!guide.versionOrDate.isNullOrBlank()) add(guide.versionOrDate)
                                    }
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            ExtractionStatusBadge(status = status)
                        }

                        Text(
                            text = "الملف: ${guide.originalFileName} • الصفحات: ${guide.pageCount} • القواعد: $guideRulesCount (المعتمدة: $guideApprovedCount)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!guide.statusMessage.isNullOrBlank()) {
                            Text(
                                text = guide.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (status == GuideExtractionStatus.FAILED) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        if (isPreviewExpanded && !guide.extractedText.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "معاينة النص المستخرج (${guide.extractedText.length} حرفاً):",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = guide.extractedText.take(1500),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    selectedGuideFilterId = if (selectedGuideFilterId == gId) null else gId
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("filter_guide_btn_$gId")
                            ) {
                                Text(
                                    if (selectedGuideFilterId == gId) "عرض جميع الأدلة"
                                    else "عرض قواعد هذا الدليل ($guideRulesCount)"
                                )
                            }

                            if (!guide.extractedText.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        expandedExtractedGuideIds = if (isPreviewExpanded) {
                                            expandedExtractedGuideIds - gId
                                        } else {
                                            expandedExtractedGuideIds + gId
                                        }
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("preview_guide_text_btn_$gId")
                                ) {
                                    Icon(
                                        imageVector = if (isPreviewExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isPreviewExpanded) "إخفاء النص" else "معاينة النص")
                                }

                                OutlinedButton(
                                    onClick = { onRetryExtraction(guide) },
                                    enabled = !isProcessingGuide && !isBusy,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("retry_guide_btn_$gId")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إعادة استخراج القواعد")
                                }
                            }

                            TextButton(
                                onClick = { pendingDeleteGuide = guide },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("delete_guide_btn_$gId")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف الدليل")
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("حذف")
                            }
                        }
                    }
                }
            }
        }

        // 4. Rules Header, Summary, Approval Filter & Manual Add Toggle
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مراجعة القواعد المستخرجة (${rules.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "المعتمدة: $approvedCount • بانتظار المراجعة: $pendingCount • المرفوضة: $rejectedCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { showManualRuleForm = !showManualRuleForm },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("toggle_manual_rule_form")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "إضافة قاعدة يدوياً")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (showManualRuleForm) "إغلاق النموذج" else "قاعدة يدوية")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RuleApprovalFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = approvalFilter == filter,
                                onClick = { approvalFilter = filter },
                                label = { Text(filter.labelAr) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("rule_filter_${filter.name.lowercase()}")
                            )
                        }
                    }

                    if (guides.size > 1) {
                        HorizontalDivider()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedGuideFilterId == null,
                                onClick = { selectedGuideFilterId = null },
                                label = { Text("كل الأدلة") },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                            guides.forEach { g ->
                                val gId = g.resolvedGuideId()
                                FilterChip(
                                    selected = selectedGuideFilterId == gId,
                                    onClick = { selectedGuideFilterId = gId },
                                    label = { Text(g.title) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                )
                            }
                        }
                    }

                    if (showManualRuleForm) {
                        HorizontalDivider()
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("manual_rule_form")
                        ) {
                            Text(
                                text = "إضافة قاعدة يدوياً مع توثيق الصفحة والمصدر",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (guides.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = manualTargetGuideId == null,
                                        onClick = { manualTargetGuideId = null },
                                        label = { Text("دليل يدوي (${guideTitle.ifBlank { "دليل الجامعة" }})") },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    )
                                    guides.forEach { g ->
                                        val gId = g.resolvedGuideId()
                                        FilterChip(
                                            selected = manualTargetGuideId == gId,
                                            onClick = { manualTargetGuideId = gId },
                                            label = { Text(g.title) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "التصنيف",
                                style = MaterialTheme.typography.labelMedium
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ExtractedRuleCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = manualCategory == cat,
                                        onClick = { manualCategory = cat },
                                        label = { Text(cat.labelAr) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = manualPageText,
                                    onValueChange = { input ->
                                        manualPageText = input.filter { it.isDigit() }
                                    },
                                    label = { Text("رقم الصفحة") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(0.35f)
                                        .testTag("manual_rule_page_input")
                                )
                                OutlinedTextField(
                                    value = manualExcerpt,
                                    onValueChange = { manualExcerpt = it },
                                    label = { Text("الاقتباس المرجعي (اختياري)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.65f)
                                        .testTag("manual_rule_excerpt_input")
                                )
                            }

                            OutlinedTextField(
                                value = manualRuleText,
                                onValueChange = { manualRuleText = it },
                                label = { Text("نص القاعدة *") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manual_rule_text_input")
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Checkbox(
                                    checked = manualApprovedImmediately,
                                    onCheckedChange = { manualApprovedImmediately = it },
                                    modifier = Modifier.testTag("manual_rule_approve_checkbox")
                                )
                                Text(
                                    text = "اعتماد القاعدة مباشرة كقاعدة ملزمة للمشروع",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Button(
                                onClick = {
                                    val targetGuide = guides.firstOrNull {
                                        it.resolvedGuideId() == manualTargetGuideId
                                    }
                                    onAddManualRule(
                                        targetGuide,
                                        guideTitle,
                                        issuingInstitution,
                                        selectedScope,
                                        manualRuleText,
                                        manualCategory,
                                        manualPageText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                                        manualExcerpt,
                                        manualApprovedImmediately
                                    )
                                    manualRuleText = ""
                                    manualExcerpt = ""
                                    showManualRuleForm = false
                                },
                                enabled = !isBusy && manualRuleText.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("submit_manual_rule_button")
                            ) {
                                Text("حفظ القاعدة")
                            }
                        }
                    }
                }
            }
        }

        // 5. Empty State or Rule Review Cards
        if (filteredRules.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = if (rules.isEmpty()) {
                            "لم تُسجّل أو تُستخرج قواعد بعد. اختر ملف دليل جامعة لبدء الاستخراج التلقائي، أو أضف قاعدة يدوياً."
                        } else {
                            "لا توجد قواعد تطابق التصفية الحالية."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(filteredRules, key = { "${it.guideId}_${it.id}" }) { rule ->
                GuideRuleReviewCard(
                    rule = rule,
                    isEditing = editingRuleId == rule.id,
                    onStartEdit = { editingRuleId = rule.id },
                    onCancelEdit = { editingRuleId = null },
                    onSaveEdit = { newText, newCat, page, excerpt ->
                        onEditRule(rule, newText, newCat, page, excerpt)
                        editingRuleId = null
                    },
                    onApprove = { onApproveRule(rule) },
                    onReject = { onRejectRule(rule) }
                )
            }
        }
    }
}

@Composable
private fun ExtractionStatusBadge(status: GuideExtractionStatus) {
    val (bg, fg) = when (status) {
        GuideExtractionStatus.QUEUED,
        GuideExtractionStatus.EXTRACTING ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        GuideExtractionStatus.EXTRACTED,
        GuideExtractionStatus.REVIEWING ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        GuideExtractionStatus.COMPLETED ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        GuideExtractionStatus.PARTIAL ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        GuideExtractionStatus.FAILED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        color = bg,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = status.labelAr,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuideRuleReviewCard(
    rule: ExtractedGuideRule,
    isEditing: Boolean,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: (String, ExtractedRuleCategory, Int, String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val approval = rule.approvalEnum()
    val borderColor = when (approval) {
        RuleApprovalStatus.APPROVED -> MaterialTheme.colorScheme.secondary
        RuleApprovalStatus.REJECTED -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        RuleApprovalStatus.PENDING -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    var editText by remember(rule.id, isEditing) { mutableStateOf(rule.ruleText) }
    var editCategory by remember(rule.id, isEditing) { mutableStateOf(rule.categoryEnum()) }
    var editPage by remember(rule.id, isEditing) {
        mutableStateOf(rule.sourcePage.coerceAtLeast(1L).toString())
    }
    var editExcerpt by remember(rule.id, isEditing) { mutableStateOf(rule.sourceExcerpt) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .widthIn(max = 880.dp)
            .fillMaxWidth()
            .testTag("rule_card_${rule.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = {},
                    label = { Text(rule.categoryEnum().labelAr) }
                )
                RuleApprovalBadge(approval = approval)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (rule.manualEntry) "إدخال يدوي" else "ثقة الاستخراج: ${rule.confidenceEnum().labelAr}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (isEditing) {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    label = { Text("نص القاعدة") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_rule_text_${rule.id}")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = editPage,
                        onValueChange = { input -> editPage = input.filter { it.isDigit() } },
                        label = { Text("الصفحة") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.3f)
                            .testTag("edit_rule_page_${rule.id}")
                    )
                    OutlinedTextField(
                        value = editExcerpt,
                        onValueChange = { editExcerpt = it },
                        label = { Text("الاقتباس من المصدر") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.7f)
                            .testTag("edit_rule_excerpt_${rule.id}")
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExtractedRuleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = editCategory == cat,
                            onClick = { editCategory = cat },
                            label = { Text(cat.labelAr) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveEdit(
                                editText,
                                editCategory,
                                editPage.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                                editExcerpt
                            )
                        },
                        enabled = editText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("save_edit_rule_btn_${rule.id}")
                    ) {
                        Text("حفظ التعديل")
                    }
                    OutlinedButton(
                        onClick = onCancelEdit,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("cancel_edit_rule_btn_${rule.id}")
                    ) {
                        Text("إلغاء")
                    }
                }
            } else {
                Text(
                    text = rule.ruleText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                val provenance = buildString {
                    append("المصدر: ")
                    append(rule.guideTitle.ifBlank { "دليل الجامعة" })
                    if (rule.issuingInstitution.isNotBlank()) {
                        append(" — ")
                        append(rule.issuingInstitution)
                    }
                    append(" (صفحة ${rule.sourcePage.coerceAtLeast(1L)})")
                    if (!rule.versionOrDate.isNullOrBlank()) {
                        append(" • ")
                        append(rule.versionOrDate)
                    }
                }
                Text(
                    text = provenance,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (rule.sourceExcerpt.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "النص المصدري: «${rule.sourceExcerpt}»",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        enabled = approval != RuleApprovalStatus.APPROVED,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("approve_rule_btn_${rule.id}")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "اعتماد القاعدة")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (approval == RuleApprovalStatus.APPROVED) "معتمدة" else "اعتماد")
                    }

                    OutlinedButton(
                        onClick = onStartEdit,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("edit_rule_btn_${rule.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "تعديل القاعدة")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تعديل")
                    }

                    OutlinedButton(
                        onClick = onReject,
                        enabled = approval != RuleApprovalStatus.REJECTED,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("reject_rule_btn_${rule.id}")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "رفض القاعدة")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (approval == RuleApprovalStatus.REJECTED) "مرفوضة" else "رفض")
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleApprovalBadge(approval: RuleApprovalStatus) {
    val (bg, fg) = when (approval) {
        RuleApprovalStatus.APPROVED ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        RuleApprovalStatus.REJECTED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        RuleApprovalStatus.PENDING ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(color = bg, shape = MaterialTheme.shapes.small) {
        Text(
            text = approval.labelAr,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
