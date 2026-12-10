package it.linkspockets.di

import it.linkspockets.domain.repository.CategoryRepository
import it.linkspockets.data.repository.CategoryRepositoryImpl
import it.linkspockets.data.datasource.LinkLocalDataSource
import it.linkspockets.data.datasource.SqlDelightLinkLocalDataSource
import it.linkspockets.data.repository.LinkRepositoryImpl
import it.linkspockets.database.LinksDatabase
import it.linkspockets.domain.repository.LinkRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.koin.core.qualifier.named
import org.koin.dsl.module

val databaseDispatcherQualifier = named("databaseDispatcher")

val dataModule = module {
    single<CoroutineDispatcher>(databaseDispatcherQualifier) { Dispatchers.Default }
    single { LinksDatabase(get()) }
    single<LinkLocalDataSource> {
        SqlDelightLinkLocalDataSource(get(), get(databaseDispatcherQualifier))
    }
    single<LinkRepository> { LinkRepositoryImpl(get()) }
    single<CategoryRepository> {
        CategoryRepositoryImpl(get(), get(databaseDispatcherQualifier))
    }
}
