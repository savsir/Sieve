@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.savsir.sieve.SieveApp
import com.savsir.sieve.R
import com.savsir.sieve.ui.history.HistoryScreen
import com.savsir.sieve.ui.history.HistoryViewModel
import com.savsir.sieve.ui.home.HomeScreen
import com.savsir.sieve.ui.home.HomeViewModel
import com.savsir.sieve.ui.onboarding.OnboardingScreen
import com.savsir.sieve.ui.onboarding.OnboardingViewModel
import com.savsir.sieve.ui.rules.RuleEditScreen
import com.savsir.sieve.ui.rules.RuleEditViewModel
import com.savsir.sieve.ui.rules.RulesScreen
import com.savsir.sieve.ui.rules.RulesViewModel
import com.savsir.sieve.ui.settings.AboutScreen
import com.savsir.sieve.ui.settings.SettingsScreen
import com.savsir.sieve.ui.settings.SettingsViewModel
import com.savsir.sieve.ui.settings.UnmonitoredAppsScreen
import com.savsir.sieve.ui.settings.UnmonitoredAppsViewModel
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route {
    @Serializable data object Onboarding : Route

    @Serializable data object Home : Route

    @Serializable data object History : Route

    @Serializable data object Rules : Route

    @Serializable data class RuleEdit(
        val id: Long,
        val prefillPackage: String? = null,
        val prefillTitle: String? = null,
        val prefillSender: String? = null,
    ) : Route

    @Serializable data object Settings : Route

    @Serializable data object UnmonitoredApps : Route

    @Serializable data object About : Route
}

private data class TopLevel(
    val route: Route,
    val routeClass: KClass<out Route>,
    val label: Int,
    val icon: ImageVector,
)

private val topLevels = listOf(
    TopLevel(Route.Home, Route.Home::class, R.string.nav_home, Icons.Filled.Home),
    TopLevel(Route.History, Route.History::class, R.string.nav_history, Icons.Filled.History),
    TopLevel(Route.Rules, Route.Rules::class, R.string.nav_rules, Icons.AutoMirrored.Filled.List),
    TopLevel(Route.Settings, Route.Settings::class, R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun SieveNavHost() {
    val app = LocalContext.current.applicationContext as SieveApp
    // Read once; null while loading.
    val onboardingDone by produceState<Boolean?>(initialValue = null) {
        value = app.container.settings.settings.first().onboardingDone
    }
    val done = onboardingDone
    if (done == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator()
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBar = destination != null && topLevels.any { t -> destination.hierarchy.any { it.hasRoute(t.routeClass) } }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    topLevels.forEach { t ->
                        val selected = destination?.hierarchy?.any { it.hasRoute(t.routeClass) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(t.route) {
                                    popUpTo<Route.Home> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(stringResource(t.label)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding: PaddingValues ->
        NavHost(
            navController = navController,
            startDestination = if (done) Route.Home else Route.Onboarding,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            composable<Route.Onboarding> {
                val vm: OnboardingViewModel = viewModel(
                    factory = viewModelFactory { initializer { OnboardingViewModel(app.container, app) } },
                )
                OnboardingScreen(
                    viewModel = vm,
                    onFinished = {
                        navController.navigate(Route.Home) {
                            popUpTo<Route.Onboarding> { inclusive = true }
                        }
                    },
                )
            }
            composable<Route.Home> {
                val vm: HomeViewModel = viewModel(
                    factory = viewModelFactory { initializer { HomeViewModel(app.container, app) } },
                )
                HomeScreen(
                    viewModel = vm,
                    onOpenHistory = {
                        navController.navigate(Route.History) {
                            popUpTo<Route.Home> { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable<Route.History> {
                val vm: HistoryViewModel = viewModel(
                    factory = viewModelFactory { initializer { HistoryViewModel(app.container, app) } },
                )
                HistoryScreen(
                    viewModel = vm,
                    onCreateRule = { r ->
                        navController.navigate(
                            Route.RuleEdit(
                                id = 0,
                                prefillPackage = r.snapshot.packageName,
                                prefillTitle = r.snapshot.title.ifBlank { null },
                                prefillSender = r.snapshot.sender?.ifBlank { null },
                            )
                        )
                    },
                )
            }
            composable<Route.Rules> {
                val vm: RulesViewModel = viewModel(
                    factory = viewModelFactory { initializer { RulesViewModel(app.container) } },
                )
                RulesScreen(
                    viewModel = vm,
                    onAdd = { navController.navigate(Route.RuleEdit(0)) },
                    onEdit = { id -> navController.navigate(Route.RuleEdit(id)) },
                )
            }
            composable<Route.RuleEdit> { entry ->
                val route = entry.toRoute<Route.RuleEdit>()
                val vm: RuleEditViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            RuleEditViewModel(
                                app.container,
                                app,
                                route.id,
                                route.prefillPackage,
                                route.prefillTitle,
                                route.prefillSender,
                            )
                        }
                    },
                )
                RuleEditScreen(viewModel = vm, onClose = { navController.popBackStack() })
            }
            composable<Route.Settings> {
                val vm: SettingsViewModel = viewModel(
                    factory = viewModelFactory { initializer { SettingsViewModel(app.container, app) } },
                )
                SettingsScreen(
                    viewModel = vm,
                    onOpenUnmonitored = { navController.navigate(Route.UnmonitoredApps) },
                    onOpenAbout = { navController.navigate(Route.About) },
                    onRerunOnboarding = {
                        vm.resetOnboarding {
                            navController.navigate(Route.Onboarding) {
                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                            }
                        }
                    },
                )
            }
            composable<Route.UnmonitoredApps> {
                val vm: UnmonitoredAppsViewModel = viewModel(
                    factory = viewModelFactory { initializer { UnmonitoredAppsViewModel(app.container, app) } },
                )
                UnmonitoredAppsScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }
            composable<Route.About> { AboutScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
