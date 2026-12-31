package app.kotokoto.dictation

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
import app.kotokoto.ui.DangerButton
import app.kotokoto.ui.Popup
import app.kotokoto.ui.PrimaryButton
import app.kotokoto.ui.SecondaryButton
import app.kotokoto.ui.TextLink
import app.kotokoto.ui.UnavailableButton
import java.io.File
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val INTRO = "dictation/intro"
const val DICTATE = "dictation/record"
const val DRAFT = "dictation/draft"
private const val KEY_TUTORIAL = "key/tutorial"

private val Dictation.screen get() = if (finished) DRAFT else DICTATE

/** La dictée à retrouver sur l'accueil. Une dictée vide n'en est pas une. */
@Composable
private fun keptDictation(dictations: Dictations): Dictation? {
    val dictation by dictations.current.collectAsStateWithLifecycle()
    return dictation?.takeIf { it.finished || dictations.seconds() > 0 }
}

/** La dictée n'existe que dans l'app de test : l'app publiée a un fichier presque vide à la place. */
@Composable
fun HomeActions(app: KotokotoApp, settings: String, onWrite: () -> Unit, onOpen: (String) -> Unit) {
    val dictations = AppDictations.of(app)
    val key by dictations.keyEnding.collectAsStateWithLifecycle()
    val kept = keptDictation(dictations)
    val attempt by dictations.attempt.collectAsStateWithLifecycle()
    var explaining by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    val dictate = stringResource(R.string.dictate)
    val write = stringResource(R.string.write_recipe)
    fun start() = onOpen(if (app.settings.dictationExplained) DICTATE else INTRO)

    if (key != null && attempt != null) {
        UnavailableButton(dictate, stringResource(R.string.dictate_formatting), { choosing = true }, icon = R.drawable.ic_mic)
        SecondaryButton(write, onWrite)
    } else if (key != null) {
        PrimaryButton(dictate, { if (kept != null) choosing = true else start() }, icon = R.drawable.ic_mic)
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
    if (choosing && kept != null && attempt != null) {
        Popup(
            stringResource(R.string.formatting_title),
            stringResource(
                if (attempt?.nextAt != null) R.string.attempt_text else R.string.formatting_text,
                timer(dictations.seconds()),
            ),
            { choosing = false },
        ) {
            PrimaryButton(stringResource(R.string.formatting_ok), { choosing = false })
        }
    } else if (choosing && kept != null) {
        val toReview = kept.recipe != null
        Popup(stringResource(if (toReview) R.string.review_waiting else R.string.kept_title), keptQuestion(kept), { choosing = false }) {
            PrimaryButton(stringResource(if (toReview) R.string.review_recipe else R.string.kept_open_dictation), {
                choosing = false
                onOpen(kept.screen)
            })
            SecondaryButton(stringResource(R.string.undo), { choosing = false })
            DangerButton(stringResource(R.string.kept_replace)) {
                choosing = false
                dictations.delete()
                start()
            }
        }
    }
}

/** La carte de la dictée gardée, au-dessus des recettes. */
@Composable
fun homeNotice(app: KotokotoApp, onOpen: (String) -> Unit): (@Composable () -> Unit)? {
    val dictations = AppDictations.of(app)
    val kept = keptDictation(dictations) ?: return null
    val attempt by dictations.attempt.collectAsStateWithLifecycle()
    return { KeptCard(kept, dictations, attempt) { onOpen(kept.screen) } }
}

/** La clé Gemini, dans les réglages. */
@Composable
fun DictationSettings(app: KotokotoApp, onOpen: (String) -> Unit) {
    KeySettings(AppDictations.of(app)) { onOpen(KEY_TUTORIAL) }
}

/** [write] est la page « Écrire une recette », [settings] celle des réglages. */
fun NavGraphBuilder.dictationScreens(app: KotokotoApp, nav: NavHostController, write: String, settings: String, onBack: () -> Unit) {
    composable(INTRO) {
        IntroScreen(onBack) {
            app.settings.dictationExplained = true
            nav.replace(INTRO, DICTATE)
        }
    }
    composable(DICTATE) {
        DictateScreen(
            AppDictations.of(app),
            onBack,
            onWrite = { nav.replace(DICTATE, write) },
            // Une dictée terminée ne se reprend pas : « Retour » ramène à l'accueil.
            onFinished = { nav.replace(DICTATE, DRAFT) },
        )
    }
    composable(DRAFT) { DraftScreen(app, nav, settings, onBack) }
    composable(KEY_TUTORIAL) { KeyTutorialScreen(onBack) }
}

fun NavHostController.replace(page: String, next: String) = navigate(next) {
    popUpTo(page) { inclusive = true }
    launchSingleTop = true
}

/** Une seule dictée par app ouverte. Les tests y mettent un faux micro et un faux Gemini. */
object AppDictations {
    private var current: Pair<Application, Dictations>? = null

    fun of(app: KotokotoApp): Dictations =
        current?.takeIf { it.first === app }?.second ?: Dictations(
            DictationStore(File(app.filesDir, "dictation"), Clock.systemUTC()),
            MicRecorder(app),
            SpeakerPlayer(app),
            VoicePacker(app.cacheDir)::pack,
            HttpGeminiClient(),
            HttpKeyChecker(),
            AndroidKeyVault(app),
            app.scope,
        ).also {
            set(app, it)
            // Les dictées de l'écran d'essai, disparu avec la 0.12.0.
            app.scope.launch(Dispatchers.IO) { File(app.filesDir, "trial").deleteRecursively() }
        }

    fun set(app: KotokotoApp, dictations: Dictations) {
        current = app to dictations
    }
}
