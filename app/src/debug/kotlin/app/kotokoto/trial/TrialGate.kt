package app.kotokoto.trial

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import app.kotokoto.KotokotoApp
import app.kotokoto.R
import app.kotokoto.ui.Popup
import app.kotokoto.ui.PrimaryButton
import app.kotokoto.ui.SecondaryButton
import app.kotokoto.ui.TextLink
import app.kotokoto.ui.UnavailableButton
import java.io.File
import java.time.Clock

private const val HOME = "trial"
private const val RECORD = "trial/record/{id}"
private const val KEY_TUTORIAL = "key/tutorial"
private const val RESULT = "trial/result/{id}"

/** L'essai de dictée n'existe que dans l'app de test : l'app publiée a un fichier presque vide à la place. */
@Composable
fun HomeActions(app: KotokotoApp, settings: String, onWrite: () -> Unit, onOpen: (String) -> Unit) {
    val key by Trials.of(app).keyEnding.collectAsStateWithLifecycle()
    var explaining by remember { mutableStateOf(false) }
    val dictate = stringResource(R.string.dictate)
    val write = stringResource(R.string.write_recipe)
    if (key != null) {
        PrimaryButton(dictate, { onOpen(HOME) }, icon = R.drawable.ic_mic)
        SecondaryButton(write, onWrite)
    } else {
        UnavailableButton(dictate, stringResource(R.string.dictate_unavailable), { explaining = true }, icon = R.drawable.ic_mic)
        PrimaryButton(write, onWrite)
    }
    if (explaining) {
        Popup(stringResource(R.string.dictate_needs_key), stringResource(R.string.dictate_needs_key_text), { explaining = false }) {
            PrimaryButton(stringResource(R.string.open_settings), {
                explaining = false
                onOpen(settings)
            })
            TextLink(stringResource(R.string.later), { explaining = false }, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** La clé Gemini, dans les réglages. */
@Composable
fun DictationSettings(app: KotokotoApp, onOpen: (String) -> Unit) {
    KeySettings(Trials.of(app)) { onOpen(KEY_TUTORIAL) }
}

fun NavGraphBuilder.trialScreens(app: KotokotoApp, nav: NavHostController, onOpen: (String) -> Unit, onBack: () -> Unit) {
    composable(HOME) {
        TrialHomeScreen(
            Trials.of(app),
            onBack,
            onRecord = { onOpen("trial/record/$it") },
            onResult = { onOpen("trial/result/$it") },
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
