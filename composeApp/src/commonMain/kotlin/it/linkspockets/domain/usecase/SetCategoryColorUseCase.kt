package it.linkspockets.domain.usecase

import it.linkspockets.domain.model.CategoryColor
import it.linkspockets.domain.repository.CategoryRepository

class SetCategoryColorUseCase(private val repository: CategoryRepository) {
    suspend operator fun invoke(name: String, color: CategoryColor) {
        val normalized = name.trim()
        require(normalized.isNotEmpty())
        repository.setColor(normalized, color)
    }
}
