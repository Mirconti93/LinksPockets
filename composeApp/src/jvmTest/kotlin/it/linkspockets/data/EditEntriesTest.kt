package it.linkspockets.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import it.linkspockets.database.LinksDatabase
import it.linkspockets.di.databaseTestKoin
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

    @Test fun channelRenameDemotionAndDeletionPreserveAssociatedLinks() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        val app = databaseTestKoin(driver)
        try {
            val db = app.koin.get<LinksDatabase>()
            LinksDatabase.Schema.create(driver)
            val add = app.koin.get<AddLinkUseCase>()
            add(LinkDraft("Original", "https://example.com", isCanale = true))
            val id = db.linkQueries.selectAll().executeAsOne().id
            add(LinkDraft("Article", "https://example.com", "Original", listOf("Dev")))
            val update = app.koin.get<UpdateLinkUseCase>()
            update(id, LinkDraft(" Renamed ", " https://new.example.com ", isCanale = true))
            assertEquals("Renamed", db.linkQueries.selectAll().executeAsList().single { it.nome == "Article" }.canale)
            update(id, LinkDraft("Renamed", "https://new.example.com", categorie = listOf("Dev")))
            assertEquals("", db.linkQueries.selectAll().executeAsList().single { it.nome == "Article" }.canale)
            update(id, LinkDraft("Renamed", "https://new.example.com", isCanale = true))
            val article = app.koin.get<ObserveLinksUseCase>()().first().single { it.nome == "Article" }
            update(article.id, LinkDraft(article.nome, article.url, "Renamed", article.categorie))
            app.koin.get<DeleteLinkUseCase>()(id)
            val link = db.linkQueries.selectAll().executeAsOne()
            assertEquals("Article", link.nome)
            assertEquals("", link.canale)
            assertEquals("Dev", link.categoria)
        } finally { app.close() }
    }
}
