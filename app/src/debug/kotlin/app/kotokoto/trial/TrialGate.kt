package app.kotokoto.trial

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import app.kotokoto.KotokotoApp
import app.kotokoto.R
import app.kotokoto.ui.SecondaryButton
import java.io.File
import java.time.Clock

private const val HOME = "trial"
private const val RECORD = "trial/record/{id}"
private const val KEY_TUTORIAL = "key/tutorial"
private const val RESULT = "trial/result/{id}"

/** L'essai de dictée n'existe que dans l'app de test : l'app publiée a un fichier vide à la place. */
@Composable
fun TrialEntry(onOpen: (String) -> Unit) {
    SecondaryButton(stringResource(R.string.trial_title), { onOpen(HOME) }, icon = R.drawable.ic_mic)
}

/** La clé Gemini, dans les réglages. */
@Composable
fun DictationSettings(app: KotokotoApp, onOpen: (String) -> Unit) {
    KeySettings(Trials.of(app)) { onOpen(KEY_TUTORIAL) }
}

fun NavGraphBuilder.trialScreens(app: KotokotoApp, nav: NavHostController, settings: String, onOpen: (String) -> Unit, onBack: () -> Unit) {
    composable(HOME) {
        TrialHomeScreen(
            Trials.of(app),
            onBack,
            onRecord = { onOpen("trial/record/$it") },
            onResult = { onOpen("trial/result/$it") },
            onKey = { onOpen(settings) },
        )
    }
    composable(KEY_TUTORIAL) { KeyTutorialScreen(onBack) }
    composable(RECORD) { entry ->
        RecordScreen(Trials.of(app), entry.arguments?.getString("id").orEmpty(), onBack) {
            // Une dictée terminée ne se rouvre pas : « Retour » ramène à la liste.
            nav.navigate("trial/result/$it") { popUpTo(HOME) }
        }
    }
    composable(RESULT) { entry -> ResultScreen(Trials.of(app), entry.arguments?.getString("id").orEmpty(), onBack) }
}

/** Un seul essai par app ouverte. Les tests y mettent un faux micro et un faux Gemini. */
object Trials {
    private var current: Pair<Application, Trial>? = null

    fun of(app: KotokotoApp): Trial =
        current?.takeIf { it.first === app }?.second ?: Trial(
            TrialStore(File(app.filesDir, "trial"), Clock.systemUTC()),
            MicRecorder(app),
            MlKitTranscriber(),
            VoicePacker(app.cacheDir)::pack,
            HttpGeminiClient(),
            HttpKeyChecker(),
            AndroidKeyVault(app),
            app.scope,
        ).also { set(app, it) }

    fun set(app: KotokotoApp, trial: Trial) {
        current = app to trial
    }
}
