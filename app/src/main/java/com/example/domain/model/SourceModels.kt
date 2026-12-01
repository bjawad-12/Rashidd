package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.Normalizer

enum class DiscoveryMethod(val labelAr: String) {
    UPLOADED_FILE("ملف مرفوع"),
    MANUAL_ENTRY("إدخال يدوي"),
    EXTERNAL_URL("مصدر إلكتروني خارجي");

    companion object {
        fun fromRaw(raw: String?): DiscoveryMethod =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MANUAL_ENTRY
    }
}

enum class EngineAffiliation(val labelAr: String) {
    ENGINE_ISLAMIC("المحرك الشرعي"),
    ENGINE_LEGAL("المحرك القانوني"),
    ENGINE_NEUTRAL("محايد / عام");

    companion object {
        fun fromRaw(raw: String?): EngineAffiliation =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ENGINE_NEUTRAL
    }
}

enum class SourceRole(val labelAr: String) {
    GENERAL_REFERENCE("مرجع عام"),
    PREVIOUS_STUDY("دراسة سابقة"),
    THEORETICAL_FRAMEWORK("إطار نظري"),
    PRIMARY_SOURCE("مصدر أولي");

    companion object {
        fun fromRaw(raw: String?): SourceRole =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: GENERAL_REFERENCE
    }
}

enum class SourceCategory(val wireValue: String, val labelAr: String) {
    LEGISLATION("LEGISLATION", "تشريع / نص قانوني"),
    JUDICIAL_DECISION("JUDICIAL_DECISION", "حكم / قرار قضائي"),
    LEGAL_BOOK("LEGAL_BOOK", "مرجع / كتاب قانوني"),
    ISLAMIC_HERITAGE("ISLAMIC_HERITAGE", "مصدر تراثي إسلامي"),
    FIQH_USUL("FIQH_USUL", "فقه وأصول فقه"),
    HADITH_TAFSIR("HADITH_TAFSIR", "حديث وتفسير"),
    THESIS("THESIS", "رسالة جامعية / أطروحة"),
    ARTICLE("ARTICLE", "مقال علمي محكم"),
    LECTURE("LECTURE", "محاضرة / درس أكاديمي"),
    OTHER("OTHER", "مصدر آخر");

    fun toLegacySourceType(): SourceType = when (this) {
        LEGISLATION -> SourceType.LEGISLATION
        JUDICIAL_DECISION -> SourceType.COURT_RULING
        LEGAL_BOOK -> SourceType.BOOK
        ISLAMIC_HERITAGE, FIQH_USUL, HADITH_TAFSIR -> SourceType.HERITAGE_BOOK
        THESIS -> SourceType.THESIS
        ARTICLE -> SourceType.ARTICLE
        LECTURE, OTHER -> SourceType.OTHER
    }

    companion object {
        fun fromRaw(raw: String?): SourceCategory {
            val cleaned = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(cleaned, ignoreCase = true) ||
                    it.wireValue.equals(cleaned, ignoreCase = true)
            } ?: when (cleaned.uppercase()) {
                "BOOK" -> LEGAL_BOOK
                "COURT_RULING" -> JUDICIAL_DECISION
                "HERITAGE_BOOK" -> ISLAMIC_HERITAGE
                else -> OTHER
            }
        }
    }
}

enum class SourceVerificationStatus(val wireValue: String, val labelAr: String) {
    VERIFIED("verified", "موثق ومطابق"),
    PARTIALLY_VERIFIED("partially_verified", "موثق جزئياً"),
    UNVERIFIED("unverified", "غير موثق بعد");

    companion object {
        fun fromRaw(raw: String?): SourceVerificationStatus =
            entries.firstOrNull {
                it.wireValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: UNVERIFIED
    }
}

enum class SourceExtractionStatus(val wireValue: String, val labelAr: String) {
    NOT_APPLICABLE("not_applicable", "إدخال يدوي (بدون ملف)"),
    QUEUED("queued", "في قائمة الانتظار"),
    EXTRACTING("extracting", "جارٍ استخراج النص"),
    EXTRACTED("extracted", "تم استخراج النص"),
    NEEDS_VERIFICATION("needs_verification", "OCR — يحتاج تحقق الباحث"),
    PARTIAL("partial", "مكتمل جزئياً"),
    FAILED("failed", "تعذّر الاستخراج");

