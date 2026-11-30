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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.example.data.ai.LegalAnalysisResult
import com.example.domain.model.JudicialDecisionExtract
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalClaim
import com.example.domain.model.LegalProvisionExtract
import com.example.domain.model.LegalRetrievedHit
import com.example.domain.model.LegalSourceClass
import com.example.domain.model.LegalStatementKind
import com.example.domain.model.LegalTemporalStatus
import com.example.domain.model.ResearchProject
import com.example.domain.model.SearchBackend
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.TunisianLegalEngine
import com.example.ui.state.AiActionState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TunisianLawModule(
    project: ResearchProject,
    sources: List<SourceRecord>,
    indexedPassages: List<SourcePassage>,
    selectedClassFilter: LegalSourceClass?,
    selectedTemporalFilter: LegalTemporalStatus?,
    retrievedHits: List<LegalRetrievedHit>,
    acceptedPassageIds: Set<String>,
    rejectedPassageIds: Set<String>,
    legalAnalysisState: AiActionState<LegalAnalysisResult>,
    legalAnalysesHistory: List<LegalAnalysisSession>,
    isSearchingLegal: Boolean,
    isBusy: Boolean,
    onAssignLegalClass: (SourceRecord, LegalSourceClass?, Boolean) -> Unit,
    onUpdateTemporalStatus: (
        source: SourceRecord,
        status: LegalTemporalStatus,
        promulgationDate: String?,
        publicationDate: String?,
        entryIntoForceDate: String?,
        lastAmendedDate: String?,
        repealDate: String?,
        confirmed: Boolean
    ) -> Unit,
    onSelectClassFilter: (LegalSourceClass?) -> Unit,
    onSelectTemporalFilter: (LegalTemporalStatus?) -> Unit,
    onRunLegalSearch: (String, SearchBackend) -> Unit,
    onAcceptPassage: (String) -> Unit,
    onRejectPassage: (String) -> Unit,
    onClearPassageDecision: (String) -> Unit,
    onRunLegalAnalysis: (String) -> Unit
) {
    var questionText by remember { mutableStateOf("") }
    var selectedBackend by remember { mutableStateOf(SearchBackend.KEYWORD) }
    var showFilters by remember { mutableStateOf(false) }
    var showClassificationManager by remember { mutableStateOf(false) }
    var editingTemporalSourceId by remember { mutableStateOf<String?>(null) }

    val legalSources = remember(sources) {
        sources.filter { it.supportsLegalClassification() }
    }
    val classifiedCount = remember(legalSources) {
        legalSources.count { it.legalSourceClassEnum() != null }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tunisian_law_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header & Engine Isolation Notice
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "محرك البحث والتحليل في القانون التونسي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "المشروع: ${project.title} • المصادر القانونية المؤهلة: ${legalSources.size} • المصنّفة قانونياً: $classifiedCount • المقاطع المفهرسة: ${indexedPassages.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "أولوية الاستدلال: التشريع الرسمي ← الرائد الرسمي ← فقه القضاء (التعقيب فالاستئناف فالابتدائي) ← الفقه والدراسات ← المحاضرات ← تحليل الباحث. لا يُجزم بنفاذ أي نص دون تحقق زمني مؤكد.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showClassificationManager = !showClassificationManager },
                        modifier = Modifier.testTag("toggle_legal_classification_manager")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (showClassificationManager) "إخفاء إدارة التصنيف والتحقق الزمني"
                            else "تصنيف المصادر القانونية والتحقق الزمني (${legalSources.size})"
                        )
                    }
                }
            }
        }

        // 2. Source Legal Classification & Temporal Assignment Drawer
        if (showClassificationManager) {
            if (legalSources.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "لا توجد مصادر قانونية مؤهلة بعد. أضف مصدراً من فئة التشريع أو القرار القضائي أو الكتاب القانوني أو المقال من وحدة «المصادر».",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(legalSources, key = { "cls_${it.resolvedSourceId()}" }) { src ->
                    val sid = src.resolvedSourceId()
                    LegalSourceClassificationCard(
                        source = src,
                        isBusy = isBusy,
                        isEditingTemporal = editingTemporalSourceId == sid,
                        onToggleTemporalEditor = {
                            editingTemporalSourceId = if (editingTemporalSourceId == sid) null else sid
                        },
                        onAssignClass = { chosenClass, confirmed ->
                            onAssignLegalClass(src, chosenClass, confirmed)
                        },
                        onSaveTemporal = { status, prom, pub, force, amend, rep, conf ->
                            onUpdateTemporalStatus(src, status, prom, pub, force, amend, rep, conf)
                            editingTemporalSourceId = null
                        }
                    )
                }
            }
        }

        // 3. Legal Question Input & Filters
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        label = { Text("السؤال القانوني التونسي") },
                        placeholder = { Text("مثال: ما شروط صحة التوقيع الإلكتروني في مجلة الالتزامات والعقود؟") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tunisian_law_question_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SearchBackend.entries.forEach { backend ->
                            FilterChip(
                                selected = selectedBackend == backend,
                                onClick = { selectedBackend = backend },
                                label = { Text(backend.labelAr) },
                                modifier = Modifier.testTag("legal_backend_${backend.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onRunLegalSearch(questionText, selectedBackend) },
                            enabled = !isSearchingLegal,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tunisian_law_search_button")
                        ) {
                            if (isSearchingLegal) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("بحث قانوني مرتّب بالأولوية")
                        }
                        OutlinedButton(
                            onClick = { showFilters = !showFilters },
                            modifier = Modifier.testTag("legal_filter_toggle")
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("فلاتر")
                        }
                    }

                    if (showFilters) {
                        HorizontalDivider()
                        Text(
                            text = "تصفية حسب المرتبة / الصنف القانوني:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedClassFilter == null,
                                onClick = { onSelectClassFilter(null) },
                                label = { Text("جميع الأصناف المصنفة") }
                            )
                            LegalSourceClass.entries.forEach { lsc ->
                                FilterChip(
                                    selected = selectedClassFilter == lsc,
                                    onClick = {
                                        onSelectClassFilter(if (selectedClassFilter == lsc) null else lsc)
                                    },
                                    label = { Text("${lsc.priorityTier}. ${lsc.labelAr}") },
                                    modifier = Modifier.testTag("filter_legal_class_${lsc.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "تصفية حسب الحالة الزمنية:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedTemporalFilter == null,
                                onClick = { onSelectTemporalFilter(null) },
                                label = { Text("جميع الحالات") }
                            )
                            LegalTemporalStatus.entries.forEach { ts ->
                                FilterChip(
                                    selected = selectedTemporalFilter == ts,
                                    onClick = {
                                        onSelectTemporalFilter(if (selectedTemporalFilter == ts) null else ts)
                                    },
                                    label = { Text(ts.labelAr) },
                                    modifier = Modifier.testTag("filter_temporal_${ts.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Retrieved Legal Hits (Priority-Ordered + Badges + Provision/Judicial Extract + Accept/Reject)
        if (retrievedHits.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "النتائج القانونية المسترجعة (${retrievedHits.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "مرتبة وفق الهرمية القانونية. افحص المقاطع واقبل أو ارفض قبل التحليل.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onRunLegalAnalysis(questionText) },
                            enabled = legalAnalysisState !is AiActionState.Loading,
                            modifier = Modifier.testTag("tunisian_law_analyze_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحليل قانوني")
                        }
                    }
                }
            }

            items(retrievedHits, key = { it.hit.passage.resolvedPassageId() }) { legalHit ->
                val pid = legalHit.hit.passage.resolvedPassageId()
                LegalRetrievedHitCard(
                    legalHit = legalHit,
                    isAccepted = pid in acceptedPassageIds,
                    isRejected = pid in rejectedPassageIds,
                    onAccept = { onAcceptPassage(pid) },
                    onReject = { onRejectPassage(pid) },
                    onClear = { onClearPassageDecision(pid) }
                )
            }
        } else {
            item {
                OutlinedButton(
                    onClick = { onRunLegalAnalysis(questionText) },
                    enabled = questionText.isNotBlank() && legalAnalysisState !is AiActionState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tunisian_law_analyze_empty_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("طلب التحليل القانوني من المقاطع المتاحة")
                }
            }
        }

        // 5. Structured Legal Analysis Panel with 5 Labeled Sections
        when (legalAnalysisState) {
            is AiActionState.Idle -> Unit
            is AiActionState.Loading -> {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("جاري إجراء التحليل القانوني التونسي الموثّق...")
                        }
                    }
                }
            }
            is AiActionState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = legalAnalysisState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            is AiActionState.Success -> {
                item {
                    LegalAnalysisResultPanel(result = legalAnalysisState.data)
                }
            }
        }

        // 6. Legal Query History
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("legal_history_card")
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
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "سجل الاستشارات والتحليلات القانونية (${legalAnalysesHistory.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (legalAnalysesHistory.isEmpty()) {
                        Text(
                            text = "لا توجد جلسات تحليل قانوني محفوظة بعد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        legalAnalysesHistory.take(15).forEach { sess ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = sess.legalQuestion,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "المصادر المطبقة: ${sess.appliedSources.size} • النتائج: ${sess.claims.size} • ${if (sess.hasSufficientEvidence) "سند كافٍ" else "سند غير كافٍ"}",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LegalSourceClassificationCard(
    source: SourceRecord,
    isBusy: Boolean,
    isEditingTemporal: Boolean,
    onToggleTemporalEditor: () -> Unit,
    onAssignClass: (LegalSourceClass?, Boolean) -> Unit,
    onSaveTemporal: (
        LegalTemporalStatus,
        String?,
        String?,
        String?,
        String?,
        String?,
        Boolean
    ) -> Unit
) {
    val currentClass = source.legalSourceClassEnum()
    val currentTemporal = source.temporalStatusEnum()

    var selectedTemporal by remember(source.temporalStatus) { mutableStateOf(currentTemporal) }
    var promulgationInput by remember(source.promulgationDate) { mutableStateOf(source.promulgationDate.orEmpty()) }
    var publicationInput by remember(source.publicationDate) { mutableStateOf(source.publicationDate.orEmpty()) }
    var forceInput by remember(source.entryIntoForceDate) { mutableStateOf(source.entryIntoForceDate.orEmpty()) }
    var amendedInput by remember(source.lastAmendedDate) { mutableStateOf(source.lastAmendedDate.orEmpty()) }
    var repealInput by remember(source.repealDate) { mutableStateOf(source.repealDate.orEmpty()) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = source.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "الفئة: ${source.categoryEnum().labelAr} • التصنيف الحالي: ${currentClass?.labelAr ?: "غير مصنف بعد"} • الحالة الزمنية: ${currentTemporal.labelAr}${if (source.temporalStatusConfirmed) " (مؤكدة)" else " (غير مؤكدة)"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LegalSourceClass.entries.forEach { lsc ->
                    FilterChip(
                        selected = currentClass == lsc,
                        enabled = !isBusy,
                        onClick = { onAssignClass(lsc, true) },
                        label = { Text("${lsc.priorityTier}. ${lsc.labelAr}") }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onToggleTemporalEditor,
                    enabled = !isBusy
                ) {
                    Text(if (isEditingTemporal) "إغلاق البيانات الزمنية" else "ضبط الحالة الزمنية والتواريخ")
                }
                if (currentClass != null) {
                    TextButton(
                        onClick = { onAssignClass(null, false) },
                        enabled = !isBusy
                    ) {
                        Text("إزالة التصنيف")
                    }
                }
            }

            if (isEditingTemporal) {
                HorizontalDivider()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LegalTemporalStatus.entries.forEach { ts ->
                        FilterChip(
                            selected = selectedTemporal == ts,
                            onClick = { selectedTemporal = ts },
                            label = { Text(ts.labelAr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = promulgationInput,
                    onValueChange = { promulgationInput = it },
                    label = { Text("تاريخ الإصدار / الختم (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = publicationInput,
                    onValueChange = { publicationInput = it },
                    label = { Text("تاريخ النشر بالرائد الرسمي (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = forceInput,
                    onValueChange = { forceInput = it },
                    label = { Text("تاريخ الدخول حيز النفاذ (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amendedInput,
                    onValueChange = { amendedInput = it },
                    label = { Text("تاريخ آخر تعديل (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = repealInput,
                    onValueChange = { repealInput = it },
                    label = { Text("تاريخ الإلغاء (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSaveTemporal(
                            selectedTemporal,
                            promulgationInput,
                            publicationInput,
                            forceInput,
                            amendedInput,
                            repealInput,
                            true
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("حفظ وتأكيد الحالة الزمنية يدوياً")
                }
            }
        }
    }
}

@Composable
private fun LegalRetrievedHitCard(
    legalHit: LegalRetrievedHit,
    isAccepted: Boolean,
    isRejected: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onClear: () -> Unit
) {
    val passage = legalHit.hit.passage
    val pid = passage.resolvedPassageId()
    val border = when {
        isAccepted -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        isRejected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
        else -> null
    }

    Card(
        border = border,
        colors = CardDefaults.cardColors(
            containerColor = if (isRejected) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("legal_hit_card_$pid")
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "المرتبة ${legalHit.priorityTier}: ${legalHit.legalSourceClass.labelAr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = if (legalHit.temporalWarning != null) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = legalHit.temporalStatus.labelAr +
                            if (legalHit.temporalConfirmed) " • مؤكد" else " • غير مؤكد",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${legalHit.source.title} — ص ${passage.pageNumber}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            legalHit.temporalWarning?.let { warn ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(text = warn, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            legalHit.provisionExtract?.let { prov ->
                ProvisionExtractSummary(prov)
            }

            legalHit.judicialExtract?.let { jud ->
                JudicialExtractSummary(jud)
            }

            Text(
                text = passage.text,
                style = MaterialTheme.typography.bodyMedium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { if (isAccepted) onClear() else onAccept() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("accept_legal_hit_$pid")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isAccepted) "معتمد للاستدلال" else "استخدم")
                }
                OutlinedButton(
                    onClick = { if (isRejected) onClear() else onReject() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reject_legal_hit_$pid")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isRejected) "مرفوض" else "ارفض")
                }
            }
        }
    }
}

@Composable
private fun ProvisionExtractSummary(prov: LegalProvisionExtract) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "الفصل/المادة: ${prov.articleNumber ?: TunisianLegalEngine.NOT_FOUND_IN_SOURCE} | الباب/القسم: ${prov.chapterNumber ?: TunisianLegalEngine.NOT_FOUND_IN_SOURCE}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun JudicialExtractSummary(jud: JudicialDecisionExtract) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "المحكمة: ${jud.court ?: TunisianLegalEngine.NOT_FOUND_IN_SOURCE} • الدائرة: ${jud.chamber ?: TunisianLegalEngine.NOT_FOUND_IN_SOURCE}",
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                text = "رقم القضية/القرار: ${jud.caseNumber ?: TunisianLegalEngine.NOT_FOUND_IN_SOURCE} • التاريخ: ${jud.decisionDate ?: TunisianLegalEngine.NOT_FOUND_IN_SOURCE}",
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                text = "المنطوق: ${jud.outcome ?: TunisianLegalEngine.NOT_FOUND_IN_SOURCE}",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun LegalAnalysisResultPanel(result: LegalAnalysisResult) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("legal_analysis_panel")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "التحليل القانوني التونسي الموثّق",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Surface(
                color = if (result.hasSufficientEvidence) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = result.temporalDisclaimer.ifBlank {
                        "لا يُدرج هذا التحليل في متن البحث تلقائياً؛ قرار الاعتماد بيد الباحث."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Text(
                text = result.analysisNarrative,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("legal_analysis_narrative")
            )

            if (result.appliedSources.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "المصادر المطبقة مرتبة بالأولوية (${result.appliedSources.size}):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                result.appliedSources.forEach { src ->
                    val clsLabel = src.sourceClassEnum()?.labelAr ?: src.sourceClass
                    Text(
                        text = "• [${src.passageId}] $clsLabel — ${src.documentTitle} (ص ${src.pageNumber}) | ${src.temporalStatusEnum().labelAr}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            HorizontalDivider()

            val grouped = remember(result.claims) {
                result.claims.groupBy { it.statementKindEnum() }
            }

            LegalStatementSectionBlock(
                title = "1. النص القانوني / التشريعي (${LegalStatementKind.LEGAL_TEXT.name})",
                testTag = "section_legal_text",
                claims = grouped[LegalStatementKind.LEGAL_TEXT].orEmpty()
            )
            LegalStatementSectionBlock(
                title = "2. التأويل القضائي (${LegalStatementKind.JUDICIAL_INTERPRETATION.name})",
                testTag = "section_judicial_interpretation",
                claims = grouped[LegalStatementKind.JUDICIAL_INTERPRETATION].orEmpty()
            )
            LegalStatementSectionBlock(
                title = "3. الرأي الفقهي القانوني (${LegalStatementKind.DOCTRINAL_OPINION.name})",
                testTag = "section_doctrinal_opinion",
                claims = grouped[LegalStatementKind.DOCTRINAL_OPINION].orEmpty()
            )
            LegalStatementSectionBlock(
                title = "4. اجتهاد الباحث وتحليله (${LegalStatementKind.RESEARCHER_REASONING.name})",
                testTag = "section_researcher_reasoning",
                claims = grouped[LegalStatementKind.RESEARCHER_REASONING].orEmpty()
            )
            LegalStatementSectionBlock(
                title = "5. التحليل الاسترشادي بالذكاء الاصطناعي (${LegalStatementKind.AI_ANALYSIS.name})",
                testTag = "section_ai_analysis",
                claims = grouped[LegalStatementKind.AI_ANALYSIS].orEmpty()
            )

            if (result.uncertainties.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "مواضع عدم اليقين والتحفظ الزمني والتعارض:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                result.uncertainties.forEach { u ->
                    Text(
                        text = "• ${u.issue}: ${u.reason}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (result.missingEvidence.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "الأدلة الناقصة المقترح إضافتها:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                result.missingEvidence.forEach { m ->
                    Text(
                        text = "• ${m.issue} — ${m.suggestion}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalStatementSectionBlock(
    title: String,
    testTag: String,
    claims: List<LegalClaim>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        if (claims.isEmpty()) {
            Text(
                text = "لا توجد عناصر مصنفة تحت هذا القسم في الجلسة الحالية.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            claims.forEach { claim ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(text = claim.claimText, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "الثقة: ${claim.confidence} • التحقق: ${claim.verificationEnum().labelAr} • المساندة: ${claim.supportingPassageIds.joinToString(", ").ifBlank { "اجتهاد الباحث" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (claim.conflictingPassageIds.isNotEmpty()) {
                            Text(
                                text = "تعارض مرصود مع المقاطع: ${claim.conflictingPassageIds.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
