package it.linkspockets.presentation.link

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import it.linkspockets.R
import it.linkspockets.domain.model.CategoryColor
import it.linkspockets.presentation.category.ColorSwatch

@Composable
internal fun LinkSearchBar(state: LinkState, onIntent: (LinkIntent) -> Unit) {
    val focusManager = LocalFocusManager.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = { onIntent(LinkIntent.SearchChanged(it)) },
            placeholder = { Text(stringResource(R.string.search_links)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onIntent(LinkIntent.SearchChanged("")) }) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.clear_search))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = {
                focusManager.clearFocus()
                onIntent(LinkIntent.ShowCategoryFilter)
            },
            enabled = state.form == null && state.pendingDeletion == null && state.categoryFilterDraft == null,
        ) {
            BadgedBox(badge = {
                if (state.selectedCategories.isNotEmpty() || state.onlyChannels) {
                    Badge { Text((state.selectedCategories.size + if (state.onlyChannels) 1 else 0).toString()) }
                }
            }) {
                Icon(
                    painterResource(R.drawable.ic_filter),
                    contentDescription = stringResource(R.string.filter_categories_count, state.selectedCategories.size),
                )
            }
        }
    }
}

@Composable
internal fun CategoryFilterDialog(state: LinkState, colors: Map<String, CategoryColor>, onIntent: (LinkIntent) -> Unit) {
    val draft = state.categoryFilterDraft ?: return
    AlertDialog(
        onDismissRequest = { onIntent(LinkIntent.DismissCategoryFilter) },
        title = { Text(stringResource(R.string.filter_by_category)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).toggleable(
                        value = state.onlyChannelsFilterDraft, role = Role.Checkbox,
                        onValueChange = { onIntent(LinkIntent.OnlyChannelsFilterChanged(it)) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = state.onlyChannelsFilterDraft,
                        onCheckedChange = null,
                    )
                    Text(modifier = Modifier.padding(horizontal = 4.dp), text = stringResource(R.string.only_channels))
                }
                Text(stringResource(R.string.filter_categories_hint))
                TextButton(onClick = { onIntent(LinkIntent.ClearCategoryFilterDraft) }) {
                    Text(stringResource(R.string.reset_category_filter), style = MaterialTheme.typography.labelLarge)
                }
                if (state.availableCategories.isEmpty()) {
                    Text(stringResource(R.string.no_filter_categories))
                }
                state.availableCategories.forEach { category ->
                    Row(
                        modifier = Modifier.fillMaxWidth().toggleable(
                            value = category in draft,
                            role = Role.Checkbox,
                            onValueChange = { onIntent(LinkIntent.ToggleFilterCategory(category)) },
                        ).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(checked = category in draft, onCheckedChange = null)
                        ColorSwatch(colors[category] ?: CategoryColor.GRAY)
                        Text(category, Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onIntent(LinkIntent.ApplyCategoryFilter) }) { Text(stringResource(R.string.apply_filters)) }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(LinkIntent.DismissCategoryFilter) }) { Text(stringResource(R.string.cancel)) }
        },
    )
}
