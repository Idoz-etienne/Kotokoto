package app.kotokoto.trial

import app.kotokoto.core.Category
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.Route
import java.io.File
import java.time.Clock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TrialStoreTest {

    @get:Rule
    val files = TemporaryFolder()

    @Test
    fun `US-24 une dictee d essai en Gouter n est pas perdue`() {
        val root = files.newFolder()
        val recipe = DraftRecipe("Crêpes", null, null, null, null, emptyList(), emptyList(), null).copy(category = Category.DESSERT)
        val id = TrialStore(root, Clock.systemUTC()).run {
            create(Kind.PLAIN).also { d -> update(d.id) { it.copy(results = mapOf(Route.VOICE to RouteResult(recipe))) } }.id
        }
        File(root, "$id/dictation.json").run { writeText(readText().replace("DESSERT", "SNACK")) }
        val read = TrialStore(root, Clock.systemUTC()).get(id)
        assertEquals(recipe.copy(category = null), read?.results?.get(Route.VOICE)?.recipe)
    }
}
