package com.koni.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koni.core.*

@Composable
fun QuizScreen(vm: QuizViewModel, state: QuizUiState, language: AppLanguage, audio: PronunciationViewModel? = null,
    languageSaving: Boolean = false, languageError: Boolean = false, onLanguage: (AppLanguage) -> Unit = {}, close: () -> Unit) {
    val catalog = state.catalog
    Column(Modifier.fillMaxSize().testTag("screen_QUIZ")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            TextButton(onClick = close, modifier = Modifier.weight(1f).testTag("quiz_close")) { Text(catalog?.label(language, "quiz_return") ?: learningText(language, "close")) }
            LanguageMenu(language, languageSaving, "quiz_language_menu", compact = true, change = onLanguage)
        }
        if (languageError) Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.testTag("language_save_error")) {
            Text(nativeText(language, "save_failed"), Modifier.fillMaxWidth().padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
        }
        if (state.error != null) Surface(color = MaterialTheme.colorScheme.errorContainer) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text(if (state.error == "conflict") learningText(language, "conflict") else nativeText(language, "save_failed"))
                Row {
                    TextButton(onClick = vm::retry, enabled = !state.saving) { Text(learningText(language, "retry")) }
                    TextButton(onClick = vm::cancelFailed, enabled = !state.saving) { Text(learningText(language, "reload")) }
                }
            }
        }
        if (catalog == null || state.stored == null) { if (state.error == null) CircularProgressIndicator(); return@Column }
        fun label(key: String) = catalog.label(language, key)
        val session = state.stored.session
        val enabled = !state.saving && state.error == null
        val screenKey = session?.let { "${it.id}:${it.index}:${it.status}" } ?: "intro"
        key(screenKey) {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                if (state.recovered) Text(quizRecoveryText(language), color = MaterialTheme.colorScheme.error)
                when {
                    session == null -> {
                        Text(label("quiz_intro_title") + " " + label("quiz_intro_title_2"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(label("quiz_intro_description"))
                        Text("${label("quiz_words_learned")} · ${state.eligible}", Modifier.testTag("quiz_eligible"))
                        Text(label("quiz_limit"))
                        if (state.eligible < 2) Text(label("quiz_too_few"))
                        Button(onClick = vm::start, enabled = enabled && state.eligible >= 2, modifier = Modifier.fillMaxWidth().testTag("quiz_start")) { Text(label("quiz_start")) }
                        Text(label("quiz_saved"), style = MaterialTheme.typography.bodySmall)
                    }
                    session.status == QuizStatus.RESULT -> {
                        Text(label("quiz_result_title"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(label("quiz_score_format").replace("{score}", session.correct.toString()).replace("{total}", session.questions.size.toString()), Modifier.testTag("quiz_score"), style = MaterialTheme.typography.headlineSmall)
                        if (session.wrongIds.isEmpty()) Text(label("quiz_all_correct")) else {
                            Text(label("quiz_wrong_description"))
                            session.answers.filter { it.signId != it.choice }.forEach { answer ->
                                val sign = catalog.signs.first { it.id == answer.signId }
                                val chosen = catalog.signs.first { it.id == answer.choice }
                                OutlinedCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(sign.quiz.replace("[빈칸]", sign.ko))
                                        Text("${label("quiz_wrong_prefix")} ${chosen.ko}")
                                        Text("${label("quiz_correct_prefix")} ${sign.ko} · ${sign.localized(language).meaning}")
                                        Text(sign.localized(language).context)
                                    }
                                }
                            }
                            Button(onClick = vm::retryWrong, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag("quiz_retry_wrong")) { Text(label("quiz_retry_wrong")) }
                        }
                        OutlinedButton(onClick = vm::start, enabled = enabled && state.eligible >= 2, modifier = Modifier.fillMaxWidth().testTag("quiz_new")) { Text(label("quiz_new_set")) }
                        Text(label("quiz_saved"), style = MaterialTheme.typography.bodySmall)
                    }
                    else -> {
                        val question = session.questions[session.index]
                        val sign = catalog.signs.first { it.id == question.signId }
                        val sentence = requireNotNull(QuizSentence.parse(sign.quiz))
                        val answer = session.answers.getOrNull(session.index)
                        val target = requireNotNull(state.stored.target())
                        Text("${session.index + 1} / ${session.questions.size}", Modifier.testTag("quiz_progress"))
                        LinearProgressIndicator(progress = { session.index.toFloat() / session.questions.size }, modifier = Modifier.fillMaxWidth())
                        Text(buildAnnotatedString {
                            append(sentence.before)
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) { append(if (answer == null) "＿＿＿" else sign.ko) }
                            append(sentence.after)
                        }, modifier = Modifier.testTag("quiz_sentence").semantics {
                            contentDescription = sentence.before + (if (answer == null) label("quiz_blank_label") else sign.ko) + sentence.after
                        }, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(label("quiz_blank_prompt"))
                        question.options.forEachIndexed { index, id ->
                            val option = catalog.signs.first { it.id == id }
                            OutlinedButton(onClick = { vm.answer(id, target) }, enabled = enabled && answer == null,
                                modifier = Modifier.fillMaxWidth().testTag("quiz_option_$id"), contentPadding = PaddingValues(16.dp)) {
                                Text("${index + 1}   ${option.ko}", Modifier.fillMaxWidth())
                            }
                        }
                        if (answer != null) OutlinedCard(Modifier.fillMaxWidth().testTag("quiz_feedback")) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(label(if (answer.choice == question.signId) "quiz_correct" else "quiz_try_again"), fontWeight = FontWeight.Bold)
                                Text("${label("quiz_answer")} · ${sign.ko}")
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Text(sign.reading, Modifier.weight(1f))
                                    PronunciationButton(audio, sign, catalog, language)
                                }
                                Text(sign.localized(language).meaning)
                                Text(sign.localized(language).context)
                            }
                        }
                        Button(onClick = { vm.next(target) }, enabled = enabled && answer != null, modifier = Modifier.fillMaxWidth().testTag("quiz_next")) {
                            Text(label(if (session.index == session.questions.lastIndex) "quiz_result" else "quiz_next"))
                        }
                    }
                }
            }
        }
    }
}

private fun quizRecoveryText(language: AppLanguage) = listOf(
    "이전 퀴즈를 다시 시작해야 해요. 학습 기록은 유지했어요.", "Please start a new quiz. Your learning progress was kept.",
    "クイズを新しく始めてください。学習記録は保持されています。", "请重新开始测验，学习记录已保留。", "請重新開始測驗，學習記錄已保留。", "Hãy bắt đầu bài kiểm tra mới. Tiến độ học vẫn được giữ."
)[language.ordinal]
