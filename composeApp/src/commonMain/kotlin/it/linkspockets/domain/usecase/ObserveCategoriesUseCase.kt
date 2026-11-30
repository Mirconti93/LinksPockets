package it.linkspockets.domain.usecase

import it.linkspockets.domain.repository.CategoryRepository

class ObserveCategoriesUseCase(private val repository: CategoryRepository) {
    operator fun invoke() = repository.observeCategories()
}
