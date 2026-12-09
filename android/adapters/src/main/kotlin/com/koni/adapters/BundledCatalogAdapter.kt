package com.koni.adapters

import android.content.res.AssetManager
import com.koni.core.AppLanguage
import com.koni.core.BundledImagePort
import com.koni.core.CatalogPort
import com.koni.core.Sign
import com.koni.core.SignCatalog
import com.koni.core.SignTranslation
import com.koni.core.SignRegion
import com.koni.core.SignComparison
import com.koni.core.RestaurantPhrase
import com.koni.core.RegisteredSignText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray

private fun JSONArray.region() = SignRegion(getDouble(0), getDouble(1), getDouble(2), getDouble(3))

class BundledCatalogAdapter(private val assets: AssetManager, private val io: CoroutineDispatcher) : CatalogPort {
    override suspend fun load(): SignCatalog = withContext(io) {
        val data = JSONObject(assets.open("koni/catalog.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val cards = data.getJSONArray("signs")
        val signs = List(cards.length()) { index ->
            val card = cards.getJSONObject(index)
            val photo = card.getJSONObject("photo")
            val translations = card.getJSONObject("translations")
            Sign(card.getString("id"), card.getString("ko"), card.getString("category"), card.getBoolean("brand"),
                card.getString("reading"), photo.getString("file"), photo.getString("kind") == "generated",
                AppLanguage.entries.associateWith { lang ->
                    val localized = translations.getJSONObject(lang.code)
                    SignTranslation(localized.getString("meaning"), localized.getString("context"), localized.getString("tip"), localized.optString("phrase"))
                },
                photo.optString("author").let { author ->
                    if (photo.getString("kind") == "generated") photo.optString("generator")
                    else "$author · ${photo.optString("license")}"
                }, photo.optString("source"),
                card.getJSONArray("region").region(), card.getString("hint"), card.optString("phrase"),
                card.getString("quiz"), if (card.isNull("audio")) null else card.getString("audio"),
                photo.optString("licenseUrl"), photo.optString("prompt"),
            )
        }
        val daily = data.getJSONArray("dailyIds")
        val labels = AppLanguage.entries.associateWith { language ->
            val ui = data.getJSONObject("locales").getJSONObject(language.code).getJSONObject("ui")
            ui.keys().asSequence().associateWith { ui.getString(it) }
        }
        val comparisons = data.getJSONArray("comparisons").let { groups ->
            List(groups.length()) { i -> groups.getJSONObject(i).let { group ->
                val ids = group.getJSONArray("ids")
                SignComparison(List(ids.length()) { ids.getString(it) }, group.getString("type"), group.getString("tip"), group.getString("en"))
            } }
        }
        val restaurant = data.getJSONObject("restaurant").getJSONObject("phrases").let { groups ->
            groups.keys().asSequence().associateWith { key -> groups.getJSONArray(key).let { phrases ->
                List(phrases.length()) { i -> phrases.getJSONObject(i).let { phrase ->
                    RestaurantPhrase(phrase.keys().asSequence().filter { phrase.get(it) is String }.associateWith { phrase.getString(it) },
                        phrase.optBoolean("staff"), phrase.optBoolean("party"))
                } }
            } }
        }
        val registered = data.getJSONArray("registeredText").let { records ->
            List(records.length()) { i -> records.getJSONObject(i).let {
                RegisteredSignText(it.getString("asset"), it.getString("ko"), it.getString("en"), it.getJSONArray("region").region(), it.optString("note"))
            } }
        }
        SignCatalog(signs, List(daily.length()) { daily.getString(it) }, labels, comparisons, restaurant, registered,
            java.time.LocalDate.parse(data.getString("dailyEpoch")))
    }
}

class BundledImageAdapter(private val assets: AssetManager, private val io: CoroutineDispatcher) : BundledImagePort {
    override suspend fun read(path: String): ByteArray = withContext(io) {
        require(!path.contains("..") && !path.startsWith('/'))
        assets.open("koni/files/$path").use { it.readBytes() }
    }
}
