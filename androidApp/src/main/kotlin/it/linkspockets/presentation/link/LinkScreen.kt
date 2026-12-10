package it.linkspockets.presentation.link

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.linkspockets.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.linkspockets.presentation.settings.SettingsMenu
import it.linkspockets.domain.model.CategoryColor
import it.linkspockets.presentation.category.CategoryBadges

/** Stateless UI: all screen data comes from LinkState, all actions are intents. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkScreen(
    state: LinkState,
    categoryColors: Map<String, CategoryColor>,
    onIntent: (LinkIntent) -> Unit,
    snackbar: SnackbarHostState,
    onOpenSettings: () -> Unit,
) {
    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    SettingsMenu(
                        enabled = state.form == null && state.pendingDeletion == null && state.categoryFilterDraft == null,
                        onOpenSettings = onOpenSettings,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onIntent(LinkIntent.ShowAddForm) }) {
                Text(stringResource(R.string.add_link), modifier = Modifier.padding(horizontal = 16.dp))
            }
        },
    ) { padding ->
        val visibleLinks = state.visibleLinks
        Column(Modifier.fillMaxSize().padding(padding)) {
            LinkSearchBar(state, onIntent)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    state.hasLoadError -> Column(Modifier.fillMaxSize().padding(24.dp)) {
                        Text(stringResource(R.string.error_load_links))
                        TextButton(onClick = { onIntent(LinkIntent.RetryLoad) }) { Text(stringResource(R.string.retry)) }
                    }
                    state.links.isEmpty() -> Column(Modifier.fillMaxSize().padding(24.dp)) {
                        Text(stringResource(R.string.empty_links_title), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.empty_links_message))
                    }
                    visibleLinks.isEmpty() -> Column(Modifier.fillMaxSize().padding(24.dp)) {
                        Text(stringResource(R.string.no_matching_links), style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { onIntent(LinkIntent.ClearSearchAndFilters) }) {
                            Text(stringResource(R.string.clear_search_and_filters))
                        }
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(visibleLinks, key = { it.id }) { link ->
                            Card(
                                onClick = { onIntent(LinkIntent.OpenLink(link)) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(link.nome, style = MaterialTheme.typography.titleMedium)
                                    if (link.isCanale) Text(stringResource(R.string.channel_label))
                                    if (link.canale.isNotBlank()) {
                                        Text(stringResource(R.string.channel_detail, link.canale))
                                    }
                                    CategoryBadges(link.categorie, categoryColors)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        IconButton(onClick = { onIntent(LinkIntent.CopyLink(link)) }) {
                                            Icon(painterResource(R.drawable.ic_copy), contentDescription = stringResource(R.string.copy_link))
                                        }
                                        IconButton(onClick = { onIntent(LinkIntent.EditLink(link)) }) {
                                            Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.edit_link))
                                        }
                                        IconButton(onClick = { onIntent(LinkIntent.RequestDeletion(link)) }) {
                                            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.delete_link))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.categoryFilterDraft != null) {
        CategoryFilterDialog(state, categoryColors, onIntent)
    }
    if (state.form != null) {
        AddLinkDialog(state, onIntent)
    }
    state.pendingDeletion?.let { link ->
        AlertDialog(
            onDismissRequest = { onIntent(LinkIntent.DismissDeletion) },
            title = { Text(stringResource(R.string.delete_link_title)) },
            text = {
                Text(if (link.isCanale) stringResource(R.string.delete_channel_message, link.nome) else link.nome)
            },
            confirmButton = {
                TextButton(enabled = !state.isDeleting, onClick = { onIntent(LinkIntent.ConfirmDeletion) }) {
                    Text(stringResource(if (state.isDeleting) R.string.deleting else R.string.delete))
                }
            },
            dismissButton = {
                TextButton(enabled = !state.isDeleting, onClick = { onIntent(LinkIntent.DismissDeletion) }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun AddLinkDialog(state: LinkState, onIntent: (LinkIntent) -> Unit) {
    val form = state.form ?: return
    AlertDialog(
        onDismissRequest = { onIntent(LinkIntent.DismissAddForm) },
        title = { Text(stringResource(if (form.editingId == null) R.string.new_link else R.string.edit_link)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    form.draft.nome, { onIntent(LinkIntent.NameChanged(it)) },
                    label = { Text(stringResource(R.string.field_name)) }, singleLine = true, enabled = !form.isSaving,
                )
                OutlinedTextField(
                    form.draft.url, { onIntent(LinkIntent.UrlChanged(it)) },
                    label = { Text(stringResource(R.string.field_url)) }, singleLine = true, enabled = !form.isSaving,
                )
                ChannelSelector(state, onIntent)
                OutlinedTextField(
                    form.categoriesInput, { onIntent(LinkIntent.CategoryChanged(it)) },
                    label = { Text(stringResource(R.string.field_categories)) }, singleLine = true, enabled = !form.isSaving,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().toggleable(
                        value = form.draft.isCanale, enabled = !form.isSaving, role = Role.Checkbox,
                        onValueChange = { onIntent(LinkIntent.IsChannelChanged(it)) },
                  a  ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = form.draft.isCanale,
                        onCheckedChange = null,
                        enabled = !form.isSaving,
                    )
                    Text(modifier = Modifier.padding(horizontal = 4.dp), text = stringResource(R.string.is_channel))
                }
                form.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !form.isSaving, onClick = { onIntent(LinkIntent.SaveLink) }) {
                Text(stringResource(if (form.isSaving) R.string.saving else R.string.save))
            }
        },
        dismissButton = {
            TextButton(enabled = !form.isSaving, onClick = { onIntent(LinkIntent.DismissAddForm) }) { Text(stringResource(R.string.cancel)) }
        },
    )
}
