package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.security.MessageDigest
import java.text.Normalizer
import kotlin.math.sqrt

enum class ResearchDomain(val labelAr: String) {
    LEGAL("قانوني"),
    ISLAMIC("شرعي / فقهي"),
    COMPARATIVE("مقارن"),
    OTHER("مجالات أخرى");

    companion object {
        fun fromRaw(raw: String?): ResearchDomain =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OTHER

        fun inferFrom(
            category: SourceCategory,
            projectDiscipline: DisciplineCategory? = null
        ): ResearchDomain = when (category) {
            SourceCategory.LEGISLATION,
            SourceCategory.JUDICIAL_DECISION,
            SourceCategory.LEGAL_BOOK -> LEGAL

            SourceCategory.ISLAMIC_HERITAGE,
            SourceCategory.FIQH_USUL,
            SourceCategory.HADITH_TAFSIR -> ISLAMIC

            SourceCategory.THESIS,
            SourceCategory.ARTICLE,
            SourceCategory.LECTURE,
            SourceCategory.OTHER -> when (projectDiscipline) {
                DisciplineCategory.LAW -> LEGAL
                DisciplineCategory.ISLAMIC_STUDIES -> ISLAMIC
                DisciplineCategory.COMPARATIVE -> COMPARATIVE
                null -> OTHER
            }
        }
    }
}

enum class SearchBackend(val labelAr: String) {
    EXACT_TEXT("نص مطابق (Exact)"),
    KEYWORD("كلمات مفتاحية (Keywords)"),
    SEMANTIC("بحث دلالي (Embeddings)");

    companion object {
        fun fromRaw(raw: String?): SearchBackend =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: KEYWORD
    }
}

@Keep
@IgnoreExtraProperties
data class SourcePassage(
    @DocumentId val id: String = "",
    val passageId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sourceId: String = "",
    val documentTitle: String = "",
    val pageNumber: Long = 1L,
    val startOffset: Long = 0L,
    val endOffset: Long = 0L,
    val sectionHeading: String? = null,
    val text: String = "",
    val keywords: List<String> = emptyList(),
    val documentType: String = SourceCategory.OTHER.name,
    val sourceRole: String = SourceRole.GENERAL_REFERENCE.name,
    val author: String = "",
    val publicationYear: String? = null,
    val language: String = ResearchLanguage.ARABIC.labelAr,
    val researchDomain: String = ResearchDomain.OTHER.name,
    val verificationStatus: String = SourceVerificationStatus.UNVERIFIED.wireValue,
    val versionNumber: Long = 1L,
    val embeddingVector: List<Double> = emptyList(),
    val embeddingModel: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedPassageId(): String = passageId.ifBlank { id }
    fun categoryEnum(): SourceCategory = SourceCategory.fromRaw(documentType)
    fun roleEnum(): SourceRole = SourceRole.fromRaw(sourceRole)
    fun domainEnum(): ResearchDomain = ResearchDomain.fromRaw(researchDomain)
    fun verificationEnum(): SourceVerificationStatus = SourceVerificationStatus.fromRaw(verificationStatus)
}

@Keep
@IgnoreExtraProperties
data class PassageHistoryEntry(
    @DocumentId val id: String = "",
    val historyId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sourceId: String = "",
    val passageId: String = "",
    val versionNumber: Long = 1L,
    val documentTitle: String = "",
    val pageNumber: Long = 1L,
    val startOffset: Long = 0L,
    val endOffset: Long = 0L,
    val sectionHeading: String? = null,
    val text: String = "",
    val keywords: List<String> = emptyList(),
    val archivedReason: String = "reindexed",
    val archivedAt: Timestamp? = null
)

data class RetrievalFilter(
    val projectId: String? = null,
    val sourceCategory: SourceCategory? = null,
    val sourceRole: SourceRole? = null,
    val language: String? = null,
    val author: String? = null,
    val publicationYearFrom: Int? = null,
    val publicationYearTo: Int? = null,
    val researchDomain: ResearchDomain? = null,
    val verificationStatus: SourceVerificationStatus? = null
) {
    fun isEmpty(): Boolean =
        projectId.isNullOrBlank() &&
            sourceCategory == null &&
            sourceRole == null &&
            language.isNullOrBlank() &&
            author.isNullOrBlank() &&
            publicationYearFrom == null &&
            publicationYearTo == null &&
            researchDomain == null &&
            verificationStatus == null
}

