package app.kotokoto.dictation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kotokoto.R
import app.kotokoto.ui.BottomBar
import app.kotokoto.ui.DangerButton
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.Pastel
import app.kotokoto.ui.Popup
import app.kotokoto.ui.PrimaryButton
import app.kotokoto.ui.ScreenFrame
import app.kotokoto.ui.ScreenHeader
import app.kotokoto.ui.SecondaryButton
import kotlinx.coroutines.delay

private enum class MicProblem { DENIED, BUSY }

private fun Context.micAllowed() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Commence une dictée, ou reprend celle qui est en pause. */
@Composable
fun DictateScreen(dictations: Dictations, onBack: () -> Unit, onWrite: () -> Unit, onFinished: () -> Unit) {
    val context = LocalContext.current
    val listening by dictations.listening.collectAsStateWithLifecycle()
    var seconds by remember { mutableIntStateOf(dictations.seconds()) }
    var problem by remember { mutableStateOf<MicProblem?>(null) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    // La dictée écoutait quand la personne a touché « Retour » : « Continuer » la reprend.
    var interrupted by rememberSaveable { mutableStateOf(false) }

    fun start() {
        problem = if (dictations.listen()) null else MicProblem.BUSY
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else problem = MicProblem.DENIED
    }

    fun listen() = if (context.micAllowed()) start() else permission.launch(Manifest.permission.RECORD_AUDIO)

    fun leave() {
        interrupted = listening
        dictations.pause()
        seconds = dictations.seconds()
        if (seconds > 0) {
            leaving = true
        } else {
            dictations.delete()
            onBack()
        }
    }

    // Écran verrouillé, appel décroché ou autre app : la dictée passe en pause.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { dictations.pause() }
    // Au retour des réglages du téléphone, micro autorisé : la dictée peut commencer.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (problem == MicProblem.DENIED && context.micAllowed()) problem = null
    }
    BackHandler { leave() }
    KeepScreenOn(listening)
    LaunchedEffect(listening) {
        while (listening) {
            seconds = dictations.seconds()
            delay(250)
        }
        seconds = dictations.seconds()
    }

    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.rec_title), ::leave)
            if (problem == MicProblem.DENIED) {
                MicDenied()
            } else {
                Listening(listening, seconds, problem == MicProblem.BUSY, onListen = ::listen, onPause = dictations::pause)
            }
        }
        BottomBar {
            if (problem == MicProblem.DENIED) {
                PrimaryButton(stringResource(R.string.rec_open_settings), {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                })
                SecondaryButton(stringResource(R.string.rec_write), onWrite)
            } else {
                Actions(listening, seconds, onListen = ::listen, onPause = dictations::pause) {
                    dictations.finish()
                    onFinished()
                }
            }
        }
    }

    if (leaving) {
        Popup(stringResource(R.string.leave_title), stringResource(R.string.leave_text, timer(seconds)), { leaving = false }) {
            PrimaryButton(stringResource(R.string.leave_continue), {
                leaving = false
                if (interrupted && seconds < Pcm.MAX_SECONDS) listen()
            })
            SecondaryButton(stringResource(R.string.leave_keep), {
                leaving = false
                onBack()
            })
            DangerButton(stringResource(R.string.dictation_delete)) {
                leaving = false
                dictations.delete()
                onBack()
            }
        }
    }
}

@Composable
private fun Actions(listening: Boolean, seconds: Int, onListen: () -> Unit, onPause: () -> Unit, onFinish: () -> Unit) {
    val finish = stringResource(R.string.rec_finish)
    val full = !listening && seconds >= Pcm.MAX_SECONDS
    when {
        full -> PrimaryButton(finish, onFinish)
        listening -> PrimaryButton(stringResource(R.string.rec_pause), onPause, icon = R.drawable.ic_pause)
        else -> PrimaryButton(stringResource(if (seconds == 0) R.string.rec_start else R.string.rec_resume), onListen, icon = R.drawable.ic_mic)
    }
    if (seconds > 0 && !full) SecondaryButton(finish, onFinish)
}

/** Toucher le rond fait la même chose que le bouton principal : commencer, mettre en pause ou reprendre. */
@Composable
private fun Listening(listening: Boolean, seconds: Int, busy: Boolean, onListen: () -> Unit, onPause: () -> Unit) {
    val colors = Kotokoto.colors
    val full = !listening && seconds >= Pcm.MAX_SECONDS
    Centered {
        when {
            full -> BigCircle(R.drawable.ic_clock)
            listening -> BigCircle(R.drawable.ic_mic, stringResource(R.string.rec_pause), onClick = onPause)
            seconds == 0 -> BigCircle(R.drawable.ic_mic, stringResource(R.string.rec_start), onClick = onListen)
            else -> BigCircle(R.drawable.ic_pause, stringResource(R.string.rec_resume), onClick = onListen)
        }
        BigTitle(
            when {
                listening -> R.string.rec_listening
                full -> R.string.rec_limit
                seconds == 0 -> R.string.rec_ready
                else -> R.string.rec_paused
            },
        )
        Text(
            timer(seconds),
            color = colors.text,
            style = TextStyle(fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        )
        Text(
            stringResource(if (full) R.string.rec_max_reached else R.string.rec_max),
            color = colors.textSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        Explanation(
            when {
                listening -> R.string.rec_listening_text
                busy -> R.string.rec_unavailable
                full -> R.string.rec_limit_text
                seconds == 0 -> R.string.rec_ready_text
                else -> R.string.rec_paused_text
            },
            Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun MicDenied() {
    Centered {
        BigCircle(R.drawable.ic_mic_off)
        BigTitle(R.string.rec_denied)
        Explanation(R.string.rec_denied_text)
    }
}

@Composable
fun Centered(top: Dp = 64.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = top, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** [action] dit ce que fait le rond quand on le touche. Sans action, il n'est qu'une image. */
@Composable
fun BigCircle(icon: Int, action: String? = null, size: Dp = 144.dp, onClick: () -> Unit = {}) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Pastel.Peach)
            .then(
                if (action == null) {
                    Modifier
                } else {
                    Modifier
                        .clickable(role = Role.Button, onClick = onClick)
                        .semantics { contentDescription = action }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(size * 0.42f), tint = Pastel.Ink)
    }
}

@Composable
fun BigTitle(text: Int) {
    Text(
        stringResource(text),
        Modifier.padding(top = 14.dp),
        color = Kotokoto.colors.text,
        fontSize = 20.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        // Deux lignes de même longueur, plutôt qu'un mot seul.
        style = TextStyle(lineBreak = LineBreak.Heading),
    )
}

@Composable
fun Explanation(text: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        modifier,
        color = Kotokoto.colors.textSecondary,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}
