package app.kotokoto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitSuggestionsTest {

    private fun used(name: String, unit: String, quantity: String = "2") = Ingredient("i", name, quantity, unit)

    private fun suggestions(vararg past: Ingredient) = UnitSuggestions(past.toList())

    @Test
    fun `la liste contient les unites choisies par l utilisateur, dans son ordre`() {
        assertEquals(
            listOf(
                "mg", "g", "kg", "ml", "cl", "dl", "l", "c. à café", "c. à soupe",
                "pincée", "feuille", "botte", "gousse", "tranche", "sachet", Units.NONE,
            ),
            Units.all,
        )
    }

    // Unités liées

    @Test
    fun `les unites liees vont vers les plus grandes puis vers les plus petites`() {
        assertEquals(listOf("kg", "g", "mg"), Units.linkedTo("kg"))
        assertEquals(listOf("g", "kg", "mg"), Units.linkedTo("g"))
        assertEquals(listOf("mg", "g", "kg"), Units.linkedTo("mg"))
        assertEquals(listOf("cl", "dl", "l", "ml"), Units.linkedTo("cl"))
        assertEquals(listOf("ml", "cl", "dl", "l"), Units.linkedTo("ml"))
        assertEquals(listOf("l", "dl", "cl", "ml"), Units.linkedTo("l"))
    }

    @Test
    fun `une unite qui ne mesure rien n a pas d unite liee`() {
        assertEquals(emptyList<String>(), Units.linkedTo("sachet"))
        assertEquals(emptyList<String>(), Units.linkedTo(Units.NONE))
        assertEquals(emptyList<String>(), Units.linkedTo("bâton"))
    }

    // Ingrédient nouveau

    @Test
    fun `un ingredient inconnu n a pas de suggestion`() {
        assertEquals(emptyList<String>(), suggestions().forIngredient("Fleurs de sureau"))
        assertEquals(emptyList<String>(), suggestions().forIngredient("  "))
    }

    @Test
    fun `un ingredient inconnu suit l unite que je viens de choisir`() {
        assertEquals(listOf("kg", "g", "mg"), suggestions().forIngredient("Fleurs de sureau", chosen = "kg"))
        assertEquals(listOf("cl", "dl", "l", "ml"), suggestions().forIngredient("Sirop de sureau", chosen = "cl"))
        assertEquals(emptyList<String>(), suggestions().forIngredient("Fleurs de sureau", chosen = "botte"))
    }

    @Test
    fun `un ingredient courant suit la liste integree`() {
        assertEquals(listOf("cl", "ml", "l"), suggestions().forIngredient("Lait"))
        assertEquals("g", suggestions().forIngredient("farine de blé").first())
        assertEquals(Units.NONE, suggestions().forIngredient("Œufs").first())
        assertEquals("g", suggestions().forIngredient("Pommes de terre").first())
        assertEquals(Units.NONE, suggestions().forIngredient("pommes").first())
    }

    @Test
    fun `la liste integree ne propose que des unites de la liste, quatre au maximum`() {
        listOf("huile d'olive", "lait", "sel", "levure", "basilic", "persil", "ail", "yaourt", "jambon").forEach { name ->
            val units = suggestions().forIngredient(name)
            assertTrue(name, units.isNotEmpty() && units.size <= UnitSuggestions.MAX && Units.all.containsAll(units))
        }
    }

    // Ingrédient déjà utilisé

    @Test
    fun `mes habitudes passent devant puis les unites liees completent`() {
        val mine = suggestions(
            used("crème fraîche", "cl"),
            used("Crème fraîche", "c. à soupe"),
            used("creme fraiche", "c. à soupe"),
        )
        assertEquals(listOf("c. à soupe", "cl", "dl", "l"), mine.forIngredient("Crème fraîche"))
    }

    @Test
    fun `mes habitudes remplacent la liste integree`() {
        assertEquals(listOf("verre"), suggestions(used("lait", "verre")).forIngredient("lait"))
    }

    @Test
    fun `jamais plus de quatre suggestions`() {
        val mine = suggestions(used("lait", "verre"), used("lait", "tasse"), used("lait", "bol"), used("lait", "cl"), used("lait", "l"))
        assertEquals(listOf("verre", "tasse", "bol", "cl"), mine.forIngredient("lait"))
    }

    @Test
    fun `a egalite l unite la plus recente passe devant`() {
        assertEquals("tasse", suggestions(used("lait", "tasse"), used("lait", "verre")).forIngredient("lait").first())
    }

    @Test
    fun `les ecritures d une meme unite comptent ensemble`() {
        val mine = suggestions(used("noix", "sachet"), used("noix", "grammes"), used("noix", "gr"))
        assertEquals(listOf("g", "sachet", "kg", "mg"), mine.forIngredient("noix"))
    }

    @Test
    fun `une unite libre est proposee la fois suivante`() {
        assertEquals(listOf("bâton"), suggestions(used("Cannelle", "bâton", "1")).forIngredient("cannelle"))
    }

    @Test
    fun `une quantite en mots ne compte pas dans mes habitudes`() {
        assertEquals("pincée", suggestions(used("sel", "", "un peu"), used("sel", "", "")).forIngredient("sel").first())
    }

    // Unité présélectionnée

    @Test
    fun `la premiere suggestion est preselectionnee`() {
        assertEquals("cl", suggestions().unitFor(Ingredient("i", "Lait", "25"), chosenByHand = false))
        assertEquals("cl", suggestions().unitFor(Ingredient("i", "Lait", "25", "g"), chosenByHand = false))
    }

    @Test
    fun `une unite choisie a la main n est jamais remplacee`() {
        assertEquals("verre", suggestions().unitFor(Ingredient("i", "Lait", "1", "verre"), chosenByHand = true))
        assertEquals("", suggestions().unitFor(Ingredient("i", "Lait", "1", ""), chosenByHand = true))
        assertEquals("pincée", suggestions().unitFor(Ingredient("i", "Sel", "", "pincée"), chosenByHand = true))
    }

    @Test
    fun `sans nombre il n y a pas d unite`() {
        listOf("", " ", "un peu", "quelques").forEach {
            assertEquals(it, Units.NONE, suggestions().unitFor(Ingredient("i", "Sel", it, "g"), chosenByHand = false))
        }
        assertEquals("pincée", suggestions().unitFor(Ingredient("i", "Sel", "une"), chosenByHand = false))
        assertEquals("cl", suggestions().unitFor(Ingredient("i", "Lait", "1/2"), chosenByHand = false))
    }

    @Test
    fun `un ingredient inconnu reste sans unite`() {
        assertEquals(Units.NONE, suggestions().unitFor(Ingredient("i", "Fleurs de sureau", "6"), chosenByHand = false))
    }
}
