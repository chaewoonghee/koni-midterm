package com.koni.core

import org.junit.Assert.*
import org.junit.Test

class RestaurantGuideRulesTest {
    @Test fun restaurantPhrasesMapInPrototypeOrderAndCannotLeakOutsideFood() {
        val catalog = catalog()
        val indexes = RestaurantGuideRules.translationIndexes(catalog)
        assertEquals(28, indexes.values.toSet().size)
        assertEquals(0, indexes["arrival:0"])
        assertEquals(1, indexes["arrival:1"])
        assertEquals(2, indexes["arrival:1:note"])
        assertEquals(9, indexes["arrival:3:other"])
        assertEquals(10, indexes["order:0"])
        assertEquals(9, indexes["order:6"])
        assertEquals(19, indexes["meal:0"])
        assertEquals(23, indexes["pay:0"])

        assertTrue(RestaurantGuideRules.isAvailable(sign("food", false)))
        assertFalse(RestaurantGuideRules.isAvailable(sign("shops", false)))
        assertFalse(RestaurantGuideRules.isAvailable(sign("food", true)))
        assertEquals(listOf("arrival", "order", "meal", "pay"), RestaurantGuideRules.situations)
    }

    private fun catalog(): SignCatalog {
        val phrase = RestaurantPhrase(mapOf("ko" to "일반 표현"), false, false)
        val groups = linkedMapOf(
            "arrival" to listOf(phrase,
                RestaurantPhrase(mapOf("ko" to "인원", "note" to "설명"), true, true),
                RestaurantPhrase(mapOf("ko" to "예약", "note" to "설명", "reply" to "답"), true, false),
                RestaurantPhrase(mapOf("ko" to "매장", "note" to "설명", "reply" to "답", "other" to "포장"), true, false)),
            "order" to listOf(
                RestaurantPhrase(mapOf("ko" to "주문", "note" to "설명", "reply" to "답"), true, false),
                phrase,
                RestaurantPhrase(mapOf("ko" to "이거", "note" to "메뉴를 가리키세요"), false, false),
                phrase, phrase, phrase,
                RestaurantPhrase(mapOf("ko" to "포장해 주세요."), false, false)),
            "meal" to List(4) { phrase }, "pay" to List(5) { phrase },
        )
        val signs = List(7) { sign("food", false).copy(id = "s$it") }
        return SignCatalog(signs, signs.take(7).map { it.id }, emptyMap(), restaurant = groups)
    }

    private fun sign(category: String, brand: Boolean) = Sign("id", "표현", category, brand, "", "image.jpg", false,
        AppLanguage.entries.associateWith { SignTranslation("", "", "") })
}
