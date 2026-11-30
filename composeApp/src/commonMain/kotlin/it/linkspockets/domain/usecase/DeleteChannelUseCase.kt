package it.linkspockets.domain.usecase

import it.linkspockets.domain.repository.ChannelRepository

class DeleteChannelUseCase(private val repository: ChannelRepository) {
    suspend operator fun invoke(id: Long) = repository.delete(id)
}
