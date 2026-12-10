package it.linkspockets.presentation.link

import androidx.annotation.StringRes

/** One-shot actions consumed by the route, never stored in the screen state. */
sealed interface LinkEffect {
    data class ShowSnackbar(@param:StringRes val message: Int) : LinkEffect
    data class CopyUrl(val url: String) : LinkEffect
    data class OpenUrl(val url: String) : LinkEffect
}
