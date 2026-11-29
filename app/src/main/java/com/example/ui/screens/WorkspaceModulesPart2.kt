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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.ParagraphSuggestionResult
import com.example.domain.model.AiAssistanceMode
import com.example.domain.model.AiInterventionLog
import com.example.domain.model.DocumentSection
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.RevisionEntry
import com.example.domain.model.SourceType
import com.example.domain.model.SupervisorNote
import com.example.domain.model.SupervisorNoteStatus
import com.example.domain.model.SupervisorNoteType
import com.example.domain.model.UniversityGuideRule
import com.example.ui.state.AiActionState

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
    onRestoreRevision: (DocumentSection, RevisionEntry) -> Unit
) {
    val activeSection = sections.firstOrNull { it.id == selectedSectionId } ?: sections.firstOrNull()
    var newSectionTitle by remember { mutableStateOf("") }
    val draftText = activeSection?.let { unsavedDrafts[it.id] ?: it.content }.orEmpty()
    var changeReason by remember { mutableStateOf("تحرير وتنقيح المتن") }
    var selectedAiMode by remember { mutableStateOf(AiAssistanceMode.RESEARCHER_ASSIST) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                            text = "يدعم المحرر الكتابة العربية من اليمين إلى اليسار مع إمكانية إدراج نصوص ومصطلحات فرنسية أو إنجليزية داخل الفقرات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { onUpdateDraft(activeSection.id, it) },
                            label = { Text("متن المقطع العلمي") },
                            textStyle = LocalTextStyle.current.copy(
                                textDirection = TextDirection.ContentOrRtl
                            ),
                            minLines = 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manuscript_editor_input")
                        )

                        OutlinedTextField(
                            value = changeReason,
                            onValueChange = { changeReason = it },
                            label = { Text("سبب التعديل (يُسجل في سجل الإصدارات)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { onSaveSectionDraft(activeSection, draftText, changeReason) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourcesRepositoryModule(
    project: ResearchProject,
    sources: List<ResearchSource>,
    isBusy: Boolean,
    onAddSource: (
        sourceType: SourceType,
        title: String,
        author: String,
        publisher: String,
        year: String,
        edition: String,
        legalStatusOrMadhhab: String,
        readingSummary: String,
        literalQuote: String
    ) -> Unit
) {
    var sourceType by remember { mutableStateOf(SourceType.BOOK) }
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var publisher by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var edition by remember { mutableStateOf("") }
    var legalStatusOrMadhhab by remember { mutableStateOf("") }
    var readingSummary by remember { mutableStateOf("") }
    var literalQuote by remember { mutableStateOf("") }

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
                        text = "قاعدة المصادر وبطاقات القراءة العلمية",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "خصوصية التخصص (${project.disciplineEnum().labelAr}): يُميّز بين الاقتباس الحرفي وملخص الباحث، وتُحفظ حالة النص القانوني أو المذهب الفقهي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SourceType.entries.forEach { st ->
                            FilterChip(
                                selected = sourceType == st,
                                onClick = { sourceType = st },
                                label = { Text(st.labelAr) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان المصدر / النص التشريعي / القرار *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("source_title_input")
                    )
                    OutlinedTextField(
                        value = author,
                        onValueChange = { author = it },
                        label = { Text("المؤلف / الجهة الرسمية / المحكمة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = publisher,
                            onValueChange = { publisher = it },
                            label = { Text("الناشر / المجلة") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = year,
                            onValueChange = { year = it },
                            label = { Text("السنة") },
                            singleLine = true,
                            modifier = Modifier.weight(0.5f)
                        )
                        OutlinedTextField(
                            value = edition,
                            onValueChange = { edition = it },
                            label = { Text("الطبعة") },
                            singleLine = true,
                            modifier = Modifier.weight(0.5f)
                        )
                    }
                    OutlinedTextField(
                        value = legalStatusOrMadhhab,
                        onValueChange = { legalStatusOrMadhhab = it },
                        label = { Text("الحالة القانونية (نافذ/ملغى/محين) أو المذهب الفقهي") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = readingSummary,
                        onValueChange = { readingSummary = it },
                        label = { Text("ملخص الفكرة الأساسية من المصدر") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = literalQuote,
                        onValueChange = { literalQuote = it },
                        label = { Text("اقتباس حرفي موثق (مع الصفحة عند توفرها)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onAddSource(
                                sourceType, title, author, publisher, year, edition,
                                legalStatusOrMadhhab, readingSummary, literalQuote
                            )
                            title = ""
                            author = ""
                            readingSummary = ""
                            literalQuote = ""
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("add_source_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ المصدر في قاعدة المشروع")
                    }
                }
            }
        }

        items(sources, key = { it.id }) { src ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${src.sourceTypeEnum().labelAr} • ${src.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (src.author.isNotBlank()) {
                        Text("المؤلف / الجهة: ${src.author}", style = MaterialTheme.typography.bodySmall)
                    }
                    val statusTag = src.legalStatus ?: src.madhhabOrJurisdiction
                    if (!statusTag.isNullOrBlank()) {
                        Text(
                            text = "التصنيف / الحالة: $statusTag",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (!src.readingSummary.isNullOrBlank()) {
                        Text("الملخص: ${src.readingSummary}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!src.literalQuote.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "«${src.literalQuote}»",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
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
fun ExportReadinessModule(
    project: ResearchProject,
    sections: List<DocumentSection>,
    sources: List<ResearchSource>,
    guideRules: List<UniversityGuideRule>,
    pendingNotesCount: Int
) {
    val totalWords = sections.sumOf { it.wordCount }
    val confirmedRules = guideRules.count { it.confirmedByResearcher }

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
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "جاهزية الإخراج النهائي (Word DOCX / PDF)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "المشروع: ${project.title}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• مقاطع المتن الجاهزة: ${sections.size} ($totalWords كلمة)\n" +
                            "• المصادر المسجلة: ${sources.size}\n" +
                            "• قواعد دليل الجامعة المؤكدة: $confirmedRules من أصل ${guideRules.size}\n" +
                            "• ملاحظات المشرف غير المكتملة: $pendingNotesCount",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "ملاحظة المرحلة التأسيسية: سيتم بناء محرك التصدير الحقيقي لملفات Word (.docx) بالهوامش السفلية الحقيقية والفهارس الآلية وملفات PDF وفحص ما بعد الإخراج في المرحلة التاسعة من خارطة البناء.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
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
