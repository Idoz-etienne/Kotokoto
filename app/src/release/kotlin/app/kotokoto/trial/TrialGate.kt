package app.kotokoto.trial

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import app.kotokoto.KotokotoApp

/** L'essai de dictée n'existe que dans l'app de test : ici, il n'y a rien. */
@Composable
@Suppress("UNUSED_PARAMETER")
fun TrialEntry(onOpen: (String) -> Unit) = Unit

@Composable
@Suppress("UNUSED_PARAMETER")
fun DictationSettings(app: KotokotoApp, onOpen: (String) -> Unit) = Unit

@Suppress("UNUSED_PARAMETER", "UnusedReceiverParameter")
fun NavGraphBuilder.trialScreens(app: KotokotoApp, nav: NavHostController, settings: String, onOpen: (String) -> Unit, onBack: () -> Unit) = Unit
