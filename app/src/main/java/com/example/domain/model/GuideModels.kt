package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class GuideScope(val labelAr: String) {
    UNIVERSITY("دليل الجامعة"),
    FACULTY("دليل الكلية / المعهد"),
    DEPARTMENT("دليل القسم / التخصص"),
    PROGRAM("دليل البرنامج العلمي")
}

enum class GuideExtractionStatus(val wireValue: String, val labelAr: String) {
    QUEUED("queued", "في قائمة الانتظار"),
    EXTRACTING("extracting", "جارٍ استخراج النص"),
    EXTRACTED("extracted", "تم استخراج النص"),
    REVIEWING("reviewing", "قيد المراجعة"),
    COMPLETED("completed", "مكتمل"),
    FAILED("failed", "تعذّر الاستخراج"),
    PARTIAL("partial", "مكتمل جزئياً");

    companion object {
        fun fromRaw(raw: String?): GuideExtractionStatus =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) ||
                    it.wireValue.equals(raw, ignoreCase = true)
            } ?: QUEUED
    }
}

enum class ExtractedRuleCategory(val wireValue: String, val labelAr: String) {
    STRUCTURE("structure", "البنية العامة للرسالة"),
    PAGE_LIMIT("page-limit", "عدد الصفحات والحجم"),
    FONTS("fonts", "الخطوط وأحجامها"),
    MARGINS("margins", "الهوامش والمسافات"),
    HEADINGS("headings", "قواعد كتابة العناوين"),
    FOOTNOTES("footnotes", "نظام الحواشي"),
    CITATIONS("citations", "نظام الإحالات والاقتباس"),
    BIBLIOGRAPHY("bibliography", "قائمة المراجع"),
    TABLES("tables", "الجداول والأشكال"),
    APPENDICES("appendices", "الملاحق"),
    INDEXES("indexes", "الفهارس وترتيبها"),
    SUBMISSION("submission", "شروط الإيداع"),
    DEFENSE("defense", "شروط المناقشة"),
    OTHER("other", "ضوابط أخرى");

    fun toLegacyCategory(): GuideRuleCategory = when (this) {
        STRUCTURE, HEADINGS, APPENDICES, INDEXES -> GuideRuleCategory.STRUCTURE
        PAGE_LIMIT -> GuideRuleCategory.PAGES
        FONTS, MARGINS, TABLES -> GuideRuleCategory.FORMATTING
        FOOTNOTES, CITATIONS -> GuideRuleCategory.CITATIONS
        BIBLIOGRAPHY -> GuideRuleCategory.BIBLIOGRAPHY
        SUBMISSION, DEFENSE, OTHER -> GuideRuleCategory.OTHER
    }

    companion object {
        fun fromWireValue(raw: String?): ExtractedRuleCategory {
            val normalized = raw?.trim()?.lowercase()?.replace('_', '-')
            return entries.firstOrNull {
                it.wireValue == normalized || it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: OTHER
        }
    }
}

enum class RuleConfidence(val wireValue: String, val labelAr: String) {
    LOW("low", "منخفضة"),
    MEDIUM("medium", "متوسطة"),
    HIGH("high", "عالية");

    companion object {
        fun fromWireValue(raw: String?): RuleConfidence =
            entries.firstOrNull {
                it.wireValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: MEDIUM
    }
}

enum class RuleApprovalStatus(val wireValue: String, val labelAr: String) {
    PENDING("pending", "بانتظار المراجعة"),
    APPROVED("approved", "معتمدة (ملزمة)"),
    REJECTED("rejected", "مرفوضة");

    companion object {
        fun fromWireValue(raw: String?): RuleApprovalStatus =
            entries.firstOrNull {
                it.wireValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: PENDING
    }
}

data class ExtractedGuidePage(
    val pageNumber: Int,
    val text: String
)

@Keep
@IgnoreExtraProperties
data class UniversityGuideDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val guideId: String = "",
    val title: String = "",
    val issuingInstitution: String = "",
    val guideScope: String = GuideScope.UNIVERSITY.name,
    val versionOrDate: String? = null,
    val mimeType: String = "",
    val originalFileName: String = "",
    val pageCount: Long = 0L,
    val localFilePath: String = "",
    val extractionStatus: String = GuideExtractionStatus.QUEUED.name,
    val statusMessage: String? = null,
    val extractedText: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun scopeEnum(): GuideScope = safeEnumValueOf(guideScope, GuideScope.UNIVERSITY)
    fun statusEnum(): GuideExtractionStatus = GuideExtractionStatus.fromRaw(extractionStatus)
    fun resolvedGuideId(): String = guideId.ifBlank { id }
}

@Keep
@IgnoreExtraProperties
data class ExtractedGuideRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val guideId: String = "",
    val guideTitle: String = "",
    val issuingInstitution: String = "",
    val versionOrDate: String? = null,
    val ruleText: String = "",
    val category: String = ExtractedRuleCategory.OTHER.name,
    val sourcePage: Long = 1L,
    val sourceExcerpt: String = "",
    val confidence: String = RuleConfidence.MEDIUM.name,
    val researcherApproval: String = RuleApprovalStatus.PENDING.name,
    val manualEntry: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ExtractedRuleCategory = ExtractedRuleCategory.fromWireValue(category)
    fun confidenceEnum(): RuleConfidence = RuleConfidence.fromWireValue(confidence)
    fun approvalEnum(): RuleApprovalStatus = RuleApprovalStatus.fromWireValue(researcherApproval)

