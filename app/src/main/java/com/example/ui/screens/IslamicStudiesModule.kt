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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import com.example.data.ai.IslamicAnalysisResult
import com.example.domain.model.HadithExtract
import com.example.domain.model.HeritageNumberingSystem
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.IslamicClaim
import com.example.domain.model.IslamicClaimType
import com.example.domain.model.IslamicDisagreement
import com.example.domain.model.IslamicMadhhab
import com.example.domain.model.IslamicPassageLabel
import com.example.domain.model.IslamicResearchEngine
import com.example.domain.model.IslamicRetrievedHit
import com.example.domain.model.IslamicWorkGenre
import com.example.domain.model.MadhhabPositionEntry
import com.example.domain.model.ResearchProject
import com.example.domain.model.SearchBackend
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.UsulQawaidExtract
import com.example.ui.state.AiActionState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IslamicStudiesModule(
    project: ResearchProject,
    sources: List<SourceRecord>,
    indexedPassages: List<SourcePassage>,
    selectedMadhhabs: Set<IslamicMadhhab>,
    selectedWorkGenre: IslamicWorkGenre?,
    visibleLabels: Set<IslamicPassageLabel>,
    retrievedHits: List<IslamicRetrievedHit>,
    acceptedPassageIds: Set<String>,
    rejectedPassageIds: Set<String>,
    islamicAnalysisState: AiActionState<IslamicAnalysisResult>,
    islamicAnalysesHistory: List<IslamicAnalysisSession>,
    isSearchingIslamic: Boolean,
    isBusy: Boolean,
    onAssignIslamicMetadata: (
        source: SourceRecord,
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
    ) -> Unit,
    onToggleMadhhabFilter: (IslamicMadhhab) -> Unit,
    onClearMadhhabFilters: () -> Unit,
    onSelectWorkGenreFilter: (IslamicWorkGenre?) -> Unit,
    onTogglePassageLabel: (IslamicPassageLabel) -> Unit,
    onRunIslamicSearch: (String, SearchBackend) -> Unit,
    onAcceptPassage: (String) -> Unit,
    onRejectPassage: (String) -> Unit,
    onClearPassageDecision: (String) -> Unit,
    onRunIslamicAnalysis: (String) -> Unit
) {
    var questionText by remember { mutableStateOf("") }
    var selectedBackend by remember { mutableStateOf(SearchBackend.KEYWORD) }
    var showFilters by remember { mutableStateOf(false) }
    var showMetadataEditor by remember { mutableStateOf(false) }
    var editingSourceId by remember { mutableStateOf<String?>(null) }

    val islamicSources = remember(sources) {
        sources.filter { it.supportsIslamicClassification() }
    }
    val confirmedMadhhabCount = remember(islamicSources) {
        islamicSources.count { it.madhhabConfirmed && it.madhhabEnum() != null }
    }
    val islamicPassagesCount = remember(indexedPassages, islamicSources) {
        val ids = islamicSources.map { it.resolvedSourceId() }.toSet()
        indexedPassages.count { it.sourceId in ids }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("islamic_studies_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header Banner
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "محرك العلوم الإسلامية والفقه المقارن",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(
                        text = "وحدة مستقلة تماماً عن المحرك القانوني؛ تفصل بين المذاهب، وتميّز المتن عن الشرح والحاشية والتخريج والتحقيق، وتضبط الإحالة التراثية والحديثية دون ترجيح آلي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "المشروع: ${project.title} | المصادر الشرعية والتراثية: ${islamicSources.size} (مؤكّد مذهبياً: $confirmedMadhhabCount) | المقاطع المفهرسة: $islamicPassagesCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // 2. Heritage & Madhhab Classification Drawer
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.LibraryBooks, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "توثيق المذهب والطبعة التراثية (${islamicSources.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = { showMetadataEditor = !showMetadataEditor },
                            modifier = Modifier.testTag("islamic_metadata_toggle")
                        ) {
                            Text(if (showMetadataEditor) "إخفاء" else "إدارة")
                        }
                    }

                    if (showMetadataEditor) {
                        if (islamicSources.isEmpty()) {
                            Text(
                                text = "لا توجد مصادر شرعية أو تراثية مضافة بعد (فقه وأصول / تراث إسلامي / حديث وتفسير).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            islamicSources.forEach { src ->
                                val sid = src.resolvedSourceId()
                                val assessment = IslamicResearchEngine.assessHeritageCitation(src)
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = src.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${src.author} — ${src.madhhabEnum()?.labelAr ?: "المذهب غير محدد"} (${if (src.madhhabConfirmed) "مؤكد" else "يحتاج تأكيد الباحث"})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = IslamicResearchEngine.formatEditionSummary(src),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (assessment.requiresPageVerification) {
                                                    Text(
                                                        text = IslamicResearchEngine.PAGE_VERIFICATION_FLAG,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                            TextButton(
                                                onClick = {
                                                    editingSourceId = if (editingSourceId == sid) null else sid
                                                },
                                                modifier = Modifier.testTag("edit_islamic_meta_$sid")
                                            ) {
                                                Text(if (editingSourceId == sid) "إغلاق" else "تعديل")
                                            }
                                        }

                                        if (editingSourceId == sid) {
                                            IslamicSourceMetadataEditor(
                                                source = src,
                                                isBusy = isBusy,
                                                onSave = { madhhab, confirmed, school, genre, edName, edYear, editor, pub, vols, numSys ->
                                                    onAssignIslamicMetadata(
                                                        src, madhhab, confirmed, school, genre,
                                                        edName, edYear, editor, pub, vols, numSys
                                                    )
                                                    editingSourceId = null
                                                }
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

        // 3. Question, Search, Madhhab / Genre / Passage-Layer Filters
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        label = { Text("اكتب المسألة الفقهية أو الحديثية أو الأصولية للبحث والتحرير") },
                        placeholder = { Text("مثال: حكم بيع الغرر في المذهب المالكي والشافعي") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("islamic_question_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SearchBackend.entries.forEach { backend ->
                            FilterChip(
                                selected = selectedBackend == backend,
                                onClick = { selectedBackend = backend },
                                label = { Text(backend.labelAr) },
                                modifier = Modifier.testTag("islamic_backend_${backend.name}")
                            )
                        }
                        FilterChip(
                            selected = showFilters,
                            onClick = { showFilters = !showFilters },
                            leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = {
                                val count = selectedMadhhabs.size +
                                    (if (selectedWorkGenre != null) 1 else 0) +
                                    (IslamicPassageLabel.entries.size - visibleLabels.size)
                                Text(if (count > 0) "تصفية المذاهب والطبقات ($count)" else "تصفية المذاهب والطبقات")
                            },
                            modifier = Modifier.testTag("islamic_filters_toggle")
                        )
                    }

                    if (showFilters) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("تصفية حسب المذهب (متعدد):", style = MaterialTheme.typography.labelMedium)
                            if (selectedMadhhabs.isNotEmpty()) {
                                TextButton(onClick = onClearMadhhabFilters) {
                                    Text("مسح المذاهب")
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IslamicMadhhab.entries.forEach { m ->
                                FilterChip(
                                    selected = m in selectedMadhhabs,
                                    onClick = { onToggleMadhhabFilter(m) },
                                    label = { Text(m.labelAr) },
                                    modifier = Modifier.testTag("islamic_filter_madhhab_${m.name}")
                                )
                            }
                        }

                        Text("تصفية حسب نوع المصنّف:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedWorkGenre == null,
                                onClick = { onSelectWorkGenreFilter(null) },
                                label = { Text("جميع المصنفات") }
                            )
                            IslamicWorkGenre.entries.forEach { g ->
                                FilterChip(
                                    selected = selectedWorkGenre == g,
                                    onClick = {
                                        onSelectWorkGenreFilter(if (selectedWorkGenre == g) null else g)
                                    },
                                    label = { Text(g.labelAr) },
                                    modifier = Modifier.testTag("islamic_filter_genre_${g.name}")
                                )
                            }
                        }

                        Text("طبقات النص الظاهرة (إظهار/إخفاء المتن والشرح والتحقيق):", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IslamicPassageLabel.entries.forEach { lbl ->
                                FilterChip(
                                    selected = lbl in visibleLabels,
                                    onClick = { onTogglePassageLabel(lbl) },
                                    label = { Text("${lbl.labelAr} (${lbl.name})") },
                                    modifier = Modifier.testTag("islamic_filter_label_${lbl.name}")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onRunIslamicSearch(questionText, selectedBackend) },
                            enabled = !isSearchingIslamic && questionText.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("islamic_search_btn")
                        ) {
                            if (isSearchingIslamic) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("بحث في المصادر الإسلامية")
                        }

                        OutlinedButton(
                            onClick = { onRunIslamicAnalysis(questionText) },
                            enabled = questionText.isNotBlank() && islamicAnalysisState !is AiActionState.Loading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("islamic_analyze_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحرير المسألة بـ Gemini")
                        }
                    }
                }
            }
        }

        // 4. Retrieved Passages (Strictly Islamic Sources)
        if (retrievedHits.isNotEmpty()) {
            item {
                Text(
                    text = "المقاطع الشرعية المسترجعة (${retrievedHits.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(
                items = retrievedHits,
                key = { it.hit.passage.resolvedPassageId() }
            ) { ih ->
                val pid = ih.hit.passage.resolvedPassageId()
                IslamicRetrievedHitCard(
                    item = ih,
                    isAccepted = pid in acceptedPassageIds,
                    isRejected = pid in rejectedPassageIds,
                    onAccept = { onAcceptPassage(pid) },
                    onReject = { onRejectPassage(pid) },
                    onClear = { onClearPassageDecision(pid) }
                )
            }
        }

        // 5. Gemini Islamic Analysis Results
        when (islamicAnalysisState) {
            is AiActionState.Loading -> {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Text("جارٍ تحليل المسألة وفصل الأقوال والمذاهب عبر Gemini...")
                        }
                    }
                }
            }
            is AiActionState.Error -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = islamicAnalysisState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            is AiActionState.Success -> {
                val res = islamicAnalysisState.data
                item {
                    IslamicAnalysisResultView(result = res)
                }
            }
            AiActionState.Idle -> Unit
        }

        // 6. Query History
        if (islamicAnalysesHistory.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("islamic_history_section")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "سجل المسائل والبحوث الإسلامية المحفوظة (${islamicAnalysesHistory.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        islamicAnalysesHistory.take(8).forEach { sess ->
                            Surface(
                                tonalElevation = 1.dp,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = sess.researchQuestion,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "المصادر: ${sess.appliedSources.size} | أقوال المذاهب: ${sess.madhhabPositions.size} | الخلافات: ${sess.disagreements.size}",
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
private fun IslamicSourceMetadataEditor(
    source: SourceRecord,
    isBusy: Boolean,
    onSave: (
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
    ) -> Unit
) {
    var selectedMadhhab by remember(source.resolvedSourceId()) { mutableStateOf(source.madhhabEnum()) }
    var madhhabConfirmed by remember(source.resolvedSourceId()) { mutableStateOf(source.madhhabConfirmed) }
    var selectedAuthorSchool by remember(source.resolvedSourceId()) { mutableStateOf(source.authorSchoolEnum()) }
    var selectedGenre by remember(source.resolvedSourceId()) { mutableStateOf(source.workGenreEnum()) }
    var editionName by remember(source.resolvedSourceId()) { mutableStateOf(source.editionName.orEmpty()) }
    var editionYear by remember(source.resolvedSourceId()) { mutableStateOf(source.editionYear.orEmpty()) }
    var editorName by remember(source.resolvedSourceId()) { mutableStateOf(source.editorName.orEmpty()) }
    var publisherName by remember(source.resolvedSourceId()) { mutableStateOf(source.publisherName.orEmpty()) }
    var volumeCount by remember(source.resolvedSourceId()) { mutableStateOf(source.volumeCount.orEmpty()) }
    var numberingSystem by remember(source.resolvedSourceId()) { mutableStateOf(source.numberingSystemEnum()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("المذهب الفقهي:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IslamicMadhhab.entries.forEach { m ->
                FilterChip(
                    selected = selectedMadhhab == m,
                    onClick = { selectedMadhhab = m },
                    label = { Text(m.labelAr) }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = madhhabConfirmed,
                onCheckedChange = { madhhabConfirmed = it }
            )
            Text(
                text = "تأكيد الباحث الصريح للمذهب (لا يُستنتج آلياً من اسم المؤلف)",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Text("مذهب المؤلف الأصلي (authorSchool - عند اختلاف الشارح أو المصنف):", style = MaterialTheme.typography.labelSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IslamicMadhhab.entries.forEach { m ->
                FilterChip(
                    selected = selectedAuthorSchool == m,
                    onClick = { selectedAuthorSchool = if (selectedAuthorSchool == m) null else m },
                    label = { Text(m.labelAr) }
                )
            }
        }

        Text("نوع المصنّف:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IslamicWorkGenre.entries.forEach { g ->
                FilterChip(
                    selected = selectedGenre == g,
                    onClick = { selectedGenre = g },
                    label = { Text(g.labelAr) }
                )
            }
        }

        OutlinedTextField(
            value = editorName,
            onValueChange = { editorName = it },
            label = { Text("اسم المحقق (editorName)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = editionName,
                onValueChange = { editionName = it },
                label = { Text("الطبعة") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = editionYear,
                onValueChange = { editionYear = it },
                label = { Text("سنة الطبعة") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = publisherName,
                onValueChange = { publisherName = it },
                label = { Text("دار النشر") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = volumeCount,
                onValueChange = { volumeCount = it },
                label = { Text("عدد الأجزاء") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Text("نظام الترقيم التراثي:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeritageNumberingSystem.entries.forEach { ns ->
                FilterChip(
                    selected = numberingSystem == ns,
                    onClick = { numberingSystem = ns },
                    label = { Text(ns.labelAr) }
                )
            }
        }

        Button(
            onClick = {
                onSave(
                    selectedMadhhab,
                    madhhabConfirmed,
                    selectedAuthorSchool,
                    selectedGenre,
                    editionName,
                    editionYear,
                    editorName,
                    publisherName,
                    volumeCount,
                    numberingSystem
                )
            },
            enabled = !isBusy
        ) {
            Text("حفظ توثيق المصدر التراثي")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslamicRetrievedHitCard(
    item: IslamicRetrievedHit,
    isAccepted: Boolean,
    isRejected: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onClear: () -> Unit
) {
    val pid = item.hit.passage.resolvedPassageId()
    val border = when {
        isAccepted -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        isRejected -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
        else -> null
    }
    Card(
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("islamic_hit_card_$pid")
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
                Text(
                    text = item.source.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = item.pageDisplayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.heritageAssessment.requiresPageVerification) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.testTag("islamic_hit_madhhab_$pid")
                ) {
                    Text(
                        text = item.madhhab.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.testTag("islamic_hit_label_$pid")
                ) {
                    Text(
                        text = "${item.passageLabel.labelAr} (${item.passageLabel.name})",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = item.workGenre.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (!item.source.madhhabConfirmed) {
                Text(
                    text = "تنبيه: المذهب غير مؤكد من الباحث بعد (لا يُجزم بالانتماء المذهبي من اسم المؤلف وحده).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Text(
                text = "الطبعة والتوثيق: ${IslamicResearchEngine.formatEditionSummary(item.source)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = item.hit.passage.text,
                style = MaterialTheme.typography.bodyMedium
            )

            item.hadithExtract?.let { h ->
                HadithExtractBox(extract = h)
            }

            item.usulExtract?.let { u ->
                UsulExtractBox(extract = u)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isAccepted) {
                    OutlinedButton(
                        onClick = onAccept,
                        modifier = Modifier.testTag("islamic_accept_$pid")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("اعتماد")
                    }
                }
                if (!isRejected) {
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.testTag("islamic_reject_$pid")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("استبعاد")
                    }
                }
                if (isAccepted || isRejected) {
                    TextButton(onClick = onClear) {
                        Text("إلغاء الاختيار")
                    }
                }
            }
        }
    }
}

@Composable
private fun HadithExtractBox(extract: HadithExtract) {
    Surface(
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "بنية النص الحديثي (إسناد + متن + الروايات):",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
            extract.isnadText?.let {
                Text(text = "الإسناد (محفوظ نصياً): $it", style = MaterialTheme.typography.bodySmall)
            }
            Text(text = "المتن: ${extract.matnText}", style = MaterialTheme.typography.bodySmall)
            if (extract.narrations.size > 1) {
                Text(
                    text = "عدد الروايات المفصولة: ${extract.narrations.size} (محفوظة دون دمج)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            val gradeLine = if (extract.grading != null && extract.gradedByMuhaddith != null) {
                "الحكم الحديثي: ${extract.grading} — نُسب إلى: ${extract.gradedByMuhaddith}"
            } else {
                "الحكم الحديثي: غير مصرح بحكم محدّث مسمّى في النص (لم يتم توليد حكم آلي)."
            }
            Text(text = gradeLine, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun UsulExtractBox(extract: UsulQawaidExtract) {
    Surface(
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "تحليل الأصول والقواعد الفقهية:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
            extract.principleText?.let {
                Text(text = "القاعدة: $it", style = MaterialTheme.typography.bodySmall)
            }
            extract.citedDalil?.let {
                Text(text = "الدليل المستشهد به: $it", style = MaterialTheme.typography.bodySmall)
            }
            if (extract.exceptions.isNotEmpty()) {
                Text(
                    text = "الاستثناءات: ${extract.exceptions.joinToString(" ؛ ")}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = extract.scopeWarning,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslamicAnalysisResultView(result: IslamicAnalysisResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("islamic_analysis_result"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Heritage / Verification Disclaimer
        if (result.heritageDisclaimer.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("islamic_heritage_disclaimer")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(text = result.heritageDisclaimer, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Madhhab Positions Table
        if (result.madhhabPositions.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("islamic_madhhab_positions")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "جدول أقوال المذاهب والعلماء (${result.madhhabPositions.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    result.madhhabPositions.forEach { pos ->
                        MadhhabPositionRow(pos)
                    }
                }
            }
        }

        // Preserved Disagreements
        if (result.disagreements.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("islamic_disagreements")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "مواضع الخلاف الفقهي المحفوظة (${result.disagreements.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    result.disagreements.forEach { d ->
                        DisagreementRow(d)
                    }
                }
            }
        }

        // Labeled Claims (Strict Separation of QUOTE / POSITION / MADHHAB / DISAGREEMENT / RESEARCHER_NOTE / AI_SYNTHESIS)
        if (result.claims.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("islamic_claims_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "التقريرات العلمية الموسومة (${result.claims.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    result.claims.forEachIndexed { idx, claim ->
                        IslamicClaimCard(index = idx, claim = claim)
                    }
                }
            }
        }

        // Uncertainties & Missing Evidence
        if (result.uncertainties.isNotEmpty() || result.missingEvidence.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("islamic_uncertainties")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (result.uncertainties.isNotEmpty()) {
                        Text(
                            text = "نقاط التحفظ وعدم اليقين (${result.uncertainties.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        result.uncertainties.forEach { u ->
                            Text(
                                text = "• ${u.issue}: ${u.reason}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (result.missingEvidence.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "أدلة أو مذاهب مفقودة (${result.missingEvidence.size})",
                            style = MaterialTheme.typography.titleSmall,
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

        // AI Narrative (Explicitly marked AI_SYNTHESIS, never auto-inserted)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("islamic_narrative_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = IslamicClaimType.AI_SYNTHESIS.labelAr,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = result.analysisNarrative,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "ملاحظة: هذا التحرير استرشادي موثّق بالمقاطع المسترجعة ولا يُدرج في متن البحث إلا بقرار صريح من الباحث.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MadhhabPositionRow(pos: MadhhabPositionEntry) {
    val madhhabLabel = IslamicMadhhab.fromRaw(pos.madhhab)?.labelAr ?: pos.madhhab
    val roleLabel = if (pos.isScholarPersonalPosition) "قول / اختيار عالم أو شارح" else "المعتمد في المذهب"
    Surface(
        tonalElevation = 1.dp,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$madhhabLabel — ${pos.scholarOrSource}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(text = pos.positionText, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DisagreementRow(disagreement: IslamicDisagreement) {
    val scopeAr = if (disagreement.scope == "SAME_MADHHAB") "خلاف داخل المذهب" else "خلاف بين المذاهب"
    Surface(
        tonalElevation = 1.dp,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${disagreement.issue} ($scopeAr)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            disagreement.positions.forEach { p ->
                Text(text = "• $p", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslamicClaimCard(index: Int, claim: IslamicClaim) {
    val typeEnum = claim.claimTypeEnum()
    val madhhabEnum = IslamicMadhhab.fromRaw(claim.madhhabAttribution)
    Surface(
        tonalElevation = 1.dp,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("islamic_claim_$index")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.testTag("islamic_claim_type_$index")
                ) {
                    Text(
                        text = typeEnum.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (madhhabEnum != null && madhhabEnum != IslamicMadhhab.UNSPECIFIED) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = madhhabEnum.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(text = claim.claimText, style = MaterialTheme.typography.bodySmall)
            if (claim.attributionNote.isNotBlank()) {
                Text(
                    text = claim.attributionNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (claim.supportingPassageIds.isNotEmpty()) {
                Text(
                    text = "المقاطع الداعمة: ${claim.supportingPassageIds.joinToString("، ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (claim.conflictingPassageIds.isNotEmpty()) {
                Text(
                    text = "مقاطع مخالفة محفوظة: ${claim.conflictingPassageIds.joinToString("، ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
