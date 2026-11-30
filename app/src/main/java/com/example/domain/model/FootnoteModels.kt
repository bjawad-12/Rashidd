package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.Collator
import java.util.Locale

enum class CitationStyle(val labelAr: String, val descriptionAr: String) {
    FOOTNOTE_CLASSIC(
        "حاشية تقليدية (المؤلف، العنوان، الصفحة)",
        "النمط الأكاديمي العربي الشائع: المؤلف، عنوان الكتاب، دار النشر، السنة، الصفحة."
    ),
    ARABIC_AUTHOR_YEAR(
        "توثيق مختصر (المؤلف، السنة، الصفحة)",
        "عرض مختصر للمؤلف وسنة النشر ورقم الصفحة في المتن أو الحاشية."
    ),
    LEGAL_FIQHI(
        "توثيق قانوني وفقهي مفصّل",
        "يبرز الجزء/المجلد والطبعة ومكان النشر وفق الأعراف القانونية والفقهية."
    );

    companion object {
        fun fromRaw(raw: String?): CitationStyle =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: FOOTNOTE_CLASSIC
    }
}

@Keep
@IgnoreExtraProperties
data class FootnoteAnchorPosition(
    val paragraphIndex: Long = 0L,
    val charOffset: Long = 0L,
    val orderIndex: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class SectionFootnoteAnchor(
    val footnoteId: String = "",
    val paragraphIndex: Long = 0L,
    val charOffset: Long = 0L,
    val orderIndex: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class FootnoteRecord(
    @DocumentId val id: String = "",
    val footnoteId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sectionId: String = "",
    val anchorPosition: FootnoteAnchorPosition = FootnoteAnchorPosition(),
    val renumberVersion: Long = 1L,
    val footnoteText: String = "",
    val sourceId: String? = null,
    val citedPage: Long? = null,
    val citationFormat: String? = null,
    val manualSourceEntry: String? = null,
    val isManualUnverified: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedFootnoteId(): String = footnoteId.ifBlank { id }

    fun displayNumber(): Int = (anchorPosition.orderIndex.toInt() + 1).coerceAtLeast(1)

    fun citationStyleEnum(): CitationStyle = CitationStyle.fromRaw(citationFormat)
}

sealed class ManuscriptRenderSegment {
    data class PlainText(val text: String) : ManuscriptRenderSegment()
    data class FootnoteMarker(val footnoteId: String, val number: Int) : ManuscriptRenderSegment()
}

object FootnoteAnchorEngine {

    val MARKER_REGEX = Regex("\\[\\[fn:([a-zA-Z0-9_\\-]+)\\]\\]")

    fun buildMarker(footnoteId: String): String = "[[fn:${footnoteId.trim()}]]"

    fun insertMarkerAt(
        content: String,
        cursorOffset: Int,
        footnoteId: String
    ): Pair<String, Int> {
        val marker = buildMarker(footnoteId)
        val safeCursor = cursorOffset.coerceIn(0, content.length)
        val before = content.substring(0, safeCursor)
        val after = content.substring(safeCursor)
        val updated = before + marker + after
        return updated to (safeCursor + marker.length)
    }

    fun removeMarker(content: String, footnoteId: String): String {
        val marker = buildMarker(footnoteId)
        return content.replace(marker, "")
    }

    fun containsMarker(content: String, footnoteId: String): Boolean =
        content.contains(buildMarker(footnoteId))

    fun parseAnchors(content: String): List<SectionFootnoteAnchor> {
        if (content.isEmpty()) return emptyList()
        val matches = MARKER_REGEX.findAll(content).toList()
        if (matches.isEmpty()) return emptyList()

        return matches.mapIndexed { idx, match ->
            val footnoteId = match.groupValues[1]
            val offset = match.range.first
            val paragraphIndex = content.substring(0, offset).count { it == '\n' }
            SectionFootnoteAnchor(
                footnoteId = footnoteId,
                paragraphIndex = paragraphIndex.toLong(),
                charOffset = offset.toLong(),
                orderIndex = idx.toLong()
            )
        }
    }

    fun buildNumberedPreviewTokens(content: String): List<ManuscriptRenderSegment> {
        if (content.isEmpty()) return emptyList()
        val segments = mutableListOf<ManuscriptRenderSegment>()
        var lastIndex = 0
        var number = 1

        for (match in MARKER_REGEX.findAll(content)) {
            if (match.range.first > lastIndex) {
                segments.add(
                    ManuscriptRenderSegment.PlainText(content.substring(lastIndex, match.range.first))
                )
            }
            segments.add(
                ManuscriptRenderSegment.FootnoteMarker(
                    footnoteId = match.groupValues[1],
                    number = number++
                )
            )
            lastIndex = match.range.last + 1
        }
        if (lastIndex < content.length) {
            segments.add(ManuscriptRenderSegment.PlainText(content.substring(lastIndex)))
        }
        return segments
    }

    fun stripMarkersForPlainReading(content: String): String =
        MARKER_REGEX.replace(content) { "" }

    fun moveParagraph(
        content: String,
        fromParagraphIndex: Int,
        toParagraphIndex: Int
    ): String {
        val paragraphs = content.split("\n").toMutableList()
        if (fromParagraphIndex !in paragraphs.indices || toParagraphIndex !in paragraphs.indices) {
            return content
        }
        if (fromParagraphIndex == toParagraphIndex) return content
        val moved = paragraphs.removeAt(fromParagraphIndex)
        paragraphs.add(toParagraphIndex, moved)
        return paragraphs.joinToString("\n")
    }

    fun computeRenumberedFootnotes(
        sectionId: String,
        content: String,
        existingFootnotes: List<FootnoteRecord>
    ): List<FootnoteRecord> {
        val anchors = parseAnchors(content)
        val byId = existingFootnotes
            .filter { it.sectionId == sectionId }
            .associateBy { it.resolvedFootnoteId() }

        val updated = mutableListOf<FootnoteRecord>()
        for (anchor in anchors) {
            val fn = byId[anchor.footnoteId] ?: continue
            val targetPosition = FootnoteAnchorPosition(
                paragraphIndex = anchor.paragraphIndex,
                charOffset = anchor.charOffset,
                orderIndex = anchor.orderIndex
            )
            if (fn.anchorPosition != targetPosition) {
                updated.add(
                    fn.copy(
                        anchorPosition = targetPosition,
                        renumberVersion = fn.renumberVersion + 1L
                    )
                )
            }
        }
        return updated
    }

    fun orderedSectionFootnotes(
        sectionId: String,
        content: String,
        footnotes: List<FootnoteRecord>
    ): List<FootnoteRecord> {
        val anchors = parseAnchors(content)
        val anchorMap = anchors.associateBy { it.footnoteId }
        val sectionNotes = footnotes.filter { it.sectionId == sectionId }
        return sectionNotes
            .map { fn ->
                val anchor = anchorMap[fn.resolvedFootnoteId()]
                if (anchor != null) {
                    fn.copy(
                        anchorPosition = FootnoteAnchorPosition(
                            paragraphIndex = anchor.paragraphIndex,
                            charOffset = anchor.charOffset,
                            orderIndex = anchor.orderIndex
                        )
                    )
                } else {
                    fn
                }
            }
            .sortedWith(
                compareBy<FootnoteRecord>(
                    { anchorMap[it.resolvedFootnoteId()] == null },
                    { it.anchorPosition.orderIndex },
                    { it.anchorPosition.charOffset }
                )
            )
    }
}

object CitationFormatter {

    fun formatFootnote(
        footnote: FootnoteRecord,
        source: SourceRecord?,
        style: CitationStyle,
        previousFootnote: FootnoteRecord?,
        previouslyCitedSourceIds: Set<String>
    ): String {
        val sourceId = footnote.sourceId?.takeIf { it.isNotBlank() }
        if (sourceId == null) {
            return when {
                footnote.isManualUnverified -> {
                    val base = footnote.manualSourceEntry?.trim().orEmpty()
                        .ifBlank { footnote.footnoteText.trim() }
                    val pageSuffix = footnote.citedPage?.let { "، ص $it" }.orEmpty()
                    val noteSuffix = if (footnote.manualSourceEntry?.isNotBlank() == true &&
                        footnote.footnoteText.isNotBlank() &&
                        footnote.footnoteText.trim() != footnote.manualSourceEntry.trim()
                    ) {
                        " — ${footnote.footnoteText.trim()}"
                    } else {
                        ""
                    }
                    "$base$pageSuffix$noteSuffix [مصدر يدوي غير موثق]".trim()
                }
                else -> footnote.footnoteText.trim().ifBlank { "هامش نصي حر" }
            }
        }

        if (source == null) {
            val base = footnote.footnoteText.trim().ifBlank { "إحالة إلى مصدر محذوف" }
            val pageSuffix = footnote.citedPage?.let { "، ص $it" }.orEmpty()
            return "$base$pageSuffix [تحذير: المصدر محذوف من المكتبة]"
        }

        val isLatinLanguage = source.language.contains("فرنس", ignoreCase = true) ||
            source.language.contains("إنجليز", ignoreCase = true) ||
            source.language.contains("French", ignoreCase = true) ||
            source.language.contains("English", ignoreCase = true)

        val pageSuffix = footnote.citedPage?.let {
            if (isLatinLanguage) ", p. $it" else "، ص $it"
        }.orEmpty()

        val noteExtra = footnote.footnoteText.trim()
            .takeIf { it.isNotEmpty() }
            ?.let { " ($it)" }
            .orEmpty()

        // Repeated consecutive citation (Ibid.)
        if (previousFootnote?.sourceId == sourceId) {
            val ibidLabel = if (isLatinLanguage) "Ibid." else "المرجع نفسه"
            return "$ibidLabel$pageSuffix$noteExtra".trim()
        }

        // Non-consecutive repeated citation (Op. cit.)
        if (sourceId in previouslyCitedSourceIds) {
            val authorPart = source.author.trim().takeIf { it.isNotEmpty() }
            val opCitLabel = if (isLatinLanguage) "op. cit." else "مرجع سابق"
            val head = listOfNotNull(authorPart, source.title.trim().takeIf { it.isNotEmpty() }?.take(45), opCitLabel)
                .joinToString(if (isLatinLanguage) ", " else "، ")
            return "$head$pageSuffix$noteExtra".trim()
        }

        // Full first citation using ONLY structured metadata present on SourceRecord (never fabricated)
        val parts = mutableListOf<String>()
        source.author.trim().takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        source.title.trim().takeIf { it.isNotEmpty() }?.let { parts.add(it) }

        when (style) {
            CitationStyle.FOOTNOTE_CLASSIC -> {
                source.volume?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add("ج $it") }
                source.edition?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add("ط $it") }
                source.publisher?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
                source.publicationYear?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
            }
            CitationStyle.ARABIC_AUTHOR_YEAR -> {
                source.publicationYear?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add("($it)") }
            }
            CitationStyle.LEGAL_FIQHI -> {
                source.volume?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add("المجلد/الجزء: $it") }
                source.edition?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add("الطبعة: $it") }
                source.publicationPlace?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
                source.publisher?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
                source.publicationYear?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
            }
        }

        val separator = if (isLatinLanguage) ", " else "، "
        val core = parts.joinToString(separator)
        return "$core$pageSuffix$noteExtra".trim()
    }
}

