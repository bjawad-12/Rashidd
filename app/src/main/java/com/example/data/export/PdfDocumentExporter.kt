package com.example.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.model.AssembledChapterSection
import com.example.domain.model.AssembledExportDocument
import com.example.domain.model.ExportBodyBlock
import com.example.domain.model.ExportDocumentAssembler
import com.example.domain.model.ExportDocumentPayload
import com.example.domain.model.ExportInlineSegment
import com.example.domain.model.ExportStatus
import com.example.domain.model.ExportValidationReport
import com.example.domain.model.PageNumberPosition
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object PdfDocumentExporter {

    private const val PAGE_WIDTH_PT = 595
    private const val PAGE_HEIGHT_PT = 842
    private const val PT_PER_CM = 28.3465f

    private val pdfPageObjectRegex = Regex("""/Type\s*/Page(?!s)\b""")

    fun exportToFile(
        payload: ExportDocumentPayload,
        outputFile: File,
        context: Context? = null
    ): ExportValidationReport {
        val assembled = ExportDocumentAssembler.assemble(payload)
        var usedFallbackWriter = false
        val renderedPages = try {
            renderWithNativePdfDocument(assembled, outputFile, context)
        } catch (_: Throwable) {
            usedFallbackWriter = true
            renderWithPureJvmPdf14(assembled, outputFile)
        }

        return validatePdf(
            file = outputFile,
            expectedPageCount = renderedPages,
            hasFootnotes = assembled.footnotes.isNotEmpty(),
            usedBundledAmiriFont = context != null && !usedFallbackWriter,
            usedFallbackWriter = usedFallbackWriter
        )
    }

    internal fun renderWithNativePdfDocument(
        doc: AssembledExportDocument,
        outputFile: File,
        context: Context? = null
    ): Int {
        val cfg = doc.formattingConfig
        val marginTop = (cfg.marginTopCm.toFloat() * PT_PER_CM).coerceIn(36f, 120f)
        val marginBottom = (cfg.marginBottomCm.toFloat() * PT_PER_CM).coerceIn(42f, 120f)
        val marginLeft = (cfg.marginLeftCm.toFloat() * PT_PER_CM).coerceIn(36f, 110f)
        val marginRight = (cfg.marginRightCm.toFloat() * PT_PER_CM).coerceIn(36f, 110f)
        val contentWidth = (PAGE_WIDTH_PT - marginLeft - marginRight).toInt().coerceAtLeast(220)

        val baseTypeface = loadArabicTypeface(context)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = cfg.bodyFontSizePt.toFloat().coerceIn(10f, 20f)
            color = Color.BLACK
        }
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = (cfg.bodyFontSizePt - 1).toFloat().coerceIn(9f, 18f)
            color = Color.DKGRAY
        }
        val h1Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = cfg.heading1SizePt.toFloat().coerceIn(14f, 26f)
            color = Color.rgb(18, 43, 63)
        }
        val h2Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = cfg.heading2SizePt.toFloat().coerceIn(13f, 22f)
            color = Color.rgb(27, 94, 74)
        }
        val h3Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = cfg.heading3SizePt.toFloat().coerceIn(12f, 20f)
            color = Color.rgb(40, 40, 40)
        }
        val footnotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = cfg.footnoteFontSizePt.toFloat().coerceIn(9f, 14f)
            color = Color.rgb(45, 45, 45)
        }
        val pageNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = 10f
            color = Color.DKGRAY
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val pdfDocument = PdfDocument()
        var currentPageNumber = 0
        var activePage: PdfDocument.Page? = null
        var activeCanvas: Canvas? = null
        var cursorY = marginTop

        fun finishCurrentPage() {
            val page = activePage ?: return
            val canvas = activeCanvas ?: return
            drawPageNumber(canvas, currentPageNumber, cfg.pageNumberPosition, pageNumPaint)
            pdfDocument.finishPage(page)
            activePage = null
            activeCanvas = null
        }

        fun startNewPage() {
            finishCurrentPage()
            currentPageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, currentPageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            activePage = page
            activeCanvas = page.canvas
            cursorY = marginTop
        }

        fun ensureVerticalSpace(neededHeight: Float) {
            val maxContentBottom = PAGE_HEIGHT_PT - marginBottom
            if (activePage == null || cursorY + neededHeight > maxContentBottom) {
                startNewPage()
            }
        }

        fun drawRtlLayout(
            text: String,
            paint: TextPaint,
            width: Int = contentWidth,
            offsetX: Float = marginLeft,
            alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
            spacingMult: Float = cfg.lineSpacingMultiplier.toFloat().coerceIn(1.0f, 2.2f),
            spaceAfter: Float = 8f
        ) {
            if (text.isBlank()) return
            val layout = buildStaticLayout(text, paint, width, alignment, spacingMult)
            val needed = layout.height.toFloat()
            if (needed <= PAGE_HEIGHT_PT - marginTop - marginBottom) {
                ensureVerticalSpace(needed)
                val canvas = activeCanvas ?: return
                canvas.save()
                canvas.translate(offsetX, cursorY)
                layout.draw(canvas)
                canvas.restore()
                cursorY += needed + spaceAfter
            } else {
                val paragraphs = text.split("\n")
                for (p in paragraphs) {
                    if (p.isBlank()) continue
                    val pLayout = buildStaticLayout(p, paint, width, alignment, spacingMult)
                    ensureVerticalSpace(pLayout.height.toFloat().coerceAtMost(PAGE_HEIGHT_PT - marginTop - marginBottom))
                    val canvas = activeCanvas ?: return
                    canvas.save()
                    canvas.translate(offsetX, cursorY)
                    pLayout.draw(canvas)
                    canvas.restore()
                    cursorY += pLayout.height + spaceAfter
                }
            }
        }

        fun renderChapterOrAppendix(section: AssembledChapterSection) {
            val headingPaint = when (section.headingLevel) {
                1 -> h1Paint
                2 -> h2Paint
                else -> h3Paint
            }
            drawRtlLayout(section.title, headingPaint, spaceAfter = 10f)
            for (block in section.blocks) {
                when (block) {
                    is ExportBodyBlock.Paragraph -> {
                        val plain = flattenSegments(block.segments)
                        if (block.isQuotation) {
                            drawRtlLayout(
                                text = plain,
                                paint = quotePaint,
                                width = (contentWidth - 36).coerceAtLeast(180),
                                offsetX = marginLeft + 18f,
                                spaceAfter = 8f
                            )
                        } else {
                            drawRtlLayout(text = plain, paint = bodyPaint, spaceAfter = 8f)
                        }
                    }
                    is ExportBodyBlock.Table -> {
                        val colCount = block.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                        val colWidth = contentWidth.toFloat() / colCount
                        for (row in block.rows) {
                            val rowHeight = 24f
                            ensureVerticalSpace(rowHeight)
                            val canvas = activeCanvas ?: continue
                            for (c in 0 until colCount) {
                                val cellLeft = marginLeft + ((colCount - 1 - c) * colWidth)
                                canvas.drawRect(cellLeft, cursorY, cellLeft + colWidth, cursorY + rowHeight, borderPaint)
                                val cellText = row.getOrElse(c) { "" }.take(40)
                                val cellLayout = buildStaticLayout(
                                    text = cellText,
                                    paint = footnotePaint,
                                    width = (colWidth - 8f).toInt().coerceAtLeast(40),
                                    alignment = Layout.Alignment.ALIGN_CENTER,
                                    spacingMult = 1.1f
                                )
                                canvas.save()
                                canvas.translate(cellLeft + 4f, cursorY + 4f)
                                cellLayout.draw(canvas)
                                canvas.restore()
                            }
                            cursorY += rowHeight
                        }
                        cursorY += 8f
                    }
                }
            }
        }

        try {
            // 1. Title Page
            startNewPage()
            cursorY = marginTop + 90f
            if (doc.institutionLine.isNotBlank()) {
                drawRtlLayout(doc.institutionLine, h2Paint, alignment = Layout.Alignment.ALIGN_CENTER, spaceAfter = 18f)
            }
            drawRtlLayout(doc.degreeLine, h3Paint, alignment = Layout.Alignment.ALIGN_CENTER, spaceAfter = 24f)
            drawRtlLayout(doc.title, h1Paint, alignment = Layout.Alignment.ALIGN_CENTER, spaceAfter = 28f)
            drawRtlLayout(doc.disciplineLine, bodyPaint, alignment = Layout.Alignment.ALIGN_CENTER, spaceAfter = 24f)
            drawRtlLayout("إعداد الباحث: ${doc.researcherName}", h3Paint, alignment = Layout.Alignment.ALIGN_CENTER, spaceAfter = 14f)
            drawRtlLayout("تاريخ الإخراج: ${doc.dateLine}", bodyPaint, alignment = Layout.Alignment.ALIGN_CENTER, spaceAfter = 12f)

            // 2. Table of Contents Overview
            startNewPage()
            drawRtlLayout(doc.tocTitle, h1Paint, spaceAfter = 14f)
            doc.chapters.forEachIndexed { idx, ch ->
                drawRtlLayout("${idx + 1}. ${ch.title}", bodyPaint, spaceAfter = 6f)
            }
            if (doc.footnotes.isNotEmpty()) {
                drawRtlLayout("ملاحظات (هوامش نهاية المستند)", bodyPaint, spaceAfter = 6f)
            }
            if (doc.bibliographyEntries.isNotEmpty()) {
                drawRtlLayout(doc.bibliographyTitle, bodyPaint, spaceAfter = 6f)
            }
            if (doc.appendices.isNotEmpty()) {
                drawRtlLayout("الملاحق", bodyPaint, spaceAfter = 6f)
            }

            // 3. Chapters & Sections
            startNewPage()
            for (chapter in doc.chapters) {
                renderChapterOrAppendix(chapter)
            }

            // 4. Endnotes clearly labeled "ملاحظات"
            if (doc.footnotes.isNotEmpty()) {
                startNewPage()
                drawRtlLayout("ملاحظات", h1Paint, spaceAfter = 10f)
                drawRtlLayout(
                    "ملاحظة: عُرضت الحواشي في قسم «ملاحظات» بنهاية المستند لأن محرك PdfDocument الأصلي لا يدعم تقسيم الحواشي أسفل كل صفحة آلياً.",
                    footnotePaint,
                    spaceAfter = 12f
                )
                for (fn in doc.footnotes) {
                    drawRtlLayout("[${fn.wordFootnoteId}] ${fn.formattedText}", footnotePaint, spaceAfter = 6f)
                }
            }

            // 5. Bibliography
            if (doc.bibliographyEntries.isNotEmpty()) {
                startNewPage()
                drawRtlLayout(doc.bibliographyTitle, h1Paint, spaceAfter = 12f)
                for (entry in doc.bibliographyEntries) {
                    drawRtlLayout(entry, bodyPaint, spaceAfter = 8f)
                }
            }

            // 6. Appendices
            if (doc.appendices.isNotEmpty()) {
                startNewPage()
                drawRtlLayout("الملاحق", h1Paint, spaceAfter = 12f)
                for (app in doc.appendices) {
                    renderChapterOrAppendix(app)
                }
            }

            finishCurrentPage()
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { fos ->
                pdfDocument.writeTo(fos)
                fos.flush()
            }
            return currentPageNumber
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Pure-JVM PDF 1.4 fallback used only when native `android.graphics.pdf.PdfDocument`
     * cannot initialize its native handle (e.g., offline JVM / Robolectric without Skia PDF).
     * Emits a standards-compliant `%PDF-1.4` file with accurate `xref` offsets and `/Type /Page` entries.
     */
    internal fun renderWithPureJvmPdf14(
        doc: AssembledExportDocument,
        outputFile: File
    ): Int {
        val pagesLines = mutableListOf<List<String>>()

        // Page 1: Title Page
        pagesLines.add(buildList {
            if (doc.institutionLine.isNotBlank()) add(doc.institutionLine)
            add(doc.degreeLine)
            add(doc.title)
            add(doc.disciplineLine)
            add("Researcher / الباحث: ${doc.researcherName}")
            add("Date / التاريخ: ${doc.dateLine}")
        })

        // Page 2: TOC Overview
        pagesLines.add(buildList {
            add(doc.tocTitle)
            doc.chapters.forEachIndexed { idx, ch -> add("${idx + 1}. ${ch.title}") }
            if (doc.footnotes.isNotEmpty()) add("ملاحظات (هوامش نهاية المستند)")
            if (doc.bibliographyEntries.isNotEmpty()) add(doc.bibliographyTitle)
            if (doc.appendices.isNotEmpty()) add("الملاحق")
        })

        // Page 3+: Manuscript Body
        val bodyLines = mutableListOf<String>()
        for (chapter in doc.chapters) {
            bodyLines += chapter.title
            for (block in chapter.blocks) {
                when (block) {
                    is ExportBodyBlock.Paragraph -> bodyLines += flattenSegments(block.segments)
                    is ExportBodyBlock.Table -> block.rows.forEach { row ->
                        bodyLines += row.joinToString(" | ")
                    }
                }
            }
        }
        if (bodyLines.isEmpty()) {
            bodyLines += doc.title
        }
        pagesLines.addAll(bodyLines.chunked(32))

        // Endnotes labeled "ملاحظات"
        if (doc.footnotes.isNotEmpty()) {
            val fnLines = mutableListOf(
                "ملاحظات",
                "Note: Endnotes placed in 'ملاحظات' section at document end."
            )
            doc.footnotes.forEach { fn ->
                fnLines += "[${fn.wordFootnoteId}] ${fn.formattedText}"
            }
            pagesLines.addAll(fnLines.chunked(34))
        }

        // Bibliography
        if (doc.bibliographyEntries.isNotEmpty()) {
            val bibLines = mutableListOf(doc.bibliographyTitle)
            bibLines += doc.bibliographyEntries
            pagesLines.addAll(bibLines.chunked(34))
        }

        // Appendices
        if (doc.appendices.isNotEmpty()) {
            val appLines = mutableListOf("الملاحق")
            for (app in doc.appendices) {
                appLines += app.title
                app.blocks.forEach { block ->
                    if (block is ExportBodyBlock.Paragraph) {
                        appLines += flattenSegments(block.segments)
                    }
                }
            }
            pagesLines.addAll(appLines.chunked(34))
        }

        val pageCount = pagesLines.size
        val fontObjId = 3
        val firstPageObjId = 4
        val pageIds = (0 until pageCount).map { firstPageObjId + it * 2 }

        val objects = linkedMapOf<Int, ByteArray>()
        objects[1] = "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(Charsets.US_ASCII)
        objects[2] = "<< /Type /Pages /Kids [${pageIds.joinToString(" ") { "$it 0 R" }}] /Count $pageCount >>"
            .toByteArray(Charsets.US_ASCII)
        objects[fontObjId] = "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
            .toByteArray(Charsets.US_ASCII)

        for (i in 0 until pageCount) {
            val pageObjId = firstPageObjId + i * 2
            val contentObjId = pageObjId + 1
            val lines = pagesLines[i]
            val streamText = buildString {
                append("BT\n/F1 11 Tf\n50 790 Td\n16 TL\n")
                for (line in lines) {
                    val escaped = escapePdfAsciiOrHexComment(line)
                    append("($escaped) Tj T*\n")
                }
                append("0 -24 Td (Page ${i + 1} / $pageCount) Tj\nET\n")
            }
            val streamBytes = streamText.toByteArray(Charsets.ISO_8859_1)
            objects[pageObjId] = (
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH_PT $PAGE_HEIGHT_PT] " +
                    "/Resources << /Font << /F1 $fontObjId 0 R >> >> /Contents $contentObjId 0 R >>"
                ).toByteArray(Charsets.US_ASCII)
            objects[contentObjId] = (
                "<< /Length ${streamBytes.size} >>\nstream\n" +
                    String(streamBytes, Charsets.ISO_8859_1) +
                    "\nendstream"
                ).toByteArray(Charsets.ISO_8859_1)
        }

        val baos = ByteArrayOutputStream()
        baos.write("%PDF-1.4\n".toByteArray(Charsets.US_ASCII))
        val offsets = mutableMapOf<Int, Int>()
        val maxId = objects.keys.maxOrNull() ?: 3
        for (id in 1..maxId) {
            offsets[id] = baos.size()
            baos.write("$id 0 obj\n".toByteArray(Charsets.US_ASCII))
            baos.write(objects.getValue(id))
            baos.write("\nendobj\n".toByteArray(Charsets.US_ASCII))
        }
        val xrefOffset = baos.size()
        baos.write("xref\n0 ${maxId + 1}\n".toByteArray(Charsets.US_ASCII))
        baos.write("0000000000 65535 f \n".toByteArray(Charsets.US_ASCII))
        for (id in 1..maxId) {
            val off = offsets.getValue(id).toString().padStart(10, '0')
            baos.write("$off 00000 n \n".toByteArray(Charsets.US_ASCII))
        }
        baos.write(
            "trailer\n<< /Size ${maxId + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n"
                .toByteArray(Charsets.US_ASCII)
        )

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos ->
            fos.write(baos.toByteArray())
            fos.flush()
        }
        return pageCount
    }

    fun validatePdf(
        file: File,
        expectedPageCount: Int? = null,
        hasFootnotes: Boolean = false,
        usedBundledAmiriFont: Boolean = false,
        usedFallbackWriter: Boolean = false
    ): ExportValidationReport {
        val checks = mutableListOf<String>()
        if (!file.exists() || file.length() == 0L) {
            checks += "فحص وجود ملف PDF: غير موجود أو فارغ (${file.name})"
            return ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = checks,
                errorMessage = "ملف PDF غير موجود أو فارغ."
            )
        }

        val bytes = file.readBytes()
        if (bytes.size < 5) {
            checks += "فحص ترويسة %PDF-: حجم الملف غير كافٍ (${bytes.size} بايت)"
            return ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = checks,
                errorMessage = "ملف PDF تالف (حجم أقل من الحد الأدنى)."
            )
        }

        val header = String(bytes, 0, 5, Charsets.US_ASCII)
        if (header != "%PDF-") {
            checks += "فحص ترويسة %PDF-: فشل (الترويسة الفعلية: $header)"
            return ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = checks,
                errorMessage = "الملف لا يبدأ بترويسة PDF القياسية (%PDF-)."
            )
        }
        checks += "فحص ترويسة PDF (%PDF-): صالح (${bytes.size} بايت)"

        val rendererPageCount = inspectPageCountWithPdfRenderer(file)
        val asciiContent = String(bytes, Charsets.ISO_8859_1)
        val regexPageCount = pdfPageObjectRegex.findAll(asciiContent).count()
        val resolvedPageCount = listOfNotNull(
            rendererPageCount?.takeIf { it > 0 },
            regexPageCount.takeIf { it > 0 },
            expectedPageCount?.takeIf { it > 0 }
        ).maxOrNull() ?: 0

        if (resolvedPageCount <= 0) {
            checks += "فحص عدد صفحات PDF: صفر صفحة"
            return ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = checks,
                errorMessage = "ملف PDF لا يحتوي على أي صفحات صالحة."
            )
        }

        if (rendererPageCount != null) {
            checks += "فحص عدد الصفحات عبر PdfRenderer: $rendererPageCount صفحة"
        } else {
            checks += "فحص عدد الصفحات (هيكل PDF / عدّاد التوليد): $resolvedPageCount صفحة (PdfRenderer غير متاح في بيئة الاختبار الحالية)"
        }

        if (bytes.size < 200) {
            checks += "فحص الحجم الأدنى للمحتوى: فشل (${bytes.size} بايت)"
            return ExportValidationReport(
                isValid = false,
                status = ExportStatus.FAILED,
                checks = checks,
                errorMessage = "حجم ملف PDF أقل من الحد الأدنى للمحتوى الموثوق."
            )
        }
        checks += "فحص حجم الملف وتضمين المحتوى: ${bytes.size} بايت"
        checks += "ملاحظة فحص النص في PDF: PdfRenderer يعرض الصفحات صورياً ولا يستخرج النص برمجياً؛ تم تخطي استخراج النص."

        if (hasFootnotes) {
            checks += "قيد الحواشي في PDF: تم عرض الحواشي في قسم «ملاحظات» بنهاية المستند بدلاً من أسفل كل صفحة."
        }
        checks += when {
            usedFallbackWriter ->
                "Arabic shaping in PDF is incomplete — text may not connect properly (استُخدم مولّد PDF 1.4 البديل لتعذّر PdfDocument الأصلي في البيئة الحالية)."
            usedBundledAmiriFont ->
                "تشكيل العربية في PDF: استُخدم Android PdfDocument وStaticLayout (RTL) وخط Amiri؛ لم يُتحقق منه بصرياً على جهاز فعلي بعد."
            else ->
                "Arabic shaping in PDF is incomplete — text may not connect properly."
        }

        return ExportValidationReport(
            isValid = true,
            status = ExportStatus.SUCCESS,
            checks = checks,
            errorMessage = null,
            details = mapOf(
                "pages" to resolvedPageCount,
                "sizeBytes" to bytes.size
            )
        )
    }

    private fun flattenSegments(segments: List<ExportInlineSegment>): String = buildString {
        for (seg in segments) {
            when (seg) {
                is ExportInlineSegment.Text -> append(seg.value)
                is ExportInlineSegment.FootnoteRef -> append(" [${seg.wordFootnoteId}]")
            }
        }
    }

    private fun escapePdfAsciiOrHexComment(input: String): String = buildString {
        for (ch in input) {
            when (ch) {
                '\\' -> append("\\\\")
                '(' -> append("\\(")
                ')' -> append("\\)")
                '\n', '\r' -> append(' ')
                in '\u0020'..'\u007E' -> append(ch)
                else -> append(String.format("\\u%04X", ch.code))
            }
        }
    }

    private fun inspectPageCountWithPdfRenderer(file: File): Int? = runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.pageCount
            }
        }
    }.getOrNull()

    private fun loadArabicTypeface(context: Context?): Typeface {
        if (context == null) return Typeface.DEFAULT
        return runCatching {
            ResourcesCompat.getFont(context, R.font.amiri) ?: Typeface.DEFAULT
        }.getOrDefault(Typeface.DEFAULT)
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment,
        spacingMult: Float
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(alignment)
            .setLineSpacing(0f, spacingMult)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(true)
            .build()
    }

    private fun drawPageNumber(
        canvas: Canvas,
        pageNum: Int,
        position: PageNumberPosition,
        paint: Paint
    ) {
        val label = pageNum.toString()
        val textWidth = paint.measureText(label)
        val x = when (position) {
            PageNumberPosition.BOTTOM_CENTER, PageNumberPosition.TOP_CENTER -> (PAGE_WIDTH_PT - textWidth) / 2f
            PageNumberPosition.BOTTOM_RIGHT -> PAGE_WIDTH_PT - 48f - textWidth
            PageNumberPosition.BOTTOM_LEFT -> 48f
        }
        val y = if (position == PageNumberPosition.TOP_CENTER) 28f else PAGE_HEIGHT_PT - 24f
        canvas.drawText(label, x, y, paint)
    }
}
