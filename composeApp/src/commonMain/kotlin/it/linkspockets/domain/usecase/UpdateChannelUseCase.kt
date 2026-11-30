package it.linkspockets.domain.usecase

import it.linkspockets.domain.model.ChannelAlreadyExistsException
import it.linkspockets.domain.model.ChannelDraft
import it.linkspockets.domain.model.InvalidChannelException
import it.linkspockets.domain.repository.ChannelRepository

class UpdateChannelUseCase(private val repository: ChannelRepository, private val validate: ValidateChannelUseCase) {
    suspend operator fun invoke(id: Long, draft: ChannelDraft): ChannelDraft {
        validate(draft)?.let { throw InvalidChannelException(it) }
        val normalized = draft.copy(nome = draft.nome.trim(), url = draft.url.trim(), categoria = draft.categoria.trim())
        if (!repository.update(id, normalized)) throw ChannelAlreadyExistsException()
        return normalized
    }
}
