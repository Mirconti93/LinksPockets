package it.linkspockets.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import it.linkspockets.database.LinksDatabase
import it.linkspockets.di.databaseTestKoin
import it.linkspockets.domain.model.ChannelAlreadyExistsException
import it.linkspockets.domain.model.ChannelDraft
import it.linkspockets.domain.model.InvalidLinkException
import it.linkspockets.domain.model.LinkDraft
import it.linkspockets.domain.usecase.*
import it.linkspockets.data.datasource.SqlDelightLinkLocalDataSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import java.sql.SQLException

class EditEntriesTest {
    @Test fun updatesLinkInPlaceNormalizesAndReplacesCategories() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        val app = databaseTestKoin(driver)
        try {
            val db = app.koin.get<LinksDatabase>()
            LinksDatabase.Schema.create(driver)
            app.koin.get<AddLinkUseCase>()(LinkDraft("Original", "https://example.com", "", listOf("Old")))
            val observe = app.koin.get<ObserveLinksUseCase>()
            val id = observe().first().single().id
            app.koin.get<UpdateLinkUseCase>()(id, LinkDraft(" Updated ", " https://new.example.com ", " Channel ", listOf(" Dev ", "UI", "Dev", "")))
            val link = observe().first().single()
            assertEquals(id, link.id)
            assertEquals("Updated", link.nome)
            assertEquals("https://new.example.com", link.url)
            assertEquals("Channel", link.canale)
            assertEquals(listOf("Dev", "UI"), link.categorie)
            assertFailsWith<InvalidLinkException> { app.koin.get<UpdateLinkUseCase>()(id, LinkDraft()) }
            assertEquals(link, observe().first().single())
            assertEquals(2, db.linkQueries.selectAll().executeAsList().size)
        } finally { app.close() }
    }

    @Test fun failedCategoryUpdateRollsBackWholeLink() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            LinksDatabase.Schema.create(driver)
            val db = LinksDatabase(driver)
            val source = SqlDelightLinkLocalDataSource(db)
            source.insert(LinkDraft("Original", "https://example.com", "", listOf("Old")))
            val before = db.linkQueries.selectAll().executeAsOne()
            assertFailsWith<SQLException> {
                source.update(before.id, LinkDraft("Changed", "https://new.example.com", "", listOf("Dev", "Dev")))
            }
            assertEquals(before, db.linkQueries.selectAll().executeAsOne())
        } finally { driver.close() }
    }

    @Test fun updatesChannelAndLinkedNamesRejectsDuplicatesAndDeletesWithoutDeletingLinks() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        val app = databaseTestKoin(driver)
        try {
            val db = app.koin.get<LinksDatabase>()
            LinksDatabase.Schema.create(driver)
            app.koin.get<AddChannelUseCase>()(ChannelDraft("Original", "https://example.com", "Dev"))
            app.koin.get<AddChannelUseCase>()(ChannelDraft("Other", "https://other.example.com"))
            val id = db.canaleQueries.selectAll().executeAsList().first { it.nome == "Original" }.id
            app.koin.get<AddLinkUseCase>()(LinkDraft("Article", "https://example.com", "Original", listOf("Dev")))
            val update = app.koin.get<UpdateChannelUseCase>()
            // Keeping the existing name is allowed.
            update(id, ChannelDraft("Original", "https://example.com", "Dev"))
            assertFailsWith<ChannelAlreadyExistsException> {
                update(id, ChannelDraft("Other", "https://changed.example.com"))
            }
            assertEquals("Original", db.linkQueries.selectAll().executeAsOne().canale)
            update(id, ChannelDraft(" Renamed ", " https://new.example.com ", " "))
            val channel = db.canaleQueries.selectAll().executeAsList().first { it.id == id }
            assertEquals("Renamed", channel.nome)
            assertEquals("https://new.example.com", channel.url)
            assertNull(channel.categoria)
            assertEquals("Renamed", db.linkQueries.selectAll().executeAsOne().canale)
            app.koin.get<DeleteChannelUseCase>()(id)
            assertEquals(listOf("Other"), db.canaleQueries.selectAll().executeAsList().map { it.nome })
            val link = db.linkQueries.selectAll().executeAsOne()
            assertEquals("Article", link.nome)
            assertEquals("", link.canale)
            assertEquals("Dev", link.categoria)
        } finally { app.close() }
    }
}
