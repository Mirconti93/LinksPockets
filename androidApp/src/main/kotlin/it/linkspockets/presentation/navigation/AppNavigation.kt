package it.linkspockets.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import kotlinx.serialization.Serializable

@Serializable
enum class AppDestination : NavKey {
    Links, Channels, Categories,
}

/** Top-level tabs share Links as their Back destination, without accumulating duplicates. */
class AppNavigationState(private val backStack: MutableList<NavKey>) {
    val destinations: List<AppDestination> get() = backStack.map { it as AppDestination }
    val currentDestination: AppDestination get() = backStack.last() as AppDestination

    fun navigate(destination: AppDestination) {
        if (destination == currentDestination) return
        backStack.clear()
        backStack.add(AppDestination.Links)
        if (destination != AppDestination.Links) backStack.add(destination)
    }

    fun goBack() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
}

@Composable
fun rememberAppNavigationState(): AppNavigationState {
    val backStack = rememberNavBackStack(AppDestination.Links)
    return remember(backStack) { AppNavigationState(backStack) }
}
