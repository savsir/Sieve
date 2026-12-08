@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.nav

import android.net.Uri
import android.os.Bundle
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.savsir.sieve.R
import com.savsir.sieve.SieveApp
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.history.HistoryScreen
import com.savsir.sieve.ui.history.HistoryViewModel
import com.savsir.sieve.ui.home.HomeScreen
import com.savsir.sieve.ui.home.HomeViewModel
import com.savsir.sieve.ui.onboarding.OnboardingScreen
import com.savsir.sieve.ui.onboarding.OnboardingViewModel
import com.savsir.sieve.ui.rules.PresetRulesScreen
import com.savsir.sieve.ui.rules.RuleEditScreen
import com.savsir.sieve.ui.rules.RuleEditViewModel
import com.savsir.sieve.ui.rules.RulePrefill
import com.savsir.sieve.ui.rules.RulesScreen
import com.savsir.sieve.ui.rules.RulesViewModel
import com.savsir.sieve.ui.settings.AboutScreen
import com.savsir.sieve.ui.settings.AppsScreen
import com.savsir.sieve.ui.settings.BackgroundScreen
import com.savsir.sieve.ui.settings.DataSettingsScreen
import com.savsir.sieve.ui.settings.DigestSettingsScreen
import com.savsir.sieve.ui.settings.IgnoredAppsScreen
import com.savsir.sieve.ui.settings.LevelSettingsScreen
import com.savsir.sieve.ui.settings.SensitiveAccessScreen
import com.savsir.sieve.ui.settings.SettingsScreen
import com.savsir.sieve.ui.settings.SettingsViewModel
import com.savsir.sieve.ui.settings.UnmonitoredAppsScreen
import com.savsir.sieve.ui.settings.UnmonitoredAppsViewModel
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.reflect.typeOf

@Serializable
sealed interface Route {
    @Serializable data object Onboarding : Route

    @Serializable data object Home : Route

    @Serializable data object History : Route

    @Serializable data object Rules : Route

    @Serializable data object PresetRules : Route

    @Serializable data class RuleEdit(
        val id: Long,
        val prefill: RulePrefill? = null,
        val duplicateFromId: Long = 0L,
    ) : Route

    @Serializable data object Settings : Route

    @Serializable data object LevelSettings : Route

    @Serializable data object DigestSettings : Route

    @Serializable data object Apps : Route

    @Serializable data object UnmonitoredApps : Route

    @Serializable data object IgnoredApps : Route

    @Serializable data object SensitiveAccess : Route

    @Serializable data object Background : Route

    @Serializable data object DataSettings : Route

    @Serializable data object About : Route
}