data class PassageSearchHit(
    val passage: SourcePassage,
    val backend: SearchBackend,
    val score: Double,
    val matchedTerms: List<String> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class RetrievalClaim(
    val claimText: String = "",
    val passageIds: List<String> = emptyList(),
    val confidence: String = RuleConfidence.MEDIUM.name
)

@Keep
@IgnoreExtraProperties
data class RetrievalQuotation(
    val passageId: String = "",
    val sourceId: String = "",
    val documentTitle: String = "",
    val pageNumber: Long = 1L,
    val excerpt: String = ""
)

@Keep
@IgnoreExtraProperties
data class RetrievalSession(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val researchQuestion: String = "",
    val searchBackend: String = SearchBackend.KEYWORD.name,
    val retrievedPassageIds: List<String> = emptyList(),
    val acceptedPassageIds: List<String> = emptyList(),
    val rejectedPassageIds: List<String> = emptyList(),
    val geminiResponse: String = "",
    val quotations: List<RetrievalQuotation> = emptyList(),
    val geminiClaims: List<RetrievalClaim> = emptyList(),
    val hasSufficientEvidence: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedSessionId(): String = sessionId.ifBlank { id }
    fun backendEnum(): SearchBackend = SearchBackend.fromRaw(searchBackend)
}

object ArabicTextNormalizer {

    private val DIACRITICS_AND_TATWEEL_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val NON_ALPHANUM_REGEX = Regex("[^\\p{L}\\p{Nd}\\s]+")
    private val WHITESPACE_REGEX = Regex("\\s+")

    private val STOP_WORDS = setOf(
        "في", "من", "الى", "على", "عن", "مع", "او", "ان", "ما", "لا", "لم", "لن",
        "قد", "هو", "هي", "هم", "هذا", "هذه", "ذلك", "تلك", "التي", "الذي", "الذين",
        "كان", "كانت", "يكون", "بين", "عند", "بعد", "قبل", "كل", "بعض",
        "de", "du", "des", "la", "le", "les", "et", "en", "un", "une", "pour",
        "the", "and", "of", "in", "to", "for", "on", "is", "are"
    )

    fun normalize(raw: String): String {
        if (raw.isEmpty()) return ""
        val stripped = DIACRITICS_AND_TATWEEL_REGEX.replace(raw, "")
        val nfkc = Normalizer.normalize(stripped, Normalizer.Form.NFKC)
        val sb = StringBuilder(nfkc.length)
        for (ch in nfkc.lowercase()) {
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى', 'ئ' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                else -> ch
            }
            sb.append(mapped)
        }
        val cleaned = NON_ALPHANUM_REGEX.replace(sb.toString(), " ")
        return WHITESPACE_REGEX.replace(cleaned, " ").trim()
    }

    fun tokenize(raw: String, maxTokens: Int = 80): List<String> {
        val norm = normalize(raw)
        if (norm.isEmpty()) return emptyList()
        val primary = norm.split(" ")
            .asSequence()
            .map { it.trim() }
            .filter { token -> token.length >= 2 && token !in STOP_WORDS }
            .distinct()
            .toList()
        if (primary.isEmpty()) return emptyList()

        return buildList {
            addAll(primary)
            for (tok in primary) {
                for (variant in expandArabicVariants(tok)) {
                    if (variant.length >= 2 && variant !in STOP_WORDS) {
                        add(variant)
                    }
                }
            }
        }.distinct().take(maxTokens)
    }

    fun expandArabicVariants(normalizedToken: String): List<String> {
        val variants = LinkedHashSet<String>()
        variants.add(normalizedToken)

        // Strip common single-letter proclitics attached to definite article: وال, بال, فال, كال, لل
        val candidates = mutableListOf(normalizedToken)
        if (normalizedToken.length >= 6 &&
            (normalizedToken.startsWith("وال") ||
                normalizedToken.startsWith("بال") ||
                normalizedToken.startsWith("فال") ||
                normalizedToken.startsWith("كال"))
        ) {
            candidates.add(normalizedToken.substring(1))
        } else if (normalizedToken.length >= 5 && normalizedToken.startsWith("لل")) {
            candidates.add("ال" + normalizedToken.substring(2))
            candidates.add(normalizedToken.substring(2))
        }

        for (cand in candidates) {
            variants.add(cand)
            if (cand.startsWith("ال") && cand.length >= 5) {
                variants.add(cand.substring(2))
            }
        }
        return variants.toList()
    }
}

object ResearchPassageEngine {

    private val YEAR_REGEX = Regex("(1[0-9]{3}|20[0-9]{2})")
    private val HEADING_PREFIX_REGEX = Regex(
        "^(?:#{1,4}\\s+|(?:الباب|الفصل|المبحث|المطلب|الفرع|المادة|القسم|التمهيد|الخاتمة|أولاً|ثانياً|ثالثاً|رابعاً|Article|Section|Chapitre|Titre|Chapter)(?=$|\\s|:)).{0,120}$",
        RegexOption.IGNORE_CASE
    )

