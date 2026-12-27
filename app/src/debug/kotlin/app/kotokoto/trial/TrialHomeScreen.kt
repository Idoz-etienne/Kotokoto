package app.kotokoto.trial

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kotokoto.R
import app.kotokoto.core.dictation.Route
import app.kotokoto.ui.BottomBar
import app.kotokoto.ui.Card
import app.kotokoto.ui.DangerButton
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.LabeledField
import app.kotokoto.ui.Pastel
import app.kotokoto.ui.PrimaryButton
import app.kotokoto.ui.ScreenFrame
import app.kotokoto.ui.ScreenHeader
import app.kotokoto.ui.SecondaryButton
import app.kotokoto.ui.SectionTitle
import app.kotokoto.ui.TextLink
import java.util.Locale

/** Une situation de l'essai et ce qu'il reste à y faire. */
private data class Line(val kind: Kind, val all: List<Dictation>, val started: Dictation?) {
    val finished = all.filter { it.finished }
    val toReview = finished.firstOrNull { !it.reviewed }
    val complete get() = finished.size >= kind.target
}

@Composable
fun TrialHomeScreen(trial: Trial, onBack: () -> Unit, onRecord: (String) -> Unit, onResult: (String) -> Unit) {
    val colors = Kotokoto.colors
    val dictations by trial.store.dictations.collectAsStateWithLifecycle()
    val lines = Kind.entries.map { kind ->
        val all = dictations.filter { it.kind == kind }
        Line(kind, all, all.firstOrNull { !it.finished && trial.seconds(it.id) > 0 })
    }
    val left = lines.sumOf { (it.kind.target - it.finished.size).coerceAtLeast(0) }

    // Une dictée ouverte mais jamais commencée est reprise, pas ajoutée.
    fun record(line: Line) =
        onRecord((line.started ?: line.all.firstOrNull { !it.finished } ?: trial.store.create(line.kind)).id)

    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.trial_title), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    if (left > 0) stringResource(R.string.trial_intro, left) else stringResource(R.string.trial_intro_done),
                    color = colors.textSecondary,
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                )
                KeyCard(trial)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(stringResource(R.string.trial_dictations))
                    Card {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            lines.forEachIndexed { index, line ->
                                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.chip)
                                KindRow(line) {
                                    when {
                                        line.started != null -> record(line)
                                        line.toReview != null -> onResult(line.toReview.id)
                                        line.complete -> onResult(line.finished.last().id)
                                        else -> record(line)
                                    }
                                }
                            }
                        }
                    }
                }
                Summaries(dictations)
                Text(stringResource(R.string.trial_privacy), color = colors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        val started = lines.firstOrNull { it.started != null }
        val next = started ?: lines.firstOrNull { !it.complete }
        if (next != null) {
            BottomBar {
                PrimaryButton(
                    stringResource(if (started != null) R.string.trial_continue else R.string.trial_start),
                    { record(next) },
                    icon = R.drawable.ic_mic,
                )
            }
        }
    }
}

@Composable
private fun KindRow(line: Line, onClick: () -> Unit) {
    val colors = Kotokoto.colors
    val done = line.complete && line.toReview == null
    val status = when {
        line.started != null -> stringResource(R.string.kind_paused)
        line.toReview != null -> stringResource(R.string.kind_to_review)
        line.kind.target > 1 -> stringResource(R.string.kind_count, line.finished.size, line.kind.target)
        done -> stringResource(R.string.kind_done)
        else -> stringResource(R.string.kind_todo)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(line.kind.title), Modifier.weight(1f), color = colors.text, fontSize = 16.sp, lineHeight = 21.sp)
        Box(
            Modifier
                .size(20.dp)
                .background(if (done) Positive else colors.chip, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(14.dp), tint = Pastel.Ink)
        }
        Text(status, color = colors.textSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun KeyCard(trial: Trial) {
    val colors = Kotokoto.colors
    val ending by trial.keyEnding.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    // Jamais gardée au-delà de l'écran : ni dans l'état de l'app, ni dans les journaux.
    var typed by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }

    fun close() {
        editing = false
        refused = false
        typed = ""
    }

    fun save() {
        if (trial.saveKey(typed)) close() else refused = true
    }

    Card {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.trial_key), color = colors.text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        ending?.let { stringResource(R.string.trial_key_saved, it) } ?: stringResource(R.string.trial_key_missing),
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
                if (!editing) {
                    TextLink(stringResource(if (ending == null) R.string.trial_key_add else R.string.trial_key_change), { editing = true })
                }
            }
            if (editing) {
                LabeledField(
                    stringResource(R.string.trial_key),
                    typed,
                    {
                        typed = it
                        refused = false
                    },
                    error = if (refused) stringResource(R.string.trial_key_invalid) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    visualTransformation = PasswordVisualTransformation(),
                )
                PrimaryButton(stringResource(R.string.save), ::save)
                SecondaryButton(stringResource(R.string.undo), ::close)
                if (ending != null) {
                    DangerButton(stringResource(R.string.trial_key_delete)) {
                        trial.deleteKey()
                        close()
                    }
                }
            }
        }
    }
}

@Composable
private fun Summaries(dictations: List<Dictation>) {
    val colors = Kotokoto.colors
    val summaries = Route.entries.mapNotNull { route -> dictations.summary(route)?.let { route to it } }
    if (summaries.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(stringResource(R.string.trial_summary))
        summaries.forEach { (route, summary) ->
            Card {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(route.label), color = colors.text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(
                            R.string.trial_summary_line,
                            decimal(summary.rightOutOfTen),
                            summary.invented,
                            summary.lost,
                            decimal(summary.minutes),
                            summary.reviews,
                        ),
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                    )
                }
            }
        }
        val missed = dictations.count { it.notTranscribed }
        if (missed > 0) {
            Text(stringResource(R.string.trial_not_transcribed, missed), color = colors.textSecondary, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}

val Route.label: Int
    get() = when (this) {
        Route.VOICE -> R.string.route_voice
        Route.TEXT -> R.string.route_text
    }

private fun decimal(value: Double) = String.format(Locale.FRANCE, "%.1f", value)

/** Vert réservé à un état réussi, jamais utilisé pour du texte. */
private val Positive = androidx.compose.ui.graphics.Color(0xFF6CC48A)

val Kind.title: Int
    get() = when (this) {
        Kind.PLAIN -> R.string.kind_plain
        Kind.NOISY -> R.string.kind_noisy
        Kind.SHORT_PAUSE -> R.string.kind_short_pause
        Kind.LONG_PAUSE -> R.string.kind_long_pause
        Kind.APP_CLOSED -> R.string.kind_app_closed
        Kind.CALL -> R.string.kind_call
    }

val Kind.tip: Int
    get() = when (this) {
        Kind.PLAIN -> R.string.tip_plain
        Kind.NOISY -> R.string.tip_noisy
        Kind.SHORT_PAUSE -> R.string.tip_short_pause
        Kind.LONG_PAUSE -> R.string.tip_long_pause
        Kind.APP_CLOSED -> R.string.tip_app_closed
        Kind.CALL -> R.string.tip_call
    }
