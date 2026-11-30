package it.linkspockets.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.linkspockets.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.linkspockets.presentation.settings.SettingsMenu

/** Shared layout; each catalog owns its state, intents and ViewModel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    title: String,
    addLabel: String,
    isLoading: Boolean,
    hasLoadError: Boolean,
    isEmpty: Boolean,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onOpenSettings: () -> Unit,
    snackbar: SnackbarHostState,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text(title) }, actions = { SettingsMenu(enabled = true, onOpenSettings = onOpenSettings) }) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { Text(addLabel, Modifier.padding(horizontal = 16.dp)) }
        },
    ) { padding ->
        when {
            isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            hasLoadError -> Column(Modifier.padding(padding).padding(24.dp)) {
                Text(stringResource(R.string.error_load_catalog))
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
            isEmpty -> Text(stringResource(R.string.empty_catalog, addLabel), Modifier.padding(padding).padding(24.dp))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}
