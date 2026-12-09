package com.koni.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koni.core.AppLanguage
import com.koni.core.SignCatalog

@Composable
fun PlaceJournalScreen(vm: PlaceJournalViewModel, language: AppLanguage, catalog: SignCatalog?, community: CommunityReviewsViewModel? = null, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val label: (String) -> String = { catalog?.label(language, it) ?: it }
    val sign = catalog?.signs?.firstOrNull { it.imagePath == state.placeId }
    val shared by (community?.state ?: remember { kotlinx.coroutines.flow.MutableStateFlow(CommunityUiState()) }).collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("journal_back")) { Text("‹  ${label("back")}") }
            if (state.loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        Text(shared.subject?.title ?: sign?.ko ?: state.placeId.substringAfterLast('/'), style = MaterialTheme.typography.headlineMedium)
        shared.subject?.address?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (community != null && shared.subject != null) CommunityReviewsSection(community, language)

        HorizontalDivider()
        Text(label("my_memo"), style = MaterialTheme.typography.titleLarge)
        Text(communityText(language, "memo"), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(value = state.noteDraft, onValueChange = { vm.noteDraft(it.take(2000)) },
            modifier = Modifier.fillMaxWidth().testTag("journal_note_text"), minLines = 4, maxLines = 10,
            supportingText = { Text("${state.noteDraft.length} ${label("memo_length")}") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = {}))
        Button(onClick = vm::saveNote, enabled = !state.saving && !state.loading && state.noteDraft.length <= 2000,
            modifier = Modifier.fillMaxWidth().testTag("journal_save_note")) { Text(label("save_memo")) }
        Text(label("empty_memo_delete"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.error?.let { Text(label("save_failed"), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("journal_error")) }
        Spacer(Modifier.height(16.dp))
    }
}