data class BibliographyEntry(
    val sourceId: String,
    val source: SourceRecord,
    val formattedEntry: String,
    val citationCount: Int
)

data class BibliographyResult(
    val entries: List<BibliographyEntry>,
    val style: CitationStyle
) {
    fun exportAsPlainText(): String {
        if (entries.isEmpty()) return ""
        return buildString {
            appendLine("قائمة المصادر والمراجع (${entries.size})")
            appendLine("=".repeat(32))
            entries.forEachIndexed { index, item ->
                appendLine("${index + 1}. ${item.formattedEntry}")
            }
        }.trim()
    }
}

object BibliographyGenerator {

    private fun stripArabicPrefixForSort(text: String): String {
        val trimmed = text.trim()
        return if (trimmed.startsWith("ال") && trimmed.length > 3) trimmed.drop(2) else trimmed
    }

    fun formatBibliographyEntry(source: SourceRecord, style: CitationStyle): String {
        val isLatin = source.language.contains("فرنس", ignoreCase = true) ||
            source.language.contains("إنجليز", ignoreCase = true) ||
            source.language.contains("French", ignoreCase = true) ||
            source.language.contains("English", ignoreCase = true)
        val sep = if (isLatin) ", " else "، "

        val parts = mutableListOf<String>()
        source.author.trim().takeIf { it.isNotEmpty() }?.let { parts.add(it) }

        if (style == CitationStyle.ARABIC_AUTHOR_YEAR) {
            source.publicationYear?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add("($it)") }
        }

