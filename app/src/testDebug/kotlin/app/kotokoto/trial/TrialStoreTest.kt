package app.kotokoto.trial

import app.kotokoto.core.Category
import app.kotokoto.core.dictation.DraftRecipe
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
            create(Kind.PLAIN).also { d -> setResult(d.id, VoiceResult(recipe)) }.id
        }
        File(root, "$id/dictation.json").run { writeText(readText().replace("DESSERT", "SNACK")) }
        val read = TrialStore(root, Clock.systemUTC()).get(id)
        assertEquals(recipe.copy(category = null), read?.result?.recipe)
    }

    @Test
    fun `US-06 une dictee de la 0_6_0 garde sa reponse et son avis, sans la transcription`() {
        val root = files.newFolder()
        fun recipe(title: String) =
            """{"title":"$title","servings":null,"prep_minutes":null,"cook_minutes":null,"ingredients":[],"steps":[],"note":null}"""
        File(root, "d1").mkdirs()
        File(root, "d1/dictation.json").writeText(
            """{"id":"d1","kind":"NOISY","createdAt":5,"finished":true,"text":"4 pommes","notTranscribed":false,"answers":{
            "VOICE":{"recipe":${recipe("Voix")},"review":{"rightIngredients":3,"invented":false,"lost":false,"minutes":2}},
            "TEXT":{"recipe":${recipe("Texte")}}}}""",
        )
        val read = TrialStore(root, Clock.systemUTC()).get("d1")
        assertEquals("Voix", read?.result?.recipe?.title)
        assertEquals(Review(3, invented = false, lost = false, minutes = 2), read?.result?.review)
    }
}
