package com.example.data.guides

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.ai.AiErrorCategory
import com.example.data.ai.RasheedAiException
import com.example.data.ai.RasheedAiService
import com.example.domain.model.ExtractedGuidePage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

data class StoredGuideFile(
    val guideId: String,
    val file: File,
    val originalFileName: String,
    val mimeType: String
)

enum class TextExtractionMethod(val labelAr: String) {
    PDFBOX_TEXT("استخراج نصي مباشر عبر PDFBox"),
    DOCX_XML("استخراج من بنية OOXML (word/document.xml)"),
    GEMINI_MULTIMODAL_PDF("تعرّف بصري عبر Gemini Multimodal (PDF ممسوح ضوئياً)"),
    GEMINI_MULTIMODAL_IMAGE("تعرّف بصري عبر Gemini Multimodal (صورة)")
}

data class GuideTextExtractionOutcome(
    val pages: List<ExtractedGuidePage>,
    val pageCount: Int,
    val method: TextExtractionMethod,
    val partial: Boolean = false,
    val statusMessage: String? = null
) {
    val combinedText: String
        get() = pages
            .filter { it.text.isNotBlank() }
            .joinToString("\n\n") { "[صفحة ${it.pageNumber}]\n${it.text.trim()}" }
}

object ArabicOcrCapability {
    /**
     * Google ML Kit Text Recognition v2 supports Latin, Chinese, Devanagari,
     * Japanese, and Korean scripts only; it does NOT ship an Arabic model.
     * Scanned Arabic/mixed documents are therefore routed to Gemini multimodal.
     */
    const val IS_ML_KIT_ARABIC_AVAILABLE: Boolean = false
    const val UNAVAILABLE_REASON_AR: String =
        "Google ML Kit Text Recognition v2 لا يدعم اللغة العربية؛ تم توجيه الملف إلى Gemini Multimodal لاستخراج النص."
}

class LocalGuideStorage(private val filesDir: File) {

    constructor(context: Context) : this(context.filesDir)

    private val guidesRoot: File
        get() = File(filesDir, "guides").apply { if (!exists()) mkdirs() }

