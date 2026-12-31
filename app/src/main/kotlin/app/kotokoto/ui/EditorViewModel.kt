package app.kotokoto.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kotokoto.core.AutoSave
import app.kotokoto.core.Ingredient
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeDraft
import app.kotokoto.core.Step
import app.kotokoto.core.UnitSuggestions
import app.kotokoto.core.dictation.ReviewedDraft
import app.kotokoto.core.moved
import app.kotokoto.data.RecipeRepository
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Une recette dictée à relire. Le brouillon est gardé à part tant que la personne n'a pas décidé. */
interface RecipeReview {
    val start: ReviewedDraft

    fun keep(draft: ReviewedDraft)

    /** La recette est dans le carnet, ou la personne n'en veut plus : le brouillon et la dictée s'effacent. */
    fun done()
}

data class EditorState(
    val recipe: Recipe,
    val isNew: Boolean,
    val loading: Boolean = false,
    val titleMissing: Boolean = false,
    /** L'ingrédient ou l'étape ouvert à la saisie, sous la liste ou dans la liste. */
    val openItem: String? = null,
    val units: UnitSuggestions = UnitSuggestions(emptyList()),
    /** Les ingrédients ajoutés ici dont personne n'a encore choisi l'unité : elle suit les suggestions. */
    val suggestedUnits: Set<String> = emptySet(),
    /** La recette vient d'une dictée. */
    val isReview: Boolean = false,
    /** Les ingrédients dont la quantité n'a pas été dite. */
    val toComplete: Set<String> = emptySet(),
    val canUndo: Boolean = false,
    val asking: Question? = null,
    /** La page a fini son travail : où aller ensuite. */
    val exit: Exit? = null,
) {
    /** Une quantité écrite depuis n'est plus à compléter. */
    fun isMissing(ingredient: Ingredient) = ingredient.id in toComplete && ingredient.quantity.isBlank()
}

enum class Question { QUIT, DELETE }

sealed interface Exit {
    data class Saved(val id: String) : Exit
    data object Back : Exit
    data object Deleted : Exit
}

/**
 * Le formulaire, pour écrire comme pour corriger.
 *
 * - Nouvelle recette : rien n'entre dans le carnet avant « Enregistrer ». La saisie survit
 *   à la fermeture de l'app par Android.
 * - Recette dictée : pareil, et chaque changement se garde dans le brouillon.
 * - Correction : chaque changement s'enregistre seul, « Annuler » reste proposé 5 secondes.
 *   Un texte s'enregistre quand la saisie quitte son champ.
 */
