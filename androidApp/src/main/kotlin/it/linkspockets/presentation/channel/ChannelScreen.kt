package it.linkspockets.presentation.channel

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.CancellationException
import it.linkspockets.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import it.linkspockets.presentation.CatalogScreen
import it.linkspockets.domain.model.CategoryColor
import it.linkspockets.presentation.category.CategoryBadges

@Composable
fun ChannelRoute(viewModel: ChannelViewModel, categoryColors: Map<String, CategoryColor>, onOpenSettings: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel, owner, context, uriHandler) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effect.collect { effect ->
                when (effect) {
                    is ChannelEffect.Saved -> snackbar.showSnackbar(context.getString(R.string.channel_saved))
                    is ChannelEffect.ShowSnackbar -> snackbar.showSnackbar(context.getString(effect.message))
                    is ChannelEffect.OpenUrl -> try {
                        uriHandler.openUri(effect.url)
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        viewModel.dispatch(ChannelIntent.OpenChannelFailed)
                    }
                }
            }
        }
    }
    ChannelScreen(state, categoryColors, { viewModel.dispatch(it) }, snackbar, onOpenSettings)
}

@Composable
fun ChannelScreen(
    state: ChannelState,
    categoryColors: Map<String, CategoryColor>,
    onIntent: (ChannelIntent) -> Unit,
    snackbar: SnackbarHostState,
    onOpenSettings: () -> Unit,
) {
    CatalogScreen(
        title = stringResource(R.string.tab_channels), addLabel = stringResource(R.string.add_channel), isLoading = state.isLoading,
        hasLoadError = state.hasLoadError, isEmpty = state.channels.isEmpty(),
        onRetry = { onIntent(ChannelIntent.RetryLoad) }, onAdd = { onIntent(ChannelIntent.ShowForm) },
        onOpenSettings = onOpenSettings, snackbar = snackbar,
    ) {
        items(state.channels, key = { it.id }) { channel ->
            Card(onClick = { onIntent(ChannelIntent.OpenChannel(channel)) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(channel.nome, style = MaterialTheme.typography.titleMedium)
                    channel.categoria?.takeIf { it.isNotBlank() }?.let { category ->
                        CategoryBadges(listOf(category), categoryColors)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { onIntent(ChannelIntent.EditChannel(channel)) }) {
                            Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.edit_channel))
                        }
                        IconButton(onClick = { onIntent(ChannelIntent.RequestDeletion(channel)) }) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.delete_channel))
                        }
                    }
                }
            }
        }
    }
    state.form?.let { AddChannelDialog(it, onIntent) }
    state.pendingDeletion?.let { channel ->
        AlertDialog(
            onDismissRequest = { onIntent(ChannelIntent.DismissDeletion) },
            title = { Text(stringResource(R.string.delete_channel_title)) },
            text = { Text(stringResource(R.string.delete_channel_message, channel.nome)) },
            confirmButton = {
                TextButton(enabled = !state.isDeleting, onClick = { onIntent(ChannelIntent.ConfirmDeletion) }) {
                    Text(stringResource(if (state.isDeleting) R.string.deleting else R.string.delete))
                }
            },
            dismissButton = {
                TextButton(enabled = !state.isDeleting, onClick = { onIntent(ChannelIntent.DismissDeletion) }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