    fun computeDeterministicPassageId(
        sourceId: String,
        pageNumber: Long,
        startOffset: Int,
        endOffset: Int
    ): String {
        val canonical = "${sourceId.trim()}|$pageNumber|$startOffset|$endOffset"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "psg_${hex.take(40)}"
    }

    fun extractSectionHeading(pageText: String, upToOffset: Int, chunkEndOffset: Int = upToOffset): String? {
        if (pageText.isBlank()) return null
        val safeStart = upToOffset.coerceIn(0, pageText.length)
        val safeEnd = chunkEndOffset.coerceIn(safeStart, pageText.length)

        // 1. Check if the chunk itself starts with a heading line
        val chunkSlice = pageText.substring(safeStart, safeEnd)
        val firstLine = chunkSlice.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
        if (!firstLine.isNullOrEmpty() && HEADING_PREFIX_REGEX.matches(firstLine)) {
            return firstLine.removePrefix("#").trim().take(160)
        }

        // 2. Otherwise scan backward from safeStart for the most recent heading on the page
        val prefix = pageText.substring(0, safeStart)
        val lines = prefix.split("\n")
        for (i in lines.indices.reversed()) {
            val line = lines[i].trim()
            if (line.isEmpty()) continue
            if (HEADING_PREFIX_REGEX.matches(line)) {
                return line.removePrefix("#").trim().take(160)
            }
        }
        return null
    }

    fun extractPassagesFromPages(
        source: SourceRecord,
        pages: List<SourcePage>,
        projectDiscipline: DisciplineCategory? = null,
        maxChunkChars: Int = 700
    ): List<SourcePassage> {
        // Extract passages from uploaded files (Path A) and imported external URL sources only (never MANUAL_ENTRY).
        val discovery = source.discoveryMethodEnum()
        if (discovery != DiscoveryMethod.UPLOADED_FILE && discovery != DiscoveryMethod.EXTERNAL_URL) {
            return emptyList()
        }
        val sid = source.resolvedSourceId()
        if (sid.isBlank() || pages.isEmpty()) return emptyList()

        val domain = ResearchDomain.inferFrom(source.categoryEnum(), projectDiscipline)
        val result = mutableListOf<SourcePassage>()

        for (page in pages.sortedBy { it.pageNumber }) {
            val pageText = page.text
            if (pageText.isBlank()) continue

            val chunks = splitPageIntoOffsetChunks(pageText, maxChunkChars = maxChunkChars)
            for ((startOffset, endOffset) in chunks) {
                val snippet = pageText.substring(startOffset, endOffset).trim()
                if (snippet.isBlank()) continue

                val heading = extractSectionHeading(pageText, startOffset, endOffset)
                val keywordBase = buildString {
                    append(snippet)
                    if (!heading.isNullOrBlank()) {
                        append(' ')
                        append(heading)
                    }
                    if (source.title.isNotBlank()) {
                        append(' ')
                        append(source.title)
                    }
                }
                val keywords = ArabicTextNormalizer.tokenize(keywordBase, maxTokens = 80)
                val passageId = computeDeterministicPassageId(
                    sourceId = sid,
                    pageNumber = page.pageNumber,
                    startOffset = startOffset,
                    endOffset = endOffset
                )

                result.add(
                    SourcePassage(
                        id = passageId,
                        passageId = passageId,
                        userId = source.userId,
                        projectId = source.projectId,
                        sourceId = sid,
                        documentTitle = source.title.take(300),
                        pageNumber = page.pageNumber,
                        startOffset = startOffset.toLong(),
                        endOffset = endOffset.toLong(),
                        sectionHeading = heading,
                        text = snippet.take(4000),
                        keywords = keywords,
                        documentType = source.categoryEnum().name,
                        sourceRole = source.sourceRoleEnum().name,
                        author = source.author.take(200),
                        publicationYear = source.publicationYear?.take(40),
                        language = source.language.ifBlank { ResearchLanguage.ARABIC.labelAr }.take(80),
                        researchDomain = domain.name,
                        verificationStatus = source.verificationEnum().wireValue,
                        versionNumber = 1L
                    )
                )
            }
        }
        return result
    }