    fun toLegacyUniversityGuideRule(inConflict: Boolean = false): UniversityGuideRule = UniversityGuideRule(
        id = id,
        userId = userId,
        projectId = projectId,
        guideName = guideTitle.ifBlank { "دليل الجامعة" },
        issuingBody = issuingInstitution,
        pageNumber = if (sourcePage > 0L) sourcePage.toString() else "",
        ruleCategory = categoryEnum().toLegacyCategory().name,
        ruleText = ruleText,
        sourceExcerpt = sourceExcerpt.takeIf { it.isNotBlank() },
        clarityLevel = when {
            inConflict -> ClarityLevel.CONFLICTING.name
            confidenceEnum() == RuleConfidence.LOW -> ClarityLevel.AMBIGUOUS.name
            else -> ClarityLevel.CLEAR.name
        },
        confirmedByResearcher = approvalEnum() == RuleApprovalStatus.APPROVED,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

data class RuleConflict(
    val id: String,
    val category: ExtractedRuleCategory,
    val reasonAr: String,
    val firstRule: ExtractedGuideRule,
    val secondRule: ExtractedGuideRule
)

object GuideConflictDetector {

    private val numberRegex = Regex("""\d+(?:[.,]\d+)?""")

    private val knownFonts = listOf(
        "traditional arabic",
        "simplified arabic",
        "sakkal majalla",
        "times new roman",
        "andalus",
        "arial",
        "amiri",
        "cairo",
        "tahoma",
        "calibri",
        "lotus"
    )

    fun detectConflicts(rules: List<ExtractedGuideRule>): List<RuleConflict> {
        val approved = rules.filter { it.approvalEnum() == RuleApprovalStatus.APPROVED }
        if (approved.size < 2) return emptyList()

        val conflicts = mutableListOf<RuleConflict>()
        val byCategory = approved.groupBy { it.categoryEnum() }

        for ((category, group) in byCategory) {
            if (group.size < 2) continue
            for (i in 0 until group.size) {
                for (j in i + 1 until group.size) {
                    val a = group[i]
                    val b = group[j]
                    val reason = detectPairConflictReason(category, a.ruleText, b.ruleText)
                    if (reason != null) {
                        val key = listOf(a.id.ifBlank { "${a.guideId}_$i" }, b.id.ifBlank { "${b.guideId}_$j" }).sorted()
                        conflicts.add(
                            RuleConflict(
                                id = "${category.name}_${key[0]}_${key[1]}",
                                category = category,
                                reasonAr = reason,
                                firstRule = a,
                                secondRule = b
                            )
                        )
                    }
                }
            }
        }
        return conflicts
    }

    internal fun detectPairConflictReason(
        category: ExtractedRuleCategory,
        rawA: String,
        rawB: String
    ): String? {
        val a = normalizeText(rawA)
        val b = normalizeText(rawB)
        if (a == b) return null

        return when (category) {
            ExtractedRuleCategory.FONTS -> detectFontConflict(a, b)
            ExtractedRuleCategory.MARGINS -> detectMarginOrSpacingConflict(a, b)
            ExtractedRuleCategory.PAGE_LIMIT -> detectNumericLimitConflict(
                a,
                b,
                "اختلاف في الحد العددي للصفحات أو حجم الرسالة المحدد في القاعدتين."
            )
            ExtractedRuleCategory.FOOTNOTES,
            ExtractedRuleCategory.CITATIONS -> detectCitationOrFootnoteConflict(a, b)
            ExtractedRuleCategory.BIBLIOGRAPHY -> detectBibliographyConflict(a, b)
            ExtractedRuleCategory.SUBMISSION -> detectNumericOrPolarityConflict(
                a,
                b,
                "تعارض في شروط أو عدد نسخ الإيداع المطلوبة."
            )
            else -> detectNumericOrPolarityConflict(
                a,
                b,
                "تعارض محتمل في الضوابط المعتمدة ضمن فئة (${category.labelAr})."
            )
        }
    }

    private fun detectFontConflict(a: String, b: String): String? {
        val scopeA = fontTargetScope(a)
        val scopeB = fontTargetScope(b)
        val compatibleScope = scopeA == scopeB || scopeA == "general" || scopeB == "general"
        if (!compatibleScope) return null

        val sizesA = extractNumbers(a)
        val sizesB = extractNumbers(b)
        if (sizesA.isNotEmpty() && sizesB.isNotEmpty() && sizesA != sizesB) {
            return "تعارض في حجم الخط المعتمد لنفس العنصر (${sizesA.joinToString("/")} مقابل ${sizesB.joinToString("/")})."
        }

        val fontsA = knownFonts.filter { a.contains(it) }.toSet()
        val fontsB = knownFonts.filter { b.contains(it) }.toSet()
        if (fontsA.isNotEmpty() && fontsB.isNotEmpty() && fontsA != fontsB) {
            return "تعارض في نوع الخط المعتمد (${fontsA.joinToString("، ")} مقابل ${fontsB.joinToString("، ")})."
        }

        return null
    }

    private fun containsNormalizedAny(normalizedText: String, rawCues: List<String>): Boolean =
        rawCues.any { cue -> normalizedText.contains(normalizeText(cue)) }

    private fun fontTargetScope(text: String): String = when {
        containsNormalizedAny(text, listOf("حاشي", "هامش", "إحال", "تذييل")) -> "footnote"
        containsNormalizedAny(text, listOf("عنوان", "عناوين")) -> "heading"
        containsNormalizedAny(text, listOf("متن", "نص", "فقر")) -> "body"
        containsNormalizedAny(text, listOf("لاتين", "أجنب", "فرنس", "إنجليز")) -> "latin"
        else -> "general"
    }

    private fun detectMarginOrSpacingConflict(a: String, b: String): String? {
        val sideA = marginScope(a)
        val sideB = marginScope(b)
        if (sideA != sideB && sideA != "general" && sideB != "general") return null

        val numsA = extractNumbers(a)
        val numsB = extractNumbers(b)
        if (numsA.isNotEmpty() && numsB.isNotEmpty() && numsA != numsB) {
            return "تعارض في قياسات الهوامش أو تباعد الأسطر (${numsA.joinToString("/")} مقابل ${numsB.joinToString("/")})."
        }
        val spacingKeywords = listOf(
            listOf("مفرد", "بسيط", "واحد"),
            listOf("مزدوج", "مضاعف"),
            listOf("1.5", "ونصف")
        )
        val idxA = spacingKeywords.indexOfFirst { group -> containsNormalizedAny(a, group) }
        val idxB = spacingKeywords.indexOfFirst { group -> containsNormalizedAny(b, group) }
        if (idxA >= 0 && idxB >= 0 && idxA != idxB) {
            return "تعارض في نمط تباعد الأسطر المعتمد."
        }
        return null
    }

    private fun marginScope(text: String): String = when {
        containsNormalizedAny(text, listOf("تباعد", "أسطر", "سطر")) -> "spacing"
        containsNormalizedAny(text, listOf("أعلى", "علوي")) -> "top"
        containsNormalizedAny(text, listOf("أسفل", "سفلي")) -> "bottom"
        containsNormalizedAny(text, listOf("يمين", "أيمن")) -> "right"
        containsNormalizedAny(text, listOf("يسار", "أيسر")) -> "left"
        else -> "general"
    }

    private fun detectNumericLimitConflict(a: String, b: String, message: String): String? {
        val scopeA = limitScope(a)
        val scopeB = limitScope(b)
        if (scopeA != scopeB && scopeA != "general" && scopeB != "general") return null
        val numsA = extractNumbers(a)
        val numsB = extractNumbers(b)
        return if (numsA.isNotEmpty() && numsB.isNotEmpty() && numsA != numsB) message else null
    }

    private fun limitScope(text: String): String = when {
        containsNormalizedAny(text, listOf("ملخص", "مستخلص")) -> "abstract"
        containsNormalizedAny(text, listOf("مقدم")) -> "intro"
        containsNormalizedAny(text, listOf("أدنى", "لا يقل")) -> "min"
        containsNormalizedAny(text, listOf("أقصى", "لا يتجاوز", "لا يزيد")) -> "max"
        else -> "general"
    }

    private fun detectCitationOrFootnoteConflict(a: String, b: String): String? {
        val numberingGroups = listOf(
            listOf("لكل صفحة", "بكل صفحة", "تجدد في كل صفحة", "مستقل لكل صفحة"),
            listOf("متسلسل", "على مستوى الرسالة", "مستمر على كامل"),
            listOf("لكل فصل", "بداية كل فصل", "على مستوى الفصل")
        )
        val numGroupA = numberingGroups.indexOfFirst { keys -> containsNormalizedAny(a, keys) }
        val numGroupB = numberingGroups.indexOfFirst { keys -> containsNormalizedAny(b, keys) }
        if (numGroupA >= 0 && numGroupB >= 0 && numGroupA != numGroupB) {
            return "تعارض في نظام ترقيم الحواشي (مستقل لكل صفحة مقابل متسلسل أو لكل فصل)."
        }

        val placementGroups = listOf(
            listOf("أسفل الصفحة", "حاشية سفلية", "تذييل الصفحة"),
            listOf("داخل المتن", "بين قوسين في المتن", "apa", "هارفارد", "harvard"),
            listOf("نهاية الفصل", "نهاية الرسالة", "حواشي ختامية")
        )
        val placeA = placementGroups.indexOfFirst { keys -> containsNormalizedAny(a, keys) }
        val placeB = placementGroups.indexOfFirst { keys -> containsNormalizedAny(b, keys) }
        if (placeA >= 0 && placeB >= 0 && placeA != placeB) {
            return "تعارض في موضع وطريقة الإحالة والتوثيق المعتمدين."
        }
        return detectNumericOrPolarityConflict(a, b, "تعارض بين قاعدتي الحواشي والإحالات المعتمدتين.")
    }

    private fun detectBibliographyConflict(a: String, b: String): String? {
        val orderGroups = listOf(
            listOf("ألفبائي", "هجائي", "الاسم الأول", "اللقب"),
            listOf("زمني", "تاريخ النشر", "الأقدم"),
            listOf("ترتيب الظهور", "حسب ورودها")
        )
        val orderA = orderGroups.indexOfFirst { keys -> containsNormalizedAny(a, keys) }
        val orderB = orderGroups.indexOfFirst { keys -> containsNormalizedAny(b, keys) }
        if (orderA >= 0 && orderB >= 0 && orderA != orderB) {
            return "تعارض في معيار ترتيب قائمة المراجع."
        }
        return detectNumericOrPolarityConflict(a, b, "تعارض في ضوابط إعداد قائمة المراجع.")
    }

    private fun detectNumericOrPolarityConflict(a: String, b: String, message: String): String? {
        val numsA = extractNumbers(a)
        val numsB = extractNumbers(b)
        if (numsA.isNotEmpty() && numsB.isNotEmpty() && numsA != numsB && sharesKeyTopic(a, b)) {
            return message
        }
        val forbidA = hasForbidCue(a)
        val forbidB = hasForbidCue(b)
        val requireA = hasRequireCue(a)
        val requireB = hasRequireCue(b)
        if (((forbidA && requireB) || (requireA && forbidB)) && sharesKeyTopic(a, b)) {
            return message
        }
        return null
    }

    private fun hasForbidCue(text: String): Boolean =
        containsNormalizedAny(text, listOf("يمنع", "ممنوع", "لا يجوز", "يحظر", "عدم ", "بدون "))

    private fun hasRequireCue(text: String): Boolean =
        containsNormalizedAny(text, listOf("يجب", "يلزم", "يشترط", "إلزامي", "لا بد"))

    private fun sharesKeyTopic(a: String, b: String): Boolean {
        val stopWords = listOf(
            "يجب", "يلزم", "يمنع", "ممنوع", "يجوز", "عدم", "على", "في", "من", "إلى", "أن", "أو",
            "الرسالة", "البحث", "الطالب", "الباحث", "القاعدة", "يكون", "تكون", "مع", "عن", "كل"
        ).map { normalizeText(it) }.toSet()
        val tokensA = a.split(Regex("[\\s،.:;()\\[\\]]+"))
            .filter { it.length >= 3 && it !in stopWords && !it.all { ch -> ch.isDigit() || ch == '.' } }
            .toSet()
        val tokensB = b.split(Regex("[\\s،.:;()\\[\\]]+"))
            .filter { it.length >= 3 && it !in stopWords && !it.all { ch -> ch.isDigit() || ch == '.' } }
            .toSet()
        return tokensA.intersect(tokensB).isNotEmpty()
    }

    private fun extractNumbers(text: String): List<String> =
        numberRegex.findAll(text).map { it.value.replace(',', '.') }.toList()

    internal fun normalizeText(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.lowercase()) {
            val mapped = when (ch) {
                in '٠'..'٩' -> ('0' + (ch - '٠'))
                in '۰'..'۹' -> ('0' + (ch - '۰'))
                'أ', 'إ', 'آ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }
}
