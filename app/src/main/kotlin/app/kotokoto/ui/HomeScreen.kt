package app.kotokoto.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeText

/** [recipes] vaut `null` tant que le carnet n'est pas lu : rien ne clignote à l'ouverture. */
@Composable
fun HomeScreen(
    recipes: List<Recipe>?,
    onOpen: (String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onSettings: () -> Unit,
    message: String? = null,
    actions: @Composable () -> Unit,
) {
    // Gardé ici : le menu reste ouvert quand le carnet finit de se lire.
    val menu = remember { mutableStateOf(false) }
    ScreenFrame {
        Box(Modifier.weight(1f)) {
            Notebook(recipes, onOpen) { HomeHeader(menu, onExport, onImport, onSettings) }
            if (message != null) MessageBar(message, Modifier.align(Alignment.BottomCenter))
        }
        BottomBar { actions() }
    }
}

@Composable
private fun Notebook(recipes: List<Recipe>?, onOpen: (String) -> Unit, header: @Composable () -> Unit) {
    // Une seule branche pour le carnet pas encore lu ou vide : l'en-tête n'est pas recréé, un toucher pendant la
    // lecture n'est pas perdu.
    if (recipes.isNullOrEmpty()) {
        Column(Modifier.fillMaxSize()) {
            header()
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { if (recipes != null) EmptyNotebook() }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Box(Modifier.padding(bottom = 8.dp)) { header() } }
            items(recipes, key = { it.id }) { RecipeCard(it) { onOpen(it.id) } }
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
private fun HomeHeader(menu: MutableState<Boolean>, onExport: () -> Unit, onImport: () -> Unit, onSettings: () -> Unit) {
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
        HomeMenu(menu, onExport, onImport, onSettings)
    }
}

/** Une entrée n'apparaît ici que lorsque sa fonction existe. */
@Composable
private fun HomeMenu(menu: MutableState<Boolean>, onExport: () -> Unit, onImport: () -> Unit, onSettings: () -> Unit) {
    val colors = Kotokoto.colors
    var open by menu
    val description = stringResource(R.string.menu)
    Box {
        Box(
            Modifier
                .offset(x = 12.dp)
                .size(48.dp)
                .clip(FieldShape)
                .background(if (open) colors.chip else Color.Transparent)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_menu), null, Modifier.size(24.dp), tint = colors.text)
        }
        OpenMenu(open, { open = false }, Modifier.width(244.dp)) {
            MenuEntry(R.drawable.ic_export, stringResource(R.string.export_notebook)) {
                open = false
                onExport()
            }
            MenuEntry(R.drawable.ic_import, stringResource(R.string.import_recipes)) {
                open = false
                onImport()
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = colors.border)
            MenuEntry(R.drawable.ic_settings, stringResource(R.string.settings)) {
                open = false
                onSettings()
            }
        }
    }
}

@Composable
private fun MenuEntry(@DrawableRes icon: Int, text: String, onClick: () -> Unit) {
    val colors = Kotokoto.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = colors.textSecondary)
        Text(text, color = colors.text, fontSize = 16.sp)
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
