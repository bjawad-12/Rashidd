package com.example.data.sources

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
import com.example.data.guides.ArabicOcrCapability
import com.example.data.guides.DocxTextExtractor
import com.example.domain.model.ExtractedSourcePage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

data class StoredSourceFile(
    val sourceId: String,
    val file: File,
    val originalFileName: String,
    val mimeType: String,
    val fileHash: String
)

enum class SourceTextExtractionMethod(val labelAr: String) {
    PDFBOX_TEXT("استخراج نصي مباشر عبر PDFBox"),
    DOCX_XML("استخراج من بنية DOCX (word/document.xml)"),
    PLAIN_TEXT("قراءة نصية مباشرة (TXT)"),
    GEMINI_MULTIMODAL_PDF("OCR — تعرّف بصري عبر Gemini Multimodal (PDF)"),
    GEMINI_MULTIMODAL_IMAGE("OCR — تعرّف بصري عبر Gemini Multimodal (صورة)")
}

data class SourceTextExtractionOutcome(
    val pages: List<ExtractedSourcePage>,
    val pageCount: Int,
    val method: SourceTextExtractionMethod,
    val hasOcrPages: Boolean,
    val partial: Boolean = false,
    val statusMessage: String? = null
) {
    fun firstPagesPreview(maxPages: Int = 4, maxChars: Int = 6000): String {
        val sb = StringBuilder()
        for (page in pages.filter { it.text.isNotBlank() }.take(maxPages)) {
            val block = "[صفحة ${page.pageNumber}]\n${page.text.trim()}\n\n"
            if (sb.length + block.length > maxChars) {
                val remaining = (maxChars - sb.length).coerceAtLeast(0)
                if (remaining > 0) sb.append(block.take(remaining))
                break
            }
            sb.append(block)
        }
        return sb.toString().trim()
    }
}

class LocalSourceStorage(private val filesDir: File) {

    constructor(context: Context) : this(context.filesDir)

    private val sourcesRoot: File
        get() = File(filesDir, "sources").apply { if (!exists()) mkdirs() }

    fun saveFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        sourceId: String
    ): StoredSourceFile {
        val displayName = resolveDisplayName(contentResolver, uri) ?: "source_$sourceId"
        val rawMime = contentResolver.getType(uri)?.lowercase(Locale.ROOT)
        val resolvedMime = normalizeMimeType(rawMime, displayName)
        val ext = extensionFor(resolvedMime, displayName)

        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذّر فتح ملف المصدر المختار من النظام.")

        return saveBytes(
            sourceId = sourceId,
            originalFileName = displayName,
            mimeType = resolvedMime,
            bytes = bytes,
            extension = ext
        )
    }

    fun saveBytes(
        sourceId: String,
        originalFileName: String,
        mimeType: String,
        bytes: ByteArray,
        extension: String = extensionFor(normalizeMimeType(mimeType, originalFileName), originalFileName)
    ): StoredSourceFile {
        require(sourceId.isNotBlank()) { "معرّف المصدر مطلوب." }
        require(bytes.isNotEmpty()) { "الملف المختار فارغ." }
        val normalizedMime = normalizeMimeType(mimeType, originalFileName)

        val sourceDir = File(sourcesRoot, sourceId)
        if (!sourceDir.exists() && !sourceDir.mkdirs()) {
            throw IllegalStateException("تعذّر إنشاء مجلد حفظ المصدر محلياً.")
        }
        val targetFile = File(sourceDir, "original.$extension")
        if (targetFile.exists()) {
            throw IllegalStateException("ملف المصدر موجود مسبقاً ولن يتم استبداله (${targetFile.absolutePath}).")
        }

        FileOutputStream(targetFile).use { out ->
            out.write(bytes)
            out.flush()
        }

        return StoredSourceFile(
            sourceId = sourceId,
            file = targetFile,
            originalFileName = originalFileName,
            mimeType = normalizedMime,
            fileHash = sha256Hex(bytes)
        )
    }

    fun deleteSourceDirectory(sourceId: String) {
        if (sourceId.isBlank()) return
        val dir = File(sourcesRoot, sourceId)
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
        const val MIME_TXT = "text/plain"

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun normalizeMimeType(rawMime: String?, fileName: String): String {
            val lowerMime = rawMime?.trim()?.lowercase(Locale.ROOT).orEmpty()
            val lowerName = fileName.trim().lowercase(Locale.ROOT)
            return when {
                lowerMime == MIME_PDF || lowerName.endsWith(".pdf") -> MIME_PDF
                lowerMime == MIME_DOCX || lowerName.endsWith(".docx") -> MIME_DOCX
                lowerMime == MIME_TXT || lowerName.endsWith(".txt") -> MIME_TXT
                lowerMime == "image/jpeg" || lowerMime == "image/jpg" ||
                    lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") -> "image/jpeg"
                lowerMime == "image/png" || lowerName.endsWith(".png") -> "image/png"
                lowerMime.startsWith("image/") -> lowerMime
                else -> throw IllegalArgumentException(
                    "صيغة الملف غير مدعومة. الصيغ المدعومة: PDF و DOCX و TXT و JPG و PNG."
                )
            }
        }

        fun extensionFor(mimeType: String, fileName: String): String = when (mimeType) {
            MIME_PDF -> "pdf"
            MIME_DOCX -> "docx"
            MIME_TXT -> "txt"
            "image/png" -> "png"
            "image/jpeg" -> "jpg"
            else -> fileName.substringAfterLast('.', "").lowercase(Locale.ROOT).ifBlank { "bin" }
        }
    }
}

