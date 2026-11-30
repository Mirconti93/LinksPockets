package it.linkspockets.presentation.category

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import it.linkspockets.domain.model.CategoryColor
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import it.linkspockets.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.linkspockets.presentation.CatalogScreen

@Composable
fun CategoryRoute(viewModel: CategoryViewModel, onOpenCategoryLinks: (String) -> Unit, onOpenSettings: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CategoryScreen(state, { viewModel.dispatch(it) }, snackbar, onOpenCategoryLinks, onOpenSettings)
}

@Composable
fun CategoryScreen(
    state: CategoryState,
    onIntent: (CategoryIntent) -> Unit,
    snackbar: SnackbarHostState,
    onOpenCategoryLinks: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    CatalogScreen(
        title = stringResource(R.string.tab_categories), addLabel = stringResource(R.string.add_category), isLoading = state.isLoading,
        hasLoadError = state.hasLoadError, isEmpty = state.categories.isEmpty(),
        onRetry = { onIntent(CategoryIntent.RetryLoad) }, onAdd = { onIntent(CategoryIntent.ShowForm) },
        onOpenSettings = onOpenSettings, snackbar = snackbar,
    ) {
        items(state.categories, key = { it.name }) { category ->
            val background = colorResource(category.color.colorResource)
            Card(
                onClick = { onOpenCategoryLinks(category.name) },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = background,
                    contentColor = categoryBadgeTextColor(background),
                ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        category.name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    IconButton(onClick = { onIntent(CategoryIntent.EditColor(category)) }) {
                        Icon(
                            painterResource(R.drawable.ic_edit),
                            contentDescription = stringResource(R.string.edit_category_color),
                        )
                    }
                }
            }
        }
    }
    state.form?.let { form ->
        AlertDialog(
            onDismissRequest = { onIntent(CategoryIntent.DismissForm) },
            title = { Text(stringResource(if (form.isEditing) R.string.edit_category_color else R.string.new_category)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.name, onValueChange = { onIntent(CategoryIntent.NameChanged(it)) },
                        label = { Text(stringResource(R.string.field_name)) }, singleLine = true, enabled = !form.isSaving && !form.isEditing,
                    )
                    Text(stringResource(R.string.category_color), style = MaterialTheme.typography.titleSmall)
                    CategoryColor.entries.chunked(2).forEach { colors ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            colors.forEach { color ->
                                FilterChip(
                                    selected = form.color == color,
                                    onClick = { onIntent(CategoryIntent.ColorChanged(color)) },
                                    enabled = !form.isSaving,
                                    label = { Text(stringResource(color.labelResource)) },
                                    leadingIcon = { ColorSwatch(color) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    form.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !form.isSaving, onClick = { onIntent(CategoryIntent.Save) }) {
                    Text(stringResource(if (form.isSaving) R.string.saving else R.string.save))
                }
            },
            dismissButton = {
                TextButton(enabled = !form.isSaving, onClick = { onIntent(CategoryIntent.DismissForm) }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