    companion object {
        fun fromRaw(raw: String?): SourceExtractionStatus =
            entries.firstOrNull {
                it.wireValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: NOT_APPLICABLE
    }
}

enum class FieldOrigin(val wireValue: String, val labelAr: String) {
    AUTO_EXTRACTED("auto_extracted", "مستخرج آلياً"),
    RESEARCHER_EDITED("researcher_edited", "محرّر من الباحث");

    companion object {
        fun fromRaw(raw: String?): FieldOrigin? =
            entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true) ||
                    it.wireValue.equals(raw?.trim(), ignoreCase = true)
            }
    }
}

object BibliographicFieldKeys {
    const val TITLE = "title"
    const val AUTHOR = "author"
    const val PUBLISHER = "publisher"
    const val PUBLICATION_PLACE = "publicationPlace"
    const val PUBLICATION_YEAR = "publicationYear"
    const val EDITION = "edition"
    const val VOLUME = "volume"
    const val PAGE_COUNT = "pageCount"
    const val SOURCE_TYPE = "sourceType"
    const val LANGUAGE = "language"
    const val SUBJECT = "subject"

    val ALL_KEYS = setOf(
        TITLE,
        AUTHOR,
        PUBLISHER,
        PUBLICATION_PLACE,
        PUBLICATION_YEAR,
        EDITION,
        VOLUME,
        PAGE_COUNT,
        SOURCE_TYPE,
        LANGUAGE,
        SUBJECT
    )
}

