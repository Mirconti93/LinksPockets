package it.linkspockets.presentation.channel

import androidx.annotation.StringRes
import it.linkspockets.domain.model.ChannelDraft
import it.linkspockets.domain.model.ChannelEntry

data class ChannelState(
    val form: ChannelFormState? = null,
    val channels: List<it.linkspockets.domain.model.ChannelEntry> = emptyList(),
    val isLoading: Boolean = true,
    val hasLoadError: Boolean = false,
    val pendingDeletion: ChannelEntry? = null,
    val isDeleting: Boolean = false,
)

data class ChannelFormState(
    val draft: ChannelDraft = ChannelDraft(),
    val isSaving: Boolean = false,
    @param:StringRes val error: Int? = null,
    val forLink: Boolean = false,
    val editingId: Long? = null,
)

sealed interface ChannelIntent {
    data object RetryLoad : ChannelIntent
    data object ShowForm : ChannelIntent
    data class ShowFormForLink(val linkUrl: String) : ChannelIntent
    data object DismissForm : ChannelIntent
    data class NameChanged(val value: String) : ChannelIntent
    data class UrlChanged(val value: String) : ChannelIntent
    data class CategoryChanged(val value: String) : ChannelIntent
    data object Save : ChannelIntent
    data class EditChannel(val channel: ChannelEntry) : ChannelIntent
    data class OpenChannel(val channel: ChannelEntry) : ChannelIntent
    data object OpenChannelFailed : ChannelIntent
    data class RequestDeletion(val channel: ChannelEntry) : ChannelIntent
    data object DismissDeletion : ChannelIntent
    data object ConfirmDeletion : ChannelIntent
}

sealed interface ChannelEffect {
    data class OpenUrl(val url: String) : ChannelEffect
    data class ShowSnackbar(@param:StringRes val message: Int) : ChannelEffect
    data class Saved(val name: String, val forLink: Boolean) : ChannelEffect
}
