package it.linkspockets.presentation.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals

class AppNavigationTest {
    private fun navigation(vararg destinations: AppDestination) =
        AppNavigationState(destinations.toMutableList<NavKey>())

    @Test fun startsAtLinksAndDoesNotPopTheRoot() {
        val state = navigation(AppDestination.Links)
        state.goBack()
        assertEquals(AppDestination.Links, state.currentDestination)
        assertEquals(listOf(AppDestination.Links), state.destinations)
    }

    @Test fun tabSwitchingDoesNotAccumulateDuplicateEntries() {
        val state = navigation(AppDestination.Links)
        repeat(3) { state.navigate(AppDestination.Categories) }
        assertEquals(listOf(AppDestination.Links, AppDestination.Categories), state.destinations)
        state.navigate(AppDestination.Categories)
        assertEquals(listOf(AppDestination.Links, AppDestination.Categories), state.destinations)
        state.goBack()
        assertEquals(AppDestination.Links, state.currentDestination)
    }

    @Test fun categoryToLinksNavigationReturnsToTheRoot() {
        val state = navigation(AppDestination.Links, AppDestination.Categories)
        state.navigate(AppDestination.Links)
        assertEquals(listOf(AppDestination.Links), state.destinations)
        state.goBack()
        assertEquals(AppDestination.Links, state.currentDestination)
    }

    @Test fun readsRestoredBackStackAndHasGeneratedSerializableKeys() {
        val state = navigation(AppDestination.Links, AppDestination.Categories)
        assertEquals(AppDestination.Categories, state.currentDestination)
        assertEquals(2, AppDestination.serializer().descriptor.elementsCount)
    }
}
