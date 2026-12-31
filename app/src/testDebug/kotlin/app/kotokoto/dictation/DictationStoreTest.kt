package app.kotokoto.dictation

import app.kotokoto.core.Category
import app.kotokoto.core.dictation.DraftRecipe
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DictationStoreTest {

    @get:Rule
    val files = TemporaryFolder()

    private fun store(root: File) = DictationStore(root, Clock.systemUTC())

    @Test
    fun `US-16 une nouvelle dictee efface l enregistrement de la precedente`() {
        val root = files.newFolder()
        val store = store(root)
        val first = store.create()
        store.audio(first.id).writeText("son")
        val second = store.create()
        assertFalse(store.audio(first.id).exists())
        assertEquals(listOf(second.id), root.list()!!.toList())
        // Une réponse arrivée trop tard ne touche pas la nouvelle dictée.
        store.update(first.id) { it.copy(finished = true) }
        assertEquals(second, store(root).dictation.value)
        store.delete()
        assertNull(store(root).dictation.value)
    }

    @Test
    fun `US-24 une dictee dont la categorie n existe plus n est pas perdue`() {
        val root = files.newFolder()
        val recipe = DraftRecipe("Crêpes", null, Category.DESSERT, null, null, null, emptyList(), emptyList(), null)
        val id = store(root).run { create().also { d -> update(d.id) { it.copy(finished = true, recipe = recipe) } }.id }
        File(root, "$id/dictation.json").run { writeText(readText().replace("DESSERT", "SNACK")) }
        assertEquals(recipe.copy(category = null), store(root).dictation.value?.recipe)
    }

    @Test
    fun `US-16 la carte dit quand la dictee a commence`() {
        val zone = ZoneId.of("Europe/Paris")
        val now = Clock.fixed(Instant.parse("2027-01-01T08:00:00Z"), zone)
        fun kept(at: String) = RuntimeEnvironment.getApplication().resources.keptAt(Instant.parse(at).toEpochMilli(), now)
        assertEquals("Aujourd’hui à 0:05", kept("2026-12-31T23:05:00Z"))
        assertEquals("Hier à 18:40", kept("2026-12-31T17:40:00Z"))
        assertEquals("Le 24 décembre à 9:05", kept("2026-12-24T08:05:00Z"))
    }
}
