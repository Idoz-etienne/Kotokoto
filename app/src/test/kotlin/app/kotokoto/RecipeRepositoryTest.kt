package app.kotokoto

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.kotokoto.core.Category
import app.kotokoto.core.Ingredient
import app.kotokoto.core.Recipe
import app.kotokoto.core.Step
import app.kotokoto.data.KotokotoDatabase
import app.kotokoto.data.RecipeRepository
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONArray
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RecipeRepositoryTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun open() = Room.databaseBuilder(context, KotokotoDatabase::class.java, "test.db").build()

    private fun at(millis: Long) = Clock.fixed(Instant.ofEpochMilli(millis), ZoneOffset.UTC)

    @Test
    fun `US-01 les recettes sont la apres fermeture de l app`() = runBlocking {
        open().let { db ->
            RecipeRepository(db.recipes(), at(10)).save(NotebookRobot.tartiflette)
            db.close()
        }
        val db = open()
        val recipe = RecipeRepository(db.recipes(), at(20)).observe("tartiflette").first()!!
        assertTrue(recipe.copy(notebookId = "").sameContentAs(NotebookRobot.tartiflette))
        db.close()
    }

    @Test
    fun `US-01 les recettes ecrites avant la 0_13_1 restent entieres`() = runBlocking {
        // La base telle qu'elle était : le schéma 1 gardé dans le dépôt, avec une recette.
        val schema = JSONObject(File("schemas/${KotokotoDatabase::class.java.name}/1.json").readText()).getJSONObject("database")
        val old = context.openOrCreateDatabase("test.db", Context.MODE_PRIVATE, null)
        val tables = schema.getJSONArray("entities")
        for (i in 0 until tables.length()) {
            val table = tables.getJSONObject(i)
            val name = table.getString("tableName")
            old.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", name))
            val indices = table.optJSONArray("indices") ?: JSONArray()
            for (j in 0 until indices.length()) old.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", name))
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) old.execSQL(setup.getString(i))
        old.execSQL("INSERT INTO notebooks VALUES ('carnet', 1)")
        old.execSQL(
            "INSERT INTO recipes (id, notebook_id, title, from_name, category, servings, prep_minutes, cook_minutes, note, created_at, updated_at) " +
                "VALUES ('r1', 'carnet', 'Soupe', 'Léa', 'STARTER', 4, 10, 30, 'Servir chaud.', 5, 6)",
        )
        old.execSQL("INSERT INTO ingredients VALUES ('i1', 'r1', 0, 'potiron', '1', 'kg')")
        old.execSQL("INSERT INTO steps VALUES ('s1', 'r1', 0, 'Couper.')")
        old.version = 1
        old.close()

        val db = open()
        val repository = RecipeRepository(db.recipes(), at(20))
        val recipe = repository.observe("r1").first()!!
        val expected = Recipe(
            "r1", "carnet", "Soupe", "Léa", Category.STARTER, 4, null, 10, 30,
            listOf(Ingredient("i1", "potiron", "1", "kg")), listOf(Step("s1", "Couper.")), "Servir chaud.", 5, 6,
        )
        assertEquals(expected, recipe)
        repository.save(recipe.copy(servingsMax = 6))
        assertEquals(6, repository.observe("r1").first()!!.servingsMax)
        db.close()
    }

    @Test
    fun `toutes les recettes vont dans le meme carnet`() = runBlocking {
        val db = open()
        val repository = RecipeRepository(db.recipes(), at(10))
        NotebookRobot.others.forEach { repository.save(it) }
        assertEquals(1, repository.observeAll().first().map { it.notebookId }.distinct().size)
        db.close()
    }

    @Test
    fun `corriger garde la date de creation`() = runBlocking {
        val db = open()
        RecipeRepository(db.recipes(), at(10)).save(NotebookRobot.tartiflette)
        val first = RecipeRepository(db.recipes(), at(20)).observe("tartiflette").first()!!
        RecipeRepository(db.recipes(), at(20)).save(first.copy(note = "x"))
        val second = RecipeRepository(db.recipes(), at(20)).observe("tartiflette").first()!!
        assertEquals(10L to 20L, second.createdAt to second.updatedAt)
        db.close()
    }

    @Test
    fun `US-24 une recette en Gouter reste dans le carnet, sans categorie`() = runBlocking {
        val db = open()
        val repository = RecipeRepository(db.recipes(), at(10))
        repository.save(NotebookRobot.tartiflette)
        db.openHelper.writableDatabase.execSQL("UPDATE recipes SET category = 'SNACK'")
        val recipe = repository.observeAll().first().single()
        assertEquals(null, recipe.category)
        assertTrue(recipe.copy(notebookId = "").sameContentAs(NotebookRobot.tartiflette.copy(category = null)))
        db.close()
    }

    @Test
    fun `une recette sans titre n entre pas dans le carnet`() {
        val db = open()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { RecipeRepository(db.recipes(), at(10)).save(NotebookRobot.tartiflette.copy(title = " ")) }
        }
        db.close()
    }
}
