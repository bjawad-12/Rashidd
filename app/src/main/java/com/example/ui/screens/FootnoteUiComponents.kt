package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BibliographyResult
import com.example.domain.model.CitationFormatter
import com.example.domain.model.CitationInspectionIssue
import com.example.domain.model.CitationIssueType
import com.example.domain.model.CitationStyle
import com.example.domain.model.DocumentSection
import com.example.domain.model.FootnoteAnchorEngine
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.ManuscriptRenderSegment
import com.example.domain.model.SourceRecord
import com.example.domain.model.UniversityGuideRule

enum class FootnoteInputMode(val labelAr: String) {
    LINKED_SOURCE("مصدر من المكتبة"),
    FREE_TEXT("هامش نصي حر"),
    MANUAL_UNVERIFIED("مصدر يدوي (غير موثق)")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FootnoteEditorDialog(
    initialFootnote: FootnoteRecord?,
    librarySources: List<SourceRecord>,
    selectedStyle: CitationStyle,
    onDismiss: () -> Unit,
    onSave: (
        footnoteText: String,
        sourceId: String?,
        citedPage: Long?,
        manualSourceEntry: String?,
        isManualUnverified: Boolean
    ) -> Unit
) {
    val initialMode = when {
        initialFootnote == null -> if (librarySources.isNotEmpty()) FootnoteInputMode.LINKED_SOURCE else FootnoteInputMode.FREE_TEXT
        !initialFootnote.sourceId.isNullOrBlank() -> FootnoteInputMode.LINKED_SOURCE
        initialFootnote.isManualUnverified -> FootnoteInputMode.MANUAL_UNVERIFIED
        else -> FootnoteInputMode.FREE_TEXT
    }

    var mode by remember(initialFootnote) { mutableStateOf(initialMode) }
    var selectedSourceId by remember(initialFootnote) { mutableStateOf(initialFootnote?.sourceId) }
    var citedPageText by remember(initialFootnote) {
        mutableStateOf(initialFootnote?.citedPage?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var footnoteText by remember(initialFootnote) { mutableStateOf(initialFootnote?.footnoteText.orEmpty()) }
    var manualSourceEntry by remember(initialFootnote) { mutableStateOf(initialFootnote?.manualSourceEntry.orEmpty()) }
    var sourceSearch by remember { mutableStateOf("") }

    val filteredSources = remember(librarySources, sourceSearch) {
        val q = sourceSearch.trim()
        if (q.isEmpty()) librarySources
        else librarySources.filter {
            it.title.contains(q, ignoreCase = true) || it.author.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialFootnote == null) "إدراج هامش جديد عند موضع المؤشر" else "تحرير سجل الهامش (${initialFootnote.displayNumber()})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FootnoteInputMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.labelAr) },
                            modifier = Modifier.testTag("footnote_mode_${m.name.lowercase()}")
                        )
                    }
                }

                when (mode) {
                    FootnoteInputMode.LINKED_SOURCE -> {
                        if (librarySources.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لا توجد مصادر مسجلة في المكتبة بعد؛ يمكنك استخدام هامش حر أو مصدر يدوي غير موثق.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = sourceSearch,
                                onValueChange = { sourceSearch = it },
                                label = { Text("بحث في مكتبة المصادر") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                filteredSources.take(6).forEach { src ->
                                    val sid = src.resolvedSourceId()
                                    val isSelected = selectedSourceId == sid
                                    Surface(
                                        onClick = { selectedSourceId = sid },
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = MaterialTheme.shapes.small,
                                        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("pick_source_$sid")
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = src.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (src.author.isNotBlank()) {
                                                Text(
                                                    text = "${src.author} ${src.publicationYear?.let { "($it)" }.orEmpty()}".trim(),
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = citedPageText,
                                onValueChange = { input -> citedPageText = input.filter { it.isDigit() } },
                                label = { Text("رقم الصفحة المستشهد بها") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("footnote_cited_page_input")
                            )
                        }
                    }

                    FootnoteInputMode.MANUAL_UNVERIFIED -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "سيُوسم هذا الهامش كـ«مصدر يدوي غير موثق» في الفحص العلمي حتى يتم ربطه بسجل موثق.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        OutlinedTextField(
                            value = manualSourceEntry,
                            onValueChange = { manualSourceEntry = it },
                            label = { Text("بيانات المصدر اليدوي *") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("footnote_manual_source_input")
                        )
                        OutlinedTextField(
                            value = citedPageText,
                            onValueChange = { input -> citedPageText = input.filter { it.isDigit() } },
                            label = { Text("رقم الصفحة (اختياري)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("footnote_cited_page_input")
                        )
                    }

                    FootnoteInputMode.FREE_TEXT -> Unit
                }

                OutlinedTextField(
                    value = footnoteText,
                    onValueChange = { footnoteText = it },
                    label = {
                        Text(
                            if (mode == FootnoteInputMode.FREE_TEXT) "نص الهامش الحر *"
                            else "تعليق أو نص إضافي في الهامش (اختياري)"
                        )
                    },
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.ContentOrRtl),
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("footnote_text_input")
                )

                Text(
                    text = "نمط التنسيق النشط: ${selectedStyle.labelAr}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pageNum = citedPageText.toLongOrNull()?.takeIf { it > 0L }
                    when (mode) {
                        FootnoteInputMode.LINKED_SOURCE -> onSave(
                            footnoteText,
                            selectedSourceId,
                            pageNum,
                            null,
                            false
                        )
                        FootnoteInputMode.MANUAL_UNVERIFIED -> onSave(
                            footnoteText,
                            null,
                            pageNum,
                            manualSourceEntry,
                            true
                        )
                        FootnoteInputMode.FREE_TEXT -> onSave(
                            footnoteText,
                            null,
                            null,
                            null,
                            false
                        )
                    }
                },
                enabled = when (mode) {
                    FootnoteInputMode.LINKED_SOURCE -> !selectedSourceId.isNullOrBlank() || footnoteText.isNotBlank()
                    FootnoteInputMode.MANUAL_UNVERIFIED -> manualSourceEntry.isNotBlank() || footnoteText.isNotBlank()
                    FootnoteInputMode.FREE_TEXT -> footnoteText.isNotBlank()
                },
                modifier = Modifier.testTag("confirm_save_footnote_button")
            ) {
                Text(if (initialFootnote == null) "إدراج الهامش" else "حفظ التعديلات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManuscriptFootnotePreviewCard(
    sectionContent: String,
    orderedFootnotes: List<FootnoteRecord>,
    sourceById: Map<String, SourceRecord>,
    citationStyle: CitationStyle,
    onClickMarker: (FootnoteRecord) -> Unit,
    onDeleteFootnote: (String) -> Unit
) {
    val segments = remember(sectionContent) {
        FootnoteAnchorEngine.buildNumberedPreviewTokens(sectionContent)
    }
    val footnoteById = remember(orderedFootnotes) {
        orderedFootnotes.associateBy { it.resolvedFootnoteId() }
    }

    val markerColor = MaterialTheme.colorScheme.primary
    val annotated = remember(segments, markerColor, footnoteById) {
        buildAnnotatedString {
            for (seg in segments) {
                when (seg) {
                    is ManuscriptRenderSegment.PlainText -> append(seg.text)
                    is ManuscriptRenderSegment.FootnoteMarker -> {
                        val target = footnoteById[seg.footnoteId]
                        if (target != null) {
                            withLink(
                                LinkAnnotation.Clickable(
                                    tag = "fn_${seg.footnoteId}",
                                    linkInteractionListener = { onClickMarker(target) }
                                )
                            ) {
                                withStyle(
                                    SpanStyle(
                                        color = markerColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        baselineShift = BaselineShift.Superscript
                                    )
                                ) {
                                    append("[${seg.number}]")
                                }
                            }
                        } else {
                            withStyle(
                                SpanStyle(
                                    color = markerColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    baselineShift = BaselineShift.Superscript
                                )
                            ) {
                                append("[${seg.number}]")
                            }
                        }
                    }
                }
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("manuscript_rendered_preview")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "معاينة القراءة بالهوامش المرقّمة (انقر على أي رقم هامش لفتحه)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            if (sectionContent.isBlank()) {
                Text(
                    text = "لا يوجد نص في هذا المقطع بعد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = annotated,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDirection = TextDirection.ContentOrRtl
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (orderedFootnotes.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "هوامش هذا المقطع (${orderedFootnotes.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                val seenSourceIds = mutableSetOf<String>()
                var prevFootnote: FootnoteRecord? = null

                orderedFootnotes.forEachIndexed { idx, fn ->
                    val number = idx + 1
                    val sid = fn.sourceId?.takeIf { it.isNotBlank() }
                    val src = sid?.let { sourceById[it] }
                    val formatted = CitationFormatter.formatFootnote(
                        footnote = fn,
                        source = src,
                        style = citationStyle,
                        previousFootnote = prevFootnote,
                        previouslyCitedSourceIds = seenSourceIds
                    )
                    if (sid != null) {
                        seenSourceIds.add(sid)
                    }
                    prevFootnote = fn

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_footnote_row_${fn.resolvedFootnoteId()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = { onClickMarker(fn) },
                                label = { Text("[$number]") },
                                modifier = Modifier.testTag("footnote_marker_${fn.resolvedFootnoteId()}")
                            )
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onClickMarker(fn) },
                                modifier = Modifier.testTag("edit_footnote_btn_${fn.resolvedFootnoteId()}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "تحرير الهامش", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onDeleteFootnote(fn.resolvedFootnoteId()) },
                                modifier = Modifier.testTag("delete_footnote_btn_${fn.resolvedFootnoteId()}")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف الهامش", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

enum class FootnotesModuleTab(val labelAr: String) {
    FOOTNOTES("سجل الهوامش"),
    INSPECTION("فحص التوثيق"),
    BIBLIOGRAPHY("قائمة المراجع")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FootnotesAndCitationsModule(
    sections: List<DocumentSection>,
    footnotes: List<FootnoteRecord>,
    sources: List<SourceRecord>,
    guideCitationRules: List<UniversityGuideRule>,
    selectedStyle: CitationStyle,
    bibliography: BibliographyResult,
    inspectionIssues: List<CitationInspectionIssue>,
    onSelectCitationStyle: (CitationStyle) -> Unit,
    onJumpToSectionAnchor: (sectionId: String) -> Unit,
    onUpdateFootnote: (
        footnote: FootnoteRecord,
        footnoteText: String,
        sourceId: String?,
        citedPage: Long?,
        manualSourceEntry: String?,
        isManualUnverified: Boolean
    ) -> Unit,
    onDeleteFootnote: (section: DocumentSection, footnoteId: String) -> Unit,
    onGoToSources: () -> Unit
) {
    var activeTab by remember { mutableStateOf(FootnotesModuleTab.FOOTNOTES) }
    var editingFootnote by remember { mutableStateOf<FootnoteRecord?>(null) }
    var exportedBibPreview by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    val sourceById = remember(sources) { sources.associateBy { it.resolvedSourceId() } }
    val sectionById = remember(sections) { sections.associateBy { it.id } }

    editingFootnote?.let { fn ->
        FootnoteEditorDialog(
            initialFootnote = fn,
            librarySources = sources,
            selectedStyle = selectedStyle,
            onDismiss = { editingFootnote = null },
            onSave = { text, sourceId, page, manualEntry, isManualUnverified ->
                onUpdateFootnote(fn, text, sourceId, page, manualEntry, isManualUnverified)
                editingFootnote = null
            }
        )
    }

    exportedBibPreview?.let { plainText ->
        AlertDialog(
            onDismissRequest = { exportedBibPreview = null },
            title = { Text("تصدير قائمة المراجع كنص عادي") },
            text = {
                OutlinedTextField(
                    value = plainText,
                    onValueChange = {},
                    readOnly = true,
                    minLines = 8,
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.ContentOrRtl),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(plainText))
                    exportedBibPreview = null
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("نسخ النص")
                }
            },
            dismissButton = {
                TextButton(onClick = { exportedBibPreview = null }) {
                    Text("إغلاق")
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
                modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.FormatQuote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "نظام التوثيق والهوامش وقائمة المراجع",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FootnotesModuleTab.entries.forEach { tab ->
                            val badge = when (tab) {
                                FootnotesModuleTab.FOOTNOTES -> " (${footnotes.size})"
                                FootnotesModuleTab.INSPECTION -> " (${inspectionIssues.size})"
                                FootnotesModuleTab.BIBLIOGRAPHY -> " (${bibliography.entries.size})"
                            }
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text("${tab.labelAr}$badge") },
                                modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    if (guideCitationRules.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "قواعد التوثيق المعتمدة من دليل الجامعة (${guideCitationRules.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                guideCitationRules.take(3).forEach { rule ->
                                    Text(
                                        text = "• ${rule.ruleText}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "نمط عرض الإحالات (اختياري وقابل للتبديل وفق دليل جامعتك):",
                        style = MaterialTheme.typography.labelMedium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CitationStyle.entries.forEach { style ->
                            FilterChip(
                                selected = selectedStyle == style,
                                onClick = { onSelectCitationStyle(style) },
                                label = { Text(style.labelAr) }
                            )
                        }
                    }
                }
            }
        }

        when (activeTab) {
            FootnotesModuleTab.FOOTNOTES -> {
                if (footnotes.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "لا توجد هوامش مُدرجة بعد. افتح «محرر المتن» واستخدم زر «إدراج هامش عند المؤشر» لإضافة هوامش مرقمة.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedButton(onClick = onGoToSources) {
                                    Icon(Icons.Default.LibraryBooks, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("الانتقال إلى مكتبة المصادر")
                                }
                            }
                        }
                    }
                } else {
                    sections.forEach { section ->
                        val sectionNotes = FootnoteAnchorEngine.orderedSectionFootnotes(
                            sectionId = section.id,
                            content = section.content,
                            footnotes = footnotes
                        )
                        if (sectionNotes.isNotEmpty()) {
                            item(key = "sec_hdr_${section.id}") {
                                Text(
                                    text = "${section.title} (${sectionNotes.size} هوامش)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
                                )
                            }

                            val seenSources = mutableSetOf<String>()
                            var prevFn: FootnoteRecord? = null

                            items(sectionNotes, key = { it.resolvedFootnoteId() }) { fn ->
                                val number = fn.displayNumber()
                                val sid = fn.sourceId?.takeIf { it.isNotBlank() }
                                val src = sid?.let { sourceById[it] }
                                val formatted = CitationFormatter.formatFootnote(
                                    footnote = fn,
                                    source = src,
                                    style = selectedStyle,
                                    previousFootnote = prevFn,
                                    previouslyCitedSourceIds = seenSources
                                )
                                if (sid != null) seenSources.add(sid)
                                prevFn = fn

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                    modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(
                                                text = "[$number]",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(formatted, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = "الفقرة ${fn.anchorPosition.paragraphIndex + 1} • موضع الحرف ${fn.anchorPosition.charOffset}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onJumpToSectionAnchor(section.id) }) {
                                            Icon(Icons.Default.OpenInNew, contentDescription = "الانتقال إلى الموضع في المحرر")
                                        }
                                        IconButton(onClick = { editingFootnote = fn }) {
                                            Icon(Icons.Default.Edit, contentDescription = "تحرير الهامش")
                                        }
                                        IconButton(onClick = { onDeleteFootnote(section, fn.resolvedFootnoteId()) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف الهامش")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Any orphan footnotes whose section wasn't found in current sections list
                    val knownSectionIds = sections.map { it.id }.toSet()
                    val orphanNotes = footnotes.filter { it.sectionId !in knownSectionIds }
                    if (orphanNotes.isNotEmpty()) {
                        items(orphanNotes, key = { "orphan_${it.resolvedFootnoteId()}" }) { fn ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "[${fn.displayNumber()}] ${fn.footnoteText.ifBlank { fn.manualSourceEntry.orEmpty() }}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { editingFootnote = fn }) {
                                        Icon(Icons.Default.Edit, contentDescription = "تحرير")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FootnotesModuleTab.INSPECTION -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxWidth()
                            .testTag("citation_inspection_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text(
                                    text = "فحص سلامة التوثيق (للقراءة والتحذير فقط — دون أي تعديل تلقائي)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (inspectionIssues.isEmpty()) {
                                Text(
                                    text = "لم تُرصد تنبيهات توثيقية في الهوامش والمراجع الحالية.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            } else {
                                Text(
                                    text = "تم رصد ${inspectionIssues.size} تنبيهات للمراجعة اليدوية:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(inspectionIssues) { issue ->
                    val isErrorLevel = issue.issueType == CitationIssueType.DELETED_SOURCE ||
                        issue.issueType == CitationIssueType.UNUSED_SOURCE_IN_BIBLIOGRAPHY
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isErrorLevel) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = issue.issueType.labelAr,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isErrorLevel) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Text(issue.descriptionAr, style = MaterialTheme.typography.bodySmall)
                            val targetSection = issue.sectionId?.let { sectionById[it] }
                            if (targetSection != null) {
                                TextButton(
                                    onClick = { onJumpToSectionAnchor(targetSection.id) },
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                ) {
                                    Text("مراجعة المقطع: ${targetSection.title}")
                                }
                            }
                        }
                    }
                }
            }

            FootnotesModuleTab.BIBLIOGRAPHY -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxWidth()
                            .testTag("bibliography_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "قائمة المصادر والمراجع المشتقة (${bibliography.entries.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "تُشتق هذه القائمة آلياً من المصادر المستشهد بها فعلياً في الهوامش فقط (تُستبعد الهوامش الحرة والمصادر غير المستشهد بها).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (bibliography.entries.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { exportedBibPreview = bibliography.exportAsPlainText() },
                                    modifier = Modifier.testTag("export_bibliography_plain_text_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("معاينة / تصدير كنص عادي")
                                }
                            }
                        }
                    }
                }

                if (bibliography.entries.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد مصادر مستشهد بها في الهوامش بعد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(bibliography.entries, key = { it.sourceId }) { entry ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .widthIn(max = 900.dp)
                                .fillMaxWidth()
                                .testTag("bibliography_entry_${entry.sourceId}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(entry.formattedEntry, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "عدد الإحالات في المتن: ${entry.citationCount} • التصنيف: ${entry.source.categoryEnum().labelAr}",
                                    style = MaterialTheme.typography.bodySmall,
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
