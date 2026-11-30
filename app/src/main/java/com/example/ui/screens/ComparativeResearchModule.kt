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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Translate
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
import androidx.compose.ui.unit.dp
import com.example.data.ai.IslamicAnalysisResult
import com.example.data.ai.LegalAnalysisResult
import com.example.domain.model.ComparativeAnalysisOutput
import com.example.domain.model.ComparativeAnalysisSession
import com.example.domain.model.ComparativeOrchestrationReadiness
import com.example.domain.model.ComparativePoint
import com.example.domain.model.ComparativeResearchEngine
import com.example.domain.model.IslamicAnalysisSession
import com.example.domain.model.LegalAnalysisSession
import com.example.domain.model.LegalTemporalStatus
import com.example.domain.model.ResearchProject
import com.example.ui.state.AiActionState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComparativeResearchModule(
    project: ResearchProject,
    legalAnalysesHistory: List<LegalAnalysisSession>,
    islamicAnalysesHistory: List<IslamicAnalysisSession>,
    selectedLegalSession: LegalAnalysisSession?,
    selectedIslamicSession: IslamicAnalysisSession?,
    readiness: ComparativeOrchestrationReadiness,
    legalAnalysisState: AiActionState<LegalAnalysisResult>,
    islamicAnalysisState: AiActionState<IslamicAnalysisResult>,
    comparativeAnalysisState: AiActionState<ComparativeAnalysisOutput>,
    comparativeHistory: List<ComparativeAnalysisSession>,
    isBusy: Boolean,
    onBindLegalSession: (LegalAnalysisSession?) -> Unit,
    onBindIslamicSession: (IslamicAnalysisSession?) -> Unit,
    onRunLegalSubAnalysis: (String) -> Unit,
    onRunIslamicSubAnalysis: (String) -> Unit,
    onRunComparativeAnalysis: (String) -> Unit,
    onUpdateConclusion: (String, String) -> Unit,
    onDeleteComparativeSession: (String) -> Unit,
    onOpenTunisianLawModule: () -> Unit,
    onOpenIslamicModule: () -> Unit
) {
    var comparativeQuestion by remember(project.id) { mutableStateOf(project.initialProblematic) }
    var legalSubQuestion by remember(selectedLegalSession?.resolvedAnalysisId()) {
        mutableStateOf(selectedLegalSession?.legalQuestion ?: "")
    }
    var islamicSubQuestion by remember(selectedIslamicSession?.resolvedAnalysisId()) {
        mutableStateOf(selectedIslamicSession?.researchQuestion ?: "")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("comparative_research_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Header Banner explaining third-layer orchestration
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
                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                            contentDescription = "البحث المقارن",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "منسّق البحث المقارن: القانون التونسي والعلوم الإسلامية (الباب 16)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(
                        text = "طبقة تنسيق ثالثة مستقلّة عن المحركين: يفوض الشق القانوني إلى محرك القانون التونسي (هرمية المصادر والتحقق الزمني)، والشق الشرعي إلى محرك العلوم الإسلامية (فصل المذاهب والمتون والشروح)، ولا يبدأ التركيب المقارن إلا بعد اكتمال التحليلين.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = ComparativeResearchEngine.ANTI_PROJECTION_NOTICE,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // 2. Step 1: Question Framing
        item {
            Card(
                modifier = Modifier
                    .widthIn(max = 920.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "أولاً: صياغة المسألة المقارنة وتوزيع الأسئلة الفرعية",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = comparativeQuestion,
                        onValueChange = { comparativeQuestion = it },
                        label = { Text("الإشكالية المقارنة الجامعة") },
                        placeholder = { Text("مثال: مدى حجية التوقيع الإلكتروني في القانون التونسي مقارنة بالفقه المالكي...") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("comparative_question_input")
                    )
                    OutlinedTextField(
                        value = legalSubQuestion,
                        onValueChange = { legalSubQuestion = it },
                        label = { Text("السؤال الفرعي لمحرك القانون التونسي") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("comparative_legal_subquestion_input")
                    )
                    OutlinedTextField(
                        value = islamicSubQuestion,
                        onValueChange = { islamicSubQuestion = it },
                        label = { Text("السؤال الفرعي لمحرك العلوم الإسلامية") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("comparative_islamic_subquestion_input")
                    )
                }
            }
        }

        // 3. Step 2A: Independent Legal Engine Delegation
        item {
            LegalDelegationCard(
                legalSubQuestion = legalSubQuestion,
                selectedLegalSession = selectedLegalSession,
                legalHistory = legalAnalysesHistory,
                legalAnalysisState = legalAnalysisState,
                onSelectSession = onBindLegalSession,
                onRunSubAnalysis = { onRunLegalSubAnalysis(legalSubQuestion) },
                onOpenLegalModule = onOpenTunisianLawModule
            )
        }

        // 4. Step 2B: Independent Islamic Engine Delegation
        item {
            IslamicDelegationCard(
                islamicSubQuestion = islamicSubQuestion,
                selectedIslamicSession = selectedIslamicSession,
                islamicHistory = islamicAnalysesHistory,
                islamicAnalysisState = islamicAnalysisState,
                onSelectSession = onBindIslamicSession,
                onRunSubAnalysis = { onRunIslamicSubAnalysis(islamicSubQuestion) },
                onOpenIslamicModule = onOpenIslamicModule
            )
        }

        // 5. Step 3: Gated Comparative Synthesis
        item {
            ComparativeSynthesisSection(
                comparativeQuestion = comparativeQuestion,
                readiness = readiness,
                comparativeAnalysisState = comparativeAnalysisState,
                onRunComparative = { onRunComparativeAnalysis(comparativeQuestion) }
            )
        }

        // 6. Saved Comparative Analyses & Researcher Conclusions
        if (comparativeHistory.isNotEmpty()) {
            item {
                Text(
                    text = "سجل جلسات البحث المقارن (${comparativeHistory.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .widthIn(max = 920.dp)
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }
            items(comparativeHistory, key = { it.resolvedComparisonId().ifBlank { it.comparativeQuestion } }) { session ->
                ComparativeHistoryCard(
                    session = session,
                    isBusy = isBusy,
                    onSaveConclusion = { text ->
                        val cid = session.resolvedComparisonId()
                        if (cid.isNotBlank()) onUpdateConclusion(cid, text)
                    },
                    onDelete = {
                        val cid = session.resolvedComparisonId()
                        if (cid.isNotBlank()) onDeleteComparativeSession(cid)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LegalDelegationCard(
    legalSubQuestion: String,
    selectedLegalSession: LegalAnalysisSession?,
    legalHistory: List<LegalAnalysisSession>,
    legalAnalysisState: AiActionState<LegalAnalysisResult>,
    onSelectSession: (LegalAnalysisSession?) -> Unit,
    onRunSubAnalysis: () -> Unit,
    onOpenLegalModule: () -> Unit
) {
    val isReady = selectedLegalSession != null && selectedLegalSession.resolvedAnalysisId().isNotBlank()
    Card(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
            .testTag("comparative_legal_delegation_card"),
        border = BorderStroke(
            width = 1.dp,
            color = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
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
                Icon(Icons.Default.Gavel, contentDescription = "محرك القانون التونسي")
                Text(
                    text = "ثانياً (أ): التفويض المستقل إلى محرك القانون التونسي",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (isReady) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "المحور القانوني جاهز",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (legalHistory.isNotEmpty()) {
                Text(
                    text = "أو اختر جلسة تحليل قانوني محفوظة:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    legalHistory.take(6).forEach { item ->
                        val selected = selectedLegalSession?.resolvedAnalysisId() == item.resolvedAnalysisId()
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSession(if (selected) null else item) },
                            label = { Text(item.legalQuestion.take(36)) },
                            modifier = Modifier.testTag("bind_legal_session_${item.resolvedAnalysisId()}")
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onRunSubAnalysis,
                    enabled = legalSubQuestion.isNotBlank() && legalAnalysisState !is AiActionState.Loading,
                    modifier = Modifier.testTag("comparative_run_legal_subanalysis_button")
                ) {
                    if (legalAnalysisState is AiActionState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("تشغيل محرك القانون التونسي")
                }
                OutlinedButton(
                    onClick = onOpenLegalModule,
                    modifier = Modifier.testTag("comparative_open_legal_module_button")
                ) {
                    Text("فتح وحدة القانون التونسي")
                }
            }

            if (legalAnalysisState is AiActionState.Error) {
                Text(
                    text = legalAnalysisState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (selectedLegalSession != null) {
                val unknownTemporalCount = selectedLegalSession.appliedSources.count {
                    it.temporalStatusEnum() == LegalTemporalStatus.UNKNOWN
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "الجلسة المعتمدة (${selectedLegalSession.resolvedAnalysisId()}): ${selectedLegalSession.legalQuestion}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "مصادر مطبقة: ${selectedLegalSession.appliedSources.size} • تقارير قانونية: ${selectedLegalSession.claims.size} • بحالة زمنية UNKNOWN: $unknownTemporalCount",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslamicDelegationCard(
    islamicSubQuestion: String,
    selectedIslamicSession: IslamicAnalysisSession?,
    islamicHistory: List<IslamicAnalysisSession>,
    islamicAnalysisState: AiActionState<IslamicAnalysisResult>,
    onSelectSession: (IslamicAnalysisSession?) -> Unit,
    onRunSubAnalysis: () -> Unit,
    onOpenIslamicModule: () -> Unit
) {
    val isReady = selectedIslamicSession != null && selectedIslamicSession.resolvedAnalysisId().isNotBlank()
    Card(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
            .testTag("comparative_islamic_delegation_card"),
        border = BorderStroke(
            width = 1.dp,
            color = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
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
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "محرك العلوم الإسلامية")
                Text(
                    text = "ثانياً (ب): التفويض المستقل إلى محرك العلوم الإسلامية",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (isReady) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "المحور الشرعي جاهز",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (islamicHistory.isNotEmpty()) {
                Text(
                    text = "أو اختر جلسة تحليل شرعي محفوظة:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    islamicHistory.take(6).forEach { item ->
                        val selected = selectedIslamicSession?.resolvedAnalysisId() == item.resolvedAnalysisId()
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSession(if (selected) null else item) },
                            label = { Text(item.researchQuestion.take(36)) },
                            modifier = Modifier.testTag("bind_islamic_session_${item.resolvedAnalysisId()}")
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onRunSubAnalysis,
                    enabled = islamicSubQuestion.isNotBlank() && islamicAnalysisState !is AiActionState.Loading,
                    modifier = Modifier.testTag("comparative_run_islamic_subanalysis_button")
                ) {
                    if (islamicAnalysisState is AiActionState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("تشغيل محرك العلوم الإسلامية")
                }
                OutlinedButton(
                    onClick = onOpenIslamicModule,
                    modifier = Modifier.testTag("comparative_open_islamic_module_button")
                ) {
                    Text("فتح وحدة العلوم الإسلامية")
                }
            }

            if (islamicAnalysisState is AiActionState.Error) {
                Text(
                    text = islamicAnalysisState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (selectedIslamicSession != null) {
                val pageFlagCount = selectedIslamicSession.appliedSources.count { it.pageVerificationRequired }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "الجلسة المعتمدة (${selectedIslamicSession.resolvedAnalysisId()}): ${selectedIslamicSession.researchQuestion}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "مصادر مطبقة: ${selectedIslamicSession.appliedSources.size} • أقوال مذاهب: ${selectedIslamicSession.madhhabPositions.size} • مواضع خلاف: ${selectedIslamicSession.disagreements.size} • تنبيهات ترقيم: $pageFlagCount",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparativeSynthesisSection(
    comparativeQuestion: String,
    readiness: ComparativeOrchestrationReadiness,
    comparativeAnalysisState: AiActionState<ComparativeAnalysisOutput>,
    onRunComparative: () -> Unit
) {
    Card(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "ثالثاً: التركيب المقارن المقيّد بمخرجات المحركين",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (!readiness.ready) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("comparative_blocked_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "تنبيه اكتمال المحورين",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = readiness.reasonAr ?: ComparativeResearchEngine.BOTH_SIDES_REQUIRED_MESSAGE,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Button(
                onClick = onRunComparative,
                enabled = readiness.ready &&
                    comparativeQuestion.isNotBlank() &&
                    comparativeAnalysisState !is AiActionState.Loading,
                modifier = Modifier.testTag("run_comparative_analysis_button")
            ) {
                if (comparativeAnalysisState is AiActionState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("توليد التركيب المقارن المنسّق")
            }

            when (comparativeAnalysisState) {
                is AiActionState.Error -> {
                    Text(
                        text = comparativeAnalysisState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                is AiActionState.Success -> {
                    ComparativeOutputView(output = comparativeAnalysisState.data)
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun ComparativeOutputView(output: ComparativeAnalysisOutput) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Methodological Warnings
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("comparative_warnings_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "التحفظات المنهجية والزمنية والتوثيقية",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                output.methodologicalWarnings.forEach { warn ->
                    Text(
                        text = "• $warn",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Terminology Mappings (Anti-Projection)
        if (output.terminologyMappings.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("comparative_terminology_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Translate, contentDescription = "مقابلة المصطلحات", modifier = Modifier.size(18.dp))
                        Text(
                            text = "مقابلة المصطلحات ومنع الإسقاط الاصطلاحي",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    output.terminologyMappings.forEach { m ->
                        Text(
                            text = "${m.legalTerm}  ⟷  ${m.islamicTerm}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = m.scopeDifference,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "تنبيه: ${m.projectionWarning}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        HorizontalDivider()
                    }
                }
            }
        }

        // Points of Agreement
        if (output.pointsOfAgreement.isNotEmpty()) {
            PointsGroupCard(
                title = "أوجه الاتفاق والتقارب (${output.pointsOfAgreement.size})",
                points = output.pointsOfAgreement,
                tag = "comparative_agreements_card"
            )
        }

        // Points of Difference
        if (output.pointsOfDifference.isNotEmpty()) {
            PointsGroupCard(
                title = "أوجه الاختلاف وعلل التباين (${output.pointsOfDifference.size})",
                points = output.pointsOfDifference,
                tag = "comparative_differences_card"
            )
        }

        // Synthesis Narrative
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("comparative_synthesis_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "التركيب المقارن (مرجع استرشادي للباحث)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = output.comparativeSynthesis,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun PointsGroupCard(
    title: String,
    points: List<ComparativePoint>,
    tag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            points.forEach { pt ->
                Text(
                    text = pt.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "القانون التونسي: ${pt.legalPositionSummary}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "الفقه والعلوم الإسلامية: ${pt.islamicPositionSummary}",
                    style = MaterialTheme.typography.bodySmall
                )
                pt.divergenceCause?.let { cause ->
                    Text(
                        text = "علة الاختلاف: $cause",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "مقاطع القانون: ${pt.legalPassageIds.joinToString("، ").ifBlank { "—" }} | مقاطع الفقه: ${pt.islamicPassageIds.joinToString("، ").ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun ComparativeHistoryCard(
    session: ComparativeAnalysisSession,
    isBusy: Boolean,
    onSaveConclusion: (String) -> Unit,
    onDelete: () -> Unit
) {
    val cid = session.resolvedComparisonId()
    var conclusionDraft by remember(cid, session.researcherConclusion) {
        mutableStateOf(session.researcherConclusion.orEmpty())
    }

    Card(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxWidth()
            .testTag("comparative_history_item_$cid")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.comparativeQuestion,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "تحليل قانوني: ${session.legalAnalysisId} | تحليل شرعي: ${session.islamicAnalysisId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_comparative_session_$cid")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "حذف الجلسة المقارنة")
                }
            }

            if (session.comparativeSynthesis.isNotBlank()) {
                Text(
                    text = session.comparativeSynthesis,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedTextField(
                value = conclusionDraft,
                onValueChange = { conclusionDraft = it },
                label = { Text("خلاصة الباحث المقارنة وترجيحه العلمي") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("comparative_conclusion_input_$cid")
            )
            OutlinedButton(
                onClick = { onSaveConclusion(conclusionDraft) },
                enabled = !isBusy,
                modifier = Modifier.testTag("comparative_save_conclusion_button_$cid")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("حفظ خلاصة الباحث")
            }
        }
    }
}
