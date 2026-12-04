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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExternalSearchTab
import com.example.domain.model.ExternalSourceCandidate
import com.example.domain.model.ResearchProject
import com.example.domain.model.SourceRecord
import com.example.domain.model.filterByEngine

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ExternalSourcesModule(
    project: ResearchProject,
    selectedTab: ExternalSearchTab,
    islamicQuery: String,
    legalQuery: String,
    islamicCandidates: List<ExternalSourceCandidate>,
    legalCandidates: List<ExternalSourceCandidate>,
    islamicExternalSources: List<SourceRecord>,
    legalExternalSources: List<SourceRecord>,
    importedUrls: Set<String>,
    searchingTab: ExternalSearchTab?,
    importingCandidateId: String?,
    searchError: String?,
    importError: String?,
    onSelectTab: (ExternalSearchTab) -> Unit,
    onQueryChange: (ExternalSearchTab, String) -> Unit,
    onSearch: (ExternalSearchTab) -> Unit,
    onImportCandidate: (ExternalSourceCandidate, ExternalSearchTab) -> Unit,
    onDismissError: () -> Unit,
    onOpenEngineModule: (ExternalSearchTab) -> Unit,
    onInsertCandidateToManuscript: (ExternalSourceCandidate, ExternalSearchTab) -> Unit = { _, _ -> },
    onInsertSavedSourceToManuscript: (SourceRecord) -> Unit = {}
) {
    val activeQuery = when (selectedTab) {
        ExternalSearchTab.ISLAMIC -> islamicQuery
        ExternalSearchTab.LEGAL -> legalQuery
    }
    val activeCandidates = when (selectedTab) {
        ExternalSearchTab.ISLAMIC -> islamicCandidates
        ExternalSearchTab.LEGAL -> legalCandidates
    }
    val isolatedSavedSources = remember(selectedTab, islamicExternalSources, legalExternalSources) {
        when (selectedTab) {
            ExternalSearchTab.ISLAMIC -> islamicExternalSources.filterByEngine(EngineAffiliation.ENGINE_ISLAMIC)
            ExternalSearchTab.LEGAL -> legalExternalSources.filterByEngine(EngineAffiliation.ENGINE_LEGAL)
        }
    }
    val isSearchingCurrentTab = searchingTab == selectedTab

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("external_sources_screen")
    ) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab.ordinal,
            modifier = Modifier.fillMaxWidth()
        ) {
            ExternalSearchTab.entries.forEach { tab ->
                val tag = if (tab == ExternalSearchTab.ISLAMIC) {
                    "external_tab_islamic"
                } else {
                    "external_tab_legal"
                }
                Tab(
                    selected = selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = { Text(tab.titleAr, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = {
                        Icon(
                            imageVector = if (tab == ExternalSearchTab.ISLAMIC) {
                                Icons.Default.MenuBook
                            } else {
                                Icons.Default.Gavel
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag(tag)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("external_sources_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Header & Domain-Restriction Notice
            item {
                ElevatedCard(
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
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
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = selectedTab.titleAr,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "المشروع: ${project.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = selectedTab.subtitleAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "نطاق البحث: ${selectedTab.siteOperatorClause}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("external_domain_restriction_badge")
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "العزل الإلزامي: ${selectedTab.engineAffiliation.labelAr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Research Query Input & Search Button (NO URL field)
            item {
                ElevatedCard(
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = activeQuery,
                            onValueChange = { onQueryChange(selectedTab, it) },
                            label = { Text("عبارة أو سؤال البحث (Research Query)") },
                            placeholder = { Text(selectedTab.queryPlaceholderAr) },
                            singleLine = false,
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("external_query_input")
                        )

                        Button(
                            onClick = { onSearch(selectedTab) },
                            enabled = !isSearchingCurrentTab,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("external_search_button")
                        ) {
                            if (isSearchingCurrentTab) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("جارٍ البحث في المصادر الخارجية...")
                            } else {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("بحث في المصادر الخارجية")
                            }
                        }
                    }
                }
            }

            // 3. Error Banner (Search or URL Extraction Failure)
            val activeError = importError ?: searchError
            if (!activeError.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        modifier = Modifier
                            .widthIn(max = 880.dp)
                            .fillMaxWidth()
                            .testTag("external_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = activeError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissError) {
                                Text("إغلاق", color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            // 4. Candidate Results List (Step A -> Researcher reviews before Step B Import)
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "النتائج المرشحة (${activeCandidates.size}) — مراجعة الباحث قبل الجلب",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (activeCandidates.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .widthIn(max = 880.dp)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = "أدخل استعلام البحث ثم اضغط «بحث في المصادر الخارجية» لعرض الصفحات المرشحة من ${selectedTab.allowedDomains.joinToString(" و ")}. لا يُضاف أي مصدر إلى المكتبة إلا بعد مراجعته والضغط على «جلب وإضافة للمكتبة».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(activeCandidates, key = { it.candidateId }) { candidate ->
                    val isImporting = importingCandidateId == candidate.candidateId
                    val isAlreadyImported = candidate.directUrl in importedUrls ||
                        isolatedSavedSources.any { it.sourceUrl == candidate.directUrl }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .widthIn(max = 880.dp)
                            .fillMaxWidth()
                            .testTag("external_candidate_card_${candidate.candidateId}")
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
                                    text = candidate.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = candidate.domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = candidate.directUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (candidate.snippet.isNotBlank()) {
                                Text(
                                    text = candidate.snippet,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            if (candidate.citation.isNotBlank()) {
                                Text(
                                    text = "الإحالة المقترحة: ${candidate.citation}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }

                            HorizontalDivider()

                            if (isAlreadyImported) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "تمت إضافته لمكتبة ${selectedTab.engineAffiliation.labelAr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onInsertCandidateToManuscript(candidate, selectedTab) },
                                    modifier = Modifier.testTag("insert_external_candidate_to_manuscript_${candidate.candidateId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FormatQuote,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("إدراج في المتن")
                                }

                                Button(
                                    onClick = { onImportCandidate(candidate, selectedTab) },
                                    enabled = !isImporting && importingCandidateId == null,
                                    modifier = Modifier.testTag("external_import_button_${candidate.candidateId}")
                                ) {
                                    if (isImporting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("جارٍ الجلب...")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CloudDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("جلب وإضافة للمكتبة")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Engine-Isolated Library Preview for Active Tab
            item {
                HorizontalDivider(
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .padding(top = 8.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "المصادر المستوردة في ${selectedTab.engineAffiliation.labelAr} (${isolatedSavedSources.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { onOpenEngineModule(selectedTab) },
                        modifier = Modifier.testTag("external_open_engine_library_button")
                    ) {
                        Text("فتح وحدة ${selectedTab.engineAffiliation.labelAr}")
                    }
                }
            }

            if (isolatedSavedSources.isEmpty()) {
                item {
                    Text(
                        text = "لا توجد مصادر خارجية محفوظة بعد في ${selectedTab.engineAffiliation.labelAr}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .widthIn(max = 880.dp)
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    )
                }
            } else {
                items(isolatedSavedSources, key = { "saved_${it.resolvedSourceId()}" }) { saved ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .widthIn(max = 880.dp)
                            .fillMaxWidth()
                            .testTag("external_saved_source_${saved.resolvedSourceId()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = saved.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${saved.engineAffiliationEnum().labelAr} • ${saved.extractionMethod ?: ExternalConnectorPolicyLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            saved.sourceUrl?.let { url ->
                                Text(
                                    text = url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onInsertSavedSourceToManuscript(saved) },
                                modifier = Modifier.testTag("insert_external_saved_to_manuscript_${saved.resolvedSourceId()}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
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

private const val ExternalConnectorPolicyLabel = "GEMINI_URL_CONTEXT"
