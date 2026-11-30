package it.linkspockets.domain.usecase

import it.linkspockets.domain.repository.CategoryRepository
import it.linkspockets.domain.model.CategoryColor

class CategoryAlreadyExistsException : IllegalArgumentException()

class AddCategoryUseCase(private val repository: CategoryRepository) {
    suspend operator fun invoke(name: String, color: CategoryColor = CategoryColor.GRAY) {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "Inserisci il nome." }
        if (!repository.add(normalized, color)) throw CategoryAlreadyExistsException()
    }
}
