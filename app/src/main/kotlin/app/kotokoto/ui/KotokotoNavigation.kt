package app.kotokoto.ui

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.kotokoto.KotokotoApp
import app.kotokoto.trial.DictationSettings
import app.kotokoto.trial.HomeActions
import app.kotokoto.trial.trialScreens

private object Route {
    const val HOME = "home"
    const val NEW = "new"
    const val EXPORT = "export"
    const val SETTINGS = "settings"
    const val RECIPE = "recipe/{id}"
    const val EDIT = "edit/{id}"
    fun recipe(id: String) = "recipe/$id"
    fun edit(id: String) = "edit/$id"
}

@Composable
fun KotokotoNavigation(app: KotokotoApp) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Route.HOME, Modifier.background(Kotokoto.colors.background)) {
        composable(Route.HOME) {
            val recipes by remember { app.recipes.observeAll() }.collectAsStateWithLifecycle(null)
            HomeScreen(
                recipes,
                onOpen = { nav.open(Route.recipe(it)) },
                onExport = { nav.open(Route.EXPORT) },
                onSettings = { nav.open(Route.SETTINGS) },
            ) {
                HomeActions(app, Route.SETTINGS, onWrite = { nav.open(Route.NEW) }, onOpen = { nav.open(it) })
            }
        }
        composable(Route.EXPORT) {
            val recipes by remember { app.recipes.observeAll() }.collectAsStateWithLifecycle(null)
            ExportScreen(recipes?.size, app.export, onBack = { nav.back() })
        }
        composable(Route.SETTINGS) {
            val theme by app.settings.theme.collectAsStateWithLifecycle()
            SettingsScreen(theme, app.settings::setTheme, onBack = { nav.back() }) { DictationSettings(app) { nav.open(it) } }
        }
        composable(Route.RECIPE) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val recipe by remember(id) { app.recipes.observe(id) }.collectAsStateWithLifecycle(null)
            recipe?.let { RecipeScreen(it, app.export, onBack = { nav.back() }, onEdit = { nav.open(Route.edit(id)) }) }
        }
        composable(Route.NEW) { Editor(app, nav, recipeId = null) }
        trialScreens(app, nav, onOpen = { nav.open(it) }, onBack = { nav.back() })
        composable(Route.EDIT) { entry -> Editor(app, nav, entry.arguments?.getString("id").orEmpty()) }
    }
}

@Composable
private fun Editor(app: KotokotoApp, nav: NavHostController, recipeId: String?) {
    val model = viewModel<EditorViewModel>(
        factory = viewModelFactory {
            initializer { EditorViewModel(app.recipes, app.scope, createSavedStateHandle(), recipeId) }
        },
    )
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.flush() }
    LaunchedEffect(state.exit) {
        when (val exit = state.exit) {
            is Exit.Saved -> nav.navigate(Route.recipe(exit.id)) { popUpTo(Route.HOME) }
            Exit.Back -> nav.back()
            Exit.Deleted -> nav.popBackStack(Route.HOME, inclusive = false)
            null -> Unit
        }
    }
    EditorScreen(state, model)
}

/** Un double appui n'ouvre pas deux fois la page. */
private fun NavHostController.open(route: String) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navigate(route)
}

/** Un double appui sur « Retour » ne vide pas l'écran. */
private fun NavHostController.back() {
    if (previousBackStackEntry != null) popBackStack()
}
