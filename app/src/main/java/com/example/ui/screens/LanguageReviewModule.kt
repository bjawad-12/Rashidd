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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DocumentSection
import com.example.domain.model.LanguageIssueType
import com.example.domain.model.LanguageReviewOutput
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.OutOfScopeNotice
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchProject
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSession
import com.example.domain.model.ReviewSeverity
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.SuggestionStatus
import com.example.ui.state.AiActionState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageReviewModule(
    project: ResearchProject,
    sections: List<DocumentSection>,
    outlineNodes: List<OutlineNode>,
    unsavedDrafts: Map<String, String>,
    selectedScope: ReviewScope,
    suggestions: List<ReviewSuggestion>,
    sessions: List<ReviewSession>,
    outOfScopeNotices: List<OutOfScopeNotice>,
    reviewState: AiActionState<LanguageReviewOutput>,
    isBusy: Boolean,
    onSelectScope: (ReviewScope) -> Unit,
    onRunReview: (
        scope: ReviewScope,
        targetSectionId: String?,
        targetChapterNodeId: String?,
        paragraphIndex: Int,
        sentenceIndex: Int,
        useAiModel: Boolean
    ) -> Unit,
    onConfirmAcceptSuggestion: (ReviewSuggestion, DocumentSection) -> Unit,
    onConfirmEditSuggestion: (ReviewSuggestion, DocumentSection, String) -> Unit,
    onRejectSuggestion: (ReviewSuggestion) -> Unit,
    onCompleteSession: (ReviewSession) -> Unit,
    onOpenEditor: () -> Unit
) {
    var selectedSectionId by remember(sections) {
        mutableStateOf(sections.firstOrNull()?.id)
    }
    val chapters = remember(outlineNodes) {
        outlineNodes.filter { it.levelEnum() == OutlineLevel.CHAPTER }
    }
    var selectedChapterId by remember(chapters) {
        mutableStateOf(chapters.firstOrNull()?.id)
    }
    var selectedParagraphIndex by remember { mutableIntStateOf(0) }
    var selectedSentenceIndex by remember { mutableIntStateOf(0) }
    var useAiModel by remember { mutableStateOf(false) }
    var issueFilter by remember { mutableStateOf<LanguageIssueType?>(null) }

    var pendingAcceptDialogSuggestion by remember { mutableStateOf<ReviewSuggestion?>(null) }
    var pendingEditDialogSuggestion by remember { mutableStateOf<ReviewSuggestion?>(null) }
    var editedDraftText by remember { mutableStateOf("") }

    val sectionsById = remember(sections, unsavedDrafts) {
        sections.associate { sec ->
            val currentText = unsavedDrafts[sec.id] ?: sec.content
            sec.id to sec.copy(content = currentText)
        }
    }

    val activeSection = selectedSectionId?.let { sectionsById[it] } ?: sections.firstOrNull()
    val paragraphsInSection = remember(activeSection?.id, activeSection?.content) {
        activeSection?.let { LanguageStyleReviewEngine.splitParagraphs(it.content) }.orEmpty()
    }
    val activeParagraph = paragraphsInSection.getOrNull(selectedParagraphIndex) ?: paragraphsInSection.firstOrNull()
    val sentencesInParagraph = remember(activeParagraph) {
        activeParagraph?.let { LanguageStyleReviewEngine.splitSentences(it) }.orEmpty()
    }

    // Mandatory Confirmation Dialog before mutating manuscript on Accept
    pendingAcceptDialogSuggestion?.let { sug ->
        val targetSec = sectionsById[sug.targetRef.sectionId] ?: activeSection
        AlertDialog(
            onDismissRequest = { pendingAcceptDialogSuggestion = null },
            title = { Text("تأكيد اعتماد المقترح اللغوي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "التصنيف: ${sug.issueTypeEnum().labelAr} (${sug.severityEnum().labelAr})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("النص الأصلي: «${sug.originalText}»", style = MaterialTheme.typography.bodySmall)
                    Text("الصياغة المقترحة: «${sug.proposedText}»", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "تنبيه: عند التأكيد، سيُحدَّث المقطع في المتن مع حفظ النسخة السابقة تلقائياً في سجل الإصدارات.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (targetSec != null) {
                            onConfirmAcceptSuggestion(sug, targetSec)
                        }
                        pendingAcceptDialogSuggestion = null
                    },
                    enabled = targetSec != null,
                    modifier = Modifier.testTag("confirm_accept_suggestion_btn")
                ) {
                    Text("تأكيد وتطبيق في المتن")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAcceptDialogSuggestion = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Edit + Confirmation Dialog before mutating manuscript
    pendingEditDialogSuggestion?.let { sug ->
        val targetSec = sectionsById[sug.targetRef.sectionId] ?: activeSection
        AlertDialog(
            onDismissRequest = { pendingEditDialogSuggestion = null },
            title = { Text("تعديل المقترح قبل اعتماده") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("النص الأصلي: «${sug.originalText}»", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = editedDraftText,
                        onValueChange = { editedDraftText = it },
                        label = { Text("صياغة الباحث المعتمدة") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "سيُحفظ هذا التعديل في المتن وتُسجَّل النسخة السابقة في سجل الإصدارات بصفة (تعديل بمقترح ذكي).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (targetSec != null && editedDraftText.isNotBlank()) {
                            onConfirmEditSuggestion(sug, targetSec, editedDraftText)
                        }
                        pendingEditDialogSuggestion = null
                    },
                    enabled = targetSec != null && editedDraftText.isNotBlank()
                ) {
                    Text("حفظ وتطبيق الصياغة")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingEditDialogSuggestion = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    val filteredSuggestions = remember(suggestions, issueFilter) {
        if (issueFilter == null) suggestions
        else suggestions.filter { it.issueTypeEnum() == issueFilter }
    }
    val groupedByIssue = remember(filteredSuggestions) {
        filteredSuggestions.groupBy { it.issueTypeEnum() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header & Controls Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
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
                            imageVector = Icons.Default.Spellcheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "المراجعة الأكاديمية: اللغة والأسلوب (الباب 8 — الجزء أ)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = LanguageStyleReviewEngine.disciplineRegisterSummaryAr(project.disciplineEnum()) +
                            " • نطاق التحليل يشمل النحو، الصرف، الإملاء، الترقيم، بناء الجملة، الوضوح، الحشو، التكرار، الانتقال، التماسك، الترجمة الحرفية، التركيب الاصطناعي، والأسلوب الآلي النمطي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text("نطاق المراجعة المطلوب:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReviewScope.entries.forEach { scope ->
                            FilterChip(
                                selected = selectedScope == scope,
                                onClick = { onSelectScope(scope) },
                                label = { Text(scope.labelAr) },
                                modifier = Modifier.testTag("scope_chip_${scope.name.lowercase()}")
                            )
                        }
                    }

                    if (sections.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("لا توجد مقاطع مكتوبة في المتن بعد.", style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(onClick = onOpenEditor) {
                                    Text("فتح محرر المتن")
                                }
                            }
                        }
                    } else {
                        when (selectedScope) {
                            ReviewScope.SENTENCE, ReviewScope.PARAGRAPH, ReviewScope.SECTION -> {
                                Text("المبحث / المقطع المستهدف:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    sections.forEach { sec ->
                                        FilterChip(
                                            selected = selectedSectionId == sec.id,
                                            onClick = {
                                                selectedSectionId = sec.id
                                                selectedParagraphIndex = 0
                                                selectedSentenceIndex = 0
                                            },
                                            label = { Text(sec.title) }
                                        )
                                    }
                                }
                                if (selectedScope == ReviewScope.PARAGRAPH || selectedScope == ReviewScope.SENTENCE) {
                                    if (paragraphsInSection.isNotEmpty()) {
                                        Text("الفقرة:", style = MaterialTheme.typography.labelMedium)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            paragraphsInSection.forEach { p ->
                                                FilterChip(
                                                    selected = selectedParagraphIndex == p.paragraphIndex,
                                                    onClick = {
                                                        selectedParagraphIndex = p.paragraphIndex
                                                        selectedSentenceIndex = 0
                                                    },
                                                    label = { Text("فقرة ${p.paragraphIndex + 1}") }
                                                )
                                            }
                                        }
                                    }
                                }
                                if (selectedScope == ReviewScope.SENTENCE && sentencesInParagraph.isNotEmpty()) {
                                    Text("الجملة:", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        sentencesInParagraph.forEach { s ->
                                            FilterChip(
                                                selected = selectedSentenceIndex == s.sentenceIndex,
                                                onClick = { selectedSentenceIndex = s.sentenceIndex },
                                                label = { Text("جملة ${s.sentenceIndex + 1}: ${s.text.take(24)}…") }
                                            )
                                        }
                                    }
                                }
                            }
                            ReviewScope.CHAPTER -> {
                                if (chapters.isNotEmpty()) {
                                    Text("الفصل المستهدف من الخطة:", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        chapters.forEach { ch ->
                                            FilterChip(
                                                selected = selectedChapterId == ch.id,
                                                onClick = { selectedChapterId = ch.id },
                                                label = { Text(ch.title) }
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        "لم تُعرّف فصول في الخطة العلمية بعد؛ ستُراجع المقاطع المكتوبة مترابطة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            ReviewScope.FULL_RESEARCH -> {
                                Text(
                                    "سيُراجع المحرك جميع مقاطع الرسالة المكتوبة (${sections.size} مقطع) مع فحص التكرار والربط عبر المباحث.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (useAiModel) "وضع المراجعة المعزز عبر Gemini" else "المحلل اللغوي المحلي (دون استدعاء الذكاء الاصطناعي)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "يُوثَّق مؤشر تدخل الذكاء الاصطناعي (aiInvoked) في سجل كل جلسة بشفافية تامة.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = useAiModel,
                                onCheckedChange = { useAiModel = it }
                            )
                        }

                        Button(
                            onClick = {
                                onRunReview(
                                    selectedScope,
                                    selectedSectionId,
                                    selectedChapterId,
                                    selectedParagraphIndex,
                                    selectedSentenceIndex,
                                    useAiModel
                                )
                            },
                            enabled = !isBusy && reviewState !is AiActionState.Loading,
                            modifier = Modifier.fillMaxWidth().testTag("run_language_review_btn")
                        ) {
                            if (reviewState is AiActionState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري الفحص اللغوي والأسلوبي...")
                            } else {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("بدء المراجعة اللغوية والأسلوبية (${selectedScope.labelAr})")
                            }
                        }
                    }

                    if (reviewState is AiActionState.Error) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = reviewState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // OUT_OF_SCOPE_FOR_8A Notices (Part B boundary guard)
        if (outOfScopeNotices.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Text(
                                text = "تنبيه حدود النطاق (${LanguageStyleReviewEngine.OUT_OF_SCOPE_FOR_8A})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        outOfScopeNotices.forEach { notice ->
                            Text(
                                text = "• ${notice.categoryAr}: ${notice.reasonAr}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Issue Type Filter Chips
        if (suggestions.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "تصفية المقترحات حسب البُعد اللغوي (${suggestions.size} مقترح):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = issueFilter == null,
                                onClick = { issueFilter = null },
                                label = { Text("الكل (${suggestions.size})") }
                            )
                            LanguageIssueType.entries.forEach { t ->
                                val count = suggestions.count { it.issueTypeEnum() == t }
                                if (count > 0) {
                                    FilterChip(
                                        selected = issueFilter == t,
                                        onClick = { issueFilter = if (issueFilter == t) null else t },
                                        label = { Text("${t.labelAr} ($count)") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Suggestions grouped by issueType
        groupedByIssue.forEach { (issueType, listForType) ->
            item(key = "hdr_${issueType.name}") {
                Row(
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${issueType.labelAr} — ${issueType.groupAr}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${listForType.size} مقترح",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(listForType, key = { it.resolvedSuggestionId() }) { sug ->
                LanguageSuggestionCard(
                    suggestion = sug,
                    sectionTitle = sectionsById[sug.targetRef.sectionId]?.title ?: "المتن",
                    isBusy = isBusy,
                    onRequestAccept = { pendingAcceptDialogSuggestion = sug },
                    onRequestEdit = {
                        editedDraftText = sug.researcherEditedText?.takeIf { it.isNotBlank() } ?: sug.proposedText
                        pendingEditDialogSuggestion = sug
                    },
                    onReject = { onRejectSuggestion(sug) }
                )
            }
        }

        // Session Audit History
        if (sessions.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("سجل جلسات المراجعة اللغوية والأسلوبية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider()
                        sessions.forEach { sess ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "النطاق: ${sess.scopeEnum().labelAr} • اللغة: ${sess.language}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (sess.aiInvoked) "الذكاء الاصطناعي (Gemini)" else "فحص محلي",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "المولّدة: ${sess.suggestionsGenerated} • المعتمدة: ${sess.suggestionsAccepted} • المرفوضة: ${sess.suggestionsRejected}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (sess.isCompleted()) "جلسة مكتملة وموثّقة (غير قابلة للتعديل)" else "جلسة مفتوحة للمراجعة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!sess.isCompleted()) {
                                            OutlinedButton(
                                                onClick = { onCompleteSession(sess) },
                                                enabled = !isBusy
                                            ) {
                                                Text("توثيق وإغلاق الجلسة")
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
    }
}

@Composable
private fun LanguageSuggestionCard(
    suggestion: ReviewSuggestion,
    sectionTitle: String,
    isBusy: Boolean,
    onRequestAccept: () -> Unit,
    onRequestEdit: () -> Unit,
    onReject: () -> Unit
) {
    val status = suggestion.statusEnum()
    val severity = suggestion.severityEnum()
    val severityColor = when (severity) {
        ReviewSeverity.MAJOR -> MaterialTheme.colorScheme.error
        ReviewSeverity.MODERATE -> MaterialTheme.colorScheme.tertiary
        ReviewSeverity.MINOR -> MaterialTheme.colorScheme.secondary
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
            .testTag("suggestion_card_${suggestion.resolvedSuggestionId()}")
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = suggestion.issueTypeEnum().labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = severityColor.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = severity.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = severityColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = status.labelAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "الموضع: $sectionTitle • فقرة ${suggestion.targetRef.paragraphIndex + 1} (${suggestion.passageId})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("النص الأصلي:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    Text(suggestion.originalText, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("الصياغة المقترحة:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = suggestion.researcherEditedText?.takeIf { it.isNotBlank() } ?: suggestion.proposedText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = "التعليل: ${suggestion.explanation}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (status == SuggestionStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRequestAccept,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).testTag("accept_suggestion_${suggestion.resolvedSuggestionId()}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("اعتماد")
                    }
                    OutlinedButton(
                        onClick = onRequestEdit,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تعديل")
                    }
                    TextButton(
                        onClick = onReject,
                        enabled = !isBusy
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("رفض")
                    }
                }
            }
        }
    }
}
