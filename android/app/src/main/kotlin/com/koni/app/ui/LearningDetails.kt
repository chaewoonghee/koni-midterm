package com.koni.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koni.core.*

@Composable
internal fun LearningDetails(sign: Sign, catalog: SignCatalog, language: AppLanguage) {
    var section by remember(sign.id) { mutableStateOf<String?>(null) }
    val comparisons = catalog.comparisons.withIndex().filter { sign.id in it.value.ids }
    fun label(key: String) = catalog.label(language, key)
    fun toggle(destination: String) {
        section = if (section == destination) null else destination
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { toggle("tip") }, modifier = Modifier.weight(1f).testTag("travel_tip_jump"), contentPadding = PaddingValues(8.dp)) { Text(label("travel_tip_view")) }
        if (comparisons.isNotEmpty()) OutlinedButton(onClick = { toggle("compare") }, modifier = Modifier.weight(1f).testTag("compare_jump"), contentPadding = PaddingValues(8.dp)) { Text(label("compare")) }
    }
    if (section == "tip") OutlinedCard(Modifier.fillMaxWidth().testTag("travel_tip_section")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label("travel_tip"), fontWeight = FontWeight.Bold)
            Text(sign.localized(language).tip)
        }
    }
    if (section == "compare" && comparisons.isNotEmpty()) OutlinedCard(Modifier.fillMaxWidth().testTag("comparison_section")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label("compare"), fontWeight = FontWeight.Bold)
            comparisons.forEach { (index, item) ->
                item.ids.mapNotNull { id -> catalog.signs.firstOrNull { it.id == id } }.forEach {
                    Text(it.ko + " · " + it.localized(language).meaning)
                }
                Text(if (language == AppLanguage.KO) item.tip else label("comparison_$index"))
            }
        }
    }
    if (sign.phrase.isNotBlank()) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(learningText(language, "example"), fontWeight = FontWeight.Bold)
            Text(sign.phrase, style = MaterialTheme.typography.bodyLarge)
            Text("${learningText(language, "example_reading")}: ${romanizeKorean(sign.phrase)}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            val translation = sign.localized(language).phrase
            if (language != AppLanguage.KO && translation.isNotBlank()) Text("${learningText(language, "example_meaning")}: $translation",
                modifier = Modifier.testTag("example_translation"),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
