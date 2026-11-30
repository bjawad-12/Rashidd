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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.domain.model.FindingsAlignment
import com.example.domain.model.GapAnalysisResult
import com.example.domain.model.PreviousStudiesEngine
import com.example.domain.model.PreviousStudyComparisonTable
import com.example.domain.model.PreviousStudyRecord
import com.example.domain.model.ResearchProject
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.StudyAnalysisStatus
import com.example.domain.model.StudyFinding
import com.example.ui.state.AiActionState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreviousStudiesModule(
    project: ResearchProject,
    studies: List<PreviousStudyRecord>,
    sourceRecords: List<SourceRecord>,
    indexedPassages: List<SourcePassage>,
    comparisonTable: PreviousStudyComparisonTable,
    minGapStudies: Int,
    gapAnalysisState: AiActionState<GapAnalysisResult>,
    isBusy: Boolean,
    onSaveStudy: (PreviousStudyRecord) -> Unit,
    onDeleteStudy: (String) -> Unit,
    onUpdateComparisonConclusion: (String) -> Unit,
    onSetMinGapStudies: (Int) -> Unit,
    onRunGapAnalysis: (String) -> Unit,
    onGoToSources: () -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var editingStudy by remember { mutableStateOf<PreviousStudyRecord?>(null) }
    var showComparisonTable by remember { mutableStateOf(true) }
    var gapQuery by remember { mutableStateOf(project.researchTopic) }
    var conclusionDraft by remember(comparisonTable.researcherConclusion) {
        mutableStateOf(comparisonTable.researcherConclusion)
    }

    val previousStudySources = remember(sourceRecords) {
        sourceRecords.filter { it.sourceRoleEnum() == SourceRole.PREVIOUS_STUDY }
    }
    val eligibility = remember(studies, minGapStudies) {
        PreviousStudiesEngine.checkGapAnalysisEligibility(studies, minGapStudies)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("previous_studies_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Header Banner
        item {
            ElevatedCard(
                modifier = Modifier
                    .widthIn(max = 920.dp)
                    .fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ListAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "الدراسات السابقة وتحليل الفجوة البحثية (الباب 13)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(
                        text = "المشروع: ${project.title} • إجمالي الدراسات: ${studies.size} • محللة بالنص الكامل: ${eligibility.fullTextAnalyzedCount} • بيانات وصفية فقط: ${comparisonTable.metadataOnlyCount} • مصادر بدور «دراسة سابقة»: ${previousStudySources.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "ضابط الأمانة العلمية: عند غياب النص الكامل (fullTextAvailable = false)، يبقى المنهج والنتائج فارغين (null) وتُوسم الدراسة بـ METADATA_ONLY دون استنتاج آلي.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                editingStudy = null
                                showForm = !showForm
                            },
                            modifier = Modifier.testTag("toggle_add_previous_study_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (showForm && editingStudy == null) "إغلاق النموذج" else "إضافة دراسة سابقة")
                        }
                        OutlinedButton(
                            onClick = { showComparisonTable = !showComparisonTable },
                            modifier = Modifier.testTag("toggle_previous_study_table_button")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (showComparisonTable) "إخفاء جدول المقارنة" else "جدول مقارنة الدراسات")
                        }
                        TextButton(
                            onClick = onGoToSources,
                            modifier = Modifier.testTag("previous_studies_go_to_sources_button")
                        ) {
                            Text("مكتبة المصادر (${previousStudySources.size})")
                        }
                    }
                }
            }
        }

        // 2. Add/Edit Form
        if (showForm) {
            item {
                PreviousStudyEditorCard(
                    initialRecord = editingStudy,
                    previousStudySources = previousStudySources,
                    allSources = sourceRecords,
                    indexedPassages = indexedPassages,
                    isBusy = isBusy,
                    onSave = { rec ->
                        onSaveStudy(rec)
                        showForm = false
                        editingStudy = null
                    },
                    onCancel = {
                        showForm = false
                        editingStudy = null
                    }
                )
            }
        }

        // 3. Studies List
        if (studies.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .widthIn(max = 920.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "لا توجد دراسات سابقة مسجلة بعد.",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "أضف دراسة سابقة يدوياً أو اربطها بمصدر مسجل بدور «دراسة سابقة» (PREVIOUS_STUDY) من مكتبة المصادر.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(studies, key = { it.resolvedStudyId().ifBlank { it.title } }) { study ->
                PreviousStudyItemCard(
                    study = study,
                    onEdit = {
                        editingStudy = study
                        showForm = true
                    },
                    onDelete = {
                        val sid = study.resolvedStudyId()
                        if (sid.isNotBlank()) onDeleteStudy(sid)
                    }
                )
            }
        }

        // 4. Comparative Table of Previous Studies (Researcher reading table, NOT AI synthesis)
        if (showComparisonTable && studies.isNotEmpty()) {
            item {
                PreviousStudiesComparisonPanel(
                    table = comparisonTable,
                    conclusionDraft = conclusionDraft,
                    onConclusionChange = {
                        conclusionDraft = it
                        onUpdateComparisonConclusion(it)
                    }
                )
            }
        }

        // 5. Gated Research Gap Analysis Panel (الباب 13 §3)
        item {
            ResearchGapAnalysisPanel(
                eligibility = eligibility,
                minGapStudies = minGapStudies,
                query = gapQuery,
                onQueryChange = { gapQuery = it },
                onSetMinStudies = onSetMinGapStudies,
                onRunGapAnalysis = { onRunGapAnalysis(gapQuery) },
                gapAnalysisState = gapAnalysisState
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviousStudyEditorCard(
    initialRecord: PreviousStudyRecord?,
    previousStudySources: List<SourceRecord>,
    allSources: List<SourceRecord>,
    indexedPassages: List<SourcePassage>,
    isBusy: Boolean,
    onSave: (PreviousStudyRecord) -> Unit,
    onCancel: () -> Unit
) {
    val candidateSources = if (previousStudySources.isNotEmpty()) previousStudySources else allSources
    var selectedSourceId by remember(initialRecord) { mutableStateOf(initialRecord?.sourceId.orEmpty()) }
    var title by remember(initialRecord) { mutableStateOf(initialRecord?.title.orEmpty()) }
    var author by remember(initialRecord) { mutableStateOf(initialRecord?.author.orEmpty()) }
    var institution by remember(initialRecord) { mutableStateOf(initialRecord?.institution.orEmpty()) }
    var year by remember(initialRecord) { mutableStateOf(initialRecord?.year.orEmpty()) }
    var researchTopic by remember(initialRecord) { mutableStateOf(initialRecord?.researchTopic.orEmpty()) }
    var researchQuestion by remember(initialRecord) { mutableStateOf(initialRecord?.researchQuestion.orEmpty()) }
    var fullTextAvailable by remember(initialRecord) { mutableStateOf(initialRecord?.fullTextAvailable ?: false) }
    var analysisStatus by remember(initialRecord) {
        mutableStateOf(
            if (initialRecord?.fullTextAvailable == true) initialRecord.statusEnum()
            else StudyAnalysisStatus.METADATA_ONLY
        )
    }
    var methodology by remember(initialRecord) { mutableStateOf(initialRecord?.methodology.orEmpty()) }
    var findingsText by remember(initialRecord) {
        mutableStateOf(
            initialRecord?.mainFindings?.joinToString("\n") { "${it.passageId} | ${it.findingText}" }.orEmpty()
        )
    }
    var sourcesUsedRaw by remember(initialRecord) {
        mutableStateOf(initialRecord?.sourcesUsed?.joinToString("؛ ").orEmpty())
    }
    var identifiedGapsRaw by remember(initialRecord) {
        mutableStateOf(initialRecord?.identifiedGaps?.joinToString("\n").orEmpty())
    }
    var alignment by remember(initialRecord) {
        mutableStateOf(initialRecord?.alignmentEnum() ?: FindingsAlignment.UNASSESSED)
    }
    var researcherNotes by remember(initialRecord) {
        mutableStateOf(initialRecord?.researcherNotes.orEmpty())
    }

    val passagesForSelectedSource = remember(indexedPassages, selectedSourceId) {
        if (selectedSourceId.isBlank()) emptyList()
        else indexedPassages.filter { it.sourceId == selectedSourceId }
    }

    Card(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
            .testTag("previous_study_editor_card"),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (initialRecord == null) "تسجيل دراسة سابقة جديدة" else "تعديل بيانات الدراسة السابقة",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (candidateSources.isNotEmpty()) {
                Text("ربط بمصدر من المكتبة:", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    candidateSources.take(8).forEach { src ->
                        val sid = src.resolvedSourceId()
                        FilterChip(
                            selected = selectedSourceId == sid,
                            onClick = {
                                selectedSourceId = sid
                                val prefill = PreviousStudiesEngine.fromSourceRecord(src)
                                if (title.isBlank()) title = prefill.title
                                if (author.isBlank()) author = prefill.author
                                if (institution.isBlank()) institution = prefill.institution
                                if (year.isBlank()) year = prefill.year
                                if (researchTopic.isBlank()) researchTopic = prefill.researchTopic
                                fullTextAvailable = prefill.fullTextAvailable
                                if (!fullTextAvailable) {
                                    analysisStatus = StudyAnalysisStatus.METADATA_ONLY
                                    methodology = ""
                                    findingsText = ""
                                }
                            },
                            label = { Text(src.title.take(28)) },
                            modifier = Modifier.testTag("pick_source_for_study_$sid")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("عنوان الدراسة السابقة *") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("previous_study_title_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("الباحث / المؤلف") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("السنة") },
                    modifier = Modifier.weight(0.6f)
                )
            }
            OutlinedTextField(
                value = institution,
                onValueChange = { institution = it },
                label = { Text("الجامعة / المؤسسة العلمية") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = researchTopic,
                onValueChange = { researchTopic = it },
                label = { Text("موضوع الدراسة") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = researchQuestion,
                onValueChange = { researchQuestion = it },
                label = { Text("الإشكالية / سؤال البحث") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            // FullTextAvailable strict switch
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (fullTextAvailable) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "هل يتوفر النص الكامل للدراسة؟",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (fullTextAvailable) {
                                    "النص الكامل متاح — يمكنك توثيق المنهج والنتائج مع ربط كل نتيجة بمعرف المقطع (passageId)."
                                } else {
                                    PreviousStudiesEngine.METADATA_ONLY_WARNING
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = fullTextAvailable,
                            onCheckedChange = { checked ->
                                fullTextAvailable = checked
                                if (!checked) {
                                    analysisStatus = StudyAnalysisStatus.METADATA_ONLY
                                    methodology = ""
                                    findingsText = ""
                                }
                            },
                            modifier = Modifier.testTag("previous_study_fulltext_switch")
                        )
                    }

                    if (fullTextAvailable) {
                        Text("حالة التحليل:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StudyAnalysisStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = analysisStatus == st,
                                    onClick = { analysisStatus = st },
                                    label = { Text("${st.labelAr} (${st.name})") },
                                    modifier = Modifier.testTag("study_status_chip_${st.name}")
                                )
                            }
                        }
                    }
                }
            }

            if (fullTextAvailable) {
                OutlinedTextField(
                    value = methodology,
                    onValueChange = { methodology = it },
                    label = { Text("المنهج كما صرّح به المؤلف (نصاً أو تلخيصاً موثقاً)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("previous_study_methodology_input")
                )
                OutlinedTextField(
                    value = findingsText,
                    onValueChange = { findingsText = it },
                    label = { Text("النتائج الرئيسية (سطر لكل نتيجة بصيغة: passageId | نص النتيجة)") },
                    placeholder = {
                        val sampleId = passagesForSelectedSource.firstOrNull()?.resolvedPassageId() ?: "psg_1"
                        Text("$sampleId | خلصت الدراسة إلى...")
                    },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("previous_study_findings_input")
                )
            }

            OutlinedTextField(
                value = sourcesUsedRaw,
                onValueChange = { sourcesUsedRaw = it },
                label = { Text("المصادر المعتمدة في الدراسة (مفصولة بفاصلة منقوطة ؛)") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = identifiedGapsRaw,
                onValueChange = { identifiedGapsRaw = it },
                label = { Text("الفجوات أو التوصيات التي أشارت إليها هذه الدراسة (سطر لكل نقطة)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Text("تقييم الباحث لتوافق النتائج:", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FindingsAlignment.entries.forEach { al ->
                    FilterChip(
                        selected = alignment == al,
                        onClick = { alignment = al },
                        label = { Text(al.labelAr) }
                    )
                }
            }

            OutlinedTextField(
                value = researcherNotes,
                onValueChange = { researcherNotes = it },
                label = { Text("ملاحظات الباحث النقدية") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onCancel) {
                    Text("إلغاء")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val parsedFindings = if (!fullTextAvailable) {
                            null
                        } else {
                            findingsText.lines()
                                .mapNotNull { line ->
                                    val clean = line.trim()
                                    if (clean.isEmpty()) return@mapNotNull null
                                    val parts = clean.split("|", limit = 2)
                                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                                        StudyFinding(
                                            passageId = parts[0].trim(),
                                            findingText = parts[1].trim()
                                        )
                                    } else {
                                        val fallbackPid = passagesForSelectedSource.firstOrNull()?.resolvedPassageId()
                                        if (fallbackPid != null) {
                                            StudyFinding(passageId = fallbackPid, findingText = clean)
                                        } else null
                                    }
                                }
                                .takeIf { it.isNotEmpty() }
                        }
                        val record = PreviousStudyRecord(
                            id = initialRecord?.id.orEmpty(),
                            studyId = initialRecord?.resolvedStudyId().orEmpty(),
                            sourceId = selectedSourceId,
                            author = author.trim(),
                            title = title.trim(),
                            institution = institution.trim(),
                            year = year.trim(),
                            researchTopic = researchTopic.trim(),
                            researchQuestion = researchQuestion.trim(),
                            methodology = if (fullTextAvailable) methodology.trim().ifBlank { null } else null,
                            mainFindings = parsedFindings,
                            sourcesUsed = sourcesUsedRaw.split("؛", ";", "\n")
                                .map { it.trim() }.filter { it.isNotEmpty() },
                            fullTextAvailable = fullTextAvailable,
                            analysisStatus = if (fullTextAvailable) analysisStatus.name else StudyAnalysisStatus.METADATA_ONLY.name,
                            findingsAlignment = alignment.name,
                            identifiedGaps = identifiedGapsRaw.lines().map { it.trim() }.filter { it.isNotEmpty() },
                            researcherNotes = researcherNotes.trim().ifBlank { null }
                        )
                        onSave(PreviousStudiesEngine.sanitizeStudyRecord(record))
                    },
                    enabled = !isBusy && title.isNotBlank(),
                    modifier = Modifier.testTag("save_previous_study_button")
                ) {
                    Text("حفظ الدراسة السابقة")
                }
            }
        }
    }
}

@Composable
private fun PreviousStudyItemCard(
    study: PreviousStudyRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val warning = PreviousStudiesEngine.metadataOnlyFlagMessage(study)
    val sid = study.resolvedStudyId().ifBlank { study.title }
    Card(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
            .testTag("previous_study_card_$sid"),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = study.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${study.author.ifBlank { "مؤلف غير محدد" }} • ${study.institution.ifBlank { "مؤسسة غير محددة" }} • ${study.year.ifBlank { "د.ت" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_study_$sid")) {
                        Icon(Icons.Default.Edit, contentDescription = "تعديل الدراسة")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_study_$sid")) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف الدراسة")
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = if (study.fullTextAvailable) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
            ) {
                Text(
                    text = "${study.statusEnum().labelAr} (${study.statusEnum().name})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (study.fullTextAvailable) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            if (warning != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("metadata_only_warning_$sid")
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (study.researchQuestion.isNotBlank()) {
                Text(
                    text = "الإشكالية: ${study.researchQuestion}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (study.fullTextAvailable && !study.methodology.isNullOrBlank()) {
                Text(
                    text = "المنهج: ${study.methodology}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (study.fullTextAvailable && !study.mainFindings.isNullOrEmpty()) {
                Text("النتائج الموثقة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                study.mainFindings.forEach { finding ->
                    Text(
                        text = "• [${finding.passageId}] ${finding.findingText}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (study.identifiedGaps.isNotEmpty()) {
                Text(
                    text = "فجوات مذكورة في الدراسة: ${study.identifiedGaps.joinToString(" | ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PreviousStudiesComparisonPanel(
    table: PreviousStudyComparisonTable,
    conclusionDraft: String,
    onConclusionChange: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
            .testTag("previous_studies_comparison_table"),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "الجدول المقارن للدراسات السابقة (تحليل الباحث — وليس تركيباً للذكاء الاصطناعي)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "المدى الزمني: ${table.yearRangeLabel} • عدد الدراسات: ${table.totalStudies} • النص الكامل: ${table.fullTextCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()

            table.rows.forEach { row ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${row.title} (${row.year})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "تشابه الإشكالية: ${row.questionSimilaritySummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "المنهج: ${row.methodologyDisplay}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "توافق النتائج: ${row.findingsAlignment.labelAr}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "الفجوات المشار إليها: ${if (row.identifiedGaps.isEmpty()) "غير محددة" else row.identifiedGaps.joinToString("؛ ")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            OutlinedTextField(
                value = conclusionDraft,
                onValueChange = onConclusionChange,
                label = { Text("خلاصة المقارنة بقلم الباحث (تُحرر يدوياً)") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("previous_study_table_conclusion_input")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResearchGapAnalysisPanel(
    eligibility: com.example.domain.model.GapAnalysisEligibility,
    minGapStudies: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    onSetMinStudies: (Int) -> Unit,
    onRunGapAnalysis: () -> Unit,
    gapAnalysisState: AiActionState<GapAnalysisResult>
) {
    Card(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
            .testTag("gap_analysis_panel"),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text(
                    text = "استكشاف الفجوة البحثية المحتملة (فرضيات مشروطة بالمكتبة)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Text("الحد الأدنى للدراسات المحللة بالنص الكامل (افتراضي N=3):", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 2, 3, 5).forEach { n ->
                    FilterChip(
                        selected = minGapStudies == n,
                        onClick = { onSetMinStudies(n) },
                        label = { Text("N = $n") },
                        modifier = Modifier.testTag("gap_threshold_chip_$n")
                    )
                }
            }

            if (!eligibility.eligible) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gap_analysis_blocked_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            text = eligibility.reasonAr.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text("استعلام البحث والكلمات المفتاحية لفحص الفجوة") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gap_analysis_query_input")
            )

            Button(
                onClick = onRunGapAnalysis,
                enabled = eligibility.eligible && query.isNotBlank() && gapAnalysisState !is AiActionState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_gap_analysis_button")
            ) {
                if (gapAnalysisState is AiActionState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("تحليل الفجوات المحتملة (مقتصر على FULLTEXT_ANALYZED فقط)")
            }

            when (gapAnalysisState) {
                is AiActionState.Idle -> Unit
                is AiActionState.Loading -> Text("جارٍ تحليل مقاطع الدراسات المحللة بالكامل...", style = MaterialTheme.typography.bodySmall)
                is AiActionState.Error -> Text(
                    text = gapAnalysisState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("gap_analysis_error_text")
                )
                is AiActionState.Success -> {
                    val res = gapAnalysisState.data
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gap_analysis_result_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "قواعد البيانات الخارجية المستخدمة: ${res.databasesUsed}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "القيود المنهجية: ${res.limitations}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "نطاق الفحص (${res.searchScope.size} دراسات): ${res.searchScope.joinToString("؛ ")}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "الكلمات المفتاحية: ${res.keywordsUsed.joinToString("، ")}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            res.possibleGaps.forEach { gap ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "[${gap.label}] ${gap.gapTitle}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = gap.gapDescription,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = gap.verificationAdvice,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
