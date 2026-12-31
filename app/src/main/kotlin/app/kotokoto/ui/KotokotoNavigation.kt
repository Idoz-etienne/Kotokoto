package app.kotokoto.ui

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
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
import app.kotokoto.R
import app.kotokoto.dictation.DictationSettings
import app.kotokoto.dictation.HomeActions
import app.kotokoto.dictation.dictationScreens
import app.kotokoto.dictation.homeNotice
import kotlinx.coroutines.delay

/** Le nombre de recettes que l'import vient d'ajouter, annoncé sur l'accueil pendant [MESSAGE_MS]. */
private const val IMPORTED = "imported"
private const val MESSAGE_MS = 5_000L

private object Route {
    const val HOME = "home"
    const val NEW = "new"
    const val EXPORT = "export"
    const val IMPORT = "import?file={file}"
    const val SETTINGS = "settings"
    const val RECIPE = "recipe/{id}"
    const val EDIT = "edit/{id}"
    fun recipe(id: String) = "recipe/$id"
    fun import(file: Uri) = "import?file=${Uri.encode(file.toString())}"
    fun edit(id: String) = "edit/$id"
}

@Composable
fun KotokotoNavigation(app: KotokotoApp) {
    val nav = rememberNavController()
    // Lu une fois pour toutes les pages : revenir à l'accueil ne montre jamais un carnet vide.
    val recipes by remember { app.recipes.observeAll() }.collectAsStateWithLifecycle(null)
    // Une page remplace l'autre d'un coup, à l'aller comme au retour.
    NavHost(
        nav,
        startDestination = Route.HOME,
        Modifier.background(Kotokoto.colors.background),
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        // Le geste et le bouton retour d'Android ont leurs propres effets.
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { ExitTransition.None },
    ) {
        composable(Route.HOME) { entry ->
            val imported by entry.savedStateHandle.getStateFlow(IMPORTED, 0).collectAsStateWithLifecycle()
            LaunchedEffect(imported) {
                if (imported > 0) {
                    delay(MESSAGE_MS)
                    entry.savedStateHandle[IMPORTED] = 0
                }
            }
            HomeScreen(
                recipes,
                onOpen = { nav.open(Route.recipe(it)) },
                onSettings = { nav.open(Route.SETTINGS) },
                message = if (imported > 0) pluralStringResource(R.plurals.import_done, imported, imported) else null,
                notice = homeNotice(app) { nav.open(it) },
            ) {
                HomeActions(app, Route.SETTINGS, onWrite = { nav.open(Route.NEW) }, onOpen = { nav.open(it) })
            }
        }
        composable(Route.EXPORT) {
            ExportScreen(recipes?.size, app.export, onBack = { nav.back() })
        }
        composable(Route.IMPORT) {
            Import(app, onHome = { nav.home() }, onBack = { nav.back() }) { count ->
                nav.getBackStackEntry(Route.HOME).savedStateHandle[IMPORTED] = count
                nav.home()
            }
        }
        composable(Route.SETTINGS) {
            val theme by app.settings.theme.collectAsStateWithLifecycle()
            // Le choix du fichier revient juste avant que l'écran soit de nouveau actif : `open` le refuserait.
            val chooseFile = rememberFilePicker { nav.navigate(Route.import(it)) { launchSingleTop = true } }
            SettingsScreen(
                theme,
                app.settings::setTheme,
                onExport = { nav.open(Route.EXPORT) },
                onImport = chooseFile,
                onBack = { nav.back() },
            ) { DictationSettings(app) { nav.open(it) } }
        }
        composable(Route.RECIPE) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val recipe by remember(id) { app.recipes.observe(id) }.collectAsStateWithLifecycle(recipes?.find { it.id == id })
            recipe?.let { RecipeScreen(it, app.export, onBack = { nav.back() }, onEdit = { nav.open(Route.edit(id)) }) }
        }
        composable(Route.NEW) { Editor(app, nav, recipeId = null) }
        dictationScreens(app, nav, write = Route.NEW, settings = Route.SETTINGS, onBack = { nav.back() })
        composable(Route.EDIT) { entry -> Editor(app, nav, entry.arguments?.getString("id").orEmpty()) }
    }
}

@Composable
private fun Import(app: KotokotoApp, onHome: () -> Unit, onBack: () -> Unit, onDone: (Int) -> Unit) {
    val model = viewModel<ImportViewModel>(
        factory = viewModelFactory {
            initializer {
                ImportViewModel(app.importReader, app.recipes, app.scope, createSavedStateHandle()) { title, number ->
                    if (number == 1) app.getString(R.string.import_renamed, title) else app.getString(R.string.import_renamed_again, title, number)
                }
            }
        },
    )
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(state) { (state as? ImportState.Done)?.let { onDone(it.count) } }
    ImportScreen(state, onAdd = model::add, onChoose = rememberFilePicker(model::choose), onHome = onHome, onBack = onBack)
}

/** [review] : la recette vient d'une dictée, et [top] se place au-dessus du formulaire. */
@Composable
fun Editor(
    app: KotokotoApp,
    nav: NavHostController,
    recipeId: String?,
    review: RecipeReview? = null,
    top: (@Composable () -> Unit)? = null,
) {
    val model = viewModel<EditorViewModel>(
        factory = viewModelFactory {
            initializer { EditorViewModel(app.recipes, app.scope, createSavedStateHandle(), recipeId, review) }
        },
    )
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.flush() }
    LaunchedEffect(state.exit) {
        when (val exit = state.exit) {
            is Exit.Saved -> nav.navigate(Route.recipe(exit.id)) { popUpTo(Route.HOME) }
            Exit.Back -> nav.back()
            Exit.Deleted -> nav.home()
            null -> Unit
        }
    }
    EditorScreen(state, model, top)
}

/** Un double appui n'ouvre pas deux fois la page. */
private fun NavHostController.open(route: String) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navigate(route)
}

private fun NavHostController.home() {
    popBackStack(Route.HOME, inclusive = false)
}

/** Un double appui sur « Retour » ne vide pas l'écran. */
private fun NavHostController.back() {
    if (previousBackStackEntry != null) popBackStack()
}