class SourceDocumentProcessor(
    private val appContext: Context?,
    private val storage: LocalSourceStorage,
    private val aiService: RasheedAiService,
    private val pdfPageBitmapRenderer: ((File) -> List<ByteArray>)? = null
) {

    @Volatile
    private var pdfBoxInitialized = false

    suspend fun extractText(storedFile: StoredSourceFile): Result<SourceTextExtractionOutcome> =
        withContext(Dispatchers.IO) {
            try {
                when (storedFile.mimeType) {
                    LocalSourceStorage.MIME_DOCX -> {
                        val guideOutcome = storedFile.file.inputStream().use { DocxTextExtractor.extract(it) }
                        val pages = guideOutcome.pages.map {
                            ExtractedSourcePage(pageNumber = it.pageNumber, text = it.text, isOcr = false)
                        }
                        Result.success(
                            SourceTextExtractionOutcome(
                                pages = pages,
                                pageCount = guideOutcome.pageCount,
                                method = SourceTextExtractionMethod.DOCX_XML,
                                hasOcrPages = false,
                                partial = guideOutcome.partial,
                                statusMessage = guideOutcome.statusMessage
                            )
                        )
                    }

                    LocalSourceStorage.MIME_TXT -> extractPlainText(storedFile.file)

                    LocalSourceStorage.MIME_PDF -> extractPdfText(storedFile.file)

                    else -> {
                        if (storedFile.mimeType.startsWith("image/")) {
                            extractImageText(storedFile.file, storedFile.mimeType)
                        } else {
                            Result.failure(IllegalArgumentException("نوع الملف غير مدعوم: ${storedFile.mimeType}"))
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed extracting source text for ${storedFile.originalFileName}", e)
                Result.failure(e)
            }
        }

    private fun extractPlainText(txtFile: File): Result<SourceTextExtractionOutcome> {
        val raw = txtFile.readText(Charsets.UTF_8).replace("\r\n", "\n").trim()
        val pages = if (raw.contains('\u000C')) {
            raw.split('\u000C')
                .mapIndexedNotNull { idx, chunk ->
                    chunk.trim().takeIf { it.isNotEmpty() }?.let {
                        ExtractedSourcePage(pageNumber = idx + 1, text = it, isOcr = false)
                    }
                }
                .ifEmpty { listOf(ExtractedSourcePage(1, raw, isOcr = false)) }
        } else {
            splitTextIntoPages(raw, charsPerPage = 2800)
        }
        return Result.success(
            SourceTextExtractionOutcome(
                pages = pages,
                pageCount = pages.size,
                method = SourceTextExtractionMethod.PLAIN_TEXT,
                hasOcrPages = false,
                partial = false,
                statusMessage = "تم استخراج النص من الملف النصي (${pages.size} صفحة)."
            )
        )
    }

    private fun splitTextIntoPages(text: String, charsPerPage: Int): List<ExtractedSourcePage> {
        if (text.isBlank()) return listOf(ExtractedSourcePage(1, "", isOcr = false))
        val paragraphs = text.split(Regex("\n{2,}"))
        val pages = mutableListOf<ExtractedSourcePage>()
        val current = StringBuilder()
        for (p in paragraphs) {
            val trimmed = p.trim()
            if (trimmed.isEmpty()) continue
            if (current.isNotEmpty() && current.length + trimmed.length + 2 > charsPerPage) {
                pages.add(ExtractedSourcePage(pages.size + 1, current.toString().trim(), isOcr = false))
                current.clear()
            }
            if (current.isNotEmpty()) current.append("\n\n")
            current.append(trimmed)
        }
        if (current.isNotEmpty()) {
            pages.add(ExtractedSourcePage(pages.size + 1, current.toString().trim(), isOcr = false))
        }
        return if (pages.isEmpty()) listOf(ExtractedSourcePage(1, text, isOcr = false)) else pages
    }

    private suspend fun extractPdfText(pdfFile: File): Result<SourceTextExtractionOutcome> {
        ensurePdfBoxInitialized()

        val (embeddedPages, totalPageCount) = PDDocument.load(pdfFile).use { doc ->
            val count = doc.numberOfPages.coerceAtLeast(1)
            val stripper = PDFTextStripper()
            val pages = (1..count).map { pageNum ->
                stripper.startPage = pageNum
                stripper.endPage = pageNum
                val text = stripper.getText(doc).orEmpty().trim()
                ExtractedSourcePage(pageNumber = pageNum, text = text, isOcr = false)
            }
            pages to count
        }

        val meaningfulChars = embeddedPages.sumOf { page ->
            page.text.count { !it.isWhitespace() }
        }
        if (meaningfulChars >= MIN_MEANINGFUL_PDF_CHARS) {
            return Result.success(
                SourceTextExtractionOutcome(
                    pages = embeddedPages,
                    pageCount = totalPageCount,
                    method = SourceTextExtractionMethod.PDFBOX_TEXT,
                    hasOcrPages = false,
                    partial = false,
                    statusMessage = "تم استخراج النص من ملف PDF ($totalPageCount صفحة) مع حفظ أرقام الصفحات."
                )
            )
        }

        val renderedPages = runCatching {
            pdfPageBitmapRenderer?.invoke(pdfFile) ?: renderPdfPagesToJpeg(pdfFile)
        }.getOrElse { err ->
            Log.w(TAG, "PdfRenderer failed for source PDF, falling back to inline bytes", err)
            emptyList()
        }

        if (renderedPages.isNotEmpty()) {
            val ocrPages = mutableListOf<ExtractedSourcePage>()
            var failedPages = 0
            var lastError: Throwable? = null

            for ((idx, pageBytes) in renderedPages.withIndex()) {
                val pageNum = idx + 1
                aiService.extractTextFromImage(pageBytes, "image/jpeg", pageNum)
                    .onSuccess { txt ->
                        ocrPages.add(ExtractedSourcePage(pageNumber = pageNum, text = txt, isOcr = true))
                    }
                    .onFailure { err ->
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
                SourceTextExtractionOutcome(
                    pages = ocrPages,
                    pageCount = totalPageCount,
                    method = SourceTextExtractionMethod.GEMINI_MULTIMODAL_PDF,
                    hasOcrPages = true,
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
                    userMessage = "حجم ملف PDF الممسوح ضوئياً يتجاوز الحد المسموح (18 ميغابايت)."
                )
            )
        }

        return aiService.extractTextFromPdfDocument(pdfBytes).map { guidePages ->
            val resolvedPages = if (guidePages.isEmpty()) {
                listOf(ExtractedSourcePage(1, "", isOcr = true))
            } else {
                guidePages.map { ExtractedSourcePage(it.pageNumber, it.text, isOcr = true) }
            }
            SourceTextExtractionOutcome(
                pages = resolvedPages,
                pageCount = maxOf(totalPageCount, resolvedPages.size),
                method = SourceTextExtractionMethod.GEMINI_MULTIMODAL_PDF,
                hasOcrPages = true,
                partial = false,
                statusMessage = ArabicOcrCapability.UNAVAILABLE_REASON_AR
            )
        }
    }

    private suspend fun extractImageText(imageFile: File, mimeType: String): Result<SourceTextExtractionOutcome> {
        val preparedBytes = prepareImageBytesForGemini(imageFile, mimeType)
        if (preparedBytes.size > MAX_INLINE_MEDIA_BYTES) {
            return Result.failure(
                RasheedAiException(
                    category = AiErrorCategory.OTHER,
                    userMessage = "حجم الصورة يتجاوز الحد المسموح للتحليل."
                )
            )
        }
        val effectiveMime = if (mimeType == "image/png" && preparedBytes.contentEquals(imageFile.readBytes())) {
            "image/png"
        } else {
            "image/jpeg"
        }

        return aiService.extractTextFromImage(preparedBytes, effectiveMime, pageNumber = 1).map { extracted ->
            SourceTextExtractionOutcome(
                pages = listOf(ExtractedSourcePage(pageNumber = 1, text = extracted, isOcr = true)),
                pageCount = 1,
                method = SourceTextExtractionMethod.GEMINI_MULTIMODAL_IMAGE,
                hasOcrPages = true,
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
        private const val TAG = "SourceDocumentProcessor"
        private const val MIN_MEANINGFUL_PDF_CHARS = 30
        private const val MAX_INLINE_MEDIA_BYTES = 18 * 1024 * 1024
        private const val MAX_OCR_PDF_PAGES = 12
    }
}
