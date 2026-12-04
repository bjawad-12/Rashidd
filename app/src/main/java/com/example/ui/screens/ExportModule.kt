package com.example.ui.screens

import android.os.Environment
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DocumentSection
import com.example.domain.model.ExportFormat
import com.example.domain.model.ExportFormattingConfig
import com.example.domain.model.ExportRecord
import com.example.domain.model.ExportResult
import com.example.domain.model.ExportStatus
import com.example.domain.model.FootnoteRecord
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearchSource
import com.example.domain.model.UniversityGuideRule
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportReadinessModule(
    project: ResearchProject,
    sections: List<DocumentSection>,
    sources: List<ResearchSource>,
    footnotes: List<FootnoteRecord> = emptyList(),
    guideRules: List<UniversityGuideRule>,
    pendingNotesCount: Int,
    formattingConfig: ExportFormattingConfig = ExportFormattingConfig(),
    exportHistory: List<ExportRecord> = emptyList(),
    latestExportResult: ExportResult? = null,
    isExporting: Boolean = false,
    onExportWord: (File) -> Unit = {},
    onExportPdf: ((File) -> Unit)? = null
) {
    val context = LocalContext.current
    val outputDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
    val totalWords = sections.sumOf { it.wordCount }
    val confirmedRules = guideRules.count { it.confirmedByResearcher }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("export_module_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Project readiness & export actions
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "الإخراج النهائي للبحث (Word DOCX / PDF)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "المشروع: ${project.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(onClick = {}, label = { Text("المقاطع: ${sections.size} ($totalWords كلمة)") })
                        AssistChip(onClick = {}, label = { Text("الحواشي: ${footnotes.size}") })
                        AssistChip(onClick = {}, label = { Text("المصادر: ${sources.size}") })
                        AssistChip(onClick = {}, label = { Text("قواعد الدليل المعتمدة: $confirmedRules/${guideRules.size}") })
                        AssistChip(onClick = {}, label = { Text("ملاحظات المشرف المفتوحة: $pendingNotesCount") })
                    }

                    if (pendingNotesCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "تنبيه: ما زال هناك $pendingNotesCount ملاحظة للمشرف قيد المعالجة. يمكنك التصدير للمراجعة دون تعديل نص البحث.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onExportWord(outputDir) },
                            enabled = !isExporting,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("export_word_button")
                        ) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("جارٍ التصدير...")
                            } else {
                                Icon(Icons.Default.Description, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("تصدير Word")
                            }
                        }

                        if (onExportPdf != null) {
                            OutlinedButton(
                                onClick = { onExportPdf(outputDir) },
                                enabled = !isExporting,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("export_pdf_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("تصدير PDF")
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_word_font_warning")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "تنبيه: يرجى التأكد من تثبيت خط (Amiri) على جهاز الكمبيوتر لضمان ظهور النص العربي بشكل صحيح عند فتح ملف Word.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    Text(
                        text = "مسار الحفظ المحلي: ${outputDir.absolutePath}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Formatting config from University Guide (or explicit defaults)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .testTag("export_formatting_card")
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
                            imageVector = Icons.AutoMirrored.Filled.Rule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (formattingConfig.usedDefaults) {
                                "إعدادات التنسيق المطبقة (دليل الجامعة + الافتراضيات)"
                            } else {
                                "إعدادات التنسيق المطبقة من دليل الجامعة المعتمد"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "الخط العربي: ${formattingConfig.bodyFontFamily} (${formattingConfig.bodyFontSizePt}pt) • الحواشي: ${formattingConfig.footnoteFontSizePt}pt • اللاتيني: ${formattingConfig.latinFontFamily} • التباعد: ${formattingConfig.lineSpacingMultiplier} • الهوامش: ${formattingConfig.marginTopCm} سم • ترقيم الصفحات: ${formattingConfig.pageNumberPosition.labelAr}",
                        style = MaterialTheme.typography.bodySmall
                    )

                    if (formattingConfig.appliedRulesLog.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                formattingConfig.appliedRulesLog.forEach { logLine ->
                                    Text(
                                        text = logLine,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Latest Post-Export Validation Report
        if (latestExportResult != null) {
            item {
                val report = latestExportResult.validation
                val statusColor = when (report.status) {
                    ExportStatus.SUCCESS -> MaterialTheme.colorScheme.primaryContainer
                    ExportStatus.PARTIAL -> MaterialTheme.colorScheme.tertiaryContainer
                    ExportStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
                }
                val statusIcon = when (report.status) {
                    ExportStatus.SUCCESS -> Icons.Default.CheckCircle
                    ExportStatus.PARTIAL -> Icons.Default.Warning
                    ExportStatus.FAILED -> Icons.Default.Error
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = statusColor.copy(alpha = 0.35f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .testTag("latest_export_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(statusIcon, contentDescription = null)
                            Text(
                                text = "نتيجة فحص ما بعد الإخراج: ${report.status.labelAr} (${latestExportResult.record.formatEnum().labelAr})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "الملف: ${latestExportResult.record.fileName} (${latestExportResult.fileSizeBytes} بايت) • الإصدار v${latestExportResult.record.documentVersion}",
                            style = MaterialTheme.typography.bodySmall
                        )

                        if (!report.errorMessage.isNullOrBlank()) {
                            Text(
                                text = "تفصيل الخطأ: ${report.errorMessage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        report.checks.forEach { check ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.FactCheck,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(check, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // 4. Export History Section Header
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "سجل ملفات الإخراج (${exportHistory.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (exportHistory.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "لم يتم تصدير أي نسخة بعد. اضغط على «تصدير Word» لإنشاء ملف البحث بالهوامش الحقيقية وفحصه آلياً.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(exportHistory, key = { it.resolvedExportId() }) { record ->
                ExportHistoryItemCard(record = record)
            }
        }
    }
}

@Composable
private fun ExportHistoryItemCard(record: ExportRecord) {
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val dateText = record.exportedAt?.toDate()?.let { dateFmt.format(it) } ?: "تاريخ غير مسجل"
    val formatEnum = record.formatEnum()
    val statusEnum = record.statusEnum()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .widthIn(max = 860.dp)
            .fillMaxWidth()
            .testTag("export_history_card_${record.resolvedExportId()}")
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
                    text = "${formatEnum.labelAr} • v${record.documentVersion}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = when (statusEnum) {
                        ExportStatus.SUCCESS -> MaterialTheme.colorScheme.primaryContainer
                        ExportStatus.PARTIAL -> MaterialTheme.colorScheme.tertiaryContainer
                        ExportStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
                    },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = statusEnum.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = record.fileName,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "التاريخ: $dateText • المسار: ${record.filePath}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!record.errorMessage.isNullOrBlank()) {
                Text(
                    text = "خطأ: ${record.errorMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (record.validationChecks.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                record.validationChecks.take(5).forEach { chk ->
                    Text(
                        text = "• $chk",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
