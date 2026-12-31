package app.kotokoto.data

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Un seul carnet pour l'instant. Les familles en auront un chacune. */
@Entity(tableName = "notebooks")
data class NotebookRow(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "recipes",
    foreignKeys = [ForeignKey(NotebookRow::class, ["id"], ["notebook_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("notebook_id")],
)
data class RecipeRow(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "notebook_id") val notebookId: String,
    val title: String,
    @ColumnInfo(name = "from_name") val from: String,
    val category: String?,
    val servings: Int?,
    @ColumnInfo(name = "servings_max") val servingsMax: Int?,
    @ColumnInfo(name = "prep_minutes") val prepMinutes: Int?,
    @ColumnInfo(name = "cook_minutes") val cookMinutes: Int?,
    val note: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "ingredients",
    foreignKeys = [ForeignKey(RecipeRow::class, ["id"], ["recipe_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("recipe_id")],
)
data class IngredientRow(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "recipe_id") val recipeId: String,
    val position: Int,
    val name: String,
    val quantity: String,
    val unit: String,
)

@Entity(
    tableName = "steps",
    foreignKeys = [ForeignKey(RecipeRow::class, ["id"], ["recipe_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("recipe_id")],
)
data class StepRow(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "recipe_id") val recipeId: String,
    val position: Int,
    val text: String,
)

data class RecipeWithDetails(
    @Embedded val recipe: RecipeRow,
    @Relation(parentColumn = "id", entityColumn = "recipe_id") val ingredients: List<IngredientRow>,
    @Relation(parentColumn = "id", entityColumn = "recipe_id") val steps: List<StepRow>,
)

@Dao
abstract class RecipeDao {

    @Transaction
    @Query("SELECT * FROM recipes")
    abstract fun observeAll(): Flow<List<RecipeWithDetails>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    abstract fun observe(id: String): Flow<RecipeWithDetails?>

    @Query("SELECT id FROM notebooks ORDER BY created_at LIMIT 1")
    abstract suspend fun firstNotebookId(): String?

    @Insert
    abstract suspend fun insertNotebook(notebook: NotebookRow)

    @Upsert
    protected abstract suspend fun upsertRecipe(recipe: RecipeRow)

    @Query("DELETE FROM ingredients WHERE recipe_id = :recipeId")
    protected abstract suspend fun deleteIngredients(recipeId: String)

    @Query("DELETE FROM steps WHERE recipe_id = :recipeId")
    protected abstract suspend fun deleteSteps(recipeId: String)

    @Insert
    protected abstract suspend fun insertIngredients(rows: List<IngredientRow>)

    @Insert
    protected abstract suspend fun insertSteps(rows: List<StepRow>)

    @Query("DELETE FROM recipes WHERE id = :id")
    abstract suspend fun delete(id: String)

    /** Enregistre la recette entière ou rien du tout. */
    @Transaction
    open suspend fun save(details: RecipeWithDetails) {
        upsertRecipe(details.recipe)
        deleteIngredients(details.recipe.id)
        deleteSteps(details.recipe.id)
        insertIngredients(details.ingredients)
        insertSteps(details.steps)
    }

    /** Ajoute toutes ces recettes, ou aucune. */
    @Transaction
    open suspend fun saveAll(all: List<RecipeWithDetails>) {
        all.forEach { save(it) }
    }
}

@Database(
    entities = [NotebookRow::class, RecipeRow::class, IngredientRow::class, StepRow::class],
    version = 2,
    // 2 : le haut de la fourchette de personnes (0.13.1), une colonne vide dans les recettes déjà là.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
abstract class KotokotoDatabase : RoomDatabase() {
    abstract fun recipes(): RecipeDao

    companion object {
        const val FILE_NAME = "kotokoto.db"
    }
}
