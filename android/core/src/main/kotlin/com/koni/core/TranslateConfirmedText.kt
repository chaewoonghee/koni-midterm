package com.koni.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout

data class TranslationRequest(val confirmedText: String, val target: AppLanguage) {
    init { require(confirmedText.isNotBlank()) }
}

sealed interface TranslationResult {
    data class Success(val text: String, val cached: Boolean = false) : TranslationResult
    data object Empty : TranslationResult
    data object TooLong : TranslationResult
    data object TimedOut : TranslationResult
    data object Failed : TranslationResult
}

fun interface TranslationPort { suspend fun translate(request: TranslationRequest): String? }

/** Translates only user-confirmed text. It never accepts or exposes an image argument. */
class TranslateConfirmedText(
    private val translator: TranslationPort,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
    private val maxBytes: Int = MAX_UTF8_BYTES,
) {
    private val cache = object : LinkedHashMap<Pair<String, AppLanguage>, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, AppLanguage>, String>?): Boolean = size > MAX_CACHE_ENTRIES
    }
    init { require(timeoutMillis > 0 && maxBytes > 0) }

    suspend operator fun invoke(text: String, target: AppLanguage): TranslationResult {
        val confirmed = text.trim()
        if (confirmed.isEmpty()) return TranslationResult.Empty
        if (confirmed.toByteArray(Charsets.UTF_8).size > maxBytes) return TranslationResult.TooLong
        // This verified proper name must not be translated as the common words 인정 / 국수.
        if (confirmed.filterNot(Char::isWhitespace) == "인정국수") return TranslationResult.Success(
            listOf("Injeong Guksu (Korean noodle shop)", "Injeong Guksu (Korean noodle shop)",
                "インジョングクス（韓国の麺料理店）", "Injeong Guksu（韩国面馆）",
                "Injeong Guksu（韓國麵店）", "Quán mì Hàn Quốc Injeong Guksu")[target.ordinal]
        )
        val key = confirmed to target
        synchronized(cache) { cache[key] }?.let { return TranslationResult.Success(it, cached = true) }
        return try {
            val translated = withTimeout(timeoutMillis) { translator.translate(TranslationRequest(confirmed, target)) }
                ?.trim()?.takeIf { it.isNotEmpty() } ?: return TranslationResult.Failed
            synchronized(cache) { cache[key] = translated }
            TranslationResult.Success(translated)
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            TranslationResult.TimedOut
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            TranslationResult.Failed
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 20_000L
        const val MAX_UTF8_BYTES = 500
        const val MAX_CACHE_ENTRIES = 100
    }
}

sealed interface RegisteredTextLookupResult {
    data class Match(val text: RegisteredSignText, val displayText: String) : RegisteredTextLookupResult
    data object NoMatch : RegisteredTextLookupResult
}

/** Compares normalized recognized text to the bundled, manually verified photo index. */
class LookupRegisteredSignText {
    operator fun invoke(text: String, catalog: SignCatalog, language: AppLanguage): RegisteredTextLookupResult {
        val normalized = normalize(text)
        if (normalized.isEmpty()) return RegisteredTextLookupResult.NoMatch
        val sign = catalog.signs.firstOrNull { normalize(it.ko) == normalized }
        val match = catalog.registeredText.firstOrNull { normalize(it.ko) == normalized }
            ?: sign?.let { sign ->
                RegisteredSignText(sign.imagePath, sign.ko, sign.localized(AppLanguage.EN).meaning, sign.region, sign.hint, sign.id)
            }
            ?: return RegisteredTextLookupResult.NoMatch
        val display = sign?.localized(language)?.meaning ?: when (language) {
            AppLanguage.KO -> match.ko
            else -> match.en.ifBlank { match.ko }
        }
        return RegisteredTextLookupResult.Match(match, display)
    }

    private fun normalize(value: String) = value.lowercase().filterNot(Char::isWhitespace).filterNot { it in "·ㆍ・,，.。!?！？-—_()（）[]【】" }
}
