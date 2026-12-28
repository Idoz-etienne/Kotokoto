package app.kotokoto.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.Category
import app.kotokoto.core.Ingredient
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeText
import app.kotokoto.core.Step
import app.kotokoto.core.Units

@Composable
fun EditorScreen(state: EditorState, model: EditorViewModel) {
    BackHandler { model.back() }
    val scroll = rememberScrollState()
    LaunchedEffect(state.titleMissing) { if (state.titleMissing && state.isNew) scroll.animateScrollTo(0) }

    ScreenFrame {
        Box(Modifier.weight(1f)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll),
            ) {
                ScreenHeader(stringResource(if (state.isNew) R.string.new_recipe else R.string.edit_recipe), model::back)
                if (!state.loading) Form(state, model)
            }
            if (state.canUndo) {
                UndoBar(
                    model::undo,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                )
            }
        }
        if (state.isNew) BottomBar { PrimaryButton(stringResource(R.string.save), model::save) }
    }

    when (state.asking) {
        Question.QUIT -> QuitQuestion(state.recipe, model)
        Question.DELETE -> DeleteQuestion(state.recipe.cleaned(), model)
        null -> Unit
    }
}

@Composable
private fun Form(state: EditorState, model: EditorViewModel) {
    val recipe = state.recipe
    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = if (state.isNew) 24.dp else 100.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        LabeledField(
            stringResource(R.string.title),
            recipe.title,
            { value -> model.edit { it.copy(title = value) } },
            placeholder = stringResource(R.string.title_hint),
            error = if (state.titleMissing) {
                stringResource(if (state.isNew) R.string.title_missing else R.string.title_missing_edit)
            } else {
                null
            },
            keyboardOptions = sentences,
        )
        LabeledField(
            stringResource(R.string.from),
            recipe.from,
            { value -> model.edit { it.copy(from = value) } },
            placeholder = stringResource(R.string.from_hint),
            keyboardOptions = sentences.copy(capitalization = KeyboardCapitalization.Words),
        )
        Categories(recipe.category) { value -> model.edit { it.copy(category = value) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberField(R.string.servings, recipe.servings, Modifier.weight(1f)) { v -> model.edit { it.copy(servings = v) } }
            NumberField(R.string.prep, recipe.prepMinutes, Modifier.weight(1f), minutes = true) { v ->
                model.edit { it.copy(prepMinutes = v) }
            }
            NumberField(R.string.cook, recipe.cookMinutes, Modifier.weight(1f), minutes = true) { v ->
                model.edit { it.copy(cookMinutes = v) }
            }
        }
        IngredientsSection(state, model)
        StepsSection(recipe, state.openItem, model)
        LabeledField(
            stringResource(R.string.note),
            recipe.note,
            { value -> model.edit { it.copy(note = value) } },
            placeholder = stringResource(R.string.note_hint),
            singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        if (!state.isNew) DangerButton(stringResource(R.string.delete_recipe), model::askDelete)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Categories(selected: Category?, onSelect: (Category?) -> Unit) {
    val colors = Kotokoto.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.category), color = colors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Category.entries.forEach { category ->
                val on = category == selected
                val content = if (on) Pastel.Ink else colors.text
                Row(
                    Modifier
                        .clip(FieldShape)
                        .background(if (on) Pastel.of(category) else colors.chip)
                        .border(2.dp, if (on) colors.text else Color.Transparent, FieldShape)
                        .toggleable(on, role = Role.Checkbox) { onSelect(if (it) category else null) }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (on) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp), tint = content)
                    Text(
                        categoryName(category),
                        color = content,
                        fontSize = 14.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberField(label: Int, value: Int?, modifier: Modifier, minutes: Boolean = false, onChange: (Int?) -> Unit) {
    val suffix = stringResource(R.string.minutes_suffix)
    LabeledField(
        stringResource(label),
        value?.toString().orEmpty(),
        { text -> onChange(text.filter { it in '0'..'9' }.take(MAX_DIGITS).toIntOrNull()) },
        modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        visualTransformation = if (minutes) remember(suffix) { Suffix(suffix) } else VisualTransformation.None,
    )
}

/** Affiche « min » après le nombre, sans l'ajouter à la valeur. */
private class Suffix(private val suffix: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (text.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val length = text.length
        return TransformedText(
            text + AnnotatedString(suffix),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = offset
                override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(length)
            },
        )
    }
}

@Composable
private fun IngredientsSection(state: EditorState, model: EditorViewModel) {
    val recipe = state.recipe
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.ingredients))
        if (recipe.ingredients.isNotEmpty()) {
            Card {
                Box(Modifier.padding(vertical = 4.dp)) {
                    ReorderableColumn(recipe.ingredients, { it.id }, model::moveIngredient) { _, ingredient, handle ->
                        if (ingredient.id == state.openItem) {
                            IngredientEditor(ingredient, state, model)
                        } else {
                            val line = RecipeText.ingredientLine(ingredient)
                            ItemRow(
                                AnnotatedString(line),
                                line.ifEmpty { stringResource(R.string.ingredient) },
                                handle,
                                onOpen = { model.open(ingredient.id) },
                                onRemove = { model.removeIngredient(ingredient.id) },
                            )
                        }
                    }
                }
            }
        }
        TextLink(stringResource(R.string.add_ingredient), model::addIngredient, icon = R.drawable.ic_plus)
    }
}

