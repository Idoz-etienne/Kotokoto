package app.kotokoto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeTextTest {

    private fun line(quantity: String, unit: String, name: String) =
        RecipeText.ingredientLine(Ingredient("i", name, quantity, unit)).replace('\u00A0', ' ')

    @Test
    fun `une quantite avec unite demande de ou d apostrophe`() {
        assertEquals("1 kg de pommes de terre", line("1", "kg", "pommes de terre"))
        assertEquals("10 cl d’huile", line("10", "cl", "huile"))
        assertEquals("100 g de haricots", line("100", "g", "haricots"))
        assertEquals("50 g d’échalotes", line("50", "g", "échalotes"))
        assertEquals("100 g d’œufs de lump", line("100", "g", "œufs de lump"))
    }

    @Test
    fun `une unite de la liste s accorde a partir de deux`() {
        assertEquals("2 tranches de jambon", line("2", "tranche", "jambon"))
        assertEquals("1,5 tranche de jambon", line("1,5", "tranche", "jambon"))
        assertEquals("1/2 verre de lait", line("1/2", "verre", "lait"))
        assertEquals("2 1/2 verres de lait", line("2 1/2", "verre", "lait"))
        assertEquals("1 ou 2 gousses d’ail", line("1 ou 2", "gousse", "ail"))
        assertEquals("Trois brins de thym", line("trois", "brin", "thym"))
        assertEquals("2 c. à soupe d’huile", line("2", "c. à soupe", "huile"))
    }

    @Test
    fun `une unite libre reste telle quelle`() {
        assertEquals("2 bâton de cannelle", line("2", "bâton", "cannelle"))
        assertEquals("2 tranches de jambon", line("2", "tranches", "jambon"))
    }

    @Test
    fun `un nombre se colle au nom`() {
        assertEquals("2 oignons", line("2", "", "oignons"))
        assertEquals("1/2 citron", line("1/2", "", "citron"))
        assertEquals("2 ou 3 carottes", line("2 ou 3", "", "carottes"))
        assertEquals("Deux œufs", line("deux", "", "œufs"))
    }

    @Test
    fun `une quantite en mots demande de`() {
        assertEquals("Un peu de poivre", line("un peu", "", "poivre"))
        assertEquals("Un peu d’ail", line("un peu", "", "ail"))
    }

    @Test
    fun `le de deja saisi n est pas double`() {
        assertEquals("200 g de farine", line("200", "g", "de farine"))
        assertEquals("10 cl d'eau", line("10", "cl", "d'eau"))
    }

    @Test
    fun `les champs vides ne laissent pas de trace`() {
        assertEquals("Sel", line("", "", "sel"))
        assertEquals("200 g", line("200", "g", ""))
        assertEquals("", line("", "", ""))
    }

    @Test
    fun `les durees se lisent en heures et minutes`() {
        fun d(m: Int) = RecipeText.duration(m).replace('\u00A0', ' ')
        assertEquals("45 min", d(45))
        assertEquals("1 h", d(60))
        assertEquals("1 h 05", d(65))
        assertEquals("1 h 20", d(80))
    }
}
