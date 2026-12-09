package com.koni.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koni.core.*

@Composable
internal fun LearningResultScreen(vm: LearningViewModel, session: LearningSession, catalog: SignCatalog,
    language: AppLanguage, enabled: Boolean, onQuiz: () -> Unit, onHome: () -> Unit) {
    val result = LearningResultSummary.from(session)
    fun label(key: String) = catalog.label(language, key)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(learningText(language, "result_title"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(label(session.scope.labelKey))
        Text("${result.completed} ${label("completed")}", style = MaterialTheme.typography.titleLarge)
        Text("${label("know_it")} · ${result.known}", Modifier.testTag("result_known"))
        Text("${label("review_again")} · ${result.review}", Modifier.testTag("result_review"))
        Text("${learningText(language, "skipped")} · ${result.skipped}", Modifier.testTag("result_skipped"))
        if (result.canUndo) OutlinedButton(onClick = vm::undo, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag("result_undo")) { Text(label("undo_last")) }
        Button(onClick = vm::nextRound, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag("result_next")) { Text(learningText(language, "next_round")) }
        OutlinedButton(onClick = vm::picker, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(label("choose_topic")) }
        OutlinedButton(onClick = onQuiz, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag("result_quiz")) { Text(label("quiz")) }
        TextButton(onClick = onHome, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag("result_home")) { Text(label("home_back")) }
    }
}
