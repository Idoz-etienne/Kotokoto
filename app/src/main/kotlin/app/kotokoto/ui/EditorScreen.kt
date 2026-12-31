package app.kotokoto.ui

import android.text.InputType
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import app.kotokoto.core.Servings
import app.kotokoto.core.Step
import app.kotokoto.core.Units
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** [top] se place au-dessus du formulaire. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(state: EditorState, model: EditorViewModel, top: (@Composable () -> Unit)? = null) {
    BackHandler { model.back() }
    val scroll = rememberScrollState()
    LaunchedEffect(state.titleMissing) { if (state.titleMissing && state.isNew) scroll.animateScrollTo(0) }

    // Clavier ouvert : tout l'espace va à la saisie, et rien ne la recouvre.
    val typing = WindowInsets.isImeVisible
    val focus = LocalFocusManager.current
    var wasTyping by remember { mutableStateOf(false) }
    LaunchedEffect(typing) {
        // Ranger le clavier termine la saisie.
        if (wasTyping && !typing) {
            // D'une ligne à la suivante, le clavier peut disparaître un instant.
            delay(KEYBOARD_CLOSED_MS)
            focus.clearFocus()
        }
        wasTyping = typing
    }
    val undo: @Composable (Modifier) -> Unit = { modifier ->
        MessageBar(stringResource(R.string.change_saved), modifier) {
            TextLink(stringResource(R.string.undo), model::undo, color = Kotokoto.colors.onButton, underline = true)
        }
    }

    ScreenFrame(onTapAside = model::closeItem) {
        Box(Modifier.weight(1f)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll),
            ) {
                val title = when {
                    state.isReview -> R.string.review_recipe
                    state.isNew -> R.string.new_recipe
                    else -> R.string.edit_recipe
                }
                ScreenHeader(stringResource(title), model::back)
                if (!state.loading) Form(state, model, scroll, top)
            }
            if (state.canUndo && !typing) undo(Modifier.align(Alignment.BottomCenter))
        }
        if (state.canUndo && typing) undo(Modifier.padding(top = 8.dp))
        if (state.isNew && !typing) BottomBar { PrimaryButton(stringResource(R.string.save), model::save) }
    }

    when (state.asking) {
        Question.QUIT -> QuitQuestion(state, model)
        Question.DELETE -> DeleteQuestion(state.recipe.cleaned(), model)
        null -> Unit
    }
}

@Composable
private fun Form(state: EditorState, model: EditorViewModel, scroll: ScrollState, top: (@Composable () -> Unit)?) {
    val recipe = state.recipe
    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = if (state.isNew) 24.dp else 100.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        top?.invoke()
        val missing = recipe.ingredients.count(state::isMissing)
        if (missing > 0) MissingNotice(missing)
        LabeledField(
            stringResource(R.string.title),
            recipe.title,
            { value -> model.edit(typed = true) { it.copy(title = value) } },
            onEnter = model::closeItem,
            onLeave = model::flush,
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
            { value -> model.edit(typed = true) { it.copy(from = value) } },
            onEnter = model::closeItem,
            onLeave = model::flush,
            placeholder = stringResource(R.string.from_hint),
            keyboardOptions = sentences.copy(capitalization = KeyboardCapitalization.Words),
        )
        Categories(recipe.category) { value ->
            model.closeItem()
            model.edit { it.copy(category = value) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ServingsField(recipe, model, Modifier.weight(1f))
            NumberField(R.string.prep, recipe.prepMinutes, model, Modifier.weight(1f), minutes = true) { v ->
                model.edit(typed = true) { it.copy(prepMinutes = v) }
            }
            NumberField(R.string.cook, recipe.cookMinutes, model, Modifier.weight(1f), minutes = true) { v ->
                model.edit(typed = true) { it.copy(cookMinutes = v) }
            }
        }
        IngredientsSection(state, model, scroll)
        StepsSection(recipe, state.openItem, model, scroll)
        LabeledField(
            stringResource(R.string.note),
            recipe.note,
            { value -> model.edit(typed = true) { it.copy(note = value) } },
            onEnter = model::closeItem,
            onLeave = model::flush,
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
                CategoryChoice(category, category == selected) { onSelect(if (it) category else null) }
            }
        }
    }
}

