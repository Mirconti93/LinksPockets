package it.linkspockets.di

import it.linkspockets.domain.usecase.SetCategoryColorUseCase
import it.linkspockets.domain.usecase.AddCategoryUseCase
import it.linkspockets.domain.usecase.ObserveCategoriesUseCase
import it.linkspockets.domain.usecase.ObserveThemeUseCase
import it.linkspockets.domain.usecase.SetThemeUseCase
import it.linkspockets.domain.usecase.CreateChannelDraftFromLinkUseCase
import it.linkspockets.domain.usecase.ObserveChannelsUseCase
import it.linkspockets.domain.usecase.AddChannelUseCase
import it.linkspockets.domain.usecase.ValidateChannelUseCase
import it.linkspockets.domain.usecase.AddLinkUseCase
import it.linkspockets.domain.usecase.DeleteLinkUseCase
import it.linkspockets.domain.usecase.ObserveLinksUseCase
import it.linkspockets.domain.usecase.ValidateLinkUseCase
import it.linkspockets.domain.usecase.UpdateLinkUseCase
import it.linkspockets.domain.usecase.UpdateChannelUseCase
import it.linkspockets.domain.usecase.DeleteChannelUseCase
import org.koin.dsl.module

val domainModule = module {
    factory { AddCategoryUseCase(get()) }
    factory { SetCategoryColorUseCase(get()) }
    factory { ObserveCategoriesUseCase(get()) }
    factory { ValidateLinkUseCase() }
    factory { ObserveLinksUseCase(get()) }
    factory { AddLinkUseCase(get(), get()) }
    factory { DeleteLinkUseCase(get()) }
    factory { UpdateLinkUseCase(get(), get()) }
    factory { UpdateChannelUseCase(get(), get()) }
    factory { DeleteChannelUseCase(get()) }
    factory { ValidateChannelUseCase() }
    factory { AddChannelUseCase(get(), get()) }
    factory { ObserveChannelsUseCase(get()) }
    factory { CreateChannelDraftFromLinkUseCase() }
    factory { ObserveThemeUseCase(get()) }
    factory { SetThemeUseCase(get()) }
}
