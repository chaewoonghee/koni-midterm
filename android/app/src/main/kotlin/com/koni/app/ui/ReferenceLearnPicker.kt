package com.koni.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koni.core.*

@Composable internal fun ReferenceLearnPicker(catalog: SignCatalog, stored: StoredLearning, language: AppLanguage,
    enabled: Boolean, onQuiz: () -> Unit, onStart: (SignScope) -> Unit, onHome: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(stored.learning.session?.scope ?: SignScope.ALL) }
    fun label(key: String) = catalog.label(language, key)
    Column(Modifier.fillMaxSize()) {
        ReferenceHeader(label("learn"), onHome)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("learn_picker"), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item {
                Text(label("learn_title") + "\n" + label("learn_title_2"), style = MaterialTheme.typography.headlineLarge, color = ReferenceInk)
            }
            item {
                OutlinedCard(Modifier.fillMaxWidth(), colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF3F5FF)),
                    border = BorderStroke(1.dp, Color(0xFFD8DFF4)), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledTonalButton(onQuiz, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("learn_quiz"), enabled = enabled,
                            shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFDCE6FF))) {
                            Text(label("quiz") + "   →", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            items(SignScope.entries.chunked(2)) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (selection in row) {
                        val pool = catalog.select(selection)
                        val done = pool.count { (stored.learning.progress[it.id]?.count ?: 0) > 0 }
                        val chosen = selection == selected
                        OutlinedCard(onClick = { selected = selection }, enabled = enabled,
                            modifier = Modifier.weight(1f).testTag("learn_scope_${selection.name}"), shape = RoundedCornerShape(21.dp),
                            border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) Color(0xFF7F8FE0) else ReferenceLine),
                            colors = CardDefaults.outlinedCardColors(containerColor = if (chosen) Color(0xFFEEF1FF) else Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    ReferenceIcon(selection.artKind(), Modifier.size(24.dp))
                                    Spacer(Modifier.weight(1f))
                                    Text("${pool.size}", style = MaterialTheme.typography.bodySmall, color = ReferenceMuted)
                                    Text(if (chosen) "  ●" else "  ○", color = if (chosen) ReferenceBlue else Color(0xFFCDD4E6))
                                }
                                Text(label(selection.labelKey), style = MaterialTheme.typography.titleMedium, modifier = Modifier.heightIn(min = 44.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("$done / ${pool.size}", style = MaterialTheme.typography.bodySmall, color = ReferenceMuted)
                                    Text("${if (pool.isEmpty()) 0 else done * 100 / pool.size}%", style = MaterialTheme.typography.bodySmall, color = ReferenceBlue, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(progress = { if (pool.isEmpty()) 0f else done.toFloat() / pool.size },
                                    modifier = Modifier.fillMaxWidth().height(5.dp), color = Color(0xFF7785D7), trackColor = Color(0xFFE8EBF4), gapSize = 0.dp, drawStopIndicator = {})
                            }
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 1.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label(selected.labelKey) + " · " + nativeText(language, "count").replace("{count}", catalog.select(selected).size.toString()),
                    Modifier.testTag("scope_count"), style = MaterialTheme.typography.bodySmall, color = ReferenceBlue)
                Spacer(Modifier.height(10.dp))
                ReferencePrimary(label("study_start") + "   →", Modifier.testTag("study_start"), enabled) { onStart(selected) }
            }
        }
    }
}
