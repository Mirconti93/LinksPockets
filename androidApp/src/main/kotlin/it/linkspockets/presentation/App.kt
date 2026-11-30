package it.linkspockets.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import it.linkspockets.presentation.navigation.AppDestination
import it.linkspockets.presentation.navigation.rememberAppNavigationState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import it.linkspockets.R
import it.linkspockets.presentation.category.CategoryRoute
import it.linkspockets.presentation.category.CategoryViewModel
import it.linkspockets.presentation.channel.ChannelRoute
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.linkspockets.domain.model.AppTheme
import it.linkspockets.presentation.settings.SettingsDialog
import it.linkspockets.presentation.settings.SettingsIntent
import it.linkspockets.presentation.settings.SettingsViewModel
import org.koin.compose.viewmodel.koinViewModel
import it.linkspockets.presentation.channel.ChannelViewModel
import it.linkspockets.presentation.link.LinkIntent
import it.linkspockets.presentation.link.LinkRoute
import it.linkspockets.presentation.link.LinkViewModel

@Composable
fun App(onThemeChanged: (Boolean) -> Unit) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    val isDark = settings.theme == AppTheme.DARK
    SideEffect { onThemeChanged(isDark) }
    MaterialTheme(colorScheme = if (isDark) darkColorScheme() else lightColorScheme()) {
        val viewModel: LinkViewModel = koinViewModel()
        // Separate form instance: only LinkRoute consumes its selection effects.
        val linkChannelViewModel: ChannelViewModel = koinViewModel(key = "link-channel-form")
        val channelViewModel: ChannelViewModel = koinViewModel()
        val categoryViewModel: CategoryViewModel = koinViewModel()
        val categoryState by categoryViewModel.state.collectAsStateWithLifecycle()
        val categoryColors = remember(categoryState.categories) {
            categoryState.categories.associate { it.name to it.color }
        }
        val navigation = rememberAppNavigationState()
        val currentCategoryColors by rememberUpdatedState(categoryColors)
        val openSettings = { settingsViewModel.dispatch(SettingsIntent.Open); Unit }
        // Keep each top-level tab's saveable UI state even when it is not displayed.
        // ViewModels remain app-scoped intentionally: filters/forms are shared across tab switches.
        val tabEntries = rememberDecoratedNavEntries(
            backStack = AppDestination.entries.toList(),
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
            entryProvider = entryProvider {
                entry(AppDestination.Links) {
                    LinkRoute(viewModel, linkChannelViewModel, currentCategoryColors, openSettings)
                }
                entry(AppDestination.Channels) {
                    ChannelRoute(channelViewModel, currentCategoryColors, openSettings)
                }
                entry(AppDestination.Categories) {
                    CategoryRoute(
                        viewModel = categoryViewModel,
                        onOpenCategoryLinks = { category ->
                            viewModel.dispatch(LinkIntent.FilterByCategory(category))
                            navigation.navigate(AppDestination.Links)
                        },
                        onOpenSettings = openSettings,
                    )
                }
            },
        )
        val entriesByDestination = AppDestination.entries.zip(tabEntries).toMap()
        Scaffold(
            bottomBar = {
                NavigationBar {
                    listOf(R.string.tab_links, R.string.tab_channels, R.string.tab_categories).forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = navigation.currentDestination == AppDestination.entries[index],
                            onClick = { navigation.navigate(AppDestination.entries[index]) },
                            icon = {
                                Icon(
                                    painterResource(listOf(R.drawable.ic_links, R.drawable.ic_channels, R.drawable.ic_categories)[index]),
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(label)) },
                        )
                    }
                }
            },
            contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        ) { padding ->
            Box(Modifier.padding(padding)) {
                NavDisplay(
                    entries = navigation.destinations.map { destination ->
                        entriesByDestination.getValue(destination)
                    },
                    onBack = navigation::goBack,
                )
            }
        }
        if (settings.isOpen) {
            SettingsDialog(settings) { settingsViewModel.dispatch(it) }
        }
    }
}
