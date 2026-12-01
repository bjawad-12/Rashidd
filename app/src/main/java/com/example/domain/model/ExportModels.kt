package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class ExportFormat(val extension: String, val mimeType: String, val labelAr: String) {
    DOCX(
        extension = "docx",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        labelAr = "Word (.docx)"
    ),
    PDF(
        extension = "pdf",
        mimeType = "application/pdf",
        labelAr = "PDF (.pdf)"
    );

    companion object {
        fun fromRaw(raw: String?): ExportFormat =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DOCX
    }
}

enum class ExportStatus(val labelAr: String) {
    SUCCESS("نجح التصدير"),
    FAILED("فشل التصدير"),
    PARTIAL("مكتمل جزئياً");

    companion object {
        fun fromRaw(raw: String?): ExportStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: FAILED
    }
}

@Keep
@IgnoreExtraProperties
data class ExportRecord(
    @DocumentId val id: String = "",
    val exportId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val format: String = ExportFormat.DOCX.name,
    val fileName: String = "",
    val filePath: String = "",
    val documentVersion: Long = 1L,
    val exportedAt: Timestamp? = null,
    val status: String = ExportStatus.SUCCESS.name,
    val validationChecks: List<String> = emptyList(),
    val errorMessage: String? = null
) {
    fun resolvedExportId(): String = exportId.ifBlank { id }
    fun formatEnum(): ExportFormat = ExportFormat.fromRaw(format)
    fun statusEnum(): ExportStatus = ExportStatus.fromRaw(status)
}

enum class PageNumberPosition(val labelAr: String) {
    BOTTOM_CENTER("أسفل الصفحة (وسط)"),
    BOTTOM_RIGHT("أسفل الصفحة (يمين)"),
    BOTTOM_LEFT("أسفل الصفحة (يسار)"),
    TOP_CENTER("أعلى الصفحة (وسط)")
}

data class ExportFormattingConfig(
    val bodyFontFamily: String = "Amiri",
    val latinFontFamily: String = "Times New Roman",
    val bodyFontSizePt: Int = 14,
    val footnoteFontSizePt: Int = 12,
    val heading1SizePt: Int = 18,
    val heading2SizePt: Int = 16,
    val heading3SizePt: Int = 15,
    val lineSpacingMultiplier: Double = 1.5,
    val marginTopCm: Double = 2.5,
    val marginBottomCm: Double = 2.5,
    val marginRightCm: Double = 2.5,
    val marginLeftCm: Double = 2.5,
    val pageNumberPosition: PageNumberPosition = PageNumberPosition.BOTTOM_CENTER,
    val footnoteFormatNote: String = "ترقيم عربي عشري (1، 2، 3...)",
    val usedDefaults: Boolean = true,
    val appliedRulesLog: List<String> = emptyList()
) {
    fun bodyHalfPoints(): Int = (bodyFontSizePt.coerceIn(10, 24)) * 2
    fun footnoteHalfPoints(): Int = (footnoteFontSizePt.coerceIn(8, 16)) * 2
    fun headingHalfPoints(level: Int): Int = when (level) {
        1 -> heading1SizePt.coerceIn(14, 28) * 2
        2 -> heading2SizePt.coerceIn(13, 24) * 2
        else -> heading3SizePt.coerceIn(12, 22) * 2
    }

    /** OOXML w:line in 240ths of a line (1.0 = 240, 1.5 = 360, 2.0 = 480) */
    fun ooxmlLineSpacing(): Int = (lineSpacingMultiplier.coerceIn(1.0, 2.5) * 240.0).toInt()

    /** 1 cm = 567 twips */
    fun marginTopTwips(): Int = (marginTopCm.coerceIn(1.0, 5.0) * 567.0).toInt()
    fun marginBottomTwips(): Int = (marginBottomCm.coerceIn(1.0, 5.0) * 567.0).toInt()
    fun marginRightTwips(): Int = (marginRightCm.coerceIn(1.0, 5.0) * 567.0).toInt()
    fun marginLeftTwips(): Int = (marginLeftCm.coerceIn(1.0, 5.0) * 567.0).toInt()
}

object ExportGuideFormattingResolver {