        source.title.trim().takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        source.volume?.trim()?.takeIf { it.isNotEmpty() }?.let {
            parts.add(if (isLatin) "vol. $it" else "ج $it")
        }
        source.edition?.trim()?.takeIf { it.isNotEmpty() }?.let {
            parts.add(if (isLatin) "ed. $it" else "ط $it")
        }
        source.publicationPlace?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        source.publisher?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }

        if (style != CitationStyle.ARABIC_AUTHOR_YEAR) {
            source.publicationYear?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        }
        return parts.joinToString(sep)
    }

    fun generateBibliography(
        footnotes: List<FootnoteRecord>,
        librarySources: List<SourceRecord>,
        style: CitationStyle = CitationStyle.FOOTNOTE_CLASSIC
    ): BibliographyResult {
        val sourceById = librarySources.associateBy { it.resolvedSourceId() }
        val citationCounts = mutableMapOf<String, Int>()
        for (fn in footnotes) {
            val sid = fn.sourceId?.takeIf { it.isNotBlank() } ?: continue
            if (sid in sourceById) {
                citationCounts[sid] = (citationCounts[sid] ?: 0) + 1
            }
        }

        val collator = Collator.getInstance(Locale.forLanguageTag("ar"))
        val entries = citationCounts.entries.mapNotNull { (sid, count) ->
            val src = sourceById[sid] ?: return@mapNotNull null
            BibliographyEntry(
                sourceId = sid,
                source = src,
                formattedEntry = formatBibliographyEntry(src, style),
                citationCount = count
            )
        }.sortedWith { a, b ->
            val keyA = stripArabicPrefixForSort(a.source.author.ifBlank { a.source.title })
            val keyB = stripArabicPrefixForSort(b.source.author.ifBlank { b.source.title })
            val cmp = collator.compare(keyA, keyB)
            if (cmp != 0) cmp else collator.compare(
                stripArabicPrefixForSort(a.source.title),
                stripArabicPrefixForSort(b.source.title)
            )
        }

        return BibliographyResult(entries = entries, style = style)
    }
}

