package app.kotokoto.dictation

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kotokoto.R
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.ui.Card
import app.kotokoto.ui.DangerButton
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.Popup
import app.kotokoto.ui.ScreenFrame
import app.kotokoto.ui.ScreenHeader
import app.kotokoto.ui.SecondaryButton
import app.kotokoto.ui.SectionTitle

/** Ce que Gemini a tiré de la dictée, à lire seulement : la relecture et l'enregistrement viendront à la place. */
@Composable
fun DraftScreen(dictations: Dictations, onBack: () -> Unit) {
    val dictation by dictations.current.collectAsStateWithLifecycle()
    val formatting by dictations.formatting.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf(false) }
    val recipe = dictation?.recipe

    // Un traitement coupé par la fermeture de l'app reprend tout seul. Un échec attend « Réessayer ».
    LaunchedEffect(Unit) { if (dictation?.failure == null) dictations.format() }

    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(recipe?.title ?: stringResource(R.string.draft_title), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                when {
                    recipe != null -> {
                        Message(stringResource(R.string.draft_read_only))
                        Draft(recipe)
                    }
                    formatting -> Message(stringResource(R.string.draft_formatting))
                    else -> {
                        Message(stringResource(failureText(dictation?.failure)))
                        SecondaryButton(stringResource(R.string.draft_retry), dictations::format)
                    }
                }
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
private fun Message(text: String) {
    Text(text, color = Kotokoto.colors.textSecondary, fontSize = 16.sp, lineHeight = 23.sp)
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
                                    stringResource(R.string.draft_to_complete),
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
