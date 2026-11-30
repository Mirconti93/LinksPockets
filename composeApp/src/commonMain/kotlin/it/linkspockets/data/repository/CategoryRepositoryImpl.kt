package it.linkspockets.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import it.linkspockets.database.LinksDatabase
import it.linkspockets.domain.repository.CategoryRepository
import it.linkspockets.domain.model.CategoryEntry
import it.linkspockets.domain.model.CategoryColor
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CategoryRepositoryImpl(
    database: LinksDatabase,
    private val dispatcher: CoroutineDispatcher,
) : CategoryRepository {
    private val queries = database.categoriaQueries

    override fun observeCategories(): Flow<List<CategoryEntry>> =
        queries.selectCategories().asFlow().mapToList(dispatcher).map { rows ->
            rows.map { CategoryEntry(it.nome, CategoryColor.fromStorage(it.colore)) }
        }

    override suspend fun setColor(name: String, color: CategoryColor) {
        withContext(dispatcher) {
            queries.transaction {
                // Materialize categories previously present only on links/channels.
                queries.insertIfAbsent(name, color.name)
                queries.updateColor(color.name, name)
            }
        }
    }

    override suspend fun add(name: String, color: CategoryColor): Boolean = withContext(dispatcher) {
        queries.transactionWithResult {
            if (queries.selectCategories().executeAsList().any { it.nome == name }) false
            else {
                queries.insertIfAbsent(name, color.name)
                queries.insertedRowCount().executeAsOne() > 0
            }
        }
    }
}
