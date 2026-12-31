package app.kotokoto.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.DifferentRecipe
import app.kotokoto.core.ImportPlan

/** Ouvre le choix d'un fichier du téléphone. Beaucoup d'apps ne reconnaissent pas le type « .json » : tout est proposé. */
@Composable
fun rememberFilePicker(onChosen: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) onChosen(it) }
    return { launcher.launch(arrayOf("*/*")) }
}

/** Ce que le fichier ajouterait, avant de l'ajouter. */
@Composable
fun ImportScreen(state: ImportState, onAdd: () -> Unit, onChoose: () -> Unit, onHome: () -> Unit, onBack: () -> Unit) {
    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.import_recipes), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                when (state) {
                    is ImportState.Ready -> Preview(state)
                    is ImportState.Unreadable -> Unreadable(state)
                    // Lire un fichier ou quitter l'écran prend un instant : rien ne clignote.
                    ImportState.Reading, is ImportState.Done -> Unit
                }
            }
        }
        when (state) {
            is ImportState.Ready -> BottomBar {
                val count = state.plan.added.size
                if (count > 0) {
                    PrimaryButton(pluralStringResource(R.plurals.import_add, count, count), onAdd)
                } else {
                    PrimaryButton(stringResource(R.string.import_back), onHome)
                }
            }
            is ImportState.Unreadable -> BottomBar { PrimaryButton(stringResource(R.string.import_other), onChoose) }
            ImportState.Reading, is ImportState.Done -> Unit
        }
    }
}

@Composable
private fun Preview(state: ImportState.Ready) {
    val plan = state.plan
    val count = if (plan.total == 0) stringResource(R.string.no_recipe) else pluralStringResource(R.plurals.import_count, plan.total, plan.total)
    FileCard(state.fileName, count)
    when {
        plan.total == 0 -> Paragraph(stringResource(R.string.import_empty))
        plan.added.isEmpty() -> Paragraph(stringResource(R.string.import_nothing))
        else -> {
            Counts(plan)
            if (plan.different.isNotEmpty()) Different(plan.different)
        }
    }
    if (state.failed) OutcomeFailure(stringResource(R.string.import_failed))
}

/** Une ligne à zéro n'apprend rien : elle n'est pas montrée. */
@Composable
private fun Counts(plan: ImportPlan) {
    val lines = listOf(
        plan.new to pluralStringResource(R.plurals.import_new, plan.new),
        plan.known to stringResource(R.string.import_known),
        plan.different.size to pluralStringResource(R.plurals.import_different, plan.different.size),
    ).filter { it.first > 0 }
    val colors = Kotokoto.colors
    Card {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
            lines.forEachIndexed { index, (number, text) ->
                if (index > 0) HorizontalDivider(color = colors.chip)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "$number",
                        Modifier.widthIn(min = 28.dp),
                        color = colors.text,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(text, Modifier.weight(1f), color = colors.text, fontSize = 16.sp, lineHeight = 22.sp)
                }
            }
        }
    }
}

@Composable
private fun Different(recipes: List<DifferentRecipe>) {
    val colors = Kotokoto.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(pluralStringResource(R.plurals.import_different_title, recipes.size))
        recipes.forEach {
            Card {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(it.title, color = colors.text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.import_different_text, it.newTitle), color = colors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun Unreadable(state: ImportState.Unreadable) {
    FileCard(state.fileName, stringResource(if (state.tooRecent) R.string.import_too_recent else R.string.import_unknown))
    Paragraph(stringResource(if (state.tooRecent) R.string.import_too_recent_text else R.string.import_unreadable))
    Paragraph(stringResource(if (state.tooRecent) R.string.import_too_recent_hint else R.string.import_unreadable_hint))
}

@Composable
private fun Paragraph(text: String) {
    Text(text, color = Kotokoto.colors.textSecondary, fontSize = 16.sp, lineHeight = 24.sp)
}