enum class CitationIssueType(val labelAr: String) {
    FOOTNOTE_WITHOUT_SOURCE("هامش بدون سجل مصدر مرتبط"),
    MISSING_PAGE_REFERENCE("هامش ينقصه رقم الصفحة"),
    DELETED_SOURCE("استشهاد بمصدر محذوف من المكتبة"),
    INCOMPLETE_SOURCE_METADATA("مصدر مستشهد به ناقص البيانات الببليوغرافية"),
    UNUSED_SOURCE_IN_BIBLIOGRAPHY("مصدر غير مستخدم مدرج في قائمة المراجع")
}

data class CitationInspectionIssue(
    val issueType: CitationIssueType,
    val footnoteId: String? = null,
    val sourceId: String? = null,
    val sectionId: String? = null,
    val sectionTitle: String? = null,
    val footnoteNumber: Int? = null,
    val descriptionAr: String
)

object CitationInspector {

    fun inspect(
        sections: List<DocumentSection>,
        footnotes: List<FootnoteRecord>,
        librarySources: List<SourceRecord>,
        bibliography: BibliographyResult = BibliographyGenerator.generateBibliography(footnotes, librarySources)
    ): List<CitationInspectionIssue> {
        val issues = mutableListOf<CitationInspectionIssue>()
        val sourceMap = librarySources.associateBy { it.resolvedSourceId() }
        val sectionMap = sections.associateBy { it.id }

        val citedSourceIds = mutableSetOf<String>()
        val inspectedIncompleteSources = mutableSetOf<String>()

        for (fn in footnotes) {
            val section = sectionMap[fn.sectionId]
            val fnNum = fn.displayNumber()
            val secLabel = section?.title ?: "مقطع غير محدد"
            val sid = fn.sourceId?.takeIf { it.isNotBlank() }

            if (sid == null) {
                issues.add(
                    CitationInspectionIssue(
                        issueType = CitationIssueType.FOOTNOTE_WITHOUT_SOURCE,
                        footnoteId = fn.resolvedFootnoteId(),
                        sectionId = fn.sectionId,
                        sectionTitle = secLabel,
                        footnoteNumber = fnNum,
                        descriptionAr = if (fn.isManualUnverified) {
                            "هامش ($fnNum) في «$secLabel»: مصدر مُدخل يدوياً وغير موثق بسجل في المكتبة."
                        } else {
                            "هامش ($fnNum) في «$secLabel»: هامش نصي حر غير مرتبط بسجل مصدر في المكتبة."
                        }
                    )
                )
                if (fn.isManualUnverified && fn.citedPage == null) {
                    issues.add(
                        CitationInspectionIssue(
                            issueType = CitationIssueType.MISSING_PAGE_REFERENCE,
                            footnoteId = fn.resolvedFootnoteId(),
                            sectionId = fn.sectionId,
                            sectionTitle = secLabel,
                            footnoteNumber = fnNum,
                            descriptionAr = "هامش ($fnNum) في «$secLabel»: الإحالة اليدوية تفتقر إلى رقم الصفحة."
                        )
                    )
                }
                continue
            }

            val linkedSource = sourceMap[sid]
            if (linkedSource == null) {
                issues.add(
                    CitationInspectionIssue(
                        issueType = CitationIssueType.DELETED_SOURCE,
                        footnoteId = fn.resolvedFootnoteId(),
                        sourceId = sid,
                        sectionId = fn.sectionId,
                        sectionTitle = secLabel,
                        footnoteNumber = fnNum,
                        descriptionAr = "هامش ($fnNum) في «$secLabel»: يشير إلى مصدر ($sid) محذوف أو غير موجود في المكتبة."
                    )
                )
            } else {
                citedSourceIds.add(sid)
                if (fn.citedPage == null || fn.citedPage <= 0L) {
                    issues.add(
                        CitationInspectionIssue(
                            issueType = CitationIssueType.MISSING_PAGE_REFERENCE,
                            footnoteId = fn.resolvedFootnoteId(),
                            sourceId = sid,
                            sectionId = fn.sectionId,
                            sectionTitle = secLabel,
                            footnoteNumber = fnNum,
                            descriptionAr = "هامش ($fnNum) في «$secLabel» («${linkedSource.title}»): ينقصه رقم الصفحة المستشهد بها."
                        )
                    )
                }

                if (sid !in inspectedIncompleteSources) {
                    val missingFields = mutableListOf<String>()
                    if (linkedSource.author.isBlank()) missingFields.add("المؤلف")
                    if (linkedSource.publicationYear.isNullOrBlank()) missingFields.add("سنة النشر")
                    if (linkedSource.publisher.isNullOrBlank()) missingFields.add("دار النشر")
                    if (missingFields.isNotEmpty()) {
                        inspectedIncompleteSources.add(sid)
                        issues.add(
                            CitationInspectionIssue(
                                issueType = CitationIssueType.INCOMPLETE_SOURCE_METADATA,
                                sourceId = sid,
                                sectionId = fn.sectionId,
                                sectionTitle = secLabel,
                                descriptionAr = "المصدر «${linkedSource.title}» مستشهد به وتنقصه حقول: ${missingFields.joinToString("، ")}."
                            )
                        )
                    }
                }
            }
        }

        // Check for any unused sources erroneously included in bibliography (should be none by default)
        for (entry in bibliography.entries) {
            if (entry.sourceId !in citedSourceIds) {
                issues.add(
                    CitationInspectionIssue(
                        issueType = CitationIssueType.UNUSED_SOURCE_IN_BIBLIOGRAPHY,
                        sourceId = entry.sourceId,
                        descriptionAr = "المصدر «${entry.source.title}» مدرج في قائمة المراجع رغم عدم الاستشهاد به في المتن."
                    )
                )
            }
        }

        return issues
    }
}
