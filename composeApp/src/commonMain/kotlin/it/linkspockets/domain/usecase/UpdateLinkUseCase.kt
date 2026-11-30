package it.linkspockets.domain.usecase

import it.linkspockets.domain.model.InvalidLinkException
import it.linkspockets.domain.model.LinkDraft
import it.linkspockets.domain.repository.LinkRepository

class UpdateLinkUseCase(private val repository: LinkRepository, private val validate: ValidateLinkUseCase) {
    suspend operator fun invoke(id: Long, draft: LinkDraft) {
        validate(draft)?.let { throw InvalidLinkException(it) }
        repository.update(id, draft.copy(
            nome = draft.nome.trim(), url = draft.url.trim(), canale = draft.canale.trim(),
            categorie = draft.categorie.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        ))
    }
}
