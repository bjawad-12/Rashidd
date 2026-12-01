package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AcademicIntegrityEngine
import com.example.domain.model.AiDecision
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.AiInterventionType
import com.example.domain.model.DocumentSection
import com.example.domain.model.IntegrityCheckRecord
import com.example.domain.model.IntegrityIssue
import com.example.domain.model.IntegrityIssueType
import com.example.domain.model.IntegrityReport
import com.example.domain.model.IntegritySeverity
import com.example.domain.model.IssueResolutionStatus
import com.example.domain.model.OwnershipQuestionAnswer
import com.example.domain.model.OwnershipTestRecord
import com.example.domain.model.ResearchProject
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SimilarityCandidate
import com.example.domain.model.SimilarityClassification
import com.example.domain.model.SourceRecord
import kotlin.math.roundToInt

enum class IntegrityModuleTab(val labelAr: String) {
    ISSUES("تنبيهات التوثيق"),
    SIMILARITY("التقارب النصي"),
    AI_LOGS("سجل الذكاء الاصطناعي"),
    OWNERSHIP_TEST("استيعاب الباحث"),
    REPORT("تقرير النزاهة")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AcademicIntegrityModule(
    project: ResearchProject,
    sections: List<DocumentSection>,
    sources: List<SourceRecord>,
    checks: List<IntegrityCheckRecord>,
    issues: List<IntegrityIssue>,
    similarityCandidates: List<SimilarityCandidate>,
    aiLogs: List<AiInterventionLog>,
    revisions: List<RevisionEntry>,
    ownershipTests: List<OwnershipTestRecord>,
    integrityReport: IntegrityReport?,
    selectedCandidateForComparison: SimilarityCandidate?,
    isRunningCheck: Boolean,
    isBusy: Boolean,
    onRunCitationInspection: () -> Unit,
    onRunSimilarityDetection: () -> Unit,
    onRunFullAudit: () -> Unit,
    onUpdateSimilarityConfig: (threshold: Double, commonPhrases: List<String>, excludedSources: List<String>) -> Unit,
    onUpdateIssueStatus: (issueId: String, status: IssueResolutionStatus) -> Unit,
    onSelectCandidateForCompare: (SimilarityCandidate?) -> Unit,
    onSaveOwnershipTest: (sectionId: String, sectionTitle: String, answers: List<OwnershipQuestionAnswer>, existingTestId: String?) -> Unit,
    onDeleteOwnershipTest: (testId: String) -> Unit,
    onGenerateReport: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(IntegrityModuleTab.ISSUES) }
    var showConfigPanel by remember { mutableStateOf(false) }

    var thresholdSlider by remember(project.similarityThreshold) {
        mutableFloatStateOf(project.resolvedSimilarityThreshold().toFloat())
    }
    var customPhrases by remember(project.commonPhrases) {
        mutableStateOf(project.commonPhrases)
    }
    var newPhraseInput by remember { mutableStateOf("") }
    var excludedSourceIds by remember(project.excludedSources) {
        mutableStateOf(project.excludedSources.toSet())
    }

    var selectedAiTypeFilter by remember { mutableStateOf<AiInterventionType?>(null) }
    var selectedAiDecisionFilter by remember { mutableStateOf<AiDecision?>(null) }

    // Ownership test state
    val defaultSection = sections.firstOrNull()
    var selectedOwnershipSectionId by remember(sections) { mutableStateOf(defaultSection?.id ?: "general") }
    var selectedOwnershipSectionTitle by remember(sections) {
        mutableStateOf(defaultSection?.title ?: "عموم البحث")
    }
    var ownershipAnswers by remember {
        mutableStateOf(AcademicIntegrityEngine.OWNERSHIP_QUESTIONS.map { "" })
    }

