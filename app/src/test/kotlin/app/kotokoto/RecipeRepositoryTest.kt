package app.kotokoto

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.kotokoto.data.KotokotoDatabase
import app.kotokoto.data.RecipeRepository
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
