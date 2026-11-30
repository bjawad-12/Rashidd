package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.BibliographicFieldKeys
import com.example.domain.model.DiscoveryMethod
import com.example.domain.model.DuplicateCheckResult
import com.example.domain.model.FieldOrigin
import com.example.domain.model.SourceCategory
import com.example.domain.model.SourceExtractionStatus
import com.example.domain.model.SourcePage
import com.example.domain.model.SourceRecord
import com.example.domain.model.SourceRole
import com.example.domain.model.SourceVerificationStatus
import com.example.ui.state.PendingUploadedSourceDraft
import com.example.ui.state.UiState

data class SourceEditorFormState(
    val title: String,
    val author: String,
    val publisher: String,
    val publicationPlace: String,
    val publicationYear: String,
    val edition: String,
    val volume: String,
    val pageCountText: String,
    val subject: String,
    val language: String,
    val sourceCategory: SourceCategory,
    val sourceRole: SourceRole,
    val verificationStatus: SourceVerificationStatus,
    val sourceUrl: String,
    val manualExcerpt: String,
    val manualExcerptPageText: String,
    val collectionsText: String,
    val tagsText: String,
    val readingNotes: String,
    val fieldOrigins: Map<String, String>
) {
    fun withFieldOriginEdited(fieldKey: String): Map<String, String> =
        fieldOrigins + (fieldKey to FieldOrigin.RESEARCHER_EDITED.name)

    fun toRecordFrom(base: SourceRecord): SourceRecord {
        val parsedCollections = collectionsText.split("،", ",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)
        val parsedTags = tagsText.split("،", ",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(15)
        val parsedPages = pageCountText.trim().toLongOrNull()?.coerceIn(0L, 20000L)
            ?: base.pageCount
        val parsedExcerptPage = manualExcerptPageText.trim().toLongOrNull()?.coerceIn(1L, 20000L)

        return base.copy(
            sourceRole = sourceRole.name,
            author = author.trim(),
            title = title.trim(),
            publisher = publisher.trim().ifEmpty { null },
            publicationPlace = publicationPlace.trim().ifEmpty { null },
            publicationYear = publicationYear.trim().ifEmpty { null },
            edition = edition.trim().ifEmpty { null },
            volume = volume.trim().ifEmpty { null },
            pageCount = parsedPages,
            sourceType = sourceCategory.name,
            language = language.trim().ifEmpty { "العربية" },
            subject = subject.trim().ifEmpty { null },
            verificationStatus = verificationStatus.wireValue,
            sourceUrl = sourceUrl.trim().ifEmpty { null },
            manualExcerpt = manualExcerpt.trim().ifEmpty { null },
            manualExcerptPage = parsedExcerptPage,
            collections = parsedCollections,
            tags = parsedTags,
            readingNotes = readingNotes.trim().ifEmpty { null },
            fieldOrigins = fieldOrigins
        )
    }

    companion object {
        fun fromRecord(record: SourceRecord): SourceEditorFormState = SourceEditorFormState(
            title = record.title,
            author = record.author,
            publisher = record.publisher.orEmpty(),
            publicationPlace = record.publicationPlace.orEmpty(),
            publicationYear = record.publicationYear.orEmpty(),
            edition = record.edition.orEmpty(),
            volume = record.volume.orEmpty(),
            pageCountText = if (record.pageCount > 0L) record.pageCount.toString() else "",
            subject = record.subject.orEmpty(),
            language = record.language,
            sourceCategory = record.categoryEnum(),
            sourceRole = record.sourceRoleEnum(),
            verificationStatus = record.verificationEnum(),
            sourceUrl = record.sourceUrl.orEmpty(),
            manualExcerpt = record.manualExcerpt.orEmpty(),
            manualExcerptPageText = record.manualExcerptPage?.toString().orEmpty(),
            collectionsText = record.collections.joinToString("، "),
            tagsText = record.tags.joinToString("، "),
            readingNotes = record.readingNotes.orEmpty(),
            fieldOrigins = record.fieldOrigins
        )
    }
}

@Composable
fun FieldOriginLabel(fieldKey: String, origins: Map<String, String>) {
    val origin = FieldOrigin.fromRaw(origins[fieldKey]) ?: return
    val isAuto = origin == FieldOrigin.AUTO_EXTRACTED
    Surface(
        color = if (isAuto) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Text(
            text = origin.labelAr,
            style = MaterialTheme.typography.labelSmall,
            color = if (isAuto) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceFormBody(
    formState: SourceEditorFormState,
    isManualEntry: Boolean,
    existingCollections: List<String>,
    onFormChange: (SourceEditorFormState) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "الدور البحثي للمصدر داخل المشروع",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SourceRole.entries.forEach { role ->
                FilterChip(
                    selected = formState.sourceRole == role,
                    onClick = { onFormChange(formState.copy(sourceRole = role)) },
                    label = { Text(role.labelAr) },
                    modifier = Modifier.testTag("role_chip_${role.name}")
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "تصنيف المصدر",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            FieldOriginLabel(BibliographicFieldKeys.SOURCE_TYPE, formState.fieldOrigins)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SourceCategory.entries.forEach { cat ->
                FilterChip(
                    selected = formState.sourceCategory == cat,
                    onClick = {
                        onFormChange(
                            formState.copy(
                                sourceCategory = cat,
                                fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.SOURCE_TYPE)
                            )
                        )
                    },
                    label = { Text(cat.labelAr) },
                    modifier = Modifier.testTag("category_chip_${cat.name}")
                )
            }
        }

        OutlinedTextField(
            value = formState.title,
            onValueChange = {
                onFormChange(
                    formState.copy(
                        title = it,
                        fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.TITLE)
                    )
                )
            },
            label = { Text("عنوان المصدر / الكتاب / النص القانوني *") },
            supportingText = {
                FieldOriginLabel(BibliographicFieldKeys.TITLE, formState.fieldOrigins)
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("source_form_title_input")
        )

        OutlinedTextField(
            value = formState.author,
            onValueChange = {
                onFormChange(
                    formState.copy(
                        author = it,
                        fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.AUTHOR)
                    )
                )
            },
            label = { Text("المؤلف / المحقق / الجهة القضائية أو الرسمية") },
            supportingText = {
                FieldOriginLabel(BibliographicFieldKeys.AUTHOR, formState.fieldOrigins)
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("source_form_author_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = formState.publisher,
                onValueChange = {
                    onFormChange(
                        formState.copy(
                            publisher = it,
                            fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.PUBLISHER)
                        )
                    )
                },
                label = { Text("الناشر / المجلة / الجامعة") },
                supportingText = {
                    FieldOriginLabel(BibliographicFieldKeys.PUBLISHER, formState.fieldOrigins)
                },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = formState.publicationPlace,
                onValueChange = {
                    onFormChange(
                        formState.copy(
                            publicationPlace = it,
                            fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.PUBLICATION_PLACE)
                        )
                    )
                },
                label = { Text("مكان النشر") },
                supportingText = {
                    FieldOriginLabel(BibliographicFieldKeys.PUBLICATION_PLACE, formState.fieldOrigins)
                },
                singleLine = true,
                modifier = Modifier.weight(0.75f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = formState.publicationYear,
                onValueChange = {
                    onFormChange(
                        formState.copy(
                            publicationYear = it,
                            fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.PUBLICATION_YEAR)
                        )
                    )
                },
                label = { Text("السنة") },
                supportingText = {
                    FieldOriginLabel(BibliographicFieldKeys.PUBLICATION_YEAR, formState.fieldOrigins)
                },
                singleLine = true,
                modifier = Modifier.weight(0.35f)
            )
            OutlinedTextField(
                value = formState.edition,
                onValueChange = {
                    onFormChange(
                        formState.copy(
                            edition = it,
                            fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.EDITION)
                        )
                    )
                },
                label = { Text("الطبعة") },
                supportingText = {
                    FieldOriginLabel(BibliographicFieldKeys.EDITION, formState.fieldOrigins)
                },
                singleLine = true,
                modifier = Modifier.weight(0.32f)
            )
            OutlinedTextField(
                value = formState.volume,
                onValueChange = {
                    onFormChange(
                        formState.copy(
                            volume = it,
                            fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.VOLUME)
                        )
                    )
                },
                label = { Text("الجزء / المجلد") },
                supportingText = {
                    FieldOriginLabel(BibliographicFieldKeys.VOLUME, formState.fieldOrigins)
                },
                singleLine = true,
                modifier = Modifier.weight(0.33f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = formState.language,
                onValueChange = {
                    onFormChange(
                        formState.copy(
                            language = it,
                            fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.LANGUAGE)
                        )
                    )
                },
                label = { Text("اللغة") },
                supportingText = {
                    FieldOriginLabel(BibliographicFieldKeys.LANGUAGE, formState.fieldOrigins)
                },
                singleLine = true,
                modifier = Modifier.weight(0.55f)
            )
            OutlinedTextField(
                value = formState.pageCountText,
                onValueChange = { input ->
                    onFormChange(
                        formState.copy(
                            pageCountText = input.filter { it.isDigit() },
                            fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.PAGE_COUNT)
                        )
                    )
                },
                label = { Text("عدد الصفحات") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.45f)
            )
        }

        OutlinedTextField(
            value = formState.subject,
            onValueChange = {
                onFormChange(
                    formState.copy(
                        subject = it,
                        fieldOrigins = formState.withFieldOriginEdited(BibliographicFieldKeys.SUBJECT)
                    )
                )
            },
            label = { Text("الموضوع / المحور العلمي") },
            supportingText = {
                FieldOriginLabel(BibliographicFieldKeys.SUBJECT, formState.fieldOrigins)
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "حالة التحقق الببليوغرافي",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SourceVerificationStatus.entries.forEach { st ->
                FilterChip(
                    selected = formState.verificationStatus == st,
                    onClick = { onFormChange(formState.copy(verificationStatus = st)) },
                    label = { Text(st.labelAr) }
                )
            }
        }

        if (isManualEntry) {
            OutlinedTextField(
                value = formState.sourceUrl,
                onValueChange = { onFormChange(formState.copy(sourceUrl = it)) },
                label = { Text("الرابط المرجعي (نص فقط — اختياري)") },
                supportingText = {
                    Text("يُحفظ الرابط كنص ببليوغرافي فقط دون جلب أو فتح تلقائي من الخادم.")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = formState.manualExcerpt,
                    onValueChange = { onFormChange(formState.copy(manualExcerpt = it)) },
                    label = { Text("مقتطف يدوي موثق (اختياري)") },
                    minLines = 2,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = formState.manualExcerptPageText,
                    onValueChange = { input ->
                        onFormChange(formState.copy(manualExcerptPageText = input.filter { it.isDigit() }))
                    },
                    label = { Text("ص") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.width(84.dp)
                )
            }
        }

        OutlinedTextField(
            value = formState.collectionsText,
            onValueChange = { onFormChange(formState.copy(collectionsText = it)) },
            label = { Text("المجموعات المسماة (افصل بفاصلة، مثل: مصادر أصولية، قوانين مدنية)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (existingCollections.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                existingCollections.forEach { colName ->
                    AssistChip(
                        onClick = {
                            val currentCols = formState.collectionsText.split("،", ",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            if (colName !in currentCols) {
                                val next = (currentCols + colName).joinToString("، ")
                                onFormChange(formState.copy(collectionsText = next))
                            }
                        },
                        label = { Text("+ $colName") }
                    )
                }
            }
        }

        OutlinedTextField(
            value = formState.tagsText,
            onValueChange = { onFormChange(formState.copy(tagsText = it)) },
            label = { Text("الوسوم (افصل بفاصلة، مثل: العقد، الضمان، المالكية)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = formState.readingNotes,
            onValueChange = { onFormChange(formState.copy(readingNotes = it)) },
            label = { Text("ملاحظات القراءة العلمية للباحث") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun DuplicateSourceResolutionDialog(
    duplicateCheck: DuplicateCheckResult,
    onMerge: (SourceRecord) -> Unit,
    onKeepBoth: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstMatch = duplicateCheck.matches.firstOrNull() ?: return
    val reasonText = buildList {
        if (firstMatch.matchedByFileHash) add("تطابق بصمة الملف الرقمي (SHA-256)")
        if (firstMatch.matchedByTitleAndAuthor) add("تطابق العنوان والمؤلف")
    }.joinToString(" و")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تنبيه: مصدر مكرر محتمل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("وُجد مصدر مطابق مسبقاً في مكتبة المشروع ($reasonText):")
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
                            text = firstMatch.existingSource.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (firstMatch.existingSource.author.isNotBlank()) {
                            Text(
                                text = "المؤلف: ${firstMatch.existingSource.author}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "مسار الإدخال: ${firstMatch.existingSource.discoveryMethodEnum().labelAr}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Text(
                    text = "لا يحذف رَشيد أي مصدر تلقائياً. اختر الإجراء المناسب:",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = onKeepBoth,
                    modifier = Modifier.testTag("duplicate_keep_both_button")
                ) {
                    Text("الاحتفاظ بالاثنين")
                }
                Button(
                    onClick = { onMerge(firstMatch.existingSource) },
                    modifier = Modifier.testTag("duplicate_merge_button")
                ) {
                    Text("دمج في الموجود")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("duplicate_cancel_button")
            ) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun UploadedSourceConfirmationCard(
    pending: PendingUploadedSourceDraft,
    existingCollections: List<String>,
    isBusy: Boolean,
    onSaveDraft: (SourceRecord) -> Unit,
    onCancelDraft: () -> Unit
) {
    var formState by remember(pending.storedFile.sourceId) {
        mutableStateOf(SourceEditorFormState.fromRecord(pending.draftRecord))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("uploaded_source_confirmation_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مراجعة وتأكيد بيانات الملف المرفوع",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onCancelDraft) {
                    Icon(Icons.Default.Close, contentDescription = "إلغاء المسودة")
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "الملف: ${pending.storedFile.originalFileName} • عدد الصفحات: ${pending.draftRecord.pageCount}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "طريقة الاستخراج: ${pending.extractionMethodLabel}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (pending.draftRecord.hasOcrPages) {
                        Text(
                            text = "تنبيه OCR — needs verification: أُجري تعرّف بصري على الصفحات ويُنصح بمراجعة النص المستخرج والبيانات.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    } else if (!pending.extractionErrorMessage.isNullOrBlank()) {
                        Text(
                            text = pending.extractionErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            SourceFormBody(
                formState = formState,
                isManualEntry = false,
                existingCollections = existingCollections,
                onFormChange = { formState = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCancelDraft,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("إلغاء وحذف الملف المؤقت")
                }
                Button(
                    onClick = { onSaveDraft(formState.toRecordFrom(pending.draftRecord)) },
                    enabled = !isBusy && formState.title.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_save_uploaded_source_button")
                ) {
                    Text("تأكيد وحفظ المصدر")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceDocumentViewerDialog(
    source: SourceRecord,
    pagesState: UiState<List<SourcePage>>,
    isBusy: Boolean,
    onUpdateNotes: (SourceRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var currentPageIndex by remember(source.resolvedSourceId()) { mutableIntStateOf(0) }
    var jumpPageInput by remember(source.resolvedSourceId()) { mutableStateOf("1") }
    var copiedFeedback by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(min = 380.dp, max = 720.dp)
                .testTag("source_document_viewer_dialog"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = source.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${source.categoryEnum().labelAr} • ${source.author.ifBlank { "مؤلف غير محدد" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق العارض")
                    }
                }

                HorizontalDivider()

                when (pagesState) {
                    is UiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("جارٍ تحميل صفحات المصدر...")
                        }
                    }

                    is UiState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = pagesState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        val pages = pagesState.data
                        if (pages.isEmpty()) {
                            Text(
                                text = "لا توجد صفحات نصية مخزنة لهذا المصدر حالياً (${source.extractionStatusEnum().labelAr}).",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        } else {
                            val clampedIndex = currentPageIndex.coerceIn(0, pages.lastIndex)
                            val activePage = pages[clampedIndex]

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (clampedIndex > 0) {
                                                currentPageIndex = clampedIndex - 1
                                                jumpPageInput = pages[currentPageIndex].pageNumber.toString()
                                            }
                                        },
                                        enabled = clampedIndex > 0
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "الصفحة السابقة")
                                    }
                                    Text(
                                        text = "صفحة ${activePage.pageNumber} من ${pages.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = {
                                            if (clampedIndex < pages.lastIndex) {
                                                currentPageIndex = clampedIndex + 1
                                                jumpPageInput = pages[currentPageIndex].pageNumber.toString()
                                            }
                                        },
                                        enabled = clampedIndex < pages.lastIndex
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "الصفحة التالية")
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = jumpPageInput,
                                        onValueChange = { txt -> jumpPageInput = txt.filter { it.isDigit() } },
                                        label = { Text("انتقال إلى ص") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.width(105.dp)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val targetNum = jumpPageInput.toLongOrNull() ?: return@OutlinedButton
                                            val foundIdx = pages.indexOfFirst { it.pageNumber == targetNum }
                                                .takeIf { it >= 0 }
                                                ?: (targetNum.toInt() - 1).coerceIn(0, pages.lastIndex)
                                            currentPageIndex = foundIdx
                                        }
                                    ) {
                                        Text("انتقال")
                                    }
                                }
                            }

                            if (activePage.isOcr) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ocr_verification_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.WarningAmber,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "OCR — needs verification (مستخرجة بالتعرّف البصري — يُرجى مراجعة النص ومطابقته مع الأصل)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .heightIn(min = 180.dp, max = 360.dp)
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = activePage.text.ifBlank { "(صفحة فارغة من النص)" },
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDirection = TextDirection.ContentOrRtl
                                        ),
                                        modifier = Modifier
                                            .verticalScroll(rememberScrollState())
                                            .padding(14.dp)
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val citationText = "${activePage.text.trim()}\n[المصدر: ${source.title}، ص ${activePage.pageNumber}]"
                                        clipboard.setText(AnnotatedString(citationText))
                                        copiedFeedback = "تم نسخ نص الصفحة ${activePage.pageNumber} مع رقم الصفحة إلى الحافظة."
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("نسخ الصفحة مع الإحالة")
                                }
                                OutlinedButton(
                                    enabled = !isBusy && activePage.text.isNotBlank(),
                                    onClick = {
                                        val excerptSnippet = activePage.text.trim().take(500)
                                        val appendix = "[ص ${activePage.pageNumber}] «$excerptSnippet»"
                                        val updatedNotes = listOfNotNull(
                                            source.readingNotes?.takeIf { it.isNotBlank() },
                                            appendix
                                        ).joinToString("\n")
                                        onUpdateNotes(source.copy(readingNotes = updatedNotes))
                                        copiedFeedback = "أُضيف مقتطف من الصفحة ${activePage.pageNumber} إلى ملاحظات القراءة."
                                    }
                                ) {
                                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("حفظ مقتطف في الملاحظات")
                                }
                            }
                            if (copiedFeedback != null) {
                                Text(
                                    text = copiedFeedback!!,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManualSourceReviewDialog(
    source: SourceRecord,
    onEditSource: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp)
                .testTag("manual_source_review_dialog"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = source.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق")
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_entry_notice_banner")
                ) {
                    Text(
                        text = "MANUAL_ENTRY — text not stored; excerpt provided by researcher (إدخال ببليوغرافي يدوي: النص الكامل غير مخزن في رَشيد، والمقتطفات مدخلة من الباحث)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text("الدور البحثي: ${source.sourceRoleEnum().labelAr}", style = MaterialTheme.typography.bodySmall)
                Text("التصنيف: ${source.categoryEnum().labelAr}", style = MaterialTheme.typography.bodySmall)
                if (source.author.isNotBlank()) {
                    Text("المؤلف / الجهة: ${source.author}", style = MaterialTheme.typography.bodySmall)
                }
                val pubDetails = listOfNotNull(
                    source.publisher?.takeIf { it.isNotBlank() },
                    source.publicationPlace?.takeIf { it.isNotBlank() },
                    source.publicationYear?.takeIf { it.isNotBlank() },
                    source.edition?.takeIf { it.isNotBlank() }?.let { "ط $it" },
                    source.volume?.takeIf { it.isNotBlank() }?.let { "ج $it" }
                ).joinToString(" • ")
                if (pubDetails.isNotBlank()) {
                    Text("بيانات النشر: $pubDetails", style = MaterialTheme.typography.bodySmall)
                }
                Text("حالة التحقق: ${source.verificationEnum().labelAr}", style = MaterialTheme.typography.bodySmall)

                if (!source.sourceUrl.isNullOrBlank()) {
                    SelectionContainer {
                        Text(
                            text = "الرابط المرجعي (نص ببليوغرافي): ${source.sourceUrl}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                if (!source.manualExcerpt.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val pageLabel = source.manualExcerptPage?.let { " (ص $it)" }.orEmpty()
                            Text(
                                text = "المقتطف المدخل من الباحث$pageLabel:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            SelectionContainer {
                                Text("«${source.manualExcerpt}»", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (!source.readingNotes.isNullOrBlank()) {
                    Text("ملاحظات القراءة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(source.readingNotes, style = MaterialTheme.typography.bodySmall)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("إغلاق") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = onEditSource) { Text("تعديل البطاقة") }
                }
            }
        }
    }
}

@Composable
fun EditSourceRecordDialog(
    source: SourceRecord,
    existingCollections: List<String>,
    isBusy: Boolean,
    onSave: (SourceRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var formState by remember(source.resolvedSourceId()) {
        mutableStateOf(SourceEditorFormState.fromRecord(source))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 720.dp)
                .testTag("edit_source_dialog"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تعديل بطاقة المصدر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق")
                    }
                }

                SourceFormBody(
                    formState = formState,
                    isManualEntry = source.discoveryMethodEnum() == DiscoveryMethod.MANUAL_ENTRY,
                    existingCollections = existingCollections,
                    onFormChange = { formState = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("إلغاء")
                    }
                    Button(
                        onClick = { onSave(formState.toRecordFrom(source)) },
                        enabled = !isBusy && formState.title.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("حفظ التعديلات")
                    }
                }
            }
        }
    }
}
