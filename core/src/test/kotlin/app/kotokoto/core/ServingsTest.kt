package app.kotokoto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ServingsTest {

    @Test
    fun `US-02 un nombre de personnes ou une fourchette`() {
        val expected = mapOf(
            "" to (null to null), "6" to (6 to null), "6-" to (6 to null), "6-8" to (6 to 8), "8-6" to (6 to 8), "6-6" to (6 to null),
        )
        expected.forEach { (text, range) -> assertEquals(text, range, Servings.range(text)) }
    }

    @Test
    fun `US-02 seuls les chiffres et un tiret entre eux s ecrivent`() {
        val expected = mapOf(
            "6-8" to "6-8", "-6" to "6", "6--8" to "6-8", "6-8-10" to "6-810", "6 – 8 pers." to "6-8", "123456" to "1234", "a" to "",
        )
        expected.forEach { (text, kept) -> assertEquals(text, kept, Servings.typed(text)) }
    }

    @Test
    fun `US-03 la fourchette se lit comme elle s ecrit`() {
        assertEquals(listOf("6", "6-8", ""), listOf(Servings.text(6, null), Servings.text(6, 8), Servings.text(null, null)))
    }
}
