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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.ExploratoryDraftResult
import com.example.data.ai.ParagraphSuggestionResult
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.CitationStyle
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DocumentSection
import com.example.domain.model.DuplicateCheckResult
import com.example.domain.model.EngineAffiliation
import com.example.domain.model.ExtractedSourcePage
import com.example.domain.model.FootnoteAnchorEngine
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourceExtractionStatus
import com.example.domain.model.SourcePage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceType
import com.example.domain.model.SourceVerificationStatus
import com.example.domain.model.SupervisorNote
import com.example.domain.model.SupervisorNoteStatus
import com.example.domain.model.SupervisorNoteType
import com.example.domain.model.UniversityGuideRule
import com.example.ui.state.AiActionState
import com.example.ui.state.PendingUploadedSourceDraft
import com.example.ui.state.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManuscriptEditorModule(
    project: ResearchProject,
    sections: List<DocumentSection>,
    revisions: List<RevisionEntry>,
    selectedSectionId: String?,
    unsavedDrafts: Map<String, String> = emptyMap(),
    isBusy: Boolean,
    paragraphReviewState: AiActionState<ParagraphSuggestionResult>,
    onSelectSection: (String?) -> Unit,
    onUpdateDraft: (String, String) -> Unit = { _, _ -> },
    onCreateSection: (String) -> Unit,
    onSaveSectionDraft: (DocumentSection, String, String) -> Unit,
    onRequestParagraphReview: (DocumentSection, String, AiAssistanceMode) -> Unit,
    onDecideSuggestion: (DocumentSection, ParagraphSuggestionResult, String?, Boolean, (String) -> Unit) -> Unit,
    onRestoreRevision: (DocumentSection, RevisionEntry) -> Unit,
    footnotes: List<FootnoteRecord> = emptyList(),
    sources: List<SourceRecord> = emptyList(),
    citationStyle: CitationStyle = CitationStyle.FOOTNOTE_CLASSIC,
    onInsertFootnote: (
        section: DocumentSection,
        currentDraft: String,
        cursorOffset: Int,
        footnoteText: String,
        sourceId: String?,
        citedPage: Long?,
        manualSourceEntry: String?,
        isManualUnverified: Boolean,
        onInserted: (String, Int, String) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onUpdateFootnote: (
        footnote: FootnoteRecord,
        footnoteText: String,
        sourceId: String?,
        citedPage: Long?,
        citationFormat: String?,
        manualSourceEntry: String?,
        isManualUnverified: Boolean
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteFootnote: (
        section: DocumentSection,
        currentDraft: String,
        footnoteId: String,
        onTextUpdated: (String) -> Unit
    ) -> Unit = { _, _, _, _ -> },
    onOpenFootnotesModule: () -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    cursorOffsets: Map<String, Int> = emptyMap(),
    onUpdateCursorOffset: (String, Int) -> Unit = { _, _ -> },
    exploratoryDraftState: AiActionState<ExploratoryDraftResult> = AiActionState.Idle,
    onGenerateExploratoryDraft: (DocumentSection, String) -> Unit = { _, _ -> },
    onClearExploratoryDraft: () -> Unit = {},
    onNotifyExploratoryDraftInserted: () -> Unit = {}
) {
    val activeSection = sections.firstOrNull { it.id == selectedSectionId } ?: sections.firstOrNull()
    var newSectionTitle by remember { mutableStateOf("") }
    val draftText = activeSection?.let { unsavedDrafts[it.id] ?: it.content }.orEmpty()
    val savedCursor = activeSection?.id?.let { cursorOffsets[it] }
    var editorValue by remember(activeSection?.id) {
        val initialCursor = (savedCursor ?: draftText.length).coerceIn(0, draftText.length)
        mutableStateOf(TextFieldValue(text = draftText, selection = TextRange(initialCursor)))
    }
    LaunchedEffect(activeSection?.id, draftText, savedCursor) {
        if (editorValue.text != draftText) {
            val targetCursor = (savedCursor ?: editorValue.selection.start).coerceIn(0, draftText.length)
            editorValue = TextFieldValue(text = draftText, selection = TextRange(targetCursor))
        }
    }

    var changeReason by remember { mutableStateOf("تحرير وتنقيح المتن") }
    var selectedAiMode by remember { mutableStateOf(AiAssistanceMode.RESEARCHER_ASSIST) }
    var showInsertFootnoteDialog by remember { mutableStateOf(false) }
    var showExploratoryDraftDialog by remember { mutableStateOf(false) }
    var exploratoryPromptInput by remember(activeSection?.id) { mutableStateOf("") }
    var activeEditingFootnote by remember { mutableStateOf<FootnoteRecord?>(null) }

    val sourceById = remember(sources) { sources.associateBy { it.resolvedSourceId() } }
    val orderedSectionFootnotes = remember(activeSection?.id, editorValue.text, footnotes) {
        if (activeSection == null) emptyList()
        else FootnoteAnchorEngine.orderedSectionFootnotes(
            sectionId = activeSection.id,
            content = editorValue.text,
            footnotes = footnotes
        )
    }

    if (showInsertFootnoteDialog && activeSection != null) {
        FootnoteEditorDialog(
            initialFootnote = null,
            librarySources = sources,
            selectedStyle = citationStyle,
            onDismiss = { showInsertFootnoteDialog = false },
            onSave = { fnText, srcId, citedPage, manualEntry, isManualUnverified ->
                onInsertFootnote(
                    activeSection,
                    editorValue.text,
                    editorValue.selection.start,
                    fnText,
                    srcId,
                    citedPage,
                    manualEntry,
                    isManualUnverified
                ) { updatedText, newCursor, _ ->
                    editorValue = TextFieldValue(
                        text = updatedText,
                        selection = TextRange(newCursor.coerceIn(0, updatedText.length))
                    )
                }
                showInsertFootnoteDialog = false
            }
        )
    }

    activeEditingFootnote?.let { fn ->
        FootnoteEditorDialog(
            initialFootnote = fn,
            librarySources = sources,
            selectedStyle = citationStyle,
            onDismiss = { activeEditingFootnote = null },
            onSave = { fnText, srcId, citedPage, manualEntry, isManualUnverified ->
                onUpdateFootnote(
                    fn,
                    fnText,
                    srcId,
                    citedPage,
                    citationStyle.name,
                    manualEntry,
                    isManualUnverified
                )
                activeEditingFootnote = null
            }
        )
    }

    if (showExploratoryDraftDialog && activeSection != null) {
        AlertDialog(
            onDismissRequest = { showExploratoryDraftDialog = false },
            modifier = Modifier.testTag("exploratory_draft_dialog"),
            title = {
                Text("توليد مسودة استكشافية (بحث أكاديمي)")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "أدخل الكلمات المفتاحية أو التوجيه المطلوب لمقطع «${activeSection.title}». سيعتمد المساعد على بحث جوجل الأكاديمي (Google Search Grounding) مع تضمين إحالات وروابط، دون حفظ تلقائي في المتن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = exploratoryPromptInput,
                        onValueChange = { exploratoryPromptInput = it },
                        label = { Text("موضوع الفقرة أو الكلمات المفتاحية") },
                        placeholder = { Text("مثال: القوة الملزمة للعقد في القانون المدني التونسي وموقف محكمة التعقيب") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exploratory_draft_prompt_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExploratoryDraftDialog = false
                        onGenerateExploratoryDraft(activeSection, exploratoryPromptInput)
                    },
                    enabled = exploratoryPromptInput.isNotBlank() && exploratoryDraftState !is AiActionState.Loading,
                    modifier = Modifier.testTag("confirm_exploratory_draft_button")
                ) {
                    Text("توليد المسودة")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExploratoryDraftDialog = false },
                    modifier = Modifier.testTag("cancel_exploratory_draft_button")
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manuscript_editor_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Section selector & creator
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("مقاطع متن الرسالة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (sections.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            sections.forEach { sec ->
                                FilterChip(
                                    selected = activeSection?.id == sec.id,
                                    onClick = { onSelectSection(sec.id) },
                                    label = { Text("${sec.title} (${sec.wordCount} كلمة)") }
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newSectionTitle,
                            onValueChange = { newSectionTitle = it },
                            label = { Text("إنشاء مقطع جديد (مقدمة، مبحث، مطلب...)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_section_title_input")
                        )
                        Button(
                            onClick = {
                                onCreateSection(newSectionTitle)
                                newSectionTitle = ""
                            },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("create_section_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "إضافة مقطع")
                        }
                    }
                }
            }
        }

        if (activeSection != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = activeSection.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "يدعم المحرر الكتابة العربية من اليمين إلى اليسار مع إمكانية إدراج نصوص ومصطلحات فرنسية أو إنجليزية وإدراج هوامش مرقّمة عند موضع المؤشر.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Footnote insertion & citation tools toolbar
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showInsertFootnoteDialog = true },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("insert_footnote_button")
                            ) {
                                Icon(Icons.Default.FormatQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إدراج هامش عند المؤشر")
                            }
                            OutlinedButton(
                                onClick = onOpenFootnotesModule,
                                modifier = Modifier.testTag("open_footnotes_module_button")
                            ) {
                                Text("الهوامش والمراجع (${orderedSectionFootnotes.size})")
                            }
                        }

                        OutlinedTextField(
                            value = editorValue,
                            onValueChange = { next ->
                                val prevSelection = editorValue.selection
                                editorValue = next
                                if (next.selection != prevSelection || next.text != draftText) {
                                    onUpdateCursorOffset(activeSection.id, next.selection.start)
                                }
                                if (next.text != draftText) {
                                    onUpdateDraft(activeSection.id, next.text)
                                }
                            },
                            label = { Text("متن المقطع العلمي") },
                            textStyle = LocalTextStyle.current.copy(
                                textDirection = TextDirection.ContentOrRtl
                            ),
                            minLines = 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manuscript_editor_input")
                        )

                        if (orderedSectionFootnotes.isNotEmpty() || FootnoteAnchorEngine.MARKER_REGEX.containsMatchIn(editorValue.text)) {
                            ManuscriptFootnotePreviewCard(
                                sectionContent = editorValue.text,
                                orderedFootnotes = orderedSectionFootnotes,
                                sourceById = sourceById,
                                citationStyle = citationStyle,
                                onClickMarker = { fn ->
                                    val targetOffset = fn.anchorPosition.charOffset.toInt()
                                        .coerceIn(0, editorValue.text.length)
                                    editorValue = editorValue.copy(selection = TextRange(targetOffset))
                                    activeEditingFootnote = fn
                                },
                                onDeleteFootnote = { fid ->
                                    onDeleteFootnote(activeSection, editorValue.text, fid) { updatedText ->
                                        editorValue = TextFieldValue(
                                            text = updatedText,
                                            selection = TextRange(editorValue.selection.start.coerceIn(0, updatedText.length))
                                        )
                                    }
                                }
                            )
                        }

                        OutlinedTextField(
                            value = changeReason,
                            onValueChange = { changeReason = it },
                            label = { Text("سبب التعديل (يُسجل في سجل الإصدارات)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { onSaveSectionDraft(activeSection, editorValue.text, changeReason) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_section_draft_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("حفظ المسودة وتسجيل إصدار")
                        }

                        HorizontalDivider()

                        // Non-destructive Gemini assistance
                        Text(
                            text = "مساعدة التحرير والمراجعة المنهجية (${project.disciplineEnum().labelAr})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiAssistanceMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = selectedAiMode == mode,
                                    onClick = { selectedAiMode = mode },
                                    label = { Text(mode.labelAr) }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onRequestParagraphReview(activeSection, draftText, selectedAiMode)
                            },
                            enabled = paragraphReviewState !is AiActionState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("request_paragraph_ai_review_button")
                        ) {
                            if (paragraphReviewState is AiActionState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جارٍ مراجعة المقطع عبر Gemini...")
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("طلب مقترح مراجعة (دون استبدال النص الأصلي)")
                            }
                        }

                        OutlinedButton(
                            onClick = { showExploratoryDraftDialog = true },
                            enabled = exploratoryDraftState !is AiActionState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_exploratory_draft_button")
                        ) {
                            if (exploratoryDraftState is AiActionState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جارٍ توليد مسودة استكشافية بالبحث الأكاديمي...")
                            } else {
                                Icon(Icons.Default.TravelExplore, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("توليد مسودة استكشافية (بحث أكاديمي)")
                            }
                        }

                        when (exploratoryDraftState) {
                            is AiActionState.Error -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exploratory_draft_error_box")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = exploratoryDraftState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (exploratoryDraftState.category == AiErrorCategory.QUOTA_EXCEEDED) {
                                            OutlinedButton(
                                                onClick = onOpenAiSettings,
                                                modifier = Modifier.testTag("exploratory_manage_api_keys_button")
                                            ) {
                                                Text("إدارة مفاتيح API")
                                            }
                                        }
                                    }
                                }
                            }

                            is AiActionState.Success -> {
                                val draftResult = exploratoryDraftState.data
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exploratory_draft_result_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("exploratory_draft_warning_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Warning,
                                                    contentDescription = "تنبيه",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                                Text(
                                                    text = "هذه مسودة استكشافية من الذكاء الاصطناعي. يجب عليك مراجعتها وتوثيقها يدوياً.",
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        Text(
                                            text = draftResult.draftText,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDirection = TextDirection.ContentOrRtl
                                            ),
                                            modifier = Modifier.testTag("exploratory_draft_generated_text")
                                        )

                                        if (draftResult.citations.isNotEmpty()) {
                                            HorizontalDivider()
                                            Text(
                                                text = "المصادر والروابط المرجعية (${draftResult.citations.size}):",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            draftResult.citations.forEach { citation ->
                                                Text(
                                                    text = "• ${citation.title}: ${citation.url}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val currentText = editorValue.text
                                                    val safeCursor = editorValue.selection.start.coerceIn(0, currentText.length)
                                                    val before = currentText.substring(0, safeCursor)
                                                    val after = currentText.substring(safeCursor)
                                                    val prefix = if (before.isNotEmpty() && !before.endsWith("\n")) "\n" else ""
                                                    val suffix = if (after.isNotEmpty() && !after.startsWith("\n")) "\n" else ""
                                                    val inserted = "$prefix${draftResult.draftText.trim()}"
                                                    val updated = "$before$inserted$suffix$after"
                                                    val newCursor = (before.length + inserted.length).coerceIn(0, updated.length)
                                                    editorValue = TextFieldValue(
                                                        text = updated,
                                                        selection = TextRange(newCursor)
                                                    )
                                                    onUpdateDraft(activeSection.id, updated)
                                                    onUpdateCursorOffset(activeSection.id, newCursor)
                                                    onNotifyExploratoryDraftInserted()
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("insert_exploratory_draft_button")
                                            ) {
                                                Text("إدراج في المحرر")
                                            }
                                            OutlinedButton(
                                                onClick = onClearExploratoryDraft,
                                                modifier = Modifier.testTag("dismiss_exploratory_draft_button")
                                            ) {
                                                Text("إغلاق")
                                            }
                                        }
                                    }
                                }
                            }

                            else -> Unit
                        }

                        when (paragraphReviewState) {
                            is AiActionState.Error -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("paragraph_ai_error_box")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        paragraphReviewState.category?.let { cat ->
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
                                            text = paragraphReviewState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (paragraphReviewState.category == AiErrorCategory.QUOTA_EXCEEDED) {
                                            OutlinedButton(
                                                onClick = onOpenAiSettings,
                                                modifier = Modifier.testTag("paragraph_manage_api_keys_button")
                                            ) {
                                                Text("إدارة مفاتيح API")
                                            }
                                        }
                                    }
                                }
                            }

                            is AiActionState.Success -> {
                                val suggestion = paragraphReviewState.data
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        paragraphReviewState.logWarning?.let { warning ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = MaterialTheme.shapes.small,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("paragraph_log_warning_banner")
                                            ) {
                                                Text(
                                                    text = warning,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                        Text("النص الأصلي للباحث:", style = MaterialTheme.typography.labelLarge)
                                        Text(suggestion.originalText, style = MaterialTheme.typography.bodySmall)
                                        HorizontalDivider()
                                        Text(
                                            "النص المقترح:",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = suggestion.suggestedText,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDirection = TextDirection.ContentOrRtl
                                            )
                                        )
                                        if (suggestion.rationale.isNotBlank()) {
                                            Text("سبب الاقتراح: ${suggestion.rationale}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(
                                            text = suggestion.verificationNotice,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    onDecideSuggestion(
                                                        activeSection,
                                                        suggestion,
                                                        paragraphReviewState.logId,
                                                        true
                                                    ) { _ -> }
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("اعتماد المقترح")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    onDecideSuggestion(
                                                        activeSection,
                                                        suggestion,
                                                        paragraphReviewState.logId,
                                                        false
                                                    ) {}
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("رفض وإبقاء الأصل")
                                            }
                                        }
                                    }
                                }
                            }

                            else -> Unit
                        }
                    }
                }
            }

            // Section revisions
            val sectionRevisions = revisions.filter { it.sectionId == activeSection.id }
            if (sectionRevisions.isNotEmpty()) {
                item {
                    Text(
                        text = "سجل إصدارات هذا المقطع (${sectionRevisions.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(sectionRevisions.take(5), key = { it.id }) { rev ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rev.actionTypeEnum().labelAr, style = MaterialTheme.typography.labelMedium)
                                Text(rev.changeReason, style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    onRestoreRevision(activeSection, rev)
                                }
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("استعادة")
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class PendingDuplicatePrompt(
    val recordToSave: SourceRecord,
    val pages: List<ExtractedSourcePage>,
    val extractionMethodLabel: String,
    val checkResult: DuplicateCheckResult,
    val onDone: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourcesRepositoryModule(
    project: ResearchProject,
    sources: List<SourceRecord>,
    isBusy: Boolean,
    isProcessingSourceFile: Boolean,
    pendingUploadedDraft: PendingUploadedSourceDraft?,
    selectedViewerSourceId: String?,
    selectedSourcePagesState: UiState<List<SourcePage>>,
    onUploadSourceFile: (Uri) -> Unit,
    onCancelUploadedDraft: () -> Unit,
    onCheckDuplicate: (
        title: String,
        author: String,
        fileHash: String?,
        discoveryMethod: DiscoveryMethod
    ) -> DuplicateCheckResult,
    onSaveNewSource: (
        record: SourceRecord,
        pages: List<ExtractedSourcePage>,
        extractionMethodLabel: String,
        onSaved: () -> Unit
    ) -> Unit,
    onMergeDuplicate: (
        existing: SourceRecord,
        incoming: SourceRecord,
        newPages: List<ExtractedSourcePage>,
        extractionMethodLabel: String,
        onMerged: () -> Unit
    ) -> Unit,
    onUpdateSource: (SourceRecord) -> Unit,
    onDeleteSource: (SourceRecord) -> Unit,
    onOpenSourceViewer: (String?) -> Unit
) {
    var showManualEntryForm by remember { mutableStateOf(false) }
    var manualFormState by remember(project.id) {
        mutableStateOf(
            SourceEditorFormState(
                title = "",
                author = "",
                publisher = "",
                publicationPlace = "",
                publicationYear = "",
                edition = "",
                volume = "",
                pageCountText = "",
                subject = "",
                language = project.languageEnum().labelAr,
                sourceCategory = SourceCategory.LEGAL_BOOK,
                sourceRole = SourceRole.GENERAL_REFERENCE,
                verificationStatus = SourceVerificationStatus.UNVERIFIED,
                sourceUrl = "",
                manualExcerpt = "",
                manualExcerptPageText = "",
                collectionsText = "",
                tagsText = "",
                readingNotes = "",
                fieldOrigins = emptyMap()
            )
        )
    }

    var searchQuery by remember { mutableStateOf("") }
    var filterDiscoveryMethod by remember { mutableStateOf<DiscoveryMethod?>(null) }
    var filterRole by remember { mutableStateOf<SourceRole?>(null) }
    var filterCollection by remember { mutableStateOf<String?>(null) }
    var filterTag by remember { mutableStateOf<String?>(null) }

    var pendingDuplicatePrompt by remember { mutableStateOf<PendingDuplicatePrompt?>(null) }
    var editingSource by remember { mutableStateOf<SourceRecord?>(null) }
    var manualReviewSource by remember { mutableStateOf<SourceRecord?>(null) }
    var pendingDeleteSource by remember { mutableStateOf<SourceRecord?>(null) }

    val openSourceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            showManualEntryForm = false
            onUploadSourceFile(uri)
        }
    }

    val allCollections = remember(sources) {
        sources.flatMap { it.collections }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val allTags = remember(sources) {
        sources.flatMap { it.tags }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }

    val filteredSources = remember(
        sources, searchQuery, filterDiscoveryMethod, filterRole, filterCollection, filterTag
    ) {
        val q = searchQuery.trim().lowercase()
        sources.filter { src ->
            val matchesQuery = q.isEmpty() ||
                src.title.lowercase().contains(q) ||
                src.author.lowercase().contains(q) ||
                src.subject.orEmpty().lowercase().contains(q) ||
                src.readingNotes.orEmpty().lowercase().contains(q) ||
                src.tags.any { it.lowercase().contains(q) }
            val matchesMethod = filterDiscoveryMethod == null || src.discoveryMethodEnum() == filterDiscoveryMethod
            val matchesRole = filterRole == null || src.sourceRoleEnum() == filterRole
            val matchesCollection = filterCollection == null || filterCollection in src.collections
            val matchesTag = filterTag == null || filterTag in src.tags
            matchesQuery && matchesMethod && matchesRole && matchesCollection && matchesTag
        }
    }

    val viewerSource = remember(selectedViewerSourceId, sources) {
        selectedViewerSourceId?.let { id -> sources.firstOrNull { it.resolvedSourceId() == id } }
    }

    if (viewerSource != null) {
        SourceDocumentViewerDialog(
            source = viewerSource,
            pagesState = selectedSourcePagesState,
            isBusy = isBusy,
            onUpdateNotes = onUpdateSource,
            onDismiss = { onOpenSourceViewer(null) }
        )
    }

    if (manualReviewSource != null) {
        val currentManual = manualReviewSource!!
        ManualSourceReviewDialog(
            source = currentManual,
            onEditSource = {
                manualReviewSource = null
                editingSource = currentManual
            },
            onDismiss = { manualReviewSource = null }
        )
    }

    if (editingSource != null) {
        val target = editingSource!!
        EditSourceRecordDialog(
            source = target,
            existingCollections = allCollections,
            isBusy = isBusy,
            onSave = { updated ->
                onUpdateSource(updated)
                editingSource = null
            },
            onDismiss = { editingSource = null }
        )
    }

    if (pendingDuplicatePrompt != null) {
        val prompt = pendingDuplicatePrompt!!
        DuplicateSourceResolutionDialog(
            duplicateCheck = prompt.checkResult,
            onMerge = { existing ->
                onMergeDuplicate(
                    existing,
                    prompt.recordToSave,
                    prompt.pages,
                    prompt.extractionMethodLabel
                ) {
                    prompt.onDone()
                }
                pendingDuplicatePrompt = null
            },
            onKeepBoth = {
                onSaveNewSource(
                    prompt.recordToSave,
                    prompt.pages,
                    prompt.extractionMethodLabel
                ) {
                    prompt.onDone()
                }
                pendingDuplicatePrompt = null
            },
            onDismiss = { pendingDuplicatePrompt = null }
        )
    }

    if (pendingDeleteSource != null) {
        val target = pendingDeleteSource!!
        AlertDialog(
            onDismissRequest = { pendingDeleteSource = null },
            title = { Text("حذف المصدر من مكتبة المشروع") },
            text = {
                Text("هل تريد حذف «${target.title}»؟ إذا كان مصدراً مرفوعاً فسيتم حذف ملفه المحلي وصفحاته المستخرجة أيضاً.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSource(target)
                        pendingDeleteSource = null
                    },
                    modifier = Modifier.testTag("confirm_delete_source_button")
                ) {
                    Text("حذف نهائي", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSource = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    fun submitWithDuplicateCheck(
        candidate: SourceRecord,
        pages: List<ExtractedSourcePage>,
        methodLabel: String,
        onSavedDone: () -> Unit
    ) {
        val dupResult = onCheckDuplicate(
            candidate.title,
            candidate.author,
            candidate.fileHash,
            candidate.discoveryMethodEnum()
        )
        if (dupResult.isDuplicate) {
            pendingDuplicatePrompt = PendingDuplicatePrompt(
                recordToSave = candidate,
                pages = pages,
                extractionMethodLabel = methodLabel,
                checkResult = dupResult,
                onDone = onSavedDone
            )
        } else {
            onSaveNewSource(candidate, pages, methodLabel, onSavedDone)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Header & Two Equal Entry Paths
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "مكتبة المصادر والمراجع العلمية",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "أضف مصادر البحث (${project.disciplineEnum().labelAr}) عبر مسارين متكافئين: رفع ملف مصدر لاستخراج نصه وصفحاته محلياً، أو الإدخال الببليوغرافي اليدوي للمصادر الورقية أو الخارجية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                openSourceLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "text/plain",
                                        "image/jpeg",
                                        "image/png"
                                    )
                                )
                            },
                            enabled = !isProcessingSourceFile && !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("entry_upload_source_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("رفع ملف")
                        }

                        OutlinedButton(
                            onClick = { showManualEntryForm = !showManualEntryForm },
                            enabled = !isProcessingSourceFile && !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("entry_manual_source_button")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إدخال ببليوغرافي يدوي")
                        }
                    }

                    if (isProcessingSourceFile) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "جارٍ حفظ الملف محلياً واستخراج النص والبيانات الببليوغرافية الأولى...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // 2A. Path A Confirmation/Correction Form
        if (pendingUploadedDraft != null) {
            item {
                Column(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    UploadedSourceConfirmationCard(
                        pending = pendingUploadedDraft,
                        existingCollections = allCollections,
                        isBusy = isBusy,
                        onSaveDraft = { editedRecord ->
                            submitWithDuplicateCheck(
                                candidate = editedRecord,
                                pages = pendingUploadedDraft.extractedPages,
                                methodLabel = pendingUploadedDraft.extractionMethodLabel,
                                onSavedDone = {}
                            )
                        },
                        onCancelDraft = onCancelUploadedDraft
                    )
                }
            }
        }

        // 2B. Path B Manual Entry Form
        if (showManualEntryForm) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
                        .testTag("manual_entry_form_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "إدخال ببليوغرافي يدوي (مصدر ورقي أو خارجي)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        SourceFormBody(
                            formState = manualFormState,
                            isManualEntry = true,
                            existingCollections = allCollections,
                            onFormChange = { manualFormState = it }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showManualEntryForm = false },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("إلغاء")
                            }
                            Button(
                                onClick = {
                                    val baseManual = SourceRecord(
                                        userId = project.userId,
                                        projectId = project.id,
                                        discoveryMethod = DiscoveryMethod.MANUAL_ENTRY.name,
                                        extractionStatus = SourceExtractionStatus.NOT_APPLICABLE.wireValue,
                                        originalFilePath = null
                                    )
                                    val record = manualFormState.toRecordFrom(baseManual)
                                    submitWithDuplicateCheck(
                                        candidate = record,
                                        pages = emptyList(),
                                        methodLabel = "",
                                        onSavedDone = {
                                            showManualEntryForm = false
                                            manualFormState = manualFormState.copy(
                                                title = "",
                                                author = "",
                                                publisher = "",
                                                publicationPlace = "",
                                                publicationYear = "",
                                                edition = "",
                                                volume = "",
                                                pageCountText = "",
                                                subject = "",
                                                sourceUrl = "",
                                                manualExcerpt = "",
                                                manualExcerptPageText = "",
                                                readingNotes = "",
                                                fieldOrigins = emptyMap()
                                            )
                                        }
                                    )
                                },
                                enabled = !isBusy && manualFormState.title.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_manual_source_button")
                            ) {
                                Text("حفظ المصدر اليدوي")
                            }
                        }
                    }
                }
            }
        }

        // 3. Search & Filters (Discovery Method, Role, Collections, Tags)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text("ابحث في العنوان أو المؤلف أو الوسوم أو الملاحظات") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sources_search_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = filterDiscoveryMethod == null,
                            onClick = { filterDiscoveryMethod = null },
                            label = { Text("كل المسارات (${sources.size})") }
                        )
                        DiscoveryMethod.entries.forEach { method ->
                            FilterChip(
                                selected = filterDiscoveryMethod == method,
                                onClick = {
                                    filterDiscoveryMethod = if (filterDiscoveryMethod == method) null else method
                                },
                                label = { Text(method.labelAr) }
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SourceRole.entries.forEach { role ->
                            FilterChip(
                                selected = filterRole == role,
                                onClick = { filterRole = if (filterRole == role) null else role },
                                label = { Text(role.labelAr) }
                            )
                        }
                    }

                    if (allCollections.isNotEmpty()) {
                        Text("المجموعات:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allCollections.forEach { col ->
                                FilterChip(
                                    selected = filterCollection == col,
                                    onClick = { filterCollection = if (filterCollection == col) null else col },
                                    label = { Text(col) }
                                )
                            }
                        }
                    }

                    if (allTags.isNotEmpty()) {
                        Text("الوسوم:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allTags.forEach { tag ->
                                FilterChip(
                                    selected = filterTag == tag,
                                    onClick = { filterTag = if (filterTag == tag) null else tag },
                                    label = { Text("#$tag") }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredSources.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()
                ) {
                    Text(
                        text = if (sources.isEmpty()) {
                            "لم تُضف أي مصادر بعد. ابدأ برفع ملف أو بإدخال ببليوغرافي يدوي من الأعلى."
                        } else {
                            "لا توجد مصادر مطابقة لعناصر التصفية المختارة."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        items(filteredSources, key = { it.resolvedSourceId().ifBlank { it.title } }) { src ->
            val discovery = src.discoveryMethodEnum()
            val isUploaded = discovery == DiscoveryMethod.UPLOADED_FILE
            val canViewPages = isUploaded || discovery == DiscoveryMethod.EXTERNAL_URL
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth()
                    .testTag("source_item_card_${src.resolvedSourceId()}")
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
                            text = "${src.categoryEnum().labelAr} • ${src.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = src.discoveryMethodEnum().labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (src.engineAffiliationEnum() != EngineAffiliation.ENGINE_NEUTRAL) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                Text(
                                    text = src.engineAffiliationEnum().labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = src.sourceRoleEnum().labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = src.verificationEnum().labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (canViewPages) {
                            Surface(
                                color = if (src.hasOcrPages) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                Text(
                                    text = src.extractionStatusEnum().labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (src.hasOcrPages) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (src.author.isNotBlank()) {
                        Text("المؤلف / الجهة: ${src.author}", style = MaterialTheme.typography.bodySmall)
                    }
                    val metaSummary = listOfNotNull(
                        src.publisher?.takeIf { it.isNotBlank() },
                        src.publicationYear?.takeIf { it.isNotBlank() },
                        src.edition?.takeIf { it.isNotBlank() }?.let { "ط $it" },
                        if (src.pageCount > 0) "${src.pageCount} ص" else null
                    ).joinToString(" • ")
                    if (metaSummary.isNotBlank()) {
                        Text(metaSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (src.collections.isNotEmpty() || src.tags.isNotEmpty()) {
                        val labels = buildList {
                            src.collections.forEach { add("مجموعة: $it") }
                            src.tags.forEach { add("#$it") }
                        }.joinToString("  •  ")
                        Text(
                            text = labels,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (!src.readingNotes.isNullOrBlank()) {
                        Text("ملاحظات القراءة: ${src.readingNotes}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!src.manualExcerpt.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val pagePrefix = src.manualExcerptPage?.let { "ص $it: " }.orEmpty()
                            Text(
                                text = "$pagePrefix«${src.manualExcerpt}»",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (canViewPages) {
                                    onOpenSourceViewer(src.resolvedSourceId())
                                } else {
                                    manualReviewSource = src
                                }
                            },
                            modifier = Modifier.testTag("open_source_viewer_${src.resolvedSourceId()}")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (canViewPages) "عرض الصفحات" else "مراجعة البطاقة")
                        }
                        OutlinedButton(
                            onClick = { editingSource = src },
                            modifier = Modifier.testTag("edit_source_${src.resolvedSourceId()}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تعديل")
                        }
                        TextButton(
                            onClick = { pendingDeleteSource = src },
                            modifier = Modifier.testTag("delete_source_${src.resolvedSourceId()}")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupervisorNotesModule(
    notes: List<SupervisorNote>,
    isBusy: Boolean,
    onAddNote: (String, String, SupervisorNoteType) -> Unit,
    onUpdateStatus: (String, SupervisorNoteStatus, String?) -> Unit
) {
    var targetSection by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var noteType by remember { mutableStateOf(SupervisorNoteType.METHODOLOGY_FIX) }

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
                        text = "سجل ملاحظات المشرف (يُدخلها الباحث)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "توجيهات المشرف تُدخل من طرف الباحث وتُحفظ باعتبارها تعليمات خاصة بالمشروع دون وجود حساب للمشرف.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = targetSection,
                        onValueChange = { targetSection = it },
                        label = { Text("الفصل أو المبحث المعني") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SupervisorNoteType.entries.forEach { t ->
                            FilterChip(
                                selected = noteType == t,
                                onClick = { noteType = t },
                                label = { Text(t.labelAr) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("نص ملاحظة المشرف *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onAddNote(targetSection, noteText, noteType)
                            noteText = ""
                            targetSection = ""
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("إضافة الملاحظة إلى السجل")
                    }
                }
            }
        }

        items(notes, key = { it.id }) { note ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${note.noteTypeEnum().labelAr} • ${note.targetSectionTitle.ifBlank { "عام" }}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(note.noteText, style = MaterialTheme.typography.bodyMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SupervisorNoteStatus.entries.forEach { st ->
                            FilterChip(
                                selected = note.statusEnum() == st,
                                onClick = { onUpdateStatus(note.id, st, null) },
                                label = { Text(st.labelAr) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FootnotesFoundationModule(
    sections: List<DocumentSection>,
    sources: List<ResearchSource>,
    guideRules: List<UniversityGuideRule>,
    onGoToSources: () -> Unit
) {
    val citationRules = guideRules.filter {
        it.categoryEnum().name in listOf("CITATIONS", "BIBLIOGRAPHY")
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            StageFoundationCard(
                title = "محرك التوثيق والهوامش والمراجع (البنية التأسيسية)",
                description = "تم تجهيز ربط المصادر (${sources.size} مصدر) بمقاطع المتن (${sections.size} مقطع) وقواعد الإحالة المستخرجة من دليل الجامعة (${citationRules.size} قاعدة). سيُبنى الترقيم الآلي للحواشي السفلية وتوليد قائمة المراجع المنسقة في المرحلة الرابعة.",
                actionLabel = "إدارة المصادر والمراجع",
                onAction = onGoToSources
            )
        }
    }
}

@Composable
fun PriorStudiesModule(
    project: ResearchProject,
    sources: List<ResearchSource>,
    onGoToSources: () -> Unit
) {
    val thesisCount = sources.count { it.sourceTypeEnum() == SourceType.THESIS || it.sourceTypeEnum() == SourceType.ARTICLE }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            StageFoundationCard(
                title = "إدارة الدراسات السابقة والفجوة البحثية",
                description = "يتطلب تحديد الفجوة البحثية لدرجة (${project.degreeEnum().labelAr}) حصر الرسائل والأبحاث المحكمة ومقارنة إشكالياتها ومناهجها ونتائجها دون ادعاء الجدة المطلقة. عدد الدراسات والرسائل المسجلة حالياً: $thesisCount.",
                actionLabel = "إضافة دراسة سابقة في المصادر",
                onAction = onGoToSources
            )
        }
    }
}

@Composable
fun IntegrityAndReviewModule(
    project: ResearchProject,
    aiLogs: List<AiInterventionLog>,
    revisions: List<RevisionEntry>,
    sources: List<ResearchSource>
) {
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "النزاهة العلمية وسجل المسار البحثي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• سجل تدخلات Gemini: ${aiLogs.size} عملية موثقة\n• سجل إصدارات المتن: ${revisions.size} نسخة محفوظة\n• المصادر الموثقة: ${sources.size} مصدر\n• نطاق التخصص: ${project.disciplineEnum().labelAr}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "تنبيه المنهجية: يعكس هذا السجل الأنشطة التي تمت داخل رَشيد فقط ولا يصدر شهادة قطعية بالخلو من الانتحال أو التأليف البشري الكامل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (aiLogs.isNotEmpty()) {
            item {
                Text("سجل تدخلات الذكاء الاصطناعي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(aiLogs, key = { it.id }) { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${log.taskLabel} • ${log.modeEnum().labelAr}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "قرار الباحث: ${log.decisionEnum().labelAr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (!log.rationale.isNullOrBlank()) {
                            Text(log.rationale, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun StageFoundationCard(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