    private fun splitPageIntoOffsetChunks(
        pageText: String,
        maxChunkChars: Int
    ): List<Pair<Int, Int>> {
        val safeMax = maxChunkChars.coerceAtLeast(120)
        val lineRanges = mutableListOf<Pair<Int, Int>>()
        var cursor = 0
        while (cursor < pageText.length) {
            val nextNl = pageText.indexOf('\n', cursor)
            val lineEnd = if (nextNl == -1) pageText.length else nextNl
            val trimmedSlice = pageText.substring(cursor, lineEnd).trim()
            if (trimmedSlice.isNotEmpty()) {
                val leadTrim = pageText.indexOf(trimmedSlice.first(), cursor)
                val trailTrim = leadTrim + trimmedSlice.length
                lineRanges.add(leadTrim to trailTrim)
            }
            cursor = if (nextNl == -1) pageText.length else nextNl + 1
        }

        if (lineRanges.isEmpty()) return emptyList()

        val chunks = mutableListOf<Pair<Int, Int>>()
        var chunkStart = lineRanges.first().first
        var chunkEnd = lineRanges.first().second

        for (idx in 1 until lineRanges.size) {
            val (lineStart, lineEnd) = lineRanges[idx]
            val proposedLen = lineEnd - chunkStart
            val lineText = pageText.substring(lineStart, lineEnd)
            val startsNewHeading = HEADING_PREFIX_REGEX.matches(lineText)

            if (proposedLen > safeMax || (startsNewHeading && chunkEnd - chunkStart >= 120)) {
                appendBoundedRange(pageText, chunkStart, chunkEnd, safeMax, chunks)
                chunkStart = lineStart
                chunkEnd = lineEnd
            } else {
                chunkEnd = lineEnd
            }
        }
        appendBoundedRange(pageText, chunkStart, chunkEnd, safeMax, chunks)
        return chunks
    }

    private fun appendBoundedRange(
        pageText: String,
        start: Int,
        end: Int,
        maxLen: Int,
        out: MutableList<Pair<Int, Int>>
    ) {
        if (end - start <= maxLen) {
            if (pageText.substring(start, end).isNotBlank()) {
                out.add(start to end)
            }
            return
        }
        var cur = start
        while (cur < end) {
            var nextEnd = (cur + maxLen).coerceAtMost(end)
            if (nextEnd < end) {
                val lastSpace = pageText.lastIndexOf(' ', nextEnd)
                if (lastSpace > cur + maxLen / 2) {
                    nextEnd = lastSpace
                }
            }
            if (nextEnd <= cur) nextEnd = (cur + maxLen).coerceAtMost(end)
            if (pageText.substring(cur, nextEnd).isNotBlank()) {
                out.add(cur to nextEnd)
            }
            cur = nextEnd
            while (cur < end && pageText[cur].isWhitespace()) cur++
        }
    }

    fun matchesFilter(passage: SourcePassage, filter: RetrievalFilter): Boolean {
        if (!filter.projectId.isNullOrBlank() && passage.projectId != filter.projectId) {
            return false
        }
        if (filter.sourceCategory != null && passage.categoryEnum() != filter.sourceCategory) {
            return false
        }
        if (filter.sourceRole != null && passage.roleEnum() != filter.sourceRole) {
            return false
        }
        if (filter.researchDomain != null && passage.domainEnum() != filter.researchDomain) {
            return false
        }
        if (filter.verificationStatus != null && passage.verificationEnum() != filter.verificationStatus) {
            return false
        }
        if (!filter.language.isNullOrBlank()) {
            val targetLang = ArabicTextNormalizer.normalize(filter.language)
            val passageLang = ArabicTextNormalizer.normalize(passage.language)
            if (!passageLang.contains(targetLang)) return false
        }
        if (!filter.author.isNullOrBlank()) {
            val targetAuthor = ArabicTextNormalizer.normalize(filter.author)
            val passageAuthor = ArabicTextNormalizer.normalize(passage.author)
            if (!passageAuthor.contains(targetAuthor)) return false
        }
        if (filter.publicationYearFrom != null || filter.publicationYearTo != null) {
            val year = passage.publicationYear?.let { YEAR_REGEX.find(it)?.value?.toIntOrNull() }
                ?: return false
            if (filter.publicationYearFrom != null && year < filter.publicationYearFrom) return false
            if (filter.publicationYearTo != null && year > filter.publicationYearTo) return false
        }
        return true
    }

    fun searchExactText(
        query: String,
        passages: List<SourcePassage>,
        filter: RetrievalFilter = RetrievalFilter(),
        limit: Int = 20
    ): List<PassageSearchHit> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()
        val normalizedQuery = ArabicTextNormalizer.normalize(cleanQuery)

