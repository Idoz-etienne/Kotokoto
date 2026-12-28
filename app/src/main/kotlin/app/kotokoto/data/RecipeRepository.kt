package app.kotokoto.data

import app.kotokoto.core.Category
import app.kotokoto.core.Ingredient
import app.kotokoto.core.Recipe
import app.kotokoto.core.Step
import app.kotokoto.core.sortedByTitle
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RecipeRepository(
    private val dao: RecipeDao,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    /** Les écritures passent une par une, dans l'ordre où elles sont demandées. */
    private val writes = Mutex()

    fun observeAll(): Flow<List<Recipe>> = dao.observeAll().map { rows -> rows.map { it.toRecipe() }.sortedByTitle() }

    fun observe(id: String): Flow<Recipe?> = dao.observe(id).map { it?.toRecipe() }

    suspend fun save(recipe: Recipe) = writes.withLock {
        val now = clock.millis()
        val clean = recipe.cleaned()
        require(clean.hasTitle) { "Une recette a toujours un titre" }
        val dated = clean.copy(
            notebookId = clean.notebookId.ifEmpty { notebookId(now) },
            createdAt = if (clean.createdAt == 0L) now else clean.createdAt,
            updatedAt = now,
        )
        dao.save(dated.toRows())
    }

    suspend fun delete(id: String) = writes.withLock { dao.delete(id) }

    private suspend fun notebookId(now: Long): String =
        dao.firstNotebookId() ?: newId().also { dao.insertNotebook(NotebookRow(it, now)) }
}

private fun RecipeWithDetails.toRecipe() = Recipe(
    id = recipe.id,
    notebookId = recipe.notebookId,
    title = recipe.title,
    from = recipe.from,
    // Une catégorie retirée de l'app (« Goûter ») vaut « sans catégorie ».
    category = Category.entries.firstOrNull { it.name == recipe.category },
    servings = recipe.servings,
    prepMinutes = recipe.prepMinutes,
    cookMinutes = recipe.cookMinutes,
    ingredients = ingredients.sortedBy { it.position }.map { Ingredient(it.id, it.name, it.quantity, it.unit) },
    steps = steps.sortedBy { it.position }.map { Step(it.id, it.text) },
    note = recipe.note,
    createdAt = recipe.createdAt,
    updatedAt = recipe.updatedAt,
)

private fun Recipe.toRows() = RecipeWithDetails(
    recipe = RecipeRow(
        id, notebookId, title, from, category?.name, servings, prepMinutes, cookMinutes, note, createdAt, updatedAt,
    ),
    ingredients = ingredients.mapIndexed { i, it -> IngredientRow(it.id, id, i, it.name, it.quantity, it.unit) },
    steps = steps.mapIndexed { i, it -> StepRow(it.id, id, i, it.text) },
)