    private val knownFonts = listOf(
        "Amiri" to "Amiri",
        "الأميري" to "Amiri",
        "أميـري" to "Amiri",
        "Traditional Arabic" to "Traditional Arabic",
        "Simplified Arabic" to "Simplified Arabic",
        "Sakkal Majalla" to "Sakkal Majalla",
        "Times New Roman" to "Times New Roman",
        "Cairo" to "Cairo",
        "Arial" to "Arial",
        "Tahoma" to "Tahoma"
    )

    private val fontSizeRegex = Regex("""(?:حجم|خط|مقاس|size|pt)\D{0,15}(\d{2})|(\d{2})\s*(?:pt|نقطة|بنط)""", RegexOption.IGNORE_CASE)
    private val marginCmRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:سم|سنتيمتر|cm)""", RegexOption.IGNORE_CASE)
    private val spacingRegex = Regex("""(?:تباعد|مسافة|spacing)\D{0,20}(1[.,]15|1[.,]5|2(?:[.,]0)?|1(?:[.,]0)?)""", RegexOption.IGNORE_CASE)

    fun resolve(
        extractedRules: List<ExtractedGuideRule> = emptyList(),
        legacyRules: List<UniversityGuideRule> = emptyList()
    ): ExportFormattingConfig {
        val approvedExtracted = extractedRules.filter { it.approvalEnum() == RuleApprovalStatus.APPROVED }
        val confirmedLegacy = legacyRules.filter { it.confirmedByResearcher }

        val ruleTexts = buildList {
            approvedExtracted.forEach { add(it.categoryEnum() to it.ruleText) }
            if (approvedExtracted.isEmpty()) {
                confirmedLegacy.forEach { legacy ->
                    val mapped = when (legacy.categoryEnum()) {
                        GuideRuleCategory.FORMATTING -> ExtractedRuleCategory.FONTS
                        GuideRuleCategory.CITATIONS -> ExtractedRuleCategory.FOOTNOTES
                        GuideRuleCategory.BIBLIOGRAPHY -> ExtractedRuleCategory.BIBLIOGRAPHY
                        GuideRuleCategory.PAGES -> ExtractedRuleCategory.PAGE_LIMIT
                        GuideRuleCategory.STRUCTURE -> ExtractedRuleCategory.HEADINGS
                        GuideRuleCategory.OTHER -> ExtractedRuleCategory.OTHER
                    }
                    add(mapped to legacy.ruleText)
                }
            }
        }

        if (ruleTexts.isEmpty()) {
            return ExportFormattingConfig(
                usedDefaults = true,
                appliedRulesLog = listOf(
                    "لا توجد قواعد دليل جامعة معتمدة؛ تم تطبيق الإعدادات الافتراضية:",
                    "• الخط العربي الافتراضي: Amiri (بحجم 14 نقطة للمتن، 12 نقطة للحواشي)",
                    "• الخط اللاتيني الافتراضي: Times New Roman",
                    "• تباعد الأسطر الافتراضي: 1.5",
                    "• الهوامش الافتراضية: 2.5 سم من جميع الجهات",
                    "• تدرج العناوين: Heading 1 (18pt) / Heading 2 (16pt) / Heading 3 (15pt)",
                    "• موضع ترقيم الصفحات: أسفل الصفحة (وسط)"
                )
            )
        }

        var bodyFont = "Amiri"
        var fontMatched = false
        var bodySize = 14
        var sizeMatched = false
        var footnoteSize = 12
        var spacing = 1.5
        var spacingMatched = false
        var marginCm = 2.5
        var marginMatched = false
        var h1Size = 18
        var h2Size = 16
        var h3Size = 15
        var pagePos = PageNumberPosition.BOTTOM_CENTER
        var pagePosMatched = false
        var footnoteNote = "ترقيم عربي عشري (1، 2، 3...)"
        val logs = mutableListOf<String>()

        for ((category, text) in ruleTexts) {
            val lower = text.lowercase()
            if (category == ExtractedRuleCategory.FONTS || category == ExtractedRuleCategory.OTHER) {
                for ((pattern, canonical) in knownFonts) {
                    if (lower.contains(pattern.lowercase()) && canonical != "Times New Roman") {
                        bodyFont = canonical
                        fontMatched = true
                        logs += "تم تطبيق خط الدليل المعتمد: $canonical"
                        break
                    }
                }
                fontSizeRegex.find(text)?.let { m ->
                    val raw = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toIntOrNull()
                    if (raw != null && raw in 10..20 && !lower.contains("حاش") && !lower.contains("هامش") && !lower.contains("عنوان")) {
                        bodySize = raw
                        sizeMatched = true
                        logs += "تم تطبيق حجم خط المتن من الدليل: ${raw}pt"
                    }
                }
            }

            if (category == ExtractedRuleCategory.MARGINS || category == ExtractedRuleCategory.FONTS) {
                spacingRegex.find(text)?.let { m ->
                    val parsed = m.groupValues[1].replace(',', '.').toDoubleOrNull()
                    if (parsed != null && parsed in 1.0..2.5) {
                        spacing = parsed
                        spacingMatched = true
                        logs += "تم تطبيق تباعد الأسطر من الدليل: $parsed"
                    }
                }
                if (lower.contains("هامش") || lower.contains("margin") || category == ExtractedRuleCategory.MARGINS) {
                    marginCmRegex.find(text)?.let { m ->
                        val parsed = m.groupValues[1].replace(',', '.').toDoubleOrNull()
                        if (parsed != null && parsed in 1.0..5.0) {
                            marginCm = parsed
                            marginMatched = true
                            logs += "تم تطبيق الهوامش من الدليل: $parsed سم"
                        }
                    }
                }
            }

            if (category == ExtractedRuleCategory.HEADINGS) {
                fontSizeRegex.find(text)?.let { m ->
                    val raw = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toIntOrNull()
                    if (raw != null && raw in 14..24) {
                        h1Size = raw
                        h2Size = (raw - 2).coerceAtLeast(bodySize + 1)
                        h3Size = (raw - 3).coerceAtLeast(bodySize)
                        logs += "تم تطبيق حجم العناوين من الدليل: H1=${h1Size}pt"
                    }
                }
            }

            if (category == ExtractedRuleCategory.FOOTNOTES || category == ExtractedRuleCategory.FONTS) {
                if (lower.contains("حاش") || lower.contains("هامش") || lower.contains("footnote")) {
                    fontSizeRegex.find(text)?.let { m ->
                        val raw = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toIntOrNull()
                        if (raw != null && raw in 9..14) {
                            footnoteSize = raw
                            logs += "تم تطبيق حجم خط الحاشية من الدليل: ${raw}pt"
                        }
                    }
                    if (category == ExtractedRuleCategory.FOOTNOTES) {
                        footnoteNote = text.take(140)
                    }
                }
            }

            if (lower.contains("ترقيم الصفحة") || lower.contains("أرقام الصفحات") || lower.contains("page number")) {
                pagePos = when {
                    lower.contains("أعلى") || lower.contains("top") -> PageNumberPosition.TOP_CENTER
                    lower.contains("يمين") || lower.contains("right") -> PageNumberPosition.BOTTOM_RIGHT
                    lower.contains("يسار") || lower.contains("left") -> PageNumberPosition.BOTTOM_LEFT
                    else -> PageNumberPosition.BOTTOM_CENTER
                }
                pagePosMatched = true
                logs += "تم تطبيق موضع ترقيم الصفحات: ${pagePos.labelAr}"
            }
        }

        val usedDefaults = !(fontMatched && sizeMatched && spacingMatched && marginMatched && pagePosMatched)
        if (!fontMatched) logs += "افتراضي — الخط العربي: $bodyFont"
        if (!sizeMatched) logs += "افتراضي — حجم خط المتن: ${bodySize}pt"
        if (!spacingMatched) logs += "افتراضي — تباعد الأسطر: $spacing"
        if (!marginMatched) logs += "افتراضي — الهوامش: $marginCm سم"
        if (!pagePosMatched) logs += "افتراضي — موضع ترقيم الصفحات: ${pagePos.labelAr}"

        return ExportFormattingConfig(
            bodyFontFamily = bodyFont,
            latinFontFamily = "Times New Roman",
            bodyFontSizePt = bodySize,
            footnoteFontSizePt = footnoteSize,
            heading1SizePt = h1Size,
            heading2SizePt = h2Size,
            heading3SizePt = h3Size,
            lineSpacingMultiplier = spacing,
            marginTopCm = marginCm,
            marginBottomCm = marginCm,
            marginRightCm = marginCm,
            marginLeftCm = marginCm,
            pageNumberPosition = pagePos,
            footnoteFormatNote = footnoteNote,
            usedDefaults = usedDefaults,
            appliedRulesLog = logs.distinct()
        )
    }
}

data class ExportAppendix(
    val title: String,
    val content: String
)

data class ExportDocumentPayload(
    val project: ResearchProject,
    val researcherName: String,
    val exportDateLabel: String,
    val outlineNodes: List<OutlineNode>,
    val sections: List<DocumentSection>,
    val footnotes: List<FootnoteRecord>,
    val sources: List<SourceRecord>,
    val citationStyle: CitationStyle = CitationStyle.FOOTNOTE_CLASSIC,
    val formattingConfig: ExportFormattingConfig = ExportFormattingConfig(),
    val appendices: List<ExportAppendix> = emptyList()
)

data class ExportValidationReport(
    val isValid: Boolean,
    val status: ExportStatus,
    val checks: List<String>,
    val errorMessage: String? = null,
    val details: Map<String, Int> = emptyMap()
)

data class ExportResult(
    val record: ExportRecord,
    val validation: ExportValidationReport,
    val fileSizeBytes: Long
)

sealed class ExportInlineSegment {
    data class Text(val value: String) : ExportInlineSegment()
    data class FootnoteRef(val footnoteId: String, val wordFootnoteId: Int) : ExportInlineSegment()
}

sealed class ExportBodyBlock {
    data class Paragraph(val segments: List<ExportInlineSegment>, val isQuotation: Boolean = false) : ExportBodyBlock()
    data class Table(val rows: List<List<String>>) : ExportBodyBlock()
}

data class AssembledChapterSection(
    val headingLevel: Int,
    val title: String,
    val blocks: List<ExportBodyBlock>,
    val isAppendix: Boolean = false
)

data class AssembledFootnoteItem(
    val wordFootnoteId: Int,
    val sourceFootnoteId: String,
    val formattedText: String
)

data class AssembledExportDocument(
    val title: String,
    val researcherName: String,
    val institutionLine: String,
    val degreeLine: String,
    val disciplineLine: String,
    val dateLine: String,
    val tocTitle: String,
    val chapters: List<AssembledChapterSection>,
    val footnotes: List<AssembledFootnoteItem>,
    val bibliographyTitle: String,
    val bibliographyEntries: List<String>,
    val appendices: List<AssembledChapterSection>,
    val formattingConfig: ExportFormattingConfig
)

object ExportDocumentAssembler {

    fun assemble(payload: ExportDocumentPayload): AssembledExportDocument {
        val orderedSections = orderSectionsByOutline(payload.outlineNodes, payload.sections)
        val sourceById = payload.sources.associateBy { it.resolvedSourceId() }

        val assembledFootnotes = mutableListOf<AssembledFootnoteItem>()
        val fnNumberByOriginalId = mutableMapOf<String, Int>()
        var nextFootnoteWordId = 1

        val allOrderedRawFootnotes = mutableListOf<FootnoteRecord>()
        for ((section, _) in orderedSections) {
            val orderedForSection = FootnoteAnchorEngine.orderedSectionFootnotes(
                sectionId = section.id,
                content = section.content,
                footnotes = payload.footnotes
            )
            allOrderedRawFootnotes += orderedForSection
        }

        // Also include any footnotes whose sectionId might not match above
        val seenFnIds = allOrderedRawFootnotes.map { it.resolvedFootnoteId() }.toSet()
        for (fn in payload.footnotes) {
            val fid = fn.resolvedFootnoteId()
            if (fid !in seenFnIds) {
                allOrderedRawFootnotes += fn
            }
        }

        val citedSourcesSoFar = mutableSetOf<String>()
        var previousFootnote: FootnoteRecord? = null
        for (fn in allOrderedRawFootnotes) {
            val fid = fn.resolvedFootnoteId()
            if (fid in fnNumberByOriginalId) continue
            val wordId = nextFootnoteWordId++
            fnNumberByOriginalId[fid] = wordId

            val src = fn.sourceId?.takeIf { it.isNotBlank() }?.let { sourceById[it] }
            val formatted = CitationFormatter.formatFootnote(
                footnote = fn,
                source = src,
                style = payload.citationStyle,
                previousFootnote = previousFootnote,
                previouslyCitedSourceIds = citedSourcesSoFar
            )
            fn.sourceId?.takeIf { it.isNotBlank() }?.let { citedSourcesSoFar.add(it) }
            previousFootnote = fn

            assembledFootnotes += AssembledFootnoteItem(
                wordFootnoteId = wordId,
                sourceFootnoteId = fid,
                formattedText = formatted
            )
        }

        val emittedWordFootnoteIds = mutableSetOf<Int>()
        val chapters = mutableListOf<AssembledChapterSection>()
        val sectionAppendices = mutableListOf<AssembledChapterSection>()

        for ((section, headingLevel) in orderedSections) {
            val blocks = parseContentBlocks(
                content = section.content,
                fnNumberByOriginalId = fnNumberByOriginalId,
                emittedWordFootnoteIds = emittedWordFootnoteIds
            ).toMutableList()

            // Attach any footnotes belonging to this section that lacked an inline [[fn:...]] marker
            val sectionFootnotes = allOrderedRawFootnotes.filter { it.sectionId == section.id }
            val unanchored = sectionFootnotes.mapNotNull { fn ->
                val wid = fnNumberByOriginalId[fn.resolvedFootnoteId()] ?: return@mapNotNull null
                if (wid !in emittedWordFootnoteIds) fn.resolvedFootnoteId() to wid else null
            }
            if (unanchored.isNotEmpty()) {
                val refs = unanchored.map { (fid, wid) ->
                    emittedWordFootnoteIds.add(wid)
                    ExportInlineSegment.FootnoteRef(fid, wid)
                }
                if (blocks.isNotEmpty() && blocks.last() is ExportBodyBlock.Paragraph) {
                    val last = blocks.removeAt(blocks.lastIndex) as ExportBodyBlock.Paragraph
                    blocks.add(last.copy(segments = last.segments + refs))
                } else {
                    blocks.add(ExportBodyBlock.Paragraph(segments = refs))
                }
            }

            val isAppendixSection = section.title.trim().startsWith("ملحق") ||
                section.title.contains("الملاحق")
            val assembledSection = AssembledChapterSection(
                headingLevel = headingLevel,
                title = section.title.ifBlank { "مبحث غير معنون" },
                blocks = blocks,
                isAppendix = isAppendixSection
            )
            if (isAppendixSection) {
                sectionAppendices += assembledSection
            } else {
                chapters += assembledSection
            }
        }

        // Remove any footnote that could not be anchored anywhere (ensuring strict 1:1 parity)
        val anchoredFootnotes = assembledFootnotes.filter { it.wordFootnoteId in emittedWordFootnoteIds }

        val bibResult = BibliographyGenerator.generateBibliography(
            footnotes = payload.footnotes,
            librarySources = payload.sources,
            style = payload.citationStyle
        )
        val bibEntries = if (bibResult.entries.isNotEmpty()) {
            bibResult.entries.mapIndexed { idx, entry -> "${idx + 1}. ${entry.formattedEntry}" }
        } else {
            // Fallback: list verified library sources if no source-linked footnotes exist
            payload.sources.mapIndexed { idx, src ->
                "${idx + 1}. ${BibliographyGenerator.formatBibliographyEntry(src, payload.citationStyle)}"
            }
        }

        val explicitAppendices = payload.appendices.map { app ->
            AssembledChapterSection(
                headingLevel = 2,
                title = app.title,
                blocks = parseContentBlocks(app.content, fnNumberByOriginalId, mutableSetOf()),
                isAppendix = true
            )
        }

        val institutionParts = listOfNotNull(
            payload.project.university?.takeIf { it.isNotBlank() },
            payload.project.college?.takeIf { it.isNotBlank() },
            payload.project.department?.takeIf { it.isNotBlank() }
        )

        return AssembledExportDocument(
            title = payload.project.title.ifBlank { "مشروع بحث أكاديمي" },
            researcherName = payload.researcherName.ifBlank { "الباحث" },
            institutionLine = institutionParts.joinToString(" — "),
            degreeLine = payload.project.degreeEnum().labelAr,
            disciplineLine = buildString {
                append(payload.project.disciplineEnum().labelAr)
                payload.project.subDiscipline?.takeIf { it.isNotBlank() }?.let {
                    append(" — $it")
                }
            },
            dateLine = payload.exportDateLabel,
            tocTitle = "فهرس المحتويات",
            chapters = chapters,
            footnotes = anchoredFootnotes,
            bibliographyTitle = "قائمة المصادر والمراجع",
            bibliographyEntries = bibEntries,
            appendices = sectionAppendices + explicitAppendices,
            formattingConfig = payload.formattingConfig
        )
    }

    private fun orderSectionsByOutline(
        outlineNodes: List<OutlineNode>,
        sections: List<DocumentSection>
    ): List<Pair<DocumentSection, Int>> {
        if (sections.isEmpty()) return emptyList()
        if (outlineNodes.isEmpty()) return sections.map { it to 1 }

        val byParent = outlineNodes.groupBy { it.parentId ?: "" }
        val orderedNodes = mutableListOf<OutlineNode>()
        fun dfs(parentId: String) {
            val children = byParent[parentId].orEmpty().sortedBy { it.orderIndex }
            for (child in children) {
                orderedNodes += child
                dfs(child.id)
            }
        }
        dfs("")
        // Include any disconnected nodes
        val visitedIds = orderedNodes.map { it.id }.toSet()
        outlineNodes.sortedBy { it.orderIndex }.forEach {
            if (it.id !in visitedIds) orderedNodes += it
        }

        val sectionById = sections.associateBy { it.id }
        val sectionByOutlineId = sections.filter { !it.outlineNodeId.isNullOrBlank() }
            .associateBy { it.outlineNodeId!! }

        val usedSectionIds = mutableSetOf<String>()
        val result = mutableListOf<Pair<DocumentSection, Int>>()

        for (node in orderedNodes) {
            val matched = node.linkedSectionId?.let { sectionById[it] }
                ?: sectionByOutlineId[node.id]
            if (matched != null && matched.id !in usedSectionIds) {
                usedSectionIds.add(matched.id)
                val level = when (node.levelEnum()) {
                    OutlineLevel.PART, OutlineLevel.CHAPTER -> 1
                    OutlineLevel.SECTION -> 2
                    OutlineLevel.SUBSECTION, OutlineLevel.BRANCH -> 3
                }
                result += matched to level
            }
        }

        for (sec in sections) {
            if (sec.id !in usedSectionIds) {
                result += sec to 1
            }
        }
        return result
    }

    private fun parseContentBlocks(
        content: String,
        fnNumberByOriginalId: Map<String, Int>,
        emittedWordFootnoteIds: MutableSet<Int>
    ): List<ExportBodyBlock> {
        if (content.isBlank()) return emptyList()
        val lines = content.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<ExportBodyBlock>()
        var i = 0
        while (i < lines.size) {
            val rawLine = lines[i]
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }
            // Detect Markdown-style table
            if (trimmed.startsWith("|") && trimmed.endsWith("|") && trimmed.count { it == '|' } >= 2) {
                val tableRows = mutableListOf<List<String>>()
                while (i < lines.size) {
                    val tLine = lines[i].trim()
                    if (!tLine.startsWith("|") || !tLine.endsWith("|")) break
                    val cells = tLine.trim('|').split("|").map { it.trim() }
                    val isSeparator = cells.all { it.matches(Regex("^:?-{2,}:?$")) }
                    if (!isSeparator) {
                        tableRows += cells
                    }
                    i++
                }
                if (tableRows.isNotEmpty()) {
                    blocks += ExportBodyBlock.Table(tableRows)
                }
                continue
            }

            val isQuotation = trimmed.startsWith(">") ||
                (trimmed.startsWith("«") && (trimmed.endsWith("»") || trimmed.contains("»")))
            val cleanedText = if (trimmed.startsWith(">")) trimmed.drop(1).trim() else trimmed

            val segments = parseInlineSegments(
                text = cleanedText,
                fnNumberByOriginalId = fnNumberByOriginalId,
                emittedWordFootnoteIds = emittedWordFootnoteIds
            )
            blocks += ExportBodyBlock.Paragraph(segments = segments, isQuotation = isQuotation)
            i++
        }
        return blocks
    }

    private fun parseInlineSegments(
        text: String,
        fnNumberByOriginalId: Map<String, Int>,
        emittedWordFootnoteIds: MutableSet<Int>
    ): List<ExportInlineSegment> {
        val segments = mutableListOf<ExportInlineSegment>()
        var lastIndex = 0
        for (match in FootnoteAnchorEngine.MARKER_REGEX.findAll(text)) {
            if (match.range.first > lastIndex) {
                segments += ExportInlineSegment.Text(text.substring(lastIndex, match.range.first))
            }
            val fid = match.groupValues[1]
            val wordId = fnNumberByOriginalId[fid]
            if (wordId != null) {
                emittedWordFootnoteIds.add(wordId)
                segments += ExportInlineSegment.FootnoteRef(footnoteId = fid, wordFootnoteId = wordId)
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            segments += ExportInlineSegment.Text(text.substring(lastIndex))
        }
        return segments
    }
}