        return passages.asSequence()
            .filter { matchesFilter(it, filter) }
            .mapNotNull { passage ->
                val rawMatches = countOccurrencesIgnoreCase(passage.text, cleanQuery)
                val normalizedMatches = if (normalizedQuery.isNotEmpty()) {
                    countOccurrencesIgnoreCase(ArabicTextNormalizer.normalize(passage.text), normalizedQuery)
                } else {
                    0
                }
                when {
                    rawMatches > 0 -> PassageSearchHit(
                        passage = passage,
                        backend = SearchBackend.EXACT_TEXT,
                        score = 10.0 + rawMatches.toDouble(),
                        matchedTerms = listOf(cleanQuery)
                    )
                    normalizedMatches > 0 -> PassageSearchHit(
                        passage = passage,
                        backend = SearchBackend.EXACT_TEXT,
                        score = 5.0 + normalizedMatches.toDouble(),
                        matchedTerms = listOf(cleanQuery)
                    )
                    else -> null
                }
            }
            .sortedByDescending { it.score }
            .take(limit)
            .toList()
    }

    fun searchByKeywords(
        query: String,
        passages: List<SourcePassage>,
        filter: RetrievalFilter = RetrievalFilter(),
        limit: Int = 20
    ): List<PassageSearchHit> {
        val rawNorm = ArabicTextNormalizer.normalize(query)
        if (rawNorm.isEmpty()) return emptyList()
        val queryWords = rawNorm.split(" ")
            .asSequence()
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .toList()
        // Drop stop words unless all words were stop words
        val queryTokens = ArabicTextNormalizer.tokenize(query).let { tokens ->
            if (tokens.isNotEmpty()) {
                queryWords.filter { w -> tokens.contains(w) }.ifEmpty { tokens }
            } else emptyList()
        }
        if (queryTokens.isEmpty()) return emptyList()

        return passages.asSequence()
            .filter { matchesFilter(it, filter) }
            .mapNotNull { passage ->
                val passageTokens = buildSet {
                    val base = if (passage.keywords.isNotEmpty()) {
                        passage.keywords.map { ArabicTextNormalizer.normalize(it) }
                    } else {
                        ArabicTextNormalizer.tokenize("${passage.text} ${passage.sectionHeading.orEmpty()} ${passage.documentTitle}")
                    }
                    for (t in base) {
                        addAll(ArabicTextNormalizer.expandArabicVariants(t))
                    }
                }
                val matched = queryTokens.filter { qt ->
                    ArabicTextNormalizer.expandArabicVariants(qt).any { it in passageTokens }
                }
                if (matched.size < queryTokens.size) {
                    return@mapNotNull null
                }

                val normText = ArabicTextNormalizer.normalize(passage.text)
                val normHeading = ArabicTextNormalizer.normalize(passage.sectionHeading.orEmpty())
                var termFreqScore = 0.0
                for (tok in matched) {
                    termFreqScore += countOccurrencesIgnoreCase(normText, tok)
                    if (normHeading.contains(tok)) termFreqScore += 2.0
                }
                PassageSearchHit(
                    passage = passage,
                    backend = SearchBackend.KEYWORD,
                    score = matched.size.toDouble() * 10.0 + termFreqScore,
                    matchedTerms = matched
                )
            }
            .sortedByDescending { it.score }
            .take(limit)
            .toList()
    }

    fun cosineSimilarity(a: List<Double>, b: List<Double>): Double {
        if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            val x = a[i]
            val y = b[i]
            dot += x * y
            normA += x * x
            normB += y * y
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom <= 1e-12) 0.0 else (dot / denom).coerceIn(-1.0, 1.0)
    }

    fun searchSemanticWithVector(
        queryVector: List<Double>,
        passages: List<SourcePassage>,
        filter: RetrievalFilter = RetrievalFilter(),
        limit: Int = 20,
        minSimilarity: Double = 0.2
    ): List<PassageSearchHit> {
        if (queryVector.isEmpty()) return emptyList()
        return passages.asSequence()
            .filter { matchesFilter(it, filter) && it.embeddingVector.isNotEmpty() }
            .mapNotNull { passage ->
                val sim = cosineSimilarity(queryVector, passage.embeddingVector)
                if (sim >= minSimilarity) {
                    PassageSearchHit(
                        passage = passage,
                        backend = SearchBackend.SEMANTIC,
                        score = sim
                    )
                } else {
                    null
                }
            }
            .sortedByDescending { it.score }
            .take(limit)
            .toList()
    }

    private fun countOccurrencesIgnoreCase(haystack: String, needle: String): Int {
        if (needle.isEmpty() || haystack.length < needle.length) return 0
        var count = 0
        var index = 0
        while (true) {
            val found = haystack.indexOf(needle, startIndex = index, ignoreCase = true)
            if (found < 0) break
            count++
            index = found + needle.length
        }
        return count
    }
}
