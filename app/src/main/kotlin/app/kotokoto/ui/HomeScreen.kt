package app.kotokoto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.Category
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeSearch
import app.kotokoto.core.RecipeText

private const val HEADER = "header"
private const val SEARCH = "search"
private const val NOTICE = "notice"
private const val CATEGORIES = "categories"
private const val NOTHING = "nothing"

/** [recipes] vaut `null` tant que le carnet n'est pas lu : rien ne clignote à l'ouverture. [notice] se place au-dessus des recettes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    recipes: List<Recipe>?,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
    message: String? = null,
    notice: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }
    val clear = {
        query = ""
        category = null
    }
    // Les recettes importées ne restent pas cachées par une ancienne recherche.
    LaunchedEffect(message) { if (message != null) clear() }
    ScreenFrame {
        Box(Modifier.weight(1f)) {
            // Une seule branche pour le carnet pas encore lu ou vide : l'en-tête n'est pas recréé, un toucher pendant la
            // lecture n'est pas perdu.
            if (recipes.isNullOrEmpty()) {
                Column(Modifier.fillMaxSize()) {
                    HomeHeader(onSettings)
                    if (notice != null && recipes != null) Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) { notice() }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { if (recipes != null) EmptyNotebook() }
                }
            } else {
                Notebook(recipes, query, { query = it }, category, { category = it }, clear, notice, onOpen) { HomeHeader(onSettings) }
            }
            if (message != null) MessageBar(message, Modifier.align(Alignment.BottomCenter))
        }
        // Avec le clavier ouvert, la place va aux recettes trouvées.
        if (!WindowInsets.isImeVisible) BottomBar { actions() }
    }
}

@Composable
private fun Notebook(
    recipes: List<Recipe>,
    query: String,
    onQuery: (String) -> Unit,
    category: Category?,
    onCategory: (Category?) -> Unit,
    onClear: () -> Unit,
    notice: (@Composable () -> Unit)?,
    onOpen: (String) -> Unit,
    header: @Composable () -> Unit,
) {
    val categories = remember(recipes) { RecipeSearch.categories(recipes) }
    // La dernière recette d'une catégorie peut avoir disparu : le filtre ne cache alors plus rien.
    val kept = category?.takeIf { it in categories }
    val found = remember(recipes, query, kept) { RecipeSearch.find(recipes, query, kept) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(HEADER) { Box(Modifier.padding(bottom = 8.dp)) { header() } }
        item(SEARCH) { SearchField(query, onQuery, Modifier.padding(horizontal = 20.dp)) }
        if (notice != null) item(NOTICE) { Box(Modifier.padding(horizontal = 20.dp)) { notice() } }
        if (categories.isNotEmpty()) item(CATEGORIES) { CategoryFilter(categories, kept, onCategory) }
        if (found.isEmpty()) item(NOTHING) { NothingFound(query, onClear) }
        items(found, key = { it.recipe.id }) { RecipeCard(it.recipe, it.with) { onOpen(it.recipe.id) } }
    }
}

@Composable
private fun RecipeCard(recipe: Recipe, with: List<String>, onClick: () -> Unit) {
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
            if (with.isNotEmpty()) {
                Text(stringResource(R.string.search_with, with.joinToString(", ")), color = colors.text, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
private fun HomeHeader(onSettings: () -> Unit) {
    val colors = Kotokoto.colors
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PotLogo(size = 52.dp, icon = 32.dp, shape = RoundedCornerShape(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                Modifier.semantics { heading() },
                color = colors.text,
                style = NameStyle,
            )
            Text(stringResource(R.string.app_subtitle), color = colors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
        val settings = stringResource(R.string.settings)
        Box(
            Modifier
                .offset(x = 12.dp)
                .size(48.dp)
                .clip(FieldShape)
                .clickable(role = Role.Button, onClick = onSettings)
                .semantics { contentDescription = settings },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_settings), null, Modifier.size(24.dp), tint = colors.text)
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