class EditorViewModel(
    private val repository: RecipeRepository,
    private val appScope: CoroutineScope,
    private val savedState: SavedStateHandle,
    recipeId: String?,
    private val review: RecipeReview? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(initialState(recipeId))
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private var autoSave: AutoSave? = null
    private var pendingSave: Job? = null
    private var undoTimer: Job? = null
    private var finished = false

    init {
        viewModelScope.launch {
            val past = repository.observeAll().first().sortedByDescending { it.updatedAt }.flatMap { it.ingredients }
            _state.update { it.copy(units = UnitSuggestions(past)) }
        }
        if (recipeId != null) {
            viewModelScope.launch {
                val recipe = repository.observe(recipeId).first()
                if (recipe == null) {
                    finish(Exit.Deleted)
                } else {
                    autoSave = AutoSave(recipe)
                    _state.update { it.copy(recipe = recipe, loading = false) }
                }
            }
        }
    }

    private fun initialState(recipeId: String?): EditorState {
        if (recipeId != null) return EditorState(Recipe(recipeId, ""), isNew = false, loading = true)
        if (review != null) {
            val start = review.start
            return EditorState(
                start.recipe,
                isNew = true,
                suggestedUnits = start.suggestedUnits,
                isReview = true,
                toComplete = start.toComplete,
            )
        }
        val draft = savedState.get<String>(DRAFT)?.let { RecipeDraft.read(it) }
        return EditorState(
            draft ?: Recipe(newId(), ""),
            isNew = true,
            suggestedUnits = savedState.get<ArrayList<String>>(SUGGESTED_UNITS).orEmpty().toSet(),
        )
    }

    /** [typed] : le changement vient d'un champ de texte, enregistré par [flush] quand la saisie le quitte. */
    fun edit(typed: Boolean = false, change: (Recipe) -> Recipe) {
        if (finished || _state.value.loading) return
        _state.update {
            val recipe = change(it.recipe)
            val missing = if (it.isNew) it.titleMissing && !recipe.hasTitle else !recipe.hasTitle
            it.copy(recipe = recipe, titleMissing = missing)
        }
        if (_state.value.isNew && review == null) {
            savedState[DRAFT] = RecipeDraft.write(_state.value.recipe)
        } else {
            pendingSave?.cancel()
            // Le brouillon d'une dictée se garde aussi pendant la frappe : rien ne s'affiche.
            if (!typed || review != null) pendingSave = viewModelScope.launch {
                delay(CHANGE_PAUSE_MS)
                flush()
            }
        }
    }

    /** Ouvre une ligne à la saisie, ou aucune. Une ligne restée vide disparaît. */
    fun open(itemId: String?) {
        _state.update { it.copy(openItem = itemId) }
        val recipe = _state.value.recipe
        val ingredients = recipe.ingredients.filterNot { it.isBlank && it.id != itemId }
        val steps = recipe.steps.filterNot { it.isBlank && it.id != itemId }
        if (ingredients.size + steps.size < recipe.ingredients.size + recipe.steps.size) {
            edit(typed = true) { it.copy(ingredients = ingredients, steps = steps) }
        }
    }

    /** La personne passe à autre chose : la ligne en cours est validée. */
    fun closeItem() {
        if (_state.value.openItem != null) open(null)
    }

    fun addIngredient() {
        val blank = _state.value.recipe.ingredients.firstOrNull { it.isBlank } ?: Ingredient(newId()).also { added ->
            edit { it.copy(ingredients = it.ingredients + added) }
            keepSuggested(_state.value.suggestedUnits + added.id)
        }
        open(blank.id)
    }

    fun addStep() {
        val blank = _state.value.recipe.steps.firstOrNull { it.isBlank } ?: Step(newId()).also { added ->
            edit { it.copy(steps = it.steps + added) }
        }
        open(blank.id)
    }

    /** Le nom ou la quantité change : l'unité suit, sauf si la personne l'a choisie. */
    fun change(ingredient: Ingredient) {
        val chosenByHand = ingredient.id !in _state.value.suggestedUnits
        replace(ingredient.copy(unit = _state.value.units.unitFor(ingredient, chosenByHand)), typed = true)
    }

    fun chooseUnit(ingredient: Ingredient, unit: String, typed: Boolean = false) {
        keepSuggested(_state.value.suggestedUnits - ingredient.id)
        replace(ingredient.copy(unit = unit), typed)
    }

    private fun replace(ingredient: Ingredient, typed: Boolean) =
        edit(typed) { r -> r.copy(ingredients = r.ingredients.map { if (it.id == ingredient.id) ingredient else it }) }

    private fun keepSuggested(ids: Set<String>) {
        _state.update { it.copy(suggestedUnits = ids) }
        if (_state.value.isNew && review == null) savedState[SUGGESTED_UNITS] = ArrayList(ids)
    }

    fun change(step: Step) = edit(typed = true) { r -> r.copy(steps = r.steps.map { if (it.id == step.id) step else it }) }

    fun removeIngredient(id: String) = edit { r -> r.copy(ingredients = r.ingredients.filterNot { it.id == id }) }

    fun removeStep(id: String) = edit { r -> r.copy(steps = r.steps.filterNot { it.id == id }) }

    fun moveIngredient(from: Int, to: Int) = edit { it.copy(ingredients = it.ingredients.moved(from, to)) }

    fun moveStep(from: Int, to: Int) = edit { it.copy(steps = it.steps.moved(from, to)) }

    /** « Enregistrer » une nouvelle recette. */
    fun save() {
        val recipe = _state.value.recipe
        if (finished) return
        if (!recipe.hasTitle) {
            _state.update { it.copy(titleMissing = true, asking = null) }
            return
        }
        finished = true
        pendingSave?.cancel()
        appScope.launch {
            repository.save(recipe)
            // Après le carnet seulement : une coupure entre les deux ne perd rien.
            review?.done()
            finish(Exit.Saved(recipe.id))
        }
    }

    fun back() {
        val current = _state.value
        when {
            current.isReview || current.isNew && current.recipe.hasContent -> _state.update { it.copy(asking = Question.QUIT) }
            else -> {
                flush()
                finish(Exit.Back)
            }
        }
    }

    fun discard() {
        pendingSave?.cancel()
        review?.done()
        finish(Exit.Back)
    }

    /** Le brouillon attend sur l'accueil. */
    fun later() {
        flush()
        finish(Exit.Back)
    }

    fun askDelete() = _state.update { it.copy(asking = Question.DELETE) }

    fun closeQuestion() = _state.update { it.copy(asking = null) }

    fun delete() {
        if (finished) return
        finished = true
        pendingSave?.cancel()
        appScope.launch {
            repository.delete(_state.value.recipe.id)
            finish(Exit.Deleted)
        }
    }

    /** Enregistre tout de suite ce qui attend : en quittant un champ, au retour, ou quand l'app passe en arrière-plan. */
    fun flush() {
        pendingSave?.cancel()
        if (finished) return
        if (review != null) return _state.value.run { review.keep(ReviewedDraft(recipe, toComplete, suggestedUnits)) }
        val auto = autoSave ?: return
        val toSave = auto.commit(_state.value.recipe) ?: return
        appScope.launch { repository.save(toSave) }
        offerUndo()
    }

    fun undo() {
        pendingSave?.cancel()
        undoTimer?.cancel()
        val previous = autoSave?.undo() ?: return
        _state.update { it.copy(recipe = previous, canUndo = false, titleMissing = false, openItem = null) }
        appScope.launch { repository.save(previous) }
    }

    private fun offerUndo() {
        _state.update { it.copy(canUndo = true) }
        undoTimer?.cancel()
        undoTimer = viewModelScope.launch {
            delay(UNDO_MS)
            autoSave?.closeUndo()
            _state.update { it.copy(canUndo = false) }
        }
    }

    private fun finish(exit: Exit) {
        finished = true
        savedState.remove<String>(DRAFT)
        savedState.remove<ArrayList<String>>(SUGGESTED_UNITS)
        _state.update { it.copy(asking = null, exit = exit) }
    }

    private fun newId() = UUID.randomUUID().toString()

    companion object {
        const val UNDO_MS = 5_000L
        const val CHANGE_PAUSE_MS = 600L
        private const val DRAFT = "draft"
        private const val SUGGESTED_UNITS = "suggestedUnits"
    }
}
