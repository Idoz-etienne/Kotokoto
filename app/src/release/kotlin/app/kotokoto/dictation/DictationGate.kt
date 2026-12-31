package app.kotokoto.dictation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import app.kotokoto.KotokotoApp
import app.kotokoto.R
import app.kotokoto.ui.PrimaryButton

/** La dictée n'existe que dans l'app de test : ici, il n'y a que « Écrire une recette ». */
@Composable
@Suppress("UNUSED_PARAMETER")
fun HomeActions(app: KotokotoApp, settings: String, onWrite: () -> Unit, onOpen: (String) -> Unit) {
    PrimaryButton(stringResource(R.string.write_recipe), onWrite)
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun homeNotice(app: KotokotoApp, onOpen: (String) -> Unit): (@Composable () -> Unit)? = null

@Composable
@Suppress("UNUSED_PARAMETER")
fun DictationSettings(app: KotokotoApp, onOpen: (String) -> Unit) = Unit

@Suppress("UNUSED_PARAMETER", "UnusedReceiverParameter")
fun NavGraphBuilder.dictationScreens(app: KotokotoApp, nav: NavHostController, write: String, settings: String, onBack: () -> Unit) = Unit
