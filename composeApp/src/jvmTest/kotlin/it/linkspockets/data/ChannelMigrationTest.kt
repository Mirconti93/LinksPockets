package it.linkspockets.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import it.linkspockets.database.LinksDatabase
import kotlin.test.*

class ChannelMigrationTest {
    @Test fun migratesChannelsWithoutMergingOrLosingReferences() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            driver.execute(null, "CREATE TABLE link(id INTEGER PRIMARY KEY AUTOINCREMENT, nome TEXT NOT NULL, url TEXT NOT NULL, canale TEXT NOT NULL)", 0)
            driver.execute(null, "CREATE TABLE link_categoria(link_id INTEGER NOT NULL REFERENCES link(id), categoria TEXT NOT NULL, ordine INTEGER NOT NULL, PRIMARY KEY(link_id, categoria))", 0)
            driver.execute(null, "CREATE TABLE canale(id INTEGER PRIMARY KEY, nome TEXT NOT NULL UNIQUE, url TEXT NOT NULL, categoria TEXT)", 0)
            driver.execute(null, "CREATE TABLE categoria(nome TEXT PRIMARY KEY, colore TEXT NOT NULL DEFAULT 'GRAY')", 0)
            driver.execute(null, "INSERT INTO link VALUES(42, 'Kotlin', 'https://kotlinlang.org', 'Kotlin')", 0)
            driver.execute(null, "INSERT INTO link_categoria VALUES(42, 'Reading', 0)", 0)
            driver.execute(null, "INSERT INTO canale VALUES(1, 'Kotlin', 'https://kotlinlang.org', ' Dev '), (2, 'Empty', 'https://example.com', NULL)", 0)
            driver.execute(null, "INSERT INTO categoria VALUES('Dev', 'BLUE')", 0)
            driver.execute(null, "PRAGMA foreign_keys = ON", 0)
            LinksDatabase.Schema.migrate(driver, 6, LinksDatabase.Schema.version)
            val db = LinksDatabase(driver)
            val rows = db.linkQueries.selectAll().executeAsList()
            assertEquals(3, rows.size)
            val original = rows.single { !it.isCanale }
            assertEquals(42L, original.id)
            assertEquals("Kotlin", original.canale)
            assertEquals("Reading", original.categoria)
            assertEquals("Dev", rows.single { it.isCanale && it.nome == "Kotlin" }.categoria)
            assertNull(rows.single { it.nome == "Empty" }.categoria)
            assertEquals("BLUE", db.categoriaQueries.selectCategories().executeAsList().single { it.nome == "Dev" }.colore)
            val tables = driver.executeQuery(null, "SELECT count(*) FROM sqlite_master WHERE name = 'canale'", { cursor ->
                cursor.next()
                app.cash.sqldelight.db.QueryResult.Value(cursor.getLong(0))
            }, 0).value
            assertEquals(0L, tables)
            db.linkQueries.insertLink("Next", "https://example.com", "", false)
            assertTrue(db.linkQueries.lastInsertedId().executeAsOne() > 44)
        } finally { driver.close() }
    }
}
