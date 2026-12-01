package com.example.data.export

import com.example.domain.model.AssembledChapterSection
import com.example.domain.model.AssembledExportDocument
import com.example.domain.model.ExportBodyBlock
import com.example.domain.model.ExportDocumentAssembler
import com.example.domain.model.ExportDocumentPayload
import com.example.domain.model.ExportFormattingConfig
import com.example.domain.model.ExportInlineSegment
import com.example.domain.model.ExportStatus
import com.example.domain.model.ExportValidationReport
import com.example.domain.model.PageNumberPosition
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

object WordDocxExporter {

    val REQUIRED_OOXML_PARTS: List<String> = listOf(
        "[Content_Types].xml",
        "_rels/.rels",
        "word/document.xml",
        "word/_rels/document.xml.rels",
        "word/footnotes.xml",
        "word/_rels/footnotes.xml.rels",
        "word/settings.xml",
        "word/styles.xml",
        "word/fontTable.xml"
    )

    private val latinRunRegex = Regex("""[A-Za-z][A-Za-z0-9\-_.:/]*(?:\s+[A-Za-z][A-Za-z0-9\-_.:/]*)*""")

    fun exportToFile(
        payload: ExportDocumentPayload,
        outputFile: File
    ): ExportValidationReport {
        val assembled = ExportDocumentAssembler.assemble(payload)
        val bytes = buildDocxBytes(assembled)
        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos ->
            fos.write(bytes)
            fos.flush()
        }
        return validateDocx(outputFile, expectedFootnoteCount = assembled.footnotes.size)
    }

    fun buildDocxBytes(doc: AssembledExportDocument): ByteArray {
        val baos = ByteArrayOutputStream()
        val useTopPageNumber = doc.formattingConfig.pageNumberPosition == PageNumberPosition.TOP_CENTER

        ZipOutputStream(baos).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", buildContentTypesXml(useTopPageNumber))
            writeZipEntry(zos, "_rels/.rels", buildRootRelsXml())
            writeZipEntry(zos, "word/_rels/document.xml.rels", buildDocumentRelsXml(useTopPageNumber))
            writeZipEntry(zos, "word/_rels/footnotes.xml.rels", buildFootnotesRelsXml())
            writeZipEntry(zos, "word/settings.xml", buildSettingsXml())
            writeZipEntry(zos, "word/styles.xml", buildStylesXml(doc.formattingConfig))
            writeZipEntry(zos, "word/fontTable.xml", buildFontTableXml(doc.formattingConfig))
            writeZipEntry(zos, "word/footnotes.xml", buildFootnotesXml(doc))
            if (useTopPageNumber) {
                writeZipEntry(zos, "word/header1.xml", buildPageNumberHeaderFooterXml(doc.formattingConfig, isHeader = true))
            } else {
                writeZipEntry(zos, "word/footer1.xml", buildPageNumberHeaderFooterXml(doc.formattingConfig, isHeader = false))
            }
            writeZipEntry(zos, "word/document.xml", buildDocumentXml(doc, useTopPageNumber))
        }
        return baos.toByteArray()
    }

    fun validateDocx(
        file: File,
        expectedFootnoteCount: Int? = null
    ): ExportValidationReport {
        if (!file.exists() || file.length() == 0L) {
            return ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = listOf("فحص وجود الملف: غير موجود أو فارغ (${file.name})"),
                errorMessage = "ملف Word غير موجود أو فارغ."
            )
        }
        return validateDocxBytes(file.readBytes(), expectedFootnoteCount)
    }

    fun validateDocxBytes(
        bytes: ByteArray,
        expectedFootnoteCount: Int? = null
    ): ExportValidationReport {
        val checks = mutableListOf<String>()
        val entries = linkedMapOf<String, ByteArray>()

        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        entries[entry.name] = zis.readBytes()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            if (entries.isEmpty()) {
                checks += "فحص أرشيف ZIP: الملف لا يحتوي على أي أجزاء صالحة"
                return ExportValidationReport(
                    isValid = false,
                    status = ExportStatus.FAILED,
                    checks = checks,
                    errorMessage = "أرشيف DOCX تالف أو فارغ."
                )
            }
            checks += "فحص سلامة أرشيف ZIP: صالح (${entries.size} جزءاً)"
        } catch (e: Exception) {
            checks += "فحص سلامة أرشيف ZIP: فشل (${e.localizedMessage ?: "خطأ في قراءة ZIP"})"
            return ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = checks,
                errorMessage = "فشل فتح ملف DOCX كأرشيف ZIP صالح: ${e.localizedMessage}"
            )
        }

        val missingParts = REQUIRED_OOXML_PARTS.filter { it !in entries }
        if (missingParts.isNotEmpty()) {
            val missingLabel = missingParts.joinToString(", ")
            checks += "فحص أجزاء OOXML المطلوبة (9 أجزاء): مفقود [$missingLabel]"
            return ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = checks,
                errorMessage = "أجزاء OOXML مطلوبة مفقودة: $missingLabel"
            )
        }
        checks += "فحص أجزاء OOXML المطلوبة (9 أجزاء): مكتملة"

        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
            }
            val builder = factory.newDocumentBuilder()
            val docXml = builder.parse(ByteArrayInputStream(entries.getValue("word/document.xml")))
            val footnotesXml = builder.parse(ByteArrayInputStream(entries.getValue("word/footnotes.xml")))

            val paragraphCount = docXml.getElementsByTagNameNS("*", "p").length
            if (paragraphCount <= 0) {
                checks += "فحص عدد الفقرات في document.xml: صفر"
                return ExportValidationReport(
                    isValid = false,
                    status = ExportStatus.FAILED,
                    checks = checks,
                    errorMessage = "عدد الفقرات في word/document.xml يساوي صفراً."
                )
            }
            checks += "فحص الفقرات في document.xml: $paragraphCount فقرة"

            val docRefNodes = docXml.getElementsByTagNameNS("*", "footnoteReference")
            val docRefIds = mutableListOf<Int>()
            for (i in 0 until docRefNodes.length) {
                val el = docRefNodes.item(i) as? Element ?: continue
                val idAttr = el.getAttributeNS("*", "id").ifBlank { el.getAttribute("w:id") }
                idAttr.toIntOrNull()?.let { docRefIds += it }
            }

            val fnNodes = footnotesXml.getElementsByTagNameNS("*", "footnote")
            val fnEntryIds = mutableListOf<Int>()
            for (i in 0 until fnNodes.length) {
                val el = fnNodes.item(i) as? Element ?: continue
                val typeAttr = el.getAttributeNS("*", "type").ifBlank { el.getAttribute("w:type") }
                if (typeAttr == "separator" || typeAttr == "continuationSeparator") continue
                val idAttr = el.getAttributeNS("*", "id").ifBlank { el.getAttribute("w:id") }
                val idVal = idAttr.toIntOrNull()
                if (idVal != null && idVal > 0) {
                    fnEntryIds += idVal
                }
            }

            if (docRefIds.size != fnEntryIds.size || docRefIds.toSet() != fnEntryIds.toSet()) {
                checks += "فحص تطابق الهوامش: إشارات المتن (${docRefIds.size}) لا تطابق footnotes.xml (${fnEntryIds.size})"
                return ExportValidationReport(
                    isValid = false,
                    status = ExportStatus.FAILED,
                    checks = checks,
                    errorMessage = "عدم تطابق عدد أو أرقام الهوامش بين document.xml (${docRefIds.size}) و footnotes.xml (${fnEntryIds.size}).",
                    details = mapOf(
                        "paragraphs" to paragraphCount,
                        "footnoteRefs" to docRefIds.size,
                        "footnoteEntries" to fnEntryIds.size
                    )
                )
            }

            if (expectedFootnoteCount != null && docRefIds.size != expectedFootnoteCount) {
                checks += "فحص عدد الهوامش المتوقع: متوقع $expectedFootnoteCount، موجود ${docRefIds.size}"
                return ExportValidationReport(
                    isValid = false,
                    status = ExportStatus.FAILED,
                    checks = checks,
                    errorMessage = "عدد الهوامش المصدّرة (${docRefIds.size}) لا يطابق العدد المتوقع ($expectedFootnoteCount)."
                )
            }

            checks += "فحص تطابق الهوامش الحقيقية: ${docRefIds.size} إشارة في المتن تطابق ${fnEntryIds.size} حاشية في footnotes.xml"

            val bidiCount = docXml.getElementsByTagNameNS("*", "bidi").length
            checks += "فحص اتجاه العربية RTL (<w:bidi/>): $bidiCount موضعاً"

            ExportValidationReport(
                isValid = true,
                status = ExportStatus.SUCCESS,
                checks = checks,
                errorMessage = null,
                details = mapOf(
                    "parts" to entries.size,
                    "paragraphs" to paragraphCount,
                    "footnoteRefs" to docRefIds.size,
                    "footnoteEntries" to fnEntryIds.size,
                    "bidiElements" to bidiCount
                )
            )
        } catch (e: Exception) {
            checks += "فحص بنية XML الداخلية: فشل (${e.localizedMessage ?: "XML غير صالح"})"
            ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = checks,
                errorMessage = "ملف XML غير صالح داخل DOCX: ${e.localizedMessage}"
            )
        }
    }

    private fun writeZipEntry(zos: ZipOutputStream, path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun buildContentTypesXml(useTopPageNumber: Boolean): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        appendLine("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        appendLine("""  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        appendLine("""  <Default Extension="xml" ContentType="application/xml"/>""")
        appendLine("""  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
        appendLine("""  <Override PartName="/word/footnotes.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footnotes+xml"/>""")
        appendLine("""  <Override PartName="/word/settings.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml"/>""")
        appendLine("""  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""")
        appendLine("""  <Override PartName="/word/fontTable.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.fontTable+xml"/>""")
        if (useTopPageNumber) {
            appendLine("""  <Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>""")
        } else {
            appendLine("""  <Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private fun buildDocumentRelsXml(useTopPageNumber: Boolean): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        appendLine("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        appendLine("""  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        appendLine("""  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/settings" Target="settings.xml"/>""")
        appendLine("""  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footnotes" Target="footnotes.xml"/>""")
        appendLine("""  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/fontTable" Target="fontTable.xml"/>""")
        if (useTopPageNumber) {
            appendLine("""  <Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>""")
        } else {
            appendLine("""  <Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>""")
        }
        append("""</Relationships>""")
    }

    private fun buildFootnotesRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>"""

    private fun buildSettingsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:settings xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:updateFields w:val="true"/>
  <w:defaultTabStop w:val="720"/>
  <w:footnotePr>
    <w:numFmt w:val="decimal"/>
  </w:footnotePr>
</w:settings>"""

    private fun buildFontTableXml(config: ExportFormattingConfig): String {
        val arabicFont = escapeXml(config.bodyFontFamily)
        val latinFont = escapeXml(config.latinFontFamily)
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:fonts xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:font w:name="$arabicFont">
    <w:charset w:val="B2"/>
    <w:family w:val="roman"/>
    <w:pitch w:val="variable"/>
  </w:font>
  <w:font w:name="$latinFont">
    <w:charset w:val="00"/>
    <w:family w:val="roman"/>
    <w:pitch w:val="variable"/>
  </w:font>
</w:fonts>"""
    }

    private fun buildStylesXml(config: ExportFormattingConfig): String {
        val arFont = escapeXml(config.bodyFontFamily)
        val latFont = escapeXml(config.latinFontFamily)
        val bodySz = config.bodyHalfPoints()
        val fnSz = config.footnoteHalfPoints()
        val h1Sz = config.headingHalfPoints(1)
        val h2Sz = config.headingHalfPoints(2)
        val h3Sz = config.headingHalfPoints(3)
        val lineVal = config.ooxmlLineSpacing()

        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/>
        <w:sz w:val="$bodySz"/>
        <w:szCs w:val="$bodySz"/>
        <w:lang w:val="en-US" w:bidi="ar-TN"/>
      </w:rPr>
    </w:rPrDefault>
    <w:pPrDefault>
      <w:pPr>
        <w:bidi/>
        <w:spacing w:line="$lineVal" w:lineRule="auto" w:after="160"/>
      </w:pPr>
    </w:pPrDefault>
  </w:docDefaults>
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:pPr><w:bidi/><w:jc w:val="both"/><w:spacing w:line="$lineVal" w:lineRule="auto" w:after="160"/></w:pPr>
    <w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/><w:sz w:val="$bodySz"/><w:szCs w:val="$bodySz"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/>
    <w:basedOn w:val="Normal"/>
    <w:next w:val="Normal"/>
    <w:pPr><w:keepNext/><w:bidi/><w:jc w:val="start"/><w:spacing w:before="280" w:after="160"/><w:outlineLvl w:val="0"/></w:pPr>
    <w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/><w:b/><w:bCs/><w:color w:val="122B3F"/><w:sz w:val="$h1Sz"/><w:szCs w:val="$h1Sz"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading2">
    <w:name w:val="heading 2"/>
    <w:basedOn w:val="Normal"/>
    <w:next w:val="Normal"/>
    <w:pPr><w:keepNext/><w:bidi/><w:jc w:val="start"/><w:spacing w:before="220" w:after="120"/><w:outlineLvl w:val="1"/></w:pPr>
    <w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/><w:b/><w:bCs/><w:color w:val="1B5E4A"/><w:sz w:val="$h2Sz"/><w:szCs w:val="$h2Sz"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading3">
    <w:name w:val="heading 3"/>
    <w:basedOn w:val="Normal"/>
    <w:next w:val="Normal"/>
    <w:pPr><w:keepNext/><w:bidi/><w:jc w:val="start"/><w:spacing w:before="180" w:after="100"/><w:outlineLvl w:val="2"/></w:pPr>
    <w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/><w:b/><w:bCs/><w:sz w:val="$h3Sz"/><w:szCs w:val="$h3Sz"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Quote">
    <w:name w:val="Quote"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:bidi/><w:ind w:start="720" w:end="720"/><w:spacing w:before="120" w:after="120" w:line="288" w:lineRule="auto"/></w:pPr>
    <w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/><w:sz w:val="${(bodySz - 2).coerceAtLeast(20)}"/><w:szCs w:val="${(bodySz - 2).coerceAtLeast(20)}"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="FootnoteText">
    <w:name w:val="footnote text"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:bidi/><w:spacing w:line="240" w:lineRule="auto" w:after="60"/></w:pPr>
    <w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/><w:sz w:val="$fnSz"/><w:szCs w:val="$fnSz"/></w:rPr>
  </w:style>
  <w:style w:type="character" w:styleId="FootnoteReference">
    <w:name w:val="footnote reference"/>
    <w:rPr><w:vertAlign w:val="superscript"/></w:rPr>
  </w:style>
</w:styles>"""
    }

    private fun buildPageNumberHeaderFooterXml(
        config: ExportFormattingConfig,
        isHeader: Boolean
    ): String {
        val rootTag = if (isHeader) "w:hdr" else "w:ftr"
        val jcVal = when (config.pageNumberPosition) {
            PageNumberPosition.BOTTOM_CENTER, PageNumberPosition.TOP_CENTER -> "center"
            PageNumberPosition.BOTTOM_RIGHT -> "right"
            PageNumberPosition.BOTTOM_LEFT -> "left"
        }
        val arFont = escapeXml(config.bodyFontFamily)
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<$rootTag xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:p>
    <w:pPr><w:bidi/><w:jc w:val="$jcVal"/></w:pPr>
    <w:fldSimple w:instr="PAGE">
      <w:r>
        <w:rPr><w:rFonts w:ascii="$arFont" w:hAnsi="$arFont" w:cs="$arFont"/><w:sz w:val="22"/><w:szCs w:val="22"/></w:rPr>
        <w:t>1</w:t>
      </w:r>
    </w:fldSimple>
  </w:p>
</$rootTag>"""
    }

    private fun buildFootnotesXml(doc: AssembledExportDocument): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        appendLine("""<w:footnotes xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""")
        appendLine("""  <w:footnote w:type="separator" w:id="-1">""")
        appendLine("""    <w:p><w:r><w:separator/></w:r></w:p>""")
        appendLine("""  </w:footnote>""")
        appendLine("""  <w:footnote w:type="continuationSeparator" w:id="0">""")
        appendLine("""    <w:p><w:r><w:continuationSeparator/></w:r></w:p>""")
        appendLine("""  </w:footnote>""")

        for (item in doc.footnotes) {
            appendLine("""  <w:footnote w:id="${item.wordFootnoteId}">""")
            appendLine("""    <w:p>""")
            appendLine("""      <w:pPr><w:pStyle w:val="FootnoteText"/><w:bidi/></w:pPr>""")
            appendLine("""      <w:r><w:rPr><w:rStyle w:val="FootnoteReference"/></w:rPr><w:footnoteRef/></w:r>""")
            appendLine("""      <w:r><w:rPr><w:rtl/></w:rPr><w:t xml:space="preserve"> </w:t></w:r>""")
            append(renderMixedDirectionRuns(item.formattedText, doc.formattingConfig, bold = false))
            appendLine("""    </w:p>""")
            appendLine("""  </w:footnote>""")
        }

        append("""</w:footnotes>""")
    }

    private fun buildDocumentXml(
        doc: AssembledExportDocument,
        useTopPageNumber: Boolean
    ): String = buildString {
        val cfg = doc.formattingConfig
        appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        appendLine("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        appendLine("""  <w:body>""")

        // 1. Title Page
        if (doc.institutionLine.isNotBlank()) {
            append(buildSimpleRtlParagraph(doc.institutionLine, cfg, jc = "center", bold = true, fontSizeHalfPt = 32, spaceAfter = 400))
        }
        append(buildSimpleRtlParagraph(doc.degreeLine, cfg, jc = "center", bold = true, fontSizeHalfPt = 28, spaceAfter = 600))
        append(buildSimpleRtlParagraph(doc.title, cfg, jc = "center", bold = true, fontSizeHalfPt = 40, spaceAfter = 600))
        append(buildSimpleRtlParagraph(doc.disciplineLine, cfg, jc = "center", bold = false, fontSizeHalfPt = 28, spaceAfter = 500))
        append(buildSimpleRtlParagraph("إعداد الباحث: ${doc.researcherName}", cfg, jc = "center", bold = true, fontSizeHalfPt = 30, spaceAfter = 300))
        append(buildSimpleRtlParagraph("تاريخ الإخراج: ${doc.dateLine}", cfg, jc = "center", bold = false, fontSizeHalfPt = 26, spaceAfter = 200))
        appendLine("""    <w:p><w:r><w:br w:type="page"/></w:r></w:p>""")

        // 2. Table of Contents
        append(buildHeadingParagraph(doc.tocTitle, level = 1, config = cfg))
        appendLine("""    <w:p>""")
        appendLine("""      <w:pPr><w:bidi/></w:pPr>""")
        appendLine("""      <w:fldSimple w:instr="TOC \o &quot;1-3&quot; \h \z \u">""")
        appendLine("""        <w:r><w:rPr><w:rtl/></w:rPr><w:t>حدّث الحقل في Microsoft Word لعرض أرقام الصفحات.</w:t></w:r>""")
        appendLine("""      </w:fldSimple>""")
        appendLine("""    </w:p>""")
        appendLine("""    <w:p><w:r><w:br w:type="page"/></w:r></w:p>""")

        // 3. Chapters and Sections
        for (chapter in doc.chapters) {
            appendChapterSection(this, chapter, cfg)
        }

        // 4. Bibliography
        if (doc.bibliographyEntries.isNotEmpty()) {
            appendLine("""    <w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
            append(buildHeadingParagraph(doc.bibliographyTitle, level = 1, config = cfg))
            for (entry in doc.bibliographyEntries) {
                append(buildMixedParagraph(listOf(ExportInlineSegment.Text(entry)), cfg, isQuotation = false))
            }
        }

        // 5. Appendices
        if (doc.appendices.isNotEmpty()) {
            appendLine("""    <w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
            append(buildHeadingParagraph("الملاحق", level = 1, config = cfg))
            for (appendix in doc.appendices) {
                appendChapterSection(this, appendix, cfg)
            }
        }

        // 6. Section Properties (A4 page, margins, page numbering, RTL)
        val headerOrFooterRef = if (useTopPageNumber) {
            """<w:headerReference w:type="default" r:id="rId5"/>"""
        } else {
            """<w:footerReference w:type="default" r:id="rId5"/>"""
        }
        appendLine("""    <w:sectPr>""")
        appendLine("""      $headerOrFooterRef""")
        appendLine("""      <w:pgSz w:w="11906" w:h="16838"/>""")
        appendLine("""      <w:pgMar w:top="${cfg.marginTopTwips()}" w:right="${cfg.marginRightTwips()}" w:bottom="${cfg.marginBottomTwips()}" w:left="${cfg.marginLeftTwips()}" w:header="708" w:footer="708" w:gutter="0"/>""")
        appendLine("""      <w:bidi/>""")
        appendLine("""    </w:sectPr>""")
        appendLine("""  </w:body>""")
        append("""</w:document>""")
    }

    private fun appendChapterSection(
        sb: StringBuilder,
        chapter: AssembledChapterSection,
        cfg: ExportFormattingConfig
    ) {
        sb.append(buildHeadingParagraph(chapter.title, level = chapter.headingLevel, config = cfg))
        for (block in chapter.blocks) {
            when (block) {
                is ExportBodyBlock.Paragraph -> {
                    sb.append(buildMixedParagraph(block.segments, cfg, block.isQuotation))
                }
                is ExportBodyBlock.Table -> {
                    sb.append(buildTableXml(block.rows, cfg))
                }
            }
        }
    }

    private fun buildSimpleRtlParagraph(
        text: String,
        cfg: ExportFormattingConfig,
        jc: String,
        bold: Boolean,
        fontSizeHalfPt: Int,
        spaceAfter: Int
    ): String = buildString {
        val arFont = escapeXml(cfg.bodyFontFamily)
        val latFont = escapeXml(cfg.latinFontFamily)
        appendLine("""    <w:p>""")
        appendLine("""      <w:pPr><w:bidi/><w:jc w:val="$jc"/><w:spacing w:after="$spaceAfter" w:line="${cfg.ooxmlLineSpacing()}" w:lineRule="auto"/></w:pPr>""")
        appendLine("""      <w:r>""")
        append("""        <w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/>""")
        if (bold) append("<w:b/><w:bCs/>")
        append("""<w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/><w:rtl/></w:rPr>""")
        appendLine()
        appendLine("""        <w:t xml:space="preserve">${escapeXml(text)}</w:t>""")
        appendLine("""      </w:r>""")
        appendLine("""    </w:p>""")
    }

    private fun buildHeadingParagraph(
        title: String,
        level: Int,
        config: ExportFormattingConfig
    ): String = buildString {
        val styleId = when (level) {
            1 -> "Heading1"
            2 -> "Heading2"
            else -> "Heading3"
        }
        appendLine("""    <w:p>""")
        appendLine("""      <w:pPr><w:pStyle w:val="$styleId"/><w:bidi/></w:pPr>""")
        append(renderMixedDirectionRuns(title, config, bold = true))
        appendLine("""    </w:p>""")
    }

    private fun buildMixedParagraph(
        segments: List<ExportInlineSegment>,
        config: ExportFormattingConfig,
        isQuotation: Boolean
    ): String = buildString {
        appendLine("""    <w:p>""")
        append("""      <w:pPr>""")
        if (isQuotation) {
            append("""<w:pStyle w:val="Quote"/>""")
        }
        append("""<w:bidi/><w:spacing w:line="${config.ooxmlLineSpacing()}" w:lineRule="auto" w:after="160"/>""")
        if (isQuotation) {
            append("""<w:ind w:start="720" w:end="720"/>""")
        }
        appendLine("""</w:pPr>""")
        for (segment in segments) {
            when (segment) {
                is ExportInlineSegment.Text -> {
                    append(renderMixedDirectionRuns(segment.value, config, bold = false))
                }
                is ExportInlineSegment.FootnoteRef -> {
                    appendLine("""      <w:r><w:rPr><w:rStyle w:val="FootnoteReference"/></w:rPr><w:footnoteReference w:id="${segment.wordFootnoteId}"/></w:r>""")
                }
            }
        }
        appendLine("""    </w:p>""")
    }

    private fun buildTableXml(rows: List<List<String>>, config: ExportFormattingConfig): String = buildString {
        if (rows.isEmpty()) return@buildString
        val colCount = rows.maxOf { it.size }.coerceAtLeast(1)
        val cellWidth = (9000 / colCount).coerceAtLeast(1200)
        appendLine("""    <w:tbl>""")
        appendLine("""      <w:tblPr>""")
        appendLine("""        <w:tblW w:w="9000" w:type="dxa"/>""")
        appendLine("""        <w:bidiVisual/>""")
        appendLine("""        <w:tblBorders>""")
        appendLine("""          <w:top w:val="single" w:sz="4" w:space="0" w:color="999999"/>""")
        appendLine("""          <w:left w:val="single" w:sz="4" w:space="0" w:color="999999"/>""")
        appendLine("""          <w:bottom w:val="single" w:sz="4" w:space="0" w:color="999999"/>""")
        appendLine("""          <w:right w:val="single" w:sz="4" w:space="0" w:color="999999"/>""")
        appendLine("""          <w:insideH w:val="single" w:sz="4" w:space="0" w:color="CCCCCC"/>""")
        appendLine("""          <w:insideV w:val="single" w:sz="4" w:space="0" w:color="CCCCCC"/>""")
        appendLine("""        </w:tblBorders>""")
        appendLine("""      </w:tblPr>""")
        for ((rowIdx, row) in rows.withIndex()) {
            appendLine("""      <w:tr>""")
            for (c in 0 until colCount) {
                val cellText = row.getOrElse(c) { "" }
                appendLine("""        <w:tc>""")
                appendLine("""          <w:tcPr><w:tcW w:w="$cellWidth" w:type="dxa"/></w:tcPr>""")
                appendLine("""          <w:p><w:pPr><w:bidi/></w:pPr>${renderMixedDirectionRuns(cellText, config, bold = rowIdx == 0)}</w:p>""")
                appendLine("""        </w:tc>""")
            }
            appendLine("""      </w:tr>""")
        }
        appendLine("""    </w:tbl>""")
    }

    /**
     * Splits mixed Arabic/Latin text so Arabic segments receive `<w:rtl/>` while embedded Latin words
     * omit `<w:rtl/>` and retain natural LTR directionality.
     */
    private fun renderMixedDirectionRuns(
        text: String,
        config: ExportFormattingConfig,
        bold: Boolean
    ): String = buildString {
        if (text.isEmpty()) return@buildString
        val arFont = escapeXml(config.bodyFontFamily)
        val latFont = escapeXml(config.latinFontFamily)
        val boldTags = if (bold) "<w:b/><w:bCs/>" else ""

        var lastIdx = 0
        for (match in latinRunRegex.findAll(text)) {
            if (match.range.first > lastIdx) {
                val arChunk = text.substring(lastIdx, match.range.first)
                appendLine("""      <w:r><w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/>$boldTags<w:rtl/></w:rPr><w:t xml:space="preserve">${escapeXml(arChunk)}</w:t></w:r>""")
            }
            val latinChunk = match.value
            appendLine("""      <w:r><w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/>$boldTags<w:lang w:val="en-US"/></w:rPr><w:t xml:space="preserve">${escapeXml(latinChunk)}</w:t></w:r>""")
            lastIdx = match.range.last + 1
        }
        if (lastIdx < text.length) {
            val arChunk = text.substring(lastIdx)
            appendLine("""      <w:r><w:rPr><w:rFonts w:ascii="$latFont" w:hAnsi="$latFont" w:cs="$arFont"/>$boldTags<w:rtl/></w:rPr><w:t xml:space="preserve">${escapeXml(arChunk)}</w:t></w:r>""")
        }
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\u0000' -> {}
                else -> {
                    if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                        append(ch)
                    }
                }
            }
        }
    }
}
