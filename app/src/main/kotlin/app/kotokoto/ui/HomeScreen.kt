package app.kotokoto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeText

/** [recipes] vaut `null` tant que le carnet n'est pas lu : rien ne clignote à l'ouverture. */
@Composable
fun HomeScreen(
    recipes: List<Recipe>?,
    onOpen: (String) -> Unit,
    onWrite: () -> Unit,
    extraAction: @Composable () -> Unit = {},
) {
    ScreenFrame {
        when {
            recipes == null -> {
                HomeHeader()
                Box(Modifier.weight(1f))
            }
            recipes.isEmpty() -> {
                HomeHeader()
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { EmptyNotebook() }
            }
            else -> LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { Box(Modifier.padding(bottom = 8.dp)) { HomeHeader() } }
                items(recipes, key = { it.id }) { RecipeCard(it) { onOpen(it.id) } }
            }
        }
        BottomBar {
            PrimaryButton(stringResource(R.string.write_recipe), onWrite)
            extraAction()
        }
    }
}

@Composable
private fun RecipeCard(recipe: Recipe, onClick: () -> Unit) {
    val colors = Kotokoto.colors
    val details = listOfNotNull(
        recipe.from.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.recipe_from, it) },
        recipe.totalMinutes?.let(RecipeText::duration),
    ).joinToString(" · ")
    Card(Modifier.padding(horizontal = 20.dp), onClick) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    recipe.title,
                    Modifier.weight(1f),
                    color = colors.text,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                recipe.category?.let { CategoryTag(it) }
            }
            if (details.isNotEmpty()) {
                Text(details, color = colors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
fun HomeHeader() {
    val colors = Kotokoto.colors
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PotLogo(size = 52.dp, icon = 32.dp, shape = RoundedCornerShape(16.dp))
        Column {
            Text(
                stringResource(R.string.app_name),
                Modifier.semantics { heading() },
                color = colors.text,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(stringResource(R.string.app_subtitle), color = colors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
fun EmptyNotebook(modifier: Modifier = Modifier) {
    val colors = Kotokoto.colors
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 36.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PotLogo(size = 112.dp, icon = 64.dp, shape = CircleShape)
        Text(
            stringResource(R.string.empty_title),
            Modifier
                .padding(top = 10.dp)
                .semantics { heading() },
            color = colors.text,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.empty_text),
            color = colors.textSecondary,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PotLogo(size: Dp, icon: Dp, shape: Shape) {
    Box(
        Modifier
            .size(size)
            .background(Pastel.Peach, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_pot), contentDescription = null, Modifier.size(icon), tint = Pastel.Ink)
    }
}
