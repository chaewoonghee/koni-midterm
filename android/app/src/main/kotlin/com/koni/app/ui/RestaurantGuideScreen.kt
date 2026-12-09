package com.koni.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koni.core.*

private val restaurantTabs = listOf(
    listOf("입장·인사", "Arrival · greeting", "入店・あいさつ", "进店·问候", "入店·問候", "Đến quán · chào hỏi"),
    listOf("주문", "Ordering", "注文", "点餐", "點餐", "Gọi món"),
    listOf("식사 중", "During the meal", "食事中", "用餐中", "用餐中", "Trong bữa ăn"),
    listOf("계산·마무리", "Paying · leaving", "会計・退店", "结账·离店", "結帳·離店", "Thanh toán · ra về"),
)
private val restaurantTabIds = RestaurantGuideRules.situations

@Composable
fun RestaurantGuideScreen(
    sign: Sign?, catalog: SignCatalog?, language: AppLanguage, audio: PronunciationViewModel?, onBack: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf("arrival") }
    var partySize by rememberSaveable { mutableIntStateOf(2) }
    val speech by (audio?.state ?: remember { kotlinx.coroutines.flow.MutableStateFlow(PronunciationUiState()) }).collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    DisposableEffect(Unit) { onDispose { audio?.stop() } }
    val strings = catalog?.labels?.get(language).orEmpty()
    val label: (String) -> String = { strings[it] ?: it }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("restaurant_guide_back")) { Text("‹  ${label("back")}") }
            if (speech.playing) TextButton(onClick = { audio?.stop() }) { Text(label("pronounce_stop")) }
        }
        Text(label("restaurant_title"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("restaurant_guide_title"))
        sign?.let { Text(it.ko, style = MaterialTheme.typography.titleLarge) }
        Text(label("restaurant_intro"), style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            restaurantTabIds.forEachIndexed { index, tab ->
                FilterChip(selected = selectedTab == tab, onClick = { audio?.stop(); selectedTab = tab },
                    label = { Text(restaurantTabs[index][language.ordinal]) }, modifier = Modifier.testTag("restaurant_tab_$tab"))
            }
        }
        val phrases = catalog?.restaurant?.get(selectedTab).orEmpty()
        val indexes = catalog?.let(RestaurantGuideRules::translationIndexes).orEmpty()
        val phraseBase = when (selectedTab) { "arrival" -> 0; "order" -> 4; "meal" -> 11; else -> 15 }
        phrases.forEachIndexed { phraseIndex, phrase ->
            val phraseKey = "$selectedTab:$phraseIndex"
            val korean = phrase.values["ko"].orEmpty()
            ElevatedCard(Modifier.fillMaxWidth().testTag("restaurant_phrase_${selectedTab}_$phraseIndex")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label(if (phrase.staff) "guide_staff" else "guide_you"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(korean, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = { audio?.playText(korean) }, enabled = audio != null,
                            modifier = Modifier.testTag("restaurant_speak_${selectedTab}_$phraseIndex")) { Text("🔊") }
                    }
                    if (language != AppLanguage.KO) Text(localized(indexes[phraseKey] ?: phraseBase, label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    phrase.values["alt"]?.let { alternative ->
                        Text(label("guide_alternative"), style = MaterialTheme.typography.labelSmall)
                        Text(alternative, style = MaterialTheme.typography.bodyMedium)
                    }
                    phrase.values["note"]?.let {
                        if (language != AppLanguage.KO)
                        Text(localized(indexes["$phraseKey:note"] ?: (phraseBase + 1), label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (phrase.party) {
                        Text(label("party_size"), style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { partySize = (partySize - 1).coerceAtLeast(1) }, modifier = Modifier.testTag("party_decrease")) { Text("−") }
                            Text(label("party_count").replace("{count}", partySize.toString()), Modifier.testTag("party_size_value"))
                            OutlinedButton(onClick = { partySize = (partySize + 1).coerceAtMost(10) }, modifier = Modifier.testTag("party_increase")) { Text("+") }
                        }
                        Text(listOf("한", "두", "세", "네", "다섯", "여섯", "일곱", "여덟", "아홉", "열")[partySize - 1] + " 명이에요.", style = MaterialTheme.typography.titleMedium)
                    }
                    listOf("reply", "other").forEach { responseKey ->
                        phrase.values[responseKey]?.let { response ->
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(label("guide_reply"), style = MaterialTheme.typography.labelSmall)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(response, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                        IconButton(onClick = { audio?.playText(response) }, enabled = audio != null) { Text("🔊") }
                                    }
                                    if (language != AppLanguage.KO) Text(localized(indexes["$phraseKey:$responseKey"] ?: (phraseBase + 2), label))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (speech.error != null) Text(audioText(language, if (speech.error == SpeechResult.UNAVAILABLE) "unavailable" else "failed"), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("restaurant_audio_error"))
        Text(label("guide_offline_note"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun localized(index: Int, label: (String) -> String): String = label("restaurant_phrase_$index")
