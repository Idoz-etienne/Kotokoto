package app.kotokoto.trial

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kotokoto.R
import app.kotokoto.ui.BottomBar
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.Pastel
import app.kotokoto.ui.PrimaryButton
import app.kotokoto.ui.ScreenFrame
import app.kotokoto.ui.ScreenHeader
import app.kotokoto.ui.SecondaryButton
import kotlinx.coroutines.delay

private enum class MicProblem { DENIED, BUSY }

@Composable
fun RecordScreen(trial: Trial, id: String, onBack: () -> Unit, onFinished: (String) -> Unit) {
    val context = LocalContext.current
    val dictation = remember(id) { trial.store.get(id) }
    val listeningId by trial.listening.collectAsStateWithLifecycle()
    val listening = listeningId == id
    var seconds by remember { mutableIntStateOf(trial.seconds(id)) }
    var problem by remember { mutableStateOf<MicProblem?>(null) }
    val full = seconds >= Pcm.MAX_SECONDS

    fun start() {
        problem = if (trial.listen(id)) null else MicProblem.BUSY
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else problem = MicProblem.DENIED
    }

    fun listen() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
        if (granted == PackageManager.PERMISSION_GRANTED) start() else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun leave() {
        trial.pause()
        onBack()
    }

    // Écran verrouillé, appel décroché ou autre app : la dictée passe en pause.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { trial.pause() }
    BackHandler { leave() }
    KeepScreenOn(listening)
    LaunchedEffect(listening) {
        while (listening) {
            seconds = trial.seconds(id)
            delay(250)
        }
        seconds = trial.seconds(id)
    }

    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(dictation?.let { stringResource(it.kind.title) }.orEmpty(), ::leave)
            Listening(
                listening = listening,
                seconds = seconds,
                title = when {
                    listening -> R.string.rec_listening
                    full -> R.string.rec_limit
                    seconds == 0 -> R.string.rec_ready
                    else -> R.string.rec_paused
                },
                text = when {
                    problem == MicProblem.DENIED -> R.string.rec_permission
                    problem == MicProblem.BUSY -> R.string.rec_unavailable
                    full -> R.string.rec_limit_text
                    listening || seconds == 0 -> dictation?.kind?.tip ?: R.string.tip_plain
                    else -> R.string.rec_paused_text
                },
            )
        }
        BottomBar {
            val finish = {
                trial.finish(id)
                onFinished(id)
            }
            when {
                listening -> PrimaryButton(stringResource(R.string.rec_pause), trial::pause, icon = R.drawable.ic_pause)
                full -> PrimaryButton(stringResource(R.string.rec_finish), finish)
                else -> PrimaryButton(
                    stringResource(if (seconds == 0) R.string.rec_start else R.string.rec_resume),
                    ::listen,
                    icon = R.drawable.ic_mic,
                )
            }
            if (problem == MicProblem.DENIED) {
                SecondaryButton(stringResource(R.string.rec_open_settings), {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                })
            } else if (seconds > 0 && !full) {
                SecondaryButton(stringResource(R.string.rec_finish), finish)
            }
        }
    }
}

@Composable
private fun Listening(listening: Boolean, seconds: Int, title: Int, text: Int) {
    val colors = Kotokoto.colors
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, top = 72.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(144.dp)
                .background(Pastel.Peach, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(if (listening || seconds == 0) R.drawable.ic_mic else R.drawable.ic_pause),
                null,
                Modifier.size(60.dp),
                tint = Pastel.Ink,
            )
        }
        Text(
            stringResource(title),
            Modifier.padding(top = 18.dp),
            color = colors.text,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
            color = colors.text,
            style = TextStyle(fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        )
        Text(stringResource(R.string.rec_max), color = colors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        Text(
            stringResource(text),
            Modifier.padding(top = 14.dp),
            color = colors.textSecondary,
            fontSize = 16.sp,
            lineHeight = 23.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}