data class ExtractedSourcePage(
    val pageNumber: Int,
    val text: String,
    val isOcr: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class SourceRecord(
    @DocumentId val id: String = "",
    val sourceId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val discoveryMethod: String = DiscoveryMethod.MANUAL_ENTRY.name,
    val sourceRole: String = SourceRole.GENERAL_REFERENCE.name,
    val author: String = "",
    val title: String = "",
    val publisher: String? = null,
    val publicationPlace: String? = null,
    val publicationYear: String? = null,
    val edition: String? = null,
    val volume: String? = null,
    val pageCount: Long = 0L,
    val sourceType: String = SourceCategory.OTHER.name,
    val language: String = ResearchLanguage.ARABIC.labelAr,
    val subject: String? = null,
    val verificationStatus: String = SourceVerificationStatus.UNVERIFIED.wireValue,
    val originalFilePath: String? = null,
    val originalFileName: String? = null,
    val mimeType: String? = null,
    val fileHash: String? = null,
    val sourceUrl: String? = null,
    val extractionMethod: String? = null,
    val engineAffiliation: String = EngineAffiliation.ENGINE_NEUTRAL.name,
    val manualExcerpt: String? = null,
    val manualExcerptPage: Long? = null,
    val extractionStatus: String = SourceExtractionStatus.NOT_APPLICABLE.wireValue,
    val extractionMessage: String? = null,
    val hasOcrPages: Boolean = false,
    val collections: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val readingNotes: String? = null,
    val fieldOrigins: Map<String, String> = emptyMap(),
    // Prompt 5 — Tunisian Legal Classification & Temporal Verification (nullable/opt-in)
    val legalSourceClass: String? = null,
    val legalSourceClassConfirmed: Boolean = false,
    val promulgationDate: String? = null,
    val publicationDate: String? = null,
    val entryIntoForceDate: String? = null,
    val lastAmendedDate: String? = null,
    val repealDate: String? = null,
    val temporalStatus: String? = null,
    val temporalStatusSource: String? = null,
    val temporalStatusConfirmed: Boolean = false,
    // Prompt 6 — Islamic Studies & Heritage Metadata (nullable/opt-in, strictly for FIQH_USUL / ISLAMIC_HERITAGE / HADITH_TAFSIR)
    val madhhab: String? = null,
    val madhhabConfirmed: Boolean = false,
    val authorSchool: String? = null,
    val workGenre: String? = null,
    val editionName: String? = null,
    val editionYear: String? = null,
    val editorName: String? = null,
    val publisherName: String? = null,
    val volumeCount: String? = null,
    val numberingSystem: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedSourceId(): String = sourceId.ifBlank { id }
    fun discoveryMethodEnum(): DiscoveryMethod = DiscoveryMethod.fromRaw(discoveryMethod)
    fun engineAffiliationEnum(): EngineAffiliation = EngineAffiliation.fromRaw(engineAffiliation)
    fun sourceRoleEnum(): SourceRole = SourceRole.fromRaw(sourceRole)
    fun categoryEnum(): SourceCategory = SourceCategory.fromRaw(sourceType)
    fun verificationEnum(): SourceVerificationStatus = SourceVerificationStatus.fromRaw(verificationStatus)
    fun extractionStatusEnum(): SourceExtractionStatus = SourceExtractionStatus.fromRaw(extractionStatus)
    fun legalSourceClassEnum(): LegalSourceClass? = LegalSourceClass.fromRaw(legalSourceClass)
    fun temporalStatusEnum(): LegalTemporalStatus = LegalTemporalStatus.fromRaw(temporalStatus)
    fun supportsLegalClassification(): Boolean {
        val affiliation = engineAffiliationEnum()
        if (affiliation == EngineAffiliation.ENGINE_ISLAMIC) return false
        if (discoveryMethodEnum() == DiscoveryMethod.EXTERNAL_URL &&
            affiliation != EngineAffiliation.ENGINE_LEGAL
        ) {
            return false
        }
        return categoryEnum() in setOf(
            SourceCategory.LEGISLATION,
            SourceCategory.JUDICIAL_DECISION,
            SourceCategory.LEGAL_BOOK,
            SourceCategory.ARTICLE
        )
    }
    fun madhhabEnum(): IslamicMadhhab? = IslamicMadhhab.fromRaw(madhhab)
    fun authorSchoolEnum(): IslamicMadhhab? = IslamicMadhhab.fromRaw(authorSchool)
    fun workGenreEnum(): IslamicWorkGenre? = IslamicWorkGenre.fromRaw(workGenre)
    fun numberingSystemEnum(): HeritageNumberingSystem = HeritageNumberingSystem.fromRaw(numberingSystem)
    fun supportsIslamicClassification(): Boolean {
        val affiliation = engineAffiliationEnum()
        if (affiliation == EngineAffiliation.ENGINE_LEGAL) return false
        if (discoveryMethodEnum() == DiscoveryMethod.EXTERNAL_URL &&
            affiliation != EngineAffiliation.ENGINE_ISLAMIC
        ) {
            return false
        }
        return categoryEnum() in setOf(
            SourceCategory.FIQH_USUL,
            SourceCategory.ISLAMIC_HERITAGE,
            SourceCategory.HADITH_TAFSIR
        )
    }

    fun originOf(fieldKey: String): FieldOrigin? = FieldOrigin.fromRaw(fieldOrigins[fieldKey])

    fun withRole(newRole: SourceRole): SourceRecord = copy(sourceRole = newRole.name)

    fun toLegacyResearchSource(): ResearchSource = ResearchSource(
        id = resolvedSourceId(),
        userId = userId,
        projectId = projectId,
        sourceType = categoryEnum().toLegacySourceType().name,
        title = title,
        author = author,
        publisher = publisher,
        edition = edition,
        year = publicationYear,
        volumeOrPart = volume,
        pageRange = if (manualExcerptPage != null) "ص $manualExcerptPage" else if (pageCount > 0) "$pageCount ص" else null,
        readingSummary = readingNotes,
        literalQuote = manualExcerpt,
        urlOrIdentifier = sourceUrl,
        verifiedByResearcher = verificationEnum() == SourceVerificationStatus.VERIFIED,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Keep
@IgnoreExtraProperties
data class SourcePage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sourceId: String = "",
    val pageNumber: Long = 1L,
    val text: String = "",
    val isOcr: Boolean = false,
    val extractionMethod: String = "",
    val createdAt: Timestamp? = null
)

data class DuplicateMatch(
    val existingSource: SourceRecord,
    val matchedByTitleAndAuthor: Boolean,
    val matchedByFileHash: Boolean
)

data class DuplicateCheckResult(
    val isDuplicate: Boolean,
    val matches: List<DuplicateMatch>
)

object SourceDuplicateDetector {

    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val PUNCT_AND_SPACE_REGEX = Regex("[\\s\\p{Punct}،؛؟«»]+")

    fun checkDuplicates(
        candidateTitle: String,
        candidateAuthor: String,
        candidateFileHash: String?,
        discoveryMethod: DiscoveryMethod,
        existingSources: List<SourceRecord>,
        excludeSourceId: String? = null
    ): DuplicateCheckResult {
        val normTitle = normalizeKey(candidateTitle)
        val normAuthor = normalizeKey(candidateAuthor)
        val normHash = candidateFileHash?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        val matches = existingSources.mapNotNull { existing ->
            if (!excludeSourceId.isNullOrBlank() && existing.resolvedSourceId() == excludeSourceId) {
                return@mapNotNull null
            }

            val existingTitle = normalizeKey(existing.title)
            val existingAuthor = normalizeKey(existing.author)
            val titleAndAuthorMatch = normTitle.isNotEmpty() &&
                normAuthor.isNotEmpty() &&
                normTitle == existingTitle &&
                normAuthor == existingAuthor

            val fileHashMatch = discoveryMethod == DiscoveryMethod.UPLOADED_FILE &&
                normHash != null &&
                !existing.fileHash.isNullOrBlank() &&
                normHash == existing.fileHash.trim().lowercase()

            if (titleAndAuthorMatch || fileHashMatch) {
                DuplicateMatch(
                    existingSource = existing,
                    matchedByTitleAndAuthor = titleAndAuthorMatch,
                    matchedByFileHash = fileHashMatch
                )
            } else {
                null
            }
        }

        return DuplicateCheckResult(
            isDuplicate = matches.isNotEmpty(),
            matches = matches
        )
    }

    fun mergeRecords(existing: SourceRecord, incoming: SourceRecord): SourceRecord {
        val mergedCollections = (existing.collections + incoming.collections)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)

        val mergedTags = (existing.tags + incoming.tags)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(15)

        val mergedNotes = listOfNotNull(
            existing.readingNotes?.trim()?.takeIf { it.isNotEmpty() },
            incoming.readingNotes?.trim()?.takeIf { it.isNotEmpty() && it != existing.readingNotes?.trim() }
        ).joinToString("\n---\n").ifBlank { null }

        val mergedOrigins = existing.fieldOrigins.toMutableMap().apply {
            incoming.fieldOrigins.forEach { (key, value) ->
                if (key in BibliographicFieldKeys.ALL_KEYS) {
                    put(key, value)
                }
            }
        }

        return existing.copy(
            publisher = incoming.publisher?.takeIf { it.isNotBlank() } ?: existing.publisher,
            publicationPlace = incoming.publicationPlace?.takeIf { it.isNotBlank() } ?: existing.publicationPlace,
            publicationYear = incoming.publicationYear?.takeIf { it.isNotBlank() } ?: existing.publicationYear,
            edition = incoming.edition?.takeIf { it.isNotBlank() } ?: existing.edition,
            volume = incoming.volume?.takeIf { it.isNotBlank() } ?: existing.volume,
            pageCount = maxOf(existing.pageCount, incoming.pageCount),
            subject = incoming.subject?.takeIf { it.isNotBlank() } ?: existing.subject,
            sourceUrl = incoming.sourceUrl?.takeIf { it.isNotBlank() } ?: existing.sourceUrl,
            manualExcerpt = incoming.manualExcerpt?.takeIf { it.isNotBlank() } ?: existing.manualExcerpt,
            manualExcerptPage = incoming.manualExcerptPage ?: existing.manualExcerptPage,
            collections = mergedCollections,
            tags = mergedTags,
            readingNotes = mergedNotes,
            fieldOrigins = mergedOrigins
        )
    }

    internal fun normalizeKey(raw: String): String {
        val noDiacritics = DIACRITICS_REGEX.replace(raw, "")
        val decomposed = Normalizer.normalize(noDiacritics, Normalizer.Form.NFKC)
        val sb = StringBuilder(decomposed.length)
        for (ch in decomposed.lowercase()) {
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                else -> ch
            }
            sb.append(mapped)
        }
        return PUNCT_AND_SPACE_REGEX.replace(sb.toString(), " ").trim()
    }
}

fun List<SourceRecord>.filterByEngine(engine: EngineAffiliation): List<SourceRecord> =
    filter { it.engineAffiliationEnum() == engine }

