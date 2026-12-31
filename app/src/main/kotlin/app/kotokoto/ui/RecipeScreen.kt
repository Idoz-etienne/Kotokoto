package app.kotokoto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeText
import app.kotokoto.core.Servings
import app.kotokoto.data.RecipeExport

/** Lire une recette : un champ vide ne s'affiche pas, et l'écran reste allumé pour cuisiner. */
@Composable
fun RecipeScreen(recipe: Recipe, export: RecipeExport, onBack: () -> Unit, onEdit: () -> Unit) {
    val colors = Kotokoto.colors
    ScreenFrame {
        Column(
            Modifier
                .fillMaxSize()
                .keepScreenOn()
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(recipe.title, onBack, stringResource(R.string.edit), onEdit)
            if (recipe.category != null || recipe.from.isNotEmpty()) {
                Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    recipe.category?.let { CategoryTag(it) }
                    if (recipe.from.isNotEmpty()) {
                        Text(stringResource(R.string.recipe_from, recipe.from), color = colors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Facts(recipe)
                if (recipe.ingredients.isNotEmpty()) Ingredients(recipe)
                if (recipe.steps.isNotEmpty()) Steps(recipe)
                if (recipe.note.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle(stringResource(R.string.note))
                        Text(recipe.note, color = colors.textSecondary, fontSize = 16.sp, lineHeight = 24.sp)
                    }
                }
                SendRecipe(recipe, export)
            }
        }
    }
}

@Composable
private fun Facts(recipe: Recipe) {
    val colors = Kotokoto.colors
    val facts = listOfNotNull(
        recipe.servings?.let { R.string.servings to Servings.text(it, recipe.servingsMax) },
        recipe.prepMinutes?.let { R.string.prep to RecipeText.duration(it) },
        recipe.cookMinutes?.let { R.string.cook to RecipeText.duration(it) },
    )
    if (facts.isEmpty()) return
    Card {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            facts.forEach { (label, value) ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(label), color = colors.textSecondary, fontSize = 12.sp, lineHeight = 16.sp)
                    Text(value, color = colors.text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            repeat(3 - facts.size) { Box(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Ingredients(recipe: Recipe) {
    val colors = Kotokoto.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(stringResource(R.string.ingredients))
        Card {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                recipe.ingredients.forEachIndexed { index, ingredient ->
                    if (index > 0) HorizontalDivider(color = colors.chip)
                    Text(
                        RecipeText.ingredientLine(ingredient),
                        Modifier.padding(vertical = 9.dp),
                        color = colors.text,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun Steps(recipe: Recipe) {
    val colors = Kotokoto.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(stringResource(R.string.steps))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            recipe.steps.forEachIndexed { index, step ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .background(Pastel.Peach, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${index + 1}", color = Pastel.Ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(step.text, Modifier.weight(1f), color = colors.text, fontSize = 16.sp, lineHeight = 24.sp)
                }
            }
        }
    }
}
