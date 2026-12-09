package com.koni.core

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class AppLanguage(val code: String, val label: String) {
    KO("ko", "한국어"), EN("en", "English"), JA("ja", "日本語"),
    ZH_CN("zh-CN", "简体中文"), ZH_TW("zh-TW", "繁體中文"), VI("vi", "Tiếng Việt");

    companion object {
        fun normalize(tag: String): AppLanguage? {
            val lower = tag.trim().replace('_', '-').lowercase(java.util.Locale.ROOT)
            if (lower == "zh" || lower.startsWith("zh-")) {
                val parts = lower.split('-')
                return when {
                    "hant" in parts -> ZH_TW
                    "hans" in parts -> ZH_CN
                    parts.any { it in setOf("tw", "hk", "mo") } -> ZH_TW
                    else -> ZH_CN
                }
            }
            return entries.find { it.code == lower.substringBefore('-') }
        }
        fun initial(saved: String?, deviceLanguages: List<String>): AppLanguage =
            entries.find { it.code == saved } ?: deviceLanguages.firstNotNullOfOrNull(::normalize) ?: EN
    }
}

enum class SignScope(val category: String?, val labelKey: String) {
    ALL(null, "all_signs"), FOOD("food", "food"), SHOPS("shops", "shops"),
    TRANSPORT("transport", "transport"), PLACES("places", "places"), NOTICES("notices", "notices"), BRANDS(null, "brands");
    companion object { val categories = listOf(FOOD, SHOPS, TRANSPORT, PLACES, NOTICES) }
}

data class SignTranslation(val meaning: String, val context: String, val tip: String, val phrase: String = "")
data class SignRegion(val x: Double, val y: Double, val width: Double, val height: Double) {
    init {
        require(listOf(x, y, width, height).all { it.isFinite() })
        require(x >= 0 && y >= 0 && width > 0 && height > 0 && x + width <= 1.000001 && y + height <= 1.000001)
    }
}
data class SignComparison(val ids: List<String>, val type: String, val tip: String, val english: String)
data class RestaurantPhrase(val values: Map<String, String>, val staff: Boolean, val party: Boolean)
object RestaurantGuideRules {
    val situations = listOf("arrival", "order", "meal", "pay")
    fun isAvailable(sign: Sign): Boolean = sign.category == "food" && !sign.brand

    /** Maps phrase/response fields to the prototype's localized phrase index, independent of JSON object order. */
    fun translationIndexes(catalog: SignCatalog): Map<String, Int> {
        val result = linkedMapOf<String, Int>()
        var index = 0
        situations.forEach { situation ->
            catalog.restaurant[situation].orEmpty().forEachIndexed { phraseIndex, phrase ->
                val key = "$situation:$phraseIndex"
                if (phrase.values["ko"] == "포장해 주세요.") {
                    result[key] = 9 // The prototype uses the same localized reply for its standalone takeaway phrase.
                    return@forEachIndexed
                }
                result[key] = index++
                listOf("note", "reply", "other").forEach { field ->
                    if (phrase.values.containsKey(field)) result["$key:$field"] = index++
                }
            }
        }
        return result
    }
}
data class RegisteredSignText(val asset: String, val ko: String, val en: String, val region: SignRegion, val note: String, val signId: String? = null)
data class Sign(
    val id: String, val ko: String, val category: String, val brand: Boolean,
    val reading: String, val imagePath: String, val generated: Boolean,
    val translations: Map<AppLanguage, SignTranslation>,
    val photoCredit: String = "", val photoSource: String = "",
    val region: SignRegion = SignRegion(0.0, 0.0, 1.0, 1.0), val hint: String = "",
    val phrase: String = "", val quiz: String = "", val audioPath: String? = null,
    val photoLicenseUrl: String = "", val photoPrompt: String = "",
) {
    fun localized(language: AppLanguage): SignTranslation = translations[language] ?: translations.getValue(AppLanguage.EN)
}

data class SignCatalog(
    val signs: List<Sign>, val dailyIds: List<String>,
    val labels: Map<AppLanguage, Map<String, String>>,
    val comparisons: List<SignComparison> = emptyList(),
    val restaurant: Map<String, List<RestaurantPhrase>> = emptyMap(),
    val registeredText: List<RegisteredSignText> = emptyList(),
    val dailyEpoch: LocalDate = LocalDate.of(2026, 10, 14),
) {
    init {
        require(signs.isNotEmpty() && signs.map { it.id }.toSet().size == signs.size)
        require(dailyIds.size == 7 && dailyIds.toSet().size == 7 && dailyIds.all { id -> signs.any { it.id == id } })
    }
    fun select(scope: SignScope): List<Sign> = signs.filter {
        when (scope) { SignScope.ALL -> true; SignScope.BRANDS -> it.brand; else -> it.category == scope.category }
    }
    fun today(clock: Clock): Sign {
        val date = LocalDate.now(clock.withZone(ZoneId.of("Asia/Seoul")))
        // One-day presentation selection; normal rotation resumes at Korean midnight.
        if (date == LocalDate.of(2026, 10, 27)) {
            signs.firstOrNull { it.id == "pharmacy-word" }?.let { return it }
        }
        val days = ChronoUnit.DAYS.between(dailyEpoch, date)
        return signs.first { it.id == dailyIds[Math.floorMod(days, dailyIds.size.toLong()).toInt()] }
    }
    fun label(language: AppLanguage, key: String): String = labels[language]?.get(key) ?: labels[AppLanguage.EN]?.get(key) ?: key
}

fun interface CatalogPort { suspend fun load(): SignCatalog }
fun interface BundledImagePort { suspend fun read(path: String): ByteArray }
interface OnboardingPort {
    suspend fun completed(): Boolean
    suspend fun complete()
}
interface LanguagePreferencePort {
    suspend fun saved(): String?
    suspend fun save(language: AppLanguage)
}

data class HomeSnapshot(val catalog: SignCatalog, val language: AppLanguage, val onboarded: Boolean)

class LoadHome(
    private val catalog: CatalogPort, private val onboarding: OnboardingPort,
    private val language: LanguagePreferencePort, private val deviceLanguages: List<String>,
) {
    suspend operator fun invoke(): HomeSnapshot = HomeSnapshot(
        catalog.load(), AppLanguage.initial(language.saved(), deviceLanguages), onboarding.completed(),
    )
}
