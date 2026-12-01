package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class IslamicMadhhab(val labelAr: String) {
    MALIKI("المذهب المالكي"),
    HANAFI("المذهب الحنفي"),
    SHAFI_I("المذهب الشافعي"),
    HANBALI("المذهب الحنبلي"),
    IMAMI_TWELVER("المذهب الإمامي الإثنا عشري"),
    COMPARATIVE("فقه مقارن بين المذاهب"),
    UNSPECIFIED("غير محدد / عام");

    companion object {
        fun fromRaw(raw: String?): IslamicMadhhab? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class IslamicWorkGenre(val labelAr: String) {
    FIQH_MANUAL("متن / مصنف فقهي"),
    USUL("أصول الفقه"),
    HADITH_COLLECTION("جامع / مسند حديثي"),
    HADITH_COMMENTARY("شرح حديثي"),
    TAFSIR("تفسير القرآن الكريم"),
    LEXICON("معجم / غريب ألفاظ"),
    QAWAID("القواعد الفقهية"),
    KHILAF("كتب الخلاف العالي / المقارن"),
    CONTEMPORARY_STUDY("دراسة شرعية معاصرة"),
    OTHER("مصنف شرعي آخر");

    companion object {
        fun fromRaw(raw: String?): IslamicWorkGenre? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class HeritageNumberingSystem(val labelAr: String) {
    PAGE("ترقيم الصفحات (محدد بطبعة)"),
    SECTION("الأبواب / الأقسام"),
    CHAPTER("الكتب / الفصول"),
    HADITH_NUMBER("أرقام الأحاديث"),
    VERSE("أرقام الآيات"),
    OTHER("نظام ترقيم آخر"),
    UNKNOWN("غير معروف / غير محدد");

    companion object {
        fun fromRaw(raw: String?): HeritageNumberingSystem =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

enum class IslamicPassageLabel(val labelAr: String) {
    MATN("متن المؤلف الأصلي"),
    SHARH("شرح"),
    HASHIYA("حاشية"),
    TAHQIQ_NOTE("تعليق المحقق"),
    TAKHRIJ("تخريج حديثي"),
    TRANSLATION("ترجمة");

    companion object {
        fun fromRaw(raw: String?): IslamicPassageLabel =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MATN
    }
}

enum class IslamicClaimType(val labelAr: String) {
    QUOTE("نقل حرفي (QUOTE)"),
    POSITION("قول / اختيار العالم (POSITION)"),
    MADHHAB("المعتمد في المذهب (MADHHAB)"),
    DISAGREEMENT("خلاف فقهي (DISAGREEMENT)"),
    RESEARCHER_NOTE("تأويل / ملاحظة الباحث (RESEARCHER_NOTE)"),
    AI_SYNTHESIS("تركيب تحليلي بالذكاء الاصطناعي (AI_SYNTHESIS)");

    companion object {
        fun fromRaw(raw: String?): IslamicClaimType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AI_SYNTHESIS
    }
}

data class HeritageCitationAssessment(
    val isEditionComplete: Boolean,
    val missingHeritageFields: List<String>,
    val numberingSystem: HeritageNumberingSystem,
    val requiresPageVerification: Boolean,
    val pageVerificationNotice: String?
)

data class HadithExtract(
    val isnadText: String?,
    val matnText: String,
    val narrations: List<String>,
    val grading: String?,
    val gradedByMuhaddith: String?,
    val sourcePageDisplay: String?
)

data class UsulQawaidExtract(
    val principleText: String?,
    val citedDalil: String?,
    val exceptions: List<String>,
    val scopeWarning: String
)

data class IslamicRetrievedHit(
    val hit: PassageSearchHit,
    val source: SourceRecord,
    val madhhab: IslamicMadhhab,
    val authorSchool: IslamicMadhhab?,
    val workGenre: IslamicWorkGenre,
    val passageLabel: IslamicPassageLabel,
    val heritageAssessment: HeritageCitationAssessment,
    val displayPageNumber: Long?,
    val pageDisplayLabel: String,
    val hadithExtract: HadithExtract? = null,
    val usulExtract: UsulQawaidExtract? = null
)

@Keep
@IgnoreExtraProperties
data class IslamicAppliedSource(
    val passageId: String = "",
    val sourceId: String = "",
    val documentTitle: String = "",
    val pageNumber: Long? = null,
    val pageDisplayLabel: String = "",
    val pageVerificationRequired: Boolean = false,
    val madhhab: String = IslamicMadhhab.UNSPECIFIED.name,
    val authorSchool: String? = null,
    val workGenre: String = IslamicWorkGenre.OTHER.name,
    val sourceLabel: String = IslamicPassageLabel.MATN.name,
    val editionSummary: String = "",
    val relevance: String = ""
)

@Keep
@IgnoreExtraProperties
data class MadhhabPositionEntry(
    val madhhab: String = IslamicMadhhab.UNSPECIFIED.name,
    val scholarOrSource: String = "",
    val positionText: String = "",
    val isScholarPersonalPosition: Boolean = false,
    val supportingPassageIds: List<String> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class IslamicDisagreement(
    val issue: String = "",
    val scope: String = "CROSS_MADHHAB",
    val positions: List<String> = emptyList(),
    val passageIds: List<String> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class IslamicClaim(
    val claimText: String = "",
    val claimType: String = IslamicClaimType.AI_SYNTHESIS.name,
    val madhhabAttribution: String = IslamicMadhhab.UNSPECIFIED.name,
    val passageIds: List<String> = emptyList(),
    val supportingPassageIds: List<String> = emptyList(),
    val conflictingPassageIds: List<String> = emptyList(),
    val confidence: String = RuleConfidence.MEDIUM.name,
    val attributionNote: String = ""
) {
    fun claimTypeEnum(): IslamicClaimType = IslamicClaimType.fromRaw(claimType)
}

@Keep
@IgnoreExtraProperties
data class IslamicUncertainty(
    val issue: String = "",
    val reason: String = ""
)

@Keep
@IgnoreExtraProperties
data class IslamicMissingEvidence(
    val issue: String = "",
    val suggestion: String = ""
)

@Keep
@IgnoreExtraProperties
data class IslamicAnalysisSession(
    @DocumentId val id: String = "",
    val analysisId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val researchQuestion: String = "",
    val madhhabFilters: List<String> = emptyList(),
    val workGenreFilter: String? = null,
    val hiddenLabels: List<String> = emptyList(),
    val appliedSources: List<IslamicAppliedSource> = emptyList(),
    val madhhabPositions: List<MadhhabPositionEntry> = emptyList(),
    val disagreements: List<IslamicDisagreement> = emptyList(),
    val analysisNarrative: String = "",
    val claims: List<IslamicClaim> = emptyList(),
    val uncertainties: List<IslamicUncertainty> = emptyList(),
    val missingEvidence: List<IslamicMissingEvidence> = emptyList(),
    val acceptedPassageIds: List<String> = emptyList(),
    val rejectedPassageIds: List<String> = emptyList(),
    val hasSufficientEvidence: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedAnalysisId(): String = analysisId.ifBlank { id }
}

object IslamicResearchEngine {

    const val PAGE_VERIFICATION_FLAG =
        "page number requires verification against a specific edition (يلزم التحقق من رقم الصفحة مقابل طبعة محددة)"

    private val ISLAMIC_SOURCE_CATEGORIES = setOf(
        SourceCategory.FIQH_USUL,
        SourceCategory.ISLAMIC_HERITAGE,
        SourceCategory.HADITH_TAFSIR
    )

    private val TAKHRIJ_PREFIX_REGEX = Regex(
        "(?:\\[تخريج\\]|تخريج:|خرّجه|أخرجه\\s+(?:البخاري|مسلم|أحمد|أبو داود|الترمذي|النسائي|ابن ماجه|الدارقطني|البيهقي|الحاكم))",
        RegexOption.IGNORE_CASE
    )
    private val TAHQIQ_PREFIX_REGEX = Regex(
        "(?:\\[تحقيق\\]|تعليق\\s+المحقق|قال\\s+المحقق|هامش\\s+المحقق|تحقيق\\s*:)"
    )
    private val HASHIYA_PREFIX_REGEX = Regex(
        "(?:\\[حاشية\\]|حاشية\\s*:|قال\\s+المحشي|في\\s+الحاشية|قوله\\s+في\\s+الحاشية)"
    )
    private val SHARH_PREFIX_REGEX = Regex(
        "(?:\\[شرح\\]|الشرح\\s*:|قال\\s+الشارح|شرح\\s+المصنف|\\(ش\\)|قوله\\s*:)"
    )
    private val TRANSLATION_PREFIX_REGEX = Regex(
        "(?:\\[ترجمة\\]|الترجمة\\s*:|مترجم\\s+عن)",
        RegexOption.IGNORE_CASE
    )
    private val MATN_PREFIX_REGEX = Regex(
        "(?:\\[متن\\]|المتن\\s*:|قال\\s+المصنف|نص\\s+المتن)"
    )

    private val ISNAD_START_REGEX = Regex(
        "(?:حَدَّثَنَا|حدثنا|حَدَّثَنِي|حدثني|أَخْبَرَنَا|أخبرنا|أَخْبَرَنِي|أخبرني|أَنْبَأَنَا|أنبأنا|سَمِعْتُ|سمعت|عَنْ\\s+\\S+)"
    )
    private val PROPHETIC_PIVOT_REGEX = Regex(
        "(?:قَالَ\\s+رَسُولُ\\s+اللَّهِ|قال\\s+رسول\\s+الله|أَنَّ\\s+رَسُولَ\\s+اللَّهِ|أن\\s+رسول\\s+الله|عَنِ\\s+النَّبِيِّ|عن\\s+النبي|قَالَ\\s+النَّبِيُّ|قال\\s+النبي)[^:]*?(?::|«|\"|أَنَّهُ\\s+قَالَ|أنه\\s+قال|قَالَ|قال)"
    )
    private val NAMED_MUHADDITH_GRADING_REGEX = Regex(
        "(?:قال|حكم|صححه|حسنه|ضعفه|رواه)\\s+(الترمذي|البخاري|مسلم|أحمد|ابن حجر|الحافظ ابن حجر|الذهبي|الألباني|شعيب الأرناؤوط|ابن معين|أبو زرعة|أبو حاتم|الدارقطني|البيهقي|النووي|ابن حبان|الحاكم|ابن خزيمة|المنذري|الهيثمي|العراقي|البوصيري)\\s*[:،]?\\s*(حديث\\s+صحيح|صحيح\\s+لغيره|صحيح\\s+الإسناد|حسن\\s+صحيح|حسن\\s+لغيره|حسن\\s+الإسناد|صحيح|حسن|ضعيف\\s+جداً|ضعيف\\s+الإسناد|ضعيف|منكر|موضوع|متفق\\s+عليه)",
        RegexOption.IGNORE_CASE
    )
    private val POST_GRADING_NAMED_REGEX = Regex(
        "(حديث\\s+صحيح|حسن\\s+صحيح|صحيح|حسن|ضعيف)\\s+(?:عند|برواية|بحكم|تصحیح|تصحيح|تحسين|تضعيف)\\s+(الترمذي|البخاري|مسلم|أحمد|ابن حجر|الذهبي|الألباني|شعيب الأرناؤوط|الدارقطني|البيهقي|النووي|ابن حبان|الحاكم)",
        RegexOption.IGNORE_CASE
    )

    private val NARRATION_SPLIT_REGEX = Regex(
        "(?=\\n\\s*(?:وفي\\s+رواية|وحدثنا|وحدثني|وأخبرنا|طريق\\s+آخر|الرواية\\s+الثانية)(?:\\s|$|:))"
    )

    private val USUL_PRINCIPLE_REGEX = Regex(
        "(?:القاعدة|الأصل\\s+في|قاعدة\\s*:|الأمر\\s+يقتضي|النهي\\s+يقتضي|المشقة\\s+تجلب\\s+التيسير|لا\\s+ضرر\\s+ولا\\s+ضرار|اليقين\\s+لا\\s+يزول\\s+بالشك|الأمور\\s+بمقاصدها|العادة\\s+محكمة)[^\\n]{0,260}"
    )
    private val USUL_DALIL_REGEX = Regex(
        "(?:الدليل|وجه\\s+الدلالة|استدل\\s+بـ|لقوله\\s+تعالى|لقوله\\s+صلى\\s+الله\\s+عليه\\s+وسلم)[^\\n]{0,300}"
    )
    private val USUL_EXCEPTION_REGEX = Regex(
        "(?:ويستثنى\\s+من\\s+ذلك|الاستثناء\\s*:|يخرج\\s+عن\\s+هذه\\s+القاعدة|إلا\\s+في\\s+صور)[^\\n]{0,240}"
    )

    private val EXPLICIT_IJMA_REGEX = Regex(
        "(?:الإجماع|إجماع\\s+العلماء|إجماع\\s+الأمة|إجماعاً|أجمع\\s+العلماء|أجمع\\s+الفقهاء|أجمعوا\\s+على|لا\\s+خلاف\\s+فيه|مجمع\\s+عليه)"
    )
    private val CLAIMED_IJMA_REGEX = Regex(
        "(?:إجماع|أجمع|مجمع\\s+عليه|بالإجماع|اتفق\\s+جميع|ijma)"
    )
    private val GRADING_ASSERTION_REGEX = Regex(
        "(?:حديث\\s+صحيح|حديث\\s+حسن|حديث\\s+ضعيف|صححه|ضعفه|سنده\\s+صحيح|إسناده\\s+صحيح|متفق\\s+عليه)"
    )

    private val AFFIRMATIVE_RULING_MARKERS = listOf(
        "يجوز", "مباح", "واجب", "فرض", "مندوب", "مستحب", "يصح", "صحيح العقد", "لا بأس"
    )
    private val NEGATIVE_RULING_MARKERS = listOf(
        "لا يجوز", "حرام", "محرم", "مكروه", "يبطل", "باطل", "فاسد", "يمتنع", "منهي عنه", "لا يصح"
    )

    fun isIslamicSource(source: SourceRecord): Boolean =
        source.supportsIslamicClassification() &&
            source.categoryEnum() in ISLAMIC_SOURCE_CATEGORIES

    fun assessHeritageCitation(source: SourceRecord): HeritageCitationAssessment {
        val missing = buildList {
            if (source.editionName.isNullOrBlank()) add("editionName (اسم الطبعة)")
            if (source.editionYear.isNullOrBlank()) add("editionYear (سنة الطبعة)")
            if (source.editorName.isNullOrBlank()) add("editorName (اسم المحقق)")
            if (source.publisherName.isNullOrBlank()) add("publisherName (دار النشر)")
            if (source.volumeCount.isNullOrBlank()) add("volumeCount (عدد الأجزاء)")
            if (source.numberingSystemEnum() == HeritageNumberingSystem.UNKNOWN) {
                add("numberingSystem (نظام الترقيم)")
            }
        }
        val numSys = source.numberingSystemEnum()
        val requiresVerification = numSys == HeritageNumberingSystem.UNKNOWN
        return HeritageCitationAssessment(
            isEditionComplete = missing.isEmpty(),
            missingHeritageFields = missing,
            numberingSystem = numSys,
            requiresPageVerification = requiresVerification,
            pageVerificationNotice = if (requiresVerification) PAGE_VERIFICATION_FLAG else null
        )
    }

    fun formatEditionSummary(source: SourceRecord): String {
        val parts = buildList {
            source.editorName?.takeIf { it.isNotBlank() }?.let { add("تحقيق: $it") }
            source.editionName?.takeIf { it.isNotBlank() }?.let { add("طبعة: $it") }
            source.publisherName?.takeIf { it.isNotBlank() }?.let { add("دار: $it") }
            source.editionYear?.takeIf { it.isNotBlank() }?.let { add("سنة: $it") }
            source.volumeCount?.takeIf { it.isNotBlank() }?.let { add("الأجزاء: $it") }
        }
        return if (parts.isEmpty()) "بيانات الطبعة والتحقيق غير مكتملة" else parts.joinToString(" | ")
    }

    fun classifyPassageLabel(passage: SourcePassage, source: SourceRecord): IslamicPassageLabel {
        val combined = "${passage.sectionHeading.orEmpty()}\n${passage.text}".trim()
        return when {
            TRANSLATION_PREFIX_REGEX.containsMatchIn(combined) -> IslamicPassageLabel.TRANSLATION
            TAKHRIJ_PREFIX_REGEX.containsMatchIn(combined) -> IslamicPassageLabel.TAKHRIJ
            TAHQIQ_PREFIX_REGEX.containsMatchIn(combined) -> IslamicPassageLabel.TAHQIQ_NOTE
            HASHIYA_PREFIX_REGEX.containsMatchIn(combined) -> IslamicPassageLabel.HASHIYA
            SHARH_PREFIX_REGEX.containsMatchIn(combined) -> IslamicPassageLabel.SHARH
            MATN_PREFIX_REGEX.containsMatchIn(combined) -> IslamicPassageLabel.MATN
            source.workGenreEnum() == IslamicWorkGenre.HADITH_COMMENTARY &&
                (passage.text.contains("أي:") || passage.text.contains("المراد به")) -> IslamicPassageLabel.SHARH
            else -> IslamicPassageLabel.MATN
        }
    }

    fun extractHadithDetails(
        passage: SourcePassage,
        source: SourceRecord,
        heritageAssessment: HeritageCitationAssessment
    ): HadithExtract? {
        val text = passage.text.trim()
        if (text.isEmpty()) return null
        val isHadithSource = source.categoryEnum() == SourceCategory.HADITH_TAFSIR ||
            source.workGenreEnum() in setOf(IslamicWorkGenre.HADITH_COLLECTION, IslamicWorkGenre.HADITH_COMMENTARY)
        val hasHadithSignal = ISNAD_START_REGEX.containsMatchIn(text) || PROPHETIC_PIVOT_REGEX.containsMatchIn(text)
        if (!isHadithSource && !hasHadithSignal) return null

        val narrations = text.split(NARRATION_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(text) }

        val firstNarration = narrations.first()
        val isnadMatch = ISNAD_START_REGEX.find(firstNarration)
        val pivotMatch = PROPHETIC_PIVOT_REGEX.find(firstNarration)
        val isnadText = if (isnadMatch != null && pivotMatch != null && pivotMatch.range.first >= isnadMatch.range.first) {
            firstNarration.substring(isnadMatch.range.first, pivotMatch.range.last + 1).trim()
        } else if (isnadMatch != null && firstNarration.contains(":")) {
            val colonIdx = firstNarration.indexOf(':', startIndex = isnadMatch.range.first)
            if (colonIdx > isnadMatch.range.first) {
                firstNarration.substring(isnadMatch.range.first, colonIdx + 1).trim()
            } else {
                null
            }
        } else {
            null
        }

        val matnText = if (pivotMatch != null && pivotMatch.range.last + 1 < firstNarration.length) {
            firstNarration.substring(pivotMatch.range.last + 1).trim().ifEmpty { firstNarration }
        } else {
            firstNarration
        }

        val namedMatch = NAMED_MUHADDITH_GRADING_REGEX.find(text)
        val postMatch = POST_GRADING_NAMED_REGEX.find(text)
        val (muhaddith, grade) = when {
            namedMatch != null -> namedMatch.groupValues[1].trim() to namedMatch.groupValues[2].trim()
            postMatch != null -> postMatch.groupValues[2].trim() to postMatch.groupValues[1].trim()
            else -> null to null
        }

        val pageDisplay = if (heritageAssessment.requiresPageVerification) {
            null
        } else {
            "ص ${passage.pageNumber}"
        }

        return HadithExtract(
            isnadText = isnadText,
            matnText = matnText,
            narrations = narrations,
            grading = grade,
            gradedByMuhaddith = muhaddith,
            sourcePageDisplay = pageDisplay
        )
    }

    fun extractUsulQawaidDetails(
        passage: SourcePassage,
        source: SourceRecord
    ): UsulQawaidExtract? {
        val genre = source.workGenreEnum()
        val text = passage.text.trim()
        val isUsulOrQawaid = genre == IslamicWorkGenre.USUL || genre == IslamicWorkGenre.QAWAID ||
            USUL_PRINCIPLE_REGEX.containsMatchIn(text)
        if (!isUsulOrQawaid) return null

        val principle = USUL_PRINCIPLE_REGEX.find(text)?.value?.trim()
        val dalil = USUL_DALIL_REGEX.find(text)?.value?.trim()
        val exceptions = USUL_EXCEPTION_REGEX.findAll(text).map { it.value.trim() }.toList()
        if (principle == null && dalil == null && exceptions.isEmpty()) return null

        return UsulQawaidExtract(
            principleText = principle,
            citedDalil = dalil,
            exceptions = exceptions,
            scopeWarning = "يُقصر إعمال القاعدة الأصولية أو الفقهية على نطاقها واستثناءاتها المنصوصة في المصدر فقط."
        )
    }

    fun filterAndInspectIslamicHits(
        hits: List<PassageSearchHit>,
        sourcesById: Map<String, SourceRecord>,
        madhhabFilters: Set<IslamicMadhhab> = emptySet(),
        workGenreFilter: IslamicWorkGenre? = null,
        visibleLabels: Set<IslamicPassageLabel> = IslamicPassageLabel.entries.toSet()
    ): List<IslamicRetrievedHit> {
        return hits.mapNotNull { hit ->
            val src = sourcesById[hit.passage.sourceId] ?: return@mapNotNull null
            if (!isIslamicSource(src)) return@mapNotNull null

            val resolvedMadhhab = src.madhhabEnum() ?: IslamicMadhhab.UNSPECIFIED
            if (madhhabFilters.isNotEmpty() && resolvedMadhhab !in madhhabFilters) {
                return@mapNotNull null
            }

            val resolvedGenre = src.workGenreEnum() ?: IslamicWorkGenre.OTHER
            if (workGenreFilter != null && resolvedGenre != workGenreFilter) {
                return@mapNotNull null
            }

            val label = classifyPassageLabel(hit.passage, src)
            if (label !in visibleLabels) {
                return@mapNotNull null
            }

            val assessment = assessHeritageCitation(src)
            val displayPage = if (assessment.requiresPageVerification) null else hit.passage.pageNumber
            val pageLabel = if (assessment.requiresPageVerification) {
                PAGE_VERIFICATION_FLAG
            } else {
                "ص ${hit.passage.pageNumber}"
            }

            IslamicRetrievedHit(
                hit = hit,
                source = src,
                madhhab = resolvedMadhhab,
                authorSchool = src.authorSchoolEnum(),
                workGenre = resolvedGenre,
                passageLabel = label,
                heritageAssessment = assessment,
                displayPageNumber = displayPage,
                pageDisplayLabel = pageLabel,
                hadithExtract = extractHadithDetails(hit.passage, src, assessment),
                usulExtract = extractUsulQawaidDetails(hit.passage, src)
            )
        }.sortedByDescending { it.hit.score }
    }

    fun detectMadhhabDisagreements(hits: List<IslamicRetrievedHit>): List<IslamicDisagreement> {
        if (hits.size < 2) return emptyList()
        val result = mutableListOf<IslamicDisagreement>()

        val distinctMadhhabs = hits.map { it.madhhab }.filter { it != IslamicMadhhab.UNSPECIFIED }.distinct()
        val positiveHits = hits.filter { hit ->
            var cleaned = hit.hit.passage.text
            for (neg in NEGATIVE_RULING_MARKERS) {
                cleaned = cleaned.replace(neg, " ")
            }
            AFFIRMATIVE_RULING_MARKERS.any { cleaned.contains(it) }
        }
        val negativeHits = hits.filter { hit ->
            NEGATIVE_RULING_MARKERS.any { hit.hit.passage.text.contains(it) }
        }

        if (distinctMadhhabs.size >= 2) {
            val positions = distinctMadhhabs.map { madhhab ->
                val sample = hits.first { it.madhhab == madhhab }
                "${madhhab.labelAr} (${sample.source.title}): ${sample.hit.passage.text.take(160)}"
            }
            result.add(
                IslamicDisagreement(
                    issue = "تباين بين المذاهب الفقهية (${distinctMadhhabs.joinToString(" مقابل ") { it.labelAr }})",
                    scope = "CROSS_MADHHAB",
                    positions = positions,
                    passageIds = hits.filter { it.madhhab in distinctMadhhabs }
                        .map { it.hit.passage.resolvedPassageId() }
                        .distinct()
                )
            )
        } else if (positiveHits.isNotEmpty() && negativeHits.isNotEmpty()) {
            val madhhabLabel = distinctMadhhabs.firstOrNull()?.labelAr ?: "المذهب"
            val p1 = positiveHits.first()
            val p2 = negativeHits.first()
            if (p1.hit.passage.resolvedPassageId() != p2.hit.passage.resolvedPassageId()) {
                result.add(
                    IslamicDisagreement(
                        issue = "خلاف داخل $madhhabLabel",
                        scope = "SAME_MADHHAB",
                        positions = listOf(
                            "${p1.source.title}: ${p1.hit.passage.text.take(150)}",
                            "${p2.source.title}: ${p2.hit.passage.text.take(150)}"
                        ),
                        passageIds = listOf(
                            p1.hit.passage.resolvedPassageId(),
                            p2.hit.passage.resolvedPassageId()
                        ).distinct()
                    )
                )
            }
        }
        return result
    }

    fun detectConflictingPassagePairs(hits: List<IslamicRetrievedHit>): Map<String, Set<String>> {
        val positiveIds = hits.filter { lh ->
            var cleaned = lh.hit.passage.text
            for (neg in NEGATIVE_RULING_MARKERS) {
                cleaned = cleaned.replace(neg, " ")
            }
            AFFIRMATIVE_RULING_MARKERS.any { cleaned.contains(it) }
        }.map { it.hit.passage.resolvedPassageId() }.toSet()

        val negativeIds = hits.filter { lh ->
            NEGATIVE_RULING_MARKERS.any { lh.hit.passage.text.contains(it) }
        }.map { it.hit.passage.resolvedPassageId() }.toSet()

        if (positiveIds.isEmpty() || negativeIds.isEmpty()) return emptyMap()

        val conflicts = mutableMapOf<String, MutableSet<String>>()
        for (pId in positiveIds) {
            for (nId in negativeIds) {
                if (pId != nId) {
                    conflicts.getOrPut(pId) { mutableSetOf() }.add(nId)
                    conflicts.getOrPut(nId) { mutableSetOf() }.add(pId)
                }
            }
        }
        return conflicts
    }

    fun hasExplicitIjmaSource(hits: List<IslamicRetrievedHit>): Boolean =
        hits.any { EXPLICIT_IJMA_REGEX.containsMatchIn(it.hit.passage.text) }

    fun claimsUngroundedIjma(text: String, hits: List<IslamicRetrievedHit>): Boolean {
        if (!CLAIMED_IJMA_REGEX.containsMatchIn(text)) return false
        return !hasExplicitIjmaSource(hits)
    }

    fun claimsUngroundedHadithGrade(text: String, supportingHits: List<IslamicRetrievedHit>): Boolean {
        if (!GRADING_ASSERTION_REGEX.containsMatchIn(text)) return false
        val hasNamedGrading = supportingHits.any { it.hadithExtract?.grading != null }
        return !hasNamedGrading
    }

    fun enforceClaimType(
        requestedType: IslamicClaimType?,
        supportingHits: List<IslamicRetrievedHit>
    ): IslamicClaimType {
        if (supportingHits.isEmpty()) return IslamicClaimType.AI_SYNTHESIS
        val hasSharhOrHashiya = supportingHits.any {
            it.passageLabel in setOf(
                IslamicPassageLabel.SHARH,
                IslamicPassageLabel.HASHIYA,
                IslamicPassageLabel.TAHQIQ_NOTE,
                IslamicPassageLabel.TAKHRIJ
            )
        }
        return when (requestedType) {
            IslamicClaimType.QUOTE -> IslamicClaimType.QUOTE
            IslamicClaimType.POSITION -> IslamicClaimType.POSITION
            IslamicClaimType.MADHHAB -> {
                // If all hits are SHARH/HASHIYA/TAHQIQ_NOTE without explicit madhhab consensus, keep MADHHAB only if madhhab is specified
                if (supportingHits.all { it.madhhab == IslamicMadhhab.UNSPECIFIED }) {
                    IslamicClaimType.POSITION
                } else {
                    IslamicClaimType.MADHHAB
                }
            }
            IslamicClaimType.DISAGREEMENT -> IslamicClaimType.DISAGREEMENT
            IslamicClaimType.RESEARCHER_NOTE -> IslamicClaimType.AI_SYNTHESIS
            IslamicClaimType.AI_SYNTHESIS, null -> {
                if (hasSharhOrHashiya) IslamicClaimType.POSITION else IslamicClaimType.AI_SYNTHESIS
            }
        }
    }

    fun resolveMadhhabAttribution(supportingHits: List<IslamicRetrievedHit>): String {
        val madhhabs = supportingHits.map { it.madhhab }.filter { it != IslamicMadhhab.UNSPECIFIED }.distinct()
        return when (madhhabs.size) {
            0 -> IslamicMadhhab.UNSPECIFIED.name
            1 -> madhhabs.first().name
            else -> IslamicMadhhab.COMPARATIVE.name
        }
    }

    fun buildResearcherNoteClaims(
        sources: List<SourceRecord>,
        question: String
    ): List<IslamicClaim> {
        val tokens = ArabicTextNormalizer.tokenize(question, maxTokens = 20)
        return sources.asSequence()
            .filter { isIslamicSource(it) && !it.readingNotes.isNullOrBlank() }
            .filter { src ->
                val normNote = ArabicTextNormalizer.normalize(src.readingNotes.orEmpty())
                tokens.isEmpty() || tokens.any { tok -> normNote.contains(tok) }
            }
            .take(5)
            .map { src ->
                IslamicClaim(
                    claimText = "ملاحظة الباحث (${src.title}): ${src.readingNotes!!.trim().take(400)}",
                    claimType = IslamicClaimType.RESEARCHER_NOTE.name,
                    madhhabAttribution = (src.madhhabEnum() ?: IslamicMadhhab.UNSPECIFIED).name,
                    passageIds = emptyList(),
                    supportingPassageIds = emptyList(),
                    conflictingPassageIds = emptyList(),
                    confidence = RuleConfidence.LOW.name,
                    attributionNote = "ملاحظة وتفسير شخصي للباحث — مفصول عن أقوال العلماء والمذاهب."
                )
            }
            .toList()
    }
}