@Composable
private fun StepsSection(recipe: Recipe, openItem: String?, model: EditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.steps))
        if (recipe.steps.isNotEmpty()) {
            Card {
                Box(Modifier.padding(vertical = 4.dp)) {
                    ReorderableColumn(recipe.steps, { it.id }, model::moveStep) { index, step, handle ->
                        val name = stringResource(R.string.step_number, index + 1)
                        if (step.id == openItem) {
                            StepEditor(name, step, model::change) { model.open(null) }
                        } else {
                            ItemRow(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${index + 1}. ") }
                                    append(step.text)
                                },
                                name,
                                handle,
                                onOpen = { model.open(step.id) },
                                onRemove = { model.removeStep(step.id) },
                            )
                        }
                    }
                }
            }
        }
        TextLink(stringResource(R.string.add_step), model::addStep, icon = R.drawable.ic_plus)
    }
}

@Composable
private fun ItemRow(text: AnnotatedString, name: String, handle: Modifier, onOpen: () -> Unit, onRemove: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Kotokoto.colors.card),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(R.drawable.ic_grip, stringResource(R.string.move_item, name), handle)
        Box(
            Modifier
                .weight(1f)
                .clickable(role = Role.Button, onClick = onOpen)
                .heightIn(min = 48.dp)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(text, color = Kotokoto.colors.text, fontSize = 16.sp, lineHeight = 22.sp)
        }
        IconAction(R.drawable.ic_close, stringResource(R.string.remove_item, name), onClick = onRemove)
    }
}

@Composable
private fun EditorBlock(content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp)
            .background(Kotokoto.colors.chip, FieldShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun IngredientEditor(ingredient: Ingredient, state: EditorState, model: EditorViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(ingredient.id) { focus.requestFocus() }
    val suggestions = state.units.forIngredient(ingredient.name, ingredient.unit)
    var writesUnit by rememberSaveable(ingredient.id) {
        mutableStateOf(ingredient.unit !in Units.all && ingredient.unit !in suggestions)
    }
    EditorBlock {
        LabeledField(
            stringResource(R.string.ingredient),
            ingredient.name,
            { model.change(ingredient.copy(name = it)) },
            fieldModifier = Modifier.focusRequester(focus),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledField(
                stringResource(R.string.quantity),
                ingredient.quantity,
                { model.change(ingredient.copy(quantity = it)) },
                Modifier.width(92.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            UnitField(
                unit = ingredient.unit,
                writesUnit = writesUnit,
                suggestions = suggestions,
                suggested = ingredient.id in state.suggestedUnits && ingredient.unit.isNotEmpty(),
                onChoose = {
                    writesUnit = false
                    model.chooseUnit(ingredient, it)
                },
                onOther = {
                    if (!writesUnit) model.chooseUnit(ingredient, Units.NONE)
                    writesUnit = true
                },
                modifier = Modifier.weight(1f),
            )
        }
        if (writesUnit) {
            LabeledField(
                stringResource(R.string.unit_yours),
                ingredient.unit,
                { model.chooseUnit(ingredient, it) },
                placeholder = stringResource(R.string.unit_yours_hint),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { model.open(null) }),
            )
            if (ingredient.name.isNotBlank()) {
                FieldNote(stringResource(R.string.unit_yours_note, ingredient.name.trim()))
            }
        }
    }
}

@Composable
private fun StepEditor(name: String, step: Step, onChange: (Step) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(step.id) { focus.requestFocus() }
    EditorBlock {
        LabeledField(
            name,
            step.text,
            { onChange(step.copy(text = it)) },
            fieldModifier = Modifier.focusRequester(focus),
            singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
    }
}

@Composable
private fun UndoBar(onUndo: () -> Unit, modifier: Modifier) {
    val colors = Kotokoto.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.button, RoundedCornerShape(14.dp))
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 18.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.change_saved), Modifier.weight(1f), color = colors.onButton, fontSize = 14.sp, lineHeight = 20.sp)
        TextLink(stringResource(R.string.undo), onUndo, color = colors.onButton, underline = true)
    }
}

@Composable
private fun QuitQuestion(recipe: Recipe, model: EditorViewModel) {
    Popup(
        stringResource(R.string.quit_title),
        if (recipe.hasTitle) stringResource(R.string.quit_text, recipe.title.trim()) else stringResource(R.string.quit_text_untitled),
        model::closeQuestion,
    ) {
        PrimaryButton(stringResource(R.string.save), model::save)
        SecondaryButton(stringResource(R.string.quit_continue), model::closeQuestion)
        DangerButton(stringResource(R.string.quit_discard), model::discard)
    }
}

@Composable
private fun DeleteQuestion(recipe: Recipe, model: EditorViewModel) {
    val parts = listOfNotNull(
        recipe.ingredients.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.delete_ingredients, it, it) },
        recipe.steps.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.delete_steps, it, it) },
    )
    val what = when (parts.size) {
        0 -> stringResource(R.string.delete_what_recipe)
        1 -> stringResource(R.string.delete_what_one, parts[0])
        else -> stringResource(R.string.delete_what_two, parts[0], parts[1])
    }
    Popup(
        stringResource(R.string.delete_title, recipe.title),
        stringResource(R.string.delete_text, what),
        model::closeQuestion,
    ) {
        SecondaryButton(stringResource(R.string.delete_keep), model::closeQuestion)
        DangerButton(stringResource(R.string.delete_confirm), model::delete)
    }
}

private const val MAX_DIGITS = 4
