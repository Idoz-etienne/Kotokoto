package app.kotokoto.core.dictation

import app.kotokoto.core.Category
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClaudeMessagesTest {

    private val draft = """{"title":"Crumble aux pommes","category":"dessert","servings":null,"prep_minutes":null,
        "cook_minutes":35,"ingredients":[{"name":"pommes","quantity":"4","unit":null},
        {"name":"sucre","quantity":null,"unit":null}],"steps":["Couper les pommes."],"note":null}"""

    private fun answer(stop: String, text: String) = """{"type":"message","content":[{"type":"thinking","thinking":""},
        {"type":"text","text":${JsonPrimitive(text)}}],"stop_reason":"$stop","usage":{}}"""

    @Test
    fun `la requete contient le modele, le texte dicte et le format`() {
        val body = Json.parseToJsonElement(ClaudeMessages.request(ClaudeModel.OPUS, "Un \"crumble\"\nde Mamie")).jsonObject
        assertEquals("claude-opus-5-6", body.getValue("model").jsonPrimitive.content)
        val message = body.getValue("messages").jsonArray.single().jsonObject.getValue("content").jsonPrimitive.content
        assertTrue(message.contains("Un \"crumble\"\nde Mamie"))
        val format = body.getValue("output_config").jsonObject.getValue("format").jsonObject
        val schema = format.getValue("schema").jsonObject
        assertEquals(
            schema.getValue("properties").jsonObject.keys,
            schema.getValue("required").jsonArray.map { it.jsonPrimitive.content }.toSet(),
        )
        // Ces réglages sont refusés par les modèles utilisés.
        listOf("temperature", "top_p", "tool_choice", "thinking").forEach { assertFalse(it in body) }
    }

    @Test
    fun `une quantite non dite reste vide`() {
        val answer = ClaudeMessages.read(200, answer("end_turn", draft)) as ClaudeAnswer.Draft
        assertEquals(Category.DESSERT, answer.recipe.category)
        assertEquals("4", answer.recipe.ingredients[0].quantity)
        assertNull(answer.recipe.ingredients[1].quantity)
        assertNull(answer.recipe.servings)
    }

    @Test
    fun `une reponse incomplete ou refusee n est jamais lue`() {
        fun reason(status: Int, body: String) = (ClaudeMessages.read(status, body) as ClaudeAnswer.Failure).reason
        assertEquals(FailureReason.UNREADABLE, reason(200, answer("max_tokens", draft)))
        assertEquals(FailureReason.UNREADABLE, reason(200, answer("schema_enforcement_failed", draft)))
        assertEquals(FailureReason.UNREADABLE, reason(200, answer("end_turn", "{\"title\":")))
        assertEquals(FailureReason.UNREADABLE, reason(200, "<html>"))
        assertEquals(FailureReason.DECLINED, reason(200, answer("refusal", "")))
    }

    @Test
    fun `chaque erreur a sa raison`() {
        fun reason(status: Int, message: String = "") = (
            ClaudeMessages.read(status, buildJsonObject { put("message", message) }.toString()) as ClaudeAnswer.Failure
            ).reason
        assertEquals(FailureReason.KEY_REFUSED, reason(401))
        assertEquals(FailureReason.NO_CREDIT, reason(400, "Your credit balance is too low"))
        assertEquals(FailureReason.BUSY, reason(429))
        assertEquals(FailureReason.BUSY, reason(529))
        assertEquals(FailureReason.OTHER, reason(400, "autre"))
    }
}