    fun saveFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        guideId: String
    ): StoredGuideFile {
        val displayName = resolveDisplayName(contentResolver, uri) ?: "guide_$guideId"
        val rawMime = contentResolver.getType(uri)?.lowercase(Locale.ROOT)
        val resolvedMime = normalizeMimeType(rawMime, displayName)
        val ext = extensionFor(resolvedMime, displayName)

        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذّر فتح الملف المختار من النظام.")

        return saveBytes(
            guideId = guideId,
            originalFileName = displayName,
            mimeType = resolvedMime,
            extension = ext,
            bytes = bytes
        )
    }

    fun saveBytes(
        guideId: String,
        originalFileName: String,
        mimeType: String,
        bytes: ByteArray,
        extension: String = extensionFor(normalizeMimeType(mimeType, originalFileName), originalFileName)
    ): StoredGuideFile {
        require(guideId.isNotBlank()) { "معرّف الدليل مطلوب." }
        require(bytes.isNotEmpty()) { "الملف المختار فارغ." }
        val normalizedMime = normalizeMimeType(mimeType, originalFileName)

        val guideDir = File(guidesRoot, guideId)
        if (!guideDir.exists() && !guideDir.mkdirs()) {
            throw IllegalStateException("تعذّر إنشاء مجلد حفظ الدليل محلياً.")
        }
        val targetFile = File(guideDir, "original.$extension")
        if (targetFile.exists()) {
            throw IllegalStateException("الملف المحلي للدليل موجود مسبقاً ولن يتم استبداله (${targetFile.absolutePath}).")
        }

        FileOutputStream(targetFile).use { out ->
            out.write(bytes)
            out.flush()
        }

        return StoredGuideFile(
            guideId = guideId,
            file = targetFile,
            originalFileName = originalFileName,
            mimeType = normalizedMime
        )
    }

    fun deleteGuideDirectory(guideId: String) {
        if (guideId.isBlank()) return
        val dir = File(guidesRoot, guideId)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    private fun resolveDisplayName(contentResolver: ContentResolver, uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    companion object {
        const val MIME_PDF = "application/pdf"
        const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

        fun normalizeMimeType(rawMime: String?, fileName: String): String {
            val lowerMime = rawMime?.trim()?.lowercase(Locale.ROOT).orEmpty()
            val lowerName = fileName.trim().lowercase(Locale.ROOT)
            return when {
                lowerMime == MIME_PDF || lowerName.endsWith(".pdf") -> MIME_PDF
                lowerMime == MIME_DOCX || lowerName.endsWith(".docx") -> MIME_DOCX
                lowerMime == "image/jpeg" || lowerMime == "image/jpg" ||
                    lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") -> "image/jpeg"
                lowerMime == "image/png" || lowerName.endsWith(".png") -> "image/png"
                lowerMime.startsWith("image/") -> lowerMime
                else -> throw IllegalArgumentException(
                    "صيغة الملف غير مدعومة. الصيغ المدعومة: PDF و DOCX والصور (JPG / PNG)."
                )
            }
        }

        fun extensionFor(mimeType: String, fileName: String): String = when (mimeType) {
            MIME_PDF -> "pdf"
            MIME_DOCX -> "docx"
            "image/png" -> "png"
            "image/jpeg" -> "jpg"
            else -> {
                val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                ext.ifBlank { "bin" }
            }
        }
    }
}

object DocxTextExtractor {

    fun extract(inputStream: InputStream): GuideTextExtractionOutcome {
        var documentXmlBytes: ByteArray? = null
        var appXmlPageCount: Int? = null

        ZipInputStream(inputStream.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    when (entry.name) {
                        "word/document.xml" -> documentXmlBytes = zip.readBytes()
                        "docProps/app.xml" -> appXmlPageCount = parseAppXmlPageCount(zip.readBytes())
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val docBytes = documentXmlBytes
            ?: throw IllegalStateException("تعذّر العثور على word/document.xml داخل ملف DOCX.")

        val pages = parseDocumentXmlPages(docBytes)
        val nonEmptyPages = if (pages.isEmpty()) listOf(ExtractedGuidePage(1, "")) else pages
        val pageCount = maxOf(nonEmptyPages.size, appXmlPageCount ?: 1)

        return GuideTextExtractionOutcome(
            pages = nonEmptyPages,
            pageCount = pageCount,
            method = TextExtractionMethod.DOCX_XML,
            partial = false,
            statusMessage = "تم استخراج النص من ملف DOCX مع الحفاظ على ترتيب الفقرات."
        )
    }

    internal fun parseDocumentXmlPages(xmlBytes: ByteArray): List<ExtractedGuidePage> {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val parser = factory.newPullParser().apply {
            setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        }

        val pages = mutableListOf<ExtractedGuidePage>()
        var currentPageNumber = 1
        var currentParagraphs = mutableListOf<String>()
        var currentParagraph = StringBuilder()
        var inParagraph = false
        var inTextElement = false

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            val localName = parser.name?.substringAfter(':')
            when (eventType) {
                XmlPullParser.START_TAG -> when (localName) {
                    "p" -> {
                        inParagraph = true
                        currentParagraph = StringBuilder()
                    }
                    "t" -> if (inParagraph) {
                        inTextElement = true
                    }
                    "tab" -> if (inParagraph) {
                        currentParagraph.append('\t')
                    }
                    "br" -> if (inParagraph) {
                        val breakType = parser.getAttributeValue(null, "type")
                            ?: (0 until parser.attributeCount)
                                .firstOrNull { parser.getAttributeName(it).substringAfter(':') == "type" }
                                ?.let { parser.getAttributeValue(it) }
                        if (breakType == "page") {
                            flushParagraphIfNotEmpty(currentParagraph, currentParagraphs)
                            currentParagraph = StringBuilder()
                            pages.add(ExtractedGuidePage(currentPageNumber, currentParagraphs.joinToString("\n")))
                            currentPageNumber++
                            currentParagraphs = mutableListOf()
                        } else {
                            currentParagraph.append('\n')
                        }
                    }
                    "lastRenderedPageBreak" -> {
                        flushParagraphIfNotEmpty(currentParagraph, currentParagraphs)
                        currentParagraph = StringBuilder()
                        if (currentParagraphs.isNotEmpty()) {
                            pages.add(ExtractedGuidePage(currentPageNumber, currentParagraphs.joinToString("\n")))
                            currentPageNumber++
                            currentParagraphs = mutableListOf()
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    if (inParagraph && inTextElement) {
                        currentParagraph.append(parser.text.orEmpty())
                    }
                }

                XmlPullParser.END_TAG -> when (localName) {
                    "t" -> inTextElement = false
                    "p" -> {
                        flushParagraphIfNotEmpty(currentParagraph, currentParagraphs)
                        inParagraph = false
                        inTextElement = false
                    }
                }
            }
            eventType = parser.next()
        }

        if (currentParagraphs.isNotEmpty()) {
            pages.add(ExtractedGuidePage(currentPageNumber, currentParagraphs.joinToString("\n")))
        }
        return pages
    }

    private fun flushParagraphIfNotEmpty(
        paragraph: StringBuilder,
        target: MutableList<String>
    ) {
        val cleaned = paragraph.toString().trim()
        if (cleaned.isNotEmpty()) {
            target.add(cleaned)
        }
    }

    private fun parseAppXmlPageCount(xmlBytes: ByteArray): Int? {
        return try {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser().apply {
                setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
            }
            var inPages = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                val name = parser.name?.substringAfter(':')
                when (event) {
                    XmlPullParser.START_TAG -> inPages = name == "Pages"
                    XmlPullParser.TEXT -> if (inPages) {
                        return parser.text?.trim()?.toIntOrNull()?.takeIf { it > 0 }
                    }
                    XmlPullParser.END_TAG -> if (name == "Pages") inPages = false
                }
                event = parser.next()
            }
            null
        } catch (_: Exception) {
            null
        }
    }
}

class GuideDocumentProcessor(
    private val appContext: Context?,
    private val storage: LocalGuideStorage,
    private val aiService: RasheedAiService,
    private val pdfPageBitmapRenderer: ((File) -> List<ByteArray>)? = null
) {

    @Volatile
    private var pdfBoxInitialized = false

    suspend fun extractText(storedFile: StoredGuideFile): Result<GuideTextExtractionOutcome> =
        withContext(Dispatchers.IO) {
            try {
                when (storedFile.mimeType) {
                    LocalGuideStorage.MIME_DOCX -> {
                        val outcome = storedFile.file.inputStream().use { DocxTextExtractor.extract(it) }
                        Result.success(outcome)
                    }

                    LocalGuideStorage.MIME_PDF -> extractPdfText(storedFile.file)

                    else -> {
                        if (storedFile.mimeType.startsWith("image/")) {
                            extractImageText(storedFile.file, storedFile.mimeType)
                        } else {
                            Result.failure(IllegalArgumentException("نوع الملف غير مدعوم: ${storedFile.mimeType}"))
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed extracting guide text for ${storedFile.originalFileName}", e)
                Result.failure(e)
            }
        }

    private suspend fun extractPdfText(pdfFile: File): Result<GuideTextExtractionOutcome> {
        ensurePdfBoxInitialized()

        val (embeddedPages, totalPageCount) = PDDocument.load(pdfFile).use { doc ->
            val count = doc.numberOfPages.coerceAtLeast(1)
            val stripper = PDFTextStripper()
            val pages = (1..count).map { pageNum ->
                stripper.startPage = pageNum
                stripper.endPage = pageNum
                val text = stripper.getText(doc).orEmpty().trim()
                ExtractedGuidePage(pageNumber = pageNum, text = text)
            }
            pages to count
        }

        val meaningfulChars = embeddedPages.sumOf { page ->
            page.text.count { !it.isWhitespace() }
        }
        if (meaningfulChars >= MIN_MEANINGFUL_PDF_CHARS) {
            return Result.success(
                GuideTextExtractionOutcome(
                    pages = embeddedPages,
                    pageCount = totalPageCount,
                    method = TextExtractionMethod.PDFBOX_TEXT,
                    partial = false,
                    statusMessage = "تم استخراج النص من ملف PDF ($totalPageCount صفحة) عبر PDFBox مع حفظ حدود الصفحات."
                )
            )
        }

        // Scanned PDF path: check ML Kit Arabic first (not available -> Gemini multimodal)
        if (ArabicOcrCapability.IS_ML_KIT_ARABIC_AVAILABLE) {
            // ML Kit Text Recognition v2 has no Arabic model; branch intentionally unreachable until supported.
        }

        val renderedPages = runCatching {
            pdfPageBitmapRenderer?.invoke(pdfFile) ?: renderPdfPagesToJpeg(pdfFile)
        }.getOrElse { err ->
            Log.w(TAG, "PdfRenderer failed, falling back to inline PDF bytes", err)
            emptyList()
        }

        if (renderedPages.isNotEmpty()) {
            val ocrPages = mutableListOf<ExtractedGuidePage>()
            var failedPages = 0
            var lastError: Throwable? = null

            for ((idx, pageBytes) in renderedPages.withIndex()) {
                val pageNum = idx + 1
                val res = aiService.extractTextFromImage(pageBytes, "image/jpeg", pageNum)
                res.onSuccess { txt ->
                    ocrPages.add(ExtractedGuidePage(pageNumber = pageNum, text = txt))
                }.onFailure { err ->
                    failedPages++
                    lastError = err
                }
            }

            if (ocrPages.isEmpty()) {
                return Result.failure(
                    lastError ?: RasheedAiException(
                        category = AiErrorCategory.OTHER,
                        userMessage = "تعذّر استخراج النص من صفحات PDF الممسوح ضوئياً."
                    )
                )
            }

            val isPartial = failedPages > 0 || totalPageCount > renderedPages.size
            val msg = buildString {
                append(ArabicOcrCapability.UNAVAILABLE_REASON_AR)
                if (failedPages > 0) {
                    append(" تعذّر قراءة $failedPages صفحة من أصل ${renderedPages.size}.")
                } else if (totalPageCount > renderedPages.size) {
                    append(" تمت معالجة أول ${renderedPages.size} صفحة من أصل $totalPageCount.")
                }
            }

            return Result.success(
                GuideTextExtractionOutcome(
                    pages = ocrPages,
                    pageCount = totalPageCount,
                    method = TextExtractionMethod.GEMINI_MULTIMODAL_PDF,
                    partial = isPartial,
                    statusMessage = msg
                )
            )
        }

        val pdfBytes = pdfFile.readBytes()
        if (pdfBytes.size > MAX_INLINE_MEDIA_BYTES) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "حجم ملف PDF الممسوح ضوئياً يتجاوز الحد المسموح للإرسال المباشر (18 ميغابايت)."
                )
            )
        }

        return aiService.extractTextFromPdfDocument(pdfBytes).map { pages ->
            val resolvedPages = if (pages.isEmpty()) listOf(ExtractedGuidePage(1, "")) else pages
            GuideTextExtractionOutcome(
                pages = resolvedPages,
                pageCount = maxOf(totalPageCount, resolvedPages.size),
                method = TextExtractionMethod.GEMINI_MULTIMODAL_PDF,
                partial = false,
                statusMessage = ArabicOcrCapability.UNAVAILABLE_REASON_AR
            )
        }
    }

    private suspend fun extractImageText(imageFile: File, mimeType: String): Result<GuideTextExtractionOutcome> {
        val preparedBytes = prepareImageBytesForGemini(imageFile, mimeType)
        if (preparedBytes.size > MAX_INLINE_MEDIA_BYTES) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "حجم الصورة يتجاوز الحد المسموح للتحليل عبر Gemini."
                )
            )
        }
        val effectiveMime = if (mimeType == "image/png" && preparedBytes.contentEquals(imageFile.readBytes())) {
            "image/png"
        } else {
            "image/jpeg"
        }

        return aiService.extractTextFromImage(preparedBytes, effectiveMime, pageNumber = 1).map { extracted ->
            GuideTextExtractionOutcome(
                pages = listOf(ExtractedGuidePage(pageNumber = 1, text = extracted)),
                pageCount = 1,
                method = TextExtractionMethod.GEMINI_MULTIMODAL_IMAGE,
                partial = false,
                statusMessage = ArabicOcrCapability.UNAVAILABLE_REASON_AR
            )
        }
    }

    private fun prepareImageBytesForGemini(imageFile: File, mimeType: String): ByteArray {
        val raw = imageFile.readBytes()
        val decoded = BitmapFactory.decodeFile(imageFile.absolutePath) ?: return raw
        return try {
            val maxDim = maxOf(decoded.width, decoded.height)
            if (maxDim <= 1800 && raw.size <= 4 * 1024 * 1024) {
                raw
            } else {
                val scale = 1800f / maxDim.toFloat().coerceAtLeast(1f)
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                val out = ByteArrayOutputStream()
                val format = if (mimeType == "image/png" && raw.size <= 4 * 1024 * 1024) {
                    Bitmap.CompressFormat.PNG
                } else {
                    Bitmap.CompressFormat.JPEG
                }
                scaled.compress(format, 88, out)
                if (scaled != decoded) scaled.recycle()
                out.toByteArray()
            }
        } finally {
            decoded.recycle()
        }
    }

    private fun renderPdfPagesToJpeg(pdfFile: File): List<ByteArray> {
        val descriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        return descriptor.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val maxPages = renderer.pageCount.coerceAtMost(MAX_OCR_PDF_PAGES)
                buildList {
                    for (idx in 0 until maxPages) {
                        renderer.openPage(idx).use { page ->
                            val targetW = 1400
                            val ratio = if (page.width > 0) targetW.toFloat() / page.width.toFloat() else 1f
                            val targetH = (page.height * ratio).toInt().coerceIn(400, 2200)
                            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            try {
                                val canvas = Canvas(bitmap)
                                canvas.drawColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val out = ByteArrayOutputStream()
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                                add(out.toByteArray())
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun ensurePdfBoxInitialized() {
        if (pdfBoxInitialized) return
        val ctx = appContext ?: return
        synchronized(this) {
            if (!pdfBoxInitialized) {
                runCatching {
                    PDFBoxResourceLoader.init(ctx.applicationContext)
                }.onFailure {
                    Log.w(TAG, "PDFBoxResourceLoader.init warning", it)
                }
                pdfBoxInitialized = true
            }
        }
    }

    companion object {
        private const val TAG = "GuideDocumentProcessor"
        private const val MIN_MEANINGFUL_PDF_CHARS = 30
        private const val MAX_INLINE_MEDIA_BYTES = 18 * 1024 * 1024
        private const val MAX_OCR_PDF_PAGES = 12
    }
}
