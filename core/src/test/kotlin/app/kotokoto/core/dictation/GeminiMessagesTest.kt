package app.kotokoto.core.dictation

import app.kotokoto.core.Category
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiMessagesTest {

    private val draft = """{"title":"Crumble aux pommes","category":"dessert","servings":null,"prep_minutes":null,
        "cook_minutes":35,"ingredients":[{"name":"pommes","quantity":"4","unit":null},
        {"name":"sucre","quantity":null,"unit":null}],"steps":["Couper les pommes."],"note":null}"""

    private fun answer(stop: String, vararg texts: String) = """{"candidates":[{"content":{"role":"model","parts":[
        {"text":"Je réfléchis","thought":true}${texts.joinToString("") { ",{\"text\":${JsonPrimitive(it)}}" }}
        ]},"finishReason":"$stop"}],"usageMetadata":{}}"""

    private fun parts(input: DictationInput) = Json.parseToJsonElement(GeminiMessages.request(input)).jsonObject
        .getValue("contents").jsonArray.single().jsonObject.getValue("parts").jsonArray.map { it.jsonObject }

    @Test
    fun `la transcription part telle quelle`() {
        val sent = parts(DictationInput.Text("Un \"crumble\"\nde Mamie")).single().getValue("text").jsonPrimitive.content
        assertTrue(sent.contains("Un \"crumble\"\nde Mamie"))
    }

    @Test
    fun `la voix part entiere avec son format`() {
        val sound = ByteArray(1_000) { it.toByte() }
        val sent = parts(DictationInput.Voice(sound, "audio/m4a")).first().getValue("inlineData").jsonObject
        assertEquals("audio/m4a", sent.getValue("mimeType").jsonPrimitive.content)
        assertArrayEquals(sound, Base64.getDecoder().decode(sent.getValue("data").jsonPrimitive.content))
    }

    @Test
    fun `la requete demande le format attendu et aucun journal`() {
        val body = Json.parseToJsonElement(GeminiMessages.request(DictationInput.Text("x"))).jsonObject
        assertEquals("false", body.getValue("store").jsonPrimitive.content)
        val format = body.getValue("generationConfig").jsonObject.getValue("responseFormat").jsonObject.getValue("text").jsonObject
        assertEquals("APPLICATION_JSON", format.getValue("mimeType").jsonPrimitive.content)
        val schema = format.getValue("schema").jsonObject
        assertEquals(
            schema.getValue("properties").jsonObject.keys - "category",
            schema.getValue("required").jsonArray.map { it.jsonPrimitive.content }.toSet(),
        )
    }

    @Test
    fun `une quantite non dite reste vide`() {
        // La réponse arrive en deux morceaux, après une réflexion à ignorer.
        val answer = GeminiMessages.read(200, answer("STOP", draft.take(50), draft.drop(50))) as GeminiAnswer.Draft
        assertEquals(Category.DESSERT, answer.recipe.category)
        assertEquals("4", answer.recipe.ingredients[0].quantity)
        assertNull(answer.recipe.ingredients[1].quantity)
        assertNull(answer.recipe.servings)
    }

    @Test
    fun `une cle inconnue de Google est refusee des la verification`() {
        assertNull(GeminiMessages.readCheck(200, "{}"))
        assertEquals(FailureReason.KEY_REFUSED, GeminiMessages.readCheck(400, """{"error":{"details":[{"reason":"API_KEY_INVALID"}]}}"""))
        assertEquals(FailureReason.BUSY, GeminiMessages.readCheck(503, ""))
    }

    @Test
    fun `une categorie absente ou inconnue vaut sans categorie`() {
        fun category(json: String) = (GeminiMessages.read(200, answer("STOP", json)) as GeminiAnswer.Draft).recipe.category
        assertNull(category(draft.replace("\"category\":\"dessert\",", "")))
        assertNull(category(draft.replace("dessert", "goûter")))
    }

    @Test
    fun `une reponse incomplete ou refusee n est jamais lue`() {
        fun reason(body: String) = (GeminiMessages.read(200, body) as GeminiAnswer.Failure).reason
        assertEquals(FailureReason.UNREADABLE, reason(answer("MAX_TOKENS", draft)))
        assertEquals(FailureReason.UNREADABLE, reason(answer("STOP", "{\"title\":")))
        assertEquals(FailureReason.UNREADABLE, reason(answer("STOP")))
        assertEquals(FailureReason.UNREADABLE, reason("<html>"))
        assertEquals(FailureReason.DECLINED, reason(answer("SAFETY")))
        assertEquals(FailureReason.DECLINED, reason("""{"promptFeedback":{"blockReason":"OTHER"}}"""))
        val empty = """{"title":null,"servings":null,"prep_minutes":null,"cook_minutes":null,"ingredients":[],"steps":[],"note":null}"""
        assertEquals(FailureReason.NO_RECIPE, reason(answer("STOP", empty)))
    }

    @Test
    fun `chaque erreur a sa raison`() {
        fun reason(status: Int, detail: String = "") = (
            GeminiMessages.read(status, """{"error":{"code":$status,"details":[{"reason":"$detail"}]}}""") as GeminiAnswer.Failure
            ).reason
        assertEquals(FailureReason.KEY_REFUSED, reason(400, "API_KEY_INVALID"))
        assertEquals(FailureReason.KEY_REFUSED, reason(403))
        assertEquals(FailureReason.DAILY_LIMIT, reason(429, "GenerateRequestsPerDayPerProjectPerModel-FreeTier"))
        assertEquals(FailureReason.BUSY, reason(429, "GenerateRequestsPerMinutePerProjectPerModel-FreeTier"))
        assertEquals(FailureReason.BUSY, reason(503))
        assertEquals(FailureReason.OTHER, reason(400, "autre"))
    }
}