/** « 6 » ou « 6-8 », avec le clavier numérique. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ServingsField(recipe: Recipe, model: EditorViewModel, modifier: Modifier) {
    val range = recipe.servings to recipe.servingsMax
    val clean = Servings.text(recipe.servings, recipe.servingsMax)
    // « 6- » reste affiché le temps d'écrire la suite.
    var typed by rememberSaveable { mutableStateOf(clean) }
    // Le clavier « nombre signé » d'Android a une touche tiret. Compose ne le propose pas.
    InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod { info ->
                request.createInputConnection(info).also { info.inputType = info.inputType or InputType.TYPE_NUMBER_FLAG_SIGNED }
            }
        },
    ) {
        LabeledField(
            stringResource(R.string.servings),
            if (Servings.range(typed) == range) typed else clean,
            { text ->
                typed = Servings.typed(text)
                val (min, max) = Servings.range(typed)
                model.edit(typed = true) { it.copy(servings = min, servingsMax = max) }
            },
            modifier,
            onEnter = model::closeItem,
            onLeave = {
                typed = clean
                model.flush()
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        )
    }
}

@Composable
private fun NumberField(
    label: Int,
    value: Int?,
    model: EditorViewModel,
    modifier: Modifier,
    minutes: Boolean = false,
    onChange: (Int?) -> Unit,
) {
    val suffix = stringResource(R.string.minutes_suffix)
    LabeledField(
        stringResource(label),
        value?.toString().orEmpty(),
        { text -> onChange(text.filter { it in '0'..'9' }.take(MAX_DIGITS).toIntOrNull()) },
        modifier,
        onEnter = model::closeItem,
        onLeave = model::flush,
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
private fun IngredientsSection(state: EditorState, model: EditorViewModel, scroll: ScrollState) {
    var linkHeight by remember { mutableIntStateOf(0) }
    val recipe = state.recipe
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.ingredients))
        if (recipe.ingredients.isNotEmpty()) {
            Card {
                Box(Modifier.padding(vertical = 4.dp)) {
                    ReorderableColumn(recipe.ingredients, { it.id }, model::moveIngredient) { index, ingredient, handle ->
                        if (ingredient.id == state.openItem) {
                            IngredientEditor(ingredient, state, model, scroll, if (index == recipe.ingredients.lastIndex) linkHeight else 0)
                        } else {
                            val line = RecipeText.ingredientLine(ingredient)
                            ItemRow(
                                AnnotatedString(line),
                                line.ifEmpty { stringResource(R.string.ingredient) },
                                handle,
                                toComplete = state.isMissing(ingredient),
                                onOpen = { model.open(ingredient.id) },
                                onRemove = { model.removeIngredient(ingredient.id) },
                            )
                        }
                    }
                }
            }
        }
        TextLink(
            stringResource(R.string.add_ingredient),
            model::addIngredient,
            Modifier
                .align(Alignment.End)
                .onSizeChanged { linkHeight = it.height },
            icon = R.drawable.ic_plus,
        )
    }
}

@Composable
private fun StepsSection(recipe: Recipe, openItem: String?, model: EditorViewModel, scroll: ScrollState) {
    var linkHeight by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.steps))
        if (recipe.steps.isNotEmpty()) {
            Card {
                Box(Modifier.padding(vertical = 4.dp)) {
                    ReorderableColumn(recipe.steps, { it.id }, model::moveStep) { index, step, handle ->
                        val name = stringResource(R.string.step_number, index + 1)
                        if (step.id == openItem) {
                            val link = if (index == recipe.steps.lastIndex) linkHeight else 0
                            StepEditor(name, step, scroll, link, model::change, model::flush, model::addStep)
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
        TextLink(
            stringResource(R.string.add_step),
            model::addStep,
            Modifier
                .align(Alignment.End)
                .onSizeChanged { linkHeight = it.height },
            icon = R.drawable.ic_plus,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemRow(
    text: AnnotatedString,
    name: String,
    handle: Modifier,
    toComplete: Boolean = false,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = Kotokoto.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.card),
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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text, color = colors.text, fontSize = 16.sp, lineHeight = 22.sp)
                if (toComplete) {
                    Text(
                        stringResource(R.string.to_complete),
                        Modifier
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 2.dp),
                        color = colors.text,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
        IconAction(R.drawable.ic_close, stringResource(R.string.remove_item, name), onClick = onRemove)
    }
}

/** Le bloc en cours de saisie. Il remonte en entier au-dessus du clavier, avec le lien d'ajout, haut de [link] pixels, s'il le suit. */
@Composable
private fun EditorBlock(scroll: ScrollState, link: Int, content: @Composable () -> Unit) {
    // La marge de la carte, puis l'espace avant le lien.
    val gap = with(LocalDensity.current) { 12.dp.roundToPx() }
    val below = if (link > 0) link + gap else 0
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    var height by remember { mutableIntStateOf(0) }
    LaunchedEffect(scroll, below) {
        var before = Triple(false, 0, 0)
        // Un défilement interrompu par un nouveau changement de place reste à faire.
        var pending = false
        snapshotFlow { Triple(focused, height, scroll.viewportSize) }.collectLatest { now ->
            val (hadFocus, oldHeight, oldRoom) = before
            before = now
            val (hasFocus, newHeight, room) = now
            // Un clavier qui se ferme ne fait pas bouger la page. Un texte plus grand que la place suit son curseur.
            pending = hasFocus && (pending || !hadFocus || newHeight != oldHeight || room < oldRoom)
            if (pending && newHeight in 1..room) {
                val shown = if (newHeight + below <= room) newHeight + below else newHeight
                requester.bringIntoView(Rect(0f, 0f, 1f, shown.toFloat()))
                pending = false
            }
        }
    }
    Column(
        Modifier
            .bringIntoViewRequester(requester)
            .onFocusChanged { focused = it.hasFocus }
            .onSizeChanged { height = it.height }
            // Toucher le bloc entre deux champs, c'est rester dedans.
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp)
            .background(Kotokoto.colors.chip, FieldShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun IngredientEditor(ingredient: Ingredient, state: EditorState, model: EditorViewModel, scroll: ScrollState, link: Int) {
    val focus = remember { FocusRequester() }
    // Une quantité à compléter s'écrit tout de suite.
    val fromQuantity = remember(ingredient.id) { state.isMissing(ingredient) }
    LaunchedEffect(ingredient.id) { focus.requestFocus() }
    val suggestions = state.units.forIngredient(ingredient.name, ingredient.unit)
    var writesUnit by rememberSaveable(ingredient.id) {
        mutableStateOf(ingredient.unit !in Units.all && ingredient.unit !in suggestions)
    }
    EditorBlock(scroll, link) {
        LabeledField(
            stringResource(R.string.ingredient),
            ingredient.name,
            { model.change(ingredient.copy(name = it)) },
            onLeave = model::flush,
            fieldModifier = if (fromQuantity) Modifier else Modifier.focusRequester(focus),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledField(
                stringResource(R.string.quantity),
                ingredient.quantity,
                { model.change(ingredient.copy(quantity = it)) },
                onLeave = model::flush,
                modifier = Modifier.width(92.dp),
                fieldModifier = if (fromQuantity) Modifier.focusRequester(focus) else Modifier,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                // Une unité à écrire vient d'abord : le geste habituel y mène.
                keyboardActions = if (writesUnit) KeyboardActions.Default else KeyboardActions(onNext = { model.addIngredient() }),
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
                { model.chooseUnit(ingredient, it, typed = true) },
                onLeave = model::flush,
                placeholder = stringResource(R.string.unit_yours_hint),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { model.addIngredient() }),
            )
            if (ingredient.name.isNotBlank()) {
                FieldNote(stringResource(R.string.unit_yours_note, ingredient.name.trim()))
            }
        }
        if (state.isMissing(ingredient)) FieldNote(stringResource(R.string.missing_note))
    }
}

@Composable
private fun StepEditor(
    name: String,
    step: Step,
    scroll: ScrollState,
    link: Int,
    onChange: (Step) -> Unit,
    onLeave: () -> Unit,
    onNext: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(step.id) { focus.requestFocus() }
    EditorBlock(scroll, link) {
        LabeledField(
            name,
            step.text,
            { onChange(step.copy(text = it)) },
            onLeave = onLeave,
            fieldModifier = Modifier.focusRequester(focus),
            singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
        )
    }
}

/** Combien de quantités n'ont pas été dites dans la dictée. */
@Composable
private fun MissingNotice(count: Int) {
    val colors = Kotokoto.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.chip, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(painterResource(R.drawable.ic_warning), null, Modifier.size(20.dp), tint = colors.text)
        Column(Modifier.weight(1f)) {
            Text(
                pluralStringResource(R.plurals.missing_title, count, count),
                color = colors.text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(pluralStringResource(R.plurals.missing_text, count), color = colors.text, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun QuitQuestion(state: EditorState, model: EditorViewModel) {
    val recipe = state.recipe
    Popup(
        stringResource(R.string.quit_title),
        if (recipe.hasTitle) stringResource(R.string.quit_text, recipe.title.trim()) else stringResource(R.string.quit_text_untitled),
        model::closeQuestion,
    ) {
        PrimaryButton(stringResource(R.string.save), model::save)
        if (state.isReview) {
            SecondaryButton(stringResource(R.string.review_continue), model::closeQuestion)
            SecondaryButton(stringResource(R.string.review_later), model::later)
            DangerButton(stringResource(R.string.review_discard), model::discard)
        } else {
            SecondaryButton(stringResource(R.string.quit_continue), model::closeQuestion)
            DangerButton(stringResource(R.string.quit_discard), model::discard)
        }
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
private const val KEYBOARD_CLOSED_MS = 200L
