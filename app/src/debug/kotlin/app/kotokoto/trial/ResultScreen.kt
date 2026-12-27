package app.kotokoto.trial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kotokoto.R
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.Route
import app.kotokoto.ui.Card
import app.kotokoto.ui.FieldShape
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.LabeledField
import app.kotokoto.ui.PrimaryButton
import app.kotokoto.ui.ScreenFrame
import app.kotokoto.ui.ScreenHeader
import app.kotokoto.ui.SecondaryButton
import app.kotokoto.ui.SectionTitle

@Composable
fun ResultScreen(trial: Trial, id: String, onBack: () -> Unit) {
    val dictations by trial.store.dictations.collectAsStateWithLifecycle()
    val works by trial.work.collectAsStateWithLifecycle()
    val dictation = dictations.firstOrNull { it.id == id } ?: return
    val running by trial.running.collectAsStateWithLifecycle()
    val asking by trial.asking.collectAsStateWithLifecycle()
    val keyEnding by trial.keyEnding.collectAsStateWithLifecycle()
    val idle = id !in running
    // Un onglet par chemin, puis ce que le téléphone a transcrit.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val route = Route.entries.getOrNull(tab)
    val result = route?.let { dictation.results[it] }
    val title = (result?.recipe ?: dictation.results.values.firstNotNullOfOrNull { it.recipe })?.title

    // Un traitement coupé par la fermeture de l'app reprend tout seul. Un échec attend « Réessayer ».
    LaunchedEffect(id) { if (dictation.results.values.none { it.failure != null }) trial.process(id) }

    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(title ?: stringResource(dictation.kind.title), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Segments(Route.entries.map { stringResource(it.label) } + stringResource(R.string.result_text), tab) { tab = it }
                val text = dictation.text
                // La voix part dès « Terminer » : pas de message d'échec pendant ce court instant.
                val voiceLeaving = route == Route.VOICE && result == null && !idle && keyEnding != null
                when {
                    result?.recipe != null -> key(route) { Draft(result.recipe) }
                    voiceLeaving || (route != null && (id to route) in asking) -> Waiting(
                        stringResource(if (route == Route.VOICE) R.string.result_listening else R.string.result_formatting),
                        retry = false,
                    ) {}
                    route != Route.VOICE && text == null -> Waiting(speechMessage(works[id]), retry = idle) { trial.process(id) }
                    route == null -> Card {
                        SelectionContainer {
                            Text(text.orEmpty(), Modifier.padding(16.dp), color = Kotokoto.colors.text, fontSize = 16.sp, lineHeight = 24.sp)
                        }
                    }
                    else -> Waiting(stringResource(failureText(result?.failure)), retry = idle) { trial.process(id) }
                }
                if (route != null && result?.recipe != null) {
                    key(route) {
                        ReviewForm(route, result.recipe.ingredients.size, result.review) { review ->
                            trial.review(id, route, review)
                            // L'autre chemin s'ouvre s'il attend un avis, ou s'il faut réessayer.
                            val next = Route.entries.firstOrNull {
                                it != route && dictation.results[it]?.review == null && !(it == Route.TEXT && dictation.notTranscribed)
                            }
                            if (next != null) tab = next.ordinal else onBack()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun speechMessage(work: Work?): String = when (work) {
    Work.Downloading -> stringResource(R.string.result_downloading)
    Work.NoWords -> stringResource(R.string.result_no_words)
    Work.Unsupported -> stringResource(R.string.result_speech_unsupported)
    is Work.SpeechFailed -> stringResource(R.string.result_speech_failed, work.detail)
    else -> stringResource(R.string.result_transcribing)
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

@Composable
private fun Waiting(text: String, retry: Boolean, onRetry: () -> Unit) {
    Text(text, color = Kotokoto.colors.textSecondary, fontSize = 16.sp, lineHeight = 23.sp)
    if (retry) SecondaryButton(stringResource(R.string.result_retry), onRetry)
}

@Composable
private fun Draft(recipe: DraftRecipe) {
    val colors = Kotokoto.colors
    if (recipe.ingredients.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(stringResource(R.string.ingredients))
            Card {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                    recipe.ingredients.forEachIndexed { index, ingredient ->
                        if (index > 0) HorizontalDivider(color = colors.chip)
                        Row(
                            Modifier.heightIn(min = 40.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                ingredient.name.replaceFirstChar { it.uppercaseChar() },
                                Modifier.weight(1f),
                                color = colors.text,
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                            )
                            if (ingredient.quantity == null) {
                                Text(
                                    stringResource(R.string.result_to_complete),
                                    Modifier
                                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                    color = colors.text,
                                    fontSize = 13.sp,
                                )
                            } else {
                                Text(
                                    listOfNotNull(ingredient.quantity, ingredient.unit).joinToString("\u00A0").replaceFirstChar { it.uppercaseChar() },
                                    color = colors.textSecondary,
                                    fontSize = 16.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (recipe.steps.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(stringResource(R.string.steps))
            Card {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    recipe.steps.forEachIndexed { index, step ->
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${index + 1}. ") }
                                append(step)
                            },
                            color = colors.text,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                        )
                    }
                }
            }
        }
    }
    Others(recipe)
}

/** Le reste du brouillon, pour repérer aussi une durée ou un nombre de personnes inventé. */
@Composable
private fun Others(recipe: DraftRecipe) {
    val colors = Kotokoto.colors
    val lines = listOfNotNull(
        recipe.servings?.let { stringResource(R.string.servings) to "$it" },
        recipe.prepMinutes?.let { stringResource(R.string.prep) to "$it" + stringResource(R.string.minutes_suffix) },
        recipe.cookMinutes?.let { stringResource(R.string.cook) to "$it" + stringResource(R.string.minutes_suffix) },
        recipe.note?.let { stringResource(R.string.note) to it },
    )
    if (lines.isEmpty()) return
    Card {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lines.forEach { (label, value) ->
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("$label : ") }
                        append(value)
                    },
                    color = colors.text,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                )
            }
        }
    }
}

@Composable
private fun ReviewForm(route: Route, ingredients: Int, saved: Review?, onSave: (Review) -> Unit) {
    val colors = Kotokoto.colors
    var right by rememberSaveable { mutableStateOf(saved?.rightIngredients?.toString().orEmpty()) }
    var invented by rememberSaveable { mutableStateOf(saved?.invented) }
    var lost by rememberSaveable { mutableStateOf(saved?.lost) }
    var minutes by rememberSaveable { mutableStateOf(saved?.minutes?.toString().orEmpty()) }
    var incomplete by rememberSaveable { mutableStateOf(false) }
    val number = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(stringResource(R.string.review_title, stringResource(route.label)))
        LabeledField(
            stringResource(R.string.review_right, ingredients),
            right,
            { text -> right = text.filter { it in '0'..'9' }.take(2).toIntOrNull()?.coerceAtMost(ingredients)?.toString().orEmpty() },
            keyboardOptions = number,
        )
        YesNo(R.string.review_invented, invented) { invented = it }
        YesNo(R.string.review_lost, lost) { lost = it }
        LabeledField(
            stringResource(R.string.review_time),
            minutes,
            { text -> minutes = text.filter { it in '0'..'9' }.take(2) },
            keyboardOptions = number.copy(imeAction = ImeAction.Done),
        )
        if (incomplete) Text(stringResource(R.string.review_missing), color = colors.error, fontSize = 13.sp, lineHeight = 18.sp)
        PrimaryButton(stringResource(R.string.review_save), {
            val rightValue = right.toIntOrNull()
            val minutesValue = minutes.toIntOrNull()
            val inventedValue = invented
            val lostValue = lost
            if (rightValue == null || minutesValue == null || inventedValue == null || lostValue == null) {
                incomplete = true
            } else {
                onSave(Review(rightValue, inventedValue, lostValue, minutesValue))
            }
        })
    }
}

@Composable
private fun YesNo(question: Int, answer: Boolean?, onAnswer: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(question), Modifier.weight(1f), color = Kotokoto.colors.text, fontSize = 16.sp, lineHeight = 21.sp)
        Box(Modifier.width(124.dp)) {
            Segments(
                listOf(stringResource(R.string.yes), stringResource(R.string.no)),
                when (answer) {
                    true -> 0
                    false -> 1
                    null -> -1
                },
            ) { onAnswer(it == 0) }
        }
    }
}

@Composable
private fun Segments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Kotokoto.colors.chip, FieldShape)
            .padding(2.dp),
    ) {
        labels.forEachIndexed { index, label -> Segment(label, index == selected) { onSelect(index) } }
    }
}

@Composable
private fun RowScope.Segment(label: String, on: Boolean, onClick: () -> Unit) {
    val colors = Kotokoto.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .weight(1f)
            .clip(shape)
            .background(if (on) colors.card else Color.Transparent)
            .border(1.dp, if (on) colors.textSecondary else Color.Transparent, shape)
            .selectable(on, role = Role.Tab, onClick = onClick)
            .heightIn(min = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (on) colors.text else colors.textSecondary,
            fontSize = 14.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
