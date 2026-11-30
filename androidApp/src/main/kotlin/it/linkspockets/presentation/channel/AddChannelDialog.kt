package it.linkspockets.presentation.channel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.linkspockets.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AddChannelDialog(form: ChannelFormState, onIntent: (ChannelIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(ChannelIntent.DismissForm) },
        title = { Text(stringResource(if (form.editingId == null) R.string.new_channel else R.string.edit_channel)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = form.draft.nome,
                    onValueChange = { onIntent(ChannelIntent.NameChanged(it)) },
                    label = { Text(stringResource(R.string.field_name)) }, singleLine = true, enabled = !form.isSaving,
                )
                OutlinedTextField(
                    value = form.draft.url,
                    onValueChange = { onIntent(ChannelIntent.UrlChanged(it)) },
                    label = { Text(stringResource(R.string.field_url)) }, singleLine = true, enabled = !form.isSaving,
                )
                OutlinedTextField(
                    value = form.draft.categoria,
                    onValueChange = { onIntent(ChannelIntent.CategoryChanged(it)) },
                    label = { Text(stringResource(R.string.field_category_optional)) }, singleLine = true, enabled = !form.isSaving,
                )
                form.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !form.isSaving, onClick = { onIntent(ChannelIntent.Save) }) {
                Text(stringResource(if (form.isSaving) R.string.saving else R.string.save))
            }
        },
        dismissButton = {
            TextButton(enabled = !form.isSaving, onClick = { onIntent(ChannelIntent.DismissForm) }) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
