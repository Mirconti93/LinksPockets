package it.linkspockets.presentation.link

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import it.linkspockets.domain.model.CategoryColor
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

@Composable
fun LinkRoute(
    viewModel: LinkViewModel,
    categoryColors: Map<String, CategoryColor>,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    LaunchedEffect(viewModel, lifecycleOwner, uriHandler, context) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effect.collect { effect ->
                when (effect) {
                    is LinkEffect.ShowSnackbar -> snackbar.showSnackbar(context.getString(effect.message))
                    is LinkEffect.CopyUrl -> {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("URL", effect.url))
                    }
                    is LinkEffect.OpenUrl -> {
                        try {
                            uriHandler.openUri(effect.url)
                        } catch (error: Exception) {
                            viewModel.dispatch(LinkIntent.OpenLinkFailed)
                        }
                    }
                }
            }
        }
    }

    LinkScreen(
        state = state,
        categoryColors = categoryColors,
        onIntent = { viewModel.dispatch(it) },
        snackbar = snackbar,
        onOpenSettings = onOpenSettings,
    )
}
