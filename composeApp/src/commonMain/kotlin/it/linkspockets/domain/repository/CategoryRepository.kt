package it.linkspockets.domain.repository

import kotlinx.coroutines.flow.Flow
import it.linkspockets.domain.model.CategoryEntry
import it.linkspockets.domain.model.CategoryColor

interface CategoryRepository {
    fun observeCategories(): Flow<List<CategoryEntry>>
    suspend fun add(name: String, color: CategoryColor = CategoryColor.GRAY): Boolean
    suspend fun setColor(name: String, color: CategoryColor)
}