    if (selectedCandidateForComparison != null) {
        SimilarityComparisonDialog(
            candidate = selectedCandidateForComparison,
            onDismiss = { onSelectCandidateForCompare(null) }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("academic_integrity_module"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Header Advisory Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxWidth()
                    .testTag("integrity_header_card")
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
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "النزاهة العلمية وشفافية المسار البحثي",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "النزاهة العلمية وشفافية المسار البحثي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "جميع التنبيهات استرشادية لمساعدة الباحث في ضبط التوثيق والحواشي ولا تعدل المتن تلقائياً. يقتصر الفحص على مكتبة الباحث المسجلة داخل المشروع ولا يتصل بأي قواعد خارجية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onRunCitationInspection()
                                selectedTab = IntegrityModuleTab.ISSUES
                            },
                            enabled = !isRunningCheck,
                            modifier = Modifier.testTag("integrity_btn_inspect_citations")
                        ) {
                            Icon(Icons.Default.FactCheck, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("فحص التوثيق والحواشي")
                        }

                        Button(
                            onClick = {
                                onRunSimilarityDetection()
                                selectedTab = IntegrityModuleTab.SIMILARITY
                            },
                            enabled = !isRunningCheck,
                            modifier = Modifier.testTag("integrity_btn_detect_similarity")
                        ) {
                            Icon(Icons.Default.Compare, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("فحص التقارب النصي")
                        }

                        OutlinedButton(
                            onClick = {
                                onGenerateReport()
                                selectedTab = IntegrityModuleTab.REPORT
                            },
                            enabled = !isRunningCheck,
                            modifier = Modifier.testTag("integrity_btn_generate_report")
                        ) {
                            Icon(Icons.Default.Assessment, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("إصدار تقرير النزاهة")
                        }

                        OutlinedButton(
                            onClick = { showConfigPanel = !showConfigPanel },
                            modifier = Modifier.testTag("integrity_btn_toggle_config")
                        ) {
                            Icon(Icons.Default.Policy, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(if (showConfigPanel) "إخفاء الإعدادات" else "إعدادات المطابقة")
                        }
                    }

                    if (isRunningCheck) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("جارٍ تنفيذ الفحص داخل مكتبة المشروع...", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    val openIssuesCount = issues.count { it.statusEnum() == IssueResolutionStatus.OPEN }
                    Text(
                        text = "• تنبيهات مفتوحة: $openIssuesCount (إجمالي ${issues.size})  • حالات تقارب: ${similarityCandidates.size}  • تدخلات AI موثقة: ${aiLogs.size}  • إصدارات المتن: ${revisions.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Similarity Configuration Card
        if (showConfigPanel) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .widthIn(max = 900.dp)
                        .fillMaxWidth()
                        .testTag("integrity_config_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "إعدادات فحص التقارب النصي (داخل مكتبة المشروع)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        val pct = (thresholdSlider * 100f).roundToInt()
                        Text(
                            text = "عتبة التقارب اللفظي: $pct% (الافتراضي 65%)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = thresholdSlider,
                            onValueChange = { thresholdSlider = it },
                            valueRange = 0.30f..0.95f,
                            modifier = Modifier.testTag("integrity_threshold_slider")
                        )

                        HorizontalDivider()

                        Text(
                            text = "العبارات الاصطلاحية والشائعة المستثناة (${customPhrases.size} مضافة + ${AcademicIntegrityEngine.DEFAULT_COMMON_PHRASES.size} افتراضية)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newPhraseInput,
                                onValueChange = { newPhraseInput = it },
                                label = { Text("أضف عبارة شائعة أو قاعدة فقهية/قانونية") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("integrity_common_phrase_input")
                            )
                            IconButton(
                                onClick = {
                                    val clean = newPhraseInput.trim()
                                    if (clean.isNotEmpty() && clean !in customPhrases) {
                                        customPhrases = customPhrases + clean
                                        newPhraseInput = ""
                                    }
                                },
                                modifier = Modifier.testTag("integrity_btn_add_phrase")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "إضافة عبارة")
                            }
                        }

                        if (customPhrases.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                customPhrases.forEach { phrase ->
                                    AssistChip(
                                        onClick = { customPhrases = customPhrases - phrase },
                                        label = { Text(phrase) },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "إزالة العبارة",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (sources.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                text = "استبعاد مصادر محددة من المقارنة النصية:",
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sources.forEach { src ->
                                    val sid = src.resolvedSourceId()
                                    val isExcluded = sid in excludedSourceIds
                                    FilterChip(
                                        selected = isExcluded,
                                        onClick = {
                                            excludedSourceIds = if (isExcluded) {
                                                excludedSourceIds - sid
                                            } else {
                                                excludedSourceIds + sid
                                            }
                                        },
                                        label = { Text(src.title.ifBlank { sid }.take(30)) }
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    onUpdateSimilarityConfig(
                                        thresholdSlider.toDouble(),
                                        customPhrases,
                                        excludedSourceIds.toList()
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("integrity_btn_save_config")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text("حفظ إعدادات المطابقة")
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdateSimilarityConfig(
                                        thresholdSlider.toDouble(),
                                        customPhrases,
                                        excludedSourceIds.toList()
                                    )
                                    onRunFullAudit()
                                },
                                enabled = !isRunningCheck
                            ) {
                                Text("حفظ وإعادة الفحص الشامل")
                            }
                        }
                    }
                }
            }
        }

        // 3. Navigation Tabs
        item {
            ScrollableTabRow(
                selectedTabIndex = selectedTab.ordinal,
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxWidth(),
                edgePadding = 4.dp
            ) {
                IntegrityModuleTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = {
                            if (tab == IntegrityModuleTab.REPORT && integrityReport == null) {
                                onGenerateReport()
                            }
                            selectedTab = tab
                        },
                        text = { Text(tab.labelAr) },
                        modifier = Modifier.testTag("integrity_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // 4. Active Tab Content
        when (selectedTab) {
            IntegrityModuleTab.ISSUES -> {
                if (issues.isEmpty()) {
                    item {
                        EmptyIntegrityStateCard(
                            title = "لا توجد تنبيهات توثيق مسجلة حالياً",
                            subtitle = "اضغط «فحص التوثيق والحواشي» لفحص علامات التنصيص، إحالات الحواشي، أرقام الصفحات، اكتمال المراجع، وتناسق الإسناد."
                        )
                    }
                } else {
                    val grouped = issues.groupBy { it.issueTypeEnum() }
                    grouped.forEach { (issueType, list) ->
                        item(key = "grp_${issueType.name}") {
                            Text(
                                text = "${issueType.labelAr} (${list.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .widthIn(max = 900.dp)
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            )
                        }
                        items(list, key = { it.resolvedIssueId() }) { issue ->
                            CitationIssueCard(
                                issue = issue,
                                onUpdateStatus = { newStatus ->
                                    onUpdateIssueStatus(issue.resolvedIssueId(), newStatus)
                                }
                            )
                        }
                    }
                }
            }

            IntegrityModuleTab.SIMILARITY -> {
                if (similarityCandidates.isEmpty()) {
                    item {
                        EmptyIntegrityStateCard(
                            title = "لا توجد حالات تقارب نصي فوق العتبة المحددة",
                            subtitle = "اضغط «فحص التقارب النصي» لمقارنة فقرات المتن مع مقاطع مكتبة المصادر المرفوعة فقط."
                        )
                    }
                } else {
                    items(similarityCandidates, key = { it.resolvedCandidateId() }) { candidate ->
                        SimilarityCandidateCard(
                            candidate = candidate,
                            onVerifyClick = { onSelectCandidateForCompare(candidate) }
                        )
                    }
                }
            }

            IntegrityModuleTab.AI_LOGS -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxWidth()
                            .testTag("integrity_ai_logs_readonly_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.History, contentDescription = null)
                                Text(
                                    text = "سجل تدخلات الذكاء الاصطناعي (للقراءة فقط — غير قابل للحذف أو التعديل)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedAiTypeFilter == null,
                                    onClick = { selectedAiTypeFilter = null },
                                    label = { Text("كل الأنواع") }
                                )
                                AiInterventionType.entries.forEach { t ->
                                    if (aiLogs.any { it.interventionTypeEnum() == t }) {
                                        FilterChip(
                                            selected = selectedAiTypeFilter == t,
                                            onClick = {
                                                selectedAiTypeFilter = if (selectedAiTypeFilter == t) null else t
                                            },
                                            label = { Text(t.labelAr) }
                                        )
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedAiDecisionFilter == null,
                                    onClick = { selectedAiDecisionFilter = null },
                                    label = { Text("كل القرارات") }
                                )
                                listOf(
                                    AiDecision.ACCEPTED,
                                    AiDecision.EDITED_ACCEPTED,
                                    AiDecision.REJECTED,
                                    AiDecision.PENDING
                                ).forEach { dec ->
                                    FilterChip(
                                        selected = selectedAiDecisionFilter == dec,
                                        onClick = {
                                            selectedAiDecisionFilter = if (selectedAiDecisionFilter == dec) null else dec
                                        },
                                        label = { Text(dec.labelAr) }
                                    )
                                }
                            }
                        }
                    }
                }

                val filteredLogs = aiLogs.filter { log ->
                    (selectedAiTypeFilter == null || log.interventionTypeEnum() == selectedAiTypeFilter) &&
                        (selectedAiDecisionFilter == null || log.decisionEnum() == selectedAiDecisionFilter)
                }

                if (filteredLogs.isEmpty()) {
                    item {
                        EmptyIntegrityStateCard(
                            title = "لا توجد سجلات مطابقة لعوامل التصفية",
                            subtitle = "تُسجَّل كل استدعاءات الذكاء الاصطناعي تلقائياً عند طلب المساعدة البحثية أو المراجعة."
                        )
                    }
                } else {
                    items(filteredLogs, key = { it.resolvedInterventionId() }) { log ->
                        ReadOnlyAiLogCard(log = log)
                    }
                }
            }

            IntegrityModuleTab.OWNERSHIP_TEST -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxWidth()
                            .testTag("integrity_ownership_test_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "اختبار استيعاب الباحث والاستعداد للمناقشة (اختياري)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ownership_test_disclaimer")
                            ) {
                                Text(
                                    text = AcademicIntegrityEngine.OWNERSHIP_TEST_DISCLAIMER,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            if (sections.isNotEmpty()) {
                                Text("اختر المبحث أو القسم المستهدف:", style = MaterialTheme.typography.labelLarge)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    sections.forEach { sec ->
                                        FilterChip(
                                            selected = selectedOwnershipSectionId == sec.id,
                                            onClick = {
                                                selectedOwnershipSectionId = sec.id
                                                selectedOwnershipSectionTitle = sec.title
                                            },
                                            label = { Text(sec.title.take(32)) }
                                        )
                                    }
                                }
                            }

                            AcademicIntegrityEngine.OWNERSHIP_QUESTIONS.forEachIndexed { idx, question ->
                                OutlinedTextField(
                                    value = ownershipAnswers.getOrElse(idx) { "" },
                                    onValueChange = { updated ->
                                        ownershipAnswers = ownershipAnswers.toMutableList().also { list ->
                                            if (idx < list.size) list[idx] = updated
                                        }
                                    },
                                    label = { Text("${idx + 1}. $question") },
                                    minLines = 2,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ownership_question_input_$idx")
                                )
                            }

                            Button(
                                onClick = {
                                    val qa = AcademicIntegrityEngine.OWNERSHIP_QUESTIONS.mapIndexed { idx, q ->
                                        OwnershipQuestionAnswer(
                                            questionIndex = idx,
                                            questionAr = q,
                                            answer = ownershipAnswers.getOrElse(idx) { "" }
                                        )
                                    }
                                    onSaveOwnershipTest(
                                        selectedOwnershipSectionId,
                                        selectedOwnershipSectionTitle,
                                        qa,
                                        null
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("ownership_btn_save")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text("حفظ بطاقة الاستعداد للمناقشة")
                            }
                        }
                    }
                }

                if (ownershipTests.isNotEmpty()) {
                    item {
                        Text(
                            text = "بطاقات الاستعداد المحفوظة (${ownershipTests.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .widthIn(max = 900.dp)
                                .fillMaxWidth()
                        )
                    }
                    items(ownershipTests, key = { it.resolvedTestId() }) { record ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .widthIn(max = 900.dp)
                                .fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = record.sectionTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = { onDeleteOwnershipTest(record.resolvedTestId()) },
                                        modifier = Modifier.testTag("ownership_delete_${record.resolvedTestId()}")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف البطاقة")
                                    }
                                }
                                Text(
                                    text = record.disclaimerAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                record.questionsAndAnswers.filter { it.answer.isNotBlank() }.forEach { qa ->
                                    Text(
                                        text = "• ${qa.questionAr}\n  ${qa.answer}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            IntegrityModuleTab.REPORT -> {
                item {
                    val report = integrityReport
                    if (report == null) {
                        EmptyIntegrityStateCard(
                            title = "لم يصدر تقرير النزاهة بعد",
                            subtitle = "اضغط «إصدار تقرير النزاهة» لتجميع نتائج فحص التوثيق والتقارب النصي وسجل الذكاء الاصطناعي وسجل الإصدارات."
                        )
                    } else {
                        IntegrityReportViewerCard(report = report)
                    }
                }
            }
        }
    }
}

@Composable
private fun CitationIssueCard(
    issue: IntegrityIssue,
    onUpdateStatus: (IssueResolutionStatus) -> Unit
) {
    val severityColor = when (issue.severityEnum()) {
        IntegritySeverity.HIGH -> MaterialTheme.colorScheme.error
        IntegritySeverity.MEDIUM -> MaterialTheme.colorScheme.tertiary
        IntegritySeverity.LOW -> MaterialTheme.colorScheme.secondary
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, severityColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .widthIn(max = 900.dp)
            .fillMaxWidth()
            .testTag("integrity_issue_card_${issue.resolvedIssueId()}")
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = severityColor, modifier = Modifier.size(18.dp))
                    Text(
                        text = issue.issueTypeEnum().labelAr,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    color = severityColor.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = "تحذير فقط • ${issue.severityEnum().labelAr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = severityColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = issue.descriptionAr,
                style = MaterialTheme.typography.bodyMedium
            )

            if (!issue.excerpt.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "«${issue.excerpt}»",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!issue.recommendationAr.isNullOrBlank()) {
                Text(
                    text = "التوصية: ${issue.recommendationAr}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الحالة: ${issue.statusEnum().labelAr}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                if (issue.statusEnum() != IssueResolutionStatus.REVIEWED) {
                    TextButton(
                        onClick = { onUpdateStatus(IssueResolutionStatus.REVIEWED) },
                        modifier = Modifier.testTag("issue_review_btn_${issue.resolvedIssueId()}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("تمت المراجعة")
                    }
                }
                if (issue.statusEnum() != IssueResolutionStatus.DISMISSED) {
                    TextButton(
                        onClick = { onUpdateStatus(IssueResolutionStatus.DISMISSED) },
                        modifier = Modifier.testTag("issue_dismiss_btn_${issue.resolvedIssueId()}")
                    ) {
                        Text("تجاوز")
                    }
                }
            }
        }
    }
}

@Composable
private fun SimilarityCandidateCard(
    candidate: SimilarityCandidate,
    onVerifyClick: () -> Unit
) {
    val classification = candidate.classificationEnum()
    val badgeColor = when (classification) {
        SimilarityClassification.VERBATIM_UNCITED -> MaterialTheme.colorScheme.error
        SimilarityClassification.SUSPICIOUS_PARAPHRASE -> MaterialTheme.colorScheme.tertiary
        SimilarityClassification.PROPER_PARAPHRASE -> MaterialTheme.colorScheme.primary
        SimilarityClassification.LEGITIMATE_QUOTE -> MaterialTheme.colorScheme.secondary
        SimilarityClassification.COMMON_PHRASE -> MaterialTheme.colorScheme.outline
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .widthIn(max = 900.dp)
            .fillMaxWidth()
            .testTag("similarity_candidate_card_${candidate.resolvedCandidateId()}")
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
                        text = "${candidate.manuscriptParagraphRef.sectionTitle} — فقرة ${candidate.manuscriptParagraphRef.paragraphIndex + 1} (${candidate.manuscriptParagraphRef.charRangeLabel()})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "المصدر: ${candidate.sourceTitle} • ص ${candidate.sourcePageNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = "${candidate.percentageLabel()} • ${classification.labelAr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "مقتطف المتن: ${candidate.manuscriptExcerpt.take(180)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "طول التطابق التقديري: ${candidate.overlapLength} حرفاً",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onVerifyClick,
                    modifier = Modifier.testTag("similarity_verify_btn_${candidate.resolvedCandidateId()}")
                ) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("تحقق")
                }
            }
        }
    }
}

@Composable
private fun SimilarityComparisonDialog(
    candidate: SimilarityCandidate,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("similarity_compare_dialog"),
        title = {
            Text(
                text = "مقارنة جنباً إلى جنب (${candidate.percentageLabel()})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compare_manuscript_box")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "نص الباحث (${candidate.manuscriptParagraphRef.sectionTitle} — فقرة ${candidate.manuscriptParagraphRef.paragraphIndex + 1})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = candidate.manuscriptExcerpt,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compare_source_box")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "مقطع المصدر (${candidate.sourceTitle} — ص ${candidate.sourcePageNumber})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = candidate.sourceExcerpt,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Text(
                    text = "التصنيف الاسترشادي: ${candidate.classificationEnum().labelAr}. القرار النهائي في التوثيق أو إعادة الصياغة يعود للباحث وحده.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
private fun ReadOnlyAiLogCard(log: AiInterventionLog) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .widthIn(max = 900.dp)
            .fillMaxWidth()
            .testTag("ai_log_readonly_card_${log.resolvedInterventionId()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${log.interventionTypeEnum().labelAr} • ${log.taskLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = log.decisionEnum().labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (log.resolvedInstruction().isNotBlank()) {
                Text(
                    text = "تعليمة الباحث: ${log.resolvedInstruction()}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (log.originalText.isNotBlank()) {
                Text(
                    text = "النص الأصلي: ${log.originalText.take(200)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (log.resolvedAiSuggestion().isNotBlank()) {
                Text(
                    text = "مقترح الذكاء الاصطناعي: ${log.resolvedAiSuggestion().take(200)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (!log.researcherEdit.isNullOrBlank()) {
                Text(
                    text = "تعديل الباحث: ${log.researcherEdit.take(200)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!log.acceptedText.isNullOrBlank()) {
                Text(
                    text = "النص المعتمد: ${log.acceptedText.take(200)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = "النموذج: ${log.modelName} • حالة التوثيق: ${if (log.logged) "موثّق تلقائياً" else "غير موثّق"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IntegrityReportViewerCard(report: IntegrityReport) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier
            .widthIn(max = 900.dp)
            .fillMaxWidth()
            .testTag("integrity_report_viewer")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "تقرير النزاهة العلمية والشفافية البحثية (للقراءة فقط)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "المشروع: ${report.projectTitle} • عتبة التقارب المعتمدة: ${(report.similarityThreshold * 100).roundToInt()}%",
                style = MaterialTheme.typography.bodyMedium
            )

            HorizontalDivider()

            Text(
                text = "1. فحص التوثيق والحواشي: ${report.citationIssues.size} تنبيه",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            val bySeverity = report.citationIssues.groupingBy { it.severityEnum() }.eachCount()
            Text(
                text = "• مرتفعة: ${bySeverity[IntegritySeverity.HIGH] ?: 0} • متوسطة: ${bySeverity[IntegritySeverity.MEDIUM] ?: 0} • منخفضة: ${bySeverity[IntegritySeverity.LOW] ?: 0}",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = "2. التقارب النصي مع مكتبة الباحث: ${report.similarityCandidates.size} حالة",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            val byClass = report.similarityCandidates.groupingBy { it.classificationEnum() }.eachCount()
            Text(
                text = "• اقتباس موثق: ${byClass[SimilarityClassification.LEGITIMATE_QUOTE] ?: 0} • إعادة صياغة موثقة: ${byClass[SimilarityClassification.PROPER_PARAPHRASE] ?: 0} • تقارب يحتاج مراجعة: ${byClass[SimilarityClassification.SUSPICIOUS_PARAPHRASE] ?: 0} • تطابق غير محال: ${byClass[SimilarityClassification.VERBATIM_UNCITED] ?: 0}",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = "3. ملخص تدخلات الذكاء الاصطناعي: ${report.aiInterventionSummary.totalInterventions} تدخل (${report.aiInterventionSummary.loggedCount} موثقة)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (report.aiInterventionSummary.countsByDecision.isNotEmpty()) {
                Text(
                    text = report.aiInterventionSummary.countsByDecision.entries.joinToString(" • ") {
                        "${it.key.labelAr}: ${it.value}"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Text(
                text = "4. سجل الإصدارات والمراجعات: ${report.revisionHistorySummary.totalRevisions} نسخة محفوظة",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "5. بطاقات الاستعداد للمناقشة: ${report.ownershipTests.size} بطاقة مسجلة",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("integrity_report_mandatory_disclaimer")
            ) {
                Text(
                    text = report.disclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyIntegrityStateCard(
    title: String,
    subtitle: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .widthIn(max = 900.dp)
            .fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
