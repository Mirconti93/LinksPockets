package it.linkspockets.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import it.linkspockets.data.repository.CategoryRepositoryImpl
import it.linkspockets.database.LinksDatabase
import it.linkspockets.domain.model.CategoryColor
import it.linkspockets.domain.model.CategoryEntry
import it.linkspockets.domain.usecase.AddCategoryUseCase
import it.linkspockets.domain.usecase.CategoryAlreadyExistsException
import it.linkspockets.domain.usecase.SetCategoryColorUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryRepositoryTest {
    @Test fun storesStandaloneCategoriesAndObservesLinkAndChannelCategories() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            LinksDatabase.Schema.create(driver)
            val db = LinksDatabase(driver)
            val repository = CategoryRepositoryImpl(db, StandardTestDispatcher(testScheduler))
            val add = AddCategoryUseCase(repository)
            val emissions = mutableListOf<List<CategoryEntry>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                repository.observeCategories().collect { emissions += it }
            }
            runCurrent()
            add(" Standalone ", CategoryColor.BLUE)
            db.linkQueries.insertLink("Article", "https://example.com", "", false)
            db.linkQueries.insertCategory(db.linkQueries.lastInsertedId().executeAsOne(), "Dev", 0)
            db.linkQueries.insertLink("Channel", "https://example.com", "", true)
            db.linkQueries.insertCategory(db.linkQueries.lastInsertedId().executeAsOne(), "News", 0)
            runCurrent()
            val expected = listOf(CategoryEntry("Dev"), CategoryEntry("News"), CategoryEntry("Standalone", CategoryColor.BLUE))
            assertEquals(expected, emissions.last())
            assertFailsWith<CategoryAlreadyExistsException> { add(" Dev ", CategoryColor.RED) }
            assertFailsWith<CategoryAlreadyExistsException> { add("Standalone") }
            assertFailsWith<IllegalArgumentException> { add("  ") }
            assertEquals(expected, repository.observeCategories().first())
            SetCategoryColorUseCase(repository)(" Dev ", CategoryColor.GREEN)
            runCurrent()
            assertEquals(CategoryEntry("Dev", CategoryColor.GREEN), emissions.last().first())
            // A new repository reads the persisted value, not local UI state.
            val restored = CategoryRepositoryImpl(db, StandardTestDispatcher(testScheduler)).observeCategories().first()
            assertEquals(CategoryColor.GREEN, restored.first().color)
            assertEquals(listOf("Dev", "News", "Standalone"), restored.map { it.name })
            assertFailsWith<IllegalArgumentException> { SetCategoryColorUseCase(repository)(" ", CategoryColor.RED) }
        } finally { driver.close() }
    }

    @Test fun migratesVersionFourWithoutLosingLinksOrChannels() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            driver.execute(null, "CREATE TABLE link (id INTEGER PRIMARY KEY, nome TEXT NOT NULL, url TEXT NOT NULL, canale TEXT NOT NULL)", 0)
            driver.execute(null, "CREATE TABLE link_categoria (link_id INTEGER NOT NULL, categoria TEXT NOT NULL, ordine INTEGER NOT NULL, PRIMARY KEY(link_id, categoria))", 0)
            driver.execute(null, "CREATE TABLE canale (id INTEGER PRIMARY KEY, nome TEXT NOT NULL UNIQUE, url TEXT NOT NULL, categoria TEXT)", 0)
            driver.execute(null, "INSERT INTO link VALUES(42, 'Article', 'https://example.com', '')", 0)
            driver.execute(null, "INSERT INTO link_categoria VALUES(42, 'Dev', 0)", 0)
            driver.execute(null, "INSERT INTO canale VALUES(7, 'Channel', 'https://example.com', 'News')", 0)
            LinksDatabase.Schema.migrate(driver, 4, LinksDatabase.Schema.version)
            val db = LinksDatabase(driver)
            val rows = db.linkQueries.selectAll().executeAsList()
            assertEquals(42L, rows.single { !it.isCanale }.id)
            assertEquals(49L, rows.single { it.isCanale }.id)
            assertEquals(listOf("Dev", "News"), db.categoriaQueries.selectCategories().executeAsList().map { it.nome })
            assertTrue(db.categoriaQueries.selectCategories().executeAsList().all { it.colore == "GRAY" })
            db.linkQueries.deleteCategories(42)
            db.linkQueries.deleteCategories(49)
            db.linkQueries.deleteById(49)
            assertEquals(listOf("Dev", "News"), db.categoriaQueries.selectCategories().executeAsList().map { it.nome })
        } finally { driver.close() }
    }

    @Test fun migratesVersionFiveDefaultsToGrayAndPersistsColorChanges() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            // Recreate the v5 catalog while preserving all other tables from the current schema.
            LinksDatabase.Schema.create(driver)
            driver.execute(null, "DROP TABLE categoria", 0)
            driver.execute(null, "CREATE TABLE categoria (nome TEXT NOT NULL PRIMARY KEY CHECK (length(trim(nome)) > 0))", 0)
            driver.execute(null, "INSERT INTO categoria(nome) VALUES ('Existing')", 0)
            LinksDatabase.Schema.migrate(driver, 5, 6)
            val db = LinksDatabase(driver)
            val repository = CategoryRepositoryImpl(db, StandardTestDispatcher(testScheduler))
            assertEquals(listOf(CategoryEntry("Existing")), repository.observeCategories().first())
            SetCategoryColorUseCase(repository)("Existing", CategoryColor.PURPLE)
            assertEquals(listOf(CategoryEntry("Existing", CategoryColor.PURPLE)), repository.observeCategories().first())
            // Every predefined value survives a database round trip.
            for (color in CategoryColor.entries) {
                repository.setColor("Existing", color)
                assertEquals(color, repository.observeCategories().first().single().color)
            }
        } finally { driver.close() }
    }

    @Test fun unknownStoredColorFallsBackToGray() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            LinksDatabase.Schema.create(driver)
            val db = LinksDatabase(driver)
            db.categoriaQueries.insertIfAbsent("Future", "UNKNOWN")
            val repository = CategoryRepositoryImpl(db, StandardTestDispatcher(testScheduler))
            assertEquals(listOf(CategoryEntry("Future")), repository.observeCategories().first())
        } finally { driver.close() }
    }
}
