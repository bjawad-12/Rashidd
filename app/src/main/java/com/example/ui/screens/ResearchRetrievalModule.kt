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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ai.RagAnalysisResult
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.PassageSearchHit
import com.example.domain.model.ResearchDomain
import com.example.domain.model.ResearchProject
import com.example.domain.model.RetrievalFilter
import com.example.domain.model.RetrievalQuotation
import com.example.domain.model.RetrievalSession
import com.example.domain.model.SearchBackend
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourcePassage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceVerificationStatus
import com.example.ui.state.AiActionState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResearchRetrievalModule(
    project: ResearchProject,
    sources: List<SourceRecord>,
    indexedPassages: List<SourcePassage>,
    selectedBackend: SearchBackend,
    activeFilter: RetrievalFilter,
    searchHits: List<PassageSearchHit>,
    acceptedPassageIds: Set<String>,
    rejectedPassageIds: Set<String>,
    ragAnalysisState: AiActionState<RagAnalysisResult>,
    retrievalSessions: List<RetrievalSession>,
    isIndexingPassages: Boolean,
    isSearchingPassages: Boolean,
    onReindexAllPathA: () -> Unit,
    onSelectBackend: (SearchBackend) -> Unit,
    onUpdateFilter: (RetrievalFilter) -> Unit,
    onClearFilter: () -> Unit,
    onRunSearch: (String) -> Unit,
    onAcceptPassage: (String) -> Unit,
    onRejectPassage: (String) -> Unit,
    onClearPassageDecision: (String) -> Unit,
    onRunGroundedAnalysis: (String) -> Unit,
    onInsertPassageToManuscript: (PassageSearchHit) -> Unit = {},
    onInsertQuotationToManuscript: (RetrievalQuotation) -> Unit = {}
) {
    var queryText by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var highlightedPassageId by remember { mutableStateOf<String?>(null) }

    var languageInput by remember(activeFilter.language) { mutableStateOf(activeFilter.language.orEmpty()) }
    var authorInput by remember(activeFilter.author) { mutableStateOf(activeFilter.author.orEmpty()) }
    var yearFromInput by remember(activeFilter.publicationYearFrom) {
        mutableStateOf(activeFilter.publicationYearFrom?.toString().orEmpty())
    }
    var yearToInput by remember(activeFilter.publicationYearTo) {
        mutableStateOf(activeFilter.publicationYearTo?.toString().orEmpty())
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val pathASourcesCount = remember(sources) {
        sources.count { it.discoveryMethodEnum() == DiscoveryMethod.UPLOADED_FILE }
    }
    val passagesById = remember(indexedPassages, searchHits) {
        (indexedPassages + searchHits.map { it.passage }).associateBy { it.resolvedPassageId() }
    }

    val effectiveUsedIds = remember(searchHits, acceptedPassageIds, rejectedPassageIds) {
        val retrievedIds = searchHits.map { it.passage.resolvedPassageId() }.toSet()
        val explicit = acceptedPassageIds.intersect(retrievedIds) - rejectedPassageIds
        if (explicit.isNotEmpty()) explicit else retrievedIds - rejectedPassageIds
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("research_retrieval_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Indexing Summary & Controls
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("retrieval_index_summary")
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
                            imageVector = Icons.Default.ManageSearch,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "البحث العلمي الموثق في المصادر",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "المشروع: ${project.title} • المصادر المرفوعة (المسار أ): $pathASourcesCount • المقاطع المفهرسة: ${indexedPassages.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "تُفهرس المقاطع محلياً وضمن قاعدة المشروع مع حفظ النسخ السابقة في passages_history. البحث الدلالي بالتضمينات مهيأ معمارياً ويتطلب تفعيل إعدادات Firebase الحقيقية.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onReindexAllPathA,
                            enabled = !isIndexingPassages,
                            modifier = Modifier.testTag("reindex_all_sources_button")
                        ) {
                            if (isIndexingPassages) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("فهرسة المصادر المرفوعة")
                        }
                    }
                }
            }
        }

        // 2. Query & Backend Selector
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        label = { Text("السؤال البحثي أو عبارة البحث (عربي / فرنسي / إنجليزي)") },
                        placeholder = { Text("مثال: أركان العقد الذكي أو force obligatoire du contrat") },
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("retrieval_query_input")
                    )

                    Text(
                        text = "محرك الاسترجاع:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SearchBackend.entries.forEach { backend ->
                            FilterChip(
                                selected = selectedBackend == backend,
                                onClick = { onSelectBackend(backend) },
                                label = { Text(backend.labelAr) },
                                modifier = Modifier.testTag("search_backend_${backend.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onRunSearch(queryText) },
                            enabled = !isSearchingPassages,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_retrieval_search_button")
                        ) {
                            if (isSearchingPassages) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("بحث في المصادر")
                        }

                        OutlinedButton(
                            onClick = { showFilters = !showFilters },
                            modifier = Modifier.testTag("toggle_retrieval_filter_button")
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (activeFilter.isEmpty()) "تصفية" else "تصفية (مفعّل)")
                        }
                    }
                }
            }
        }

        // 3. Filter Panel
        if (showFilters) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("retrieval_filter_panel"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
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
                            Text("فلاتر الاسترجاع (تنطبق على المحركات الثلاثة)", style = MaterialTheme.typography.titleSmall)
                            TextButton(
                                onClick = {
                                    languageInput = ""
                                    authorInput = ""
                                    yearFromInput = ""
                                    yearToInput = ""
                                    onClearFilter()
                                },
                                modifier = Modifier.testTag("clear_retrieval_filter_button")
                            ) {
                                Text("مسح الكل")
                            }
                        }

                        Text("المجال العلمي (Domain):", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ResearchDomain.entries.forEach { domain ->
                                val selected = activeFilter.researchDomain == domain
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onUpdateFilter(
                                            activeFilter.copy(researchDomain = if (selected) null else domain)
                                        )
                                    },
                                    label = { Text(domain.labelAr) }
                                )
                            }
                        }

                        Text("حالة التحقق:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SourceVerificationStatus.entries.forEach { status ->
                                val selected = activeFilter.verificationStatus == status
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onUpdateFilter(
                                            activeFilter.copy(verificationStatus = if (selected) null else status)
                                        )
                                    },
                                    label = { Text(status.labelAr) }
                                )
                            }
                        }

                        Text("نوع المصدر:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SourceCategory.entries.forEach { cat ->
                                val selected = activeFilter.sourceCategory == cat
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onUpdateFilter(
                                            activeFilter.copy(sourceCategory = if (selected) null else cat)
                                        )
                                    },
                                    label = { Text(cat.labelAr) }
                                )
                            }
                        }

                        Text("دور المصدر:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SourceRole.entries.forEach { role ->
                                val selected = activeFilter.sourceRole == role
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onUpdateFilter(
                                            activeFilter.copy(sourceRole = if (selected) null else role)
                                        )
                                    },
                                    label = { Text(role.labelAr) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = languageInput,
                                onValueChange = {
                                    languageInput = it
                                    onUpdateFilter(activeFilter.copy(language = it.trim().ifEmpty { null }))
                                },
                                label = { Text("اللغة") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("retrieval_filter_language")
                            )
                            OutlinedTextField(
                                value = authorInput,
                                onValueChange = {
                                    authorInput = it
                                    onUpdateFilter(activeFilter.copy(author = it.trim().ifEmpty { null }))
                                },
                                label = { Text("المؤلف") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("retrieval_filter_author")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = yearFromInput,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(4)
                                    yearFromInput = digits
                                    onUpdateFilter(activeFilter.copy(publicationYearFrom = digits.toIntOrNull()))
                                },
                                label = { Text("من سنة") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("retrieval_filter_year_from")
                            )
                            OutlinedTextField(
                                value = yearToInput,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(4)
                                    yearToInput = digits
                                    onUpdateFilter(activeFilter.copy(publicationYearTo = digits.toIntOrNull()))
                                },
                                label = { Text("إلى سنة") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("retrieval_filter_year_to")
                            )
                        }
                    }
                }
            }
        }

        // 4. Retrieved Passages & Inspection Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "المقاطع المسترجعة (${searchHits.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = { onRunGroundedAnalysis(queryText) },
                    enabled = searchHits.isNotEmpty() && ragAnalysisState !is AiActionState.Loading,
                    modifier = Modifier.testTag("run_rag_analysis_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تحليل موثّق بالأدلة")
                }
            }
        }

        if (searchHits.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (indexedPassages.isEmpty()) {
                            "لا توجد مقاطع مفهرسة بعد. ارفع مصدراً من قسم المصادر (المسار أ) أو اضغط «فهرسة المصادر المرفوعة»."
                        } else {
                            "أدخل عبارة البحث واضغط «بحث في المصادر» لاستعراض المقاطع وفحصها قبل التحليل."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = searchHits,
                key = { it.passage.resolvedPassageId() }
            ) { hit ->
                val passage = hit.passage
                val pid = passage.resolvedPassageId()
                val isRejected = pid in rejectedPassageIds
                val isExplicitAccepted = pid in acceptedPassageIds
                val isUsedInAnalysis = pid in effectiveUsedIds
                val isHighlighted = highlightedPassageId == pid

                val border = when {
                    isHighlighted -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    isExplicitAccepted -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                    isRejected -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    else -> null
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("passage_result_$pid"),
                    border = border,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isRejected) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    )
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
                                    text = "${passage.documentTitle} — صفحة ${passage.pageNumber}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (!passage.sectionHeading.isNullOrBlank()) {
                                    Text(
                                        text = passage.sectionHeading,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = when {
                                    isRejected -> MaterialTheme.colorScheme.errorContainer
                                    isUsedInAnalysis -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.secondaryContainer
                                }
                            ) {
                                Text(
                                    text = when {
                                        isRejected -> "مرفوض"
                                        isExplicitAccepted -> "مستخدم في التحليل"
                                        isUsedInAnalysis -> "مرشّح للتحليل"
                                        else -> "مسترجع فقط"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "${passage.domainEnum().labelAr} • ${passage.verificationEnum().labelAr} • ${passage.author.ifBlank { "دون مؤلف محدد" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = passage.text,
                            style = MaterialTheme.typography.bodyMedium
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isExplicitAccepted) {
                                Button(
                                    onClick = { onClearPassageDecision(pid) },
                                    modifier = Modifier.testTag("accept_passage_$pid")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مُعتمد")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onAcceptPassage(pid) },
                                    modifier = Modifier.testTag("accept_passage_$pid")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("استخدم")
                                }
                            }

                            if (isRejected) {
                                Button(
                                    onClick = { onClearPassageDecision(pid) },
                                    modifier = Modifier.testTag("reject_passage_$pid")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مرفوض")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onRejectPassage(pid) },
                                    modifier = Modifier.testTag("reject_passage_$pid")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ارفض")
                                }
                            }

                            OutlinedButton(
                                onClick = { onInsertPassageToManuscript(hit) },
                                modifier = Modifier.testTag("insert_passage_to_manuscript_$pid")
                            ) {
                                Icon(Icons.Default.FormatQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إدراج في المتن")
                            }
                        }
                    }
                }
            }
        }

        // 5. Evidence-Grounded RAG Analysis Panel
        when (ragAnalysisState) {
            is AiActionState.Loading -> {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text("جارٍ تحليل المقاطع المعتمدة فقط وتوثيق الادعاءات...")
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
                            text = ragAnalysisState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            is AiActionState.Success -> {
                val result = ragAnalysisState.data
                item {
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rag_analysis_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "التحليل الموثّق بالأدلة (استشاري — لا يُدرج تلقائياً في المتن)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("التحليل الأكاديمي:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(result.analysisSummary, style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            if (result.claims.isNotEmpty()) {
                                Text("الادعاءات المربوطة بالمقاطع (${result.claims.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                result.claims.forEach { claim ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(claim.claimText, style = MaterialTheme.typography.bodyMedium)
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                claim.passageIds.forEach { pid ->
                                                    val p = passagesById[pid]
                                                    val label = if (p != null) {
                                                        "${p.documentTitle} (ص ${p.pageNumber})"
                                                    } else {
                                                        pid.take(14)
                                                    }
                                                    FilterChip(
                                                        selected = highlightedPassageId == pid,
                                                        onClick = {
                                                            highlightedPassageId = pid
                                                            val hitIdx = searchHits.indexOfFirst { it.passage.resolvedPassageId() == pid }
                                                            if (hitIdx >= 0) {
                                                                scope.launch { listState.animateScrollToItem(hitIdx + 3) }
                                                            }
                                                        },
                                                        label = { Text(label) },
                                                        modifier = Modifier.testTag("claim_citation_$pid")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()
                            Text(
                                text = "الاقتباسات الحرفية المعزولة (${result.quotations.size}):",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (result.quotations.isEmpty()) {
                                Text(
                                    text = "لا توجد اقتباسات حرفية مستخلصة لهذه الجلسة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                result.quotations.forEach { q ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "«${q.excerpt}»",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "المصدر: ${q.documentTitle} — ص ${q.pageNumber} [${q.passageId.take(12)}]",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            OutlinedButton(
                                                onClick = { onInsertQuotationToManuscript(q) },
                                                modifier = Modifier.testTag("insert_quote_to_manuscript_${q.passageId}")
                                            ) {
                                                Icon(Icons.Default.FormatQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("إدراج في المتن")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AiActionState.Idle -> Unit
        }

        // 6. History Panel (Previous Retrieval Sessions)
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("retrieval_history_panel")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "سجل جلسات الاسترجاع السابقة (${retrievalSessions.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (retrievalSessions.isEmpty()) {
                        Text(
                            text = "لم تُحفظ جلسات بحث وتحليل سابقة بعد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        retrievalSessions.take(10).forEach { session ->
                            HorizontalDivider()
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = session.researchQuestion,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "المحرك: ${session.backendEnum().labelAr} • مسترجع: ${session.retrievedPassageIds.size} • معتمد: ${session.acceptedPassageIds.size} • مرفوض: ${session.rejectedPassageIds.size} • ادعاءات: ${session.geminiClaims.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = session.geminiResponse.take(240),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
