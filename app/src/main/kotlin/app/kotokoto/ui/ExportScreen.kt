package app.kotokoto.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeFile
import app.kotokoto.data.RecipeExport
import kotlinx.coroutines.launch

private enum class Outcome { SAVED, FAILED }

/** Tout le carnet dans un fichier. [count] vaut `null` tant que le carnet n'est pas lu. */
@Composable
fun ExportScreen(count: Int?, export: RecipeExport, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val name = remember { export.notebookFileName() }
    var outcome by rememberSaveable { mutableStateOf<Outcome?>(null) }
    var explaining by remember { mutableStateOf(false) }
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(RecipeFile.MIME_TYPE)) { target ->
        // Sans fichier choisi, il ne s'est rien passé : l'écran reste tel quel.
        if (target != null) scope.launch { outcome = if (export.saveNotebook(target)) Outcome.SAVED else Outcome.FAILED }
    }
    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.export_notebook), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text(stringResource(R.string.export_text), color = Kotokoto.colors.textSecondary, fontSize = 16.sp, lineHeight = 24.sp)
                if (count != null) {
                    FileCard(name, if (count == 0) stringResource(R.string.no_recipe) else pluralStringResource(R.plurals.recipe_count, count, count))
                }
                outcome?.let { OutcomeLine(it) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.backup))
                    Text(stringResource(R.string.backup_text), color = Kotokoto.colors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }
        BottomBar {
            val save = stringResource(R.string.export_save)
            if (count == 0) {
                UnavailableButton(save, stringResource(R.string.export_unavailable), { explaining = true })
            } else {
                PrimaryButton(save, {
                    outcome = null
                    chooseFile.launch(name)
                })
                SecondaryButton(stringResource(R.string.export_send), {
                    outcome = null
                    scope.launch {
                        val chooser = export.sendNotebook()
                        if (chooser != null) context.startActivity(chooser) else outcome = Outcome.FAILED
                    }
                })
            }
        }
    }
    if (explaining) {
        Popup(stringResource(R.string.empty_title), stringResource(R.string.export_empty), { explaining = false }) {
            PrimaryButton(stringResource(R.string.understood), { explaining = false })
        }
    }
}

/** Le nom d'un fichier et ce qu'il contient. */
@Composable
fun FileCard(name: String, details: String) {
    val colors = Kotokoto.colors
    Card {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(Pastel.Peach, FieldShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_file), null, Modifier.size(22.dp), tint = Pastel.Ink)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, color = colors.text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    details,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun OutcomeLine(outcome: Outcome) {
    val colors = Kotokoto.colors
    if (outcome == Outcome.FAILED) return OutcomeFailure(stringResource(R.string.export_failed))
    OutcomeRow {
        Box(
            Modifier
                .size(24.dp)
                .background(Positive, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp), tint = Pastel.Ink)
        }
        Text(stringResource(R.string.export_saved), color = colors.text, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

@Composable
fun OutcomeFailure(text: String) {
    val colors = Kotokoto.colors
    OutcomeRow {
        Icon(painterResource(R.drawable.ic_warning), null, Modifier.size(24.dp), tint = colors.error)
        Text(text, color = colors.error, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

/** Le lecteur d'écran annonce le résultat dès qu'il s'affiche. */
@Composable
private fun OutcomeRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** En bas d'une recette : l'envoyer seule, dans un fichier que Kotokoto sait lire. */
@Composable
fun SendRecipe(recipe: Recipe, export: RecipeExport) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(stringResource(R.string.send_recipe))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                SecondaryButton(stringResource(R.string.send_text), { context.startActivity(export.sendText(recipe)) }, icon = R.drawable.ic_send)
            }
            Box(Modifier.weight(1f)) {
                SecondaryButton(stringResource(R.string.send_file), {
                    scope.launch {
                        val chooser = export.sendRecipe(recipe)
                        failed = chooser == null
                        chooser?.let(context::startActivity)
                    }
                }, icon = R.drawable.ic_file)
            }
        }
        Text(stringResource(R.string.send_help), color = Kotokoto.colors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        if (failed) OutcomeLine(Outcome.FAILED)
    }
}
