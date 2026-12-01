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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import com.example.domain.model.AcademicIssueType
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExtractedGuideRule
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.LanguageIssueType
import com.example.domain.model.LanguageReviewOutput
import com.example.domain.model.LanguageStyleReviewEngine
import com.example.domain.model.OutOfScopeNotice
import com.example.domain.model.OutlineLevel
import com.example.domain.model.OutlineNode
import com.example.domain.model.ResearchProject
import com.example.domain.model.ReviewDimension
import com.example.domain.model.ReviewScope
import com.example.domain.model.ReviewSession
import com.example.domain.model.ReviewSeverity
import com.example.domain.model.ReviewSuggestion
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.SourcePassage
import com.example.domain.model.SuggestionStatus
import com.example.domain.model.UniversityGuideRule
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
    onOpenEditor: () -> Unit,
    selectedDimension: ReviewDimension = ReviewDimension.LANGUAGE,
    academicReviewState: AiActionState<LanguageReviewOutput> = AiActionState.Idle,
    footnotes: List<FootnoteRecord> = emptyList(),
    passages: List<SourcePassage> = emptyList(),
    extractedGuideRules: List<ExtractedGuideRule> = emptyList(),
    legacyGuideRules: List<UniversityGuideRule> = emptyList(),
    onSelectDimension: (ReviewDimension) -> Unit = {},
    onRunMethodologyReview: (sectionId: String, scope: ReviewScope, useAiModel: Boolean) -> Unit = { _, _, _ -> },
    onRunScientificReview: (sectionId: String, scope: ReviewScope, useAiModel: Boolean) -> Unit = { _, _, _ -> },
    onRunTerminologyReview: (sectionId: String, scope: ReviewScope, useAiModel: Boolean) -> Unit = { _, _, _ -> },
    onRunStructuralReview: (scope: ReviewScope, targetSectionId: String?, useAiModel: Boolean) -> Unit = { _, _, _ -> },
    onRunGuideComplianceReview: (scope: ReviewScope, useAiModel: Boolean) -> Unit = { _, _ -> },
    onAcceptAdvisorySuggestion: (ReviewSuggestion, String?) -> Unit = { _, _ -> },
    onOpenFootnotes: () -> Unit = {},
    onOpenSources: () -> Unit = {},
    onOpenUniversityGuide: () -> Unit = {}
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
    var issueFilterKey by remember(selectedDimension) { mutableStateOf<String?>(null) }

    var pendingAcceptDialogSuggestion by remember { mutableStateOf<ReviewSuggestion?>(null) }
    var pendingEditDialogSuggestion by remember { mutableStateOf<ReviewSuggestion?>(null) }
    var editedDraftText by remember { mutableStateOf("") }

    val sectionsById = remember(sections, unsavedDrafts) {
        sections.associate { sec ->
            val currentText = unsavedDrafts[sec.id] ?: sec.content
            sec.id to sec.copy(content = currentText)
        }
    }
    val footnotesById = remember(footnotes) {
        footnotes.associateBy { it.resolvedFootnoteId() }
    }
    val passagesById = remember(passages) {
        passages.associateBy { it.resolvedPassageId() }
    }
    val extractedRulesById = remember(extractedGuideRules) {
        extractedGuideRules.associateBy { it.id }
    }
    val legacyRulesById = remember(legacyGuideRules) {
        legacyGuideRules.associateBy { it.id }
    }
    val outlineNodesById = remember(outlineNodes) {
        outlineNodes.associateBy { it.id }
    }

    val activeSection = selectedSectionId?.let { sectionsById[it] } ?: sections.firstOrNull()
    val paragraphsInSection = remember(activeSection?.id, activeSection?.content) {
        activeSection?.let { LanguageStyleReviewEngine.splitParagraphs(it.content) }.orEmpty()
    }
    val activeParagraph = paragraphsInSection.getOrNull(selectedParagraphIndex) ?: paragraphsInSection.firstOrNull()
    val sentencesInParagraph = remember(activeParagraph) {
        activeParagraph?.let { LanguageStyleReviewEngine.splitSentences(it) }.orEmpty()
    }

    val activeActionState = if (selectedDimension.isPartB) academicReviewState else reviewState

    // Mandatory Confirmation Dialog on Accept
    pendingAcceptDialogSuggestion?.let { sug ->
        val isPartB = sug.dimensionEnum().isPartB
        val targetSec = sectionsById[sug.targetRef.sectionId] ?: activeSection
        AlertDialog(
            onDismissRequest = { pendingAcceptDialogSuggestion = null },
            title = {
                Text(
                    if (isPartB) "توثيق اعتماد الملاحظة الاستشارية"
                    else "تأكيد اعتماد المقترح اللغوي"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "التصنيف: ${sug.resolvedIssueLabelAr()} (${sug.severityEnum().labelAr})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("الموضع / النص المرصود: «${sug.originalText}»", style = MaterialTheme.typography.bodySmall)
                    Text("التوصية المقترحة: «${sug.proposedText}»", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (isPartB) {
                            "تنبيه: هذا المقترح استشاري؛ لن يُعدَّل المتن أو الخطة أو الدليل تلقائياً، وسيُوثَّق قرارك في سجل القرارات العلمية (ai_logs) لتنفذ التعديل يدوياً متى شئت."
                        } else {
                            "تنبيه: عند التأكيد، سيُحدَّث المقطع في المتن مع حفظ النسخة السابقة تلقائياً في سجل الإصدارات."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isPartB) {
                            onAcceptAdvisorySuggestion(sug, null)
                        } else if (targetSec != null) {
                            onConfirmAcceptSuggestion(sug, targetSec)
                        }
                        pendingAcceptDialogSuggestion = null
                    },
                    enabled = isPartB || targetSec != null,
                    modifier = Modifier.testTag("confirm_accept_suggestion_btn")
                ) {
                    Text(if (isPartB) "تأكيد وتوثيق القرار" else "تأكيد وتطبيق في المتن")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAcceptDialogSuggestion = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Edit + Confirmation Dialog
    pendingEditDialogSuggestion?.let { sug ->
        val isPartB = sug.dimensionEnum().isPartB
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
                        text = if (isPartB) {
                            "ستُحفظ صياغتك المعدّلة في سجل القرارات (ai_logs) دون تعديل تلقائي للمتن أو الخطة أو المصطلحات."
                        } else {
                            "سيُحفظ هذا التعديل في المتن وتُسجَّل النسخة السابقة في سجل الإصدارات بصفة (تعديل بمقترح ذكي)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editedDraftText.isNotBlank()) {
                            if (isPartB) {
                                onAcceptAdvisorySuggestion(sug, editedDraftText)
                            } else if (targetSec != null) {
                                onConfirmEditSuggestion(sug, targetSec, editedDraftText)
                            }
                        }
                        pendingEditDialogSuggestion = null
                    },
                    enabled = editedDraftText.isNotBlank() && (isPartB || targetSec != null)
                ) {
                    Text(if (isPartB) "حفظ القرار المعدّل" else "حفظ وتطبيق الصياغة")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingEditDialogSuggestion = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    val dimensionSuggestions = remember(suggestions, selectedDimension) {
        suggestions.filter { it.dimensionEnum() == selectedDimension }
    }
    val filteredSuggestions = remember(dimensionSuggestions, issueFilterKey) {
        if (issueFilterKey == null) dimensionSuggestions
        else dimensionSuggestions.filter { it.issueType.equals(issueFilterKey, ignoreCase = true) }
    }
    val groupedByIssue = remember(filteredSuggestions) {
        filteredSuggestions.groupBy { it.issueType }
    }
    val dimensionSessions = remember(sessions, selectedDimension) {
        sessions.filter { sess ->
            val dim = sess.dimensionEnum()
            if (!selectedDimension.isPartB) !dim.isPartB else dim == selectedDimension
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 7-Dimension Tabs Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Spellcheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "منظومة المراجعة الأكاديمية الشاملة (الباب 8 — الجزء أ والجزء ب)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    ScrollableTabRow(
                        selectedTabIndex = ReviewDimension.entries.indexOf(selectedDimension),
                        edgePadding = 12.dp,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        ReviewDimension.entries.forEach { dim ->
                            val count = suggestions.count { it.dimensionEnum() == dim }
                            Tab(
                                selected = selectedDimension == dim,
                                onClick = { onSelectDimension(dim) },
                                text = {
                                    Text(
                                        text = if (count > 0) "${dim.labelAr} ($count)" else dim.labelAr,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("dimension_tab_${dim.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Active Dimension Controls Card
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
                    Text(
                        text = dimensionDescriptionAr(project, selectedDimension),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text("نطاق المراجعة المطلوب:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val availableScopes = when (selectedDimension) {
                            ReviewDimension.GUIDE_COMPLIANCE -> listOf(ReviewScope.FULL_RESEARCH, ReviewScope.SECTION)
                            ReviewDimension.STRUCTURE -> listOf(ReviewScope.FULL_RESEARCH, ReviewScope.CHAPTER, ReviewScope.SECTION)
                            else -> ReviewScope.entries
                        }
                        availableScopes.forEach { scope ->
                            FilterChip(
                                selected = selectedScope == scope,
                                onClick = { onSelectScope(scope) },
                                label = { Text(scope.labelAr) },
                                modifier = Modifier.testTag("scope_chip_${scope.name.lowercase()}")
                            )
                        }
                    }

                    if (sections.isEmpty() && selectedDimension != ReviewDimension.GUIDE_COMPLIANCE && selectedDimension != ReviewDimension.STRUCTURE) {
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
                        if (sections.isNotEmpty()) {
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
                                    if (!selectedDimension.isPartB && (selectedScope == ReviewScope.PARAGRAPH || selectedScope == ReviewScope.SENTENCE)) {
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
                                    if (!selectedDimension.isPartB && selectedScope == ReviewScope.SENTENCE && sentencesInParagraph.isNotEmpty()) {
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
                                        "سيُراجع المحرك جميع مقاطع الرسالة المكتوبة (${sections.size} مقطع) ضمن بُعد ${selectedDimension.labelAr}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Contextual summary strip for Part B dependencies
                        if (selectedDimension == ReviewDimension.SCIENCE) {
                            Text(
                                text = "السياق المرتبط: ${footnotes.size} هامشاً مسجلاً • ${passages.size} فقرة مصدرية مفهرسة للتحقق من العزو.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (selectedDimension == ReviewDimension.GUIDE_COMPLIANCE) {
                            val approvedCount = extractedGuideRules.count { it.approvalEnum() == RuleApprovalStatus.APPROVED } +
                                legacyGuideRules.count { it.confirmedByResearcher }
                            val totalCount = extractedGuideRules.size + legacyGuideRules.size
                            Text(
                                text = "قواعد دليل الجامعة: $approvedCount معتمدة من أصل $totalCount قاعدة (تُميَّز القواعد غير المعتمدة كتنبيه إرشادي فقط).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (useAiModel) "وضع المراجعة المعزز عبر Gemini" else "المحلل الأكاديمي المحلي (دون استدعاء الذكاء الاصطناعي)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "يُوثَّق مؤشر تدخل الذكاء الاصطناعي (aiInvoked) في سجل كل جلسة دون أي تعديل تلقائي للمتن.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = useAiModel,
                                onCheckedChange = { useAiModel = it }
                            )
                        }

                        val runSectionId = activeSection?.id.orEmpty()
                        Button(
                            onClick = {
                                when (selectedDimension) {
                                    ReviewDimension.LANGUAGE, ReviewDimension.STYLE -> onRunReview(
                                        selectedScope,
                                        selectedSectionId,
                                        selectedChapterId,
                                        selectedParagraphIndex,
                                        selectedSentenceIndex,
                                        useAiModel
                                    )
                                    ReviewDimension.METHODOLOGY -> onRunMethodologyReview(runSectionId, selectedScope, useAiModel)
                                    ReviewDimension.SCIENCE -> onRunScientificReview(runSectionId, selectedScope, useAiModel)
                                    ReviewDimension.TERMINOLOGY -> onRunTerminologyReview(runSectionId, selectedScope, useAiModel)
                                    ReviewDimension.STRUCTURE -> onRunStructuralReview(selectedScope, selectedSectionId, useAiModel)
                                    ReviewDimension.GUIDE_COMPLIANCE -> onRunGuideComplianceReview(selectedScope, useAiModel)
                                }
                            },
                            enabled = !isBusy && activeActionState !is AiActionState.Loading,
                            modifier = Modifier.fillMaxWidth().testTag(
                                if (selectedDimension.isPartB) "run_review_${selectedDimension.name.lowercase()}_btn"
                                else "run_language_review_btn"
                            )
                        ) {
                            if (activeActionState is AiActionState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري الفحص في بُعد ${selectedDimension.labelAr}...")
                            } else {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("بدء مراجعة ${selectedDimension.labelAr} (${selectedScope.labelAr})")
                            }
                        }
                    }

                    if (activeActionState is AiActionState.Error) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = activeActionState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // OUT_OF_SCOPE_FOR_8A Notices on Part A tabs
        if (!selectedDimension.isPartB && outOfScopeNotices.isNotEmpty()) {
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

        // Issue Type Filter Chips for current dimension
        if (dimensionSuggestions.isNotEmpty()) {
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
                            text = "تصفية نتائج ${selectedDimension.labelAr} (${dimensionSuggestions.size} ملاحظة):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = issueFilterKey == null,
                                onClick = { issueFilterKey = null },
                                label = { Text("الكل (${dimensionSuggestions.size})") }
                            )
                            if (!selectedDimension.isPartB) {
                                LanguageIssueType.entries.forEach { t ->
                                    val count = dimensionSuggestions.count { it.issueType == t.name }
                                    if (count > 0) {
                                        FilterChip(
                                            selected = issueFilterKey == t.name,
                                            onClick = { issueFilterKey = if (issueFilterKey == t.name) null else t.name },
                                            label = { Text("${t.labelAr} ($count)") }
                                        )
                                    }
                                }
                            } else {
                                AcademicIssueType.forDimension(selectedDimension).forEach { t ->
                                    val count = dimensionSuggestions.count { it.issueType == t.name }
                                    if (count > 0) {
                                        FilterChip(
                                            selected = issueFilterKey == t.name,
                                            onClick = { issueFilterKey = if (issueFilterKey == t.name) null else t.name },
                                            label = { Text("${t.labelAr} ($count)") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Suggestions grouped by issueType
        groupedByIssue.forEach { (issueKey, listForType) ->
            val headerSample = listForType.first()
            item(key = "hdr_${selectedDimension.name}_$issueKey") {
                Row(
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${headerSample.resolvedIssueLabelAr()} — ${headerSample.resolvedIssueGroupAr()}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${listForType.size} ملاحظة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(listForType, key = { it.resolvedSuggestionId() }) { sug ->
                LanguageSuggestionCard(
                    suggestion = sug,
                    sectionTitle = sectionsById[sug.targetRef.sectionId]?.title ?: "المشروع",
                    linkedFootnote = sug.linkedFootnoteId?.let { footnotesById[it] },
                    linkedPassage = sug.linkedPassageId?.let { passagesById[it] },
                    linkedGuideRuleTitle = sug.linkedGuideRuleId?.let { gid ->
                        extractedRulesById[gid]?.let { "${it.guideTitle} (ص ${it.sourcePage})" }
                            ?: legacyRulesById[gid]?.let { "${it.guideName} (ص ${it.pageNumber})" }
                    },
                    linkedOutlineTitle = sug.targetOutlineNodeId?.let { outlineNodesById[it]?.title },
                    isBusy = isBusy,
                    onRequestAccept = { pendingAcceptDialogSuggestion = sug },
                    onRequestEdit = {
                        editedDraftText = sug.researcherEditedText?.takeIf { it.isNotBlank() } ?: sug.proposedText
                        pendingEditDialogSuggestion = sug
                    },
                    onReject = { onRejectSuggestion(sug) },
                    onOpenFootnotes = onOpenFootnotes,
                    onOpenSources = onOpenSources,
                    onOpenUniversityGuide = onOpenUniversityGuide
                )
            }
        }

        // Session Audit History
        if (dimensionSessions.isNotEmpty()) {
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
                            Text(
                                text = "سجل جلسات المراجعة (${selectedDimension.labelAr})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider()
                        dimensionSessions.forEach { sess ->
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
                                            text = "البُعد: ${sess.dimensionEnum().labelAr} • النطاق: ${sess.scopeEnum().labelAr}",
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

private fun dimensionDescriptionAr(project: ResearchProject, dimension: ReviewDimension): String = when (dimension) {
    ReviewDimension.LANGUAGE ->
        LanguageStyleReviewEngine.disciplineRegisterSummaryAr(project.disciplineEnum()) +
            " • فحص النحو والصرف والإملاء والترقيم وبناء الجملة والوضوح والحشو."
    ReviewDimension.STYLE ->
        LanguageStyleReviewEngine.disciplineRegisterSummaryAr(project.disciplineEnum()) +
            " • فحص التكرار والانتقال وتماسك الفقرة والترجمة الحرفية والتراكيب الاصطناعية والأسلوب الآلي النمطي."
    ReviewDimension.METHODOLOGY ->
        "المراجعة المنهجية (الباب 8 §5، الباب 20 §4): فحص حضور المنهج المعلن (${project.primaryMethodology.ifBlank { "غير محدد" }}) والمناهج الثانوية دون مساس بمتن الباحث."
    ReviewDimension.SCIENCE ->
        "المراجعة العلمية والتوثيقية (الباب 20 §5): التحقق من سند الادعاءات، العزو إلى المقاطع المصدرية المفهرسة، التناقض الداخلي، الاستدلال الدائري، والتعميم غير المقيّد."
    ReviewDimension.TERMINOLOGY ->
        "المراجعة الاصطلاحية (الباب 5، الباب 8): مقارنة المصطلحات بقائمة المصطلحات المركزية في الهوية المنهجية والتخصص، وتقديم ملاحظات استشارية دون تبديل تلقائي."
    ReviewDimension.STRUCTURE ->
        "المراجعة الهيكلية (الباب 8): تقييم مطابقة العنوان للمضمون، توازن الأقسام، التسلسل المنطقي، الربط، والانحراف عن الخطة — استشاري دون تعديل الخطة."
    ReviewDimension.GUIDE_COMPLIANCE ->
        "مطابقة دليل الجامعة: التحقق من الأقسام الإلزامية، حدود الصفحات، تنسيق العناوين والهوامش والمراجع وفق القواعد المعتمدة فقط."
}

@Composable
private fun LanguageSuggestionCard(
    suggestion: ReviewSuggestion,
    sectionTitle: String,
    linkedFootnote: FootnoteRecord?,
    linkedPassage: SourcePassage?,
    linkedGuideRuleTitle: String?,
    linkedOutlineTitle: String?,
    isBusy: Boolean,
    onRequestAccept: () -> Unit,
    onRequestEdit: () -> Unit,
    onReject: () -> Unit,
    onOpenFootnotes: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenUniversityGuide: () -> Unit
) {
    val status = suggestion.statusEnum()
    val severity = suggestion.severityEnum()
    val severityColor = when (severity) {
        ReviewSeverity.MAJOR -> MaterialTheme.colorScheme.error
        ReviewSeverity.MODERATE -> MaterialTheme.colorScheme.tertiary
        ReviewSeverity.MINOR -> MaterialTheme.colorScheme.secondary
    }
    val isInformationalNotice = suggestion.isGuideRuleUnverifiedNotice() || suggestion.isUnverifiedSourceNotice()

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
                            text = suggestion.resolvedIssueLabelAr(),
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

            if (isInformationalNotice) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تنبيه إرشادي غير متحقق منه — لا يُعدّ مخالفة مثبتة.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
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
                    Text(
                        text = if (suggestion.dimensionEnum().isPartB) "الموضع / النص المرصود:" else "النص الأصلي:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(suggestion.originalText, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = if (suggestion.dimensionEnum().isPartB) "التوصية الأكاديمية:" else "الصياغة المقترحة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = suggestion.researcherEditedText?.takeIf { it.isNotBlank() } ?: suggestion.proposedText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Traceable links to Footnotes, Passages, Guide Rules, and Outline Nodes
            if (linkedFootnote != null || linkedPassage != null || linkedGuideRuleTitle != null || linkedOutlineTitle != null ||
                !suggestion.linkedFootnoteId.isNullOrBlank() || !suggestion.linkedPassageId.isNullOrBlank() || !suggestion.linkedGuideRuleId.isNullOrBlank()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("الإحالات والروابط التوثيقية:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                        if (linkedFootnote != null || !suggestion.linkedFootnoteId.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "الهامش: ${linkedFootnote?.footnoteText?.take(80) ?: suggestion.linkedFootnoteId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenFootnotes) { Text("عرض الهامش") }
                            }
                        }
                        if (linkedPassage != null || !suggestion.linkedPassageId.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (linkedPassage != null) {
                                        "المقطع المصدري: ${linkedPassage.documentTitle} (ص ${linkedPassage.pageNumber})"
                                    } else {
                                        "معرّف المقطع المصدري: ${suggestion.linkedPassageId}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenSources) { Text("عرض المصادر") }
                            }
                        }
                        if (linkedGuideRuleTitle != null || !suggestion.linkedGuideRuleId.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "قاعدة الدليل: ${linkedGuideRuleTitle ?: suggestion.linkedGuideRuleId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenUniversityGuide) { Text("عرض الدليل") }
                            }
                        }
                        if (linkedOutlineTitle != null) {
                            Text(
                                text = "عنصر الخطة المرتبط: $linkedOutlineTitle",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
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
                        Text(if (suggestion.dimensionEnum().isPartB) "اعتماد وتوثيق" else "اعتماد")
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
