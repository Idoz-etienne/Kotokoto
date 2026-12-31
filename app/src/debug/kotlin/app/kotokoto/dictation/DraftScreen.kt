package app.kotokoto.dictation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.kotokoto.KotokotoApp
import app.kotokoto.R
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.ui.BottomBar
import app.kotokoto.ui.Card
import app.kotokoto.ui.DangerButton
import app.kotokoto.ui.Editor
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.Pastel
import app.kotokoto.ui.Popup
import app.kotokoto.ui.RecipeReview
import app.kotokoto.ui.ScreenFrame
import app.kotokoto.ui.ScreenHeader
import app.kotokoto.ui.SecondaryButton
import kotlinx.coroutines.delay

/** Après « Terminer » : l'attente, puis la recette à relire, ou ce qui a empêché de l'obtenir. */
@Composable
fun DraftScreen(app: KotokotoApp, nav: NavHostController, onBack: () -> Unit) {
    val dictations = AppDictations.of(app)
    val dictation by dictations.current.collectAsStateWithLifecycle()
    val formatting by dictations.formatting.collectAsStateWithLifecycle()
    // Gardée jusqu'au bout : enregistrer efface la dictée avant de quitter la page.
    var review by remember { mutableStateOf<RecipeReview?>(null) }
    val answered = dictation?.recipe != null
    if (review == null && answered) review = remember(dictation?.id) { dictations.review() }

    // Un traitement coupé par la fermeture de l'app reprend tout seul. Un échec attend « Réessayer ».
    LaunchedEffect(Unit) { if (dictation?.failure == null) dictations.format() }

    val toReview = review
    when {
        toReview != null -> Editor(app, nav, recipeId = null, toReview) { PlayerCard(dictations) }
        formatting -> Formatting(onBack)
        else -> Failure(dictation?.failure, dictations, onBack)
    }
}

@Composable
private fun Formatting(onBack: () -> Unit) {
    val colors = Kotokoto.colors
    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.draft_title), onBack)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp, end = 28.dp, top = 64.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CookingPot(144.dp, 4.dp)
                Text(
                    stringResource(R.string.draft_formatting),
                    Modifier
                        .padding(top = 14.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    color = colors.text,
                    fontSize = 20.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    // Deux lignes de même longueur, plutôt qu'un mot seul.
                    style = TextStyle(lineBreak = LineBreak.Heading),
                )
                Text(
                    stringResource(R.string.draft_formatting_text),
                    color = colors.textSecondary,
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        BottomBar { SecondaryButton(stringResource(R.string.draft_leave), onBack) }
    }
}

@Composable
private fun Failure(reason: FailureReason?, dictations: Dictations, onBack: () -> Unit) {
    var deleting by remember { mutableStateOf(false) }
    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.draft_title), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(stringResource(failureText(reason)), color = Kotokoto.colors.textSecondary, fontSize = 16.sp, lineHeight = 23.sp)
                SecondaryButton(stringResource(R.string.draft_retry), dictations::format)
                DangerButton(stringResource(R.string.dictation_delete)) { deleting = true }
            }
        }
    }
    if (deleting) {
        Popup(stringResource(R.string.draft_delete_title), stringResource(R.string.draft_delete_text), { deleting = false }) {
            SecondaryButton(stringResource(R.string.draft_keep), { deleting = false })
            DangerButton(stringResource(R.string.dictation_delete)) {
                deleting = false
                dictations.delete()
                onBack()
            }
        }
    }
}

/** La dictée à réécouter pendant la relecture. */
@Composable
private fun PlayerCard(dictations: Dictations) {
    val colors = Kotokoto.colors
    val playing by dictations.playing.collectAsStateWithLifecycle()
    val total = remember { dictations.seconds() }
    var heard by remember { mutableIntStateOf(dictations.heardSeconds()) }
    LaunchedEffect(playing) {
        while (playing) {
            heard = dictations.heardSeconds()
            delay(250)
        }
        heard = dictations.heardSeconds()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { dictations.stopPlaying() }
    DisposableEffect(Unit) { onDispose { dictations.stopPlaying() } }

    val started = playing || heard > 0
    val action = stringResource(if (playing) R.string.rec_pause else R.string.draft_listen)
    Card {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Pastel.Peach)
                    .clickable(role = Role.Button, onClick = if (playing) dictations::stopPlaying else dictations::play)
                    .semantics { contentDescription = action },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play), null, Modifier.size(22.dp), tint = Pastel.Ink)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.draft_title),
                    color = colors.text,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (started) stringResource(R.string.draft_heard, timer(heard), timer(total)) else stringResource(R.string.draft_length, timer(total)),
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                if (started) {
                    Box(
                        Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(colors.chip, CircleShape),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((heard.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f))
                                .height(4.dp)
                                .background(colors.text, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

private fun failureText(reason: FailureReason?): Int = when (reason) {
    null -> R.string.fail_no_key
    FailureReason.KEY_REFUSED -> R.string.fail_key
    FailureReason.DAILY_LIMIT -> R.string.fail_daily_limit
    FailureReason.BUSY -> R.string.fail_busy
    FailureReason.NO_NETWORK -> R.string.fail_network
    FailureReason.DECLINED -> R.string.fail_declined
    FailureReason.NO_RECIPE -> R.string.fail_no_recipe
    FailureReason.UNREADABLE -> R.string.fail_unreadable
    FailureReason.OTHER -> R.string.fail_other
}