private data class TopLevel(
    val route: Route,
    val routeClass: KClass<out Route>,
    val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

private val topLevels = listOf(
    TopLevel(Route.Home, Route.Home::class, R.string.nav_home, Icons.Outlined.Home, Icons.Filled.Home),
    TopLevel(Route.History, Route.History::class, R.string.nav_history, Icons.Outlined.History, Icons.Filled.History),
    TopLevel(Route.Rules, Route.Rules::class, R.string.nav_rules, Icons.AutoMirrored.Outlined.List, Icons.AutoMirrored.Filled.List),
    TopLevel(Route.Settings, Route.Settings::class, R.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
)

private fun NavBackStackEntry.isDetail(): Boolean =
    destination.hasRoute<Route.RuleEdit>() ||
        destination.hasRoute<Route.PresetRules>() ||
        destination.hasRoute<Route.LevelSettings>() ||
        destination.hasRoute<Route.DigestSettings>() ||
        destination.hasRoute<Route.Apps>() ||
        destination.hasRoute<Route.UnmonitoredApps>() ||
        destination.hasRoute<Route.IgnoredApps>() ||
        destination.hasRoute<Route.SensitiveAccess>() ||
        destination.hasRoute<Route.Background>() ||
        destination.hasRoute<Route.DataSettings>() ||
        destination.hasRoute<Route.About>()

/**
 * A closing detail screen stays on top until its exit animation ends. Without this cover, a quick tap after going
 * back would land on its invisible controls, e.g. focus a text field and open the keyboard.
 */
@Composable
private fun AnimatedVisibilityScope.DetailScreen(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        if (transition.targetState == EnterExitState.PostExit) {
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }
}

/**
 * The settings tab's view model, shared with the pages below it, so leaving a page does not cancel a running export
 * or import.
 */
@Composable
private fun settingsViewModel(navController: NavController, entry: NavBackStackEntry, app: SieveApp): SettingsViewModel {
    val owner = remember(entry) { navController.getBackStackEntry<Route.Settings>() }
    return viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory { initializer { SettingsViewModel(app.container, app) } },
    )
}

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
    val pendingHistoryFilter by app.container.pendingHistoryFilter.collectAsStateWithLifecycle()
    LaunchedEffect(pendingHistoryFilter, done) {
        if (pendingHistoryFilter != null && done && navController.currentDestination?.hasRoute<Route.History>() != true) {
            navController.navigate(Route.History) {
                popUpTo<Route.Home> { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBar = destination != null && topLevels.any { t -> destination.hierarchy.any { it.hasRoute(t.routeClass) } }

    // Tabs cross-fade; detail screens slide in over the tab they were opened from.
    val slide: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val fade: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultEffectsSpec()

    Scaffold(
        containerColor = pageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBar) {
                ShortNavigationBar {
                    topLevels.forEach { t ->
                        val selected = destination.hierarchy.any { it.hasRoute(t.routeClass) }
                        ShortNavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(t.route) {
                                    popUpTo<Route.Home> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(if (selected) t.selectedIcon else t.icon, contentDescription = null) },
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
            enterTransition = {
                if (targetState.isDetail()) slideInHorizontally(slide) { it / 4 } + fadeIn(fade) else fadeIn(fade)
            },
            exitTransition = {
                if (targetState.isDetail()) slideOutHorizontally(slide) { -it / 4 } + fadeOut(fade) else fadeOut(fade)
            },
            popEnterTransition = {
                if (initialState.isDetail()) slideInHorizontally(slide) { -it / 4 } + fadeIn(fade) else fadeIn(fade)
            },
            popExitTransition = {
                if (initialState.isDetail()) slideOutHorizontally(slide) { it / 4 } + fadeOut(fade) else fadeOut(fade)
            },
        ) {
            composable<Route.Onboarding> {
                val vm: OnboardingViewModel = viewModel(
                    factory = viewModelFactory { initializer { OnboardingViewModel(app.container, app) } },
                )
                OnboardingScreen(
                    viewModel = vm,
                    onFinished = {
                        if (navController.previousBackStackEntry != null) {
                            // Re-run from settings: return there.
                            navController.popBackStack<Route.Onboarding>(inclusive = true)
                        } else {
                            navController.navigate(Route.Home) {
                                popUpTo<Route.Onboarding> { inclusive = true }
                            }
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
                    onQuietApp = { pkg, ruleName ->
                        navController.navigate(
                            Route.RuleEdit(id = 0, prefill = RulePrefill(packageName = pkg, name = ruleName, stack = true))
                        ) { launchSingleTop = true }
                    },
                    onOpenHistory = { kind ->
                        app.container.pendingHistoryFilter.value = kind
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
                                prefill = RulePrefill(
                                    packageName = r.snapshot.packageName,
                                    title = r.snapshot.title.ifBlank { null },
                                    sender = r.snapshot.sender?.ifBlank { null },
                                ),
                            )
                        )
                    },
                    onEditRule = { id -> navController.navigate(Route.RuleEdit(id)) { launchSingleTop = true } },
                )
            }
            composable<Route.Rules> {
                val vm: RulesViewModel = viewModel(
                    factory = viewModelFactory { initializer { RulesViewModel(app.container, app) } },
                )
                RulesScreen(
                    viewModel = vm,
                    onAdd = { navController.navigate(Route.RuleEdit(0)) },
                    onEdit = { id -> navController.navigate(Route.RuleEdit(id)) },
                    onOpenPresets = { navController.navigate(Route.PresetRules) { launchSingleTop = true } },
                )
            }
            composable<Route.PresetRules> {
                val vm: RulesViewModel = viewModel(
                    factory = viewModelFactory { initializer { RulesViewModel(app.container, app) } },
                )
                DetailScreen {
                    PresetRulesScreen(
                        viewModel = vm,
                        onEdit = { id -> navController.navigate(Route.RuleEdit(id)) },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            composable<Route.RuleEdit>(
                typeMap = mapOf(typeOf<RulePrefill?>() to RulePrefillNavType),
            ) { entry ->
                val route = entry.toRoute<Route.RuleEdit>()
                val vm: RuleEditViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            RuleEditViewModel(
                                app.container,
                                app,
                                route.id,
                                route.prefill,
                                duplicateFromId = route.duplicateFromId,
                            )
                        }
                    },
                )
                DetailScreen {
                    RuleEditScreen(
                        viewModel = vm,
                        onClose = { navController.popBackStack() },
                        onDuplicate = { srcId -> navController.navigate(Route.RuleEdit(id = 0L, duplicateFromId = srcId)) },
                    )
                }
            }
            composable<Route.Settings> {
                val vm: SettingsViewModel = viewModel(
                    factory = viewModelFactory { initializer { SettingsViewModel(app.container, app) } },
                )
                fun open(route: Route) = navController.navigate(route) { launchSingleTop = true }
                SettingsScreen(
                    viewModel = vm,
                    onOpenLevels = { open(Route.LevelSettings) },
                    onOpenApps = { open(Route.Apps) },
                    onOpenSensitiveAccess = { open(Route.SensitiveAccess) },
                    onOpenBackground = { open(Route.Background) },
                    onOpenData = { open(Route.DataSettings) },
                    onOpenAbout = { open(Route.About) },
                    onRerunOnboarding = { open(Route.Onboarding) },
                    onOpenDigest = { open(Route.DigestSettings) },
                )
            }
            composable<Route.LevelSettings> { entry ->
                val vm = settingsViewModel(navController, entry, app)
                DetailScreen { LevelSettingsScreen(viewModel = vm, onBack = { navController.popBackStack() }) }
            }
            composable<Route.DigestSettings> { entry ->
                val vm = settingsViewModel(navController, entry, app)
                DetailScreen { DigestSettingsScreen(viewModel = vm, onBack = { navController.popBackStack() }) }
            }
            composable<Route.Apps> { entry ->
                val vm = settingsViewModel(navController, entry, app)
                fun open(route: Route) = navController.navigate(route) { launchSingleTop = true }
                DetailScreen {
                    AppsScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                        onOpenUnmonitored = { open(Route.UnmonitoredApps) },
                        onOpenIgnored = { open(Route.IgnoredApps) },
                    )
                }
            }
            composable<Route.IgnoredApps> { entry ->
                val vm = settingsViewModel(navController, entry, app)
                DetailScreen { IgnoredAppsScreen(viewModel = vm, onBack = { navController.popBackStack() }) }
            }
            composable<Route.SensitiveAccess> { entry ->
                val vm = settingsViewModel(navController, entry, app)
                DetailScreen { SensitiveAccessScreen(viewModel = vm, onBack = { navController.popBackStack() }) }
            }
            composable<Route.Background> { entry ->
                val vm = settingsViewModel(navController, entry, app)
                DetailScreen { BackgroundScreen(viewModel = vm, onBack = { navController.popBackStack() }) }
            }
            composable<Route.DataSettings> { entry ->
                val vm = settingsViewModel(navController, entry, app)
                DetailScreen { DataSettingsScreen(viewModel = vm, onBack = { navController.popBackStack() }) }
            }
            composable<Route.UnmonitoredApps> {
                val vm: UnmonitoredAppsViewModel = viewModel(
                    factory = viewModelFactory { initializer { UnmonitoredAppsViewModel(app.container, app) } },
                )
                DetailScreen { UnmonitoredAppsScreen(viewModel = vm, onBack = { navController.popBackStack() }) }
            }
            composable<Route.About> {
                DetailScreen { AboutScreen(onBack = { navController.popBackStack() }) }
            }
        }
    }
}

/** Carries [RulePrefill] in a [Route.RuleEdit] argument as JSON. */
private object RulePrefillNavType : NavType<RulePrefill?>(isNullableAllowed = true) {
    override fun get(bundle: Bundle, key: String): RulePrefill? =
        bundle.getString(key)?.let(::parseValue)

    override fun put(bundle: Bundle, key: String, value: RulePrefill?) =
        bundle.putString(key, value?.let { Json.encodeToString(it) })

    override fun parseValue(value: String): RulePrefill? =
        if (value == "null") null else Json.decodeFromString<RulePrefill>(value)

    override fun serializeAsValue(value: RulePrefill?): String =
        value?.let { Uri.encode(Json.encodeToString(it)) } ?: "null"
}
