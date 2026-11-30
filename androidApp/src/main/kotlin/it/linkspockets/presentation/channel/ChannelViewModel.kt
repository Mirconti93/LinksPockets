package it.linkspockets.presentation.channel

import androidx.annotation.StringRes
import it.linkspockets.R
import androidx.lifecycle.viewModelScope
import it.linkspockets.domain.model.ChannelAlreadyExistsException
import it.linkspockets.domain.model.ChannelDraft
import it.linkspockets.domain.model.ChannelValidationError
import it.linkspockets.domain.model.InvalidChannelException
import it.linkspockets.domain.usecase.CreateChannelDraftFromLinkUseCase
import it.linkspockets.domain.usecase.AddChannelUseCase
import it.linkspockets.domain.usecase.ValidateChannelUseCase
import it.linkspockets.presentation.BaseEffectViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ChannelViewModel(
    private val addChannel: AddChannelUseCase,
    private val validateChannel: ValidateChannelUseCase,
    private val createDraftFromLink: CreateChannelDraftFromLinkUseCase,
    private val observeChannels: it.linkspockets.domain.usecase.ObserveChannelsUseCase,
    private val updateChannel: it.linkspockets.domain.usecase.UpdateChannelUseCase,
    private val deleteChannel: it.linkspockets.domain.usecase.DeleteChannelUseCase,
) : BaseEffectViewModel<ChannelIntent, ChannelState, ChannelEffect>(ChannelState()) {
    private var observationJob: kotlinx.coroutines.Job? = null

    init { load() }

    private fun load() {
        observationJob?.cancel()
        updateState { it.copy(isLoading = true, hasLoadError = false) }
        observationJob = viewModelScope.launch {
            try {
                observeChannels().collect { channels ->
                    updateState { it.copy(channels = channels, isLoading = false, hasLoadError = false) }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                updateState { it.copy(isLoading = false, hasLoadError = true) }
            }
        }
    }

    override suspend fun onAction(intent: ChannelIntent) {
        when (intent) {
            ChannelIntent.RetryLoad -> load()
            ChannelIntent.ShowForm -> updateState {
                if (it.form != null || it.pendingDeletion != null) it else it.copy(form = ChannelFormState())
            }
            is ChannelIntent.ShowFormForLink -> {
                val draft = createDraftFromLink(intent.linkUrl)
                updateState {
                    if (it.form != null || it.pendingDeletion != null) it else it.copy(form = ChannelFormState(draft = draft, forLink = true))
                }
            }
            ChannelIntent.DismissForm -> updateState {
                if (it.form?.isSaving == true) it else it.copy(form = null)
            }
            is ChannelIntent.NameChanged -> updateDraft { copy(nome = intent.value) }
            is ChannelIntent.UrlChanged -> updateDraft { copy(url = intent.value) }
            is ChannelIntent.CategoryChanged -> updateDraft { copy(categoria = intent.value) }
            ChannelIntent.Save -> save()
            is ChannelIntent.EditChannel -> updateState {
                val channel = intent.channel
                if (it.form != null || it.pendingDeletion != null) it
                else it.copy(form = ChannelFormState(
                    editingId = channel.id,
                    draft = ChannelDraft(channel.nome, channel.url, channel.categoria.orEmpty()),
                ))
            }
            is ChannelIntent.OpenChannel -> emitEffect(ChannelEffect.OpenUrl(intent.channel.url))
            ChannelIntent.OpenChannelFailed -> emitEffect(ChannelEffect.ShowSnackbar(R.string.error_open_channel))
            is ChannelIntent.RequestDeletion -> updateState {
                if (it.form != null || it.pendingDeletion != null) it else it.copy(pendingDeletion = intent.channel)
            }
            ChannelIntent.DismissDeletion -> updateState {
                if (it.isDeleting) it else it.copy(pendingDeletion = null)
            }
            ChannelIntent.ConfirmDeletion -> delete()
        }
    }

    private fun delete() {
        val current = state.value
        val channel = current.pendingDeletion ?: return
        if (current.isDeleting) return
        updateState { it.copy(isDeleting = true) }
        viewModelScope.launch {
            try {
                deleteChannel(channel.id)
                updateState { it.copy(isDeleting = false, pendingDeletion = null) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                updateState { it.copy(isDeleting = false) }
                emitEffect(ChannelEffect.ShowSnackbar(R.string.error_delete_channel))
            }
        }
    }

    private fun updateDraft(transform: ChannelDraft.() -> ChannelDraft) {
        updateState { current ->
            val form = current.form
            if (form == null || form.isSaving) current
            else current.copy(form = form.copy(draft = form.draft.transform(), error = null))
        }
    }

    private fun save() {
        val form = state.value.form ?: return
        if (form.isSaving) return
        val error = validateChannel(form.draft)
        if (error != null) {
            updateState { it.copy(form = form.copy(error = error.toMessage())) }
            return
        }
        updateState { it.copy(form = form.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            try {
                val id = form.editingId
                val saved = if (id == null) addChannel(form.draft) else updateChannel(id, form.draft)
                updateState { it.copy(form = null) }
                emitEffect(ChannelEffect.Saved(saved.nome, form.forLink))
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                val message = when (error) {
                    is ChannelAlreadyExistsException -> R.string.error_duplicate_channel
                    is InvalidChannelException -> error.error.toMessage()
                    else -> R.string.error_save_channel
                }
                updateState { it.copy(form = form.copy(isSaving = false, error = message)) }
            }
        }
    }
}

@StringRes
private fun ChannelValidationError.toMessage(): Int = when (this) {
    ChannelValidationError.EMPTY_NAME -> R.string.error_empty_name
    ChannelValidationError.INVALID_URL -> R.string.error_invalid_url
}
